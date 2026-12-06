package com.hp.irons_jewelry_addition.salvage;

import com.hp.irons_jewelry_addition.config.CommonConfig;
import net.minecraft.network.RegistryFriendlyByteBuf;

// 服务端打开拆解台时同步给客户端的权威配置快照，保证联机环境下双方判定与预览完全一致。
public record SalvageSettings(
        double returnRatio,
        SalvageRoundingMode roundingMode,
        String toolSpec,
        int toolCost,
        String fuelSpec,
        int fuelCost
) {
    public static SalvageSettings fromConfig() {
        if (!CommonConfig.SPEC.isLoaded()) {
            return new SalvageSettings(
                    0.5D,
                    SalvageRoundingMode.FLOOR,
                    "#irons_jewelry_addition:jeweler_pliers",
                    1,
                    "minecraft:blaze_powder",
                    1
            );
        }
        return new SalvageSettings(
                CommonConfig.SALVAGE_RETURN_RATIO.get(),
                CommonConfig.SALVAGE_ROUNDING_MODE.get(),
                CommonConfig.SALVAGE_TOOL_SPEC.get().trim(),
                CommonConfig.SALVAGE_TOOL_COST.get(),
                CommonConfig.SALVAGE_FUEL_SPEC.get().trim(),
                CommonConfig.SALVAGE_FUEL_COST.get()
        );
    }

    public void writeToBuf(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(this.returnRatio);
        buf.writeEnum(this.roundingMode);
        buf.writeUtf(this.toolSpec);
        buf.writeVarInt(this.toolCost);
        buf.writeUtf(this.fuelSpec);
        buf.writeVarInt(this.fuelCost);
    }

    public static SalvageSettings readFromBuf(RegistryFriendlyByteBuf buf) {
        double ratio = buf.readDouble();
        SalvageRoundingMode mode = buf.readEnum(SalvageRoundingMode.class);
        String tool = buf.readUtf();
        int toolCost = buf.readVarInt();
        String fuel = buf.readUtf();
        int fuelCost = buf.readVarInt();
        return new SalvageSettings(ratio, mode, tool, toolCost, fuel, fuelCost);
    }

    public boolean requiresTool() {
        return this.toolCost > 0 && !this.toolSpec.isBlank();
    }

    public boolean requiresFuel() {
        return this.fuelCost > 0 && !this.fuelSpec.isBlank();
    }
}
