package com.hp.irons_jewelry_addition.item;

import com.hp.irons_jewelry_addition.config.CommonConfig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

// 珠宝拆解钳：用于饰品拆解台与珠宝重铸台的工具槽，支持多档材质并从配置文件读取最大耐久。
public class JewelerPliersItem extends Item {
    private final IntSupplier maxDamageSupplier;

    public JewelerPliersItem(Properties properties, IntSupplier maxDamageSupplier) {
        super(properties);
        this.maxDamageSupplier = maxDamageSupplier;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        if (CommonConfig.SPEC.isLoaded()) {
            return Math.max(1, this.maxDamageSupplier.getAsInt());
        }
        return super.getMaxDamage(stack);
    }
}
