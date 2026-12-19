package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.item.WarheadItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.UUID;

/**
 * BlockEntity for the 155mm M777 Howitzer.
 * Holds up to 8 shells (standard M795 HE/warhead or RAAM mine-laying shells),
 * receives GPS coordinates from Target Designators, Command Centers, or live Recon UAV orbits,
 * supports low/high-angle arcs, wind drift compensation, and Time-on-Target delayed firing.
 */
public class HowitzerBlockEntity extends BlockEntity {
    public static final int MAX_SHELLS = 8;
    public static final double MAX_RANGE = 420.0D;
    public static final double MUZZLE_SPEED = 2.65D;
    private static final int RELOAD_COOLDOWN = 45;

    public static final byte SHELL_EMPTY = 0;
    public static final byte SHELL_STANDARD = 1;
    public static final byte SHELL_MINE = 2;

    @Nullable
    private UUID ownerUUID;
    @Nullable
    private UUID pendingShooterUUID;
    private final byte[] shellQueue = new byte[MAX_SHELLS];
    private int shellCount = 0;
    private boolean hasTarget = false;
    private int targetX, targetY, targetZ;
    private boolean highArc = true;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private int cooldown = 0;
    private int pendingFireTicks = 0;
    private int recoilTimer = 0;
    private int shotCounter = 0;
    private boolean wasPowered = false;
    private boolean suppressDropOnRemove = false;
    private int lastComparatorSignal = -1;

    // Client-side animation state
    public float clientYaw = 0.0F;
    public float prevClientYaw = 0.0F;
    public float clientPitch = 38.0F;
    public float prevClientPitch = 38.0F;
    public float recoil = 0.0F;
    public float prevRecoil = 0.0F;
    public float carriageRock = 0.0F;
    public float prevCarriageRock = 0.0F;
    private int lastClientShotCounter = 0;
    private boolean clientShotInit = false;
    private boolean animInit = false;

    public HowitzerBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.HOWITZER_BE.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(2.2D, 2.2D, 2.2D);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.HOWITZER);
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

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.ownerUUID = uuid;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public int getShellCount() {
        return this.shellCount;
    }

    public boolean hasTarget() {
        return this.hasTarget;
    }

    @Nullable
    public BlockPos getTargetBlockPos() {
        return this.hasTarget ? new BlockPos(this.targetX, this.targetY, this.targetZ) : null;
    }

    public boolean isHighArc() {
        return this.highArc;
    }

    public int getCooldownRemaining() {
        return this.cooldown;
    }

    public int getPendingFireTicks() {
        return this.pendingFireTicks;
    }

    public WarheadType getWarheadType() {
        return this.warheadType;
    }

    public boolean canAcceptShell(ItemStack stack) {
        if (stack.isEmpty() || this.shellCount >= MAX_SHELLS) return false;
        return stack.getItem() == ModernWarfareCore.ARTILLERY_SHELL_ITEM.get()
                || stack.getItem() == ModernWarfareCore.MINE_ARTILLERY_SHELL_ITEM.get();
    }

    public void setSuppressDropOnRemove(boolean suppress) {
        this.suppressDropOnRemove = suppress;
    }

    public int getComparatorSignal() {
        if (this.shellCount <= 0) return 0;
        return Mth.clamp((int) Math.ceil(this.shellCount * 15.0D / MAX_SHELLS), 1, 15);
    }

    public void notifyComparator() {
        if (this.level == null || this.level.isClientSide) return;
        int signal = getComparatorSignal();
        if (signal != this.lastComparatorSignal) {
            this.lastComparatorSignal = signal;
            this.level.updateNeighbourForOutputSignal(this.worldPosition, getBlockState().getBlock());
        }
    }

    public boolean tryLoadShell(ItemStack stack) {
        if (this.level == null || this.level.isClientSide || !canAcceptShell(stack)) return false;
        byte code = stack.getItem() == ModernWarfareCore.MINE_ARTILLERY_SHELL_ITEM.get() ? SHELL_MINE : SHELL_STANDARD;
        for (int i = 0; i < MAX_SHELLS; i++) {
            if (this.shellQueue[i] == SHELL_EMPTY) {
                this.shellQueue[i] = code;
                recount();
                setChanged();
                notifyComparator();
                syncToClients();
                return true;
            }
        }
        return false;
    }

    private void recount() {
        int c = 0;
        for (byte b : this.shellQueue) {
            if (b != SHELL_EMPTY) c++;
        }
        this.shellCount = c;
    }

    public boolean setReconTarget(BlockPos pos, @Nullable UUID ownerId) {
        if (this.level == null || this.level.isClientSide || pos == null) return false;
        if (this.pendingFireTicks > 0) return false;
        double d = Math.sqrt(this.worldPosition.distSqr(pos));
        if (d < 12.0D || d > MAX_RANGE) return false;
        boolean changed = !this.hasTarget || this.targetX != pos.getX() || this.targetY != pos.getY() || this.targetZ != pos.getZ();
        this.targetX = pos.getX();
        this.targetY = pos.getY();
        this.targetZ = pos.getZ();
        this.hasTarget = true;
        if (this.ownerUUID == null && ownerId != null) this.ownerUUID = ownerId;
        if (changed) {
            setChanged();
            syncToClients();
        }
        return true;
    }

    public boolean setTargetFromNetwork(int x, int y, int z, @Nullable UUID ownerId) {
        return setReconTarget(new BlockPos(x, y, z), ownerId);
    }

    public int estimateFlightTicksToTarget() {
        if (!this.hasTarget || this.level == null) return 60;
        Vec3 origin = Vec3.atCenterOf(this.worldPosition).add(0.0D, 1.35D, 0.0D);
        Vec3 target = new Vec3(this.targetX + 0.5D, this.targetY + 0.5D, this.targetZ + 0.5D);
        Vec3 wind = AtmosphereModel.getWindVector(this.level, origin.y);
        Vec3 vel = AeroFlightSolver.solveBallisticVelocity(origin, target, MUZZLE_SPEED, ArtilleryShellEntity.GRAVITY, wind, this.highArc);
        double horiz = Math.hypot(target.x - origin.x, target.z - origin.z);
        double vh = Math.max(0.25D, Math.hypot(vel.x, vel.z));
        return Mth.clamp((int) Math.round(horiz / vh), 20, 420);
    }

    public boolean triggerFire(@Nullable ServerPlayer commander, int delayTicks) {
        if (!(this.level instanceof ServerLevel sl)) return false;
        if (this.shellCount <= 0 || !this.hasTarget || this.cooldown > 0 || this.pendingFireTicks > 0) return false;
        if (delayTicks <= 0) {
            return executeShot(sl, commander);
        }
        this.pendingFireTicks = Math.min(400, delayTicks);
        this.pendingShooterUUID = commander != null ? commander.getUUID() : this.ownerUUID;
        setChanged();
        syncToClients();
        return true;
    }

    private boolean executeShot(ServerLevel sl, @Nullable Player shooter) {
        int slot = -1;
        for (int i = 0; i < MAX_SHELLS; i++) {
            if (this.shellQueue[i] != SHELL_EMPTY) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return false;

        byte shellType = this.shellQueue[slot];
        this.shellQueue[slot] = SHELL_EMPTY;
        recount();

        Vec3 base = Vec3.atCenterOf(this.worldPosition).add(0.0D, 1.35D, 0.0D);
        Vec3 target = new Vec3(this.targetX + 0.5D, this.targetY + 0.5D, this.targetZ + 0.5D);
        Vec3 wind = AtmosphereModel.getWindVector(sl, base.y);
        Vec3 launchVel = AeroFlightSolver.solveBallisticVelocity(base, target, MUZZLE_SPEED, ArtilleryShellEntity.GRAVITY, wind, this.highArc);

        // Subtle artillery dispersion (~2.2m CEP at long range)
        double spread = 0.012D;
        launchVel = launchVel.add(
                (sl.random.nextDouble() - 0.5D) * spread,
                (sl.random.nextDouble() - 0.5D) * spread * 0.5D,
                (sl.random.nextDouble() - 0.5D) * spread
        );

        Vec3 muzzle = base.add(launchVel.normalize().scale(1.65D));
        ArtilleryShellEntity shell = new ArtilleryShellEntity(sl, shooter, muzzle, launchVel);
        shell.setWarheadType(this.warheadType);
        shell.setMineScatter(shellType == SHELL_MINE);
        UUID effOwner = shooter != null ? shooter.getUUID() : this.ownerUUID;
        if (effOwner != null) shell.setSyncedOwnerUUID(effOwner);
        sl.addFreshEntity(shell);

        sl.playSound(null, this.worldPosition, com.example.modern_warfare_core.sound.ModSounds.HOWITZER_FIRE.get(),
                SoundSource.BLOCKS, 3.6F, 0.95F + (sl.random.nextFloat() - 0.5F) * 0.08F);
        com.example.modern_warfare_core.combat.CombatVfx.spawnBackblast(sl, muzzle, launchVel.normalize().scale(-1.0D), 1.25F);
        com.example.modern_warfare_core.combat.CombatVfx.spawnHowitzerBlast(sl, muzzle, launchVel);
        com.example.modern_warfare_core.world.CombatStatsManager.recordLaunch(sl, "HOWITZER");
        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 20, 0.28D, 0.28D, 0.28D, 0.14D);

        this.cooldown = RELOAD_COOLDOWN;
        this.recoilTimer = 16;
        this.shotCounter++;
        setChanged();
        notifyComparator();
        syncToClients();

        if (shooter != null) {
            shooter.displayClientMessage(Component.translatable("message.modern_warfare_core.howitzer_fired",
                    this.targetX, this.targetY, this.targetZ, this.shellCount, MAX_SHELLS).withStyle(ChatFormatting.GOLD), true);
        }
        return true;
    }

    public void handleInteract(Player player, InteractionHand hand) {
        if (!(this.level instanceof ServerLevel sl)) return;
        ItemStack held = player.getItemInHand(hand);

        if (held.getItem() instanceof WarheadItem wh) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            this.warheadType = wh.getType();
            this.ownerUUID = player.getUUID();
            setChanged();
            syncToClients();
            sl.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.35F);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.warhead_installed",
                    Component.translatable(wh.getType().getTranslationKey())).withStyle(ChatFormatting.GOLD), true);
            return;
        }

        if (held.getItem() instanceof TargetDesignatorItem) {
            CompoundTag tag = held.getTag();
            if (tag != null && tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET)) {
                int tx = tag.getInt(TargetDesignatorItem.TAG_TARGET_X);
                int ty = tag.getInt(TargetDesignatorItem.TAG_TARGET_Y);
                int tz = tag.getInt(TargetDesignatorItem.TAG_TARGET_Z);
                if (setTargetFromNetwork(tx, ty, tz, player.getUUID())) {
                    double d = Math.sqrt(this.worldPosition.distSqr(new BlockPos(tx, ty, tz)));
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.launcher_target_received",
                            tx, ty, tz, Math.round(d)).withStyle(ChatFormatting.GREEN), true);
                    sl.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
                } else {
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.laser_out_of_range")
                            .withStyle(ChatFormatting.RED), true);
                }
            }
            return;
        }

        if (canAcceptShell(held)) {
            if (tryLoadShell(held)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                this.ownerUUID = player.getUUID();
                sl.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 1.0F, 0.8F);
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.howitzer_loaded",
                        this.shellCount, MAX_SHELLS).withStyle(ChatFormatting.GREEN), true);
            }
            return;
        }

        if (player.isShiftKeyDown()) {
            this.highArc = !this.highArc;
            setChanged();
            syncToClients();
            sl.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F, this.highArc ? 1.3F : 0.85F);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.howitzer_status",
                    this.shellCount, MAX_SHELLS, this.highArc ? "HIGH" : "LOW").withStyle(ChatFormatting.AQUA), true);
            return;
        }

        if (this.shellCount <= 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.error_no_ammo").withStyle(ChatFormatting.RED), true);
        } else if (!this.hasTarget) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.error_no_target").withStyle(ChatFormatting.RED), true);
        } else if (this.cooldown > 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.error_cooldown").withStyle(ChatFormatting.YELLOW), true);
        } else {
            executeShot(sl, player);
        }
    }

    public void onRedstoneChanged(boolean powered) {
        boolean rising = powered && !this.wasPowered;
        this.wasPowered = powered;
        if (rising && this.level instanceof ServerLevel sl && this.shellCount > 0 && this.hasTarget && this.cooldown <= 0) {
            Player owner = this.ownerUUID != null ? sl.getPlayerByUUID(this.ownerUUID) : null;
            executeShot(sl, owner);
        }
    }

    public void dropStoredShells() {
        if (this.suppressDropOnRemove || this.level == null || this.level.isClientSide) return;
        for (int i = 0; i < MAX_SHELLS; i++) {
            byte b = this.shellQueue[i];
            if (b != SHELL_EMPTY) {
                ItemStack drop = new ItemStack(b == SHELL_MINE
                        ? ModernWarfareCore.MINE_ARTILLERY_SHELL_ITEM.get()
                        : ModernWarfareCore.ARTILLERY_SHELL_ITEM.get());
                Containers.dropItemStack(this.level,
                        this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D, drop);
                this.shellQueue[i] = SHELL_EMPTY;
            }
        }
        this.shellCount = 0;
        notifyComparator();
    }

    public String getHudAmmoSummary() {
        int mines = 0;
        for (byte b : this.shellQueue) {
            if (b == SHELL_MINE) mines++;
        }
        if (this.shellCount == 0) return "0/" + MAX_SHELLS + " EMPTY";
        if (mines == this.shellCount) return this.shellCount + "/" + MAX_SHELLS + " RAAM";
        if (mines > 0) return this.shellCount + "/" + MAX_SHELLS + " MIX";
        return this.shellCount + "/" + MAX_SHELLS + " 155";
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HowitzerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        boolean dirty = false;
        if (be.cooldown > 0) {
            be.cooldown--;
            if (be.cooldown == 0) dirty = true;
        }
        if (be.recoilTimer > 0) {
            be.recoilTimer--;
            if (be.recoilTimer == 0) dirty = true;
        }
        if (be.pendingFireTicks > 0) {
            be.pendingFireTicks--;
            if (be.pendingFireTicks == 0) {
                Player shooter = be.pendingShooterUUID != null ? sl.getPlayerByUUID(be.pendingShooterUUID) : null;
                be.pendingShooterUUID = null;
                be.executeShot(sl, shooter);
                dirty = true;
            }
        }
        if (dirty) {
            be.setChanged();
            be.syncToClients();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, HowitzerBlockEntity be) {
        float desiredYaw = be.clientYaw;
        float desiredPitch = be.highArc ? 52.0F : 28.0F;
        if (be.hasTarget) {
            double dx = (be.targetX + 0.5D) - (pos.getX() + 0.5D);
            double dz = (be.targetZ + 0.5D) - (pos.getZ() + 0.5D);
            if (dx * dx + dz * dz > 1.0D) {
                desiredYaw = (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI));
            }
        }
        if (!be.animInit) {
            be.clientYaw = be.prevClientYaw = desiredYaw;
            be.clientPitch = be.prevClientPitch = desiredPitch;
            be.animInit = true;
        }
        be.prevClientYaw = be.clientYaw;
        be.prevClientPitch = be.clientPitch;
        be.prevRecoil = be.recoil;
        be.prevCarriageRock = be.carriageRock;
        float diff = Mth.wrapDegrees(desiredYaw - be.clientYaw);
        be.clientYaw = Mth.wrapDegrees(be.clientYaw + Mth.clamp(diff, -3.5F, 3.5F));
        be.clientPitch = Mth.approach(be.clientPitch, desiredPitch, 1.8F);
        if (be.recoilTimer > 0) be.recoilTimer--;
        be.recoil = Math.max(0.0F, be.recoil - 0.095F);
        be.carriageRock = Mth.lerp(0.24F, be.carriageRock, be.recoil * 0.85F);
    }

    private void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState s = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, s, s, 3);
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
        if (pkt.getTag() != null) load(pkt.getTag());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        if (this.pendingShooterUUID != null) tag.putUUID("PendingShooter", this.pendingShooterUUID);
        tag.putByteArray("Shells", this.shellQueue.clone());
        tag.putBoolean("HasTarget", this.hasTarget);
        tag.putInt("TargetX", this.targetX);
        tag.putInt("TargetY", this.targetY);
        tag.putInt("TargetZ", this.targetZ);
        tag.putBoolean("HighArc", this.highArc);
        tag.putString("Warhead", this.warheadType.name());
        tag.putInt("Cooldown", this.cooldown);
        tag.putInt("PendingFire", this.pendingFireTicks);
        tag.putInt("Recoil", this.recoilTimer);
        tag.putInt("ShotCounter", this.shotCounter);
        tag.putBoolean("WasPowered", this.wasPowered);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.ownerUUID = tag.hasUUID("OwnerUUID") ? tag.getUUID("OwnerUUID") : null;
        this.pendingShooterUUID = tag.hasUUID("PendingShooter") ? tag.getUUID("PendingShooter") : null;
        Arrays.fill(this.shellQueue, SHELL_EMPTY);
        if (tag.contains("Shells", 7)) {
            byte[] saved = tag.getByteArray("Shells");
            System.arraycopy(saved, 0, this.shellQueue, 0, Math.min(saved.length, MAX_SHELLS));
        }
        recount();
        this.hasTarget = tag.getBoolean("HasTarget");
        this.targetX = tag.getInt("TargetX");
        this.targetY = tag.getInt("TargetY");
        this.targetZ = tag.getInt("TargetZ");
        this.highArc = !tag.contains("HighArc") || tag.getBoolean("HighArc");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("Warhead"), WarheadType.HIGH_EXPLOSIVE);
        this.cooldown = Math.max(0, tag.getInt("Cooldown"));
        this.pendingFireTicks = Math.max(0, tag.getInt("PendingFire"));
        this.recoilTimer = Math.max(0, tag.getInt("Recoil"));
        int incomingShot = Math.max(0, tag.getInt("ShotCounter"));
        if (this.level != null && this.level.isClientSide) {
            if (!this.clientShotInit) {
                this.lastClientShotCounter = incomingShot;
                this.clientShotInit = true;
            } else if (incomingShot != this.lastClientShotCounter) {
                this.lastClientShotCounter = incomingShot;
                this.recoil = 1.0F;
                this.carriageRock = 1.0F;
            }
        }
        this.shotCounter = incomingShot;
        this.wasPowered = tag.getBoolean("WasPowered");
    }
}
