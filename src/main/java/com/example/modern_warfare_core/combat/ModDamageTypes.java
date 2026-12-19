package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Custom Forge 1.20.1 data-driven damage types for distinct killfeed / death messages.
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> MISSILE_STRIKE = ResourceKey.create(
            Registries.DAMAGE_TYPE, new ResourceLocation(ModernWarfareCore.MOD_ID, "missile_strike"));
    public static final ResourceKey<DamageType> DRONE_STRIKE = ResourceKey.create(
            Registries.DAMAGE_TYPE, new ResourceLocation(ModernWarfareCore.MOD_ID, "drone_strike"));
    public static final ResourceKey<DamageType> FLAK_SHRAPNEL = ResourceKey.create(
            Registries.DAMAGE_TYPE, new ResourceLocation(ModernWarfareCore.MOD_ID, "flak_shrapnel"));
    public static final ResourceKey<DamageType> THERMOBARIC_BLAST = ResourceKey.create(
            Registries.DAMAGE_TYPE, new ResourceLocation(ModernWarfareCore.MOD_ID, "thermobaric_blast"));

    private ModDamageTypes() {
    }

    public static DamageSource create(ServerLevel level, ResourceKey<DamageType> key,
                                      @Nullable Entity direct, @Nullable Entity causing) {
        Optional<Holder.Reference<DamageType>> holder = level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolder(key);
        if (holder.isPresent()) {
            return new DamageSource(holder.get(), direct, causing);
        }
        return level.damageSources().explosion(direct, causing);
    }

    public static DamageSource resolveForDetonation(ServerLevel level, @Nullable Entity source,
                                                    @Nullable Entity owner, @Nullable WarheadType warhead) {
        if (warhead == WarheadType.THERMOBARIC) {
            return create(level, THERMOBARIC_BLAST, source, owner);
        }
        if (source instanceof AbstractOwaDroneEntity
                || source instanceof FpvDroneEntity
                || source instanceof LancetDroneEntity
                || source instanceof VampireBomberEntity
                || source instanceof SeaDroneEntity
                || source instanceof ReconDroneEntity) {
            return create(level, DRONE_STRIKE, source, owner);
        }
        return create(level, MISSILE_STRIKE, source, owner);
    }
}
