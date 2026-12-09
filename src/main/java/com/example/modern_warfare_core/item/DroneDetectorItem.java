package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * Pocket infantry RF drone detector ("Tsukorok" / "Цукорок" style).
 * Works seamlessly carried on the belt (hotbar/inventory) or held in hand.
 * Warns with distance-scaled acoustic beeps, frequency band, dBm signal level, and relative bearing.
 */
public class DroneDetectorItem extends Item {
    public static final double DETECTION_RANGE = 128.0D;
    private static final double FIBER_ACOUSTIC_RANGE = 24.0D;
    private static final String TAG_ACTIVE = "Active";

    public DroneDetectorItem(Properties properties) {
        super(properties);
    }

    public static boolean isActive(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_ACTIVE);
    }

    public static void setActive(ItemStack stack, boolean active) {
        stack.getOrCreateTag().putBoolean(TAG_ACTIVE, active);
    }

    /**
     * Ensures only the first active detector across offhand/hotbar/inventory plays audio and writes HUD alerts.
     */
    private static boolean isPrimaryActiveDetector(Player player, ItemStack current) {
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() instanceof DroneDetectorItem && isActive(offhand)) {
            return offhand == current;
        }
        int size = player.getInventory().items.size();
        for (int i = 0; i < size; i++) {
            ItemStack candidate = player.getInventory().items.get(i);
            if (candidate.getItem() instanceof DroneDetectorItem && isActive(candidate)) {
                return candidate == current;
            }
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean nextState = !isActive(stack);
        setActive(stack, nextState);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8F, nextState ? 1.4F : 0.7F);

        if (!level.isClientSide) {
            player.displayClientMessage(
                    Component.translatable(nextState
                            ? "message.modern_warfare_core.detector_on"
                            : "message.modern_warfare_core.detector_off", (int) DETECTION_RANGE)
                            .withStyle(nextState ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || !(holder instanceof ServerPlayer player)) return;
        if (!isActive(stack)) return;
        if (!isPrimaryActiveDetector(player, stack)) return;

        long time = level.getGameTime();
        // Run detection every 2 ticks so 4/8/16/28-tick beep intervals fire cleanly on exact cadence
        if ((time & 1L) != 0L) return;

        AABB scanBox = player.getBoundingBox().inflate(DETECTION_RANGE);
        List<Entity> threats = level.getEntitiesOfClass(Entity.class, scanBox,
                e -> isDetectableThreat(level, player, e));

        if (threats.isEmpty()) return;

        threats.sort(Comparator.comparingDouble(player::distanceToSqr));
        Entity closest = threats.get(0);
        double dist = player.distanceTo(closest);
        if (dist > DETECTION_RANGE) return;

        // Even-numbered intervals (4, 8, 16, 28) align strictly with our 2-tick cadence
        int beepInterval = dist < 24.0D ? 4 : (dist < 52.0D ? 8 : (dist < 88.0D ? 16 : 28));
        if (time % beepInterval == 0L) {
            float closeness = (float) Mth.clamp((DETECTION_RANGE - dist) / DETECTION_RANGE, 0.0D, 1.0D);
            float pitch = 0.95F + closeness * 1.05F;
            float vol = 0.55F + closeness * 0.45F;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, vol, pitch);
        }

        // Refresh actionbar readout every 6 ticks so it stays crisp and flicker-free
        if (time % 6L != 0L) return;

        Vec3 toThreat = closest.position().subtract(player.position());
        double angleRad = Math.atan2(toThreat.z, toThreat.x);
        double bearingDeg = Math.toDegrees(angleRad) - 90.0D;
        double relDeg = Mth.wrapDegrees(bearingDeg - player.getYRot());
        String dirArrow = getRelativeArrow(relDeg);

        String freqBand = getFrequencyBand(closest);
        String label = TargetClassifier.getContactLabel(closest);
        double ratio = Mth.clamp(1.0D - (dist / DETECTION_RANGE), 0.0D, 1.0D);
        int dbm = (int) Math.round(-96.0D + ratio * 62.0D); // -96 dBm (far) to -34 dBm (close)
        String signalBar = buildSignalBar(ratio);
        ChatFormatting alertColor = dist < 35.0D ? ChatFormatting.RED
                : (dist < 75.0D ? ChatFormatting.GOLD : ChatFormatting.YELLOW);

        player.displayClientMessage(
                Component.translatable("hud.modern_warfare_core.detector_warning",
                        label, (int) Math.round(dist), dirArrow, freqBand, dbm, signalBar)
                        .withStyle(alertColor),
                true);
    }

    private static boolean isDetectableThreat(Level level, Player player, Entity entity) {
        if (!entity.isAlive()) return false;
        boolean detectable = TargetClassifier.isAirThreat(entity)
                || entity instanceof SeaDroneEntity
                || entity instanceof UgvRobotEntity;
        if (!detectable) return false;
        if (TargetClassifier.isFriendlyToPlayer(level, player, entity)) return false;
        // Fiber-optic FPV drones emit zero RF and can only be picked up acoustically at very close range
        if (entity instanceof FpvDroneEntity fpv && fpv.isFiberOptic()) {
            return player.distanceToSqr(entity) <= FIBER_ACOUSTIC_RANGE * FIBER_ACOUSTIC_RANGE;
        }
        return true;
    }

    private static String buildSignalBar(double ratio) {
        int filled = Mth.clamp((int) Math.ceil(ratio * 5.0D), 1, 5);
        StringBuilder sb = new StringBuilder(5);
        for (int i = 0; i < 5; i++) {
            sb.append(i < filled ? '|' : '.');
        }
        return sb.toString();
    }

    private static String getRelativeArrow(double relDeg) {
        if (relDeg >= -22.5D && relDeg < 22.5D) return "^";
        if (relDeg >= 22.5D && relDeg < 67.5D) return "^>";
        if (relDeg >= 67.5D && relDeg < 112.5D) return ">";
        if (relDeg >= 112.5D && relDeg < 157.5D) return "v>";
        if (relDeg >= 157.5D || relDeg < -157.5D) return "v";
        if (relDeg >= -157.5D && relDeg < -112.5D) return "<v";
        if (relDeg >= -112.5D && relDeg < -67.5D) return "<";
        return "<^";
    }

    private static String getFrequencyBand(Entity e) {
        if (e instanceof FpvDroneEntity fpv) {
            return fpv.isFiberOptic() ? "ACOUSTIC" : "5.8GHz ELRS";
        }
        if (e instanceof LancetDroneEntity) return "868MHz Mesh";
        if (e instanceof SwitchbladeDroneEntity) return "2.4GHz DDL";
        if (e instanceof BayraktarDroneEntity) return "5.2GHz SatLink";
        if (e instanceof ReconDroneEntity) return "1.4GHz HD";
        if (e instanceof PalianytsiaMissileEntity) return "1.6GHz Turbojet";
        if (e instanceof TrembitaMissileEntity) return "433MHz Pulsejet";
        if (e instanceof JetShahedDroneEntity) return "433MHz CRPA";
        if (e instanceof BoberDroneEntity) return "915MHz CRPA";
        if (e instanceof LyutyiDroneEntity) return "915MHz SatLink";
        if (e instanceof Shahed131DroneEntity) return "433MHz Swarm";
        if (e instanceof HaropDroneEntity) return "1.2GHz SEAD";
        if (e instanceof SeaDroneEntity) return "2.4GHz USV";
        if (e instanceof UgvRobotEntity) return "900MHz UGV";
        if (e instanceof RelayDroneEntity) return "1.3GHz Relay";
        if (e instanceof GerberaDroneEntity) return "2.4GHz Swarm";
        return "1.5GHz GNSS";
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isActive(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        boolean active = isActive(stack);
        tooltip.add(Component.translatable(active
                ? "tooltip.modern_warfare_core.detector.active"
                : "tooltip.modern_warfare_core.detector.standby")
                .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.detector.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.detector.controls")
                .withStyle(ChatFormatting.YELLOW));
    }
}
