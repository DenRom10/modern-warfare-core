package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.DroneControllerItem;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.item.WarheadItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public abstract class AbstractStrategicLauncherBlockEntity extends BlockEntity {
    public static final byte SLOT_EMPTY = 0;
    public static final byte SLOT_PRIMARY = 1;
    public static final byte SLOT_SECONDARY = 2;
    public static final byte SLOT_JET_SHAHED = 3;
    public static final byte SLOT_BOBER = 4;
    public static final byte SLOT_GERBERA = 5;
    public static final byte SLOT_RECON = 6;
    public static final byte SLOT_LYUTYI = 7;
    public static final byte SLOT_SHAHED_131 = 8;
    public static final byte SLOT_HAROP = 9;
    public static final byte SLOT_NEPTUNE = 10;
    public static final byte SLOT_TAURUS = 11;
    public static final byte SLOT_TOMAHAWK = 12;
    public static final byte SLOT_PALIANYTSIA = 13;
    public static final byte SLOT_TREMBITA = 14;
    public static final byte SLOT_ISKANDER = 15;
    public static final byte SLOT_GMLRS = 16;
    public static final byte SLOT_PRSM = 17;
    public static final byte SLOT_SAPSAN = 18;
    public static final byte SLOT_SWITCHBLADE = 19;
    public static final byte SLOT_BAYRAKTAR = 20;
    public static final byte SLOT_FPV = 21;
    public static final byte SLOT_FIBER_FPV = 22;
    public static final byte SLOT_HARM = 23;
    public static final byte SLOT_INTERCEPTOR_FPV = 24;
    public static final byte SLOT_VAMPIRE = 25;

    protected int targetX;
    protected int targetY;
    protected int targetZ;
    protected boolean hasTarget = false;
    protected int ammo = 0;
    protected final byte[] slotTypes;
    protected int cooldown = 0;
    protected int armingTicks = 0;
    protected int salvoRemaining = 0;
    protected int salvoDelay = 0;
    protected int recoilTimer = 0;
    protected boolean salvoMode = false;
    protected boolean wasPowered = false;
    protected boolean suppressDropOnRemove = false;
    @Nullable
    protected UUID pendingShooterUUID;
    @Nullable
    protected UUID ownerUUID;
    protected final List<BlockPos> routePoints = new ArrayList<>(8);
    protected WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;

    // Client-side smooth animation state (for BlockEntityRenderers)
    public float clientYaw = 0.0F;
    public float prevClientYaw = 0.0F;
    public float clientElevation = 18.0F;
    public float prevClientElevation = 18.0F;
    public float clientHatch = 0.0F;
    public float prevClientHatch = 0.0F;
    public float clientRecoil = 0.0F;
    public float prevClientRecoil = 0.0F;
    private boolean clientAnimInitialized = false;

    private final IItemHandler autoloaderHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return getMaxAmmo();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            if (slot < 0 || slot >= slotTypes.length || slotTypes[slot] == SLOT_EMPTY) {
                return ItemStack.EMPTY;
            }
            return createDropStackForSlot(slotTypes[slot]);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isMatchingAmmo(stack)) {
                return stack;
            }
            if (slot < 0 || slot >= slotTypes.length || slotTypes[slot] != SLOT_EMPTY) {
                return stack;
            }
            if (!simulate && level != null && !level.isClientSide) {
                byte type = resolveSlotType(stack);
                if (type == SLOT_EMPTY) return stack;
                slotTypes[slot] = type;
                recountAmmo();
                onAmmoLoaded(stack);
                setChanged();
                updateLoadedBlockState();
                syncToClients();
                level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 0.55F, 0.95F);
            }
            if (stack.getCount() <= 1) {
                return ItemStack.EMPTY;
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(1);
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Prevent hoppers underneath from pulling loaded live missiles out of the launcher
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isMatchingAmmo(stack);
        }
    };

    private LazyOptional<IItemHandler> itemHandlerCap = LazyOptional.of(() -> this.autoloaderHandler);

    protected AbstractStrategicLauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.slotTypes = new byte[Math.max(1, getMaxAmmo())];
    }

    protected abstract int getMaxAmmo();

    protected abstract int getCooldownTicks();

    protected abstract int getArmingDurationTicks();

    protected abstract int getRippleIntervalTicks();

    protected abstract float getRestElevationDeg();

    protected abstract float getReadyElevationDeg();

    protected abstract float getLaunchElevationDeg();

    protected abstract boolean isMatchingAmmo(ItemStack stack);

    protected byte resolveSlotType(ItemStack stack) {
        return isMatchingAmmo(stack) ? SLOT_PRIMARY : SLOT_EMPTY;
    }

    protected boolean requiresTargetForSlot(byte slotType) {
        return true;
    }

    protected boolean isTargetSatisfiedForNextSlot() {
        if (this.hasTarget) return true;
        int next = findNextLoadedSlot();
        return next >= 0 && !requiresTargetForSlot(this.slotTypes[next]);
    }

    protected abstract ItemStack createDropStackForSlot(byte slotType);

    protected abstract String getLoadedTranslationKey();

    protected abstract String getLaunchedTranslationKey(byte slotType);

    protected abstract SoundEvent getLaunchSound();

    protected abstract float getLaunchSoundPitch(byte slotType);

    protected abstract TacticalNetworkManager.NodeType getNetworkNodeType();

    protected abstract Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                                      Vec3 targetPos, Direction facing, int slotIndex, byte slotType);

    public String getHudAmmoSummary() {
        return this.ammo + "/" + getMaxAmmo();
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.85D, 3.85D, 1.85D);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.itemHandlerCap = LazyOptional.of(() -> this.autoloaderHandler);
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, getNetworkNodeType());
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        this.itemHandlerCap.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return this.itemHandlerCap.cast();
        }
        return super.getCapability(cap, side);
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
        this.setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public int getAmmo() {
        return this.ammo;
    }

    public int getMaxAmmoPublic() {
        return getMaxAmmo();
    }

    public byte getSlotType(int slot) {
        if (slot < 0 || slot >= this.slotTypes.length) return SLOT_EMPTY;
        return this.slotTypes[slot];
    }

    public int getCooldownRemaining() {
        return this.cooldown;
    }

    public int getArmingTicksRemaining() {
        return this.armingTicks;
    }

    public boolean isArming() {
        return this.armingTicks > 0;
    }

    public boolean isSalvoFiring() {
        return this.salvoRemaining > 0;
    }

    public boolean isSalvoMode() {
        return this.salvoMode;
    }

    public int getRecoilTimer() {
        return this.recoilTimer;
    }

    public float getArmingProgress() {
        int dur = Math.max(1, getArmingDurationTicks());
        if (this.armingTicks <= 0) return 0.0F;
        return Mth.clamp(1.0F - (float) this.armingTicks / (float) dur, 0.0F, 1.0F);
    }

    public boolean hasTarget() {
        return this.hasTarget;
    }

    @Nullable
    public BlockPos getTargetBlockPos() {
        return this.hasTarget ? new BlockPos(this.targetX, this.targetY, this.targetZ) : null;
    }

    public int getRoutePointCount() {
        return this.routePoints.size();
    }

    public WarheadType getWarheadType() {
        return this.warheadType;
    }

    public int getComparatorSignal() {
        int max = Math.max(1, getMaxAmmo());
        if (this.ammo <= 0) return 0;
        return Mth.clamp(1 + Math.round((float) (this.ammo - 1) / (float) Math.max(1, max - 1) * 14.0F), 1, 15);
    }

    public float computeDesiredYawDeg() {
        if (this.hasTarget) {
            double dx = (this.targetX + 0.5D) - (this.worldPosition.getX() + 0.5D);
            double dz = (this.targetZ + 0.5D) - (this.worldPosition.getZ() + 0.5D);
            if (dx * dx + dz * dz > 0.25D) {
                return (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI));
            }
        }
        Direction facing = getBlockState().hasProperty(AbstractStrategicLauncherBlock.FACING)
                ? getBlockState().getValue(AbstractStrategicLauncherBlock.FACING)
                : Direction.NORTH;
        return facing.toYRot();
    }

    public Vec3 computeHorizontalAimDir() {
        if (this.hasTarget) {
            double dx = (this.targetX + 0.5D) - (this.worldPosition.getX() + 0.5D);
            double dz = (this.targetZ + 0.5D) - (this.worldPosition.getZ() + 0.5D);
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.25D) {
                return new Vec3(dx / len, 0.0D, dz / len);
            }
        }
        Direction facing = getBlockState().hasProperty(AbstractStrategicLauncherBlock.FACING)
                ? getBlockState().getValue(AbstractStrategicLauncherBlock.FACING)
                : Direction.NORTH;
        return new Vec3(facing.getStepX(), 0.0D, facing.getStepZ());
    }

    protected void recountAmmo() {
        int count = 0;
        for (byte b : this.slotTypes) {
            if (b != SLOT_EMPTY) count++;
        }
        this.ammo = count;
    }

    protected int findFirstEmptySlot() {
        for (int i = 0; i < this.slotTypes.length; i++) {
            if (this.slotTypes[i] == SLOT_EMPTY) return i;
        }
        return -1;
    }

    protected int findNextLoadedSlot() {
        for (int i = 0; i < this.slotTypes.length; i++) {
            if (this.slotTypes[i] != SLOT_EMPTY) return i;
        }
        return -1;
    }

    public void setSuppressDropOnRemove(boolean suppress) {
        this.suppressDropOnRemove = suppress;
    }

    public void dropStoredAmmo() {
        if (this.suppressDropOnRemove || this.level == null || this.level.isClientSide) return;
        for (int i = 0; i < this.slotTypes.length; i++) {
            byte t = this.slotTypes[i];
            if (t != SLOT_EMPTY) {
                ItemStack drop = createDropStackForSlot(t);
                if (!drop.isEmpty()) {
                    Containers.dropItemStack(this.level,
                            this.worldPosition.getX() + 0.5D,
                            this.worldPosition.getY() + 0.6D,
                            this.worldPosition.getZ() + 0.5D,
                            drop);
                }
                this.slotTypes[i] = SLOT_EMPTY;
            }
        }
        this.ammo = 0;
        this.armingTicks = 0;
        this.salvoRemaining = 0;
    }

    public boolean setWarheadFromDepot(WarheadType type) {
        if (this.level == null || this.level.isClientSide || type == null || this.warheadType == type) {
            return false;
        }
        this.warheadType = type;
        this.setChanged();
        syncToClients();
        return true;
    }

    public boolean matchesAmmoStack(ItemStack stack) {
        return !stack.isEmpty() && isMatchingAmmo(stack);
    }

    protected void onAmmoLoaded(ItemStack stack) {
    }

    public boolean setTargetFromNetwork(int x, int y, int z, List<BlockPos> route, @Nullable UUID ownerId) {
        if (this.level == null || this.level.isClientSide) return false;
        if (y < this.level.getMinBuildHeight() || y > this.level.getMaxBuildHeight()) return false;
        double targetDistance = Math.sqrt(this.worldPosition.distSqr(new BlockPos(x, y, z)));
        if (targetDistance > TargetDesignatorItem.LASER_RANGE) return false;

        this.targetX = x;
        this.targetY = y;
        this.targetZ = z;
        this.routePoints.clear();
        if (route != null) {
            for (int i = 0; i < route.size() && i < 8; i++) {
                BlockPos pt = route.get(i);
                if (pt.getY() >= this.level.getMinBuildHeight() && pt.getY() <= this.level.getMaxBuildHeight()) {
                    this.routePoints.add(pt.immutable());
                }
            }
        }
        this.hasTarget = true;
        if (ownerId != null) {
            this.ownerUUID = ownerId;
        }
        this.setChanged();
        syncToClients();
        return true;
    }

    /**
     * Live target coordinate update pushed from a friendly orbiting Recon Drone ("Shark" / "Leleka-100").
     * Preserves any manual waypoint route and ignores launchers currently arming or mid-salvo.
     */
    public boolean setReconTarget(BlockPos pos, @Nullable UUID ownerId) {
        if (this.level == null || this.level.isClientSide || pos == null) return false;
        if (this.armingTicks > 0 || this.salvoRemaining > 0) return false;
        if (pos.getY() < this.level.getMinBuildHeight() || pos.getY() > this.level.getMaxBuildHeight()) return false;
        double targetDistance = Math.sqrt(this.worldPosition.distSqr(pos));
        if (targetDistance > TargetDesignatorItem.LASER_RANGE) return false;

        boolean changed = !this.hasTarget
                || this.targetX != pos.getX()
                || this.targetY != pos.getY()
                || this.targetZ != pos.getZ();
        this.targetX = pos.getX();
        this.targetY = pos.getY();
        this.targetZ = pos.getZ();
        this.hasTarget = true;
        if (this.ownerUUID == null && ownerId != null) {
            this.ownerUUID = ownerId;
        }
        if (changed) {
            this.setChanged();
            syncToClients();
        }
        return true;
    }

    public boolean triggerNetworkLaunch(@Nullable ServerPlayer commander) {
        return triggerDelayedNetworkLaunch(commander, 0);
    }

    /**
     * Triggers a launcher with an optional Time-on-Target (TOT) synchronization delay
     * so heterogeneous missiles, drones, and artillery reach the target simultaneously.
     */
    public boolean triggerDelayedNetworkLaunch(@Nullable ServerPlayer commander, int extraDelayTicks) {
        if (!(this.level instanceof ServerLevel) || !isTargetSatisfiedForNextSlot() || this.ammo <= 0
                || this.cooldown > 0 || this.armingTicks > 0 || this.salvoRemaining > 0) {
            return false;
        }
        if (!beginLaunchSequence(commander)) {
            return false;
        }
        if (extraDelayTicks > 0) {
            this.armingTicks += Math.min(480, extraDelayTicks);
            this.setChanged();
            syncToClients();
        }
        return true;
    }

    /**
     * Estimates total flight ticks (arming + route polyline cruise) for Time-on-Target swarm syncing.
     */
    public int estimateFlightTicksToTarget() {
        int nextSlot = findNextLoadedSlot();
        if (nextSlot < 0 || !this.hasTarget) return 0;
        byte st = this.slotTypes[nextSlot];
        if (!requiresTargetForSlot(st) && st != SLOT_HARM) return 0;

        double totalDist = 0.0D;
        double px = this.worldPosition.getX() + 0.5D;
        double py = this.worldPosition.getY() + 1.0D;
        double pz = this.worldPosition.getZ() + 0.5D;
        for (BlockPos wp : this.routePoints) {
            totalDist += Math.sqrt(Math.pow(wp.getX() + 0.5D - px, 2) + Math.pow(wp.getZ() + 0.5D - pz, 2));
            px = wp.getX() + 0.5D;
            py = wp.getY() + 0.5D;
            pz = wp.getZ() + 0.5D;
        }
        totalDist += Math.sqrt(Math.pow(this.targetX + 0.5D - px, 2)
                + Math.pow((this.targetY + 0.5D - py) * 0.5D, 2)
                + Math.pow(this.targetZ + 0.5D - pz, 2));

        double nominalSpeed = estimateNominalSpeedBlocksPerTick(st);
        TacticalNetworkManager.NodeType nodeType = getNetworkNodeType();
        int climbOverhead = switch (nodeType) {
            case BALLISTIC_LAUNCHER -> 45;
            case HIMARS_LAUNCHER -> 35;
            case TACTICAL_UAV_LAUNCHER -> 18;
            default -> 22;
        };
        return getArmingDurationTicks() + climbOverhead + Mth.clamp((int) Math.round(totalDist / Math.max(0.45D, nominalSpeed)), 15, 720);
    }

    protected double estimateNominalSpeedBlocksPerTick(byte slotType) {
        TacticalNetworkManager.NodeType nodeType = getNetworkNodeType();
        if (nodeType == TacticalNetworkManager.NodeType.BALLISTIC_LAUNCHER) {
            return switch (slotType) {
                case SLOT_SECONDARY -> 3.45D; // Hypersonic
                case SLOT_PRSM -> 2.75D;
                case SLOT_ISKANDER, SLOT_SAPSAN -> 2.55D;
                case SLOT_GMLRS -> 2.10D;
                default -> 2.40D;
            };
        }
        if (nodeType == TacticalNetworkManager.NodeType.HIMARS_LAUNCHER) {
            return switch (slotType) {
                case SLOT_PRSM -> 2.75D;
                case SLOT_PRIMARY -> 2.40D; // ATACMS
                default -> 2.10D; // GMLRS
            };
        }
        if (nodeType == TacticalNetworkManager.NodeType.CRUISE_LAUNCHER) {
            return switch (slotType) {
                case SLOT_HARM -> 2.35D;
                case SLOT_PALIANYTSIA -> 1.65D;
                case SLOT_NEPTUNE, SLOT_TAURUS, SLOT_TOMAHAWK -> 1.48D;
                case SLOT_TREMBITA -> 1.25D;
                default -> 1.42D;
            };
        }
        if (nodeType == TacticalNetworkManager.NodeType.TACTICAL_UAV_LAUNCHER) {
            return switch (slotType) {
                case SLOT_SWITCHBLADE -> 1.08D;
                case SLOT_SECONDARY -> 0.96D; // Lancet
                case SLOT_BAYRAKTAR -> 0.88D;
                default -> 0.82D;
            };
        }
        return switch (slotType) {
            case SLOT_PALIANYTSIA -> 1.65D;
            case SLOT_JET_SHAHED -> 1.45D;
            case SLOT_TREMBITA -> 1.25D;
            case SLOT_HAROP, SLOT_SWITCHBLADE -> 1.08D;
            case SLOT_SECONDARY -> 0.96D; // Lancet
            case SLOT_GERBERA -> 0.86D;
            case SLOT_BAYRAKTAR -> 0.88D;
            default -> 0.80D; // Shahed / Bober / Lyutyi
        };
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AbstractStrategicLauncherBlockEntity be) {
        if (!be.clientAnimInitialized) {
            be.clientYaw = be.computeDesiredYawDeg();
            be.prevClientYaw = be.clientYaw;
            be.clientElevation = be.ammo > 0 && be.hasTarget ? be.getReadyElevationDeg() : be.getRestElevationDeg();
            be.prevClientElevation = be.clientElevation;
            be.clientHatch = (be.ammo > 0 && (be.armingTicks > 0 || be.salvoRemaining > 0)) ? 1.0F : 0.0F;
            be.prevClientHatch = be.clientHatch;
            be.clientAnimInitialized = true;
        }

        be.prevClientYaw = be.clientYaw;
        be.prevClientElevation = be.clientElevation;
        be.prevClientHatch = be.clientHatch;
        be.prevClientRecoil = be.clientRecoil;

        float desiredYaw = be.computeDesiredYawDeg();
        float yawDiff = Mth.wrapDegrees(desiredYaw - be.clientYaw);
        float maxYawStep = (be.armingTicks > 0 || be.salvoRemaining > 0) ? 10.0F : 4.2F;
        be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(yawDiff, -maxYawStep, maxYawStep));

        float desiredElev;
        if (be.armingTicks > 0 || be.salvoRemaining > 0) {
            desiredElev = be.getLaunchElevationDeg();
        } else if (be.ammo > 0 && be.hasTarget) {
            desiredElev = be.getReadyElevationDeg();
        } else {
            desiredElev = be.getRestElevationDeg();
        }
        float elevStep = (be.armingTicks > 0 || be.salvoRemaining > 0) ? 3.2F : 1.4F;
        be.clientElevation = Mth.approach(be.clientElevation, desiredElev, elevStep);

        float desiredHatch = (be.armingTicks > 0 || be.salvoRemaining > 0 || be.recoilTimer > 0)
                ? 1.0F
                : (be.ammo > 0 && be.hasTarget ? 0.22F : 0.0F);
        be.clientHatch = Mth.lerp(0.22F, be.clientHatch, desiredHatch);

        float targetRecoil = be.recoilTimer > 0 ? Math.min(1.0F, be.recoilTimer / 8.0F) : 0.0F;
        if (be.recoilTimer > 0) {
            be.clientRecoil = Mth.lerp(0.45F, be.clientRecoil, targetRecoil);
        } else {
            be.clientRecoil = Mth.lerp(0.24F, be.clientRecoil, 0.0F);
        }
        if (be.armingTicks > 0 && be.armingTicks <= 14) {
            be.clientElevation += Mth.sin((level.getGameTime() & 255L) * 2.4F) * 0.25F;
        }

        if (be.recoilTimer > 0) {
            be.recoilTimer--;
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            if (!lowPower || level.getGameTime() % 2L == 0L) {
                level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                        pos.getX() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.45D,
                        pos.getY() + 1.05D,
                        pos.getZ() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.45D,
                        0.0D, 0.04D, 0.0D);
            }
        }
        if (be.armingTicks > 0) {
            be.armingTicks = Math.max(1, be.armingTicks - 1);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbstractStrategicLauncherBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean dirtySync = false;
        if (be.cooldown > 0) {
            be.cooldown--;
            if (be.cooldown == 0) {
                dirtySync = true;
            }
        }
        if (be.recoilTimer > 0) {
            be.recoilTimer--;
            if (be.recoilTimer == 0) {
                dirtySync = true;
            }
        }

        // Active arming countdown sequence
        if (be.armingTicks > 0) {
            if (!be.isTargetSatisfiedForNextSlot() || be.ammo <= 0) {
                be.armingTicks = 0;
                be.salvoRemaining = 0;
                be.pendingShooterUUID = null;
                dirtySync = true;
            } else {
                int dur = Math.max(1, be.getArmingDurationTicks());
                if (be.armingTicks % 8 == 0 || be.armingTicks == 4) {
                    float pitch = 0.9F + (1.0F - (float) be.armingTicks / (float) dur) * 0.85F;
                    serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.9F, pitch);
                }
                if (be.armingTicks <= 12 && be.armingTicks % 2 == 0) {
                    com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(serverLevel, ParticleTypes.CLOUD,
                            pos.getX() + 0.5D, pos.getY() + 0.55D, pos.getZ() + 0.5D,
                            2, 0.25D, 0.08D, 0.25D, 0.02D);
                    if (be.armingTicks <= 6) {
                        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(serverLevel, ParticleTypes.FLAME,
                                pos.getX() + 0.5D, pos.getY() + 0.65D, pos.getZ() + 0.5D,
                                2, 0.16D, 0.06D, 0.16D, 0.02D);
                    }
                }
                be.armingTicks--;
                if (be.armingTicks == 0) {
                    Player shooter = be.pendingShooterUUID != null ? serverLevel.getPlayerByUUID(be.pendingShooterUUID) : null;
                    be.executeFireOne(serverLevel, shooter);
                    if (be.salvoMode && be.ammo > 0) {
                        be.salvoRemaining = be.ammo;
                        be.salvoDelay = be.getRippleIntervalTicks();
                    } else {
                        be.salvoRemaining = 0;
                        be.pendingShooterUUID = null;
                        be.cooldown = be.getCooldownTicks();
                    }
                    dirtySync = true;
                }
            }
        } else if (be.salvoRemaining > 0) {
            if (!be.isTargetSatisfiedForNextSlot() || be.ammo <= 0) {
                be.salvoRemaining = 0;
                be.pendingShooterUUID = null;
                be.cooldown = be.getCooldownTicks();
                dirtySync = true;
            } else if (be.salvoDelay > 0) {
                be.salvoDelay--;
                if (be.salvoDelay == 4) {
                    serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.8F, 1.65F);
                }
            } else {
                Player shooter = be.pendingShooterUUID != null ? serverLevel.getPlayerByUUID(be.pendingShooterUUID) : null;
                be.executeFireOne(serverLevel, shooter);
                be.salvoRemaining = Math.min(be.salvoRemaining - 1, be.ammo);
                if (be.salvoRemaining > 0) {
                    be.salvoDelay = be.getRippleIntervalTicks();
                } else {
                    be.pendingShooterUUID = null;
                    be.cooldown = be.getCooldownTicks();
                }
                dirtySync = true;
            }
        }

        boolean shouldBeLoaded = be.ammo > 0;
        if (state.hasProperty(AbstractStrategicLauncherBlock.LOADED)
                && state.getValue(AbstractStrategicLauncherBlock.LOADED) != shouldBeLoaded) {
            level.setBlock(pos, state.setValue(AbstractStrategicLauncherBlock.LOADED, shouldBeLoaded), 3);
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
            dirtySync = true;
        }

        if (dirtySync) {
            be.setChanged();
            be.syncToClients();
        }
    }

    public void handleInteract(Player player, InteractionHand hand) {
        if (this.level == null || this.level.isClientSide) return;

        ItemStack held = player.getItemInHand(hand);

        // 0. Install Warhead module (consumes item in Survival)
        if (held.getItem() instanceof WarheadItem warheadItem) {
            WarheadType nextType = warheadItem.getType();
            if (this.warheadType == nextType) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.warhead_already_installed",
                                Component.translatable(nextType.getTranslationKey())).withStyle(ChatFormatting.YELLOW),
                        true);
                return;
            }
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            this.warheadType = nextType;
            this.ownerUUID = player.getUUID();
            this.setChanged();
            syncToClients();
            this.level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.warhead_installed",
                            Component.translatable(nextType.getTranslationKey())).withStyle(ChatFormatting.GOLD),
                    true);
            return;
        }

        // 1. Transfer GPS coordinates from Target Designator
        if (held.getItem() instanceof TargetDesignatorItem) {
            CompoundTag tag = held.getTag();
            if (tag != null && tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET)) {
                int tx = tag.getInt(TargetDesignatorItem.TAG_TARGET_X);
                int ty = tag.getInt(TargetDesignatorItem.TAG_TARGET_Y);
                int tz = tag.getInt(TargetDesignatorItem.TAG_TARGET_Z);
                List<BlockPos> uploadedRoute = new ArrayList<>(8);
                if (tag.contains(TargetDesignatorItem.TAG_ROUTE, 9)) {
                    ListTag route = tag.getList(TargetDesignatorItem.TAG_ROUTE, 10);
                    for (int i = 0; i < route.size() && i < 8; i++) {
                        CompoundTag point = route.getCompound(i);
                        uploadedRoute.add(new BlockPos(
                                point.getInt("X"),
                                point.getInt("Y"),
                                point.getInt("Z")));
                    }
                }
                if (!setTargetFromNetwork(tx, ty, tz, uploadedRoute, player.getUUID())) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                            true);
                    return;
                }

                double dist = Math.sqrt(this.worldPosition.distSqr(new BlockPos(targetX, targetY, targetZ)));
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launcher_target_received",
                                targetX, targetY, targetZ, Math.round(dist)).withStyle(ChatFormatting.GREEN),
                        true);
                this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.no_target_on_designator").withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }

        // 2. Load matching missile/drone ammo
        if (isMatchingAmmo(held)) {
            int slot = findFirstEmptySlot();
            if (slot >= 0) {
                byte type = resolveSlotType(held);
                this.slotTypes[slot] = type;
                recountAmmo();
                onAmmoLoaded(held);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.ownerUUID = player.getUUID();
                this.setChanged();
                updateLoadedBlockState();
                syncToClients();
                player.displayClientMessage(
                        Component.translatable(getLoadedTranslationKey(), this.ammo, getMaxAmmo()).withStyle(ChatFormatting.GREEN),
                        true);
                this.level.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 1.0F, 0.88F);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launcher_full", this.ammo, getMaxAmmo())
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return;
        }

        // 3. Shift + Right-Click: toggle SINGLE / SALVO mode (on multi-cell launchers) + show full status
        if (player.isShiftKeyDown()) {
            if (getMaxAmmo() > 1 && held.isEmpty()) {
                this.salvoMode = !this.salvoMode;
                this.setChanged();
                syncToClients();
                this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F,
                        this.salvoMode ? 1.45F : 0.95F);
            }
            String targetText = hasTarget
                    ? String.format("%d, %d, %d [%d WP]", targetX, targetY, targetZ, routePoints.size())
                    : "---";
            Component modeLabel = Component.translatable(this.salvoMode
                    ? "message.modern_warfare_core.launcher_mode.salvo"
                    : "message.modern_warfare_core.launcher_mode.single")
                    .withStyle(this.salvoMode ? ChatFormatting.GOLD : ChatFormatting.GREEN);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.launcher_status",
                            this.ammo, getMaxAmmo(), targetText, Math.max(0, (int) Math.ceil(this.cooldown / 20.0)))
                            .append(" | ")
                            .append(modeLabel)
                            .append(" | ")
                            .append(Component.translatable(this.warheadType.getTranslationKey()).withStyle(ChatFormatting.GOLD))
                            .withStyle(ChatFormatting.AQUA),
                    true);
            return;
        }

        // 4. Re-click while arming -> abort launch sequence safely
        if (this.armingTicks > 0 || this.salvoRemaining > 0) {
            this.armingTicks = 0;
            this.salvoRemaining = 0;
            this.pendingShooterUUID = null;
            this.setChanged();
            syncToClients();
            this.level.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.9F, 0.65F);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.launch_aborted").withStyle(ChatFormatting.YELLOW),
                    true);
            return;
        }

        // 5. Begin hydraulic arming & launch sequence
        beginLaunchSequence(player);
    }

    public void onRedstoneSignalChanged(boolean powered) {
        boolean risingEdge = powered && !this.wasPowered;
        this.wasPowered = powered;
        this.setChanged();
        if (risingEdge) {
            tryRedstoneLaunch();
        }
    }

    public void tryRedstoneLaunch() {
        if (this.level instanceof ServerLevel serverLevel && isTargetSatisfiedForNextSlot() && this.ammo > 0
                && this.cooldown <= 0 && this.armingTicks <= 0 && this.salvoRemaining <= 0) {
            Player owner = this.ownerUUID != null ? serverLevel.getPlayerByUUID(this.ownerUUID) : null;
            beginLaunchSequence(owner);
        }
    }

    public boolean reloadFromDepot(int amount) {
        if (this.level == null || this.level.isClientSide || amount <= 0) return false;
        int added = 0;
        for (int i = 0; i < amount; i++) {
            int slot = findFirstEmptySlot();
            if (slot < 0) break;
            this.slotTypes[slot] = SLOT_PRIMARY;
            added++;
        }
        if (added > 0) {
            recountAmmo();
            this.setChanged();
            updateLoadedBlockState();
            syncToClients();
            return true;
        }
        return false;
    }

    public boolean reloadFromDepot(ItemStack sourceStack) {
        if (this.level == null || this.level.isClientSide) return false;
        if (sourceStack.isEmpty() || !isMatchingAmmo(sourceStack)) return false;
        int slot = findFirstEmptySlot();
        if (slot < 0) return false;
        byte type = resolveSlotType(sourceStack);
        if (type == SLOT_EMPTY) return false;
        // Set slot type & hook BEFORE syncing state to clients so rendered nose matches immediately
        this.slotTypes[slot] = type;
        recountAmmo();
        onAmmoLoaded(sourceStack);
        this.setChanged();
        updateLoadedBlockState();
        syncToClients();
        return true;
    }

    protected boolean hasLaunchClearance(ServerLevel level) {
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos check = this.worldPosition.above(dy);
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    protected boolean beginLaunchSequence(@Nullable Player player) {
        if (!(this.level instanceof ServerLevel serverLevel)) return false;

        if (this.ammo <= 0) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_no_ammo").withStyle(ChatFormatting.RED),
                        true);
            }
            return false;
        }
        if (!isTargetSatisfiedForNextSlot()) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_no_target").withStyle(ChatFormatting.RED),
                        true);
            }
            return false;
        }
        if (this.cooldown > 0) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_cooldown").withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return false;
        }
        if (!hasLaunchClearance(serverLevel)) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launcher_blocked").withStyle(ChatFormatting.RED),
                        true);
            }
            return false;
        }

        this.armingTicks = Math.max(8, getArmingDurationTicks());
        this.pendingShooterUUID = player != null ? player.getUUID() : this.ownerUUID;
        this.setChanged();
        syncToClients();

        serverLevel.playSound(null, this.worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.9F, 0.72F);
        serverLevel.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.95F, 0.95F);
        if (player != null) {
            int shots = this.salvoMode ? this.ammo : 1;
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.launcher_arming",
                            shots, String.format("%.1f", this.armingTicks / 20.0D))
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
        return true;
    }

    protected void executeFireOne(ServerLevel serverLevel, @Nullable Player player) {
        int slot = findNextLoadedSlot();
        if (slot < 0) return;
        byte slotType = this.slotTypes[slot];

        Direction facing = getBlockState().hasProperty(AbstractStrategicLauncherBlock.FACING)
                ? getBlockState().getValue(AbstractStrategicLauncherBlock.FACING)
                : Direction.NORTH;

        int tx = this.targetX;
        int ty = this.targetY;
        int tz = this.targetZ;
        if (!this.hasTarget) {
            Vec3 fwd = computeHorizontalAimDir();
            tx = this.worldPosition.getX() + (int) Math.round(fwd.x * 64.0D);
            ty = this.worldPosition.getY() + 16;
            tz = this.worldPosition.getZ() + (int) Math.round(fwd.z * 64.0D);
        }
        Vec3 targetPos = new Vec3(tx + 0.5D, ty + 0.5D, tz + 0.5D);
        Entity projectile = createProjectileForSlot(serverLevel, player, targetPos, facing, slot, slotType);
        UUID effectiveOwner = player != null ? player.getUUID() : this.ownerUUID;

        if (projectile instanceof CruiseMissileEntity cruiseMissile) {
            cruiseMissile.setRoute(this.routePoints);
            cruiseMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) cruiseMissile.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof BallisticMissileEntity ballisticMissile) {
            ballisticMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) ballisticMissile.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof HypersonicMissileEntity hypersonicMissile) {
            hypersonicMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) hypersonicMissile.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof AbstractOwaDroneEntity owaDrone) {
            owaDrone.setRoute(this.routePoints);
            owaDrone.setWarheadType(this.warheadType);
            if (effectiveOwner != null) owaDrone.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof LancetDroneEntity lancetDrone) {
            lancetDrone.setRoute(this.routePoints);
            lancetDrone.setWarheadType(this.warheadType);
            if (effectiveOwner != null) lancetDrone.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof HarmMissileEntity harmMissile) {
            harmMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) harmMissile.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof ReconDroneEntity reconDrone) {
            if (effectiveOwner != null) reconDrone.setSyncedOwnerUUID(effectiveOwner);
        } else if (projectile instanceof FpvDroneEntity fpvDrone) {
            fpvDrone.setWarheadType(this.warheadType);
            if (effectiveOwner != null) fpvDrone.setOwnerUUID(effectiveOwner);
        }

        serverLevel.addFreshEntity(projectile);

        // Rich ignition backblast, ground dust wash ring & volumetric launch cloud
        double cx = this.worldPosition.getX() + 0.5D;
        double cy = this.worldPosition.getY() + 1.05D;
        double cz = this.worldPosition.getZ() + 0.5D;
        Vec3 launchDir = projectile.getDeltaMovement().lengthSqr() > 1.0E-4D
                ? projectile.getDeltaMovement().normalize()
                : new Vec3(0.0D, 1.0D, 0.0D);
        boolean isHeavyMissile = projectile instanceof BallisticMissileEntity
                || projectile instanceof HypersonicMissileEntity
                || projectile instanceof CruiseMissileEntity
                || projectile instanceof HarmMissileEntity
                || projectile instanceof GmlrsMissileEntity;
        float plumeScale = (projectile instanceof BallisticMissileEntity || projectile instanceof HypersonicMissileEntity)
                ? 1.55F : (isHeavyMissile ? 1.25F : 0.90F);
        com.example.modern_warfare_core.combat.CombatVfx.spawnSamLaunchPlume(
                serverLevel, new Vec3(cx, cy, cz), launchDir, false, plumeScale);
        com.example.modern_warfare_core.combat.CombatVfx.spawnBackblast(
                serverLevel, new Vec3(cx, cy, cz), launchDir, isHeavyMissile ? 1.25F : 0.95F);
        com.example.modern_warfare_core.world.CombatStatsManager.recordLaunch(serverLevel,
                com.example.modern_warfare_core.combat.TargetClassifier.getContactLabel(projectile));
        serverLevel.playSound(null, this.worldPosition, getLaunchSound(), SoundSource.BLOCKS, 2.3F, getLaunchSoundPitch(slotType));

        this.slotTypes[slot] = SLOT_EMPTY;
        recountAmmo();
        this.recoilTimer = 14;
        this.setChanged();
        updateLoadedBlockState();
        syncToClients();

        boolean cameraAutoLinked = false;
        if (player instanceof ServerPlayer sp) {
            if (projectile instanceof FpvDroneEntity fpv) {
                for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                    ItemStack invStack = sp.getInventory().getItem(i);
                    if (invStack.getItem() instanceof DroneControllerItem) {
                        DroneControllerItem.bindDrone(invStack, fpv);
                        break;
                    }
                }
                if (!this.salvoMode || this.ammo == 0) {
                    fpv.startPiloting(sp);
                    cameraAutoLinked = true;
                }
            } else if (projectile instanceof ReconDroneEntity recon && (!this.salvoMode || this.ammo == 0)) {
                recon.startViewing(sp);
                cameraAutoLinked = true;
            } else if (projectile instanceof VampireBomberEntity vampire && (!this.salvoMode || this.ammo == 0)) {
                vampire.startPiloting(sp);
                cameraAutoLinked = true;
            }
        }

        if (player != null && !cameraAutoLinked) {
            player.displayClientMessage(
                    Component.translatable(getLaunchedTranslationKey(slotType), tx, ty, tz)
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
    }

    protected void updateLoadedBlockState() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(AbstractStrategicLauncherBlock.LOADED)) {
                boolean loaded = this.ammo > 0;
                if (state.getValue(AbstractStrategicLauncherBlock.LOADED) != loaded) {
                    this.level.setBlock(this.worldPosition, state.setValue(AbstractStrategicLauncherBlock.LOADED, loaded), 3);
                }
            }
            this.level.updateNeighbourForOutputSignal(this.worldPosition, state.getBlock());
        }
    }

    protected void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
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

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.targetX = tag.getInt("TargetX");
        this.targetY = tag.getInt("TargetY");
        this.targetZ = tag.getInt("TargetZ");
        this.hasTarget = tag.getBoolean("HasTarget");
        this.cooldown = Math.max(0, tag.getInt("Cooldown"));
        this.armingTicks = Math.max(0, tag.getInt("ArmingTicks"));
        this.salvoRemaining = Math.max(0, tag.getInt("SalvoRemaining"));
        this.salvoDelay = Math.max(0, tag.getInt("SalvoDelay"));
        this.recoilTimer = Math.max(0, tag.getInt("RecoilTimer"));
        this.salvoMode = tag.getBoolean("SalvoMode");
        this.wasPowered = tag.getBoolean("WasPowered");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerUUID = tag.getUUID("OwnerUUID");
        }
        if (tag.hasUUID("PendingShooter")) {
            this.pendingShooterUUID = tag.getUUID("PendingShooter");
        } else {
            this.pendingShooterUUID = null;
        }

        Arrays.fill(this.slotTypes, SLOT_EMPTY);
        if (tag.contains("SlotTypes", 7)) {
            byte[] saved = tag.getByteArray("SlotTypes");
            for (int i = 0; i < this.slotTypes.length && i < saved.length; i++) {
                this.slotTypes[i] = saved[i];
            }
            recountAmmo();
        } else {
            // Backward compatibility with pre-3.4.1 launcher saves
            int legacyAmmo = Mth.clamp(tag.getInt("Ammo"), 0, this.slotTypes.length);
            byte legacyType = tag.getBoolean("HypersonicLoaded") ? SLOT_SECONDARY : SLOT_PRIMARY;
            for (int i = 0; i < legacyAmmo; i++) {
                this.slotTypes[i] = legacyType;
            }
            recountAmmo();
        }

        this.routePoints.clear();
        if (tag.contains("Route", 9)) {
            ListTag route = tag.getList("Route", 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag point = route.getCompound(i);
                this.routePoints.add(new BlockPos(
                        point.getInt("X"),
                        point.getInt("Y"),
                        point.getInt("Z")));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("TargetX", this.targetX);
        tag.putInt("TargetY", this.targetY);
        tag.putInt("TargetZ", this.targetZ);
        tag.putBoolean("HasTarget", this.hasTarget);
        tag.putInt("Ammo", this.ammo);
        tag.putByteArray("SlotTypes", this.slotTypes.clone());
        tag.putInt("Cooldown", this.cooldown);
        tag.putInt("ArmingTicks", this.armingTicks);
        tag.putInt("SalvoRemaining", this.salvoRemaining);
        tag.putInt("SalvoDelay", this.salvoDelay);
        tag.putInt("RecoilTimer", this.recoilTimer);
        tag.putBoolean("SalvoMode", this.salvoMode);
        tag.putBoolean("WasPowered", this.wasPowered);
        tag.putString("WarheadType", this.warheadType.name());
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        if (this.pendingShooterUUID != null) {
            tag.putUUID("PendingShooter", this.pendingShooterUUID);
        }
        ListTag route = new ListTag();
        for (BlockPos point : this.routePoints) {
            CompoundTag routePoint = new CompoundTag();
            routePoint.putInt("X", point.getX());
            routePoint.putInt("Y", point.getY());
            routePoint.putInt("Z", point.getZ());
            route.add(routePoint);
        }
        tag.put("Route", route);
    }
}
