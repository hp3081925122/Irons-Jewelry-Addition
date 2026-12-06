package com.hp.irons_jewelry_addition.mixin;

import com.hp.irons_jewelry_addition.client.book.GuideBookStateBridge;
import io.redspace.ironsjewelry.item.book.GuideBookState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

// 暴露 GuideBookState 章节列表与当前页对象，支持跨章节按页对象跳转。
@Mixin(value = GuideBookState.class, remap = false)
public abstract class GuideBookStateMixin implements GuideBookStateBridge {
    @Shadow
    @Final
    List<GuideBookState.BookSection> sections;

    @Shadow
    int sectionIndex;

    @Shadow
    int localPageIndex;

    @Override
    @Unique
    public List<GuideBookState.BookSection> ija$getSections() {
        return this.sections;
    }

    @Override
    @Unique
    public Object ija$getCurrentPageObject() {
        if (this.sections.isEmpty()) {
            return null;
        }
        List<?> pages = this.sections.get(this.sectionIndex).pages();
        if (pages.isEmpty() || this.localPageIndex < 0 || this.localPageIndex >= pages.size()) {
            return null;
        }
        return pages.get(this.localPageIndex);
    }

    @Override
    @Unique
    public boolean ija$navigateToObject(Object targetPage) {
        for (int s = 0; s < this.sections.size(); s++) {
            List<?> pages = this.sections.get(s).pages();
            int index = pages.indexOf(targetPage);
            if (index >= 0) {
                this.sectionIndex = s;
                this.localPageIndex = index;
                return true;
            }
        }
        return false;
    }
}
