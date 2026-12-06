package com.hp.irons_jewelry_addition;

import com.hp.irons_jewelry_addition.config.ClientConfig;
import com.hp.irons_jewelry_addition.config.CommonConfig;
import com.hp.irons_jewelry_addition.registry.ModRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

// 模组主入口：注册通用/客户端配置文件以及饰品拆解台相关方块、物品与菜单。
@Mod(IronsJewelryAddition.MOD_ID)
public final class IronsJewelryAddition {
    public static final String MOD_ID = "irons_jewelry_addition";

    public IronsJewelryAddition(IEventBus modEventBus, ModContainer modContainer) {
        ModRegistries.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }
}
