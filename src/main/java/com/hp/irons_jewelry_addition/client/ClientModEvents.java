package com.hp.irons_jewelry_addition.client;

import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import com.hp.irons_jewelry_addition.client.screen.JewelryResettingStationScreen;
import com.hp.irons_jewelry_addition.client.screen.JewelrySalvageStationScreen;
import com.hp.irons_jewelry_addition.registry.ModRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

// 客户端模组总线事件：仅在客户端注册拆解台与重镶台容器界面，避免服务端加载客户端类。
@EventBusSubscriber(modid = IronsJewelryAddition.MOD_ID, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistries.JEWELRY_SALVAGE_STATION_MENU.get(), JewelrySalvageStationScreen::new);
        event.register(ModRegistries.JEWELRY_RESETTING_STATION_MENU.get(), JewelryResettingStationScreen::new);
    }
}
