package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.FlakTracerEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class FlakTurretBlockEntity extends BlockEntity implements RadiationDisruptable {
    public static final int MAX_AMMO = 96;
    public static final int AMMO_BOX_REFILL = 32;
    public static final double BASE_SCAN_RADIUS = 58.0D;
    private static final double MUZZLE_SPEED = 3.25D;

    @Nullable
    private UUID ownerUUID;
    private AirDefenseTurretBlockEntity.TurretMode mode = AirDefenseTurretBlockEntity.TurretMode.IFF_ANTI_AIR;
    private int ammo = MAX_AMMO;
    private int fireCooldown = 0;
    private int burstLeft = 0;
    private int passiveReloadTimer = 0;
    private int interceptCount = 0;
    private int disableTicks = 0;
    private boolean leftBarrelNext = true;
    private boolean hasActiveTarget = false;
    private int shotCounter = 0;
    private int lastComparatorSignal = -1;

    private float targetYaw = 0.0F;
    private float targetPitch = -18.0F;
    private float serverSlewYaw = 0.0F;
    private float serverSlewPitch = -18.0F;

    // Client animation state
    public float clientYaw = 0.0F;
    public float prevClientYaw = 0.0F;
    public float clientPitch = -18.0F;
    public float prevClientPitch = -18.0F;
    public float radarYaw = 0.0F;
    public float prevRadarYaw = 0.0F;
    public float radarSpinVel = 0.0F;
    public float recoil = 0.0F;
    public float leftRecoil = 0.0F;
    public float prevLeftRecoil = 0.0F;
    public float rightRecoil = 0.0F;
    public float prevRightRecoil = 0.0F;
    private int lastClientShotCounter = 0;
    private boolean clientShotInit = false;

    public FlakTurretBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.FLAK_TURRET_BE.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.35D, 1.8D, 1.35D);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.FLAK_TURRET);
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
        this.burstLeft = 0;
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

    public AirDefenseTurretBlockEntity.TurretMode getMode() {
        return this.mode;
    }

    public AirDefenseTurretBlockEntity.TurretMode cycleMode() {
        this.mode = this.mode.next();
        setChanged();
        syncToClients();
        if (this.level != null && !this.level.isClientSide) {
            this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.BLOCKS, 0.7F, 1.35F);
        }
        return this.mode;
    }

    public void setMode(AirDefenseTurretBlockEntity.TurretMode newMode) {
        if (newMode == null || this.mode == newMode) return;
        this.mode = newMode;
        setChanged();
        syncToClients();
    }

    public int getAmmo() {
        return this.ammo;
    }

    public int getComparatorSignal() {
        if (this.ammo <= 0) return 0;
        return Mth.clamp((int) Math.ceil(this.ammo * 15.0D / MAX_AMMO), 1, 15);
    }

    private void notifyComparator() {
        if (this.level != null && !this.level.isClientSide) {
            int sig = getComparatorSignal();
            if (sig != this.lastComparatorSignal) {
                this.lastComparatorSignal = sig;
                this.level.updateNeighbourForOutputSignal(this.worldPosition, getBlockState().getBlock());
            }
        }
    }

    public int getInterceptCount() {
        return this.interceptCount;
    }

    public boolean isLeftBarrelNext() {
        return this.leftBarrelNext;
    }

    public boolean hasActiveTarget() {
        return this.hasActiveTarget;
    }

    public boolean isActive() {
        return this.mode != AirDefenseTurretBlockEntity.TurretMode.STANDBY
                && !isRadiationDisabled()
                && (this.level == null || !this.level.hasNeighborSignal(this.worldPosition));
    }

    public boolean tryAddAmmo(int amount) {
        if (this.ammo >= MAX_AMMO || amount <= 0) return false;
        this.ammo = Math.min(MAX_AMMO, this.ammo + amount);
        setChanged();
        notifyComparator();
        syncToClients();
        return true;
    }

    public void serviceWithRepairKit() {
        this.fireCooldown = 0;
        this.burstLeft = 0;
        this.disableTicks = 0;
        this.ammo = Math.min(MAX_AMMO, this.ammo + 24);
        setChanged();
        notifyComparator();
        syncToClients();
    }

    public void recordIntercept() {
        this.interceptCount++;
        setChanged();
        syncToClients();
    }

    public void handleInteract(Player player, InteractionHand hand) {
        if (isRadiationDisabled()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.sead_suppressed",
                    Math.max(1, (this.disableTicks + 19) / 20)).withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get())) {
            if (tryAddAmmo(AMMO_BOX_REFILL)) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                if (this.level != null) {
                    this.level.playSound(null, this.worldPosition, SoundEvents.IRON_DOOR_CLOSE,
                            SoundSource.BLOCKS, 0.7F, 1.5F);
                }
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.flak_reloaded",
                        this.ammo, MAX_AMMO).withStyle(ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.flak_full",
                        this.ammo, MAX_AMMO).withStyle(ChatFormatting.YELLOW), true);
            }
            return;
        }
        boolean canModify = this.ownerUUID == null
                || (this.level != null && TargetClassifier.isOwnerFriendly(this.level, this.ownerUUID, player.getUUID()));
        if (!player.isShiftKeyDown() && canModify) {
            cycleMode();
        }
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.flak_status",
                Component.translatable(this.mode.translationKey), this.ammo, MAX_AMMO, this.interceptCount), true);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, FlakTurretBlockEntity be) {
        be.prevClientYaw = be.clientYaw;
        be.prevClientPitch = be.clientPitch;
        be.prevRadarYaw = be.radarYaw;
        be.prevLeftRecoil = be.leftRecoil;
        be.prevRightRecoil = be.rightRecoil;
        be.leftRecoil = Math.max(0.0F, be.leftRecoil - 0.24F);
        be.rightRecoil = Math.max(0.0F, be.rightRecoil - 0.24F);
        be.recoil = Math.max(be.leftRecoil, be.rightRecoil);

        boolean active = be.isActive();
        float desiredSpin = active ? 9.8F : 0.0F;
        be.radarSpinVel = Mth.lerp(active ? 0.14F : 0.05F, be.radarSpinVel, desiredSpin);
        if (be.radarSpinVel > 0.02F) {
            be.radarYaw = (be.radarYaw + be.radarSpinVel) % 360.0F;
        }

        if (be.hasActiveTarget && active) {
            float diffYaw = Mth.wrapDegrees(be.targetYaw - be.clientYaw);
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(diffYaw, -24.0F, 24.0F));
            be.clientPitch = Mth.lerp(0.32F, be.clientPitch, be.targetPitch);
        } else if (active) {
            be.clientYaw = Mth.wrapDegrees(be.clientYaw + 1.6F);
            be.clientPitch = Mth.lerp(0.08F, be.clientPitch, -18.0F);
        } else if (be.isRadiationDisabled() && level.getGameTime() % 12L == 0L) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D, 0.0D, 0.03D, 0.0D);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FlakTurretBlockEntity be) {
        if (be.fireCooldown > 0) be.fireCooldown--;
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.syncToClients();
            }
        }

        if (be.ammo < MAX_AMMO) {
            be.passiveReloadTimer++;
            if (be.passiveReloadTimer >= 44) {
                be.passiveReloadTimer = 0;
                be.ammo++;
                be.setChanged();
                be.notifyComparator();
                if (be.ammo % 8 == 0) be.syncToClients();
            }
        } else {
            be.passiveReloadTimer = 0;
        }

        if (!be.isActive()) {
            if (be.hasActiveTarget) {
                be.hasActiveTarget = false;
                be.burstLeft = 0;
                be.syncToClients();
            }
            return;
        }

        boolean radarBoosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, be.ownerUUID);
        double scanRadius = radarBoosted ? BASE_SCAN_RADIUS * RadarStationBlockEntity.RANGE_MULTIPLIER : BASE_SCAN_RADIUS;
        Vec3 eye = new Vec3(pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D);
        AABB search = new AABB(pos).inflate(scanRadius);
        List<Entity> candidates = level.getEntitiesOfClass(Entity.class, search, e -> be.isValidTarget(level, eye, e));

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

        long now = level.getGameTime();
        // Prioritize C-RAM shells & cheap drones first, while respecting IADS salvo limits
        Entity target = candidates.stream()
                .min(Comparator
                        .<Entity>comparingInt(e -> IadsFireControlManager.isSaturated(level, e, now) ? 1 : 0)
                        .thenComparingInt(e -> TargetClassifier.isArtilleryOrCramTarget(e) ? 0
                                : (TargetClassifier.isAirThreat(e) ? 1 : 2))
                        .thenComparingDouble(e -> e.distanceToSqr(eye)))
                .orElse(null);

        if (target == null) return;

        Vec3 tPos = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        IadsFireControlManager.TrackInfo track = IadsFireControlManager.getTrack(level, target.getUUID());
        Vec3 tVel = track != null ? track.vel : target.getDeltaMovement();
        Vec3 tAccel = track != null ? track.accel : Vec3.ZERO;

        Vec3 leadPos = AeroFlightSolver.solveInterceptLead(eye, tPos, tVel, tAccel, MUZZLE_SPEED, 0.016D);
        double tFlight = Math.max(2.0D, leadPos.distanceTo(eye) / MUZZLE_SPEED);

        Vec3 aimVec = leadPos.subtract(eye);
        double horiz = Math.hypot(aimVec.x, aimVec.z);
        be.targetYaw = (float) (Mth.atan2(-aimVec.x, aimVec.z) * (180.0D / Math.PI));
        be.targetPitch = Mth.clamp((float) (Mth.atan2(-aimVec.y, horiz) * (180.0D / Math.PI)), -82.0F, 18.0F);
        float yawDiff = Mth.wrapDegrees(be.targetYaw - be.serverSlewYaw);
        be.serverSlewYaw = Mth.wrapDegrees(be.serverSlewYaw + Mth.clamp(yawDiff, -24.0F, 24.0F));
        be.serverSlewPitch = Mth.lerp(0.36F, be.serverSlewPitch, be.targetPitch);
        be.hasActiveTarget = true;

        boolean aligned = IadsFireControlManager.isAlignedForLaunch(
                be.serverSlewYaw, be.targetYaw, be.serverSlewPitch, be.targetPitch, 15.0F, 15.0F);

        if (aligned && be.fireCooldown <= 0 && be.ammo > 0) {
            if (be.burstLeft <= 0) {
                be.burstLeft = 3;
            }
            be.ammo--;
            be.burstLeft--;
            be.fireCooldown = be.burstLeft > 0 ? 2 : (radarBoosted ? 8 : 11);
            IadsFireControlManager.claimTarget(level, target.getUUID(), pos, now + 18L);

            Vec3 dir = aimVec.lengthSqr() > 1.0E-5D ? aimVec.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 side = new Vec3(-dir.z, 0.0D, dir.x);
            double sLen = side.length();
            side = sLen > 1.0E-4D ? side.scale((be.leftBarrelNext ? 0.34D : -0.34D) / sLen) : Vec3.ZERO;
            be.leftBarrelNext = !be.leftBarrelNext;

            double spread = 0.016D;
            Vec3 shotDir = dir.add(
                    (level.random.nextDouble() - 0.5D) * spread,
                    (level.random.nextDouble() - 0.5D) * spread,
                    (level.random.nextDouble() - 0.5D) * spread
            ).normalize();

            Vec3 muzzle = eye.add(dir.scale(0.95D)).add(side);
            FlakTracerEntity tracer = new FlakTracerEntity(
                    level, muzzle, shotDir.scale(MUZZLE_SPEED), pos, be.ownerUUID,
                    be.mode == AirDefenseTurretBlockEntity.TurretMode.ALL_AIR,
                    Math.max(4, (int) Math.round(tFlight) + 1));
            tracer.setTracerStyle(FlakTracerEntity.STYLE_GEPARD_GOLD);
            level.addFreshEntity(tracer);

            if (level instanceof ServerLevel sl) {
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.05D, 0.05D, 0.05D, 0.03D);
                CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, muzzle.x, muzzle.y, muzzle.z, 2, 0.07D, 0.07D, 0.07D, 0.02D);
                CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z, ModSounds.FLAK_FIRE.get(), SoundSource.BLOCKS,
                        1.35F, 0.94F + (level.random.nextFloat() - 0.5F) * 0.14F, 260.0D);
            }
            be.shotCounter++;
            be.setChanged();
            be.notifyComparator();
            be.syncToClients();
        } else if (now % 3 == 0) {
            be.syncToClients();
        }
    }

    private boolean isValidTarget(Level level, Vec3 eye, Entity entity) {
        if (!entity.isAlive() || BallisticHitEngine.isCrashingEntity(entity)) return false;
        boolean valid = false;
        if (TargetClassifier.isAirThreat(entity)) {
            if (this.mode == AirDefenseTurretBlockEntity.TurretMode.ALL_AIR) {
                valid = true;
            } else if (this.mode == AirDefenseTurretBlockEntity.TurretMode.STRATEGIC_SAM) {
                TargetClassifier.ThreatTier tier = TargetClassifier.getThreatTier(entity);
                boolean strategic = tier == TargetClassifier.ThreatTier.HYPERSONIC_ABM
                        || tier == TargetClassifier.ThreatTier.BALLISTIC_ABM
                        || tier == TargetClassifier.ThreatTier.CRUISE_SEAD;
                if (strategic) {
                    UUID tOwner = TargetClassifier.getOwnerUUID(entity);
                    valid = !TargetClassifier.isOwnerFriendly(level, this.ownerUUID, tOwner);
                }
            } else {
                UUID tOwner = TargetClassifier.getOwnerUUID(entity);
                valid = !TargetClassifier.isOwnerFriendly(level, this.ownerUUID, tOwner);
            }
        } else if (this.mode == AirDefenseTurretBlockEntity.TurretMode.TOTAL_DEFENSE) {
            valid = entity instanceof Phantom || entity instanceof Ghast || entity instanceof Blaze;
        }
        if (!valid) return false;
        Vec3 center = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        HitResult hit = level.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(center) < 6.0D;
    }

    private void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState s = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, s, s, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putInt("Mode", this.mode.ordinal());
        tag.putInt("Ammo", this.ammo);
        tag.putInt("Intercepts", this.interceptCount);
        tag.putInt("DisableTicks", this.disableTicks);
        tag.putFloat("TargetYaw", this.targetYaw);
        tag.putFloat("TargetPitch", this.targetPitch);
        tag.putFloat("SlewYaw", this.serverSlewYaw);
        tag.putFloat("SlewPitch", this.serverSlewPitch);
        tag.putBoolean("HasTarget", this.hasActiveTarget);
        tag.putBoolean("LeftBarrel", this.leftBarrelNext);
        tag.putInt("Shots", this.shotCounter);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        if (tag.contains("Mode")) {
            AirDefenseTurretBlockEntity.TurretMode[] vals = AirDefenseTurretBlockEntity.TurretMode.values();
            this.mode = vals[Math.floorMod(tag.getInt("Mode"), vals.length)];
        }
        if (tag.contains("Ammo")) this.ammo = Mth.clamp(tag.getInt("Ammo"), 0, MAX_AMMO);
        this.interceptCount = tag.getInt("Intercepts");
        this.disableTicks = Math.max(0, tag.getInt("DisableTicks"));
        this.targetYaw = tag.getFloat("TargetYaw");
        this.targetPitch = tag.getFloat("TargetPitch");
        if (tag.contains("SlewYaw")) this.serverSlewYaw = tag.getFloat("SlewYaw");
        if (tag.contains("SlewPitch")) this.serverSlewPitch = tag.getFloat("SlewPitch");
        this.hasActiveTarget = tag.getBoolean("HasTarget");
        if (tag.contains("LeftBarrel")) this.leftBarrelNext = tag.getBoolean("LeftBarrel");
        int incomingShots = tag.getInt("Shots");
        if (this.level != null && this.level.isClientSide) {
            if (this.clientShotInit && incomingShots != this.lastClientShotCounter) {
                this.recoil = 1.0F;
                if (!this.leftBarrelNext) {
                    this.leftRecoil = 1.0F;
                } else {
                    this.rightRecoil = 1.0F;
                }
            }
            this.lastClientShotCounter = incomingShots;
            this.clientShotInit = true;
        }
        this.shotCounter = incomingShots;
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
