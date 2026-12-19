package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.entity.ClusterBombletEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Reworked v4.0.0 warhead detonation handler integrating:
 * - Kinetic impact velocity multiplier (steep high-Mach dives hit harder & punch deeper)
 * - 3-ray cover occlusion (solid walls/bunkers shield from HE/Frag; thermobaric wraps corners)
 * - Directional shaped-charge spalling cone along actual impact velocity vector
 * - Underwater detonation physics (dampens shrapnel, amplifies hydrostatic shockwave + bubble plume)
 * - Ground-level Mach-stem shockwave rings & distant acoustic thunder cues
 */
public final class WarheadEffects {
    private WarheadEffects() {
    }

    /** Backwards-compatible 9-argument entry point using source entity velocity when available. */
    public static void detonate(ServerLevel level, Entity source, @Nullable Entity owner,
                                double x, double y, double z,
                                WarheadType warhead, float platformBaseBlast, float platformBaseDamage) {
        Vec3 vel = source != null ? source.getDeltaMovement() : null;
        detonate(level, source, owner, x, y, z, warhead, platformBaseBlast, platformBaseDamage, vel);
    }

    public static void detonate(ServerLevel level, Entity source, @Nullable Entity owner,
                                double x, double y, double z,
                                WarheadType warhead, float platformBaseBlast, float platformBaseDamage,
                                @Nullable Vec3 impactVelocity) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return;
        }
        WarheadType type = warhead != null ? warhead : WarheadType.HIGH_EXPLOSIVE;
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 origin = new Vec3(x, y, z);

        // Underwater check for hydrostatic shock / shrapnel muffling physics
        BlockPos originBlock = BlockPos.containing(x, y, z);
        boolean underwater = level.getFluidState(originBlock).is(FluidTags.WATER);

        // Kinetic velocity multiplier (reference nominal speed ~1.35 blocks/tick)
        double impactSpeed = impactVelocity != null ? impactVelocity.length() : 0.0D;
        float kineticMult = (type == WarheadType.SMOKE_SCREEN || impactSpeed < 0.2D)
                ? 1.0F
                : AeroFlightSolver.computeKineticMultiplier(impactSpeed, 1.35D);

        double damageRadius = Math.max(platformBaseBlast + 1.5D, type.damageRadius);
        if (kineticMult > 1.15F) {
            damageRadius *= (1.0D + (kineticMult - 1.15D) * 0.25D);
        }
        float maxDamage = platformBaseDamage * type.damageScale * kineticMult;

        // Underwater explosions transmit stronger hydrostatic pressure shockwaves to submerged targets
        if (underwater && type != WarheadType.SMOKE_SCREEN && type != WarheadType.FRAGMENTATION) {
            maxDamage *= 1.12F;
            damageRadius *= 1.10D;
        }

        // Thermobaric enclosed overpressure check (caves, bunkers, tunnels, interior rooms)
        boolean enclosedSpace = false;
        if (type == WarheadType.THERMOBARIC) {
            boolean underRoof = !level.canSeeSky(originBlock.above());
            int solidCount = 0;
            for (BlockPos p : BlockPos.betweenClosed(originBlock.offset(-4, 0, -4), originBlock.offset(4, 5, 4))) {
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    solidCount++;
                    if (solidCount >= 18) {
                        break;
                    }
                }
            }
            if (underRoof || solidCount >= 18) {
                enclosedSpace = true;
                maxDamage *= underRoof && solidCount >= 18 ? 1.75F : 1.55F;
                damageRadius *= 1.32D;
            }
        }

        AABB area = new AABB(x - damageRadius, y - damageRadius, z - damageRadius,
                x + damageRadius, y + damageRadius, z + damageRadius);

        boolean wrapsCorners = (type == WarheadType.THERMOBARIC);
        DamageSource strikeSource = ModDamageTypes.resolveForDetonation(level, source, owner, type);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!target.isAlive()) continue;
            double dist = Math.sqrt(target.distanceToSqr(x, y, z));
            if (dist > damageRadius) continue;

            double falloff = 1.0D - (dist / (damageRadius + 1.0D));
            double coverFactor = type == WarheadType.SMOKE_SCREEN
                    ? 1.0D
                    : BallisticsOverpressure.computeCoverTransmission(level, origin, target, wrapsCorners);
            float damage = Math.max(1.5F, (float) (maxDamage * falloff * coverFactor));

            if (type == WarheadType.SMOKE_SCREEN) {
                target.hurt(strikeSource, Math.min(3.0F, damage));
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 220, 0, false, false));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 240, 1, false, false));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 180, 1, false, false));
                if (target.hasEffect(MobEffects.GLOWING)) {
                    target.removeEffect(MobEffects.GLOWING);
                }
            } else if (type.armorPiercing && dist <= 5.5D) {
                // Shaped charge jet partially bypasses heavy armor & cover along core
                float jetFactor = (float) Math.max(0.55D, coverFactor);
                float apDamage = Math.max(2.0F, (float) (maxDamage * falloff * jetFactor));
                target.hurt(strikeSource, apDamage * 0.65F);
                if (target.isAlive()) {
                    target.invulnerableTime = 0;
                    target.hurt(level.damageSources().magic(), apDamage * 0.45F);
                }
                BallisticsOverpressure.applyBlastImpulse(target, origin, damageRadius, 0.95D * kineticMult, jetFactor);
            } else {
                target.hurt(strikeSource, damage);
                if (type == WarheadType.THERMOBARIC) {
                    double impulseStrength = (enclosedSpace ? 2.25D : 1.45D) * Math.min(1.4D, kineticMult);
                    BallisticsOverpressure.applyBlastImpulse(target, origin, damageRadius, impulseStrength, coverFactor);
                    if (!underwater) {
                        target.setSecondsOnFire(enclosedSpace ? 14 : 10);
                    }
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, enclosedSpace ? 260 : 180, 0, false, false));
                    target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, enclosedSpace ? 220 : 140, 1, false, false));
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 180, 1, false, false));
                } else {
                    double impulseStrength = Mth.clamp(platformBaseBlast * 0.14D * kineticMult, 0.35D, 1.85D);
                    BallisticsOverpressure.applyBlastImpulse(target, origin, damageRadius, impulseStrength, coverFactor);
                }
            }
        }

        // Shaped-charge armor-piercing core breach + directional spalling jet along impact velocity
        if (type.armorPiercing) {
            int breachRadius = platformBaseBlast >= 7.0F ? 2 : 1;
            float maxHardness = kineticMult >= 1.3F ? 75.0F : 60.0F;
            for (BlockPos pos : BlockPos.betweenClosed(
                    originBlock.offset(-breachRadius, -breachRadius, -breachRadius),
                    originBlock.offset(breachRadius, breachRadius, breachRadius))) {
                if (pos.distSqr(originBlock) > (double) (breachRadius * breachRadius) + 0.5D) continue;
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;
                float destroySpeed = state.getDestroySpeed(level, pos);
                if (destroySpeed >= 0.0F && destroySpeed <= maxHardness) {
                    level.destroyBlock(pos.immutable(), false, owner);
                }
            }
            if (impactVelocity != null && impactVelocity.lengthSqr() > 0.16D) {
                int jetDepth = Math.min(7, 3 + (int) Math.round(platformBaseBlast * 0.25F * kineticMult));
                BallisticsOverpressure.breachDirectionalCone(level, owner, origin, impactVelocity, jetDepth, maxHardness);
            }
            CombatVfx.sendLongRange(level, ParticleTypes.FLAME, x, y, z, lowPower ? 10 : 24, 0.45D, 0.45D, 0.45D, 0.14D);
        } else if (kineticMult >= 1.45F && platformBaseBlast >= 7.5F && impactVelocity != null
                && type == WarheadType.HIGH_EXPLOSIVE) {
            // High-Mach kinetic bunker-buster penetration crater extension (ballistic/hypersonic/KAB)
            BallisticsOverpressure.breachDirectionalCone(level, owner, origin, impactVelocity, 3, 52.0F);
        }

        // Thermobaric fuel-air flash, expanding shockwave ring, and secondary ground ignition
        if (type == WarheadType.THERMOBARIC) {
            if (!underwater) {
                int igniteRad = enclosedSpace ? 5 : 3;
                for (BlockPos pos : BlockPos.betweenClosed(originBlock.offset(-igniteRad, -1, -igniteRad), originBlock.offset(igniteRad, 3, igniteRad))) {
                    if (pos.distSqr(originBlock) <= igniteRad * igniteRad && level.getBlockState(pos).isAir()
                            && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
                        if (level.random.nextFloat() < (enclosedSpace ? 0.55F : 0.42F)) {
                            level.setBlockAndUpdate(pos.immutable(), Blocks.FIRE.defaultBlockState());
                        }
                    }
                }
            }
            int ringSteps = lowPower ? 16 : 32;
            double ringSpeed = enclosedSpace ? 0.78D : 0.56D;
            BallisticsOverpressure.spawnShockwaveRing(level, x, y + 0.25D, z, 1.4D, ringSteps, ParticleTypes.FLAME, ringSpeed);
            BallisticsOverpressure.spawnShockwaveRing(level, x, y + 0.1D, z, 1.8D, ringSteps / 2, ParticleTypes.CLOUD, ringSpeed * 0.75D);
            CombatVfx.sendLongRange(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y + 0.8D, z, lowPower ? 20 : 52, 2.2D, 1.4D, 2.2D, 0.09D);
            CombatVfx.sendLongRange(level, ParticleTypes.FLAME, x, y + 0.6D, z, lowPower ? 28 : 72, 2.6D, 1.6D, 2.6D, 0.24D);
            CombatVfx.sendLongRange(level, ParticleTypes.LAVA, x, y + 0.5D, z, lowPower ? 10 : 28, 1.8D, 1.1D, 1.8D, 0.18D);
            level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 4.8F, enclosedSpace ? 0.46F : 0.60F);
        }

        // Fragmentation shrapnel burst (heavily muffled if detonated underwater)
        if (type.shrapnelCount > 0) {
            int rawCount = underwater ? Math.max(3, type.shrapnelCount / 4) : type.shrapnelCount;
            int count = lowPower ? Math.max(4, rawCount / 2) : rawCount;
            float fragSpeedBase = underwater ? 0.9F : (2.3F * Math.min(1.3F, kineticMult));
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
                fragment.setBaseDamage(4.5D * Math.min(1.4D, kineticMult));
                fragment.setCritArrow(true);
                fragment.pickup = AbstractArrow.Pickup.DISALLOWED;
                fragment.shoot(dir.x, dir.y, dir.z, fragSpeedBase + random.nextFloat() * 0.8F, 2.0F);
                level.addFreshEntity(fragment);
            }
            CombatVfx.sendLongRange(level, ParticleTypes.FLASH, x, y + 0.25D, z, 1, 0, 0, 0, 0);
            CombatVfx.sendLongRange(level, ParticleTypes.CRIT, x, y + 0.2D, z, lowPower ? 12 : 28, 0.8D, 0.6D, 0.8D, 0.45D);
        }

        // Cluster airburst dispersal into ballistic submunitions across open terrain
        if (type == WarheadType.CLUSTER) {
            int bomblets = lowPower ? 12 : 22;
            double burstY = y + 3.5D;
            BlockPos checkHigh = BlockPos.containing(x, y + 6.0D, z);
            if (level.getBlockState(checkHigh).getCollisionShape(level, checkHigh).isEmpty()) {
                burstY = y + 6.0D;
            }
            RandomSource rand = level.random;
            float subBlast = Math.max(1.6F, Math.min(2.4F, 1.55F + platformBaseBlast * 0.08F));
            float subDmg = Math.max(10.0F, platformBaseDamage * 0.34F * Math.min(1.25F, kineticMult));
            // Inherit a fraction of carrier forward horizontal velocity for realistic forward dispersion ellipse
            Vec3 carryVel = impactVelocity != null
                    ? new Vec3(impactVelocity.x * 0.18D, 0.0D, impactVelocity.z * 0.18D)
                    : Vec3.ZERO;

            for (int i = 0; i < bomblets; i++) {
                double ringAngle = ((i * Math.PI * 2.0D) / bomblets) + (rand.nextDouble() - 0.5D) * 0.35D;
                double tier = (i % 3 == 0) ? 0.32D : ((i % 3 == 1) ? 0.68D : 1.05D);
                double horizSpeed = (0.28D + tier * 0.58D) * (0.85D + rand.nextDouble() * 0.3D);
                double vy = 0.28D + rand.nextDouble() * 0.42D;
                Vec3 vel = new Vec3(Math.cos(ringAngle) * horizSpeed, vy, Math.sin(ringAngle) * horizSpeed).add(carryVel);
                Vec3 spawn = new Vec3(x + Math.cos(ringAngle) * 0.7D, burstY, z + Math.sin(ringAngle) * 0.7D);
                ClusterBombletEntity bomblet = new ClusterBombletEntity(level, owner, spawn, vel, subBlast, subDmg);
                level.addFreshEntity(bomblet);
            }

            CombatVfx.sendLongRange(level, ParticleTypes.FLASH, x, burstY, z, 2, 0.3D, 0.2D, 0.3D, 0.0D);
            CombatVfx.sendLongRange(level, ParticleTypes.EXPLOSION_EMITTER, x, burstY, z, 1, 0.4D, 0.2D, 0.4D, 0.0D);
            CombatVfx.sendLongRange(level, ParticleTypes.CLOUD, x, burstY, z, lowPower ? 18 : 40, 2.2D, 0.8D, 2.2D, 0.14D);
            CombatVfx.sendLongRange(level, ParticleTypes.FLAME, x, burstY, z, lowPower ? 14 : 30, 1.5D, 0.6D, 1.5D, 0.22D);
            CombatVfx.sendLongRange(level, ParticleTypes.CRIT, x, burstY, z, lowPower ? 10 : 24, 1.8D, 0.5D, 1.8D, 0.48D);
            level.playSound(null, x, burstY, z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3.6F, 0.65F);
            level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 2.4F, 1.35F);
        }

        // Persistent aerosol / thermal smoke screen dome (breaks laser lock & blinds FLIR thermal cameras)
        if (type == WarheadType.SMOKE_SCREEN) {
            float cloudRadius = Math.min(16.0F, Math.max(ThermalSmokeCloudEntity.DEFAULT_RADIUS, 8.5F + platformBaseBlast * 0.55F));
            int durationTicks = ThermalSmokeCloudEntity.DEFAULT_DURATION + (platformBaseBlast >= 7.0F ? 120 : 0);
            ThermalSmokeCloudEntity cloud = new ThermalSmokeCloudEntity(level, x, y, z, cloudRadius, durationTicks);
            level.addFreshEntity(cloud);

            CombatVfx.spawnSmokeScreenInit(level, x, y, z, cloudRadius);
            int smokeCount = lowPower ? 12 : 24;
            CombatVfx.sendLongRange(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y + 0.5D, z, smokeCount, 3.6D, 1.4D, 3.6D, 0.04D);
            level.playSound(null, x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.8F, 0.68F);

            int rad = 7;
            for (BlockPos p : BlockPos.betweenClosed(originBlock.offset(-rad, -2, -rad), originBlock.offset(rad, 4, rad))) {
                if (level.getBlockState(p).is(Blocks.FIRE)) {
                    level.setBlockAndUpdate(p.immutable(), Blocks.AIR.defaultBlockState());
                }
            }
        }

        float finalBlast;
        Level.ExplosionInteraction interaction;
        if (type == WarheadType.SMOKE_SCREEN) {
            finalBlast = 1.0F;
            interaction = Level.ExplosionInteraction.NONE;
        } else if (type == WarheadType.FRAGMENTATION) {
            finalBlast = Math.min(3.2F, Math.max(1.6F, platformBaseBlast * type.blastScale));
            interaction = Level.ExplosionInteraction.MOB;
        } else if (type == WarheadType.CLUSTER) {
            finalBlast = Math.min(3.4F, Math.max(1.8F, platformBaseBlast * type.blastScale));
            interaction = Level.ExplosionInteraction.MOB;
        } else if (type == WarheadType.THERMOBARIC) {
            finalBlast = Math.max(platformBaseBlast * type.blastScale, type.blastRadius * (enclosedSpace ? 1.18F : 0.92F));
            finalBlast *= Mth.clamp(0.92F + (kineticMult - 1.0F) * 0.25F, 0.90F, 1.25F);
            interaction = Level.ExplosionInteraction.TNT;
        } else {
            finalBlast = Math.max(platformBaseBlast * type.blastScale,
                    type == WarheadType.HIGH_EXPLOSIVE ? Math.max(platformBaseBlast, type.blastRadius * 0.85F) : platformBaseBlast * 0.8F);
            finalBlast *= Mth.clamp(0.92F + (kineticMult - 1.0F) * 0.30F, 0.90F, 1.32F);
            interaction = Level.ExplosionInteraction.TNT;
        }

        // Ground Mach-stem dust shockwave ring & underwater bubble geyser for heavy blasts
        if (underwater && type != WarheadType.SMOKE_SCREEN) {
            CombatVfx.sendLongRange(level, ParticleTypes.BUBBLE, x, y + 0.5D, z, lowPower ? 24 : 56, 2.6D, 2.2D, 2.6D, 0.28D);
            CombatVfx.sendLongRange(level, ParticleTypes.SPLASH, x, y + 1.4D, z, lowPower ? 20 : 48, 2.2D, 1.8D, 2.2D, 0.45D);
        } else if (finalBlast >= 5.2F && type != WarheadType.SMOKE_SCREEN) {
            int ringSteps = lowPower ? 14 : 28;
            double speed = Mth.clamp(finalBlast * 0.055D, 0.28D, 0.78D);
            BallisticsOverpressure.spawnShockwaveRing(level, x, y, z, 1.2D, ringSteps, ParticleTypes.CLOUD, speed);
            if (finalBlast >= 9.0F && !lowPower) {
                BallisticsOverpressure.spawnShockwaveRing(level, x, y + 0.45D, z, 1.6D, 22, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, speed * 0.62D);
            }
        }

        if (type != WarheadType.SMOKE_SCREEN) {
            CombatVfx.spawnWarheadDetonation(level, x, y, z, finalBlast, type == WarheadType.THERMOBARIC, underwater);
            BallisticsOverpressure.shatterFragileBlocks(level, owner, origin, finalBlast);

            UUID attackerOwner = owner != null ? owner.getUUID()
                    : (source != null ? TargetClassifier.getOwnerUUID(source) : null);
            if (source instanceof HarmMissileEntity) {
                BallisticHitEngine.applyRadiationDisruption(level, origin, 18.0D, attackerOwner, 340);
            } else if (source instanceof HaropDroneEntity) {
                BallisticHitEngine.applyRadiationDisruption(level, origin, 15.0D, attackerOwner, 280);
            } else if (type == WarheadType.THERMOBARIC || type.armorPiercing) {
                BallisticHitEngine.applyRadiationDisruption(level, origin, 8.5D, attackerOwner, 100);
            }
        }

        level.explode(source, strikeSource, null, x, y, z, finalBlast, false, interaction);
        if (type != WarheadType.SMOKE_SCREEN) {
            BallisticsOverpressure.fractureReinforcedConcrete(level, owner, origin, finalBlast, type.armorPiercing);
        }
    }
}
