package org.leap.enchantmentfusion.ability;

import org.leap.enchantmentfusion.service.FusionItems;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Campfire;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public final class MiningAbilities implements Listener {
    private record Repair(FusionItems.State state, int durability) {}
    private record OreUse(UUID instance, int tick) {}
    /** Decided while the tool is still in hand (it may break before the drops event). */
    private record Drops(FusionItems.State state, Block block, int tick) {}
    private final Map<UUID, Drops> drops = new HashMap<>();
    private final Map<BlockBreakEvent, Repair> repairs = new IdentityHashMap<>();
    private final Map<UUID, OreUse> ores = new HashMap<>();
    private final Plugin plugin;
    private final AbilitySupport support;
    public MiningAbilities(Plugin plugin, AbilitySupport support) { this.plugin = plugin; this.support = support; }
    public Set<String> registered() { return Set.of("prospector", "excavator", "workhorse", "miners_luck", "preservation", "prosperity", "endurance", "harvest", "trailblazer"); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void convertExperience(BlockBreakEvent event) {
        var item = event.getPlayer().getInventory().getItemInMainHand();
        var state = support.active(event.getPlayer(), item);
        if (state.isEmpty() || !state.get().definition().id().equals("prosperity") || !ore(event.getBlock().getType())
                || event.getExpToDrop() < 1 || !(item.getItemMeta() instanceof Damageable meta) || meta.getDamage() == 0
                || !support.roll(event.getPlayer(), state.get())) return;
        int points = org.leap.enchantmentfusion.model.FusionLevels.repairPoints(event.getExpToDrop(),meta.getDamage(),support.profile(state.get()).power());
        event.setExpToDrop(event.getExpToDrop() - points);
        repairs.put(event, new Repair(state.get(), points * 3));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void mined(BlockBreakEvent event) {
        Repair repair = repairs.remove(event);
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        if (repair != null) {
            support.start(player, repair.state);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (support.eligible(player)) support.repair(player, repair.state.instance(), repair.durability);
            });
        }
        support.active(player, player.getInventory().getItemInMainHand()).ifPresent(state -> {
            String id = state.definition().id();
            if (ore(event.getBlock().getType())) {
                if (id.equals("miners_luck")) ores.put(player.getUniqueId(), new OreUse(state.instance(), Bukkit.getCurrentTick()));
                if (id.equals("prospector")) remember(player, state, event.getBlock());
            }
            if (id.equals("harvest") && event.isDropItems() && event.getBlock().getBlockData() instanceof Ageable crop
                    && crop.getAge() == crop.getMaximumAge()) remember(player, state, event.getBlock());
            if (id.equals("excavator") && support.passive(player, state)) {
                support.potion(player, PotionEffectType.HASTE, 5, 0, support.profile(state));
                remember(player, state, event.getBlock());
            }
        });
    }
    private void remember(Player player, FusionItems.State state, Block block) {
        drops.put(player.getUniqueId(), new Drops(state, block, Bukkit.getCurrentTick()));
    }

    /** Only fires for breaks that were not cancelled; a drop another plugin removed or cancelled stays that way. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void dropped(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        Drops mined = drops.remove(player.getUniqueId());
        if (mined == null || mined.tick != Bukkit.getCurrentTick() || !mined.block.equals(event.getBlock())
                || !support.eligible(player)) return;
        if (mined.state.definition().id().equals("harvest")) {
            harvest(event, mined.state);
            return;
        }
        if (mined.state.definition().id().equals("prospector")) smelt(player, mined.state, event.getItems());
        // Blocks that hold items drop their contents through this same event; leave all of it on the ground.
        else if (!(event.getBlockState() instanceof InventoryHolder || event.getBlockState() instanceof Campfire))
            collect(player.getInventory(), event.getItems());
    }
    private void harvest(BlockDropItemEvent event, FusionItems.State state) {
        Material crop = event.getBlockState().getType();
        Material seed = switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case NETHER_WART -> Material.NETHER_WART;
            default -> null;
        };
        if (seed == null) return;
        Item drop = event.getItems().stream().filter(item -> item.getItemStack().getType() == seed
                && !item.getItemStack().hasItemMeta()).findFirst().orElse(null);
        if (drop == null) return;
        Player player = event.getPlayer();
        Block block = event.getBlock();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !drop.isValid() || !player.getWorld().equals(block.getWorld())
                    || !block.isEmpty() || !block.canPlace(crop.createBlockData())) return;
            ItemStack stack = drop.getItemStack();
            if (stack.getType() != seed || stack.hasItemMeta() || !support.roll(player, state)) return;
            var previous = block.getState();
            block.setType(crop, false);
            BlockPlaceEvent placement = new BlockPlaceEvent(block, previous, block.getRelative(BlockFace.DOWN),
                    new ItemStack(seed), player, true, EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(placement);
            if (block.getType() != crop) return;
            if (placement.isCancelled() || !placement.canBuild() || !drop.isValid() || !drop.getItemStack().equals(stack)) {
                previous.update(true, false);
                return;
            }
            if (stack.getAmount() == 1) drop.remove();
            else drop.setItemStack(stack.asQuantity(stack.getAmount() - 1));
            support.start(player, state);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void path(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() == null || event.getItem() == null
                || !event.getItem().getType().name().endsWith("_SHOVEL")) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() == Material.DIRT_PATH) return;
        Player player = event.getPlayer();
        support.active(player, event.getItem()).filter(state -> state.definition().id().equals("trailblazer"))
                .ifPresent(state -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.getWorld().equals(block.getWorld()) && block.getType() == Material.DIRT_PATH
                            && support.proc(player, state)) {
                        support.potion(player, PotionEffectType.SPEED, 5, 0, support.profile(state).scaled(1, 0));
                    }
                }));
    }

    private void smelt(Player player, FusionItems.State state, List<Item> items) {
        List<Item> raw = items.stream().filter(item -> ingot(item.getItemStack().getType()) != null
                && !item.getItemStack().hasItemMeta()).toList();
        if (raw.isEmpty() || !support.proc(player, state)) return;
        for (Item item : raw) item.setItemStack(new ItemStack(ingot(item.getItemStack().getType()), item.getItemStack().getAmount()));
    }
    /** An item leaves the drop list only once the inventory holds all of it; a remainder drops normally. */
    static void collect(Inventory inventory, List<Item> items) {
        for (Iterator<Item> iterator = items.iterator(); iterator.hasNext(); ) {
            Item item = iterator.next();
            Map<Integer, ItemStack> left = inventory.addItem(item.getItemStack().clone());
            if (left.isEmpty()) iterator.remove();
            else item.setItemStack(left.values().iterator().next());
        }
    }
    static Material ingot(Material raw) {
        return switch (raw) {
            case RAW_IRON -> Material.IRON_INGOT;
            case RAW_GOLD -> Material.GOLD_INGOT;
            case RAW_COPPER -> Material.COPPER_INGOT;
            default -> null;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void wear(PlayerItemDamageEvent event) {
        var state = support.active(event.getPlayer(), event.getItem());
        if (state.isEmpty()) return;
        String id = state.get().definition().id();
        boolean condition = switch (id) {
            case "endurance" -> {
                ItemStack item = event.getItem();
                if (!(item.getItemMeta() instanceof Damageable damage) || event.getDamage() <= 0) yield false;
                int max = damage.hasMaxDamage() ? damage.getMaxDamage() : item.getType().getMaxDurability();
                yield max > 0 && ThreadLocalRandom.current().nextDouble() < (double) damage.getDamage() / max;
            }
            case "workhorse" -> event.getPlayer().getFoodLevel() >= 16;
            case "preservation" -> event.getPlayer().isSneaking();
            case "miners_luck" -> {
                OreUse use = ores.remove(event.getPlayer().getUniqueId());
                yield use != null && use.instance.equals(state.get().instance()) && Bukkit.getCurrentTick() - use.tick <= 2;
            }
            default -> false;
        };
        if (condition && support.proc(event.getPlayer(), state.get())) event.setCancelled(true);
    }
    @EventHandler public void quit(PlayerQuitEvent event) { ores.remove(event.getPlayer().getUniqueId()); drops.remove(event.getPlayer().getUniqueId()); }
    private static boolean ore(Material material) { return material.name().endsWith("_ORE") || material == Material.ANCIENT_DEBRIS; }
}
