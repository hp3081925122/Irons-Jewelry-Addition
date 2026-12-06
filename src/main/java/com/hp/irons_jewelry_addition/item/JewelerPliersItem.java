package com.hp.irons_jewelry_addition.item;

import com.hp.irons_jewelry_addition.config.CommonConfig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

// 珠宝拆解钳：用于饰品拆解台的工具槽，每次拆解消耗耐久，最大耐久可通过配置文件调整。
public class JewelerPliersItem extends Item {
    public JewelerPliersItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        if (CommonConfig.SPEC.isLoaded()) {
            return Math.max(1, CommonConfig.JEWELER_PLIERS_DURABILITY.get());
        }
        return super.getMaxDamage(stack);
    }
}
