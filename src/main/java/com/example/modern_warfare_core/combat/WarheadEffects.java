package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public final class WarheadEffects {
    private WarheadEffects() {
    }

    public static void detonate(ServerLevel level, Entity source, @Nullable Entity owner,
                                double x, double y, double z,
                                WarheadType warhead, float platformBaseBlast, float platformBaseDamage) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return;
        }
        WarheadType type = warhead != null ? warhead : WarheadType.HIGH_EXPLOSIVE;
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();

        double damageRadius = Math.max(platformBaseBlast + 1.5D, type.damageRadius);
        float maxDamage = platformBaseDamage * type.damageScale;

        AABB area = new AABB(x - damageRadius, y - damageRadius, z - damageRadius,
                x + damageRadius, y + damageRadius, z + damageRadius);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!target.isAlive()) continue;
            double dist = Math.sqrt(target.distanceToSqr(x, y, z));
            if (dist > damageRadius) continue;

            double falloff = 1.0D - (dist / (damageRadius + 1.0D));
            float damage = Math.max(4.0F, (float) (maxDamage * falloff));

            if (type.armorPiercing && dist <= 5.0D) {
                // Shaped charge jet partially bypasses heavy armor
                target.hurt(level.damageSources().explosion(source, owner), damage * 0.65F);
                if (target.isAlive()) {
                    target.invulnerableTime = 0;
                    target.hurt(level.damageSources().magic(), damage * 0.45F);
                }
            } else {
                target.hurt(level.damageSources().explosion(source, owner), damage);
            }
        }

        if (type.armorPiercing) {
            // Breach reinforced/hard blocks (e.g. obsidian) in a tight focal core, never bedrock
            BlockPos center = BlockPos.containing(x, y, z);
            int breachRadius = platformBaseBlast >= 7.0F ? 2 : 1;
            for (BlockPos pos : BlockPos.betweenClosed(
                    center.offset(-breachRadius, -breachRadius, -breachRadius),
                    center.offset(breachRadius, breachRadius, breachRadius))) {
                if (pos.distSqr(center) > (double) (breachRadius * breachRadius) + 0.5D) continue;
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;
                float destroySpeed = state.getDestroySpeed(level, pos);
                if (destroySpeed >= 0.0F && destroySpeed <= 60.0F) {
                    level.destroyBlock(pos.immutable(), false, owner);
                }
            }
            level.sendParticles(ParticleTypes.FLAME, x, y, z, lowPower ? 10 : 24, 0.45D, 0.45D, 0.45D, 0.14D);
        }

        if (type.shrapnelCount > 0) {
            int count = lowPower ? Math.max(6, type.shrapnelCount / 2) : type.shrapnelCount;
            RandomSource random = level.random;
            for (int i = 0; i < count; i++) {
                double theta = random.nextDouble() * Math.PI * 2.0D;
                double phi = (random.nextDouble() - 0.25D) * Math.PI * 0.65D;
                Vec3 dir = new Vec3(
                        Math.cos(theta) * Math.cos(phi),
                        Math.sin(phi),
                        Math.sin(theta) * Math.cos(phi)
                ).normalize();
                Arrow fragment = new Arrow(level, x + dir.x * 0.4D, y + 0.3D + dir.y * 0.4D, z + dir.z * 0.4D);
                if (owner != null) {
                    fragment.setOwner(owner);
                }
                fragment.setBaseDamage(4.5D);
                fragment.setCritArrow(true);
                fragment.pickup = AbstractArrow.Pickup.DISALLOWED;
                fragment.shoot(dir.x, dir.y, dir.z, 2.3F + random.nextFloat() * 0.8F, 2.0F);
                level.addFreshEntity(fragment);
            }
            level.sendParticles(ParticleTypes.CRIT, x, y + 0.2D, z, lowPower ? 12 : 28, 0.8D, 0.6D, 0.8D, 0.45D);
        }

        float finalBlast;
        if (type == WarheadType.FRAGMENTATION) {
            finalBlast = Math.min(3.0F, Math.max(1.6F, platformBaseBlast * type.blastScale));
        } else {
            finalBlast = Math.max(platformBaseBlast * type.blastScale,
                    type == WarheadType.HIGH_EXPLOSIVE ? Math.max(platformBaseBlast, type.blastRadius * 0.85F) : platformBaseBlast * 0.8F);
        }

        Level.ExplosionInteraction interaction = type == WarheadType.FRAGMENTATION
                ? Level.ExplosionInteraction.MOB
                : Level.ExplosionInteraction.TNT;

        level.explode(source, x, y, z, finalBlast, interaction);
    }
}
