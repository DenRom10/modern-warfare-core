package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.world.CombatStatsManager;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class RadarStationBlockEntity extends BlockEntity implements RadiationDisruptable {
    public static final double SUPPORT_RADIUS = 140.0D;
    public static final double EARLY_WARNING_RADIUS = 220.0D;
    public static final double RANGE_MULTIPLIER = 1.55D;
    private static final double EMCON_TRIGGER_RADIUS = 140.0D;
    private static final int EMCON_SILENCE_TICKS = 60;
    private static final int EMCON_REARM_TICKS = 220;

    @Nullable
    private UUID ownerUUID;
    private boolean enabled = true;
    private boolean autoEmcon = true;
    private int trackedContacts = 0;
    private int disableTicks = 0;
    private int emconCooldownTicks = 0;
    private int emconRearmTicks = 0;
    private int lastComparatorSignal = -1;

    @Nullable
    public BlockPos lastCounterBatteryFix = null;
    public long lastCounterBatteryTime = 0L;

    // Client animation state
    public float dishYaw = 0.0F;
    public float prevDishYaw = 0.0F;
    public float dishSpinVel = 0.0F;

    public RadarStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.RADAR_STATION_BE.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.5D, 2.5D, 1.5D);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.RADAR_STATION);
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
        this.trackedContacts = 0;
        setChanged();
        notifyComparator();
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

    public boolean isEnabled() {
        return this.enabled;
    }

    public boolean isAutoEmcon() {
        return this.autoEmcon;
    }

    public boolean isInEmcon() {
        return this.emconCooldownTicks > 0;
    }

    public boolean isActive() {
        return this.enabled && !isRadiationDisabled() && this.emconCooldownTicks <= 0
                && (this.level == null || !this.level.hasNeighborSignal(this.worldPosition));
    }

    public int getTrackedContacts() {
        return this.trackedContacts;
    }

    public int getComparatorSignal() {
        return isActive() ? Mth.clamp(this.trackedContacts, 0, 15) : 0;
    }

    public void notifyComparator() {
        if (this.level == null || this.level.isClientSide) return;
        int signal = getComparatorSignal();
        if (signal != this.lastComparatorSignal) {
            this.lastComparatorSignal = signal;
            this.level.updateNeighbourForOutputSignal(this.worldPosition, getBlockState().getBlock());
        }
    }

    public boolean toggleEnabled() {
        this.enabled = !this.enabled;
        setChanged();
        notifyComparator();
        syncToClients();
        if (this.level != null && !this.level.isClientSide) {
            this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.BLOCKS, 0.8F, this.enabled ? 1.4F : 0.75F);
        }
        return this.enabled;
    }

    public boolean toggleAutoEmcon() {
        this.autoEmcon = !this.autoEmcon;
        if (!this.autoEmcon) {
            this.emconCooldownTicks = 0;
        }
        setChanged();
        notifyComparator();
        syncToClients();
        if (this.level != null && !this.level.isClientSide) {
            this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.BLOCKS, 0.8F, this.autoEmcon ? 1.35F : 0.7F);
        }
        return this.autoEmcon;
    }

    public void setManualEmcon(boolean silence) {
        if (silence) {
            this.emconCooldownTicks = Math.max(this.emconCooldownTicks, 240);
            this.trackedContacts = 0;
            if (this.level instanceof net.minecraft.server.level.ServerLevel sl) {
                CombatStatsManager.recordEmconActivation(sl, "RADAR");
            }
        } else {
            this.emconCooldownTicks = 0;
        }
        setChanged();
        notifyComparator();
        syncToClients();
    }

    public void handleInteract(Player player) {
        if (isRadiationDisabled()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.sead_suppressed",
                    Math.max(1, (this.disableTicks + 19) / 20)).withStyle(ChatFormatting.RED), true);
            return;
        }
        boolean canModify = this.ownerUUID == null
                || (this.level != null && TargetClassifier.isOwnerFriendly(this.level, this.ownerUUID, player.getUUID()));
        if (canModify && player.isShiftKeyDown()) {
            boolean state = toggleAutoEmcon();
            player.displayClientMessage(Component.translatable(
                    state ? "message.modern_warfare_core.radar_auto_emcon_on"
                          : "message.modern_warfare_core.radar_auto_emcon_off")
                    .withStyle(state ? ChatFormatting.GREEN : ChatFormatting.GRAY), true);
            return;
        }
        if (canModify) {
            toggleEnabled();
        }
        if (isInEmcon()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.radar_emcon_active",
                    Math.max(1, (this.emconCooldownTicks + 19) / 20)).withStyle(ChatFormatting.GOLD), true);
        } else {
            player.displayClientMessage(Component.translatable(
                    isActive() ? "message.modern_warfare_core.radar_online" : "message.modern_warfare_core.radar_silent",
                    this.trackedContacts, (int) SUPPORT_RADIUS)
                    .withStyle(isActive() ? ChatFormatting.AQUA : ChatFormatting.YELLOW), true);
        }

        if (this.lastCounterBatteryFix != null && this.level != null && (this.level.getGameTime() - this.lastCounterBatteryTime) < 600L) {
            int dist = (int) Math.sqrt(this.worldPosition.distSqr(this.lastCounterBatteryFix));
            player.displayClientMessage(Component.literal("§c[CO-BAT] §fEnemy Launch Point: §eX=" + this.lastCounterBatteryFix.getX() + ", Z=" + this.lastCounterBatteryFix.getZ() + " §7(Range: " + dist + "m)"), false);
        }
    }

    /**
     * Checks whether any friendly active Radar Station is within {@link #SUPPORT_RADIUS} of {@code pos}.
     */
    public static boolean hasActiveFriendlyRadar(Level level, BlockPos pos, @Nullable UUID ownerUUID) {
        List<BlockPos> radars = TacticalNetworkManager.getNodesInRadius(
                level, pos, SUPPORT_RADIUS, TacticalNetworkManager.NodeType.RADAR_STATION);
        for (BlockPos rp : radars) {
            BlockEntity be = level.getBlockEntity(rp);
            if (be instanceof RadarStationBlockEntity radar && radar.isActive()) {
                if (ownerUUID == null || radar.ownerUUID == null
                        || TargetClassifier.isOwnerFriendly(level, ownerUUID, radar.ownerUUID)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns true if any active friendly Radar Station near {@code pos} currently detects hostile air threats.
     */
    public static boolean hasFriendlyRadarAlert(Level level, BlockPos pos, @Nullable UUID ownerUUID) {
        List<BlockPos> radars = TacticalNetworkManager.getNodesInRadius(
                level, pos, SUPPORT_RADIUS, TacticalNetworkManager.NodeType.RADAR_STATION);
        for (BlockPos rp : radars) {
            BlockEntity be = level.getBlockEntity(rp);
            if (be instanceof RadarStationBlockEntity radar && radar.isActive() && radar.trackedContacts > 0) {
                if (ownerUUID == null || radar.ownerUUID == null
                        || TargetClassifier.isOwnerFriendly(level, ownerUUID, radar.ownerUUID)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RadarStationBlockEntity be) {
        be.prevDishYaw = be.dishYaw;
        boolean active = be.isActive();
        float targetVel = active ? 6.4F : 0.0F;
        be.dishSpinVel = Mth.lerp(active ? 0.10F : 0.04F, be.dishSpinVel, targetVel);
        if (be.dishSpinVel > 0.02F) {
            be.dishYaw = (be.dishYaw + be.dishSpinVel) % 360.0F;
        }
        if (active && level.getGameTime() % 18 == 0 && be.trackedContacts > 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5D, pos.getY() + 1.95D, pos.getZ() + 0.5D,
                    0.0D, 0.04D, 0.0D);
        } else if ((be.isRadiationDisabled() || be.isInEmcon()) && level.getGameTime() % 10 == 0) {
            level.addParticle(be.isInEmcon() ? ParticleTypes.CLOUD : ParticleTypes.SMOKE,
                    pos.getX() + 0.5D, pos.getY() + 1.85D, pos.getZ() + 0.5D,
                    0.0D, 0.03D, 0.0D);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadarStationBlockEntity be) {
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.notifyComparator();
                be.syncToClients();
            }
        }
        if (be.emconCooldownTicks > 0) {
            be.emconCooldownTicks--;
            if (be.emconCooldownTicks == 0) {
                be.setChanged();
                be.notifyComparator();
                be.syncToClients();
            }
        }

        if (be.emconRearmTicks > 0) {
            be.emconRearmTicks--;
        }

        // Fast 4-tick AESA track update cadence for smooth IADS velocity/acceleration datalink
        if (level.getGameTime() % 4L != 0L) return;

        if (be.autoEmcon && be.enabled && !be.isRadiationDisabled()
                && be.emconCooldownTicks <= 0 && be.emconRearmTicks <= 0
                && level instanceof net.minecraft.server.level.ServerLevel sl
                && !level.hasNeighborSignal(pos)) {
            AABB emconBox = new AABB(pos).inflate(EMCON_TRIGGER_RADIUS);
            List<Entity> inboundSead = sl.getEntitiesOfClass(Entity.class, emconBox, e -> {
                if (!e.isAlive() || e.tickCount < 16) return false;
                if (!(e instanceof com.example.modern_warfare_core.entity.HarmMissileEntity)
                        && !(e instanceof com.example.modern_warfare_core.entity.HaropDroneEntity)) {
                    return false;
                }
                UUID eOwner = TargetClassifier.getOwnerUUID(e);
                return eOwner == null || !TargetClassifier.isOwnerFriendly(sl, be.ownerUUID, eOwner);
            });
            if (!inboundSead.isEmpty()) {
                be.emconCooldownTicks = EMCON_SILENCE_TICKS;
                be.emconRearmTicks = EMCON_REARM_TICKS;
                be.trackedContacts = 0;
                com.example.modern_warfare_core.entity.ChaffCountermeasureEntity.deployBurst(
                        sl, Vec3.atCenterOf(pos).add(0.0D, 1.8D, 0.0D), 5);
                CombatStatsManager.recordEmconActivation(sl, "RADAR");
                be.setChanged();
                be.notifyComparator();
                be.syncToClients();
                return;
            }
        }

        if (!be.isActive()) {
            if (be.trackedContacts != 0) {
                be.trackedContacts = 0;
                be.notifyComparator();
                be.syncToClients();
            }
            return;
        }

        AABB box = new AABB(pos).inflate(EARLY_WARNING_RADIUS);
        List<Entity> threats = level.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || !TargetClassifier.isAirThreat(e)) return false;
            UUID eOwner = TargetClassifier.getOwnerUUID(e);
            return eOwner == null || !TargetClassifier.isOwnerFriendly(level, be.ownerUUID, eOwner);
        });

        for (Entity e : threats) {
            IadsFireControlManager.publishTrack(level, e, be.ownerUUID);
        }

        int count = threats.size();
        if (count != be.trackedContacts) {
            be.trackedContacts = count;
            be.setChanged();
            be.notifyComparator();
            be.syncToClients();
        }

        if (level.getGameTime() % 12L == 0L) {
            for (Entity e : threats) {
                Vec3 mv = e.getDeltaMovement();
                if (mv.lengthSqr() > 0.08D && e.tickCount < 70) {
                    double speed = mv.length();
                    double t = Math.max(14.0D, Math.abs(e.getY() - (double) pos.getY()) / Math.max(0.05D, Math.abs(mv.y)));
                    double originX = e.getX() - (mv.x / speed) * t * 1.5D;
                    double originZ = e.getZ() - (mv.z / speed) * t * 1.5D;
                    be.lastCounterBatteryFix = new BlockPos((int) originX, pos.getY(), (int) originZ);
                    be.lastCounterBatteryTime = level.getGameTime();
                    break;
                }
            }
        }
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
        tag.putBoolean("Enabled", this.enabled);
        tag.putBoolean("AutoEmcon", this.autoEmcon);
        tag.putInt("TrackedContacts", this.trackedContacts);
        tag.putInt("DisableTicks", this.disableTicks);
        tag.putInt("EmconCooldown", this.emconCooldownTicks);
        tag.putInt("EmconRearm", this.emconRearmTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        if (tag.contains("Enabled")) this.enabled = tag.getBoolean("Enabled");
        this.autoEmcon = !tag.contains("AutoEmcon") || tag.getBoolean("AutoEmcon");
        this.trackedContacts = tag.getInt("TrackedContacts");
        this.disableTicks = Math.max(0, tag.getInt("DisableTicks"));
        this.emconCooldownTicks = Math.max(0, tag.getInt("EmconCooldown"));
        this.emconRearmTicks = Math.max(0, tag.getInt("EmconRearm"));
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
