package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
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

public class AirDefenseTurretBlockEntity extends BlockEntity {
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
        STANDBY("message.modern_warfare_core.turret_mode.standby");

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
    protected boolean hasActiveTarget = false;
    protected final Map<UUID, Long> engagedTargets = new HashMap<>();

    protected float targetYaw = 0.0F;
    protected float targetPitch = -15.0F;

    public float clientYaw = 0.0F;
    public float prevClientYaw = 0.0F;
    public float clientPitch = -15.0F;
    public float prevClientPitch = -15.0F;
    public float radarAngle = 0.0F;
    public float prevRadarAngle = 0.0F;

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

    public int getInterceptCount() {
        return interceptCount;
    }

    public boolean hasActiveTarget() {
        return hasActiveTarget;
    }

    public boolean isActive() {
        return this.mode != TurretMode.STANDBY
                && (this.level == null || !this.level.hasNeighborSignal(this.worldPosition));
    }

    public void recordIntercept(UUID targetId) {
        this.interceptCount++;
        this.engagedTargets.remove(targetId);
        this.setChanged();
        syncToClients();
    }

    public void handleInteract(Player player) {
        ensureAmmoInitialized();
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

        boolean poweredOff = level.hasNeighborSignal(pos) || be.mode == TurretMode.STANDBY;
        if (!poweredOff) {
            be.radarAngle = (be.radarAngle + 7.5F) % 360.0F;
        }

        if (be.hasActiveTarget && !poweredOff) {
            float diffYaw = Mth.wrapDegrees(be.targetYaw - be.clientYaw);
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(diffYaw, -18.0F, 18.0F));
            be.clientPitch = Mth.lerp(0.25F, be.clientPitch, be.targetPitch);
        } else if (!poweredOff) {
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + 1.2F);
            be.clientPitch = Mth.lerp(0.08F, be.clientPitch, -18.0F);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirDefenseTurretBlockEntity be) {
        be.ensureAmmoInitialized();
        if (be.fireCooldown > 0) be.fireCooldown--;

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
                be.syncToClients();
            }
        } else {
            be.reloadTimer = 0;
        }

        if (level.hasNeighborSignal(pos) || be.mode == TurretMode.STANDBY) {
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

        // Prioritize unengaged missiles/glide bombs first, then drones/loitering munitions, then hostile flying mobs
        Entity target = candidates.stream()
                .min(Comparator
                        .<Entity>comparingInt(e -> be.engagedTargets.containsKey(e.getUUID()) ? 1 : 0)
                        .thenComparingInt(e -> TargetClassifier.isMissile(e)
                                ? 0 : (TargetClassifier.getContactType(e) == TargetClassifier.ContactType.DRONE ? 1 : 2))
                        .thenComparingDouble(e -> e.distanceToSqr(turretEye)))
                .orElse(null);

        if (target == null) return;

        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = targetCenter.subtract(turretEye);
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        be.targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        be.targetPitch = Mth.clamp((float) (Mth.atan2(-dir.y, horiz) * (180.0D / Math.PI)), -80.0F, 15.0F);
        be.hasActiveTarget = true;

        boolean alreadyTracked = be.engagedTargets.containsKey(target.getUUID());
        if (!alreadyTracked && be.fireCooldown <= 0 && be.ammoInPod > 0) {
            int baseCd = ModConfig.COMMON.turretFireCooldown.get();
            be.fireCooldown = radarBoosted ? Math.max(4, (int) Math.round(baseCd * 0.80D)) : baseCd;
            be.ammoInPod--;
            be.engagedTargets.put(target.getUUID(), now + 24L);

            Vec3 launchDir = dir.lengthSqr() > 1.0E-6D ? dir.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 spawnPos = turretEye.add(launchDir.scale(0.65D)).add(0.0D, 0.3D, 0.0D);
            InterceptorProjectileEntity interceptor = new InterceptorProjectileEntity(
                    level, spawnPos.x, spawnPos.y, spawnPos.z, target, pos
            );
            interceptor.setOwnerInfo(be.ownerUUID, be.mode == TurretMode.ALL_AIR);
            level.addFreshEntity(interceptor);
            if (level instanceof ServerLevel sl) {
                CombatVfx.spawnSamLaunchPlume(sl, spawnPos, launchDir, false, 1.2F);
            }

            level.playSound(null, pos, ModSounds.SAM_LAUNCH.get(), SoundSource.BLOCKS, 1.35F, 1.18F);
            be.setChanged();
        }

        if (now % 3 == 0) {
            be.syncToClients();
        }
    }

    protected boolean isValidTarget(Level level, Vec3 turretEye, Entity entity) {
        if (!entity.isAlive()) return false;

        boolean validType = false;
        if (TargetClassifier.isAirThreat(entity)) {
            if (this.mode == TurretMode.ALL_AIR) {
                validType = true;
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
        tag.putFloat("TargetYaw", this.targetYaw);
        tag.putFloat("TargetPitch", this.targetPitch);
        tag.putBoolean("HasTarget", this.hasActiveTarget);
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
        if (tag.contains("TargetYaw")) this.targetYaw = tag.getFloat("TargetYaw");
        if (tag.contains("TargetPitch")) this.targetPitch = tag.getFloat("TargetPitch");
        this.hasActiveTarget = tag.getBoolean("HasTarget");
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
