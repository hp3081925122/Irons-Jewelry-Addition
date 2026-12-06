package com.hp.irons_jewelry_addition.config;

import com.hp.irons_jewelry_addition.salvage.SalvageRoundingMode;
import net.neoforged.neoforge.common.ModConfigSpec;

// 通用配置：控制饰品拆解台的返还比例、取整方式、消耗工具/助熔剂及珠宝拆解钳耐久。
public final class CommonConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue SALVAGE_RETURN_RATIO;
    public static final ModConfigSpec.EnumValue<SalvageRoundingMode> SALVAGE_ROUNDING_MODE;
    public static final ModConfigSpec.ConfigValue<String> SALVAGE_TOOL_SPEC;
    public static final ModConfigSpec.IntValue SALVAGE_TOOL_COST;
    public static final ModConfigSpec.ConfigValue<String> SALVAGE_FUEL_SPEC;
    public static final ModConfigSpec.IntValue SALVAGE_FUEL_COST;
    public static final ModConfigSpec.IntValue JEWELER_PLIERS_DURABILITY;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("饰品拆解台配置 / Jewelry Salvage Station settings.")
                .push("salvage");

        SALVAGE_RETURN_RATIO = builder
                .comment("拆解饰品时的材料返还比例（0.0 ~ 1.0，默认 0.5 即 50%）。 / Material return ratio when salvaging jewelry (0.0 to 1.0, default 0.5).")
                .defineInRange("returnRatio", 0.5D, 0.0D, 1.0D);

        SALVAGE_ROUNDING_MODE = builder
                .comment("计算返还数量出现小数时的处理方式：FLOOR=向下取整（默认），CEIL=向上取整，PROBABILITY=整数必返+小数按概率返还。 / Rounding mode for fractional material returns: FLOOR (default), CEIL, or PROBABILITY.")
                .defineEnum("roundingMode", SalvageRoundingMode.FLOOR);

        SALVAGE_TOOL_SPEC = builder
                .comment("工具槽允许放入的物品 ID 或物品标签（以 # 开头，多项可用逗号分隔；默认 irons_jewelry_addition:jeweler_pliers）。 / Item ID(s) or #tag(s) (comma-separated) accepted in the tool slot.")
                .define("toolItem", "irons_jewelry_addition:jeweler_pliers");

        SALVAGE_TOOL_COST = builder
                .comment("每次拆解消耗的工具耐久（带耐久物品）或物品数量（可堆叠物品），设为 0 表示无需工具。 / Durability or item count consumed from the tool slot per salvage (0 disables tool requirement).")
                .defineInRange("toolCost", 1, 0, 64);

        SALVAGE_FUEL_SPEC = builder
                .comment("助熔剂/耗材槽允许放入的物品 ID 或物品标签（以 # 开头，多项可用逗号分隔；默认 minecraft:blaze_powder，可自由修改）。 / Item ID(s) or #tag(s) (comma-separated) accepted in the flux/fuel slot.")
                .define("fuelItem", "minecraft:blaze_powder");

        SALVAGE_FUEL_COST = builder
                .comment("每次拆解消耗的助熔剂数量（或耐久），设为 0 表示无需助熔剂。 / Item count or durability consumed from the flux/fuel slot per salvage (0 disables flux requirement).")
                .defineInRange("fuelCost", 1, 0, 64);

        JEWELER_PLIERS_DURABILITY = builder
                .comment("珠宝拆解钳的最大耐久值（默认 64）。 / Max durability of the Jewelry Salvage Pliers (default 64).")
                .defineInRange("jewelerPliersDurability", 64, 1, 4096);

        builder.pop();
        SPEC = builder.build();
    }

    private CommonConfig() {
    }
}
