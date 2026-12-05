package com.example.modern_warfare_core.item;

public enum WarheadType {
    HIGH_EXPLOSIVE("high_explosive", 9.0F, 12.0F, 1.0F, 1.15F, 0, false),
    FRAGMENTATION("fragmentation", 2.4F, 18.0F, 0.45F, 1.05F, 14, false),
    SHAPED_CHARGE("shaped_charge", 6.0F, 8.5F, 0.78F, 1.85F, 0, true);

    public final String id;
    public final float blastRadius;
    public final float damageRadius;
    public final float blastScale;
    public final float damageScale;
    public final int shrapnelCount;
    public final boolean armorPiercing;

    WarheadType(String id, float blastRadius, float damageRadius, float blastScale,
                float damageScale, int shrapnelCount, boolean armorPiercing) {
        this.id = id;
        this.blastRadius = blastRadius;
        this.damageRadius = damageRadius;
        this.blastScale = blastScale;
        this.damageScale = damageScale;
        this.shrapnelCount = shrapnelCount;
        this.armorPiercing = armorPiercing;
    }

    public String getTranslationKey() {
        return "item.modern_warfare_core." + id + "_warhead";
    }

    public static WarheadType fromNameOrDefault(String name, WarheadType fallback) {
        if (name == null || name.isEmpty()) return fallback;
        try {
            return valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}
