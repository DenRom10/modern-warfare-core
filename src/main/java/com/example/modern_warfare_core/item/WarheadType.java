package com.example.modern_warfare_core.item;

public enum WarheadType {
    HIGH_EXPLOSIVE("high_explosive", 9.0F, 12.0F),
    FRAGMENTATION("fragmentation", 6.0F, 16.0F),
    SHAPED_CHARGE("shaped_charge", 7.5F, 8.0F);

    public final String id;
    public final float blastRadius;
    public final float damageRadius;

    WarheadType(String id, float blastRadius, float damageRadius) {
        this.id = id;
        this.blastRadius = blastRadius;
        this.damageRadius = damageRadius;
    }
}
