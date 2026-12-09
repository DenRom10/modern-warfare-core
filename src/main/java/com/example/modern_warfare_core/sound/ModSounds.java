package com.example.modern_warfare_core.sound;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ModernWarfareCore.MOD_ID);

    public static final RegistryObject<SoundEvent> FPV_MOTOR = register("fpv_motor");
    public static final RegistryObject<SoundEvent> SHAHED_ENGINE = register("shahed_engine");
    public static final RegistryObject<SoundEvent> JET_TURBINE = register("jet_turbine");
    public static final RegistryObject<SoundEvent> MISSILE_LAUNCH = register("missile_launch");
    public static final RegistryObject<SoundEvent> HEAVY_MISSILE_LAUNCH = register("heavy_missile_launch");
    public static final RegistryObject<SoundEvent> STINGER_LAUNCH = register("stinger_launch");
    public static final RegistryObject<SoundEvent> HOWITZER_FIRE = register("howitzer_fire");
    public static final RegistryObject<SoundEvent> FLAK_FIRE = register("flak_fire");
    public static final RegistryObject<SoundEvent> FLAK_AIRBURST = register("flak_airburst");
    public static final RegistryObject<SoundEvent> EXPLOSION_HEAVY = register("explosion_heavy");
    public static final RegistryObject<SoundEvent> EXPLOSION_DISTANT = register("explosion_distant");
    public static final RegistryObject<SoundEvent> FLARE_DEPLOY = register("flare_deploy");
    public static final RegistryObject<SoundEvent> ATGM_LOCK_TONE = register("atgm_lock_tone");
    public static final RegistryObject<SoundEvent> ATGM_LOCKED_TONE = register("atgm_locked_tone");
    public static final RegistryObject<SoundEvent> AIR_RAID_SIREN = register("air_raid_siren");
    public static final RegistryObject<SoundEvent> EW_HUM = register("ew_hum");
    public static final RegistryObject<SoundEvent> ACOUSTIC_PING = register("acoustic_ping");
    public static final RegistryObject<SoundEvent> REPAIR_WRENCH = register("repair_wrench");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ModernWarfareCore.MOD_ID, name)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
