package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.IadsFireControlManager;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AirDefenseTurretBlockEntity extends BlockEntity implements RadiationDisruptable {
    public static int getMaxPodAmmo() {
        return ModConfig.COMMON.turretMaxAmmo.get();
    }

    public static double getScanRadius() {
        return ModConfig.COMMON.turretScanRadius.get();
    }

    public enum TurretMode {
        IFF_ANTI_AIR("message.modern_warfare_core.turret_mode.iff"),
        ALL_AIR("message.modern_warfare_core.turret_mode.all_air"),
        TOTAL_DEFENSE("message.modern_warfare_core.turret_mode.total"),
        STANDBY("message.modern_warfare_core.turret_mode.standby"),
        STRATEGIC_SAM("message.modern_warfare_core.turret_mode.strategic");

        public final String translationKey;

        TurretMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public TurretMode next() {
            TurretMode[] vals = values();
            return vals[(this.ordinal() + 1) % vals.length];
        }
    }

    @Nullable
    protected UUID ownerUUID;
    protected TurretMode mode = TurretMode.IFF_ANTI_AIR;
    protected int ammoInPod = -1;
    protected int fireCooldown = 0;
    protected int reloadTimer = 0;
    protected int interceptCount = 0;
    protected int disableTicks = 0;
    protected boolean autoEmcon = true;
    protected boolean manualEmcon = false;
    protected int emconCooldownTicks = 0;
    protected boolean hasActiveTarget = false;
    protected int lastComparatorSignal = -1;
    protected final Map<UUID, Long> engagedTargets = new HashMap<>();

    protected float targetYaw = 0.0F;
    protected float targetPitch = -15.0F;
    protected float serverSlewYaw = 0.0F;
    protected float serverSlewPitch = -15.0F;

    public float clientYaw = 0.0F;
    public float prevClientYaw = 0.0F;
    public float clientPitch = -15.0F;
    public float prevClientPitch = -15.0F;
    public float radarAngle = 0.0F;
    public float prevRadarAngle = 0.0F;
    public float radarSpinVel = 0.0F;
    public float baseRecoil = 0.0F;
    public float prevBaseRecoil = 0.0F;
    private int baseShotCounter = 0;
    private int lastBaseClientShotCounter = 0;

    public AirDefenseTurretBlockEntity(BlockPos pos, BlockState state) {
        this(ModernWarfareCore.AIR_DEFENSE_TURRET_BE.get(), pos, state);
    }

    protected AirDefenseTurretBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                                          BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getMaxAmmoCapacity() {
        return getMaxPodAmmo();
    }

    public double getBaseScanRadiusValue() {
        return getScanRadius();
    }

    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.TURRET;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.25D, 2.0D, 1.25D);
    }

    protected void ensureAmmoInitialized() {
        int max = getMaxAmmoCapacity();
        if (this.ammoInPod < 0) {
            this.ammoInPod = max;
        } else if (this.ammoInPod > max) {
            this.ammoInPod = max;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ensureAmmoInitialized();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, getNetworkNodeType());
            notifyComparator();
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.onChunkUnloaded();
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    @Override
    public void applyRadiationDisruption(int ticks) {
        this.disableTicks = Math.max(this.disableTicks, ticks);
        this.hasActiveTarget = false;
        setChanged();
        syncToClients();
    }

    @Override
    public int getRadiationDisableTicks() {
        return this.disableTicks;
    }

    @Override
    @Nullable
    public UUID getRadiationOwnerUUID() {
        return this.ownerUUID;
    }

    public TurretMode getMode() {
        return mode;
    }

    public void setMode(TurretMode mode) {
        this.mode = mode;
        this.setChanged();
        syncToClients();
    }

    public TurretMode cycleMode() {
        this.mode = this.mode.next();
        this.setChanged();
        syncToClients();
        if (this.level != null && !this.level.isClientSide) {
            this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F, 1.3F);
        }
        return this.mode;
    }

    public int getAmmoInPod() {
        ensureAmmoInitialized();
        return ammoInPod;
    }

    public int getComparatorSignal() {
        ensureAmmoInitialized();
        if (this.ammoInPod <= 0) return 0;
        int max = Math.max(1, getMaxAmmoCapacity());
        return Mth.clamp((int) Math.ceil(this.ammoInPod * 15.0D / max), 1, 15);
    }

    protected void notifyComparator() {
        if (this.level != null && !this.level.isClientSide) {
            int sig = getComparatorSignal();
            if (sig != this.lastComparatorSignal) {
                this.lastComparatorSignal = sig;
                this.level.updateNeighbourForOutputSignal(this.worldPosition, getBlockState().getBlock());
            }
        }
    }

    public int getInterceptCount() {
        return interceptCount;
    }

    public boolean hasActiveTarget() {
        return hasActiveTarget;
    }

    public boolean isAutoEmcon() {
        return this.autoEmcon;
    }

    public boolean isManualEmcon() {
        return this.manualEmcon;
    }

    public boolean isInEmcon() {
        return this.manualEmcon || this.emconCooldownTicks > 0;
    }

    public void setManualEmcon(boolean silence) {
        this.manualEmcon = silence;
        if (!silence) {
            this.emconCooldownTicks = 0;
        } else {
            this.hasActiveTarget = false;
        }
        setChanged();
        syncToClients();
    }

    public boolean toggleManualEmcon() {
        setManualEmcon(!this.manualEmcon);
        return this.manualEmcon;
    }

    public boolean isActive() {
        return this.mode != TurretMode.STANDBY
                && !isRadiationDisabled()
                && !this.manualEmcon
                && this.emconCooldownTicks <= 0
                && (this.level == null || !this.level.hasNeighborSignal(this.worldPosition));
    }

    public void recordIntercept(UUID targetId) {
        this.interceptCount++;
        this.engagedTargets.remove(targetId);
        if (this.level != null && !this.level.isClientSide) {
            IadsFireControlManager.releaseClaim(this.level, targetId, this.worldPosition);
        }
        this.setChanged();
        syncToClients();
    }

    protected void stepServerSlew(float maxYawDegPerTick, float pitchLerp) {
        float diffYaw = Mth.wrapDegrees(this.targetYaw - this.serverSlewYaw);
        this.serverSlewYaw = Mth.wrapDegrees(this.serverSlewYaw + Mth.clamp(diffYaw, -maxYawDegPerTick, maxYawDegPerTick));
        this.serverSlewPitch = Mth.lerp(pitchLerp, this.serverSlewPitch, this.targetPitch);
    }

    public void handleInteract(Player player) {
        ensureAmmoInitialized();
        if (isRadiationDisabled()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.sead_suppressed",
                    Math.max(1, (this.disableTicks + 19) / 20)).withStyle(ChatFormatting.RED), true);
            return;
        }
        boolean canModify = this.ownerUUID == null
                || (this.level != null && TargetClassifier.isOwnerFriendly(this.level, this.ownerUUID, player.getUUID()));
        if (!player.isShiftKeyDown() && canModify) {
            cycleMode();
        }
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.turret_status",
                Component.translatable(this.mode.translationKey), this.ammoInPod, getMaxPodAmmo(), this.interceptCount), true);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AirDefenseTurretBlockEntity be) {
        be.prevClientYaw = be.clientYaw;
        be.prevClientPitch = be.clientPitch;
        be.prevRadarAngle = be.radarAngle;
        be.prevBaseRecoil = be.baseRecoil;
        be.baseRecoil = Math.max(0.0F, be.baseRecoil - 0.16F);

        boolean active = be.isActive();
        float desiredSpin = active ? 7.8F : 0.0F;
        be.radarSpinVel = Mth.lerp(active ? 0.12F : 0.05F, be.radarSpinVel, desiredSpin);
        if (be.radarSpinVel > 0.02F) {
            be.radarAngle = (be.radarAngle + be.radarSpinVel) % 360.0F;
        }

        if (be.hasActiveTarget && active) {
            float diffYaw = Mth.wrapDegrees(be.targetYaw - be.clientYaw);
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(diffYaw, -18.0F, 18.0F));
            be.clientPitch = Mth.lerp(0.25F, be.clientPitch, be.targetPitch);
        } else if (active) {
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + 1.2F);
            be.clientPitch = Mth.lerp(0.08F, be.clientPitch, -18.0F);
        } else if (be.isRadiationDisabled() && level.getGameTime() % 12L == 0L) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D, 0.0D, 0.03D, 0.0D);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirDefenseTurretBlockEntity be) {
        be.ensureAmmoInitialized();
        if (be.fireCooldown > 0) be.fireCooldown--;
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.syncToClients();
            }
        }

        long now = level.getGameTime();
        Iterator<Map.Entry<UUID, Long>> it = be.engagedTargets.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= now) {
                it.remove();
            }
        }

        int maxAmmo = getMaxPodAmmo();
        if (be.ammoInPod < maxAmmo) {
            be.reloadTimer++;
            int baseReload = ModConfig.COMMON.turretReloadTicks.get();
            int reloadInterval = be.ammoInPod == 0 ? baseReload * 3 : baseReload;
            if (be.reloadTimer >= reloadInterval) {
                be.reloadTimer = 0;
                be.ammoInPod++;
                be.setChanged();
                be.notifyComparator();
                be.syncToClients();
            }
        } else {
            be.reloadTimer = 0;
        }

        if (!be.isActive()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.syncToClients();
            }
            return;
        }

        boolean radarBoosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, be.ownerUUID);
        double effectiveRadius = radarBoosted ? getScanRadius() * RadarStationBlockEntity.RANGE_MULTIPLIER : getScanRadius();
        Vec3 turretEye = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.95D, pos.getZ() + 0.5D);
        AABB searchBox = new AABB(pos).inflate(effectiveRadius);
        List<Entity> candidates = level.getEntitiesOfClass(Entity.class, searchBox,
                e -> be.isValidTarget(level, turretEye, e));

        if (candidates.isEmpty()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.syncToClients();
            }
            return;
        }

        for (Entity e : candidates) {
            IadsFireControlManager.publishTrack(level, e, be.ownerUUID);
        }

        // Prioritize un-saturated, unengaged threats ranked by threat tier
        Entity target = candidates.stream()
                .min(Comparator
                        .<Entity>comparingInt(e -> IadsFireControlManager.isSaturated(level, e, now) ? 1 : 0)
                        .thenComparingInt(e -> be.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                        .thenComparingInt(TargetClassifier::getThreatPriority)
                        .thenComparingDouble(e -> e.distanceToSqr(turretEye)))
                .orElse(null);

        if (target == null) return;

        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = targetCenter.subtract(turretEye);
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        be.targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        be.targetPitch = Mth.clamp((float) (Mth.atan2(-dir.y, horiz) * (180.0D / Math.PI)), -80.0F, 15.0F);
        be.stepServerSlew(16.0F, 0.28F);
        be.hasActiveTarget = true;

        boolean aligned = IadsFireControlManager.isAlignedForLaunch(
                be.serverSlewYaw, be.targetYaw, be.serverSlewPitch, be.targetPitch, 18.0F, 18.0F);
        boolean alreadyTracked = be.engagedTargets.containsKey(target.getUUID());
        if (aligned && !alreadyTracked && be.fireCooldown <= 0 && be.ammoInPod > 0) {
            int baseCd = ModConfig.COMMON.turretFireCooldown.get();
            be.fireCooldown = radarBoosted ? Math.max(4, (int) Math.round(baseCd * 0.80D)) : baseCd;
            be.ammoInPod--;
            be.baseShotCounter++;
            be.engagedTargets.put(target.getUUID(), now + 24L);
            IadsFireControlManager.claimTarget(level, target.getUUID(), pos, now + 40L);

            Vec3 launchDir = dir.lengthSqr() > 1.0E-6D ? dir.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 spawnPos = turretEye.add(launchDir.scale(0.65D)).add(0.0D, 0.3D, 0.0D);
            InterceptorProjectileEntity interceptor = new InterceptorProjectileEntity(
                    level, spawnPos.x, spawnPos.y, spawnPos.z, target, pos
            );
            interceptor.setOwnerInfo(be.ownerUUID, be.mode == TurretMode.ALL_AIR);
            level.addFreshEntity(interceptor);
            if (level instanceof ServerLevel sl) {
                CombatVfx.spawnSamLaunchPlume(sl, spawnPos, launchDir, false, 1.25F);
                CombatVfx.playLongRangeSound(sl, spawnPos.x, spawnPos.y, spawnPos.z,
                        ModSounds.SAM_LAUNCH.get(), SoundSource.BLOCKS, 1.45F, 1.12F, 320.0D);
            }
            be.setChanged();
            be.notifyComparator();
            be.syncToClients();
        } else if (now % 3 == 0) {
            be.syncToClients();
        }
    }

    protected boolean isValidTarget(Level level, Vec3 turretEye, Entity entity) {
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

        Vec3 targetCenter = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        HitResult hit = level.clip(new ClipContext(turretEye, targetCenter, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(targetCenter) < 6.0D;
    }

    protected void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ensureAmmoInitialized();
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putInt("Mode", this.mode.ordinal());
        tag.putInt("Ammo", this.ammoInPod);
        tag.putInt("Intercepts", this.interceptCount);
        tag.putInt("DisableTicks", this.disableTicks);
        tag.putBoolean("AutoEmcon", this.autoEmcon);
        tag.putBoolean("ManualEmcon", this.manualEmcon);
        tag.putInt("EmconCooldown", this.emconCooldownTicks);
        tag.putFloat("TargetYaw", this.targetYaw);
        tag.putFloat("TargetPitch", this.targetPitch);
        tag.putFloat("SlewYaw", this.serverSlewYaw);
        tag.putFloat("SlewPitch", this.serverSlewPitch);
        tag.putBoolean("HasTarget", this.hasActiveTarget);
        tag.putInt("BaseShots", this.baseShotCounter);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        if (tag.contains("Mode")) {
            TurretMode[] vals = TurretMode.values();
            this.mode = vals[Math.floorMod(tag.getInt("Mode"), vals.length)];
        }
        if (tag.contains("Ammo")) {
            this.ammoInPod = Math.max(0, tag.getInt("Ammo"));
        } else {
            this.ammoInPod = -1;
        }
        if (tag.contains("Intercepts")) this.interceptCount = tag.getInt("Intercepts");
        this.disableTicks = Math.max(0, tag.getInt("DisableTicks"));
        this.autoEmcon = !tag.contains("AutoEmcon") || tag.getBoolean("AutoEmcon");
        this.manualEmcon = tag.getBoolean("ManualEmcon");
        this.emconCooldownTicks = Math.max(0, tag.getInt("EmconCooldown"));
        if (tag.contains("TargetYaw")) this.targetYaw = tag.getFloat("TargetYaw");
        if (tag.contains("TargetPitch")) this.targetPitch = tag.getFloat("TargetPitch");
        if (tag.contains("SlewYaw")) this.serverSlewYaw = tag.getFloat("SlewYaw");
        if (tag.contains("SlewPitch")) this.serverSlewPitch = tag.getFloat("SlewPitch");
        this.hasActiveTarget = tag.getBoolean("HasTarget");
        if (tag.contains("BaseShots")) {
            int synced = tag.getInt("BaseShots");
            if (this.level != null && this.level.isClientSide && synced != this.lastBaseClientShotCounter) {
                this.baseRecoil = 1.0F;
            }
            this.baseShotCounter = synced;
            this.lastBaseClientShotCounter = synced;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
