package org.leap.enchantmentfusion.model;

public enum Equipment {
    SWORD, BOW, CROSSBOW, PICKAXE, TOOL, ARMOR, BOOTS, TRIDENT, MACE, FISHING_ROD, HELMET, AXE, HOE, SHOVEL, GUARD;

    public String label() {
        return switch (this) {
            case SWORD -> "Swords";
            case BOW -> "Bows";
            case CROSSBOW -> "Crossbow";
            case PICKAXE -> "Pickaxes";
            case TOOL -> "Mining tools";
            case ARMOR -> "Armor";
            case BOOTS -> "Boots";
            case TRIDENT -> "Tridents";
            case MACE -> "Mace";
            case FISHING_ROD -> "Fishing rods";
            case HELMET -> "Helmets";
            case AXE -> "Axes";
            case SHOVEL -> "Shovels";
            case HOE -> "Hoes";
            case GUARD -> "Shield or Elytra";
        };
    }

    public boolean accepts(String material) {
        return switch (this) {
            case SWORD -> material.endsWith("_SWORD");
            case PICKAXE -> material.endsWith("_PICKAXE");
            case TOOL -> material.endsWith("_PICKAXE") || material.endsWith("_AXE")
                    || material.endsWith("_SHOVEL") || material.endsWith("_HOE");
            case ARMOR -> material.endsWith("_HELMET") || material.endsWith("_CHESTPLATE")
                    || material.endsWith("_LEGGINGS") || material.endsWith("_BOOTS");
            case BOOTS -> material.endsWith("_BOOTS");
            case HELMET -> material.endsWith("_HELMET");
            case AXE, HOE, SHOVEL -> material.endsWith("_" + name());
            case GUARD -> material.equals("SHIELD") || material.equals("ELYTRA");
            default -> name().equals(material);
        };
    }
}
