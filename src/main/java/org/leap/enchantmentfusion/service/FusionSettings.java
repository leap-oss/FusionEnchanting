package org.leap.enchantmentfusion.service;

import org.leap.enchantmentfusion.model.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.nio.file.*;
import java.util.*;

public record FusionSettings(boolean pvp, Set<String> disabledWorlds, Map<String, FusionTuning> tunings, Discovery discovery) {
    public FusionSettings { disabledWorlds = Set.copyOf(disabledWorlds); tunings = Map.copyOf(tunings); }

    public record Discovery(boolean treasureRecipes, boolean tableEquipmentFusion, boolean librarian,
                            double lootChance, double rareLootChance, double fishingChance, double tableBookChance,
                            double librarianNoviceChance, double librarianChance) {
        private static final Set<String> BOOLEANS = Set.of("treasure-recipes", "table-equipment-fusion", "librarian");
        private static final Set<String> CHANCES = Set.of("loot-chance", "rare-loot-chance", "fishing-chance",
                "table-book-chance", "librarian-novice-chance", "librarian-chance");

        static Discovery read(YamlConfiguration yaml) {
            ConfigurationSection section = yaml.getConfigurationSection("discovery");
            if (yaml.contains("discovery") && section == null) throw new IllegalArgumentException("discovery must be a section");
            if (section == null) section = new YamlConfiguration();
            for (String key : section.getKeys(false)) {
                if (BOOLEANS.contains(key)) {
                    if (!section.isBoolean(key)) throw new IllegalArgumentException("discovery." + key + " must be boolean");
                } else if (CHANCES.contains(key)) {
                    if (!(section.get(key) instanceof Number n) || !(n.doubleValue() >= 0 && n.doubleValue() <= 1))
                        throw new IllegalArgumentException("discovery." + key + " must be 0..1");
                } else throw new IllegalArgumentException("Unknown setting: discovery." + key);
            }
            return new Discovery(section.getBoolean("treasure-recipes", false),
                    section.getBoolean("table-equipment-fusion", true), section.getBoolean("librarian", true),
                    section.getDouble("loot-chance", .05), section.getDouble("rare-loot-chance", .12),
                    section.getDouble("fishing-chance", .2), section.getDouble("table-book-chance", .2),
                    section.getDouble("librarian-novice-chance", .35), section.getDouble("librarian-chance", .5));
        }

        void write(YamlConfiguration yaml) {
            yaml.set("discovery.treasure-recipes", treasureRecipes);
            yaml.set("discovery.table-equipment-fusion", tableEquipmentFusion);
            yaml.set("discovery.librarian", librarian);
            yaml.set("discovery.loot-chance", lootChance);
            yaml.set("discovery.rare-loot-chance", rareLootChance);
            yaml.set("discovery.fishing-chance", fishingChance);
            yaml.set("discovery.table-book-chance", tableBookChance);
            yaml.set("discovery.librarian-novice-chance", librarianNoviceChance);
            yaml.set("discovery.librarian-chance", librarianChance);
        }
    }
    public static FusionSettings load(File file, Collection<FusionDefinition> definitions) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration(); yaml.load(file);
        for (String key : yaml.getKeys(false)) if (!Set.of("config-version", "allow-pvp-abilities", "disabled-worlds", "fusions", "discovery").contains(key))
            throw new IllegalArgumentException("Unknown root setting: " + key);
        if (yaml.contains("config-version") && (!yaml.isInt("config-version") || yaml.getInt("config-version") < 1 || yaml.getInt("config-version") > 2))
            throw new IllegalArgumentException("Unsupported config-version");
        boolean legacy = yaml.getInt("config-version", 1) == 1;
        if (yaml.contains("allow-pvp-abilities") && !yaml.isBoolean("allow-pvp-abilities")) throw new IllegalArgumentException("allow-pvp-abilities must be boolean");
        if (yaml.contains("disabled-worlds") && (!yaml.isList("disabled-worlds")
                || yaml.getList("disabled-worlds").stream().anyMatch(x -> !(x instanceof String)))) throw new IllegalArgumentException("disabled-worlds must be a list");
        Map<String, FusionTuning> result = new LinkedHashMap<>();
        for (FusionDefinition definition : definitions) {
            String path = "fusions." + definition.id(); ConfigurationSection section = yaml.getConfigurationSection(path);
            if (yaml.contains(path) && section == null) throw new IllegalArgumentException(path + " must be a section");
            FusionTuning d = definition.defaults();
            if (section == null) { result.put(definition.id(), d); continue; }
            Set<String> keys = legacy ? Set.of("enabled", "extra-levels", "levels", "catalyst-amount", "cooldown-seconds", "chance", "power")
                    : Set.of("enabled", "extra-levels", "cooldown-seconds", "chance", "power");
            for (String key : section.getKeys(false)) {
                if (!keys.contains(key)) throw new IllegalArgumentException("Unknown setting: " + path + "." + key);
                if (key.equals("enabled")) { if (!section.isBoolean(key)) throw new IllegalArgumentException(path + ".enabled must be boolean"); }
                else if (!(section.get(key) instanceof Number n) || !Double.isFinite(n.doubleValue())) throw new IllegalArgumentException(path + "." + key + " must be finite number");
            }
            for (String key : List.of("extra-levels", "levels", "catalyst-amount")) if (section.contains(key)) {
                double n = section.getDouble(key);
                if (n != Math.rint(n) || n < 0 || n > (key.equals("catalyst-amount") ? 64 : key.equals("levels") ? 39 : 12)
                        || !key.equals("extra-levels") && n < 1) throw new IllegalArgumentException(path + "." + key + " out of range");
            }
            double chance = section.getDouble("chance", d.chance()), cooldown = section.getDouble("cooldown-seconds", d.cooldown());
            if (legacy) {
                Double old = Map.of("workhorse", .25, "miners_luck", .4, "preservation", .35, "fortified", .2, "master_angler", 1.0).get(definition.id());
                if (old != null && Double.compare(chance, old) == 0) chance = d.chance();
                if (definition.id().equals("master_angler") && cooldown == 12) cooldown = d.cooldown();
            }
            result.put(definition.id(), new FusionTuning(section.getBoolean("enabled", d.enabled()),
                    section.getInt("extra-levels", d.extraLevels()), cooldown, chance, section.getDouble("power", d.power())));
        }
        ConfigurationSection fusions = yaml.getConfigurationSection("fusions");
        if (yaml.contains("fusions") && fusions == null) throw new IllegalArgumentException("fusions must be a section");
        if (fusions != null) for (String key : fusions.getKeys(false)) if (!result.containsKey(key)) throw new IllegalArgumentException("Unknown fusion: " + key);
        return new FusionSettings(yaml.getBoolean("allow-pvp-abilities", false), new HashSet<>(yaml.getStringList("disabled-worlds")), result, Discovery.read(yaml));
    }
    public static FusionSettings loadAndMigrate(File file, Collection<FusionDefinition> definitions) throws Exception {
        FusionSettings settings = load(file, definitions);
        YamlConfiguration old = new YamlConfiguration(); old.load(file);
        int version = old.getInt("config-version", 1);
        if (version == 2 && settings.tunings().keySet().stream().allMatch(id -> old.contains("fusions." + id))) return settings;
        YamlConfiguration migrated = version == 2 ? old : new YamlConfiguration();
        migrated.set("config-version", 2); migrated.set("allow-pvp-abilities", settings.pvp()); migrated.set("disabled-worlds", new ArrayList<>(settings.disabledWorlds()));
        settings.discovery().write(migrated);
        settings.tunings().forEach((id, t) -> {
            String p = "fusions." + id + ".";
            migrated.set(p + "enabled", t.enabled()); migrated.set(p + "extra-levels", t.extraLevels());
            migrated.set(p + "cooldown-seconds", t.cooldown()); migrated.set(p + "chance", t.chance()); migrated.set(p + "power", t.power());
        });
        Path original = file.toPath(), backup = original.resolveSibling(file.getName() + ".v" + version + "-backup-" + UUID.randomUUID());
        Files.copy(original, backup, StandardCopyOption.COPY_ATTRIBUTES);
        Path temporary = Files.createTempFile(original.toAbsolutePath().getParent(), "fusion-config-", ".tmp");
        try {
            migrated.save(temporary.toFile());
            try { Files.move(temporary, original, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, original, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
        return settings;
    }
}
