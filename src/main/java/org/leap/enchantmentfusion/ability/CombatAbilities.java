package org.leap.enchantmentfusion.ability;

import org.leap.enchantmentfusion.service.FusionItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Function;

/** Rules generate a plan; damage changes before resolution, side effects only after a successful hit. */
public final class CombatAbilities implements Listener {
    private record Hit(Player player, LivingEntity target, EntityDamageByEntityEvent event,
                       FusionItems.State state, Projectile projectile, boolean charged, float fall, double power) {}
    private record Plan(double bonus, Runnable after, boolean evenIfKilled) {
        Plan(double bonus, Runnable after) { this(bonus, after, false); }
    }
    private record Pending(Hit hit, Plan plan) {}
    private final Map<String, Function<Hit, Plan>> handlers = new HashMap<>();
    private final Map<EntityDamageByEntityEvent, Pending> pending = new IdentityHashMap<>();
    private record Beat(UUID axe, UUID target, int tick) {}
    private record Volley(UUID shooter, UUID weapon, int tick) {}
    private final Map<UUID, Beat> beats = new HashMap<>();
    private final Map<Volley, UUID> firstHits = new HashMap<>();
    private final Plugin plugin;
    private final AbilitySupport support;
    private final ProjectileSnapshots snapshots;

    public CombatAbilities(Plugin plugin, AbilitySupport support, ProjectileSnapshots snapshots) {
        this.plugin = plugin; this.support = support; this.snapshots = snapshots;
        handlers.put("infernal_edge", h -> h.charged ? new Plan(h.target.getFireTicks() > 0 ? 2 * h.power : 0,
                () -> burn(h, 3)) : null);
        handlers.put("blade_storm", h -> h.charged ? new Plan(0, () -> {
            debuff(h, PotionEffectType.SLOWNESS, 2, 0);
            h.target.getNearbyEntities(3, 2, 3).stream().filter(Monster.class::isInstance).map(Monster.class::cast)
                    .filter(mob -> support.canAffect(h.player, mob) && h.player.hasLineOfSight(mob)
                            && mob.getLocation().distanceSquared(h.target.getLocation()) <= 9
                            && support.permitted(h.player, "blade_storm", mob))
                    .limit(3).forEach(mob -> support.potion(mob, PotionEffectType.SLOWNESS, 2, 0, support.profile(h.state)));
            support.particles(h.target, Particle.SWEEP_ATTACK);
        }) : null);
        handlers.put("brutal_force", h -> h.charged ? new Plan(h.power, () -> {
            Vector direction = h.target.getLocation().toVector().subtract(h.player.getLocation().toVector()).setY(0);
            var resistance = h.target.getAttribute(Attribute.GENERIC_KNOCKBACK_RESISTANCE);
            double scale = resistance == null ? 1 : Math.max(0, 1 - resistance.getValue());
            if (direction.lengthSquared() > .001 && scale > 0) {
                Vector current = h.target.getVelocity(); double oldSpeed = current.clone().setY(0).length();
                Vector boosted = current.clone().setY(0).add(direction.normalize().multiply(.15 * h.power * scale));
                double cap = Math.max(1.2, oldSpeed);
                if (boosted.length() > cap) boosted.normalize().multiply(cap);
                boosted.setY(Math.max(current.getY(), .15)); h.target.setVelocity(boosted);
            }
        }) : null);
        handlers.put("executioner", h -> h.charged && healthFraction(h.target) <= .25 ? new Plan(4 * h.power,
                () -> support.particles(h.target, Particle.DAMAGE_INDICATOR)) : null);
        handlers.put("holy_flame", h -> h.charged && undead(h.target) ? new Plan(3 * h.power,
                () -> support.particles(h.target, Particle.SOUL_FIRE_FLAME)) : null);
        handlers.put("scorched_venom", h -> h.charged && Tag.ENTITY_TYPES_ARTHROPOD.isTagged(h.target.getType())
                ? new Plan(0, () -> debuff(h, PotionEffectType.WITHER, 4, 0)) : null);
        handlers.put("flame_burst", h -> h.charged && h.target.getFireTicks() > 0
                ? new Plan(0, () -> debuff(h, PotionEffectType.WEAKNESS, 3, 0)) : null);
        handlers.put("hellfire", h -> h.projectile != null && h.charged ? new Plan(2 * h.power, () -> burn(h, 5)) : null);
        handlers.put("impact", h -> h.projectile != null && h.charged ? new Plan(0,
                () -> debuff(h, PotionEffectType.SLOWNESS, 2, 1)) : null);
        handlers.put("blast_arrow", h -> h.projectile != null && h.charged ? new Plan(h.power, () -> {
            debuff(h, PotionEffectType.WEAKNESS, 3, 0); support.particles(h.target, Particle.FLAME);
        }) : null);
        handlers.put("volley", h -> h.projectile != null ? new Plan(0, () -> {
            debuff(h, PotionEffectType.SLOWNESS, 3, 0);
            support.potion(h.player, PotionEffectType.SPEED, 3, 0, support.profile(h.state));
        }) : null);
        handlers.put("railshot", h -> h.projectile != null ? new Plan(3 * h.power,
                () -> support.particles(h.target, Particle.ELECTRIC_SPARK)) : null);
        handlers.put("stormcaller", h -> h.projectile instanceof Trident && !chainTargets(h).isEmpty()
                ? new Plan(0, () -> chain(h), true) : null);
        handlers.put("tempest", h -> h.projectile instanceof Trident && h.target.getWorld().isThundering()
                ? new Plan(0, () -> debuff(h, PotionEffectType.SLOWNESS, 3, 1)) : null);
        handlers.put("battle_rhythm", this::secondBeat);
        handlers.put("deadeye", hit -> {
            if (!hit.charged || !(hit.projectile instanceof AbstractArrow)) return null;
            double range = Math.min(1, snapshots.distance(hit.projectile) / 30);
            return range > 0 ? new Plan(range * support.profile(hit.state).deadeyeCap(), () -> {}) : null;
        });
        handlers.put("flare_bolt", hit -> {
            if (!(hit.projectile instanceof AbstractArrow)) return null;
            Location center = hit.target.getLocation();
            return new Plan(0, () -> {
                if (support.canAffect(hit.player, hit.target)) support.potion(hit.target, PotionEffectType.GLOWING, 4, 0, 1);
                for (Monster mob : nearby(hit, center, support.profile(hit.state).flareRadius())) {
                    if (support.permitted(hit.player, "flare_bolt", mob)) support.potion(mob, PotionEffectType.GLOWING, 4, 0, 1);
                }
            }, true);
        });
        handlers.put("harpoon", hit -> {
            if (!(hit.projectile instanceof Trident) || !pullable(hit.target)) return null;
            double distance = hit.player.getLocation().distance(hit.target.getLocation());
            if (distance <= 2 || distance > 16) return null;
            return new Plan(0, () -> pull(hit.target, hit.player.getLocation(), support.profile(hit.state).harpoonPull(), 2));
        });
        handlers.put("implosion", hit -> {
            if (hit.projectile != null || hit.fall < 3) return null;
            Location center = hit.target.getLocation();
            List<Monster> targets = nearby(hit, center, support.profile(hit.state).implosionRadius());
            if (targets.isEmpty()) return null;
            return new Plan(0, () -> {
                for (Monster mob : targets) {
                    if (support.canAffect(hit.player, mob) && support.permitted(hit.player, "implosion", mob)) pull(mob, center, 2, .5);
                }
            }, true);
        });
        handlers.put("meteor", h -> h.projectile == null && h.fall >= 3 ? new Plan(3 * h.power,
                () -> support.particles(h.target, Particle.CLOUD)) : null);
        handlers.put("shockwave", h -> h.projectile == null && h.fall >= 3 ? new Plan(0,
                () -> debuff(h, PotionEffectType.WEAKNESS, 3, 0)) : null);
        handlers.put("comet", h -> h.projectile == null && h.fall >= 3 ? new Plan(2 * h.power, () -> burn(h, 5)) : null);
    }

    public Set<String> registered() {
        Set<String> ids = new HashSet<>(handlers.keySet()); ids.addAll(Set.of("soul_reaper", "gravekeeper", "cover_fire")); return Set.copyOf(ids);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void beforeHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        Player player;
        Projectile projectile = null;
        FusionItems.State state;
        boolean charged;
        if (event.getDamager() instanceof Player attacker && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            player = attacker;
            if (player.getCooledAttackStrength(0) < .9f || !player.getInventory().getItemInMainHand().getType().name().endsWith("_AXE"))
                beats.remove(player.getUniqueId());
            var active = support.active(player, player.getInventory().getItemInMainHand());
            if (active.isEmpty()) return;
            state = active.get(); charged = player.getCooledAttackStrength(0) >= .9f;
        } else if (event.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player shooter) {
            player = shooter; projectile = shot;
            var snapshot = snapshots.read(shot);
            if (snapshot.isEmpty()) return;
            var active = support.active(player, snapshot.get().item());
            if (active.isEmpty()) return;
            state = active.get(); charged = snapshot.get().force() >= .9;
        } else return;
        if (!support.canAffect(player, target)) return;
        Function<Hit, Plan> handler = handlers.get(state.definition().id());
        if (handler == null) return;
        Hit hit = new Hit(player, target, event, state, projectile, charged, player.getFallDistance(), support.profile(state).power());
        Plan plan = handler.apply(hit);
        if (plan == null || !support.roll(player, state, target)) return;
        event.setDamage(event.getDamage() + plan.bonus);
        pending.put(event, new Pending(hit, plan));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void afterHit(EntityDamageByEntityEvent event) {
        Pending result = pending.remove(event);
        if (!event.isCancelled() && event.getFinalDamage() > 0 && event.getEntity() instanceof Monster monster) {
            if (event.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player shooter)
                coverFire(shooter, arrow, monster);
            if (result == null && event.getDamager() instanceof Player attacker && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK)
                firstBeat(attacker, monster);
        }
        if (result == null || event.isCancelled() || event.getFinalDamage() <= 0) return;
        Hit hit = result.hit;
        support.start(hit.player, hit.state);
        if (hit.projectile != null) snapshots.consume(hit.projectile);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (support.eligible(hit.player) && support.tuning(hit.state.definition().id()).enabled()
                    && hit.player.getWorld().equals(hit.target.getWorld())
                    && (result.plan.evenIfKilled || support.canAffect(hit.player, hit.target))) result.plan.after.run();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void undeadKill(EntityDeathEvent event) {
        LivingEntity target = event.getEntity();
        Player player = target.getKiller();
        if (player == null || !undead(target) || !(target.getLastDamageCause() instanceof EntityDamageByEntityEvent damage)
                || damage.getDamager() != player || damage.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        support.active(player, player.getInventory().getItemInMainHand()).ifPresent(state -> {
            if (state.definition().id().equals("gravekeeper")) support.absorb(player, state, 6);
            if (state.definition().id().equals("soul_reaper") && support.proc(player, state))
                support.potion(player, PotionEffectType.REGENERATION, 4, 0, support.profile(state));
        });
    }
    private Plan secondBeat(Hit hit) {
        Beat previous = beats.remove(hit.player.getUniqueId());
        if (previous == null || !hit.charged || !(hit.target instanceof Monster)
                || !previous.axe.equals(hit.state.instance()) || !previous.target.equals(hit.target.getUniqueId())
                || Bukkit.getCurrentTick() - previous.tick > 80) return null;
        return new Plan(support.profile(hit.state).rhythmDamage(), () -> support.particles(hit.target, Particle.CRIT));
    }

    private void firstBeat(Player player, Monster monster) {
        if (player.getCooledAttackStrength(0) < .9f || !support.ready(player, "battle_rhythm")
                || !support.canAffect(player, monster)) return;
        support.active(player, player.getInventory().getItemInMainHand())
                .filter(state -> state.definition().id().equals("battle_rhythm")).ifPresent(state -> {
                    beats.put(player.getUniqueId(), new Beat(state.instance(), monster.getUniqueId(), Bukkit.getCurrentTick()));
                    if (support.progression.notifyEnabled(player)) player.sendActionBar(Component.text("Battle Rhythm 1/2"));
                });
    }

    private void coverFire(Player shooter, AbstractArrow arrow, Monster monster) {
        Integer tick = snapshots.firedAt(arrow);
        if (tick == null || !support.canAffect(shooter, monster)) return;
        snapshots.read(arrow).flatMap(snapshot -> support.active(shooter, snapshot.item()))
                .filter(state -> state.definition().id().equals("cover_fire")).ifPresent(state -> {
                    snapshots.consume(arrow);
                    Volley volley = new Volley(shooter.getUniqueId(), state.instance(), tick);
                    UUID first = firstHits.putIfAbsent(volley, monster.getUniqueId());
                    if (first == null) {
                        Bukkit.getScheduler().runTaskLater(plugin, () -> firstHits.remove(volley), 20);
                    } else if (!first.equals(monster.getUniqueId())) {
                        firstHits.remove(volley);
                        support.absorb(shooter, state, 5);
                    }
                });
    }

    @EventHandler public void quit(PlayerQuitEvent event) { clear(event.getPlayer()); }
    @EventHandler public void world(PlayerChangedWorldEvent event) { clear(event.getPlayer()); }
    @EventHandler(ignoreCancelled = true) public void held(PlayerItemHeldEvent event) { beats.remove(event.getPlayer().getUniqueId()); }
    @EventHandler(ignoreCancelled = true) public void swap(PlayerSwapHandItemsEvent event) { beats.remove(event.getPlayer().getUniqueId()); }

    private void clear(Player player) {
        beats.remove(player.getUniqueId());
        firstHits.keySet().removeIf(volley -> volley.shooter.equals(player.getUniqueId()));
    }

    private static boolean pullable(LivingEntity target) {
        return target instanceof Monster && !(target instanceof Boss) && !(target instanceof Warden)
                && !(target instanceof ElderGuardian);
    }

    private List<Monster> nearby(Hit hit, Location center, double radius) {
        return center.getWorld().getNearbyEntities(center, radius, radius, radius).stream()
                .filter(Monster.class::isInstance).map(Monster.class::cast)
                .filter(mob -> !mob.equals(hit.target) && support.canAffect(hit.player, mob)
                        && (!hit.state.definition().id().equals("implosion") || pullable(mob))
                        && mob.getLocation().distanceSquared(center) <= radius * radius && mob.hasLineOfSight(center.clone().add(0, .5, 0)))
                .sorted(Comparator.comparingDouble(mob -> mob.getLocation().distanceSquared(center)))
                .limit(4).toList();
    }

    private void pull(LivingEntity target, Location center, double limit, double gap) {
        if (!target.getWorld().equals(center.getWorld())) return;
        Vector delta = center.toVector().subtract(target.getLocation().toVector()).setY(0);
        double distance = Math.min(limit, delta.length() - gap);
        if (distance <= 0) return;
        Vector motion = delta.normalize().multiply(distance * .4);
        target.setVelocity(motion.setY(target.getVelocity().getY()));
    }

    private List<Monster> chainTargets(Hit hit) {
        return hit.target.getNearbyEntities(4, 4, 4).stream().filter(Monster.class::isInstance).map(Monster.class::cast)
                .filter(mob -> support.canAffect(hit.player, mob) && hit.player.hasLineOfSight(mob)
                        && mob.getLocation().distanceSquared(hit.target.getLocation()) <= 16)
                .sorted(Comparator.comparingDouble(mob -> mob.getLocation().distanceSquared(hit.target.getLocation())))
                .limit(3).toList();
    }
    /** Runs even when the trident killed the struck target; the chain starts from where it was. */
    private void chain(Hit hit) {
        hit.target.getWorld().strikeLightningEffect(hit.target.getLocation());
        for (Monster mob : chainTargets(hit)) {
            if (!support.canAffect(hit.player, mob) || !support.permitted(hit.player, "stormcaller", mob)) continue;
            mob.getWorld().strikeLightningEffect(mob.getLocation());
            support.chainDamage(hit.player, mob, 2 * hit.power);
        }
    }
    private void debuff(Hit hit, PotionEffectType type, double seconds, int amplifier) {
        support.potion(hit.target, type, seconds, amplifier, support.profile(hit.state));
    }
    private void burn(Hit hit, double seconds) {
        // Added on top of native Fire Aspect / Flame, capped at 20s so hits cannot stack forever.
        int current = hit.target.getFireTicks();
        int extra = (int) Math.round(seconds * 20 * hit.power);
        hit.target.setFireTicks(Math.max(current, Math.min(400, Math.max(0, current) + extra)));
        support.particles(hit.target, Particle.FLAME);
    }
    private static double healthFraction(LivingEntity target) {
        var maximum = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return maximum == null || maximum.getValue() <= 0 ? 1 : target.getHealth() / maximum.getValue();
    }
    private static boolean undead(LivingEntity target) { return Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.getType()); }
}
