package com.hp.irons_jewelry_addition.mixin;

import com.hp.irons_jewelry_addition.client.book.TableOfContentsPageBridge;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

// 暴露原版指南书目录页的条目按钮列表，便于在主目录中追加新章节入口。
@Mixin(value = GuideBookScreen.TableOfContentsPage.class, remap = false)
public abstract class TableOfContentsPageMixin implements TableOfContentsPageBridge {
    @Shadow
    @Final
    List<GuideBookButton> entries;

    @Override
    @Unique
    public List<GuideBookButton> ija$getEntries() {
        return this.entries;
    }
}
