package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.AirDefenseTurretModel;
import com.example.modern_warfare_core.client.model.BallisticLauncherModel;
import com.example.modern_warfare_core.client.model.BallisticMissileModel;
import com.example.modern_warfare_core.client.model.CruiseLauncherModel;
import com.example.modern_warfare_core.client.model.CruiseMissileModel;
import com.example.modern_warfare_core.client.model.FpvDroneModel;
import com.example.modern_warfare_core.client.model.GlideBombModel;
import com.example.modern_warfare_core.client.model.GuidedMissileModel;
import com.example.modern_warfare_core.client.model.HypersonicMissileModel;
import com.example.modern_warfare_core.client.model.InterceptorMissileModel;
import com.example.modern_warfare_core.client.model.LancetModel;
import com.example.modern_warfare_core.client.model.ShahedLauncherModel;
import com.example.modern_warfare_core.client.model.ShahedModel;
import com.example.modern_warfare_core.client.renderer.AirDefenseTurretRenderer;
import com.example.modern_warfare_core.client.renderer.BallisticLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.BallisticMissileRenderer;
import com.example.modern_warfare_core.client.renderer.CruiseLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.CruiseMissileRenderer;
import com.example.modern_warfare_core.client.renderer.FpvDroneRenderer;
import com.example.modern_warfare_core.client.renderer.GlideBombRenderer;
import com.example.modern_warfare_core.client.renderer.GuidedMissileRenderer;
import com.example.modern_warfare_core.client.renderer.HypersonicMissileRenderer;
import com.example.modern_warfare_core.client.renderer.InterceptorMissileRenderer;
import com.example.modern_warfare_core.client.renderer.LancetRenderer;
import com.example.modern_warfare_core.client.renderer.ShahedLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.ShahedRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            EntityRenderers.register(ModernWarfareCore.FPV_DRONE_ENTITY.get(), FpvDroneRenderer::new);
            EntityRenderers.register(ModernWarfareCore.GUIDED_MISSILE_ENTITY.get(), GuidedMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.INTERCEPTOR_ENTITY.get(), InterceptorMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.CRUISE_MISSILE_ENTITY.get(), CruiseMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.BALLISTIC_MISSILE_ENTITY.get(), BallisticMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.SHAHED_ENTITY.get(), ShahedRenderer::new);
            EntityRenderers.register(ModernWarfareCore.LANCET_ENTITY.get(), LancetRenderer::new);
            EntityRenderers.register(ModernWarfareCore.GLIDE_BOMB_ENTITY.get(), GlideBombRenderer::new);
            EntityRenderers.register(ModernWarfareCore.HYPERSONIC_MISSILE_ENTITY.get(), HypersonicMissileRenderer::new);

            BlockEntityRenderers.register(ModernWarfareCore.AIR_DEFENSE_TURRET_BE.get(), AirDefenseTurretRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.CRUISE_LAUNCHER_BE.get(), CruiseLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.BALLISTIC_LAUNCHER_BE.get(), BallisticLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.SHAHED_LAUNCHER_BE.get(), ShahedLauncherRenderer::new);
            net.minecraft.client.gui.screens.MenuScreens.register(ModernWarfareCore.MISSILE_DEPOT_MENU.get(), MissileDepotScreen::new);
        });
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FpvDroneModel.LAYER_LOCATION, FpvDroneModel::createBodyLayer);
        event.registerLayerDefinition(GuidedMissileModel.LAYER_LOCATION, GuidedMissileModel::createBodyLayer);
        event.registerLayerDefinition(InterceptorMissileModel.LAYER_LOCATION, InterceptorMissileModel::createBodyLayer);
        event.registerLayerDefinition(AirDefenseTurretModel.LAYER_LOCATION, AirDefenseTurretModel::createBodyLayer);
        event.registerLayerDefinition(CruiseLauncherModel.LAYER_LOCATION, CruiseLauncherModel::createBodyLayer);
        event.registerLayerDefinition(BallisticLauncherModel.LAYER_LOCATION, BallisticLauncherModel::createBodyLayer);
        event.registerLayerDefinition(ShahedLauncherModel.LAYER_LOCATION, ShahedLauncherModel::createBodyLayer);
        event.registerLayerDefinition(ShahedModel.LAYER_LOCATION, ShahedModel::createBodyLayer);
        event.registerLayerDefinition(CruiseMissileModel.LAYER_LOCATION, CruiseMissileModel::createBodyLayer);
        event.registerLayerDefinition(BallisticMissileModel.LAYER_LOCATION, BallisticMissileModel::createBodyLayer);
        event.registerLayerDefinition(LancetModel.LAYER_LOCATION, LancetModel::createBodyLayer);
        event.registerLayerDefinition(GlideBombModel.LAYER_LOCATION, GlideBombModel::createBodyLayer);
        event.registerLayerDefinition(HypersonicMissileModel.LAYER_LOCATION, HypersonicMissileModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("fpv_hud", FpvHudOverlay.INSTANCE);
        event.registerAboveAll("missile_hud", MissileHudOverlay.INSTANCE);
        event.registerAboveAll("turret_hud", TurretHudOverlay.INSTANCE);
        event.registerAboveAll("tactical_radar", TacticalRadarOverlay.INSTANCE);
    }
}
