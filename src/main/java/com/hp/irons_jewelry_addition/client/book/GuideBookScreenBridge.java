package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.GuideBookState;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

// 供普通包访问 GuideBookScreen 内部布局、绘制辅助与预组装页索引的桥接接口。
public interface GuideBookScreenBridge {
    int ija$getLeftPos();

    int ija$getTopPos();

    GuideBookState ija$getBookState();

    void ija$drawLine(GuiGraphics graphics, int thickness, int startX, int startY, int endX, int endY, int startColor, int endColor);

    int ija$generateTextColor(ResourceLocation palette);

    List<GuideBookScreen.TableOfContentsPage> ija$createTableOfContentsPages(
            Component title,
            List<Function<GuideBookScreen.TableOfContentsPage.EntryPreparation, GuideBookButton>> entries,
            int width
    );

    void ija$registerAssemblerPage(ResourceLocation patternId, PatternAssemblerPage page);

    @Nullable
    PatternAssemblerPage ija$getAssemblerPage(Holder<PatternDefinition> pattern);
}
