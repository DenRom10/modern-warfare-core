package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
import com.example.modern_warfare_core.item.AirLaunchMunitionItem;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Standoff Carrier Jet Flyby Sequence Manager (v8.0.0).
 * Replaces instant pop-in above the player with a visible, audible high-altitude strike jet pass:
 * - Approaches from 140m behind release point with twin engine contrails, afterburner flame, and silhouette.
 * - Drops standoff missiles (Storm Shadow / TAURUS / Kinzhal / HARM) or glide-bomb salvos at exact release point.
 * - Peels upward & away popping thermal countermeasure flares with long-range directional jet audio.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class StandoffJetFlybyManager {
    private static final DustParticleOptions JET_HULL = new DustParticleOptions(new Vector3f(0.32F, 0.36F, 0.42F), 2.1F);
    private static final DustParticleOptions JET_WING = new DustParticleOptions(new Vector3f(0.45F, 0.49F, 0.54F), 1.6F);
    private static final DustParticleOptions JET_CANOPY = new DustParticleOptions(new Vector3f(0.75F, 0.90F, 1.0F), 1.25F);

    private static final List<FlybyMission> ACTIVE = new ArrayList<>();

    private StandoffJetFlybyManager() {
    }

    private enum PayloadKind {
        AIR_MISSILE,
        SINGLE_GLIDE_BOMB,
        AIRSTRIKE_SALVO
    }

    private static final class FlybyMission {
        final ServerLevel level;
        @Nullable
        final UUID ownerUUID;
        final PayloadKind kind;
        @Nullable
        final AirLaunchMunitionItem.AirMunitionType missileType;
        final WarheadType warheadType;
        final Vec3 releasePoint;
        final Vec3 targetPos;
        final Vec3 dir;
        final List<BlockPos> route;
        final boolean freeLock;
        final int totalTicks;
        final int releaseTick;
        int tick = 0;
        boolean dropped = false;
        boolean flaresPopped = false;

        FlybyMission(ServerLevel level, @Nullable UUID ownerUUID, PayloadKind kind,
                     @Nullable AirLaunchMunitionItem.AirMunitionType missileType,
                     WarheadType warheadType, Vec3 releasePoint, Vec3 targetPos, Vec3 dir,
                     List<BlockPos> route, boolean freeLock) {
            this.level = level;
            this.ownerUUID = ownerUUID;
            this.kind = kind;
            this.missileType = missileType;
            this.warheadType = warheadType != null ? warheadType : WarheadType.HIGH_EXPLOSIVE;
            this.releasePoint = releasePoint;
            this.targetPos = targetPos;
            this.dir = dir.lengthSqr() > 1.0E-4D ? dir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
            this.route = route != null ? new ArrayList<>(route) : List.of();
            this.freeLock = freeLock;
            this.totalTicks = 68;
            this.releaseTick = 32;
        }
    }

    public static void scheduleMissileDrop(ServerLevel level, @Nullable Player owner,
                                           AirLaunchMunitionItem.AirMunitionType type,
                                           @Nullable WarheadType customWarhead,
                                           Vec3 releasePoint, Vec3 targetPos, Vec3 approachDir,
                                           List<BlockPos> route, boolean freeLock) {
        ACTIVE.add(new FlybyMission(
                level,
                owner != null ? owner.getUUID() : null,
                PayloadKind.AIR_MISSILE,
                type,
                customWarhead,
                releasePoint,
                targetPos,
                approachDir,
                route,
                freeLock
        ));
        CombatVfx.playLongRangeSound(level,
                releasePoint.x - approachDir.x * 110.0D,
                releasePoint.y,
                releasePoint.z - approachDir.z * 110.0D,
                ModSounds.JET_TURBINE.get(), SoundSource.PLAYERS, 1.45F, 0.92F, 380.0D);
        CombatStatsManager.recordBdaEvent(level, "JET INBOUND: " + type.name());
    }

    public static void scheduleGlideBombDrop(ServerLevel level, @Nullable Player owner,
                                             @Nullable WarheadType customWarhead,
                                             Vec3 releasePoint, Vec3 targetPos, Vec3 approachDir) {
        ACTIVE.add(new FlybyMission(
                level,
                owner != null ? owner.getUUID() : null,
                PayloadKind.SINGLE_GLIDE_BOMB,
                null,
                customWarhead,
                releasePoint,
                targetPos,
                approachDir,
                List.of(),
                false
        ));
        CombatVfx.playLongRangeSound(level,
                releasePoint.x - approachDir.x * 100.0D,
                releasePoint.y,
                releasePoint.z - approachDir.z * 100.0D,
                ModSounds.JET_TURBINE.get(), SoundSource.PLAYERS, 1.4F, 0.98F, 360.0D);
    }

    public static void scheduleAirstrikeSalvo(ServerLevel level, @Nullable Player owner,
                                               @Nullable WarheadType customWarhead,
                                               Vec3 releasePoint, Vec3 centerTarget, Vec3 runDir) {
        ACTIVE.add(new FlybyMission(
                level,
                owner != null ? owner.getUUID() : null,
                PayloadKind.AIRSTRIKE_SALVO,
                null,
                customWarhead,
                releasePoint,
                centerTarget,
                runDir,
                List.of(),
                false
        ));
        CombatVfx.playLongRangeSound(level,
                releasePoint.x - runDir.x * 120.0D,
                releasePoint.y,
                releasePoint.z - runDir.z * 120.0D,
                ModSounds.JET_TURBINE.get(), SoundSource.PLAYERS, 1.55F, 0.88F, 400.0D);
        CombatStatsManager.recordBdaEvent(level, "AIRSTRIKE PASS INBOUND");
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            ACTIVE.removeIf(m -> m.level == sl);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) return;

        List<FlybyMission> snapshot = new ArrayList<>(ACTIVE);
        for (FlybyMission m : snapshot) {
            m.tick++;

            double speed = 4.5D;
            double offsetAlong = (m.tick - m.releaseTick) * speed;
            // Climb steeply after release (combat egress pull-up)
            double egressClimb = m.tick > m.releaseTick
                    ? Math.pow((m.tick - m.releaseTick) * 0.16D, 1.55D) * 1.4D
                    : 0.0D;
            double jetX = m.releasePoint.x + m.dir.x * offsetAlong;
            double jetY = Math.min(m.level.getMaxBuildHeight() - 6.0D, m.releasePoint.y + egressClimb);
            double jetZ = m.releasePoint.z + m.dir.z * offsetAlong;
            Vec3 jetPos = new Vec3(jetX, jetY, jetZ);
            Vec3 right = new Vec3(-m.dir.z, 0.0D, m.dir.x);

            renderJetSilhouetteAndContrails(m.level, jetPos, m.dir, right, m.tick > m.releaseTick);

            if (m.tick == m.releaseTick - 14 || m.tick == m.releaseTick + 8) {
                CombatVfx.playLongRangeSound(m.level, jetX, jetY, jetZ,
                        ModSounds.MISSILE_FLYBY.get(), SoundSource.AMBIENT, 1.5F, 0.86F, 360.0D);
            }
            if (m.tick == 16) {
                CombatVfx.playLongRangeSound(m.level, jetX, jetY, jetZ,
                        ModSounds.JET_TURBINE.get(), SoundSource.AMBIENT, 1.45F, 1.04F, 360.0D);
            }

            if (!m.dropped && m.tick >= m.releaseTick) {
                m.dropped = true;
                spawnPayload(m, jetPos);
                CombatVfx.sendLongRange(m.level, ParticleTypes.CLOUD, jetX, jetY - 1.2D, jetZ, 12, 0.6D, 0.3D, 0.6D, 0.04D);
                CombatVfx.playLongRangeSound(m.level, jetX, jetY - 1.0D, jetZ,
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.3F, 0.72F, 280.0D);
            }

            if (!m.flaresPopped && m.tick == m.releaseTick + 6) {
                m.flaresPopped = true;
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 fp = jetPos.add(right.scale(side * 2.4D)).add(0.0D, -0.5D, 0.0D);
                    CombatVfx.sendLongRange(m.level, ParticleTypes.FLASH, fp.x, fp.y, fp.z, 1, 0, 0, 0, 0);
                    CombatVfx.sendLongRange(m.level, ParticleTypes.END_ROD, fp.x, fp.y, fp.z, 12, 0.4D, 0.4D, 0.4D, 0.14D);
                    CombatVfx.sendLongRange(m.level, ParticleTypes.FIREWORK, fp.x, fp.y, fp.z, 8, 0.3D, 0.3D, 0.3D, 0.10D);
                }
                CombatVfx.playLongRangeSound(m.level, jetX, jetY, jetZ,
                        ModSounds.FLARE_DEPLOY.get(), SoundSource.AMBIENT, 1.25F, 0.96F, 260.0D);
            }

            if (m.tick >= m.totalTicks) {
                ACTIVE.remove(m);
            }
        }
    }

    private static void renderJetSilhouetteAndContrails(ServerLevel level, Vec3 pos, Vec3 fwd, Vec3 right, boolean afterburner) {
        // Swept-wing jet fuselage & delta silhouette rendered at long distance
        CombatVfx.sendLongRange(level, JET_HULL, pos.x, pos.y, pos.z, 2, 0.18D, 0.08D, 0.18D, 0.0D);
        CombatVfx.sendLongRange(level, JET_HULL, pos.x + fwd.x * 2.2D, pos.y, pos.z + fwd.z * 2.2D, 1, 0.1D, 0.08D, 0.1D, 0.0D);
        CombatVfx.sendLongRange(level, JET_CANOPY, pos.x + fwd.x * 1.4D, pos.y + 0.42D, pos.z + fwd.z * 1.4D, 1, 0.05D, 0.05D, 0.05D, 0.0D);

        for (int side = -1; side <= 1; side += 2) {
            Vec3 midWing = pos.add(right.scale(side * 2.3D)).subtract(fwd.scale(0.8D));
            Vec3 tip = pos.add(right.scale(side * 4.4D)).subtract(fwd.scale(2.1D));
            CombatVfx.sendLongRange(level, JET_WING, midWing.x, midWing.y, midWing.z, 1, 0.12D, 0.04D, 0.12D, 0.0D);
            CombatVfx.sendLongRange(level, JET_WING, tip.x, tip.y, tip.z, 1, 0.08D, 0.04D, 0.08D, 0.0D);
            // Twin wingtip contrails
            CombatVfx.sendLongRange(level, ParticleTypes.CLOUD, tip.x, tip.y, tip.z, 2, 0.18D, 0.12D, 0.18D, 0.02D);
            // Twin engine exhaust & afterburner glow
            Vec3 eng = pos.add(right.scale(side * 0.95D)).subtract(fwd.scale(2.6D));
            CombatVfx.sendLongRange(level, ParticleTypes.FLAME, eng.x, eng.y, eng.z, afterburner ? 4 : 2, 0.12D, 0.12D, 0.12D, 0.05D);
            CombatVfx.sendLongRange(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, eng.x, eng.y, eng.z, 2, 0.22D, 0.15D, 0.22D, 0.02D);
        }
    }

    private static void spawnPayload(FlybyMission m, Vec3 jetPos) {
        @Nullable Player owner = m.ownerUUID != null ? m.level.getPlayerByUUID(m.ownerUUID) : null;
        Vec3 dropPos = jetPos.add(0.0D, -1.6D, 0.0D);

        switch (m.kind) {
            case AIR_MISSILE -> {
                if (m.missileType == null) return;
                switch (m.missileType) {
                    case STORM_SHADOW -> {
                        CruiseMissileEntity missile = new CruiseMissileEntity(m.level, owner, dropPos, m.targetPos);
                        if (!m.route.isEmpty()) missile.setRoute(m.route);
                        missile.setWarheadType(m.warheadType);
                        missile.setSyncedOwnerUUID(m.ownerUUID);
                        missile.setAirLaunched(m.dir.scale(0.85D).add(0.0D, -0.14D, 0.0D));
                        m.level.addFreshEntity(missile);
                    }
                    case TAURUS -> {
                        TaurusMissileEntity missile = new TaurusMissileEntity(m.level, owner, dropPos, m.targetPos);
                        if (!m.route.isEmpty()) missile.setRoute(m.route);
                        missile.setWarheadType(m.warheadType);
                        missile.setSyncedOwnerUUID(m.ownerUUID);
                        missile.setAirLaunched(m.dir.scale(0.88D).add(0.0D, -0.14D, 0.0D));
                        m.level.addFreshEntity(missile);
                    }
                    case KINZHAL -> {
                        HypersonicMissileEntity missile = new HypersonicMissileEntity(m.level, owner, dropPos, m.targetPos, true);
                        missile.setWarheadType(m.warheadType);
                        missile.setSyncedOwnerUUID(m.ownerUUID);
                        m.level.addFreshEntity(missile);
                    }
                    case HARM -> {
                        HarmMissileEntity missile = new HarmMissileEntity(m.level, owner, dropPos, m.targetPos);
                        missile.setWarheadType(m.warheadType);
                        missile.setSyncedOwnerUUID(m.ownerUUID);
                        missile.setFreeLock(m.freeLock);
                        missile.setAirLaunched(m.dir.scale(0.95D).add(0.0D, -0.16D, 0.0D));
                        m.level.addFreshEntity(missile);
                    }
                }
            }
            case SINGLE_GLIDE_BOMB -> {
                Vec3 vel = m.dir.scale(1.55D).add(0.0D, -0.32D, 0.0D);
                GlideBombEntity bomb = new GlideBombEntity(m.level, owner, dropPos, m.targetPos, vel);
                bomb.setWarheadType(m.warheadType);
                m.level.addFreshEntity(bomb);
            }
            case AIRSTRIKE_SALVO -> {
                double[] offsets = new double[]{-10.0D, 0.0D, 10.0D};
                for (int i = 0; i < offsets.length; i++) {
                    double tx = m.targetPos.x + m.dir.x * offsets[i];
                    double tz = m.targetPos.z + m.dir.z * offsets[i];
                    double ty = TargetDesignatorItem.resolveSurfaceY(m.level, tx, tz, (int) Math.floor(m.targetPos.y));
                    Vec3 impactPos = new Vec3(tx, ty, tz);
                    Vec3 bPos = dropPos.add(m.dir.scale((i - 1) * 3.5D));
                    Vec3 vel = m.dir.scale(1.65D).add(0.0D, -0.30D, 0.0D);
                    GlideBombEntity bomb = new GlideBombEntity(m.level, owner, bPos, impactPos, vel);
                    bomb.setWarheadType(m.warheadType);
                    bomb.setReleaseDelayTicks(i * 10);
                    m.level.addFreshEntity(bomb);
                }
            }
        }
    }
}
