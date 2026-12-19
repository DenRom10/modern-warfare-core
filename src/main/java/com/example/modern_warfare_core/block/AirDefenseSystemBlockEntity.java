package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ChaffCountermeasureEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FlakTracerEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.IadsFireControlManager;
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
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * BlockEntity powering the 4 real-world layered air defense systems (v8.0.0):
 * MIM-104 Patriot PAC-3, IRIS-T SLM (VLS), C-RAM Phalanx CIWS, and NASAMS-3.
 * Features networked IADS track publishing, salvo deconfliction, 2nd-order gun lead solving,
 * server-side azimuth/elevation slew & VLS deployment gating, SEAD disruption, and smooth mechanical inertia.
 */
public class AirDefenseSystemBlockEntity extends AirDefenseTurretBlockEntity {
    public static final double PHALANX_MUZZLE_SPEED = 3.65D;
    public static final int PHALANX_BOX_REFILL = 40;

    private final AirDefenseSystemType systemType;
    private int burstLeft = 0;
    private int shotCounter = 0;
    private int lastClientShotCounter = 0;
    private int lastFiredCell = 0;
    private float serverDeployProgress;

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
    public float eoSpinVel = 0.0F;
    public int muzzleFlashTicks = 0;

    public AirDefenseSystemBlockEntity(AirDefenseSystemType systemType, BlockPos pos, BlockState state) {
        super(systemType.getBlockEntityType(), pos, state);
        this.systemType = systemType;
        this.targetPitch = systemType.idlePitchDeg;
        this.serverSlewPitch = systemType.idlePitchDeg;
        this.clientPitch = systemType.idlePitchDeg;
        this.prevClientPitch = systemType.idlePitchDeg;
        this.deployProgress = systemType.isVerticalLaunch() ? 0.15F : 1.0F;
        this.prevDeployProgress = this.deployProgress;
        this.serverDeployProgress = this.deployProgress;
        if (systemType == AirDefenseSystemType.PATRIOT || systemType == AirDefenseSystemType.IRIS_T) {
            this.mode = TurretMode.STRATEGIC_SAM;
        }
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
        this.disableTicks = 0;
        if (systemType.isGunCiws) {
            this.ammoInPod = Math.min(systemType.maxAmmo, this.ammoInPod + 48);
        } else {
            this.ammoInPod = Math.min(systemType.maxAmmo, this.ammoInPod + 2);
        }
        this.setChanged();
        notifyComparator();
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
        if (isRadiationDisabled()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.sead_suppressed",
                    Math.max(1, (this.disableTicks + 19) / 20)).withStyle(ChatFormatting.RED), true);
            return;
        }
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
                notifyComparator();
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

        float decay = be.systemType.isGunCiws ? 0.36F : 0.14F;
        be.recoil = Math.max(0.0F, be.recoil - decay);

        boolean active = be.isActive();

        // Hydraulic erection / deployment animation (IRIS-T VLS raises from horizontal to 90° vertical)
        float targetDeploy = active ? 1.0F : 0.0F;
        float deploySpeed = be.systemType.isVerticalLaunch() ? 0.045F : 0.075F;
        if (be.deployProgress < targetDeploy) {
            be.deployProgress = Math.min(targetDeploy, be.deployProgress + deploySpeed);
        } else if (be.deployProgress > targetDeploy) {
            be.deployProgress = Math.max(targetDeploy, be.deployProgress - deploySpeed);
        }

        // Blast hatches / canister doors open smoothly when tracking or right after firing
        float targetHatch = (active && be.deployProgress > 0.85F && (be.hasActiveTarget || be.muzzleFlashTicks > 0)) ? 1.0F : 0.0F;
        be.hatchOpen = Mth.lerp(targetHatch > be.hatchOpen ? 0.28F : 0.11F, be.hatchOpen, targetHatch);
        if (Math.abs(be.hatchOpen - targetHatch) < 0.01F) be.hatchOpen = targetHatch;

        // Smooth auxiliary radar / EO mast spin inertia (ramps up & coasts down naturally!)
        float targetRadarRate = active ? switch (be.systemType) {
            case PATRIOT -> 5.2F;
            case IRIS_T -> 6.8F;
            case PHALANX -> 11.0F;
            case NASAMS -> 8.4F;
        } : 0.0F;
        be.radarSpinVel = Mth.lerp(active ? 0.12F : 0.05F, be.radarSpinVel, targetRadarRate);
        if (be.radarSpinVel > 0.02F) {
            be.radarAngle = (be.radarAngle + be.radarSpinVel) % 360.0F;
        }

        float targetEoRate = (active && !be.hasActiveTarget) ? 4.2F : 0.0F;
        be.eoSpinVel = Mth.lerp(0.14F, be.eoSpinVel, targetEoRate);
        if (be.eoSpinVel > 0.02F) {
            be.eoRadarAngle = (be.eoRadarAngle + be.eoSpinVel) % 360.0F;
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

        if (be.isRadiationDisabled() && level.getGameTime() % 10L == 0L) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.25D, pos.getZ() + 0.5D, 0.0D, 0.03D, 0.0D);
        }
    }

    public static void serverSystemTick(Level level, BlockPos pos, BlockState state, AirDefenseSystemBlockEntity be) {
        be.ensureAmmoInitialized();
        if (be.fireCooldown > 0) be.fireCooldown--;
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.syncToClients();
            }
        }
        if (be.emconCooldownTicks > 0) {
            be.emconCooldownTicks--;
            if (be.emconCooldownTicks == 0) {
                be.setChanged();
                be.syncToClients();
            }
        }

        long now = level.getGameTime();
        if (!be.systemType.isGunCiws && be.autoEmcon && be.mode != TurretMode.STANDBY && !be.manualEmcon
                && !be.isRadiationDisabled() && !level.hasNeighborSignal(pos)
                && now % 4L == 0L && level instanceof ServerLevel sl) {
            AABB seadBox = new AABB(pos).inflate(220.0D);
            List<Entity> inboundSead = sl.getEntitiesOfClass(Entity.class, seadBox, e -> {
                if (!e.isAlive() || (!(e instanceof HarmMissileEntity) && !(e instanceof HaropDroneEntity))) {
                    return false;
                }
                UUID eOwner = TargetClassifier.getOwnerUUID(e);
                return eOwner == null || !TargetClassifier.isOwnerFriendly(sl, be.ownerUUID, eOwner);
            });
            if (!inboundSead.isEmpty()) {
                if (be.emconCooldownTicks <= 0) {
                    be.emconCooldownTicks = 100;
                    be.hasActiveTarget = false;
                    ChaffCountermeasureEntity.deployBurst(sl, Vec3.atCenterOf(pos).add(0.0D, 1.8D, 0.0D), 4);
                    CombatStatsManager.recordEmconActivation(sl, be.systemType.ammoLabel);
                    be.setChanged();
                    be.notifyComparator();
                    be.syncToClients();
                } else {
                    be.emconCooldownTicks = Math.max(be.emconCooldownTicks, 35);
                }
            }
        }

        boolean active = be.isActive();
        float targetDep = active ? 1.0F : 0.0F;
        float depRate = be.systemType.isVerticalLaunch() ? 0.045F : 0.075F;
        if (be.serverDeployProgress < targetDep) {
            be.serverDeployProgress = Math.min(targetDep, be.serverDeployProgress + depRate);
        } else if (be.serverDeployProgress > targetDep) {
            be.serverDeployProgress = Math.max(targetDep, be.serverDeployProgress - depRate);
        }
        Iterator<Map.Entry<UUID, Long>> it = be.engagedTargets.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= now) {
                it.remove();
            }
        }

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
                be.notifyComparator();
                if (!be.systemType.isGunCiws || be.ammoInPod % 10 == 0 || be.ammoInPod == maxAmmo) {
                    be.syncToClients();
                }
            }
        } else {
            be.reloadTimer = 0;
        }

        if (!active) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.burstLeft = 0;
                be.syncToClients();
            }
            return;
        }

        boolean radarBoosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, be.ownerUUID);
        boolean airCueBoosted = !be.systemType.isGunCiws && !radarBoosted
                && hasAirborneCueingDrone(level, pos, be.ownerUUID, 180.0D);
        double effectiveRadius;
        if (be.systemType.isGunCiws) {
            effectiveRadius = radarBoosted
                    ? be.systemType.baseScanRadius * RadarStationBlockEntity.RANGE_MULTIPLIER
                    : be.systemType.baseScanRadius;
        } else if (radarBoosted) {
            effectiveRadius = be.systemType.baseScanRadius * RadarStationBlockEntity.RANGE_MULTIPLIER;
        } else if (airCueBoosted) {
            effectiveRadius = be.systemType.baseScanRadius;
        } else {
            // Unassisted strategic SAM launcher falls back to degraded autonomous optical/fire-control range
            effectiveRadius = be.systemType.baseScanRadius * 0.65D;
        }

        Vec3 eye = new Vec3(pos.getX() + 0.5D, pos.getY() + (be.systemType.isVerticalLaunch() ? 1.55D : 1.15D), pos.getZ() + 0.5D);
        AABB searchBox = new AABB(pos).inflate(effectiveRadius);
        List<Entity> candidates = level.getEntitiesOfClass(Entity.class, searchBox,
                e -> be.isValidSystemTarget(level, eye, e, radarBoosted, effectiveRadius));

        if (candidates.isEmpty()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.burstLeft = 0;
                be.syncToClients();
            }
            return;
        }

        for (Entity e : candidates) {
            IadsFireControlManager.publishTrack(level, e, be.ownerUUID);
        }

        Entity target = be.selectPriorityTarget(level, candidates, eye, now);
        if (target == null) return;

        if (be.systemType.isGunCiws) {
            be.tickPhalanxGun(level, pos, eye, target, radarBoosted, now);
        } else {
            be.tickSamLauncher(level, pos, eye, target, radarBoosted, now);
        }
    }

    private static boolean hasAirborneCueingDrone(Level level, BlockPos pos, UUID ownerUUID, double radius) {
        AABB box = new AABB(pos).inflate(radius);
        Vec3 center = Vec3.atCenterOf(pos);
        double rSqr = radius * radius;
        for (ReconDroneEntity recon : level.getEntitiesOfClass(ReconDroneEntity.class, box, Entity::isAlive)) {
            if (recon.position().distanceToSqr(center) <= rSqr
                    && (ownerUUID == null || TargetClassifier.isOwnerFriendly(level, ownerUUID, recon.getSyncedOwnerUUID()))) {
                return true;
            }
        }
        for (RelayDroneEntity relay : level.getEntitiesOfClass(RelayDroneEntity.class, box, Entity::isAlive)) {
            if (relay.position().distanceToSqr(center) <= rSqr
                    && (ownerUUID == null || TargetClassifier.isOwnerFriendly(level, ownerUUID, relay.getOwnerUUID()))) {
                return true;
            }
        }
        return false;
    }

    private boolean isValidSystemTarget(Level level, Vec3 eye, Entity entity, boolean radarBoosted, double effectiveRadius) {
        if (!entity.isAlive() || BallisticHitEngine.isCrashingEntity(entity)) return false;

        boolean validType = false;
        if (TargetClassifier.isAirThreat(entity)) {
            if (this.mode == TurretMode.ALL_AIR) {
                validType = true;
            } else if (this.mode == TurretMode.STRATEGIC_SAM) {
                TargetClassifier.ThreatTier tier = TargetClassifier.getThreatTier(entity);
                boolean strategic = tier == TargetClassifier.ThreatTier.HYPERSONIC_ABM
                        || tier == TargetClassifier.ThreatTier.BALLISTIC_ABM
                        || tier == TargetClassifier.ThreatTier.CRUISE_SEAD;
                if (strategic) {
                    UUID targetOwner = TargetClassifier.getOwnerUUID(entity);
                    validType = !TargetClassifier.isOwnerFriendly(level, this.ownerUUID, targetOwner);
                }
            } else {
                UUID targetOwner = TargetClassifier.getOwnerUUID(entity);
                validType = !TargetClassifier.isOwnerFriendly(level, this.ownerUUID, targetOwner);
            }
        } else if (this.mode == TurretMode.TOTAL_DEFENSE) {
            if (entity instanceof Phantom || entity instanceof Ghast || entity instanceof Blaze) {
                validType = true;
            }
        }
        if (!validType) return false;

        // Low-altitude terrain-masked sea-skimmers cut unassisted SAM detection radius to 55%
        if (entity instanceof CruiseMissileEntity cruise && cruise.isTerrainMasked() && !radarBoosted) {
            double maskedRange = effectiveRadius * 0.55D;
            if (eye.distanceToSqr(entity.position()) > maskedRange * maskedRange) {
                return false;
            }
        }

        Vec3 targetCenter = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        HitResult hit = level.clip(new ClipContext(eye, targetCenter, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(targetCenter) < 6.0D) {
            return true;
        }
        // CEC / Link-16 over-the-horizon engagement when backed by active radar fire-control track
        return !this.systemType.isGunCiws && radarBoosted && IadsFireControlManager.getTrack(level, entity.getUUID()) != null;
    }

    private Entity selectPriorityTarget(Level level, List<Entity> candidates, Vec3 eye, long now) {
        if (systemType == AirDefenseSystemType.PATRIOT) {
            return candidates.stream()
                    .min(Comparator
                            .<Entity>comparingInt(e -> IadsFireControlManager.isSaturated(level, e, now) ? 1 : 0)
                            .thenComparingInt(e -> this.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                            .thenComparingInt(TargetClassifier::getThreatPriority)
                            .thenComparingDouble(e -> -IadsFireControlManager.computeThreatScore(e, eye, now)))
                    .orElse(null);
        }
        if (systemType == AirDefenseSystemType.PHALANX) {
            return candidates.stream()
                    .min(Comparator
                            .<Entity>comparingInt(e -> IadsFireControlManager.isSaturated(level, e, now) ? 1 : 0)
                            .thenComparingInt(e -> TargetClassifier.isArtilleryOrCramTarget(e) ? 0
                                    : (TargetClassifier.isAirThreat(e) ? 1 : 2))
                            .thenComparingDouble(e -> -IadsFireControlManager.computeThreatScore(e, eye, now)))
                    .orElse(null);
        }
        // IRIS-T SLM & NASAMS-3: agile cruise/SEAD/glide missiles first, then drones, then ABM
        return candidates.stream()
                .min(Comparator
                        .<Entity>comparingInt(e -> IadsFireControlManager.isSaturated(level, e, now) ? 1 : 0)
                        .thenComparingInt(e -> this.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                        .thenComparingInt(e -> switch (TargetClassifier.getThreatTier(e)) {
                            case CRUISE_SEAD -> 0;
                            case DRONE_MUNITION -> 1;
                            case HYPERSONIC_ABM, BALLISTIC_ABM -> 2;
                            case ARTILLERY_CRAM -> 3;
                            case MOB -> 4;
                        })
                        .thenComparingDouble(e -> -IadsFireControlManager.computeThreatScore(e, eye, now)))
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
        float pitchLerp = (systemType == AirDefenseSystemType.PATRIOT) ? 0.16F : 0.24F;
        stepServerSlew(systemType.slewDegPerTick, pitchLerp);
        this.hasActiveTarget = true;

        boolean readyToFire = systemType.isVerticalLaunch()
                ? this.serverDeployProgress >= 0.85F
                : IadsFireControlManager.isAlignedForLaunch(this.serverSlewYaw, this.targetYaw, this.serverSlewPitch, this.targetPitch, 16.0F, 16.0F);
        boolean alreadyTracked = this.engagedTargets.containsKey(target.getUUID());
        if (readyToFire && !alreadyTracked && this.fireCooldown <= 0 && this.ammoInPod > 0) {
            int baseCd = systemType.fireCooldownTicks;
            this.fireCooldown = radarBoosted ? Math.max(4, (int) Math.round(baseCd * 0.78D)) : baseCd;
            this.ammoInPod--;
            this.lastFiredCell = this.ammoInPod;
            this.shotCounter++;
            long lockHold = (systemType == AirDefenseSystemType.PATRIOT) ? 28L : 22L;
            this.engagedTargets.put(target.getUUID(), now + lockHold);
            IadsFireControlManager.claimTarget(level, target.getUUID(), pos, now + lockHold + 10L);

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
            interceptor.setKineticHitToKill(systemType == AirDefenseSystemType.PATRIOT);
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
                float plumeScale = (systemType == AirDefenseSystemType.PATRIOT) ? 1.6F
                        : (systemType.isVerticalLaunch() ? 1.4F : 1.15F);
                CombatVfx.spawnSamLaunchPlume(sl, spawnPos, launchDir, systemType.isVerticalLaunch(), plumeScale);
                CombatStatsManager.recordLaunch(sl, systemType.ammoLabel);
            }

            if (level instanceof ServerLevel sl) {
                if (systemType == AirDefenseSystemType.PATRIOT) {
                    CombatVfx.playLongRangeSound(sl, spawnPos.x, spawnPos.y, spawnPos.z,
                            ModSounds.HEAVY_MISSILE_LAUNCH.get(), SoundSource.BLOCKS, 1.55F, 1.05F, 380.0D);
                    CombatVfx.playLongRangeSound(sl, spawnPos.x, spawnPos.y, spawnPos.z,
                            ModSounds.SAM_LAUNCH.get(), SoundSource.BLOCKS, 1.50F, 0.92F, 380.0D);
                } else {
                    CombatVfx.playLongRangeSound(sl, spawnPos.x, spawnPos.y, spawnPos.z,
                            ModSounds.SAM_LAUNCH.get(), SoundSource.BLOCKS, 1.55F,
                            systemType.isVerticalLaunch() ? 1.08F : 1.0F, 340.0D);
                }
            }
            this.setChanged();
            notifyComparator();
            syncToClients();
        } else if (now % 3L == 0L) {
            syncToClients();
        }
    }

    private void tickPhalanxGun(Level level, BlockPos pos, Vec3 eye, Entity target, boolean radarBoosted, long now) {
        Vec3 tPos = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        IadsFireControlManager.TrackInfo track = IadsFireControlManager.getTrack(level, target.getUUID());
        Vec3 tVel = track != null ? track.vel : target.getDeltaMovement();
        Vec3 tAccel = track != null ? track.accel : Vec3.ZERO;

        Vec3 leadPos = AeroFlightSolver.solveInterceptLead(eye, tPos, tVel, tAccel, PHALANX_MUZZLE_SPEED, 0.016D);
        double tFlight = Math.max(2.0D, leadPos.distanceTo(eye) / PHALANX_MUZZLE_SPEED);

        Vec3 aimVec = leadPos.subtract(eye);
        double horiz = Math.hypot(aimVec.x, aimVec.z);
        this.targetYaw = (float) (Mth.atan2(-aimVec.x, aimVec.z) * (180.0D / Math.PI));
        this.targetPitch = Mth.clamp((float) (Mth.atan2(-aimVec.y, horiz) * (180.0D / Math.PI)),
                systemType.minPitchDeg, systemType.maxPitchDeg);
        stepServerSlew(systemType.slewDegPerTick, 0.42F);
        this.hasActiveTarget = true;

        boolean aligned = IadsFireControlManager.isAlignedForLaunch(
                this.serverSlewYaw, this.targetYaw, this.serverSlewPitch, this.targetPitch, 13.0F, 13.0F);

        if (aligned && this.fireCooldown <= 0 && this.ammoInPod > 0) {
            if (this.burstLeft <= 0) {
                this.burstLeft = 6;
            }
            this.ammoInPod--;
            this.burstLeft--;
            this.fireCooldown = this.burstLeft > 0 ? 2 : (radarBoosted ? 6 : 9);
            IadsFireControlManager.claimTarget(level, target.getUUID(), pos, now + 14L);

            Vec3 dir = aimVec.lengthSqr() > 1.0E-5D ? aimVec.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            double spread = 0.018D;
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
            tracer.setTracerStyle(FlakTracerEntity.STYLE_PHALANX_RED);
            level.addFreshEntity(tracer);

            if (level instanceof ServerLevel sl) {
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.05D, 0.05D, 0.05D, 0.04D);
                CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, muzzle.x, muzzle.y, muzzle.z, 2, 0.06D, 0.06D, 0.06D, 0.03D);
                CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z, ModSounds.FLAK_FIRE.get(), SoundSource.BLOCKS,
                        1.25F, 1.46F + (level.random.nextFloat() - 0.5F) * 0.14F, 260.0D);
            }
            this.shotCounter++;
            this.setChanged();
            notifyComparator();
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
        tag.putFloat("ServerDeploy", this.serverDeployProgress);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("LastFiredCell")) {
            this.lastFiredCell = tag.getInt("LastFiredCell");
        }
        if (tag.contains("ServerDeploy")) {
            this.serverDeployProgress = Mth.clamp(tag.getFloat("ServerDeploy"), 0.0F, 1.0F);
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
