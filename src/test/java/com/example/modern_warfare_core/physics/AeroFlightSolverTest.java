package com.example.modern_warfare_core.physics;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AeroFlightSolverTest {

    @Test
    void rotateTowardsPreservesUnitLengthAndClampsStep() {
        Vec3 from = new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 to = new Vec3(1.0D, 0.0D, 0.0D);
        double maxStep = Math.toRadians(15.0D);

        Vec3 stepped = AeroFlightSolver.rotateTowards(from, to, maxStep);
        assertEquals(1.0D, stepped.length(), 1.0E-5D);
        double angle = Math.acos(from.dot(stepped));
        assertEquals(maxStep, angle, 1.0E-4D);
    }

    @Test
    void rotateTowardsHandlesOppositeVectorsWithoutNaN() {
        Vec3 from = new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 to = new Vec3(0.0D, 0.0D, -1.0D);

        Vec3 stepped = AeroFlightSolver.rotateTowards(from, to, Math.toRadians(10.0D));
        assertTrue(Double.isFinite(stepped.x) && Double.isFinite(stepped.y) && Double.isFinite(stepped.z));
        assertEquals(1.0D, stepped.length(), 1.0E-5D);
    }

    @Test
    void leadTurnDistanceScalesWithinBounds() {
        double distSqr = AeroFlightSolver.computeLeadTurnDistSqr(1.5D, 0.08D);
        assertTrue(distSqr >= 16.0D * 16.0D && distSqr <= 48.0D * 48.0D);
    }

    @Test
    void machDragMultiplierReflectsTransonicPeakAndSupersonicSettling() {
        double mach1 = AtmosphereModel.MACH_ONE_BPT;
        double subsonic = AeroFlightSolver.computeMachDragMultiplier(mach1 * 0.5D);
        double transonicPeak = AeroFlightSolver.computeMachDragMultiplier(mach1 * 1.02D);
        double supersonic = AeroFlightSolver.computeMachDragMultiplier(mach1 * 2.2D);

        assertEquals(1.0D, subsonic, 1.0E-6D);
        assertTrue(transonicPeak > 1.30D && transonicPeak < 1.40D, "Expected transonic wave-drag peak near 1.34");
        assertTrue(supersonic > 1.05D && supersonic < transonicPeak, "Expected supersonic drag to settle below transonic peak");
    }
}
