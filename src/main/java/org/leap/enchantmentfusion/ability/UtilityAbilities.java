package org.leap.enchantmentfusion.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.leap.enchantmentfusion.service.FusionItems;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public final class UtilityAbilities implements Listener, Runnable {
    private final Plugin plugin;
    private final AbilitySupport support;
    private final ProjectileSnapshots snapshots;
    private final Map<UUID, Integer> water = new HashMap<>();
    private final Map<UUID, Float> falls = new HashMap<>();
    private record Catch(UUID instance, int tick) {}
    private final Map<UUID, Catch> recasts = new HashMap<>();
    private final Map<UUID, Catch> catches = new HashMap<>();
    public UtilityAbilities(Plugin plugin, AbilitySupport support, ProjectileSnapshots snapshots) {
        this.plugin = plugin; this.support = support; this.snapshots = snapshots;
    }
    public Set<String> registered() { return Set.of("amphibious", "glacial_step", "wave_rider", "master_angler", "aquanaut", "deep_breath", "rapid_reel", "campfire_catch", "anglers_insight"); }

    /** A bounded pulse only visits online players, never blocks/chunks/entities globally. */
    @Override public void run() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!support.eligible(player)) { water.remove(player.getUniqueId()); falls.remove(player.getUniqueId()); continue; }
            boolean wet = player.isInWaterOrBubbleColumn();
            if (wet) water.put(player.getUniqueId(), Bukkit.getCurrentTick());
            Integer lastWet = water.get(player.getUniqueId());
            boolean leftWater = !wet && player.isOnGround() && lastWet != null && Bukkit.getCurrentTick() - lastWet <= 40;
            support.active(player, player.getInventory().getBoots()).ifPresent(state -> {
                String id = state.definition().id();
                if (id.equals("amphibious") && leftWater && support.proc(player, state))
                    support.potion(player, PotionEffectType.SPEED, 4, 0, support.profile(state));
                if (id.equals("glacial_step") && player.isOnGround() && falls.getOrDefault(player.getUniqueId(), 0f) >= 3
                        && support.proc(player, state)) support.potion(player, PotionEffectType.SPEED, 3, 0, support.profile(state));
            });
            if (!wet && (player.isOnGround() || lastWet != null && Bukkit.getCurrentTick() - lastWet > 40)) water.remove(player.getUniqueId());
            if (player.isOnGround() || wet || player.isGliding() || player.isFlying()) falls.remove(player.getUniqueId());
            support.active(player, player.getInventory().getHelmet()).ifPresent(state -> {
                if (wet && state.definition().id().equals("aquanaut") && support.passive(player, state))
                    support.potion(player, PotionEffectType.NIGHT_VISION, 12, 0, support.profile(state));
                if (state.definition().id().equals("deep_breath") && player.isUnderWater() && player.getRemainingAir() <= 40
                        && support.ready(player, "deep_breath") && support.proc(player, state)) {
                    player.setRemainingAir(Math.min(player.getMaximumAir(), player.getRemainingAir() + support.profile(state).airTicks()));
                }
            });
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void move(PlayerMoveEvent event) {
        float fall = event.getPlayer().getFallDistance();
        if (fall >= 3) falls.merge(event.getPlayer().getUniqueId(), fall, Math::max);
    }
    @EventHandler public void quit(PlayerQuitEvent event) { water.remove(event.getPlayer().getUniqueId()); falls.remove(event.getPlayer().getUniqueId()); catches.remove(event.getPlayer().getUniqueId()); recasts.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void world(PlayerChangedWorldEvent event) { recasts.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void teleport(PlayerTeleportEvent event) { falls.remove(event.getPlayer().getUniqueId()); water.remove(event.getPlayer().getUniqueId()); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void riptide(PlayerRiptideEvent event) {
        Player player = event.getPlayer();
        support.active(player, event.getItem()).filter(state -> state.definition().id().equals("wave_rider"))
                .ifPresent(state -> { if (support.proc(player,state)) support.potion(player, PotionEffectType.DOLPHINS_GRACE, 4, 0, support.profile(state)); });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void fish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        if (event.getState() == PlayerFishEvent.State.FISHING && event.getHand() != null) {
            ItemStack rod = player.getInventory().getItem(event.getHand());
            support.active(player, rod).ifPresent(state -> {
                snapshots.capture(event.getHook(), rod, 1);
                if (!state.definition().id().equals("rapid_reel")) return;
                Catch last = recasts.remove(player.getUniqueId());
                if (last == null || !state.instance().equals(last.instance()) || Bukkit.getCurrentTick() - last.tick() > 600) return;
                var hook = event.getHook();
                double factor = 1 - support.profile(state).reelReduction();
                int minimum = Math.max(1, (int) Math.round(hook.getMinWaitTime() * factor));
                int lure = hook.getApplyLure() ? state.sources().get("lure") * 100 : 0;
                int maximum = lure + (int) Math.round((hook.getMaxWaitTime() - lure) * factor);
                if (maximum > lure && maximum >= minimum && support.proc(player, state)) hook.setWaitTime(minimum, maximum);
            });
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        snapshots.read(event.getHook()).flatMap(snapshot -> support.active(player, snapshot.item())).ifPresent(state -> {
            snapshots.consume(event.getHook());
            Catch caught = new Catch(state.instance(), Bukkit.getCurrentTick());
            if (state.definition().id().equals("master_angler")) catches.put(player.getUniqueId(), caught);
            if (state.definition().id().equals("rapid_reel") && fishDrop(event) != null) recasts.put(player.getUniqueId(), caught);
        });
    }

    private static Item fishDrop(PlayerFishEvent event) {
        if (!(event.getCaught() instanceof Item item) || item.getItemStack().hasItemMeta()) return null;
        return switch (item.getItemStack().getType()) {
            case COD, SALMON, TROPICAL_FISH, PUFFERFISH -> item;
            default -> null;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void catchBonus(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Item fish = fishDrop(event);
        if (fish == null) return;
        Player player = event.getPlayer();
        Optional<FusionItems.State> active = snapshots.read(event.getHook()).flatMap(snapshot -> support.active(player, snapshot.item()));
        if (active.isEmpty()) return;
        FusionItems.State state = active.get();
        if (state.definition().id().equals("anglers_insight") && support.proc(player, state)) {
            event.setExpToDrop(event.getExpToDrop() + 1);
        } else if (state.definition().id().equals("campfire_catch") && player.isSneaking()) {
            Material cooked = switch (fish.getItemStack().getType()) {
                case COD -> Material.COOKED_COD;
                case SALMON -> Material.COOKED_SALMON;
                default -> null;
            };
            if (cooked != null && support.proc(player, state)) fish.setItemStack(new ItemStack(cooked, fish.getItemStack().getAmount()));
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void rodWear(PlayerItemDamageEvent event) {
        Catch caught = catches.remove(event.getPlayer().getUniqueId());
        if (caught == null || Bukkit.getCurrentTick() - caught.tick() > 2) return;
        support.active(event.getPlayer(), event.getItem()).filter(state -> state.definition().id().equals("master_angler")
                && state.instance().equals(caught.instance())).ifPresent(state -> {
                    if (support.proc(event.getPlayer(),state)) event.setCancelled(true);
                });
    }

}
