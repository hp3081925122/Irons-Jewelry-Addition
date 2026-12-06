package com.hp.irons_jewelry_addition.registry;

import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import com.hp.irons_jewelry_addition.config.CommonConfig;
import com.hp.irons_jewelry_addition.block.JewelryResettingStationBlock;
import com.hp.irons_jewelry_addition.block.JewelryResettingStationBlockEntity;
import com.hp.irons_jewelry_addition.block.JewelryResettingStationMenu;
import com.hp.irons_jewelry_addition.block.JewelrySalvageStationBlock;
import com.hp.irons_jewelry_addition.block.JewelrySalvageStationBlockEntity;
import com.hp.irons_jewelry_addition.block.JewelrySalvageStationMenu;
import com.hp.irons_jewelry_addition.item.JewelerPliersItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

// 统一注册本附属新增的方块、方块实体、物品、容器菜单、物品能力与专属创造模式物品栏。
public final class ModRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(IronsJewelryAddition.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IronsJewelryAddition.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(IronsJewelryAddition.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, IronsJewelryAddition.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IronsJewelryAddition.MOD_ID);

    // 饰品拆解台方块（属性对齐原版饰品台 SMITHING_TABLE，registerBlock 自动注入 setId）
    public static final DeferredBlock<JewelrySalvageStationBlock> JEWELRY_SALVAGE_STATION_BLOCK = BLOCKS.registerBlock(
            "jewelry_salvage_station",
            JewelrySalvageStationBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE)
    );

    // 饰品拆解台持久化方块实体
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JewelrySalvageStationBlockEntity>> JEWELRY_SALVAGE_STATION_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "jewelry_salvage_station",
            () -> new BlockEntityType<>(
                    JewelrySalvageStationBlockEntity::new,
                    JEWELRY_SALVAGE_STATION_BLOCK.get()
            )
    );

    // 饰品拆解台方块物品（registerSimpleBlockItem 自动注入 setId 与 useBlockDescriptionPrefix）
    public static final DeferredItem<BlockItem> JEWELRY_SALVAGE_STATION_ITEM = ITEMS.registerSimpleBlockItem(
            "jewelry_salvage_station",
            JEWELRY_SALVAGE_STATION_BLOCK
    );

    // 珠宝拆解钳工具物品（铁/钻石/下界合金三档，运行时均从 CommonConfig 读取耐久上限）
    public static final DeferredItem<JewelerPliersItem> JEWELER_PLIERS_ITEM = ITEMS.registerItem(
            "jeweler_pliers",
            props -> new JewelerPliersItem(props, CommonConfig.JEWELER_PLIERS_DURABILITY::get),
            properties -> properties.durability(64)
    );

    public static final DeferredItem<JewelerPliersItem> DIAMOND_JEWELER_PLIERS_ITEM = ITEMS.registerItem(
            "diamond_jeweler_pliers",
            props -> new JewelerPliersItem(props, CommonConfig.DIAMOND_JEWELER_PLIERS_DURABILITY::get),
            properties -> properties.durability(512)
    );

    public static final DeferredItem<JewelerPliersItem> NETHERITE_JEWELER_PLIERS_ITEM = ITEMS.registerItem(
            "netherite_jeweler_pliers",
            props -> new JewelerPliersItem(props, CommonConfig.NETHERITE_JEWELER_PLIERS_DURABILITY::get),
            properties -> properties.durability(1024).fireResistant()
    );

    // 饰品拆解台容器菜单类型（支持通过扩展缓冲区同步服务端配置）
    public static final DeferredHolder<MenuType<?>, MenuType<JewelrySalvageStationMenu>> JEWELRY_SALVAGE_STATION_MENU = MENUS.register(
            "jewelry_salvage_station",
            () -> IMenuTypeExtension.create(JewelrySalvageStationMenu::fromNetwork)
    );

    // 珠宝重镶台方块（属性对齐原版饰品台 SMITHING_TABLE，registerBlock 自动注入 setId）
    public static final DeferredBlock<JewelryResettingStationBlock> JEWELRY_RESETTING_STATION_BLOCK = BLOCKS.registerBlock(
            "jewelry_resetting_station",
            JewelryResettingStationBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE)
    );

    // 珠宝重镶台持久化方块实体
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JewelryResettingStationBlockEntity>> JEWELRY_RESETTING_STATION_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "jewelry_resetting_station",
            () -> new BlockEntityType<>(
                    JewelryResettingStationBlockEntity::new,
                    JEWELRY_RESETTING_STATION_BLOCK.get()
            )
    );

    // 珠宝重镶台方块物品
    public static final DeferredItem<BlockItem> JEWELRY_RESETTING_STATION_ITEM = ITEMS.registerSimpleBlockItem(
            "jewelry_resetting_station",
            JEWELRY_RESETTING_STATION_BLOCK
    );

    // 珠宝重镶台容器菜单类型
    public static final DeferredHolder<MenuType<?>, MenuType<JewelryResettingStationMenu>> JEWELRY_RESETTING_STATION_MENU = MENUS.register(
            "jewelry_resetting_station",
            () -> IMenuTypeExtension.create(JewelryResettingStationMenu::fromNetwork)
    );

    // 模组专属创造模式物品栏
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_CREATIVE_TAB = CREATIVE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.irons_jewelry_addition.main"))
                    .icon(() -> new ItemStack(JEWELRY_SALVAGE_STATION_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(JEWELRY_SALVAGE_STATION_ITEM.get());
                        output.accept(JEWELRY_RESETTING_STATION_ITEM.get());
                        output.accept(JEWELER_PLIERS_ITEM.get());
                        output.accept(DIAMOND_JEWELER_PLIERS_ITEM.get());
                        output.accept(NETHERITE_JEWELER_PLIERS_ITEM.get());
                    })
                    .build()
    );

    private ModRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ITEMS.register(modEventBus);
        MENUS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(ModRegistries::addCreativeTabContents);
        modEventBus.addListener(ModRegistries::registerCapabilities);
    }

    private static void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(JEWELRY_SALVAGE_STATION_ITEM.get());
            event.accept(JEWELRY_RESETTING_STATION_ITEM.get());
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(JEWELER_PLIERS_ITEM.get());
            event.accept(DIAMOND_JEWELER_PLIERS_ITEM.get());
            event.accept(NETHERITE_JEWELER_PLIERS_ITEM.get());
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // 注册 26.1.2 物品传输能力，使原版漏斗与第三方物流管道均能按面规则注入与抽出
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                JEWELRY_SALVAGE_STATION_BLOCK_ENTITY.get(),
                (blockEntity, side) -> side == null
                        ? VanillaContainerWrapper.of(blockEntity)
                        : new WorldlyContainerWrapper(blockEntity, side)
        );
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                JEWELRY_RESETTING_STATION_BLOCK_ENTITY.get(),
                (blockEntity, side) -> side == null
                        ? VanillaContainerWrapper.of(blockEntity)
                        : new WorldlyContainerWrapper(blockEntity, side)
        );
    }
}
