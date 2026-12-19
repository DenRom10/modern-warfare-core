package com.example.modern_warfare_core;

import com.example.modern_warfare_core.block.*;
import com.example.modern_warfare_core.entity.*;
import com.example.modern_warfare_core.item.*;
import com.example.modern_warfare_core.menu.MissileDepotMenu;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.List;

@Mod(ModernWarfareCore.MOD_ID)
public class ModernWarfareCore {
    public static final String MOD_ID = "modern_warfare_core";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    // Items
    public static final RegistryObject<Item> FPV_DRONE_ITEM = ITEMS.register("fpv_drone",
            () -> new FpvDroneItem(new Item.Properties().stacksTo(16), false));
    public static final RegistryObject<Item> FIBER_FPV_DRONE_ITEM = ITEMS.register("fiber_fpv_drone",
            () -> new FpvDroneItem(new Item.Properties().stacksTo(8), true));
    public static final RegistryObject<Item> DRONE_CONTROLLER_ITEM = ITEMS.register("drone_controller",
            () -> new DroneControllerItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MISSILE_LAUNCHER_ITEM = ITEMS.register("missile_launcher",
            () -> new MissileLauncherItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ATGM_MISSILE_ITEM = ITEMS.register("atgm_missile",
            () -> new AtgmMissileItem(new Item.Properties().stacksTo(8)));

    // Targeting & Strategic Weapon Items
    public static final RegistryObject<Item> TARGET_DESIGNATOR_ITEM = ITEMS.register("target_designator",
            () -> new TargetDesignatorItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CRUISE_MISSILE_ITEM = ITEMS.register("cruise_missile",
            () -> new CruiseMissileItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> BALLISTIC_MISSILE_ITEM = ITEMS.register("ballistic_missile",
            () -> new BallisticMissileItem(new Item.Properties().stacksTo(2)));
    public static final RegistryObject<Item> SHAHED_ITEM = ITEMS.register("shahed_drone",
            () -> new ShahedItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> LANCET_ITEM = ITEMS.register("lancet_drone",
            () -> new LancetItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> GLIDE_BOMB_ITEM = ITEMS.register("glide_bomb",
            () -> new GlideBombItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> HYPERSONIC_MISSILE_ITEM = ITEMS.register("hypersonic_missile",
            () -> new HypersonicMissileItem(new Item.Properties().stacksTo(2)));
    public static final RegistryObject<Item> AIRSTRIKE_MARKER_ITEM = ITEMS.register("airstrike_marker",
            () -> new AirstrikeMarkerItem(new Item.Properties().stacksTo(2)));
    public static final RegistryObject<Item> HIGH_EXPLOSIVE_WARHEAD = ITEMS.register("high_explosive_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.HIGH_EXPLOSIVE));
    public static final RegistryObject<Item> FRAGMENTATION_WARHEAD = ITEMS.register("fragmentation_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.FRAGMENTATION));
    public static final RegistryObject<Item> SHAPED_CHARGE_WARHEAD = ITEMS.register("shaped_charge_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.SHAPED_CHARGE));
    public static final RegistryObject<Item> THERMOBARIC_WARHEAD = ITEMS.register("thermobaric_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.THERMOBARIC));
    public static final RegistryObject<Item> CLUSTER_WARHEAD = ITEMS.register("cluster_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.CLUSTER));
    public static final RegistryObject<Item> SMOKE_SCREEN_WARHEAD = ITEMS.register("smoke_screen_warhead",
            () -> new WarheadItem(new Item.Properties().stacksTo(16), WarheadType.SMOKE_SCREEN));

    public static final RegistryObject<Item> DRONE_DETECTOR_ITEM = ITEMS.register("drone_detector",
            () -> new DroneDetectorItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RECON_DRONE_ITEM = ITEMS.register("recon_drone",
            () -> new ReconDroneItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> JET_SHAHED_ITEM = ITEMS.register("jet_shahed_drone",
            () -> new JetShahedItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> BOBER_ITEM = ITEMS.register("bober_drone",
            () -> new BoberItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> GERBERA_ITEM = ITEMS.register("gerbera_drone",
            () -> new GerberaItem(new Item.Properties().stacksTo(8)));
    public static final RegistryObject<Item> LYUTYI_ITEM = ITEMS.register("lyutyi_drone",
            () -> new LyutyiItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> SHAHED_131_ITEM = ITEMS.register("shahed_131_drone",
            () -> new Shahed131Item(new Item.Properties().stacksTo(8)));
    public static final RegistryObject<Item> HAROP_ITEM = ITEMS.register("harop_drone",
            () -> new HaropItem(new Item.Properties().stacksTo(4)));

    // v5.0.0 Real-World Strategic Missiles & Combat Drones (Launcher-Only)
    public static final RegistryObject<Item> NEPTUNE_MISSILE_ITEM = ITEMS.register("neptune_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(4),
                    LauncherOnlyMunitionItem.LauncherTarget.CRUISE,
                    "tooltip.modern_warfare_core.neptune_missile.desc",
                    "tooltip.modern_warfare_core.neptune_missile.stats",
                    ChatFormatting.AQUA));
    public static final RegistryObject<Item> TAURUS_MISSILE_ITEM = ITEMS.register("taurus_missile",
            () -> new AirLaunchMunitionItem(new Item.Properties().stacksTo(4),
                    AirLaunchMunitionItem.AirMunitionType.TAURUS,
                    "tooltip.modern_warfare_core.taurus_missile.desc",
                    "tooltip.modern_warfare_core.taurus_missile.stats",
                    ChatFormatting.GOLD));
    public static final RegistryObject<Item> TOMAHAWK_MISSILE_ITEM = ITEMS.register("tomahawk_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(4),
                    LauncherOnlyMunitionItem.LauncherTarget.CRUISE,
                    "tooltip.modern_warfare_core.tomahawk_missile.desc",
                    "tooltip.modern_warfare_core.tomahawk_missile.stats",
                    ChatFormatting.YELLOW));
    public static final RegistryObject<Item> PALIANYTSIA_MISSILE_ITEM = ITEMS.register("palianytsia_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(4),
                    LauncherOnlyMunitionItem.LauncherTarget.CRUISE_OR_CATAPULT,
                    "tooltip.modern_warfare_core.palianytsia_missile.desc",
                    "tooltip.modern_warfare_core.palianytsia_missile.stats",
                    ChatFormatting.LIGHT_PURPLE));
    public static final RegistryObject<Item> TREMBITA_MISSILE_ITEM = ITEMS.register("trembita_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(8),
                    LauncherOnlyMunitionItem.LauncherTarget.CRUISE_OR_CATAPULT,
                    "tooltip.modern_warfare_core.trembita_missile.desc",
                    "tooltip.modern_warfare_core.trembita_missile.stats",
                    ChatFormatting.YELLOW));
    public static final RegistryObject<Item> ISKANDER_MISSILE_ITEM = ITEMS.register("iskander_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(2),
                    LauncherOnlyMunitionItem.LauncherTarget.BALLISTIC,
                    "tooltip.modern_warfare_core.iskander_missile.desc",
                    "tooltip.modern_warfare_core.iskander_missile.stats",
                    ChatFormatting.RED));
    public static final RegistryObject<Item> GMLRS_MISSILE_ITEM = ITEMS.register("gmlrs_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(6),
                    LauncherOnlyMunitionItem.LauncherTarget.HIMARS,
                    "tooltip.modern_warfare_core.gmlrs_missile.desc",
                    "tooltip.modern_warfare_core.gmlrs_missile.stats",
                    ChatFormatting.GOLD));
    public static final RegistryObject<Item> PRSM_MISSILE_ITEM = ITEMS.register("prsm_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(4),
                    LauncherOnlyMunitionItem.LauncherTarget.HIMARS,
                    "tooltip.modern_warfare_core.prsm_missile.desc",
                    "tooltip.modern_warfare_core.prsm_missile.stats",
                    ChatFormatting.AQUA));
    public static final RegistryObject<Item> SAPSAN_MISSILE_ITEM = ITEMS.register("sapsan_missile",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(2),
                    LauncherOnlyMunitionItem.LauncherTarget.BALLISTIC,
                    "tooltip.modern_warfare_core.sapsan_missile.desc",
                    "tooltip.modern_warfare_core.sapsan_missile.stats",
                    ChatFormatting.GOLD));
    public static final RegistryObject<Item> SWITCHBLADE_DRONE_ITEM = ITEMS.register("switchblade_drone",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(8),
                    LauncherOnlyMunitionItem.LauncherTarget.TACTICAL_UAV,
                    "tooltip.modern_warfare_core.switchblade_drone.desc",
                    "tooltip.modern_warfare_core.switchblade_drone.stats",
                    ChatFormatting.GREEN));
    public static final RegistryObject<Item> BAYRAKTAR_DRONE_ITEM = ITEMS.register("bayraktar_drone",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(2),
                    LauncherOnlyMunitionItem.LauncherTarget.TACTICAL_UAV,
                    "tooltip.modern_warfare_core.bayraktar_drone.desc",
                    "tooltip.modern_warfare_core.bayraktar_drone.stats",
                    ChatFormatting.AQUA));

    // v6.0.0 Layered Air Defense, SEAD, Naval/Ground Drones, FLIR & Artillery Items
    public static final RegistryObject<Item> FLAK_AMMO_BOX_ITEM = ITEMS.register("flak_ammo_box",
            () -> tooltipItem(16, "tooltip.modern_warfare_core.flak_ammo_box.desc", ChatFormatting.GRAY));
    public static final RegistryObject<Item> MANPADS_LAUNCHER_ITEM = ITEMS.register("manpads_launcher",
            () -> new ManpadsLauncherItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MANPADS_MISSILE_ITEM = ITEMS.register("manpads_missile",
            () -> model3dTooltipItem(8, "tooltip.modern_warfare_core.manpads_missile.desc", ChatFormatting.GRAY));
    public static final RegistryObject<Item> EW_RIFLE_ITEM = ITEMS.register("ew_rifle",
            () -> new EwRifleItem(new Item.Properties().durability(240)));
    public static final RegistryObject<Item> HARM_MISSILE_ITEM = ITEMS.register("harm_missile",
            () -> new AirLaunchMunitionItem(new Item.Properties().stacksTo(4),
                    AirLaunchMunitionItem.AirMunitionType.HARM,
                    "tooltip.modern_warfare_core.harm_missile.desc",
                    "tooltip.modern_warfare_core.harm_missile.stats",
                    ChatFormatting.RED));
    public static final RegistryObject<Item> INTERCEPTOR_FPV_ITEM = ITEMS.register("interceptor_fpv_drone",
            () -> new FpvDroneItem(new Item.Properties().stacksTo(8), false, true));
    public static final RegistryObject<Item> VAMPIRE_BOMBER_ITEM = ITEMS.register("vampire_bomber_drone",
            () -> new LauncherOnlyMunitionItem(new Item.Properties().stacksTo(2),
                    LauncherOnlyMunitionItem.LauncherTarget.TACTICAL_UAV,
                    "tooltip.modern_warfare_core.vampire_bomber.desc",
                    "tooltip.modern_warfare_core.vampire_bomber.stats",
                    ChatFormatting.DARK_PURPLE));
    public static final RegistryObject<Item> SEA_DRONE_ITEM = ITEMS.register("sea_drone",
            () -> new SeaDroneItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> UGV_ROBOT_ITEM = ITEMS.register("ugv_robot",
            () -> new UgvRobotItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TACTICAL_HELMET_ITEM = ITEMS.register("tactical_helmet",
            () -> new TacticalHelmetItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ARTILLERY_SHELL_ITEM = ITEMS.register("artillery_shell",
            () -> model3dTooltipItem(16, "tooltip.modern_warfare_core.artillery_shell.desc", ChatFormatting.GRAY));
    public static final RegistryObject<Item> MINE_ARTILLERY_SHELL_ITEM = ITEMS.register("mine_artillery_shell",
            () -> tooltipItem(8, "tooltip.modern_warfare_core.mine_artillery_shell.desc", ChatFormatting.YELLOW));

    // v7.0.0 Countermeasures, Passive Acoustics, Personal EW, Relay & Field Engineering
    public static final RegistryObject<Item> EW_BACKPACK_ITEM = ITEMS.register("ew_backpack",
            () -> new EwBackpackItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RELAY_DRONE_ITEM = ITEMS.register("relay_drone",
            () -> new RelayDroneItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> REPAIR_KIT_ITEM = ITEMS.register("repair_kit",
            () -> new RepairKitItem(new Item.Properties().durability(64)));
    public static final RegistryObject<Item> PACKAGING_WRENCH_ITEM = ITEMS.register("packaging_wrench",
            () -> new PackagingWrenchItem(new Item.Properties().durability(64)));

    // v9.0.0 Pilotable Multi-Weapon Strike Jet
    public static final RegistryObject<Item> STRIKE_JET_ITEM = ITEMS.register("strike_jet",
            () -> new StrikeJetItem(new Item.Properties().stacksTo(1)));

    // v10.0.0 Attack Helicopter & Mobile Anti-Drone AA Technical
    public static final RegistryObject<Item> ATTACK_HELICOPTER_ITEM = ITEMS.register("attack_helicopter",
            () -> new AttackHelicopterItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MOBILE_AA_ITEM = ITEMS.register("mobile_aa",
            () -> new MobileAAVehicleItem(new Item.Properties().stacksTo(1)));

    private static Item tooltipItem(int maxStack, String descKey, ChatFormatting color) {
        return new Item(new Item.Properties().stacksTo(maxStack)) {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable(descKey).withStyle(color));
            }
        };
    }

    private static Item model3dTooltipItem(int maxStack, String descKey, ChatFormatting color) {
        return new Item(new Item.Properties().stacksTo(maxStack)) {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable(descKey).withStyle(color));
            }

            @Override
            public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
                com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
            }
        };
    }

    // Command, Logistics & EW Blocks
    public static final RegistryObject<Block> COMMAND_CENTER_BLOCK = BLOCKS.register("command_center",
            () -> new CommandCenterBlock(BlockBehaviour.Properties.of()
                    .strength(5.0F, 20.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> COMMAND_CENTER_ITEM = ITEMS.register("command_center",
            () -> new BlockItem(COMMAND_CENTER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> MISSILE_DEPOT_BLOCK = BLOCKS.register("missile_depot",
            () -> new MissileDepotBlock(BlockBehaviour.Properties.of()
                    .strength(6.0F, 24.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> MISSILE_DEPOT_ITEM = ITEMS.register("missile_depot",
            () -> new BlockItem(MISSILE_DEPOT_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> EW_JAMMER_BLOCK = BLOCKS.register("ew_jammer",
            () -> new EwJammerBlock(BlockBehaviour.Properties.of()
                    .strength(4.5F, 14.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> EW_JAMMER_ITEM = ITEMS.register("ew_jammer",
            () -> new BlockItem(EW_JAMMER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> FPV_REPEATER_BLOCK = BLOCKS.register("fpv_repeater",
            () -> new FpvRepeaterBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 10.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> FPV_REPEATER_ITEM = ITEMS.register("fpv_repeater",
            () -> new BlockItem(FPV_REPEATER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> SIGINT_STATION_BLOCK = BLOCKS.register("sigint_station",
            () -> new SigintStationBlock(BlockBehaviour.Properties.of()
                    .strength(4.5F, 14.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> SIGINT_STATION_ITEM = ITEMS.register("sigint_station",
            () -> new BlockItem(SIGINT_STATION_BLOCK.get(), new Item.Properties()));

    // Air Defense Block & BlockItem
    public static final RegistryObject<Block> AIR_DEFENSE_TURRET_BLOCK = BLOCKS.register("air_defense_turret",
            () -> new AirDefenseTurretBlock(BlockBehaviour.Properties.of()
                    .strength(4.5f, 12.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> AIR_DEFENSE_TURRET_ITEM = ITEMS.register("air_defense_turret",
            () -> new BlockItem(AIR_DEFENSE_TURRET_BLOCK.get(), new Item.Properties()));

    // Cruise Launcher Block & BlockItem
    public static final RegistryObject<Block> CRUISE_LAUNCHER_BLOCK = BLOCKS.register("cruise_launcher",
            () -> new CruiseMissileLauncherBlock(BlockBehaviour.Properties.of()
                    .strength(5.0f, 15.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> CRUISE_LAUNCHER_ITEM = ITEMS.register("cruise_launcher",
            () -> new BlockItem(CRUISE_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // Ballistic Launcher Block & BlockItem
    public static final RegistryObject<Block> BALLISTIC_LAUNCHER_BLOCK = BLOCKS.register("ballistic_launcher",
            () -> new BallisticMissileLauncherBlock(BlockBehaviour.Properties.of()
                    .strength(6.0f, 20.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> BALLISTIC_LAUNCHER_ITEM = ITEMS.register("ballistic_launcher",
            () -> new BlockItem(BALLISTIC_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // M142 HIMARS MLRS Launcher Block & BlockItem
    public static final RegistryObject<Block> HIMARS_LAUNCHER_BLOCK = BLOCKS.register("himars_launcher",
            () -> new HimarsLauncherBlock(BlockBehaviour.Properties.of()
                    .strength(5.5f, 18.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> HIMARS_LAUNCHER_ITEM = ITEMS.register("himars_launcher",
            () -> new BlockItem(HIMARS_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // Shahed Launcher Block & BlockItem
    public static final RegistryObject<Block> SHAHED_LAUNCHER_BLOCK = BLOCKS.register("shahed_launcher",
            () -> new ShahedLauncherBlock(BlockBehaviour.Properties.of()
                    .strength(4.0f, 10.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> SHAHED_LAUNCHER_ITEM = ITEMS.register("shahed_launcher",
            () -> new BlockItem(SHAHED_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // Tactical UAV Pneumatic Catapult Launcher Block & BlockItem
    public static final RegistryObject<Block> TACTICAL_UAV_LAUNCHER_BLOCK = BLOCKS.register("tactical_uav_launcher",
            () -> new TacticalUavLauncherBlock(BlockBehaviour.Properties.of()
                    .strength(3.8f, 9.5f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
    public static final RegistryObject<Item> TACTICAL_UAV_LAUNCHER_ITEM = ITEMS.register("tactical_uav_launcher",
            () -> new BlockItem(TACTICAL_UAV_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // v6.0.0 Layered Air Defense, Radar, Artillery & Fortification Blocks
    public static final RegistryObject<Block> RADAR_STATION_BLOCK = BLOCKS.register("radar_station",
            () -> new RadarStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(5.0F, 18.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> RADAR_STATION_ITEM = ITEMS.register("radar_station",
            () -> new BlockItem(RADAR_STATION_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> FLAK_TURRET_BLOCK = BLOCKS.register("flak_turret",
            () -> new FlakTurretBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(5.0F, 16.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> FLAK_TURRET_ITEM = ITEMS.register("flak_turret",
            () -> new BlockItem(FLAK_TURRET_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> HOWITZER_BLOCK = BLOCKS.register("howitzer",
            () -> new HowitzerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(5.5F, 18.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> HOWITZER_ITEM = ITEMS.register("howitzer",
            () -> new BlockItem(HOWITZER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> AIR_RAID_SIREN_BLOCK = BLOCKS.register("air_raid_siren",
            () -> new AirRaidSirenBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 12.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> AIR_RAID_SIREN_ITEM = ITEMS.register("air_raid_siren",
            () -> new BlockItem(AIR_RAID_SIREN_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> ANTI_DRONE_NET_BLOCK = BLOCKS.register("anti_drone_net",
            () -> new AntiDroneNetBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.8F, 6.0F).sound(SoundType.CHAIN).noOcclusion()));
    public static final RegistryObject<Item> ANTI_DRONE_NET_ITEM = ITEMS.register("anti_drone_net",
            () -> new BlockItem(ANTI_DRONE_NET_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> REINFORCED_CONCRETE_BLOCK = BLOCKS.register("reinforced_concrete",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(18.0F, 48.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final RegistryObject<Item> REINFORCED_CONCRETE_ITEM = ITEMS.register("reinforced_concrete",
            () -> new BlockItem(REINFORCED_CONCRETE_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> DAMAGED_REINFORCED_CONCRETE_BLOCK = BLOCKS.register("damaged_reinforced_concrete",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(8.0F, 18.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final RegistryObject<Item> DAMAGED_REINFORCED_CONCRETE_ITEM = ITEMS.register("damaged_reinforced_concrete",
            () -> new BlockItem(DAMAGED_REINFORCED_CONCRETE_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> BUNKER_DOOR_BLOCK = BLOCKS.register("bunker_door",
            () -> new BunkerDoorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(14.0F, 42.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> BUNKER_DOOR_ITEM = ITEMS.register("bunker_door",
            () -> new BlockItem(BUNKER_DOOR_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> LANDMINE_BLOCK = BLOCKS.register("landmine",
            () -> new LandmineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN).strength(0.6F, 1.5F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> LANDMINE_ITEM = ITEMS.register("landmine",
            () -> new BlockItem(LANDMINE_BLOCK.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Block> ACOUSTIC_SENSOR_BLOCK = BLOCKS.register("acoustic_sensor",
            () -> new AcousticSensorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 10.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> ACOUSTIC_SENSOR_ITEM = ITEMS.register("acoustic_sensor",
            () -> new BlockItem(ACOUSTIC_SENSOR_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> RF_DECOY_BLOCK = BLOCKS.register("rf_decoy",
            () -> new RfDecoyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 12.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> RF_DECOY_ITEM = ITEMS.register("rf_decoy",
            () -> new BlockItem(RF_DECOY_BLOCK.get(), new Item.Properties()));

    // Real-World Layered Air Defense Systems (Patriot PAC-3, IRIS-T SLM, Phalanx CIWS, NASAMS-3)
    public static final RegistryObject<Block> PATRIOT_LAUNCHER_BLOCK = BLOCKS.register("patriot_launcher",
            () -> new com.example.modern_warfare_core.block.AirDefenseSystemBlock(
                    com.example.modern_warfare_core.block.AirDefenseSystemType.PATRIOT,
                    BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(6.0F, 22.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> PATRIOT_LAUNCHER_ITEM = ITEMS.register("patriot_launcher",
            () -> new BlockItem(PATRIOT_LAUNCHER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> IRIS_T_LAUNCHER_BLOCK = BLOCKS.register("iris_t_launcher",
            () -> new com.example.modern_warfare_core.block.AirDefenseSystemBlock(
                    com.example.modern_warfare_core.block.AirDefenseSystemType.IRIS_T,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(5.5F, 20.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> IRIS_T_LAUNCHER_ITEM = ITEMS.register("iris_t_launcher",
            () -> new BlockItem(IRIS_T_LAUNCHER_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> PHALANX_CIWS_BLOCK = BLOCKS.register("phalanx_ciws",
            () -> new com.example.modern_warfare_core.block.AirDefenseSystemBlock(
                    com.example.modern_warfare_core.block.AirDefenseSystemType.PHALANX,
                    BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(5.0F, 18.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> PHALANX_CIWS_ITEM = ITEMS.register("phalanx_ciws",
            () -> new BlockItem(PHALANX_CIWS_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> NASAMS_LAUNCHER_BLOCK = BLOCKS.register("nasams_launcher",
            () -> new com.example.modern_warfare_core.block.AirDefenseSystemBlock(
                    com.example.modern_warfare_core.block.AirDefenseSystemType.NASAMS,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(5.2F, 19.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> NASAMS_LAUNCHER_ITEM = ITEMS.register("nasams_launcher",
            () -> new BlockItem(NASAMS_LAUNCHER_BLOCK.get(), new Item.Properties()));

    // v10.0.0 Laser CIWS (Iron Beam) & Airfield/Helipad Service Pad
    public static final RegistryObject<Block> LASER_CIWS_BLOCK = BLOCKS.register("laser_ciws",
            () -> new com.example.modern_warfare_core.block.LaserCiwsBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(5.0F, 18.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> LASER_CIWS_ITEM = ITEMS.register("laser_ciws",
            () -> new BlockItem(LASER_CIWS_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> AIRFIELD_PAD_BLOCK = BLOCKS.register("airfield_pad",
            () -> new com.example.modern_warfare_core.block.AirfieldPadBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(4.0F, 16.0F)
                            .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final RegistryObject<Item> AIRFIELD_PAD_ITEM = ITEMS.register("airfield_pad",
            () -> new BlockItem(AIRFIELD_PAD_BLOCK.get(), new Item.Properties()));

    // Block Entities
    public static final RegistryObject<BlockEntityType<AirDefenseTurretBlockEntity>> AIR_DEFENSE_TURRET_BE =
            BLOCK_ENTITIES.register("air_defense_turret", () ->
                    BlockEntityType.Builder.of(AirDefenseTurretBlockEntity::new, AIR_DEFENSE_TURRET_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<CruiseMissileLauncherBlockEntity>> CRUISE_LAUNCHER_BE =
            BLOCK_ENTITIES.register("cruise_launcher", () ->
                    BlockEntityType.Builder.of(CruiseMissileLauncherBlockEntity::new, CRUISE_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<BallisticMissileLauncherBlockEntity>> BALLISTIC_LAUNCHER_BE =
            BLOCK_ENTITIES.register("ballistic_launcher", () ->
                    BlockEntityType.Builder.of(BallisticMissileLauncherBlockEntity::new, BALLISTIC_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<HimarsLauncherBlockEntity>> HIMARS_LAUNCHER_BE =
            BLOCK_ENTITIES.register("himars_launcher", () ->
                    BlockEntityType.Builder.of(HimarsLauncherBlockEntity::new, HIMARS_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<ShahedLauncherBlockEntity>> SHAHED_LAUNCHER_BE =
            BLOCK_ENTITIES.register("shahed_launcher", () ->
                    BlockEntityType.Builder.of(ShahedLauncherBlockEntity::new, SHAHED_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<TacticalUavLauncherBlockEntity>> TACTICAL_UAV_LAUNCHER_BE =
            BLOCK_ENTITIES.register("tactical_uav_launcher", () ->
                    BlockEntityType.Builder.of(TacticalUavLauncherBlockEntity::new, TACTICAL_UAV_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<MissileDepotBlockEntity>> MISSILE_DEPOT_BE =
            BLOCK_ENTITIES.register("missile_depot", () ->
                    BlockEntityType.Builder.of(MissileDepotBlockEntity::new, MISSILE_DEPOT_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<EwJammerBlockEntity>> EW_JAMMER_BE =
            BLOCK_ENTITIES.register("ew_jammer", () ->
                    BlockEntityType.Builder.of(EwJammerBlockEntity::new, EW_JAMMER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<FpvRepeaterBlockEntity>> FPV_REPEATER_BE =
            BLOCK_ENTITIES.register("fpv_repeater", () ->
                    BlockEntityType.Builder.of(FpvRepeaterBlockEntity::new, FPV_REPEATER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<SigintStationBlockEntity>> SIGINT_STATION_BE =
            BLOCK_ENTITIES.register("sigint_station", () ->
                    BlockEntityType.Builder.of(SigintStationBlockEntity::new, SIGINT_STATION_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<RadarStationBlockEntity>> RADAR_STATION_BE =
            BLOCK_ENTITIES.register("radar_station", () ->
                    BlockEntityType.Builder.of(RadarStationBlockEntity::new, RADAR_STATION_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<FlakTurretBlockEntity>> FLAK_TURRET_BE =
            BLOCK_ENTITIES.register("flak_turret", () ->
                    BlockEntityType.Builder.of(FlakTurretBlockEntity::new, FLAK_TURRET_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<HowitzerBlockEntity>> HOWITZER_BE =
            BLOCK_ENTITIES.register("howitzer", () ->
                    BlockEntityType.Builder.of(HowitzerBlockEntity::new, HOWITZER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<AirRaidSirenBlockEntity>> AIR_RAID_SIREN_BE =
            BLOCK_ENTITIES.register("air_raid_siren", () ->
                    BlockEntityType.Builder.of(AirRaidSirenBlockEntity::new, AIR_RAID_SIREN_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<LandmineBlockEntity>> LANDMINE_BE =
            BLOCK_ENTITIES.register("landmine", () ->
                    BlockEntityType.Builder.of(LandmineBlockEntity::new, LANDMINE_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<AcousticSensorBlockEntity>> ACOUSTIC_SENSOR_BE =
            BLOCK_ENTITIES.register("acoustic_sensor", () ->
                    BlockEntityType.Builder.of(AcousticSensorBlockEntity::new, ACOUSTIC_SENSOR_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<RfDecoyBlockEntity>> RF_DECOY_BE =
            BLOCK_ENTITIES.register("rf_decoy", () ->
                    BlockEntityType.Builder.of(RfDecoyBlockEntity::new, RF_DECOY_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity>> PATRIOT_LAUNCHER_BE =
            BLOCK_ENTITIES.register("patriot_launcher", () ->
                    BlockEntityType.Builder.of(
                            (pos, state) -> new com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity(
                                    com.example.modern_warfare_core.block.AirDefenseSystemType.PATRIOT, pos, state),
                            PATRIOT_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.LaserCiwsBlockEntity>> LASER_CIWS_BE =
            BLOCK_ENTITIES.register("laser_ciws", () ->
                    BlockEntityType.Builder.of(
                            com.example.modern_warfare_core.block.LaserCiwsBlockEntity::new,
                            LASER_CIWS_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.AirfieldPadBlockEntity>> AIRFIELD_PAD_BE =
            BLOCK_ENTITIES.register("airfield_pad", () ->
                    BlockEntityType.Builder.of(
                            com.example.modern_warfare_core.block.AirfieldPadBlockEntity::new,
                            AIRFIELD_PAD_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity>> IRIS_T_LAUNCHER_BE =
            BLOCK_ENTITIES.register("iris_t_launcher", () ->
                    BlockEntityType.Builder.of(
                            (pos, state) -> new com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity(
                                    com.example.modern_warfare_core.block.AirDefenseSystemType.IRIS_T, pos, state),
                            IRIS_T_LAUNCHER_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity>> PHALANX_CIWS_BE =
            BLOCK_ENTITIES.register("phalanx_ciws", () ->
                    BlockEntityType.Builder.of(
                            (pos, state) -> new com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity(
                                    com.example.modern_warfare_core.block.AirDefenseSystemType.PHALANX, pos, state),
                            PHALANX_CIWS_BLOCK.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity>> NASAMS_LAUNCHER_BE =
            BLOCK_ENTITIES.register("nasams_launcher", () ->
                    BlockEntityType.Builder.of(
                            (pos, state) -> new com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity(
                                    com.example.modern_warfare_core.block.AirDefenseSystemType.NASAMS, pos, state),
                            NASAMS_LAUNCHER_BLOCK.get()).build(null));

    // Menus
    public static final RegistryObject<MenuType<MissileDepotMenu>> MISSILE_DEPOT_MENU =
            MENUS.register("missile_depot", () -> IForgeMenuType.create(MissileDepotMenu::new));

    // Entities
    public static final RegistryObject<EntityType<FpvDroneEntity>> FPV_DRONE_ENTITY = ENTITIES.register("fpv_drone", () ->
            EntityType.Builder.<FpvDroneEntity>of(FpvDroneEntity::new, MobCategory.MISC)
                    .sized(0.75F, 0.4F)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build("fpv_drone"));

    public static final RegistryObject<EntityType<GuidedMissileEntity>> GUIDED_MISSILE_ENTITY = ENTITIES.register("guided_missile", () ->
            EntityType.Builder.<GuidedMissileEntity>of(GuidedMissileEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("guided_missile"));

    public static final RegistryObject<EntityType<InterceptorProjectileEntity>> INTERCEPTOR_ENTITY = ENTITIES.register("interceptor_projectile", () ->
            EntityType.Builder.<InterceptorProjectileEntity>of(InterceptorProjectileEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("interceptor_projectile"));

    public static final RegistryObject<EntityType<CruiseMissileEntity>> CRUISE_MISSILE_ENTITY = ENTITIES.register("cruise_missile", () ->
            EntityType.Builder.<CruiseMissileEntity>of(CruiseMissileEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.4F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("cruise_missile"));

    public static final RegistryObject<EntityType<BallisticMissileEntity>> BALLISTIC_MISSILE_ENTITY = ENTITIES.register("ballistic_missile", () ->
            EntityType.Builder.<BallisticMissileEntity>of(BallisticMissileEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.5F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("ballistic_missile"));

    public static final RegistryObject<EntityType<ShahedDroneEntity>> SHAHED_ENTITY = ENTITIES.register("shahed_drone", () ->
            EntityType.Builder.<ShahedDroneEntity>of(ShahedDroneEntity::new, MobCategory.MISC)
                    .sized(1.2F, 0.5F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("shahed_drone"));

    public static final RegistryObject<EntityType<LancetDroneEntity>> LANCET_ENTITY = ENTITIES.register("lancet_drone", () ->
            EntityType.Builder.<LancetDroneEntity>of(LancetDroneEntity::new, MobCategory.MISC)
                    .sized(0.85F, 0.55F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("lancet_drone"));

    public static final RegistryObject<EntityType<GlideBombEntity>> GLIDE_BOMB_ENTITY = ENTITIES.register("glide_bomb", () ->
            EntityType.Builder.<GlideBombEntity>of(GlideBombEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.55F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("glide_bomb"));

    public static final RegistryObject<EntityType<HypersonicMissileEntity>> HYPERSONIC_MISSILE_ENTITY = ENTITIES.register("hypersonic_missile", () ->
            EntityType.Builder.<HypersonicMissileEntity>of(HypersonicMissileEntity::new, MobCategory.MISC)
                    .sized(0.8F, 0.65F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("hypersonic_missile"));

    public static final RegistryObject<EntityType<JetShahedDroneEntity>> JET_SHAHED_ENTITY = ENTITIES.register("jet_shahed_drone", () ->
            EntityType.Builder.<JetShahedDroneEntity>of(JetShahedDroneEntity::new, MobCategory.MISC)
                    .sized(1.2F, 0.45F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("jet_shahed_drone"));

    public static final RegistryObject<EntityType<BoberDroneEntity>> BOBER_ENTITY = ENTITIES.register("bober_drone", () ->
            EntityType.Builder.<BoberDroneEntity>of(BoberDroneEntity::new, MobCategory.MISC)
                    .sized(1.1F, 0.4F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("bober_drone"));

    public static final RegistryObject<EntityType<GerberaDroneEntity>> GERBERA_ENTITY = ENTITIES.register("gerbera_drone", () ->
            EntityType.Builder.<GerberaDroneEntity>of(GerberaDroneEntity::new, MobCategory.MISC)
                    .sized(0.95F, 0.35F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("gerbera_drone"));

    public static final RegistryObject<EntityType<LyutyiDroneEntity>> LYUTYI_ENTITY = ENTITIES.register("lyutyi_drone", () ->
            EntityType.Builder.<LyutyiDroneEntity>of(LyutyiDroneEntity::new, MobCategory.MISC)
                    .sized(1.35F, 0.5F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("lyutyi_drone"));

    public static final RegistryObject<EntityType<Shahed131DroneEntity>> SHAHED_131_ENTITY = ENTITIES.register("shahed_131_drone", () ->
            EntityType.Builder.<Shahed131DroneEntity>of(Shahed131DroneEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.4F)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("shahed_131_drone"));

    public static final RegistryObject<EntityType<HaropDroneEntity>> HAROP_ENTITY = ENTITIES.register("harop_drone", () ->
            EntityType.Builder.<HaropDroneEntity>of(HaropDroneEntity::new, MobCategory.MISC)
                    .sized(1.15F, 0.45F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("harop_drone"));

    public static final RegistryObject<EntityType<ReconDroneEntity>> RECON_DRONE_ENTITY = ENTITIES.register("recon_drone", () ->
            EntityType.Builder.<ReconDroneEntity>of(ReconDroneEntity::new, MobCategory.MISC)
                    .sized(1.3F, 0.35F)
                    .clientTrackingRange(36)
                    .updateInterval(1)
                    .build("recon_drone"));

    public static final RegistryObject<EntityType<ThermalSmokeCloudEntity>> THERMAL_SMOKE_CLOUD_ENTITY = ENTITIES.register("thermal_smoke_cloud", () ->
            EntityType.Builder.<ThermalSmokeCloudEntity>of(ThermalSmokeCloudEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .fireImmune()
                    .clientTrackingRange(20)
                    .updateInterval(10)
                    .build("thermal_smoke_cloud"));

    public static final RegistryObject<EntityType<ClusterBombletEntity>> CLUSTER_BOMBLET_ENTITY = ENTITIES.register("cluster_bomblet", () ->
            EntityType.Builder.<ClusterBombletEntity>of(ClusterBombletEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build("cluster_bomblet"));

    // v5.0.0 Real-World Strategic Missile & Combat Drone Entities
    public static final RegistryObject<EntityType<NeptuneMissileEntity>> NEPTUNE_MISSILE_ENTITY = ENTITIES.register("neptune_missile", () ->
            EntityType.Builder.<NeptuneMissileEntity>of(NeptuneMissileEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.5F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("neptune_missile"));

    public static final RegistryObject<EntityType<TaurusMissileEntity>> TAURUS_MISSILE_ENTITY = ENTITIES.register("taurus_missile", () ->
            EntityType.Builder.<TaurusMissileEntity>of(TaurusMissileEntity::new, MobCategory.MISC)
                    .sized(0.75F, 0.55F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("taurus_missile"));

    public static final RegistryObject<EntityType<TomahawkMissileEntity>> TOMAHAWK_MISSILE_ENTITY = ENTITIES.register("tomahawk_missile", () ->
            EntityType.Builder.<TomahawkMissileEntity>of(TomahawkMissileEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.5F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("tomahawk_missile"));

    public static final RegistryObject<EntityType<PalianytsiaMissileEntity>> PALIANYTSIA_MISSILE_ENTITY = ENTITIES.register("palianytsia_missile", () ->
            EntityType.Builder.<PalianytsiaMissileEntity>of(PalianytsiaMissileEntity::new, MobCategory.MISC)
                    .sized(0.65F, 0.45F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("palianytsia_missile"));

    public static final RegistryObject<EntityType<TrembitaMissileEntity>> TREMBITA_MISSILE_ENTITY = ENTITIES.register("trembita_missile", () ->
            EntityType.Builder.<TrembitaMissileEntity>of(TrembitaMissileEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.45F)
                    .clientTrackingRange(18)
                    .updateInterval(1)
                    .build("trembita_missile"));

    public static final RegistryObject<EntityType<IskanderMissileEntity>> ISKANDER_MISSILE_ENTITY = ENTITIES.register("iskander_missile", () ->
            EntityType.Builder.<IskanderMissileEntity>of(IskanderMissileEntity::new, MobCategory.MISC)
                    .sized(0.9F, 1.65F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("iskander_missile"));

    public static final RegistryObject<EntityType<GmlrsMissileEntity>> GMLRS_MISSILE_ENTITY = ENTITIES.register("gmlrs_missile", () ->
            EntityType.Builder.<GmlrsMissileEntity>of(GmlrsMissileEntity::new, MobCategory.MISC)
                    .sized(0.55F, 1.15F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .build("gmlrs_missile"));

    public static final RegistryObject<EntityType<PrsmMissileEntity>> PRSM_MISSILE_ENTITY = ENTITIES.register("prsm_missile", () ->
            EntityType.Builder.<PrsmMissileEntity>of(PrsmMissileEntity::new, MobCategory.MISC)
                    .sized(0.68F, 1.45F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("prsm_missile"));

    public static final RegistryObject<EntityType<SapsanMissileEntity>> SAPSAN_MISSILE_ENTITY = ENTITIES.register("sapsan_missile", () ->
            EntityType.Builder.<SapsanMissileEntity>of(SapsanMissileEntity::new, MobCategory.MISC)
                    .sized(0.92F, 1.7F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("sapsan_missile"));

    public static final RegistryObject<EntityType<SwitchbladeDroneEntity>> SWITCHBLADE_DRONE_ENTITY = ENTITIES.register("switchblade_drone", () ->
            EntityType.Builder.<SwitchbladeDroneEntity>of(SwitchbladeDroneEntity::new, MobCategory.MISC)
                    .sized(0.8F, 0.35F)
                    .clientTrackingRange(18)
                    .updateInterval(1)
                    .build("switchblade_drone"));

    public static final RegistryObject<EntityType<BayraktarDroneEntity>> BAYRAKTAR_DRONE_ENTITY = ENTITIES.register("bayraktar_drone", () ->
            EntityType.Builder.<BayraktarDroneEntity>of(BayraktarDroneEntity::new, MobCategory.MISC)
                    .sized(1.65F, 0.55F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("bayraktar_drone"));

    // v6.0.0 Entities
    public static final RegistryObject<EntityType<FlakTracerEntity>> FLAK_TRACER_ENTITY = ENTITIES.register("flak_tracer", () ->
            EntityType.Builder.<FlakTracerEntity>of(FlakTracerEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("flak_tracer"));

    public static final RegistryObject<EntityType<ManpadsMissileEntity>> MANPADS_MISSILE_ENTITY = ENTITIES.register("manpads_missile", () ->
            EntityType.Builder.<ManpadsMissileEntity>of(ManpadsMissileEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("manpads_missile"));

    public static final RegistryObject<EntityType<HarmMissileEntity>> HARM_MISSILE_ENTITY = ENTITIES.register("harm_missile", () ->
            EntityType.Builder.<HarmMissileEntity>of(HarmMissileEntity::new, MobCategory.MISC)
                    .sized(0.65F, 0.45F)
                    .clientTrackingRange(28)
                    .updateInterval(1)
                    .build("harm_missile"));

    public static final RegistryObject<EntityType<VampireBomberEntity>> VAMPIRE_BOMBER_ENTITY = ENTITIES.register("vampire_bomber", () ->
            EntityType.Builder.<VampireBomberEntity>of(VampireBomberEntity::new, MobCategory.MISC)
                    .sized(1.35F, 0.55F)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build("vampire_bomber"));

    public static final RegistryObject<EntityType<SeaDroneEntity>> SEA_DRONE_ENTITY = ENTITIES.register("sea_drone", () ->
            EntityType.Builder.<SeaDroneEntity>of(SeaDroneEntity::new, MobCategory.MISC)
                    .sized(1.45F, 0.6F)
                    .clientTrackingRange(40)
                    .updateInterval(1)
                    .build("sea_drone"));

    public static final RegistryObject<EntityType<UgvRobotEntity>> UGV_ROBOT_ENTITY = ENTITIES.register("ugv_robot", () ->
            EntityType.Builder.<UgvRobotEntity>of(UgvRobotEntity::new, MobCategory.MISC)
                    .sized(1.15F, 0.65F)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build("ugv_robot"));

    public static final RegistryObject<EntityType<ArtilleryShellEntity>> ARTILLERY_SHELL_ENTITY = ENTITIES.register("artillery_shell", () ->
            EntityType.Builder.<ArtilleryShellEntity>of(ArtilleryShellEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(28)
                    .updateInterval(1)
                    .build("artillery_shell"));

    // v7.0.0 Entities
    public static final RegistryObject<EntityType<FlareCountermeasureEntity>> FLARE_COUNTERMEASURE_ENTITY = ENTITIES.register("flare_countermeasure", () ->
            EntityType.Builder.<FlareCountermeasureEntity>of(FlareCountermeasureEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("flare_countermeasure"));

    public static final RegistryObject<EntityType<RelayDroneEntity>> RELAY_DRONE_ENTITY = ENTITIES.register("relay_drone", () ->
            EntityType.Builder.<RelayDroneEntity>of(RelayDroneEntity::new, MobCategory.MISC)
                    .sized(1.0F, 0.45F)
                    .clientTrackingRange(32)
                    .updateInterval(2)
                    .build("relay_drone"));

    public static final RegistryObject<EntityType<ChaffCountermeasureEntity>> CHAFF_COUNTERMEASURE_ENTITY = ENTITIES.register("chaff_countermeasure", () ->
            EntityType.Builder.<ChaffCountermeasureEntity>of(ChaffCountermeasureEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.45F)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .build("chaff_countermeasure"));

    // v9.0.0 Pilotable Multi-Weapon Strike Jet
    public static final RegistryObject<EntityType<StrikeJetEntity>> STRIKE_JET_ENTITY = ENTITIES.register("strike_jet", () ->
            EntityType.Builder.<StrikeJetEntity>of(StrikeJetEntity::new, MobCategory.MISC)
                    .sized(3.2F, 1.4F)
                    .clientTrackingRange(48)
                    .updateInterval(1)
                    .build("strike_jet"));

    // v10.0.0 Pilotable Attack Helicopter & Mobile AA Technical
    public static final RegistryObject<EntityType<AttackHelicopterEntity>> ATTACK_HELICOPTER_ENTITY = ENTITIES.register("attack_helicopter", () ->
            EntityType.Builder.<AttackHelicopterEntity>of(AttackHelicopterEntity::new, MobCategory.MISC)
                    .sized(3.0F, 1.8F)
                    .clientTrackingRange(48)
                    .updateInterval(1)
                    .build("attack_helicopter"));

    public static final RegistryObject<EntityType<MobileAAVehicleEntity>> MOBILE_AA_ENTITY = ENTITIES.register("mobile_aa", () ->
            EntityType.Builder.<MobileAAVehicleEntity>of(MobileAAVehicleEntity::new, MobCategory.MISC)
                    .sized(2.0F, 1.85F)
                    .clientTrackingRange(40)
                    .updateInterval(1)
                    .build("mobile_aa"));

    // Creative Mode Tab
    public static final RegistryObject<CreativeModeTab> MODERN_WARFARE_TAB = CREATIVE_MODE_TABS.register("modern_warfare_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> MISSILE_LAUNCHER_ITEM.get().getDefaultInstance())
                    .title(Component.translatable("creativetab.modern_warfare_tab"))
                    .displayItems((parameters, output) -> {
                        output.accept(FPV_DRONE_ITEM.get());
                        output.accept(FIBER_FPV_DRONE_ITEM.get());
                        output.accept(DRONE_CONTROLLER_ITEM.get());
                        output.accept(DRONE_DETECTOR_ITEM.get());
                        output.accept(MISSILE_LAUNCHER_ITEM.get());
                        output.accept(ATGM_MISSILE_ITEM.get());
                        output.accept(AIR_DEFENSE_TURRET_ITEM.get());
                        output.accept(TARGET_DESIGNATOR_ITEM.get());
                        output.accept(CRUISE_MISSILE_ITEM.get());
                        output.accept(NEPTUNE_MISSILE_ITEM.get());
                        output.accept(TAURUS_MISSILE_ITEM.get());
                        output.accept(TOMAHAWK_MISSILE_ITEM.get());
                        output.accept(PALIANYTSIA_MISSILE_ITEM.get());
                        output.accept(TREMBITA_MISSILE_ITEM.get());
                        output.accept(CRUISE_LAUNCHER_ITEM.get());
                        output.accept(BALLISTIC_MISSILE_ITEM.get());
                        output.accept(HYPERSONIC_MISSILE_ITEM.get());
                        output.accept(ISKANDER_MISSILE_ITEM.get());
                        output.accept(GMLRS_MISSILE_ITEM.get());
                        output.accept(PRSM_MISSILE_ITEM.get());
                        output.accept(SAPSAN_MISSILE_ITEM.get());
                        output.accept(BALLISTIC_LAUNCHER_ITEM.get());
                        output.accept(HIMARS_LAUNCHER_ITEM.get());
                        output.accept(SHAHED_ITEM.get());
                        output.accept(SHAHED_131_ITEM.get());
                        output.accept(JET_SHAHED_ITEM.get());
                        output.accept(BOBER_ITEM.get());
                        output.accept(LYUTYI_ITEM.get());
                        output.accept(HAROP_ITEM.get());
                        output.accept(GERBERA_ITEM.get());
                        output.accept(LANCET_ITEM.get());
                        output.accept(SWITCHBLADE_DRONE_ITEM.get());
                        output.accept(BAYRAKTAR_DRONE_ITEM.get());
                        output.accept(RECON_DRONE_ITEM.get());
                        output.accept(SHAHED_LAUNCHER_ITEM.get());
                        output.accept(TACTICAL_UAV_LAUNCHER_ITEM.get());
                        output.accept(GLIDE_BOMB_ITEM.get());
                        output.accept(AIRSTRIKE_MARKER_ITEM.get());
                        output.accept(HIGH_EXPLOSIVE_WARHEAD.get());
                        output.accept(FRAGMENTATION_WARHEAD.get());
                        output.accept(SHAPED_CHARGE_WARHEAD.get());
                        output.accept(THERMOBARIC_WARHEAD.get());
                        output.accept(CLUSTER_WARHEAD.get());
                        output.accept(SMOKE_SCREEN_WARHEAD.get());
                        output.accept(COMMAND_CENTER_ITEM.get());
                        output.accept(MISSILE_DEPOT_ITEM.get());
                        output.accept(EW_JAMMER_ITEM.get());
                        output.accept(FPV_REPEATER_ITEM.get());
                        output.accept(SIGINT_STATION_ITEM.get());
                        // v6.0.0 additions
                        output.accept(INTERCEPTOR_FPV_ITEM.get());
                        output.accept(VAMPIRE_BOMBER_ITEM.get());
                        output.accept(SEA_DRONE_ITEM.get());
                        output.accept(UGV_ROBOT_ITEM.get());
                        output.accept(HARM_MISSILE_ITEM.get());
                        output.accept(MANPADS_LAUNCHER_ITEM.get());
                        output.accept(MANPADS_MISSILE_ITEM.get());
                        output.accept(EW_RIFLE_ITEM.get());
                        output.accept(TACTICAL_HELMET_ITEM.get());
                        output.accept(RADAR_STATION_ITEM.get());
                        output.accept(FLAK_TURRET_ITEM.get());
                        output.accept(FLAK_AMMO_BOX_ITEM.get());
                        output.accept(HOWITZER_ITEM.get());
                        output.accept(ARTILLERY_SHELL_ITEM.get());
                        output.accept(MINE_ARTILLERY_SHELL_ITEM.get());
                        output.accept(LANDMINE_ITEM.get());
                        output.accept(AIR_RAID_SIREN_ITEM.get());
                        output.accept(ANTI_DRONE_NET_ITEM.get());
                        output.accept(REINFORCED_CONCRETE_ITEM.get());
                        output.accept(DAMAGED_REINFORCED_CONCRETE_ITEM.get());
                        output.accept(BUNKER_DOOR_ITEM.get());
                        // v7.0.0 additions
                        output.accept(ACOUSTIC_SENSOR_ITEM.get());
                        output.accept(RF_DECOY_ITEM.get());
                        output.accept(EW_BACKPACK_ITEM.get());
                        output.accept(RELAY_DRONE_ITEM.get());
                        output.accept(REPAIR_KIT_ITEM.get());
                        output.accept(PACKAGING_WRENCH_ITEM.get());
                        // Real-World Layered Air Defense Systems
                        output.accept(PATRIOT_LAUNCHER_ITEM.get());
                        output.accept(IRIS_T_LAUNCHER_ITEM.get());
                        output.accept(PHALANX_CIWS_ITEM.get());
                        output.accept(NASAMS_LAUNCHER_ITEM.get());
                        // v9.0.0 Multi-Weapon Strike Jet
                        output.accept(STRIKE_JET_ITEM.get());
                        // v10.0.0 Expansion
                        output.accept(ATTACK_HELICOPTER_ITEM.get());
                        output.accept(MOBILE_AA_ITEM.get());
                        output.accept(LASER_CIWS_ITEM.get());
                        output.accept(AIRFIELD_PAD_ITEM.get());
                    })
                    .build());

    public ModernWarfareCore() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON,
                com.example.modern_warfare_core.ModConfig.COMMON_SPEC);

        ITEMS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        ModSounds.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(this::onCommonSetup);

        NetworkHandler.register();
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() ->
                ForgeChunkManager.setForcedChunkLoadingCallback(MOD_ID, MissileChunkLoader::validateTickets));
    }

    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class CreativeTabSubscriber {
        @SubscribeEvent
        public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
            if (event.getTabKey() == CreativeModeTabs.COMBAT
                    || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES
                    || event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(FPV_DRONE_ITEM.get());
                event.accept(FIBER_FPV_DRONE_ITEM.get());
                event.accept(DRONE_CONTROLLER_ITEM.get());
                event.accept(DRONE_DETECTOR_ITEM.get());
                event.accept(MISSILE_LAUNCHER_ITEM.get());
                event.accept(ATGM_MISSILE_ITEM.get());
                event.accept(AIR_DEFENSE_TURRET_ITEM.get());
                event.accept(TARGET_DESIGNATOR_ITEM.get());
                event.accept(CRUISE_MISSILE_ITEM.get());
                event.accept(NEPTUNE_MISSILE_ITEM.get());
                event.accept(TAURUS_MISSILE_ITEM.get());
                event.accept(TOMAHAWK_MISSILE_ITEM.get());
                event.accept(PALIANYTSIA_MISSILE_ITEM.get());
                event.accept(TREMBITA_MISSILE_ITEM.get());
                event.accept(CRUISE_LAUNCHER_ITEM.get());
                event.accept(BALLISTIC_MISSILE_ITEM.get());
                event.accept(HYPERSONIC_MISSILE_ITEM.get());
                event.accept(ISKANDER_MISSILE_ITEM.get());
                event.accept(GMLRS_MISSILE_ITEM.get());
                event.accept(PRSM_MISSILE_ITEM.get());
                event.accept(SAPSAN_MISSILE_ITEM.get());
                event.accept(BALLISTIC_LAUNCHER_ITEM.get());
                event.accept(HIMARS_LAUNCHER_ITEM.get());
                event.accept(SHAHED_ITEM.get());
                event.accept(SHAHED_131_ITEM.get());
                event.accept(JET_SHAHED_ITEM.get());
                event.accept(BOBER_ITEM.get());
                event.accept(LYUTYI_ITEM.get());
                event.accept(HAROP_ITEM.get());
                event.accept(GERBERA_ITEM.get());
                event.accept(LANCET_ITEM.get());
                event.accept(SWITCHBLADE_DRONE_ITEM.get());
                event.accept(BAYRAKTAR_DRONE_ITEM.get());
                event.accept(RECON_DRONE_ITEM.get());
                event.accept(SHAHED_LAUNCHER_ITEM.get());
                event.accept(TACTICAL_UAV_LAUNCHER_ITEM.get());
                event.accept(GLIDE_BOMB_ITEM.get());
                event.accept(AIRSTRIKE_MARKER_ITEM.get());
                event.accept(HIGH_EXPLOSIVE_WARHEAD.get());
                event.accept(FRAGMENTATION_WARHEAD.get());
                event.accept(SHAPED_CHARGE_WARHEAD.get());
                event.accept(THERMOBARIC_WARHEAD.get());
                event.accept(CLUSTER_WARHEAD.get());
                event.accept(SMOKE_SCREEN_WARHEAD.get());
                event.accept(COMMAND_CENTER_ITEM.get());
                event.accept(MISSILE_DEPOT_ITEM.get());
                event.accept(EW_JAMMER_ITEM.get());
                event.accept(FPV_REPEATER_ITEM.get());
                event.accept(SIGINT_STATION_ITEM.get());
                event.accept(INTERCEPTOR_FPV_ITEM.get());
                event.accept(VAMPIRE_BOMBER_ITEM.get());
                event.accept(SEA_DRONE_ITEM.get());
                event.accept(UGV_ROBOT_ITEM.get());
                event.accept(HARM_MISSILE_ITEM.get());
                event.accept(MANPADS_LAUNCHER_ITEM.get());
                event.accept(MANPADS_MISSILE_ITEM.get());
                event.accept(EW_RIFLE_ITEM.get());
                event.accept(TACTICAL_HELMET_ITEM.get());
                event.accept(RADAR_STATION_ITEM.get());
                event.accept(FLAK_TURRET_ITEM.get());
                event.accept(FLAK_AMMO_BOX_ITEM.get());
                event.accept(HOWITZER_ITEM.get());
                event.accept(ARTILLERY_SHELL_ITEM.get());
                event.accept(MINE_ARTILLERY_SHELL_ITEM.get());
                event.accept(LANDMINE_ITEM.get());
                event.accept(AIR_RAID_SIREN_ITEM.get());
                event.accept(ANTI_DRONE_NET_ITEM.get());
                event.accept(REINFORCED_CONCRETE_ITEM.get());
                event.accept(BUNKER_DOOR_ITEM.get());
                event.accept(ACOUSTIC_SENSOR_ITEM.get());
                event.accept(RF_DECOY_ITEM.get());
                event.accept(EW_BACKPACK_ITEM.get());
                event.accept(RELAY_DRONE_ITEM.get());
                event.accept(REPAIR_KIT_ITEM.get());
                event.accept(PACKAGING_WRENCH_ITEM.get());
                event.accept(PATRIOT_LAUNCHER_ITEM.get());
                event.accept(IRIS_T_LAUNCHER_ITEM.get());
                event.accept(PHALANX_CIWS_ITEM.get());
                event.accept(NASAMS_LAUNCHER_ITEM.get());
                event.accept(STRIKE_JET_ITEM.get());
                event.accept(ATTACK_HELICOPTER_ITEM.get());
                event.accept(MOBILE_AA_ITEM.get());
                event.accept(LASER_CIWS_ITEM.get());
                event.accept(AIRFIELD_PAD_ITEM.get());
            }
        }
    }
}
