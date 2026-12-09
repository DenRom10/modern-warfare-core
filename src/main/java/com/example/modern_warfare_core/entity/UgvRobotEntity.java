package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.block.LandmineBlock;
import com.example.modern_warfare_core.block.MissileDepotBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Tracked Unmanned Ground Vehicle — НРК «Терміт» (Termit UGV).
 * Supports 3 operational roles:
 * <ul>
 *   <li>{@link UgvMode#LOGISTICS}: autonomously shuttles ammo from nearby Missile Depots to Flak Turrets, Howitzers, and Launchers.</li>
 *   <li>{@link UgvMode#MINELAYER}: remote-piloted mine layer carrying up to 8 TM-62 anti-tank mines.</li>
 *   <li>{@link UgvMode#KAMIKAZE}: heavy breaching/demolition UGV carrying a 40kg shaped charge.</li>
 * </ul>
 */
public class UgvRobotEntity extends Entity {
    public static final int MAX_MINES = 8;
    public static final double MAX_RANGE = 420.0D;
    private static final int LOGISTICS_RADIUS = 36;

    public enum UgvMode {
        LOGISTICS("ugv.mode.logistics"),
        MINELAYER("ugv.mode.minelayer"),
        KAMIKAZE("ugv.mode.kamikaze");

        private final String langSuffix;

        UgvMode(String langSuffix) {
            this.langSuffix = langSuffix;
        }

        public String getTranslationKey() {
            return "message.modern_warfare_core." + this.langSuffix;
        }

        public UgvMode next() {
            UgvMode[] vals = values();
            return vals[(this.ordinal() + 1) % vals.length];
        }

        public static UgvMode byOrdinal(int idx) {
            UgvMode[] vals = values();
            return (idx >= 0 && idx < vals.length) ? vals[idx] : LOGISTICS;
        }
    }

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(UgvRobotEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(UgvRobotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(UgvRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MINES =
            SynchedEntityData.defineId(UgvRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(UgvRobotEntity.class, EntityDataSerializers.BOOLEAN);

    public transient boolean clientControlled = false;
    public transient float trackPhase = 0.0F;

    private float health = 36.0F;
    private float turnYawRate = 0.0F;
    private double driveSpeed = 0.0D;
    private int mineCooldown = 0;
    private int logisticsScanTicker = 0;
    private ItemStack carriedCargo = ItemStack.EMPTY;
    @Nullable
    private BlockPos navGoalPos;
    private boolean headingToDepot = true;

    private int lastControlTick = -100;
    @Nullable
    private UUID pilotUUID;
    private boolean inputForward, inputBackward, inputLeft, inputRight, inputBoost;
    private float targetCamYaw;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot;

    public UgvRobotEntity(EntityType<? extends UgvRobotEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.setMaxUpStep(1.1F);
    }

    public UgvRobotEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(ModernWarfareCore.UGV_ROBOT_ENTITY.get(), level);
        this.setPos(x, y, z);
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
            this.setYRot(owner.getYRot());
            this.yRotO = owner.getYRot();
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_MODE, UgvMode.LOGISTICS.ordinal());
        this.entityData.define(DATA_MINES, 4);
        this.entityData.define(DATA_CARRYING, false);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dims) {
        return 0.72F;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner == null || TargetClassifier.isOwnerFriendly(this.level(), owner, player.getUUID());
    }

    public boolean isPiloted() {
        return this.entityData.get(DATA_PILOTED);
    }

    public UgvMode getMode() {
        return UgvMode.byOrdinal(this.entityData.get(DATA_MODE));
    }

    public int getMinesRemaining() {
        return this.entityData.get(DATA_MINES);
    }

    public boolean isCarryingCargo() {
        return this.entityData.get(DATA_CARRYING);
    }

    public void startPiloting(ServerPlayer player) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.entityData.set(DATA_PILOTED, true);
        DroneCameraChunkLoader.updateCameraChunks(player, this);
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new StartFpvControlPacket(this.getId(), true));
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.ugv_connected",
                Component.translatable(getMode().getTranslationKey())).withStyle(ChatFormatting.GREEN), true);
    }

    public void setPiloted(boolean piloted) {
        this.entityData.set(DATA_PILOTED, piloted);
        if (!piloted) {
            this.inputForward = this.inputBackward = this.inputLeft = this.inputRight = this.inputBoost = false;
            if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel sl) {
                if (sl.getPlayerByUUID(this.pilotUUID) instanceof ServerPlayer sp) {
                    NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                            new StartFpvControlPacket(this.getId(), false));
                    DroneCameraChunkLoader.releasePlayer(sp);
                }
            }
            this.pilotUUID = null;
        }
    }

    public void applyControlInputs(ServerPlayer player, boolean forward, boolean backward,
                                   boolean left, boolean right, boolean boost, float yawDeg) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.inputForward = forward;
        this.inputBackward = backward;
        this.inputLeft = left;
        this.inputRight = right;
        this.inputBoost = boost;
        this.targetCamYaw = yawDeg;
        this.entityData.set(DATA_PILOTED, true);
    }

    public void cycleMode(@Nullable Player player) {
        UgvMode next = getMode().next();
        this.entityData.set(DATA_MODE, next.ordinal());
        this.navGoalPos = null;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.NEUTRAL, 0.7F, 1.25F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.ugv_mode_changed",
                    Component.translatable(next.getTranslationKey())).withStyle(ChatFormatting.GOLD), true);
        }
    }

    public void triggerAction(@Nullable ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        UgvMode mode = getMode();
        if (mode == UgvMode.KAMIKAZE) {
            explode();
            return;
        }
        if (mode == UgvMode.MINELAYER) {
            if (this.mineCooldown > 0) return;
            int mines = getMinesRemaining();
            if (mines <= 0) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.ugv_no_mines")
                            .withStyle(ChatFormatting.RED), true);
                }
                return;
            }
            float yawRad = (float) Math.toRadians(this.getYRot());
            double dropX = this.getX() + Math.sin(yawRad) * 1.15D;
            double dropZ = this.getZ() - Math.cos(yawRad) * 1.15D;
            BlockPos dropPos = BlockPos.containing(dropX, this.getY() + 0.25D, dropZ);
            if (LandmineBlock.tryPlantMine(sl, dropPos, getOwnerUUID())) {
                this.entityData.set(DATA_MINES, mines - 1);
                this.mineCooldown = 20;
                sl.playSound(null, dropPos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.9F, 0.75F);
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.ugv_mine_planted",
                            mines - 1, MAX_MINES).withStyle(ChatFormatting.YELLOW), true);
                }
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);

        if (player.isShiftKeyDown() && !isPiloted() && isOwnedBy(player)) {
            if (!this.carriedCargo.isEmpty()) {
                if (!player.addItem(this.carriedCargo.copy())) player.drop(this.carriedCargo.copy(), false);
                this.carriedCargo = ItemStack.EMPTY;
            }
            ItemStack item = new ItemStack(ModernWarfareCore.UGV_ROBOT_ITEM.get());
            if (!player.addItem(item)) player.drop(item, false);
            this.discard();
            return InteractionResult.SUCCESS;
        }

        if (held.getItem() == ModernWarfareCore.LANDMINE_ITEM.get()) {
            int cur = getMinesRemaining();
            if (cur < MAX_MINES) {
                this.entityData.set(DATA_MINES, cur + 1);
                if (!player.getAbilities().instabuild) held.shrink(1);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.8F, 1.1F);
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.ugv_mine_loaded",
                        cur + 1, MAX_MINES).withStyle(ChatFormatting.GREEN), true);
                return InteractionResult.SUCCESS;
            }
        }

        if (isOwnedBy(player) && !isPiloted()) {
            cycleMode(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    public void repairFull() {
        this.health = 36.0F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) return false;
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.45F, 1.25F);
        if (this.health <= 0.0F) {
            if (getMode() == UgvMode.KAMIKAZE || getMinesRemaining() >= 2) {
                explode();
            } else {
                dropCargo();
                this.discard();
            }
        }
        return true;
    }

    private void dropCargo() {
        if (!this.carriedCargo.isEmpty() && this.level() instanceof ServerLevel sl) {
            this.spawnAtLocation(this.carriedCargo.copy());
            this.carriedCargo = ItemStack.EMPTY;
            this.entityData.set(DATA_CARRYING, false);
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.4D, this.getZ(), 10, 0.3D, 0.2D, 0.3D, 0.02D);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = 3;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps
                );
                if (!this.clientControlled) {
                    this.setYRot((float) (this.getYRot() + Mth.wrapDegrees(this.lerpYRot - this.getYRot()) / this.lerpSteps));
                }
                this.lerpSteps--;
            }
            this.trackPhase += (float) this.getDeltaMovement().horizontalDistance() * 3.5F;
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        if (this.mineCooldown > 0) this.mineCooldown--;

        if (isPiloted()) {
            Player pilot = this.pilotUUID != null ? sl.getPlayerByUUID(this.pilotUUID) : null;
            if (pilot == null || !pilot.isAlive() || (this.tickCount - this.lastControlTick) > 25) {
                setPiloted(false);
            } else if (pilot.distanceToSqr(this) > MAX_RANGE * MAX_RANGE
                    && !com.example.modern_warfare_core.world.ElectronicWarfareManager.isLinkedViaRepeater(sl, pilot.position(), this.position())) {
                if (pilot instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.modern_warfare_core.drone_signal_lost"), true);
                }
                setPiloted(false);
            } else if (pilot instanceof ServerPlayer sp) {
                DroneCameraChunkLoader.updateCameraChunks(sp, this);
            }
        }

        if (isPiloted()) {
            float desiredYawRate = 0.0F;
            if (this.inputLeft && !this.inputRight) desiredYawRate = -4.2F;
            else if (this.inputRight && !this.inputLeft) desiredYawRate = 4.2F;
            else if (this.inputForward) {
                float diff = Mth.wrapDegrees(this.targetCamYaw - this.getYRot());
                desiredYawRate = Mth.clamp(diff * 0.11F, -3.4F, 3.4F);
            }
            this.turnYawRate = Mth.lerp(0.22F, this.turnYawRate, desiredYawRate);
            this.setYRot(Mth.wrapDegrees(this.getYRot() + this.turnYawRate));

            double maxSpd = this.inputBoost ? 0.36D : 0.24D;
            double goalSpd = this.inputForward ? maxSpd : (this.inputBackward ? -maxSpd * 0.6D : 0.0D);
            this.driveSpeed = Mth.lerp(0.20D, this.driveSpeed, goalSpd);
        } else if (getMode() == UgvMode.LOGISTICS) {
            tickAutonomousLogistics(sl);
        } else {
            this.turnYawRate = Mth.lerp(0.25F, this.turnYawRate, 0.0F);
            this.driveSpeed *= 0.78D;
        }

        float yawRad = (float) Math.toRadians(this.getYRot());
        double vx = -Math.sin(yawRad) * this.driveSpeed;
        double vz = Math.cos(yawRad) * this.driveSpeed;
        double vy = this.onGround() ? -0.02D : Math.max(-0.55D, this.getDeltaMovement().y - 0.06D);

        Vec3 motion = new Vec3(vx, vy, vz);
        this.setDeltaMovement(motion);
        this.move(MoverType.SELF, motion);

        if (this.horizontalCollision && Math.abs(this.driveSpeed) > 0.08D && this.onGround()) {
            this.setDeltaMovement(vx, 0.24D, vz);
        }

        if (isPiloted() && getMode() == UgvMode.KAMIKAZE && this.inputBoost && this.horizontalCollision) {
            explode();
        }
    }

    private void tickAutonomousLogistics(ServerLevel sl) {
        this.logisticsScanTicker++;
        if (this.navGoalPos == null || this.logisticsScanTicker >= 40) {
            this.logisticsScanTicker = 0;
            if (this.carriedCargo.isEmpty()) {
                this.headingToDepot = true;
                this.navGoalPos = findNearestDepotWithAmmo(sl);
            } else {
                this.headingToDepot = false;
                this.navGoalPos = findNearestConsumerFor(sl, this.carriedCargo);
                if (this.navGoalPos == null) {
                    // Return unused cargo to nearest depot
                    this.headingToDepot = true;
                    this.navGoalPos = findNearestAnyDepot(sl);
                }
            }
        }

        if (this.navGoalPos == null) {
            this.turnYawRate = Mth.lerp(0.25F, this.turnYawRate, 0.0F);
            this.driveSpeed *= 0.80D;
            return;
        }

        double dx = (this.navGoalPos.getX() + 0.5D) - this.getX();
        double dz = (this.navGoalPos.getZ() + 0.5D) - this.getZ();
        double distSq = dx * dx + dz * dz;

        if (distSq <= 5.2D) {
            this.driveSpeed *= 0.65D;
            BlockEntity be = sl.getBlockEntity(this.navGoalPos);
            if (this.headingToDepot && be instanceof MissileDepotBlockEntity depot) {
                if (this.carriedCargo.isEmpty()) {
                    ItemStackHandler inv = depot.getInventory();
                    for (int i = 0; i < inv.getSlots(); i++) {
                        ItemStack s = inv.getStackInSlot(i);
                        if (!s.isEmpty() && findNearestConsumerFor(sl, s) != null) {
                            this.carriedCargo = inv.extractItem(i, 1, false);
                            this.entityData.set(DATA_CARRYING, !this.carriedCargo.isEmpty());
                            sl.playSound(null, this.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.5F, 1.15F);
                            break;
                        }
                    }
                } else {
                    ItemStackHandler inv = depot.getInventory();
                    for (int i = 0; i < inv.getSlots() && !this.carriedCargo.isEmpty(); i++) {
                        this.carriedCargo = inv.insertItem(i, this.carriedCargo, false);
                    }
                    this.entityData.set(DATA_CARRYING, !this.carriedCargo.isEmpty());
                }
            } else if (!this.headingToDepot && !this.carriedCargo.isEmpty()) {
                if (tryDeliverTo(be, this.carriedCargo)) {
                    this.carriedCargo = ItemStack.EMPTY;
                    this.entityData.set(DATA_CARRYING, false);
                    sl.playSound(null, this.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.55F, 0.95F);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            this.navGoalPos.getX() + 0.5D, this.navGoalPos.getY() + 1.1D, this.navGoalPos.getZ() + 0.5D,
                            3, 0.2D, 0.1D, 0.2D, 0.0D);
                }
            }
            this.navGoalPos = null;
            return;
        }

        float desiredYaw = (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI));
        float diff = Mth.wrapDegrees(desiredYaw - this.getYRot());
        this.turnYawRate = Mth.lerp(0.22F, this.turnYawRate, Mth.clamp(diff * 0.16F, -3.5F, 3.5F));
        this.setYRot(Mth.wrapDegrees(this.getYRot() + this.turnYawRate));
        double spd = Math.abs(diff) > 55.0F ? 0.06D : 0.19D;
        this.driveSpeed = Mth.lerp(0.18D, this.driveSpeed, spd);
    }

    private boolean tryDeliverTo(@Nullable BlockEntity be, ItemStack cargo) {
        if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
            return launcher.getAmmo() < launcher.getMaxAmmoPublic() && launcher.reloadFromDepot(cargo);
        }
        if (be instanceof FlakTurretBlockEntity flak && cargo.getItem() == ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get()) {
            return flak.tryAddAmmo(FlakTurretBlockEntity.AMMO_BOX_REFILL);
        }
        if (be instanceof HowitzerBlockEntity howitzer) {
            return howitzer.tryLoadShell(cargo);
        }
        return false;
    }

    @Nullable
    private BlockPos findNearestDepotWithAmmo(ServerLevel sl) {
        BlockPos origin = this.blockPosition();
        BlockPos best = null;
        double bestSq = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                origin.offset(-LOGISTICS_RADIUS, -6, -LOGISTICS_RADIUS),
                origin.offset(LOGISTICS_RADIUS, 6, LOGISTICS_RADIUS))) {
            if (!sl.isLoaded(p)) continue;
            BlockEntity be = sl.getBlockEntity(p);
            if (be instanceof MissileDepotBlockEntity depot && depot.getTotalItemCount() > 0) {
                double d = p.distSqr(origin);
                if (d < bestSq) {
                    bestSq = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    @Nullable
    private BlockPos findNearestAnyDepot(ServerLevel sl) {
        BlockPos origin = this.blockPosition();
        BlockPos best = null;
        double bestSq = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                origin.offset(-LOGISTICS_RADIUS, -6, -LOGISTICS_RADIUS),
                origin.offset(LOGISTICS_RADIUS, 6, LOGISTICS_RADIUS))) {
            if (!sl.isLoaded(p)) continue;
            if (sl.getBlockEntity(p) instanceof MissileDepotBlockEntity) {
                double d = p.distSqr(origin);
                if (d < bestSq) {
                    bestSq = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    @Nullable
    private BlockPos findNearestConsumerFor(ServerLevel sl, ItemStack stack) {
        BlockPos origin = this.blockPosition();
        BlockPos best = null;
        double bestSq = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                origin.offset(-LOGISTICS_RADIUS, -6, -LOGISTICS_RADIUS),
                origin.offset(LOGISTICS_RADIUS, 6, LOGISTICS_RADIUS))) {
            if (!sl.isLoaded(p)) continue;
            BlockEntity be = sl.getBlockEntity(p);
            boolean match = false;
            if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
                match = launcher.getAmmo() < launcher.getMaxAmmoPublic() && launcher.matchesAmmoStack(stack);
            } else if (be instanceof FlakTurretBlockEntity flak) {
                match = stack.getItem() == ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get()
                        && flak.getAmmo() < FlakTurretBlockEntity.MAX_AMMO;
            } else if (be instanceof HowitzerBlockEntity howitzer) {
                match = howitzer.canAcceptShell(stack);
            }
            if (match) {
                double d = p.distSqr(origin);
                if (d < bestSq) {
                    bestSq = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    private void explode() {
        if (this.level().isClientSide || this.isRemoved() || !(this.level() instanceof ServerLevel sl)) return;
        setPiloted(false);
        Entity owner = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
        WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY() + 0.4D, this.getZ(),
                WarheadType.SHAPED_CHARGE, 6.2F, 42.0F);
        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (isPiloted()) setPiloted(false);
            DroneCameraChunkLoader.releaseByEntity(sl, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID o = getOwnerUUID();
        if (o != null) tag.putUUID("OwnerUUID", o);
        tag.putFloat("Health", this.health);
        tag.putInt("Mode", getMode().ordinal());
        tag.putInt("Mines", getMinesRemaining());
        if (!this.carriedCargo.isEmpty()) {
            tag.put("Cargo", this.carriedCargo.save(new CompoundTag()));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Mode")) this.entityData.set(DATA_MODE, UgvMode.byOrdinal(tag.getInt("Mode")).ordinal());
        if (tag.contains("Mines")) this.entityData.set(DATA_MINES, Mth.clamp(tag.getInt("Mines"), 0, MAX_MINES));
        if (tag.contains("Cargo", 10)) {
            this.carriedCargo = ItemStack.of(tag.getCompound("Cargo"));
            this.entityData.set(DATA_CARRYING, !this.carriedCargo.isEmpty());
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
