package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.AirDefenseTurretModel;
import com.example.modern_warfare_core.client.model.IrisTLauncherModel;
import com.example.modern_warfare_core.client.model.NasamsLauncherModel;
import com.example.modern_warfare_core.client.model.PatriotLauncherModel;
import com.example.modern_warfare_core.client.model.PhalanxCiwsModel;
import com.example.modern_warfare_core.client.model.BallisticLauncherModel;
import com.example.modern_warfare_core.client.model.BallisticMissileModel;
import com.example.modern_warfare_core.client.model.BayraktarModel;
import com.example.modern_warfare_core.client.model.BoberModel;
import com.example.modern_warfare_core.client.model.CruiseLauncherModel;
import com.example.modern_warfare_core.client.model.CruiseMissileModel;
import com.example.modern_warfare_core.client.model.FpvDroneModel;
import com.example.modern_warfare_core.client.model.GerberaModel;
import com.example.modern_warfare_core.client.model.GlideBombModel;
import com.example.modern_warfare_core.client.model.GmlrsMissileModel;
import com.example.modern_warfare_core.client.model.GuidedMissileModel;
import com.example.modern_warfare_core.client.model.HaropModel;
import com.example.modern_warfare_core.client.model.HimarsLauncherModel;
import com.example.modern_warfare_core.client.model.HypersonicMissileModel;
import com.example.modern_warfare_core.client.model.InterceptorMissileModel;
import com.example.modern_warfare_core.client.model.IskanderMissileModel;
import com.example.modern_warfare_core.client.model.JetShahedModel;
import com.example.modern_warfare_core.client.model.LancetModel;
import com.example.modern_warfare_core.client.model.LyutyiModel;
import com.example.modern_warfare_core.client.model.NeptuneMissileModel;
import com.example.modern_warfare_core.client.model.PalianytsiaMissileModel;
import com.example.modern_warfare_core.client.model.PrsmMissileModel;
import com.example.modern_warfare_core.client.model.ReconDroneModel;
import com.example.modern_warfare_core.client.model.RelayDroneModel;
import com.example.modern_warfare_core.client.model.SapsanMissileModel;
import com.example.modern_warfare_core.client.model.Shahed131Model;
import com.example.modern_warfare_core.client.model.ShahedLauncherModel;
import com.example.modern_warfare_core.client.model.ArtilleryShellModel;
import com.example.modern_warfare_core.client.model.FlakTurretModel;
import com.example.modern_warfare_core.client.model.HarmMissileModel;
import com.example.modern_warfare_core.client.model.HowitzerModel;
import com.example.modern_warfare_core.client.model.ManpadsMissileModel;
import com.example.modern_warfare_core.client.model.RadarStationModel;
import com.example.modern_warfare_core.client.model.SeaDroneModel;
import com.example.modern_warfare_core.client.model.ShahedModel;
import com.example.modern_warfare_core.client.model.SwitchbladeModel;
import com.example.modern_warfare_core.client.model.TacticalUavLauncherModel;
import com.example.modern_warfare_core.client.model.TaurusMissileModel;
import com.example.modern_warfare_core.client.model.TomahawkMissileModel;
import com.example.modern_warfare_core.client.model.TrembitaMissileModel;
import com.example.modern_warfare_core.client.model.UgvRobotModel;
import com.example.modern_warfare_core.client.model.VampireBomberModel;
import com.example.modern_warfare_core.client.renderer.AirDefenseSystemRenderer;
import com.example.modern_warfare_core.client.renderer.AirDefenseTurretRenderer;
import com.example.modern_warfare_core.client.renderer.ArtilleryShellRenderer;
import com.example.modern_warfare_core.client.renderer.BallisticLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.BallisticMissileRenderer;
import com.example.modern_warfare_core.client.renderer.BayraktarRenderer;
import com.example.modern_warfare_core.client.renderer.BoberRenderer;
import com.example.modern_warfare_core.client.renderer.ChaffCountermeasureRenderer;
import com.example.modern_warfare_core.client.renderer.CruiseLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.CruiseMissileRenderer;
import com.example.modern_warfare_core.client.renderer.EmptyEntityRenderer;
import com.example.modern_warfare_core.client.renderer.FlakTracerRenderer;
import com.example.modern_warfare_core.client.renderer.FlakTurretRenderer;
import com.example.modern_warfare_core.client.renderer.FlareCountermeasureRenderer;
import com.example.modern_warfare_core.client.renderer.FpvDroneRenderer;
import com.example.modern_warfare_core.client.renderer.GerberaRenderer;
import com.example.modern_warfare_core.client.renderer.GlideBombRenderer;
import com.example.modern_warfare_core.client.renderer.GmlrsMissileRenderer;
import com.example.modern_warfare_core.client.renderer.GuidedMissileRenderer;
import com.example.modern_warfare_core.client.renderer.HarmMissileRenderer;
import com.example.modern_warfare_core.client.renderer.HaropRenderer;
import com.example.modern_warfare_core.client.renderer.HimarsLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.HowitzerRenderer;
import com.example.modern_warfare_core.client.renderer.HypersonicMissileRenderer;
import com.example.modern_warfare_core.client.renderer.InterceptorMissileRenderer;
import com.example.modern_warfare_core.client.renderer.IskanderMissileRenderer;
import com.example.modern_warfare_core.client.renderer.JetShahedRenderer;
import com.example.modern_warfare_core.client.renderer.LancetRenderer;
import com.example.modern_warfare_core.client.renderer.LyutyiRenderer;
import com.example.modern_warfare_core.client.renderer.ManpadsMissileRenderer;
import com.example.modern_warfare_core.client.renderer.NeptuneMissileRenderer;
import com.example.modern_warfare_core.client.renderer.PalianytsiaMissileRenderer;
import com.example.modern_warfare_core.client.renderer.PrsmMissileRenderer;
import com.example.modern_warfare_core.client.renderer.RadarStationRenderer;
import com.example.modern_warfare_core.client.renderer.ReconDroneRenderer;
import com.example.modern_warfare_core.client.renderer.RelayDroneRenderer;
import com.example.modern_warfare_core.client.renderer.SapsanMissileRenderer;
import com.example.modern_warfare_core.client.renderer.SeaDroneRenderer;
import com.example.modern_warfare_core.client.renderer.AirfieldPadRenderer;
import com.example.modern_warfare_core.client.renderer.AttackHelicopterRenderer;
import com.example.modern_warfare_core.client.renderer.LaserCiwsRenderer;
import com.example.modern_warfare_core.client.renderer.MobileAAVehicleRenderer;
import com.example.modern_warfare_core.client.renderer.StrikeJetRenderer;
import com.example.modern_warfare_core.client.renderer.WeaponItemRenderer;
import com.example.modern_warfare_core.client.renderer.Shahed131Renderer;
import com.example.modern_warfare_core.client.renderer.ShahedLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.ShahedRenderer;
import com.example.modern_warfare_core.client.renderer.SwitchbladeRenderer;
import com.example.modern_warfare_core.client.renderer.TacticalUavLauncherRenderer;
import com.example.modern_warfare_core.client.renderer.TaurusMissileRenderer;
import com.example.modern_warfare_core.client.renderer.TomahawkMissileRenderer;
import com.example.modern_warfare_core.client.renderer.TrembitaMissileRenderer;
import com.example.modern_warfare_core.client.renderer.UgvRobotRenderer;
import com.example.modern_warfare_core.client.renderer.VampireBomberRenderer;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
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
            EntityRenderers.register(ModernWarfareCore.SHAHED_131_ENTITY.get(), Shahed131Renderer::new);
            EntityRenderers.register(ModernWarfareCore.JET_SHAHED_ENTITY.get(), JetShahedRenderer::new);
            EntityRenderers.register(ModernWarfareCore.BOBER_ENTITY.get(), BoberRenderer::new);
            EntityRenderers.register(ModernWarfareCore.LYUTYI_ENTITY.get(), LyutyiRenderer::new);
            EntityRenderers.register(ModernWarfareCore.HAROP_ENTITY.get(), HaropRenderer::new);
            EntityRenderers.register(ModernWarfareCore.GERBERA_ENTITY.get(), GerberaRenderer::new);
            EntityRenderers.register(ModernWarfareCore.RECON_DRONE_ENTITY.get(), ReconDroneRenderer::new);
            EntityRenderers.register(ModernWarfareCore.LANCET_ENTITY.get(), LancetRenderer::new);
            EntityRenderers.register(ModernWarfareCore.GLIDE_BOMB_ENTITY.get(), GlideBombRenderer::new);
            EntityRenderers.register(ModernWarfareCore.HYPERSONIC_MISSILE_ENTITY.get(), HypersonicMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.THERMAL_SMOKE_CLOUD_ENTITY.get(), EmptyEntityRenderer::new);
            EntityRenderers.register(ModernWarfareCore.CLUSTER_BOMBLET_ENTITY.get(), EmptyEntityRenderer::new);

            // v5.0.0 Real-World Strategic Missiles & Combat Drones
            EntityRenderers.register(ModernWarfareCore.NEPTUNE_MISSILE_ENTITY.get(), NeptuneMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.TAURUS_MISSILE_ENTITY.get(), TaurusMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.TOMAHAWK_MISSILE_ENTITY.get(), TomahawkMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.PALIANYTSIA_MISSILE_ENTITY.get(), PalianytsiaMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.TREMBITA_MISSILE_ENTITY.get(), TrembitaMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.ISKANDER_MISSILE_ENTITY.get(), IskanderMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.GMLRS_MISSILE_ENTITY.get(), GmlrsMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.PRSM_MISSILE_ENTITY.get(), PrsmMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.SAPSAN_MISSILE_ENTITY.get(), SapsanMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.SWITCHBLADE_DRONE_ENTITY.get(), SwitchbladeRenderer::new);
            EntityRenderers.register(ModernWarfareCore.BAYRAKTAR_DRONE_ENTITY.get(), BayraktarRenderer::new);

            // v6.0.0 Layered Air Defense, Naval, UGV, Artillery & Munitions
            EntityRenderers.register(ModernWarfareCore.FLAK_TRACER_ENTITY.get(), FlakTracerRenderer::new);
            EntityRenderers.register(ModernWarfareCore.MANPADS_MISSILE_ENTITY.get(), ManpadsMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.HARM_MISSILE_ENTITY.get(), HarmMissileRenderer::new);
            EntityRenderers.register(ModernWarfareCore.VAMPIRE_BOMBER_ENTITY.get(), VampireBomberRenderer::new);
            EntityRenderers.register(ModernWarfareCore.SEA_DRONE_ENTITY.get(), SeaDroneRenderer::new);
            EntityRenderers.register(ModernWarfareCore.UGV_ROBOT_ENTITY.get(), UgvRobotRenderer::new);
            EntityRenderers.register(ModernWarfareCore.ARTILLERY_SHELL_ENTITY.get(), ArtilleryShellRenderer::new);

            // v7.0.0 Countermeasures & Airborne Relay
            EntityRenderers.register(ModernWarfareCore.FLARE_COUNTERMEASURE_ENTITY.get(), FlareCountermeasureRenderer::new);
            EntityRenderers.register(ModernWarfareCore.CHAFF_COUNTERMEASURE_ENTITY.get(), ChaffCountermeasureRenderer::new);
            EntityRenderers.register(ModernWarfareCore.RELAY_DRONE_ENTITY.get(), RelayDroneRenderer::new);

            // v9.0.0 Pilotable Multi-Weapon Strike Jet
            EntityRenderers.register(ModernWarfareCore.STRIKE_JET_ENTITY.get(), StrikeJetRenderer::new);

            // v10.0.0 Pilotable Attack Helicopter & Mobile AA Technical
            EntityRenderers.register(ModernWarfareCore.ATTACK_HELICOPTER_ENTITY.get(), AttackHelicopterRenderer::new);
            EntityRenderers.register(ModernWarfareCore.MOBILE_AA_ENTITY.get(), MobileAAVehicleRenderer::new);

            BlockEntityRenderers.register(ModernWarfareCore.AIR_DEFENSE_TURRET_BE.get(), AirDefenseTurretRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.CRUISE_LAUNCHER_BE.get(), CruiseLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.BALLISTIC_LAUNCHER_BE.get(), BallisticLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.HIMARS_LAUNCHER_BE.get(), HimarsLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.SHAHED_LAUNCHER_BE.get(), ShahedLauncherRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.TACTICAL_UAV_LAUNCHER_BE.get(), TacticalUavLauncherRenderer::new);

            // v6.0.0 BlockEntity Renderers
            BlockEntityRenderers.register(ModernWarfareCore.FLAK_TURRET_BE.get(), FlakTurretRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.RADAR_STATION_BE.get(), RadarStationRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.HOWITZER_BE.get(), HowitzerRenderer::new);

            // Real-World Layered Air Defense BlockEntity Renderers
            BlockEntityRenderers.register(ModernWarfareCore.PATRIOT_LAUNCHER_BE.get(), AirDefenseSystemRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.IRIS_T_LAUNCHER_BE.get(), AirDefenseSystemRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.PHALANX_CIWS_BE.get(), AirDefenseSystemRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.NASAMS_LAUNCHER_BE.get(), AirDefenseSystemRenderer::new);

            // v10.0.0 Laser CIWS & Airfield Pad BlockEntity Renderers
            BlockEntityRenderers.register(ModernWarfareCore.LASER_CIWS_BE.get(), LaserCiwsRenderer::new);
            BlockEntityRenderers.register(ModernWarfareCore.AIRFIELD_PAD_BE.get(), AirfieldPadRenderer::new);

            // Render layer cutouts for transparent netting and reinforced bunker doors
            ItemBlockRenderTypes.setRenderLayer(ModernWarfareCore.ANTI_DRONE_NET_BLOCK.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModernWarfareCore.BUNKER_DOOR_BLOCK.get(), RenderType.cutout());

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
        event.registerLayerDefinition(HimarsLauncherModel.LAYER_LOCATION, HimarsLauncherModel::createBodyLayer);
        event.registerLayerDefinition(ShahedLauncherModel.LAYER_LOCATION, ShahedLauncherModel::createBodyLayer);
        event.registerLayerDefinition(TacticalUavLauncherModel.LAYER_LOCATION, TacticalUavLauncherModel::createBodyLayer);
        event.registerLayerDefinition(ShahedModel.LAYER_LOCATION, ShahedModel::createBodyLayer);
        event.registerLayerDefinition(Shahed131Model.LAYER_LOCATION, Shahed131Model::createBodyLayer);
        event.registerLayerDefinition(JetShahedModel.LAYER_LOCATION, JetShahedModel::createBodyLayer);
        event.registerLayerDefinition(BoberModel.LAYER_LOCATION, BoberModel::createBodyLayer);
        event.registerLayerDefinition(LyutyiModel.LAYER_LOCATION, LyutyiModel::createBodyLayer);
        event.registerLayerDefinition(HaropModel.LAYER_LOCATION, HaropModel::createBodyLayer);
        event.registerLayerDefinition(GerberaModel.LAYER_LOCATION, GerberaModel::createBodyLayer);
        event.registerLayerDefinition(ReconDroneModel.LAYER_LOCATION, ReconDroneModel::createBodyLayer);
        event.registerLayerDefinition(CruiseMissileModel.LAYER_LOCATION, CruiseMissileModel::createBodyLayer);
        event.registerLayerDefinition(BallisticMissileModel.LAYER_LOCATION, BallisticMissileModel::createBodyLayer);
        event.registerLayerDefinition(LancetModel.LAYER_LOCATION, LancetModel::createBodyLayer);
        event.registerLayerDefinition(GlideBombModel.LAYER_LOCATION, GlideBombModel::createBodyLayer);
        event.registerLayerDefinition(HypersonicMissileModel.LAYER_LOCATION, HypersonicMissileModel::createBodyLayer);

        // v5.0.0 Model Layers
        event.registerLayerDefinition(NeptuneMissileModel.LAYER_LOCATION, NeptuneMissileModel::createBodyLayer);
        event.registerLayerDefinition(TaurusMissileModel.LAYER_LOCATION, TaurusMissileModel::createBodyLayer);
        event.registerLayerDefinition(TomahawkMissileModel.LAYER_LOCATION, TomahawkMissileModel::createBodyLayer);
        event.registerLayerDefinition(PalianytsiaMissileModel.LAYER_LOCATION, PalianytsiaMissileModel::createBodyLayer);
        event.registerLayerDefinition(TrembitaMissileModel.LAYER_LOCATION, TrembitaMissileModel::createBodyLayer);
        event.registerLayerDefinition(IskanderMissileModel.LAYER_LOCATION, IskanderMissileModel::createBodyLayer);
        event.registerLayerDefinition(GmlrsMissileModel.LAYER_LOCATION, GmlrsMissileModel::createBodyLayer);
        event.registerLayerDefinition(PrsmMissileModel.LAYER_LOCATION, PrsmMissileModel::createBodyLayer);
        event.registerLayerDefinition(SapsanMissileModel.LAYER_LOCATION, SapsanMissileModel::createBodyLayer);
        event.registerLayerDefinition(SwitchbladeModel.LAYER_LOCATION, SwitchbladeModel::createBodyLayer);
        event.registerLayerDefinition(BayraktarModel.LAYER_LOCATION, BayraktarModel::createBodyLayer);

        // v6.0.0 Model Layers
        event.registerLayerDefinition(FlakTurretModel.LAYER_LOCATION, FlakTurretModel::createBodyLayer);
        event.registerLayerDefinition(RadarStationModel.LAYER_LOCATION, RadarStationModel::createBodyLayer);
        event.registerLayerDefinition(HowitzerModel.LAYER_LOCATION, HowitzerModel::createBodyLayer);
        event.registerLayerDefinition(HarmMissileModel.LAYER_LOCATION, HarmMissileModel::createBodyLayer);
        event.registerLayerDefinition(ManpadsMissileModel.LAYER_LOCATION, ManpadsMissileModel::createBodyLayer);
        event.registerLayerDefinition(VampireBomberModel.LAYER_LOCATION, VampireBomberModel::createBodyLayer);
        event.registerLayerDefinition(SeaDroneModel.LAYER_LOCATION, SeaDroneModel::createBodyLayer);
        event.registerLayerDefinition(UgvRobotModel.LAYER_LOCATION, UgvRobotModel::createBodyLayer);
        event.registerLayerDefinition(ArtilleryShellModel.LAYER_LOCATION, ArtilleryShellModel::createBodyLayer);
        // v7.0.0 Model Layers
        event.registerLayerDefinition(RelayDroneModel.LAYER_LOCATION, RelayDroneModel::createBodyLayer);
        // Real-World Air Defense Model Layers
        event.registerLayerDefinition(PatriotLauncherModel.LAYER_LOCATION, PatriotLauncherModel::createBodyLayer);
        event.registerLayerDefinition(IrisTLauncherModel.LAYER_LOCATION, IrisTLauncherModel::createBodyLayer);
        event.registerLayerDefinition(PhalanxCiwsModel.LAYER_LOCATION, PhalanxCiwsModel::createBodyLayer);
        event.registerLayerDefinition(NasamsLauncherModel.LAYER_LOCATION, NasamsLauncherModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("fpv_hud", FpvHudOverlay.INSTANCE);
        event.registerAboveAll("missile_hud", MissileHudOverlay.INSTANCE);
        event.registerAboveAll("manpads_hud", ManpadsHudOverlay.INSTANCE);
        event.registerAboveAll("ew_rifle_hud", EwRifleHudOverlay.INSTANCE);
        event.registerAboveAll("turret_hud", TurretHudOverlay.INSTANCE);
        event.registerAboveAll("tactical_radar", TacticalRadarOverlay.INSTANCE);
        event.registerAboveAll("missile_threat_hud", MissileThreatHudOverlay.INSTANCE);
        event.registerAboveAll("strike_jet_hud", StrikeJetHudOverlay.INSTANCE);
        event.registerAboveAll("attack_helicopter_hud", AttackHelicopterHudOverlay.INSTANCE);
        event.registerAboveAll("shockwave_flash", CameraShakeManager.SHOCKWAVE_FLASH_OVERLAY);
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> {
            ObjMeshLoader.clearCache();
            WeaponItemRenderer.clearBoundsCache();
        });
    }
}
