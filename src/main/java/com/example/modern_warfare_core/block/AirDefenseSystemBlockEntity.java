package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.FlakTracerEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * BlockEntity powering the 4 real-world air defense systems:
 * MIM-104 Patriot PAC-3, IRIS-T SLM (VLS), C-RAM Phalanx CIWS, and NASAMS-3.
 * Extends AirDefenseTurretBlockEntity for full native compatibility with Command Center,
 * SEAD missiles (HARM / Harop), thermal FLIR rendering, and interceptor kill attribution.
 */
public class AirDefenseSystemBlockEntity extends AirDefenseTurretBlockEntity {
    public static final double PHALANX_MUZZLE_SPEED = 3.65D;
    public static final int PHALANX_BOX_REFILL = 40;

    private final AirDefenseSystemType systemType;
    private int burstLeft = 0;
    private int shotCounter = 0;
    private int lastClientShotCounter = 0;
    private int lastFiredCell = 0;

    // Smoothly interpolated client-only animation states
    public float deployProgress = 1.0F;
    public float prevDeployProgress = 1.0F;
    public float hatchOpen = 0.0F;
    public float prevHatchOpen = 0.0F;
    public float recoil = 0.0F;
    public float prevRecoil = 0.0F;
    public float barrelSpin = 0.0F;
    public float prevBarrelSpin = 0.0F;
    public float barrelSpinVel = 0.0F;
    public float eoRadarAngle = 0.0F;
    public float prevEoRadarAngle = 0.0F;
    public int muzzleFlashTicks = 0;

    public AirDefenseSystemBlockEntity(AirDefenseSystemType systemType, BlockPos pos, BlockState state) {
        super(systemType.getBlockEntityType(), pos, state);
        this.systemType = systemType;
        this.targetPitch = systemType.idlePitchDeg;
        this.clientPitch = systemType.idlePitchDeg;
        this.prevClientPitch = systemType.idlePitchDeg;
        this.deployProgress = systemType.isVerticalLaunch() ? 0.15F : 1.0F;
        this.prevDeployProgress = this.deployProgress;
    }

    public AirDefenseSystemType getSystemType() {
        return systemType;
    }

    @Override
    public int getMaxAmmoCapacity() {
        return systemType.maxAmmo;
    }

    @Override
    public double getBaseScanRadiusValue() {
        return systemType.baseScanRadius;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return systemType.nodeType;
    }

    public int getLastFiredCell() {
        return lastFiredCell;
    }

    public void recordGunIntercept() {
        this.interceptCount++;
        this.setChanged();
        syncToClients();
    }

    public void serviceWithRepairKit() {
        ensureAmmoInitialized();
        this.fireCooldown = 0;
        this.burstLeft = 0;
        if (systemType.isGunCiws) {
            this.ammoInPod = Math.min(systemType.maxAmmo, this.ammoInPod + 48);
        } else {
            this.ammoInPod = Math.min(systemType.maxAmmo, this.ammoInPod + 2);
        }
        this.setChanged();
        syncToClients();
    }

    @Override
    public AABB getRenderBoundingBox() {
        return switch (systemType) {
            case PATRIOT -> new AABB(this.worldPosition).inflate(1.9D, 3.0D, 1.9D);
            case IRIS_T -> new AABB(this.worldPosition).inflate(1.8D, 3.2D, 1.8D);
            case PHALANX -> new AABB(this.worldPosition).inflate(1.5D, 2.6D, 1.5D);
            case NASAMS -> new AABB(this.worldPosition).inflate(1.7D, 2.5D, 1.7D);
        };
    }

    public void handleSystemInteract(Player player, InteractionHand hand) {
        ensureAmmoInitialized();
        ItemStack held = player.getItemInHand(hand);
        if (systemType.isGunCiws && held.is(ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get())) {
            if (this.ammoInPod < systemType.maxAmmo) {
                this.ammoInPod = Math.min(systemType.maxAmmo, this.ammoInPod + PHALANX_BOX_REFILL);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                if (this.level != null) {
                    this.level.playSound(null, this.worldPosition, SoundEvents.IRON_DOOR_CLOSE,
                            SoundSource.BLOCKS, 0.7F, 1.55F);
                }
                this.setChanged();
                syncToClients();
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.flak_reloaded",
                        this.ammoInPod, systemType.maxAmmo).withStyle(ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.flak_full",
                        this.ammoInPod, systemType.maxAmmo).withStyle(ChatFormatting.YELLOW), true);
            }
            return;
        }
        boolean canModify = this.ownerUUID == null
                || (this.level != null && TargetClassifier.isOwnerFriendly(this.level, this.ownerUUID, player.getUUID()));
        if (!player.isShiftKeyDown() && canModify) {
            cycleMode();
        }
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.ads_status",
                Component.translatable(systemType.getBlockTranslationKey()),
                Component.translatable(this.mode.translationKey),
                systemType.ammoLabel, this.ammoInPod, systemType.maxAmmo, this.interceptCount), true);
    }

    public static void clientSystemTick(Level level, BlockPos pos, BlockState state, AirDefenseSystemBlockEntity be) {
        be.prevClientYaw = be.clientYaw;
        be.prevClientPitch = be.clientPitch;
        be.prevRadarAngle = be.radarAngle;
        be.prevEoRadarAngle = be.eoRadarAngle;
        be.prevDeployProgress = be.deployProgress;
        be.prevHatchOpen = be.hatchOpen;
        be.prevRecoil = be.recoil;
        be.prevBarrelSpin = be.barrelSpin;

        if (be.muzzleFlashTicks > 0) {
            be.muzzleFlashTicks--;
        }

        // Smooth exponential recoil recovery
        float decay = be.systemType.isGunCiws ? 0.36F : 0.14F;
        be.recoil = Math.max(0.0F, be.recoil - decay);

        boolean active = be.isActive();

        // Hydraulic erection / deployment animation (IRIS-T VLS raises from horizontal to 90° vertical!)
        float targetDeploy = active ? 1.0F : 0.0F;
        float deploySpeed = be.systemType.isVerticalLaunch() ? 0.045F : 0.075F;
        if (be.deployProgress < targetDeploy) {
            be.deployProgress = Math.min(targetDeploy, be.deployProgress + deploySpeed);
        } else if (be.deployProgress > targetDeploy) {
            be.deployProgress = Math.max(targetDeploy, be.deployProgress - deploySpeed);
        }

        // Blast hatches / canister doors open smoothly when tracking a target or right after firing
        float targetHatch = (active && be.deployProgress > 0.85F && (be.hasActiveTarget || be.muzzleFlashTicks > 0)) ? 1.0F : 0.0F;
        be.hatchOpen = Mth.lerp(targetHatch > be.hatchOpen ? 0.28F : 0.11F, be.hatchOpen, targetHatch);
        if (Math.abs(be.hatchOpen - targetHatch) < 0.01F) be.hatchOpen = targetHatch;

        // Auxiliary radar / EO mast spin
        if (active) {
            float radarRate = switch (be.systemType) {
                case PATRIOT -> 5.2F;
                case IRIS_T -> 6.8F;
                case PHALANX -> 11.0F;
                case NASAMS -> 8.4F;
            };
            be.radarAngle = (be.radarAngle + radarRate) % 360.0F;
            be.eoRadarAngle = (be.eoRadarAngle + (be.hasActiveTarget ? 0.0F : 4.2F)) % 360.0F;
        }

        // Phalanx M61A1 Vulcan 6-barrel Gatling spin-up & coast-down rotational inertia
        if (be.systemType.isGunCiws) {
            float desiredSpin = (active && be.hasActiveTarget && be.getAmmoInPod() > 0)
                    ? (be.muzzleFlashTicks > 0 ? 58.0F : 34.0F)
                    : 0.0F;
            be.barrelSpinVel = Mth.lerp(desiredSpin > be.barrelSpinVel ? 0.24F : 0.08F, be.barrelSpinVel, desiredSpin);
            be.barrelSpin = (be.barrelSpin + be.barrelSpinVel) % 360.0F;
        }

        // Azimuth & elevation articulation
        if (be.systemType.isVerticalLaunch()) {
            be.clientPitch = Mth.lerp(be.deployProgress, be.systemType.stowedPitchDeg, be.systemType.idlePitchDeg);
        } else if (!active) {
            be.clientPitch = Mth.lerp(0.08F, be.clientPitch, be.systemType.stowedPitchDeg);
        } else if (be.hasActiveTarget) {
            float diffYaw = Mth.wrapDegrees(be.targetYaw - be.clientYaw);
            float maxStep = be.systemType.slewDegPerTick;
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(diffYaw, -maxStep, maxStep));
            float pitchLerp = be.systemType.isGunCiws ? 0.38F : (be.systemType == AirDefenseSystemType.PATRIOT ? 0.14F : 0.22F);
            be.clientPitch = Mth.lerp(pitchLerp, be.clientPitch, be.targetPitch);
        } else {
            float idleSweep = switch (be.systemType) {
                case PATRIOT -> 0.55F;
                case NASAMS -> 0.95F;
                case PHALANX -> 1.85F;
                default -> 0.0F;
            };
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + idleSweep);
            be.clientPitch = Mth.lerp(0.06F, be.clientPitch, be.systemType.idlePitchDeg);
        }
    }

    public static void serverSystemTick(Level level, BlockPos pos, BlockState state, AirDefenseSystemBlockEntity be) {
        be.ensureAmmoInitialized();
        if (be.fireCooldown > 0) be.fireCooldown--;

        long now = level.getGameTime();
        Iterator<Map.Entry<UUID, Long>> it = be.engagedTargets.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= now) {
                it.remove();
            }
        }

        // Automatic pod / drum regeneration
        int maxAmmo = be.systemType.maxAmmo;
        if (be.ammoInPod < maxAmmo) {
            be.reloadTimer++;
            int interval = (be.ammoInPod == 0 && !be.systemType.isGunCiws)
                    ? (int) Math.round(be.systemType.reloadTicks * 2.2D)
                    : be.systemType.reloadTicks;
            if (be.reloadTimer >= interval) {
                be.reloadTimer = 0;
                be.ammoInPod++;
                be.setChanged();
                if (!be.systemType.isGunCiws || be.ammoInPod % 10 == 0 || be.ammoInPod == maxAmmo) {
                    be.syncToClients();
                }
            }
        } else {
            be.reloadTimer = 0;
        }

        if (!be.isActive()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.burstLeft = 0;
                be.syncToClients();
            }
            return;
        }

        if (!be.hasActiveTarget && ((now + pos.hashCode()) & 3) != 0) {
            return;
        }
        boolean radarBoosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, be.ownerUUID);
        double effectiveRadius = radarBoosted
                ? be.systemType.baseScanRadius * RadarStationBlockEntity.RANGE_MULTIPLIER
                : be.systemType.baseScanRadius;
        Vec3 eye = new Vec3(pos.getX() + 0.5D, pos.getY() + (be.systemType.isVerticalLaunch() ? 1.55D : 1.15D), pos.getZ() + 0.5D);
        AABB searchBox = new AABB(pos).inflate(effectiveRadius);
        List<Entity> candidates = level.getEntitiesOfClass(Entity.class, searchBox,
                e -> be.isValidTarget(level, eye, e));

        if (candidates.isEmpty()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.burstLeft = 0;
                be.syncToClients();
            }
            return;
        }

        Entity target = be.selectPriorityTarget(candidates, eye);
        if (target == null) return;

        if (be.systemType.isGunCiws) {
            be.tickPhalanxGun(level, pos, eye, target, radarBoosted, now);
        } else {
            be.tickSamLauncher(level, pos, eye, target, radarBoosted, now);
        }
    }

    private Entity selectPriorityTarget(List<Entity> candidates, Vec3 eye) {
        if (systemType == AirDefenseSystemType.PATRIOT) {
            // Strategic ABM priority: hypersonic & ballistic first, then cruise missiles, then drones
            return candidates.stream()
                    .min(Comparator
                            .<Entity>comparingInt(e -> this.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                            .thenComparingInt(e -> (e instanceof HypersonicMissileEntity) ? 0
                                    : (e instanceof BallisticMissileEntity ? 1
                                    : (TargetClassifier.isMissile(e) ? 2
                                    : (TargetClassifier.getContactType(e) == TargetClassifier.ContactType.DRONE ? 3 : 4))))
                            .thenComparingDouble(e -> e.distanceToSqr(eye)))
                    .orElse(null);
        }
        if (systemType == AirDefenseSystemType.PHALANX) {
            // Point-defense CIWS priority: closest cheap drones & incoming close missiles first
            return candidates.stream()
                    .min(Comparator
                            .<Entity>comparingInt(e -> TargetClassifier.isCheapDroneThreat(e) ? 0
                                    : (TargetClassifier.isAirThreat(e) ? 1 : 2))
                            .thenComparingDouble(e -> e.distanceToSqr(eye)))
                    .orElse(null);
        }
        // IRIS-T SLM & NASAMS-3: agile missiles/glide bombs first, then drones
        return candidates.stream()
                .min(Comparator
                        .<Entity>comparingInt(e -> this.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                        .thenComparingInt(e -> TargetClassifier.isMissile(e) ? 0
                                : (TargetClassifier.getContactType(e) == TargetClassifier.ContactType.DRONE ? 1 : 2))
                        .thenComparingDouble(e -> e.distanceToSqr(eye)))
                .orElse(null);
    }

    private void tickSamLauncher(Level level, BlockPos pos, Vec3 eye, Entity target, boolean radarBoosted, long now) {
        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = targetCenter.subtract(eye);
        double horiz = Math.hypot(dir.x, dir.z);
        this.targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        if (systemType.isVerticalLaunch()) {
            this.targetPitch = -90.0F;
        } else {
            float rawPitch = (float) (Mth.atan2(-dir.y, horiz) * (180.0D / Math.PI));
            this.targetPitch = Mth.clamp(rawPitch, systemType.minPitchDeg, systemType.maxPitchDeg);
        }
        this.hasActiveTarget = true;

        boolean alreadyTracked = this.engagedTargets.containsKey(target.getUUID());
        if (!alreadyTracked && this.fireCooldown <= 0 && this.ammoInPod > 0) {
            int baseCd = systemType.fireCooldownTicks;
            this.fireCooldown = radarBoosted ? Math.max(4, (int) Math.round(baseCd * 0.78D)) : baseCd;
            this.ammoInPod--;
            this.lastFiredCell = this.ammoInPod;
            this.shotCounter++;
            long lockHold = (systemType == AirDefenseSystemType.PATRIOT) ? 28L : 22L;
            this.engagedTargets.put(target.getUUID(), now + lockHold);

            Vec3 launchDir = systemType.isVerticalLaunch()
                    ? new Vec3(0.0D, 1.0D, 0.0D)
                    : (dir.lengthSqr() > 1.0E-6D ? dir.normalize() : new Vec3(0.0D, 1.0D, 0.0D));
            Vec3 spawnPos = systemType.isVerticalLaunch()
                    ? new Vec3(pos.getX() + 0.5D + ((this.lastFiredCell % 4) - 1.5D) * 0.14D,
                               pos.getY() + 2.05D,
                               pos.getZ() + 0.5D + ((this.lastFiredCell / 4) - 0.5D) * 0.22D)
                    : eye.add(launchDir.scale(0.85D)).add(0.0D, 0.38D, 0.0D);

            InterceptorProjectileEntity interceptor = new InterceptorProjectileEntity(
                    level, spawnPos.x, spawnPos.y, spawnPos.z, target, pos);
            interceptor.setOwnerInfo(this.ownerUUID, this.mode == TurretMode.ALL_AIR);
            interceptor.configureProfile(
                    systemType.speedMultiplier,
                    systemType.accelGMultiplier,
                    systemType.flareSpoofChance,
                    systemType.verticalBoostTicks,
                    systemType.proximityFuseRadius,
                    systemType.missileMaxLifeTicks
            );
            level.addFreshEntity(interceptor);

            if (level instanceof ServerLevel sl) {
                if (systemType.isVerticalLaunch()) {
                    sl.sendParticles(ParticleTypes.FLAME, spawnPos.x, spawnPos.y, spawnPos.z, 10, 0.14D, 0.18D, 0.14D, 0.06D);
                    sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, spawnPos.x, spawnPos.y - 0.15D, spawnPos.z, 10, 0.25D, 0.12D, 0.25D, 0.04D);
                    sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5D, pos.getY() + 0.45D, pos.getZ() + 0.5D, 12, 0.55D, 0.15D, 0.55D, 0.08D);
                } else {
                    float blastStr = (systemType == AirDefenseSystemType.PATRIOT) ? 1.15F : 0.85F;
                    CombatVfx.spawnBackblast(sl, eye.subtract(launchDir.scale(0.55D)), launchDir, blastStr);
                }
                CombatStatsManager.recordLaunch(sl, systemType.ammoLabel);
            }

            if (systemType == AirDefenseSystemType.PATRIOT) {
                level.playSound(null, pos, ModSounds.HEAVY_MISSILE_LAUNCH.get(), SoundSource.BLOCKS, 1.55F, 1.12F);
            } else {
                level.playSound(null, pos, ModSounds.SAM_LAUNCH.get(), SoundSource.BLOCKS, 1.45F,
                        systemType.isVerticalLaunch() ? 1.12F : 1.0F);
            }
            this.setChanged();
            syncToClients();
        } else if (now % 3L == 0L) {
            syncToClients();
        }
    }

    private void tickPhalanxGun(Level level, BlockPos pos, Vec3 eye, Entity target, boolean radarBoosted, long now) {
        Vec3 tPos = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        double dist = tPos.distanceTo(eye);
        double tFlight = dist / PHALANX_MUZZLE_SPEED;
        Vec3 leadPos = tPos.add(target.getDeltaMovement().scale(tFlight * 0.94D))
                .add(0.0D, 0.007D * tFlight * tFlight, 0.0D);

        Vec3 aimVec = leadPos.subtract(eye);
        double horiz = Math.hypot(aimVec.x, aimVec.z);
        this.targetYaw = (float) (Mth.atan2(-aimVec.x, aimVec.z) * (180.0D / Math.PI));
        this.targetPitch = Mth.clamp((float) (Mth.atan2(-aimVec.y, horiz) * (180.0D / Math.PI)),
                systemType.minPitchDeg, systemType.maxPitchDeg);
        this.hasActiveTarget = true;

        // Ultra-fast 6-round 20mm M61A1 Vulcan Gatling bursts
        if (this.fireCooldown <= 0 && this.ammoInPod > 0) {
            if (this.burstLeft <= 0) {
                this.burstLeft = 6;
            }
            this.ammoInPod--;
            this.burstLeft--;
            this.fireCooldown = this.burstLeft > 0 ? 2 : (radarBoosted ? 6 : 9);

            Vec3 dir = aimVec.lengthSqr() > 1.0E-5D ? aimVec.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            double spread = 0.022D;
            Vec3 shotDir = dir.add(
                    (level.random.nextDouble() - 0.5D) * spread,
                    (level.random.nextDouble() - 0.5D) * spread,
                    (level.random.nextDouble() - 0.5D) * spread
            ).normalize();

            Vec3 muzzle = eye.add(dir.scale(1.05D));
            FlakTracerEntity tracer = new FlakTracerEntity(
                    level, muzzle, shotDir.scale(PHALANX_MUZZLE_SPEED), pos, this.ownerUUID,
                    this.mode == TurretMode.ALL_AIR,
                    Math.max(3, (int) Math.round(tFlight) + 1));
            level.addFreshEntity(tracer);

            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.04D, 0.04D, 0.04D, 0.03D);
                sl.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 1, 0.04D, 0.04D, 0.04D, 0.02D);
            }
            level.playSound(null, pos, ModSounds.FLAK_FIRE.get(), SoundSource.BLOCKS,
                    1.25F, 1.46F + (level.random.nextFloat() - 0.5F) * 0.14F);
            this.shotCounter++;
            this.setChanged();
            syncToClients();
        } else if (now % 3L == 0L) {
            syncToClients();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("ShotCounter", this.shotCounter);
        tag.putInt("LastFiredCell", this.lastFiredCell);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("LastFiredCell")) {
            this.lastFiredCell = tag.getInt("LastFiredCell");
        }
        if (tag.contains("ShotCounter")) {
            int synced = tag.getInt("ShotCounter");
            if (this.level != null && this.level.isClientSide && synced != this.lastClientShotCounter) {
                this.recoil = 1.0F;
                this.muzzleFlashTicks = systemType.isGunCiws ? 3 : 8;
            }
            this.shotCounter = synced;
            this.lastClientShotCounter = synced;
        }
    }
}
