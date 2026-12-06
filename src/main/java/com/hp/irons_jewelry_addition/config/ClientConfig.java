package com.hp.irons_jewelry_addition.config;

import net.neoforged.neoforge.common.ModConfigSpec;

// 客户端配置：控制按住 Ctrl 查看珠宝材料属性提示的开关。
public final class ClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLE_CTRL_MATERIAL_TOOLTIP;
    public static final ModConfigSpec.BooleanValue SHOW_CTRL_HINT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Client settings for Iron's Jewelry Addition. / Iron's Jewelry Addition 客户端配置。")
                .push("tooltip");

        ENABLE_CTRL_MATERIAL_TOOLTIP = builder
                .comment("Enable holding Ctrl on jewelry material items to inspect their Iron's Gems 'n Jewelry material properties. / 是否启用按住 Ctrl 查看珠宝材料物品的宝石与饰品属性。")
                .define("enableCtrlMaterialTooltip", true);

        SHOW_CTRL_HINT = builder
                .comment("Show a compact hint line on jewelry material items when Ctrl is not held. / 未按住 Ctrl 时是否在珠宝材料物品提示中显示按键提示行。")
                .define("showCtrlHint", true);

        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
