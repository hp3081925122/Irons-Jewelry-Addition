package com.hp.irons_jewelry_addition.client.book;

import net.minecraft.client.gui.GuiGraphicsExtractor;

// 蓝图预组装页交互与顶层悬浮提示扩展接口。
public interface AssemblerInteractivePage {
    boolean ija$handleMouseClicked(double mouseX, double mouseY, int button);

    boolean ija$handleMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY);

    boolean ija$handleMouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY);

    boolean ija$handleMouseReleased(double mouseX, double mouseY, int button);

    void ija$renderDeferredOverlay(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick);
}
