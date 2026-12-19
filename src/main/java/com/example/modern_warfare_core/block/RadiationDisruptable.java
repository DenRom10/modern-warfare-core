package com.example.modern_warfare_core.block;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Implemented by radar, EW, SIGINT, repeater, and air-defense block entities
 * that can be temporarily suppressed/blinded by SEAD anti-radiation hits (AGM-88 HARM / Harop)
 * or intense nearby electromagnetic shockwaves.
 */
public interface RadiationDisruptable {
    void applyRadiationDisruption(int ticks);

    int getRadiationDisableTicks();

    default boolean isRadiationDisabled() {
        return getRadiationDisableTicks() > 0;
    }

    @Nullable
    UUID getRadiationOwnerUUID();
}
