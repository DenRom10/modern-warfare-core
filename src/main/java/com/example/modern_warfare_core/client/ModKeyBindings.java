package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ModKeyBindings {
    public static final String CATEGORY = "key.categories.modern_warfare_core";

    public static final KeyMapping KEY_DRONE_EXIT = new KeyMapping(
            "key.modern_warfare_core.drone_exit",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            CATEGORY
    );

    public static final KeyMapping KEY_DRONE_DETONATE = new KeyMapping(
            "key.modern_warfare_core.drone_detonate",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    public static final KeyMapping KEY_DRONE_HOVER = new KeyMapping(
            "key.modern_warfare_core.drone_hover",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            CATEGORY
    );

    public static final KeyMapping KEY_DRONE_ARM = new KeyMapping(
            "key.modern_warfare_core.drone_arm",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY
    );

    public static final KeyMapping KEY_DRONE_ZOOM = new KeyMapping(
            "key.modern_warfare_core.drone_zoom",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            CATEGORY
    );
    public static final KeyMapping KEY_DRONE_THERMAL = new KeyMapping(
            "key.modern_warfare_core.drone_thermal",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            CATEGORY
    );

    public static final KeyMapping KEY_LAUNCHER_MODE = new KeyMapping(
            "key.modern_warfare_core.launcher_mode",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            CATEGORY
    );

    public static final KeyMapping KEY_TARGET_MAP = new KeyMapping(
            "key.modern_warfare_core.target_map",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            CATEGORY
    );

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_DRONE_EXIT);
        event.register(KEY_DRONE_DETONATE);
        event.register(KEY_DRONE_HOVER);
        event.register(KEY_DRONE_ARM);
        event.register(KEY_DRONE_ZOOM);
        event.register(KEY_DRONE_THERMAL);
        event.register(KEY_LAUNCHER_MODE);
        event.register(KEY_TARGET_MAP);
    }
}
