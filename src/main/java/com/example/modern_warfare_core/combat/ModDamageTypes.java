package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModernWarfareCore;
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
 * Custom datapack-backed DamageTypes for Modern Warfare Core (Minecraft 1.20.1).
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> WARHEAD_BLAST = key("warhead_blast");
    public static final ResourceKey<DamageType> THERMOBARIC = key("thermobaric");
    public static final ResourceKey<DamageType> SHAPED_CHARGE = key("shaped_charge");
    public static final ResourceKey<DamageType> SHRAPNEL = key("shrapnel");

    private ModDamageTypes() {
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(ModernWarfareCore.MOD_ID, name));
    }

    public static DamageSource create(ServerLevel level, ResourceKey<DamageType> key,
                                      @Nullable Entity direct, @Nullable Entity attacker) {
        Optional<Holder.Reference<DamageType>> holder = level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolder(key);
        if (holder.isPresent()) {
            return new DamageSource(holder.get(), direct, attacker);
        }
        return level.damageSources().explosion(direct, attacker);
    }
}
