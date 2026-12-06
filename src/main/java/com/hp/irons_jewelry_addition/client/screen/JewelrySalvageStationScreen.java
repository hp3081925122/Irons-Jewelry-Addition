package com.hp.irons_jewelry_addition.client.screen;

import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import com.hp.irons_jewelry_addition.block.JewelrySalvageStationMenu;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import com.hp.irons_jewelry_addition.salvage.SalvageSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

// 饰品拆解台客户端界面：展示输入槽空槽剪影、拆解按钮、实时返还产物预览及透明提示。
public class JewelrySalvageStationScreen extends AbstractContainerScreen<JewelrySalvageStationMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            IronsJewelryAddition.MOD_ID,
            "textures/gui/jewelry_salvage_station.png"
    );

    private static final int BUTTON_X_OFFSET = 66;
    private static final int BUTTON_Y_OFFSET = 44;
    private static final int BUTTON_WIDTH = 38;
    private static final int BUTTON_HEIGHT = 18;

    private SalvageActionButton salvageButton;

    public JewelrySalvageStationScreen(JewelrySalvageStationMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 72;
    }

    @Override
    protected void init() {
        super.init();
        this.salvageButton = this.addRenderableWidget(new SalvageActionButton(
                this.leftPos + BUTTON_X_OFFSET,
                this.topPos + BUTTON_Y_OFFSET,
                BUTTON_WIDTH,
                BUTTON_HEIGHT,
                Component.translatable("ui.irons_jewelry_addition.salvage.button"),
                button -> triggerSalvage()
        ));
        updateButtonState();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtonState();
    }

    private void updateButtonState() {
        if (this.salvageButton != null) {
            this.salvageButton.active = this.menu.canSalvage();
        }
    }

    private void triggerSalvage() {
        if (this.minecraft != null && this.minecraft.gameMode != null && this.menu.canSalvage()) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, JewelrySalvageStationMenu.BUTTON_SALVAGE);
        }
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateButtonState();
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 三个输入槽为空时渲染对应的淡色轮廓剪影
        if (!this.menu.getSlot(JewelrySalvageStationMenu.SLOT_JEWELRY).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 28, y + 21, 176, 16, 16, 16);
        }
        if (!this.menu.getSlot(JewelrySalvageStationMenu.SLOT_TOOL).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 13, y + 45, 192, 16, 16, 16);
        }
        if (!this.menu.getSlot(JewelrySalvageStationMenu.SLOT_FUEL).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 43, y + 45, 208, 16, 16, 16);
        }

        // 就绪时点亮中央金色拆解箭头
        if (this.menu.canSalvage()) {
            guiGraphics.blit(TEXTURE, x + 74, y + 22, 176, 0, 22, 15);
        }

        // 输出槽为空且放入了有效饰品时，在输出格渲染半透明的预计返还产物预览
        renderGhostOutputPreview(guiGraphics);
    }

    private void renderGhostOutputPreview(GuiGraphics guiGraphics) {
        if (!this.menu.isOutputAreaEmpty()) {
            return;
        }
        SalvageLogic.SalvageAnalysis analysis = this.menu.analyzeCurrentJewelry();
        if (!analysis.hasRecoverableOutput()) {
            return;
        }
        List<SalvageLogic.MaterialReturnEntry> entries = analysis.recoverableEntries();
        int count = Math.min(JewelrySalvageStationMenu.OUTPUT_SLOT_COUNT, entries.size());
        for (int i = 0; i < count; i++) {
            SalvageLogic.MaterialReturnEntry entry = entries.get(i);
            Slot slot = this.menu.getSlot(JewelrySalvageStationMenu.OUTPUT_SLOT_START + i);
            int sx = this.leftPos + slot.x;
            int sy = this.topPos + slot.y;

            guiGraphics.renderFakeItem(entry.templateStack(), sx, sy);

            // 叠加轻微深靛蓝半透明遮罩，明确区分“预览虚影”与“已产出的真实物品”
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
            guiGraphics.fill(sx, sy, sx + 16, sy + 16, 0x70202C46);

            String label = entry.minCount() == entry.maxCount()
                    ? String.valueOf(entry.minCount())
                    : entry.minCount() + "~" + entry.maxCount();
            int textWidth = this.font.width(label);
            guiGraphics.drawString(this.font, label, sx + 17 - textWidth, sy + 9, 0xFFF2D27A, true);
            guiGraphics.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // 顶部蓝色边框底色上使用浅银白色标题并带投影，保证清晰可读；下方灰色背包区保持原版深灰文字
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xE8EEF8, true);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    protected void renderTooltip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }

        if (this.hoveredSlot == null || this.hoveredSlot.hasItem()) {
            return;
        }

        int slotIdx = this.hoveredSlot.index;
        SalvageSettings settings = this.menu.getSettings();
        if (slotIdx == JewelrySalvageStationMenu.SLOT_JEWELRY) {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("ui.irons_jewelry_addition.salvage.slot_jewelry").withStyle(ChatFormatting.GOLD),
                    Component.translatable("ui.irons_jewelry_addition.salvage.slot_jewelry_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (slotIdx == JewelrySalvageStationMenu.SLOT_TOOL) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("ui.irons_jewelry_addition.salvage.slot_tool").withStyle(ChatFormatting.AQUA));
            if (settings.requiresTool()) {
                lines.add(Component.translatable(
                        "ui.irons_jewelry_addition.salvage.slot_requirement",
                        SalvageLogic.getSpecDisplayName(settings.toolSpec()).copy().withStyle(ChatFormatting.WHITE),
                        settings.toolCost()
                ).withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("ui.irons_jewelry_addition.salvage.slot_disabled").withStyle(ChatFormatting.DARK_GRAY));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        } else if (slotIdx == JewelrySalvageStationMenu.SLOT_FUEL) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("ui.irons_jewelry_addition.salvage.slot_fuel").withStyle(ChatFormatting.GOLD));
            if (settings.requiresFuel()) {
                lines.add(Component.translatable(
                        "ui.irons_jewelry_addition.salvage.slot_requirement",
                        SalvageLogic.getSpecDisplayName(settings.fuelSpec()).copy().withStyle(ChatFormatting.WHITE),
                        settings.fuelCost()
                ).withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("ui.irons_jewelry_addition.salvage.slot_disabled").withStyle(ChatFormatting.DARK_GRAY));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        } else if (slotIdx >= JewelrySalvageStationMenu.OUTPUT_SLOT_START
                && slotIdx < JewelrySalvageStationMenu.CONTAINER_SLOT_COUNT
                && this.menu.isOutputAreaEmpty()) {
            // 悬停在半透明预览输出格上时展示详细返还计算
            int previewIdx = slotIdx - JewelrySalvageStationMenu.OUTPUT_SLOT_START;
            SalvageLogic.SalvageAnalysis analysis = this.menu.analyzeCurrentJewelry();
            if (previewIdx < analysis.recoverableEntries().size()) {
                SalvageLogic.MaterialReturnEntry entry = analysis.recoverableEntries().get(previewIdx);
                int percent = (int) Math.round(settings.returnRatio() * 100.0D);
                List<Component> lines = new ArrayList<>();
                lines.add(entry.templateStack().getHoverName().copy().withStyle(ChatFormatting.YELLOW));
                if (entry.minCount() == entry.maxCount()) {
                    lines.add(Component.translatable(
                            "ui.irons_jewelry_addition.salvage.preview_exact",
                            entry.minCount(),
                            entry.originalCost(),
                            percent
                    ).withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(Component.translatable(
                            "ui.irons_jewelry_addition.salvage.preview_range",
                            entry.minCount(),
                            entry.maxCount(),
                            (int) Math.round(entry.bonusChance() * 100.0D),
                            entry.originalCost(),
                            percent
                    ).withStyle(ChatFormatting.GRAY));
                }
                lines.add(Component.translatable("ui.irons_jewelry_addition.salvage.preview_click_hint").withStyle(ChatFormatting.DARK_AQUA));
                guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            }
        }
    }

    // 自适应缩放文字的拆解按钮：保证中文与英文标签都能在 38x18 按钮内完整居中，不出现滚动裁剪。
    private final class SalvageActionButton extends Button {
        private SalvageActionButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            // 仅渲染按钮底图，再自行居中缩放绘制文字
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, this.alpha);
            guiGraphics.blitSprite(SPRITES.get(this.active, this.isHoveredOrFocused()), this.getX(), this.getY(), this.getWidth(), this.getHeight());
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);

            Component msg = this.getMessage();
            int rawWidth = JewelrySalvageStationScreen.this.font.width(msg);
            int maxTextWidth = this.getWidth() - 6;
            float scale = rawWidth > maxTextWidth && rawWidth > 0 ? (float) maxTextWidth / (float) rawWidth : 1.0F;
            int color = this.active ? (this.isHoveredOrFocused() ? 0xFFFFE08A : 0xFFFFFF) : 0xA0A0A0;

            guiGraphics.pose().pushPose();
            float centerX = this.getX() + this.getWidth() / 2.0F;
            float centerY = this.getY() + this.getHeight() / 2.0F;
            guiGraphics.pose().translate(centerX, centerY, 0.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.drawCenteredString(
                    JewelrySalvageStationScreen.this.font,
                    msg,
                    0,
                    -JewelrySalvageStationScreen.this.font.lineHeight / 2,
                    color
            );
            guiGraphics.pose().popPose();
        }
    }
}
