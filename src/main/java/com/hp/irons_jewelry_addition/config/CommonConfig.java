package com.hp.irons_jewelry_addition.config;

import com.hp.irons_jewelry_addition.salvage.SalvageRoundingMode;
import net.neoforged.neoforge.common.ModConfigSpec;

// 通用配置：控制饰品拆解台与珠宝重镶台的消耗规则、返还比例及珠宝拆解钳耐久。
public final class CommonConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue SALVAGE_RETURN_RATIO;
    public static final ModConfigSpec.EnumValue<SalvageRoundingMode> SALVAGE_ROUNDING_MODE;
    public static final ModConfigSpec.ConfigValue<String> SALVAGE_TOOL_SPEC;
    public static final ModConfigSpec.IntValue SALVAGE_TOOL_COST;
    public static final ModConfigSpec.ConfigValue<String> SALVAGE_FUEL_SPEC;
    public static final ModConfigSpec.IntValue SALVAGE_FUEL_COST;
    public static final ModConfigSpec.IntValue JEWELER_PLIERS_DURABILITY;
    public static final ModConfigSpec.IntValue DIAMOND_JEWELER_PLIERS_DURABILITY;
    public static final ModConfigSpec.IntValue NETHERITE_JEWELER_PLIERS_DURABILITY;

    public static final ModConfigSpec.DoubleValue RESETTING_MATERIAL_COST_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue RESETTING_OLD_RETURN_RATIO;
    public static final ModConfigSpec.EnumValue<SalvageRoundingMode> RESETTING_OLD_ROUNDING_MODE;
    public static final ModConfigSpec.ConfigValue<String> RESETTING_TOOL_SPEC;
    public static final ModConfigSpec.IntValue RESETTING_TOOL_COST;
    public static final ModConfigSpec.ConfigValue<String> RESETTING_FUEL_SPEC;
    public static final ModConfigSpec.IntValue RESETTING_FUEL_COST;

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
                .comment("工具槽允许放入的物品 ID 或物品标签（以 # 开头，多项可用逗号分隔；默认 #irons_jewelry_addition:jeweler_pliers，兼容铁/钻石/下界合金珠宝拆解钳）。 / Item ID(s) or #tag(s) (comma-separated) accepted in the tool slot.")
                .define("toolItem", "#irons_jewelry_addition:jeweler_pliers");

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
                .defineInRange("jewelerPliersDurability", 64, 1, 65536);

        DIAMOND_JEWELER_PLIERS_DURABILITY = builder
                .comment("钻石珠宝拆解钳的最大耐久值（默认 512）。 / Max durability of the Diamond Jewelry Salvage Pliers (default 512).")
                .defineInRange("diamondJewelerPliersDurability", 512, 1, 65536);

        NETHERITE_JEWELER_PLIERS_DURABILITY = builder
                .comment("下界合金珠宝拆解钳的最大耐久值（默认 1024）。 / Max durability of the Netherite Jewelry Salvage Pliers (default 1024).")
                .defineInRange("netheriteJewelerPliersDurability", 1024, 1, 65536);

        builder.pop();

        builder.comment("珠宝重铸台配置 / Jewelry Reforging Station settings.")
                .push("resetting");

        RESETTING_MATERIAL_COST_MULTIPLIER = builder
                .comment("重铸替换单个部件时所需新材料数量倍率（默认 1.0 即与该部件原消耗一致，设为 0.0 表示免新材料数量消耗但仍需放入合法材料）。 / New material cost multiplier when reforging a part (default 1.0).")
                .defineInRange("materialCostMultiplier", 1.0D, 0.0D, 10.0D);

        RESETTING_OLD_RETURN_RATIO = builder
                .comment("被替换下来的旧材料返还比例（0.0 ~ 1.0，默认 0.0 即完全损毁不返还；大于 0 时界面自动显示返还槽）。 / Return ratio for the replaced old material (0.0 to 1.0, default 0.0 = destroyed; > 0 enables the refund slot).")
                .defineInRange("oldMaterialReturnRatio", 0.0D, 0.0D, 1.0D);

        RESETTING_OLD_ROUNDING_MODE = builder
                .comment("旧材料返还比例大于 0 时的取整方式：FLOOR=向下取整（默认），CEIL=向上取整，PROBABILITY=整数必返+小数按概率返还。 / Rounding mode when oldMaterialReturnRatio > 0: FLOOR (default), CEIL, or PROBABILITY.")
                .defineEnum("oldMaterialRoundingMode", SalvageRoundingMode.FLOOR);

        RESETTING_TOOL_SPEC = builder
                .comment("重铸台工具槽允许放入的物品 ID 或 #标签（逗号分隔，默认复用 #irons_jewelry_addition:jeweler_pliers）。 / Item ID(s) or #tag(s) accepted in the reforging tool slot.")
                .define("toolItem", "#irons_jewelry_addition:jeweler_pliers");

        RESETTING_TOOL_COST = builder
                .comment("每次重铸消耗的工具耐久或数量，设为 0 表示无需工具。 / Durability or item count consumed from the reforging tool slot per reforge (0 disables).")
                .defineInRange("toolCost", 1, 0, 64);

        RESETTING_FUEL_SPEC = builder
                .comment("重铸台助熔剂槽允许放入的物品 ID 或 #标签（逗号分隔，默认 minecraft:blaze_powder）。 / Item ID(s) or #tag(s) accepted in the reforging flux slot.")
                .define("fuelItem", "minecraft:blaze_powder");

        RESETTING_FUEL_COST = builder
                .comment("每次重铸消耗的助熔剂数量或耐久，设为 0 表示无需助熔剂。 / Item count or durability consumed from the reforging flux slot per reforge (0 disables).")
                .defineInRange("fuelCost", 1, 0, 64);

        builder.pop();
        SPEC = builder.build();
    }

    private CommonConfig() {
    }
}
