package com.hp.irons_jewelry_addition.client.book;

import net.minecraft.client.gui.GuiGraphics;

// 指南书自定义交互页（预组装页、筛选排序页）统一的键鼠交互与顶层悬浮提示扩展接口。
public interface AssemblerInteractivePage {
    boolean ija$handleMouseClicked(double mouseX, double mouseY, int button);

    boolean ija$handleMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY);

    boolean ija$handleMouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY);

    boolean ija$handleMouseReleased(double mouseX, double mouseY, int button);

    default boolean ija$handleKeyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    default boolean ija$handleCharTyped(char codePoint, int modifiers) {
        return false;
    }

    void ija$renderDeferredOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick);
}
