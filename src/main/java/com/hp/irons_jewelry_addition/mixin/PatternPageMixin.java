package com.hp.irons_jewelry_addition.mixin;

import com.hp.irons_jewelry_addition.client.book.PatternPageBridge;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// 暴露原版 Patterns 蓝图详情页所绑定的蓝图定义，供快捷跳转按钮定位对应预组装页。
@Mixin(value = GuideBookScreen.PatternPage.class, remap = false)
public abstract class PatternPageMixin implements PatternPageBridge {
    @Shadow
    @Final
    Holder<PatternDefinition> pattern;

    @Override
    @Unique
    public Holder<PatternDefinition> ija$getPattern() {
        return this.pattern;
    }
}
