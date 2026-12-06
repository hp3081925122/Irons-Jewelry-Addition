package com.hp.irons_jewelry_addition.mixin;

import com.hp.irons_jewelry_addition.client.book.MaterialPageBridge;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// 暴露原版 Materials 材料详情页所绑定的材料定义，供筛选排序页点击直达对应详情页。
@Mixin(value = GuideBookScreen.MaterialPage.class, remap = false)
public abstract class MaterialPageMixin implements MaterialPageBridge {
    @Shadow
    @Final
    Holder<MaterialDefinition> material;

    @Override
    @Unique
    public Holder<MaterialDefinition> ija$getMaterial() {
        return this.material;
    }
}
