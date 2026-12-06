package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import net.minecraft.core.Holder;

// 供普通包读取原版材料详情页所绑定材料的桥接接口。
public interface MaterialPageBridge {
    Holder<MaterialDefinition> ija$getMaterial();
}
