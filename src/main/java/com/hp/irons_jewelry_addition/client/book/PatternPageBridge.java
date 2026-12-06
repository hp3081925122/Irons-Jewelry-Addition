package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.core.data.PatternDefinition;
import net.minecraft.core.Holder;

// 供普通包读取原版蓝图详情页所绑定蓝图的桥接接口。
public interface PatternPageBridge {
    Holder<PatternDefinition> ija$getPattern();
}
