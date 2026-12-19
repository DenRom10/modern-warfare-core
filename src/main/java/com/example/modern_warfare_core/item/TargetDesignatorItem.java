package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.client.TargetMapClientHandler;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class TargetDesignatorItem extends Item {
    public static final double LASER_RANGE = 1024.0D;
    public static final String TAG_HAS_TARGET = "HasTarget";
    public static final String TAG_TARGET_X = "TargetX";
    public static final String TAG_TARGET_Y = "TargetY";
    public static final String TAG_TARGET_Z = "TargetZ";
    public static final String TAG_ROUTE = "TargetRoute";

    public TargetDesignatorItem(Properties properties) {
        super(properties);
    }

    private static void saveTarget(Level level, Player player, ItemStack stack, BlockPos pos) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG_TARGET_X, pos.getX());
        tag.putInt(TAG_TARGET_Y, pos.getY());
        tag.putInt(TAG_TARGET_Z, pos.getZ());
        tag.putBoolean(TAG_HAS_TARGET, true);

        double dist = Math.sqrt(player.blockPosition().distSqr(pos));
        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.target_set_dist",
                        pos.getX(), pos.getY(), pos.getZ(), Math.round(dist)).withStyle(ChatFormatting.GREEN),
                true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.5F);

        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.15F), 1.6F),
                    pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                    12, 0.25D, 0.25D, 0.25D, 0.0D);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;

        ItemStack stack = context.getItemInHand();
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                clearTarget(stack);
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.target_cleared").withStyle(ChatFormatting.YELLOW),
                        true);
                return InteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(context.getClickedPos()) instanceof AbstractStrategicLauncherBlockEntity launcher) {
                launcher.handleInteract(player, context.getHand());
                return InteractionResult.SUCCESS;
            }
            if (context.getClickedPos().getY() >= level.getMinBuildHeight()
                    && context.getClickedPos().getY() <= level.getMaxBuildHeight()
                    && player.distanceToSqr(
                            context.getClickedPos().getX() + 0.5D,
                            context.getClickedPos().getY() + 0.5D,
                            context.getClickedPos().getZ() + 0.5D) <= LASER_RANGE * LASER_RANGE) {
                saveTarget(level, player, stack, context.getClickedPos());
                return InteractionResult.SUCCESS;
            }
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                    true);
            return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void setTarget(ItemStack stack, BlockPos pos) {
        if (stack.isEmpty() || !(stack.getItem() instanceof TargetDesignatorItem) || pos == null) return;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG_TARGET_X, pos.getX());
        tag.putInt(TAG_TARGET_Y, pos.getY());
        tag.putInt(TAG_TARGET_Z, pos.getZ());
        tag.putBoolean(TAG_HAS_TARGET, true);
    }

    public static void clearTarget(ItemStack stack) {
        stack.removeTagKey(TAG_HAS_TARGET);
        stack.removeTagKey(TAG_TARGET_X);
        stack.removeTagKey(TAG_TARGET_Y);
        stack.removeTagKey(TAG_TARGET_Z);
        stack.removeTagKey(TAG_ROUTE);
    }

    public record GpsMission(Vec3 target, List<BlockPos> route) {
    }

    @Nullable
    public static GpsMission readMission(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof TargetDesignatorItem)) return null;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.getBoolean(TAG_HAS_TARGET)) return null;
        Vec3 target = new Vec3(
                tag.getInt(TAG_TARGET_X) + 0.5D,
                tag.getInt(TAG_TARGET_Y) + 0.5D,
                tag.getInt(TAG_TARGET_Z) + 0.5D
        );
        List<BlockPos> route = new ArrayList<>(8);
        if (tag.contains(TAG_ROUTE, 9)) {
            ListTag list = tag.getList(TAG_ROUTE, 10);
            for (int i = 0; i < list.size() && i < 8; i++) {
                CompoundTag pt = list.getCompound(i);
                route.add(new BlockPos(pt.getInt("X"), pt.getInt("Y"), pt.getInt("Z")));
            }
        }
        return new GpsMission(target, route);
    }

    /**
     * Searches offhand, mainhand, then the player's inventory for a Target Designator carrying a saved GPS target.
     */
    @Nullable
    public static GpsMission findSavedMission(Player player) {
        GpsMission off = readMission(player.getOffhandItem());
        if (off != null) return off;
        GpsMission main = readMission(player.getMainHandItem());
        if (main != null) return main;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            GpsMission found = readMission(player.getInventory().getItem(i));
            if (found != null) return found;
        }
        return null;
    }

    /**
     * Computes a collision-free launch position ahead of and slightly above the player's eyes.
     * Returns null if immediately blocked by a solid wall, ceiling, or floor so the munition never detonates in the player's face.
     */
    @Nullable
    public static Vec3 computeSafeSpawnPos(Level level, Player player, double forwardDist, double upOffset) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
        Vec3 horizDir = flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D);

        // Try preferred horizontal-forward + up offset first, then elevated fallback for crouching/foxholes
        Vec3[] candidates = new Vec3[] {
                eye.add(horizDir.scale(forwardDist)).add(0.0D, upOffset, 0.0D),
                eye.add(horizDir.scale(Math.max(1.25D, forwardDist * 0.65D))).add(0.0D, upOffset + 0.75D, 0.0D),
                eye.add(0.0D, 1.35D, 0.0D).add(horizDir.scale(1.1D))
        };

        for (Vec3 candidate : candidates) {
            if (candidate.y >= level.getMaxBuildHeight() - 2) continue;
            BlockHitResult pathHit = level.clip(new ClipContext(
                    eye, candidate, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (pathHit.getType() != HitResult.Type.MISS) {
                double clearDist = pathHit.getLocation().distanceTo(eye);
                if (clearDist < 0.85D) continue;
                Vec3 trimmed = eye.lerp(pathHit.getLocation(), 0.72D);
                BlockPos bp = BlockPos.containing(trimmed);
                if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) continue;
                return trimmed;
            }
            BlockPos bp = BlockPos.containing(candidate);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) continue;
            // Verify short upward-forward clearance so ramp climb does not immediately clip a roof
            Vec3 climbCheck = candidate.add(horizDir.scale(0.9D)).add(0.0D, 0.65D, 0.0D);
            BlockHitResult climbHit = level.clip(new ClipContext(
                    candidate, climbCheck, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (climbHit.getType() == HitResult.Type.MISS) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Resolves a safe ground target along the player's gaze, enforcing minimum safe distance
     * and projecting sky-aim onto real surface elevation instead of exploding in empty air.
     */
    public static Vec3 resolveManualGroundTarget(Level level, Player player, double maxRange, double minDist) {
        return resolveEntityGroundTarget(level, player, maxRange, minDist);
    }

    public static Vec3 resolveEntityGroundTarget(Level level, Entity source, double maxRange, double minDist) {
        Vec3 eye = source.getEyePosition();
        Vec3 look = source.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
        Vec3 horizDir = flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D);

        Vec3 end = eye.add(look.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));

        double tx;
        double tz;
        double ty;

        if (hit.getType() == HitResult.Type.BLOCK) {
            Vec3 loc = hit.getLocation();
            double dx = loc.x - source.getX();
            double dz = loc.z - source.getZ();
            double hDist = Math.sqrt(dx * dx + dz * dz);
            if (hDist >= minDist) {
                return loc;
            }
            Vec3 dir = hDist > 0.1D ? new Vec3(dx / hDist, 0.0D, dz / hDist) : horizDir;
            tx = source.getX() + dir.x * minDist;
            tz = source.getZ() + dir.z * minDist;
            ty = resolveSurfaceY(level, tx, tz, source.getBlockY());
        } else {
            double cruiseRange = Math.max(minDist, Math.min(maxRange * 0.72D, 160.0D));
            tx = source.getX() + horizDir.x * cruiseRange;
            tz = source.getZ() + horizDir.z * cruiseRange;
            ty = resolveSurfaceY(level, tx, tz, source.getBlockY());
        }
        return new Vec3(tx, ty, tz);
    }

    public static double resolveSurfaceY(Level level, double wx, double wz, int fallbackY) {
        int bx = (int) Math.floor(wx);
        int bz = (int) Math.floor(wz);
        if (level.hasChunk(bx >> 4, bz >> 4)) {
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) + 0.5D;
        }
        return Math.max(level.getSeaLevel(), fallbackY) + 0.5D;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Normal RMB in air: open the tactical map cleanly without firing a conflicting server laser raycast
        if (!player.isShiftKeyDown()) {
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> TargetMapClientHandler::openMap);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        // Shift + RMB in air: long-range laser lock (1024m), or clear target if aiming at the sky
        if (!level.isClientSide) {
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getLookAngle().scale(LASER_RANGE));
            BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (ThermalSmokeCloudEntity.isLineObscured(level, eye, hit.getLocation())) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.laser_blocked_smoke").withStyle(ChatFormatting.YELLOW),
                            true);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7F, 0.85F);
                    return InteractionResultHolder.fail(stack);
                }
                saveTarget(level, player, stack, hit.getBlockPos());
                return InteractionResultHolder.sidedSuccess(stack, false);
            } else {
                CompoundTag tag = stack.getTag();
                if (tag != null && tag.getBoolean(TAG_HAS_TARGET)) {
                    clearTarget(stack);
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_cleared").withStyle(ChatFormatting.YELLOW),
                            true);
                    return InteractionResultHolder.sidedSuccess(stack, false);
                }
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                        true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.3F);
                return InteractionResultHolder.fail(stack);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.getBoolean(TAG_HAS_TARGET)) {
            int x = tag.getInt(TAG_TARGET_X);
            int y = tag.getInt(TAG_TARGET_Y);
            int z = tag.getInt(TAG_TARGET_Z);
            int wpCount = tag.contains(TAG_ROUTE, 9) ? tag.getList(TAG_ROUTE, 10).size() : 0;
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator.gps", x, y, z, wpCount)
                    .withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator.laser").withStyle(ChatFormatting.DARK_GRAY));
    }
}
