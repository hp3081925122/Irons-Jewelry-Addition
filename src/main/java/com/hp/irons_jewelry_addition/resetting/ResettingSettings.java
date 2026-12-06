package com.hp.irons_jewelry_addition.resetting;

import com.hp.irons_jewelry_addition.config.CommonConfig;
import com.hp.irons_jewelry_addition.salvage.SalvageRoundingMode;
import net.minecraft.network.RegistryFriendlyByteBuf;

// 服务端打开珠宝重镶台时同步给客户端的权威配置快照，保证联机环境下双方判定与界面显示完全一致。
public record ResettingSettings(
        double materialCostMultiplier,
        double oldReturnRatio,
        SalvageRoundingMode oldRoundingMode,
        String toolSpec,
        int toolCost,
        String fuelSpec,
        int fuelCost
) {
    private static final double EPSILON = 1.0E-6D;

    public static ResettingSettings fromConfig() {
        if (!CommonConfig.SPEC.isLoaded()) {
            return new ResettingSettings(
                    1.0D,
                    0.0D,
                    SalvageRoundingMode.FLOOR,
                    "#irons_jewelry_addition:jeweler_pliers",
                    1,
                    "minecraft:blaze_powder",
                    1
            );
        }
        return new ResettingSettings(
                CommonConfig.RESETTING_MATERIAL_COST_MULTIPLIER.get(),
                CommonConfig.RESETTING_OLD_RETURN_RATIO.get(),
                CommonConfig.RESETTING_OLD_ROUNDING_MODE.get(),
                CommonConfig.RESETTING_TOOL_SPEC.get().trim(),
                CommonConfig.RESETTING_TOOL_COST.get(),
                CommonConfig.RESETTING_FUEL_SPEC.get().trim(),
                CommonConfig.RESETTING_FUEL_COST.get()
        );
    }

    public void writeToBuf(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(this.materialCostMultiplier);
        buf.writeDouble(this.oldReturnRatio);
        buf.writeEnum(this.oldRoundingMode);
        buf.writeUtf(this.toolSpec);
        buf.writeVarInt(this.toolCost);
        buf.writeUtf(this.fuelSpec);
        buf.writeVarInt(this.fuelCost);
    }

    public static ResettingSettings readFromBuf(RegistryFriendlyByteBuf buf) {
        double costMult = buf.readDouble();
        double oldRatio = buf.readDouble();
        SalvageRoundingMode mode = buf.readEnum(SalvageRoundingMode.class);
        String tool = buf.readUtf();
        int toolCost = buf.readVarInt();
        String fuel = buf.readUtf();
        int fuelCost = buf.readVarInt();
        return new ResettingSettings(costMult, oldRatio, mode, tool, toolCost, fuel, fuelCost);
    }

    public boolean requiresTool() {
        return this.toolCost > 0 && !this.toolSpec.isBlank();
    }

    public boolean requiresFuel() {
        return this.fuelCost > 0 && !this.fuelSpec.isBlank();
    }

    public boolean hasOldReturn() {
        return this.oldReturnRatio > EPSILON;
    }
}
