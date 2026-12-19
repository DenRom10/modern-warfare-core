package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FpvRepeaterBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.item.EwBackpackItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public final class ElectronicWarfareManager {
    private ElectronicWarfareManager() {
    }

    public static float getJammingStrength(Level level, Vec3 pos, @Nullable UUID assetOwnerId) {
        if (level.isClientSide) return 0.0F;
        double radius = ModConfig.COMMON.ewJammerRadius.get();
        if (radius <= 0.0D) return 0.0F;

        List<BlockPos> jammers = TacticalNetworkManager.getNodesInRadius(
                level, BlockPos.containing(pos), radius + 2.0D, TacticalNetworkManager.NodeType.EW_JAMMER);
        float maxJam = 0.0F;
        for (BlockPos jamPos : jammers) {
            BlockEntity be = level.getBlockEntity(jamPos);
            if (!(be instanceof EwJammerBlockEntity jammer) || !jammer.isActive()) continue;
            if (TargetClassifier.isOwnerFriendly(level, jammer.getOwnerUUID(), assetOwnerId)) continue;

            double dist = Math.sqrt(pos.distanceToSqr(jamPos.getX() + 0.5D, jamPos.getY() + 0.5D, jamPos.getZ() + 0.5D));
            if (dist < radius) {
                float strength = (float) Mth.clamp(1.0D - (dist / radius), 0.0D, 1.0D);
                if (strength > maxJam) {
                    maxJam = strength;
                }
            }
        }

        // Personal wearable trench EW dome backpacks
        double packRadius = EwBackpackItem.JAM_RADIUS;
        for (Player p : level.players()) {
            if (!p.isAlive() || !EwBackpackItem.isPlayerEmitting(p)) continue;
            if (TargetClassifier.isOwnerFriendly(level, p.getUUID(), assetOwnerId)) continue;
            double dist = Math.sqrt(pos.distanceToSqr(p.getX(), p.getY() + 1.2D, p.getZ()));
            if (dist < packRadius) {
                float strength = (float) Mth.clamp(1.0D - (dist / packRadius), 0.0D, 1.0D);
                if (strength > maxJam) {
                    maxJam = strength;
                }
            }
        }

        // Friendly airborne Matka relay drone punches through 35% of RF noise
        if (maxJam > 0.01F && assetOwnerId != null) {
            Player owner = level.getPlayerByUUID(assetOwnerId);
            if (owner != null && RelayDroneEntity.isVehicleRelayed(level, owner.position(), pos, assetOwnerId)) {
                maxJam *= 0.65F;
            }
        }
        return maxJam;
    }

    /**
     * Computes effective jamming strength accounting for radar/seeker RF burn-through.
     * Within 24m of an active jammer, high-power anti-radiation seekers punch through jamming curtains.
     */
    public static float computeBurnThroughStrength(Level level, Vec3 pos, @Nullable UUID assetOwnerId) {
        float baseJam = getJammingStrength(level, pos, assetOwnerId);
        if (baseJam <= 0.01F || level.isClientSide) {
            return baseJam;
        }
        double burnThroughRange = 24.0D;
        List<BlockPos> nearbyJammers = TacticalNetworkManager.getNodesInRadius(
                level, BlockPos.containing(pos), burnThroughRange, TacticalNetworkManager.NodeType.EW_JAMMER);
        double minDist = Double.MAX_VALUE;
        for (BlockPos jamPos : nearbyJammers) {
            BlockEntity be = level.getBlockEntity(jamPos);
            if (!(be instanceof EwJammerBlockEntity jammer) || !jammer.isActive()) continue;
            if (TargetClassifier.isOwnerFriendly(level, jammer.getOwnerUUID(), assetOwnerId)) continue;
            double d = Math.sqrt(pos.distanceToSqr(jamPos.getX() + 0.5D, jamPos.getY() + 0.5D, jamPos.getZ() + 0.5D));
            if (d < minDist) {
                minDist = d;
            }
        }
        if (minDist < burnThroughRange) {
            // Burn-through reduces effective jamming smoothly from 100% at 24m down to 18% at point-blank.
            float burnFactor = (float) Mth.clamp(minDist / burnThroughRange, 0.18D, 1.0D);
            return baseJam * burnFactor;
        }
        return baseJam;
    }

    public static Vec3 applyGpsJamming(ServerLevel level, Vec3 targetPos, @Nullable UUID shooterOwnerId) {
        float strength = getJammingStrength(level, targetPos, shooterOwnerId);
        if (strength <= 0.05F) return targetPos;

        double maxDrift = ModConfig.COMMON.ewGpsDriftMeters.get() * strength;
        if (maxDrift <= 0.25D) return targetPos;

        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double offset = (0.35D + 0.65D * level.random.nextDouble()) * maxDrift;
        return new Vec3(
                targetPos.x + Math.cos(angle) * offset,
                targetPos.y,
                targetPos.z + Math.sin(angle) * offset
        );
    }

    public static boolean isWithinFpvLink(Level level, Vec3 operatorPos, Vec3 dronePos, boolean fiberOptic) {
        if (fiberOptic) {
            double max = ModConfig.COMMON.fpvFiberMaxRange.get();
            return operatorPos.distanceToSqr(dronePos) <= max * max;
        }
        double baseRange = ModConfig.COMMON.fpvMaxRange.get();
        if (operatorPos.distanceToSqr(dronePos) <= baseRange * baseRange) {
            return true;
        }
        return isLinkedViaRepeater(level, operatorPos, dronePos);
    }

    public static boolean isLinkedViaRepeater(Level level, Vec3 operatorPos, Vec3 dronePos) {
        if (level.isClientSide) return false;
        double baseRange = ModConfig.COMMON.fpvMaxRange.get();
        double relayRange = ModConfig.COMMON.fpvRepeaterRange.get();
        List<BlockPos> repeaters = TacticalNetworkManager.getNodesInRadius(
                level, BlockPos.containing(operatorPos), baseRange + 2.0D, TacticalNetworkManager.NodeType.FPV_REPEATER);
        for (BlockPos repPos : repeaters) {
            BlockEntity be = level.getBlockEntity(repPos);
            if (!(be instanceof FpvRepeaterBlockEntity repeater) || !repeater.isActive()) continue;
            Vec3 center = new Vec3(repPos.getX() + 0.5D, repPos.getY() + 1.0D, repPos.getZ() + 0.5D);
            if (operatorPos.distanceToSqr(center) <= baseRange * baseRange
                    && dronePos.distanceToSqr(center) <= relayRange * relayRange) {
                return true;
            }
        }
        return RelayDroneEntity.isVehicleRelayed(level, operatorPos, dronePos, null);
    }

    public static double getMaxPossibleLinkRange(boolean fiberOptic) {
        if (fiberOptic) {
            return ModConfig.COMMON.fpvFiberMaxRange.get();
        }
        return ModConfig.COMMON.fpvMaxRange.get() + ModConfig.COMMON.fpvRepeaterRange.get();
    }
}
