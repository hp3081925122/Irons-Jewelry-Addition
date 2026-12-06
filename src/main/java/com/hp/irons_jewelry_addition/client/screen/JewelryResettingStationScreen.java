package com.hp.irons_jewelry_addition.client.screen;

import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import com.hp.irons_jewelry_addition.block.JewelryResettingStationMenu;
import com.hp.irons_jewelry_addition.resetting.ResettingLogic;
import com.hp.irons_jewelry_addition.resetting.ResettingSettings;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

// 珠宝重镶台客户端界面：支持点选要替换的饰品部件、实时预览重镶后的完整饰品属性并执行原地重镶。
public class JewelryResettingStationScreen extends AbstractContainerScreen<JewelryResettingStationMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            IronsJewelryAddition.MOD_ID,
            "textures/gui/jewelry_resetting_station.png"
    );

    private static final int PART_STRIP_X = 40;
    private static final int PART_STRIP_Y = 22;
    private static final int PART_BTN_SIZE = 18;
    private static final int PART_BTN_STEP = 20;
    private static final int MAX_VISIBLE_PARTS = 4;

    private static final int PREVIEW_BOX_X = 142;
    private static final int PREVIEW_BOX_Y = 20;
    private static final int PREVIEW_BOX_SIZE = 22;

    private static final int CAPTION_X = 14;
    private static final int CAPTION_Y = 46;
    private static final int CAPTION_MAX_WIDTH = 148;

    private ResetActionButton resetButton;
    private int partScrollOffset = 0;

    public JewelryResettingStationScreen(JewelryResettingStationMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 182;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 90;
    }

    @Override
    protected void init() {
        super.init();
        boolean showRefund = this.menu.isRefundSlotVisible();
        int btnX = this.leftPos + (showRefund ? 89 : 94);
        int btnW = showRefund ? 48 : 68;
        this.resetButton = this.addRenderableWidget(new ResetActionButton(
                btnX,
                this.topPos + 60,
                btnW,
                18,
                Component.translatable("ui.irons_jewelry_addition.resetting.button"),
                button -> triggerReset()
        ));
        updateButtonState();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.menu.refreshResultSlot();
        updateButtonState();
    }

    private void updateButtonState() {
        if (this.resetButton != null) {
            this.resetButton.active = this.menu.canReset();
        }
    }

    private void triggerReset() {
        if (this.minecraft != null && this.minecraft.gameMode != null && this.menu.canReset()) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, JewelryResettingStationMenu.BUTTON_RESET);
        }
    }

    private void selectPart(int partIndex) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.minecraft.gameMode.handleInventoryButtonClick(
                    this.menu.containerId,
                    JewelryResettingStationMenu.BUTTON_SELECT_PART_BASE + partIndex
            );
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int clickedPart = findHoveredPartIndex(mouseX, mouseY);
            if (clickedPart >= 0) {
                selectPart(clickedPart);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        List<PartIngredient> parts = this.menu.getOrderedParts();
        if (parts.size() > MAX_VISIBLE_PARTS
                && isInside(mouseX, mouseY, this.leftPos + PART_STRIP_X, this.topPos + PART_STRIP_Y, PART_BTN_STEP * MAX_VISIBLE_PARTS, PART_BTN_SIZE)) {
            int maxOffset = parts.size() - MAX_VISIBLE_PARTS;
            int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
            if (delta != 0) {
                this.partScrollOffset = Mth.clamp(this.partScrollOffset + delta, 0, maxOffset);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int findHoveredPartIndex(double mouseX, double mouseY) {
        List<PartIngredient> parts = this.menu.getOrderedParts();
        if (parts.isEmpty()) {
            return -1;
        }
        int maxOffset = Math.max(0, parts.size() - MAX_VISIBLE_PARTS);
        this.partScrollOffset = Mth.clamp(this.partScrollOffset, 0, maxOffset);
        int visibleCount = Math.min(MAX_VISIBLE_PARTS, parts.size() - this.partScrollOffset);
        for (int i = 0; i < visibleCount; i++) {
            int bx = this.leftPos + PART_STRIP_X + i * PART_BTN_STEP;
            int by = this.topPos + PART_STRIP_Y;
            if (isInside(mouseX, mouseY, bx, by, PART_BTN_SIZE, PART_BTN_SIZE)) {
                return this.partScrollOffset + i;
            }
        }
        return -1;
    }

    private boolean isHoveringPreviewBox(double mouseX, double mouseY) {
        return isInside(mouseX, mouseY, this.leftPos + PREVIEW_BOX_X, this.topPos + PREVIEW_BOX_Y, PREVIEW_BOX_SIZE, PREVIEW_BOX_SIZE);
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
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

        // 动态渲染可选返还槽外框与剪影（仅在配置开启旧材料返还或槽位有残留物品时显示）
        if (this.menu.isRefundSlotVisible()) {
            guiGraphics.blit(TEXTURE, x + 144, y + 60, 230, 48, 18, 18);
            if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_REFUND).hasItem()) {
                guiGraphics.blit(TEXTURE, x + 145, y + 61, 176, 32, 16, 16);
            }
        }

        // 输入槽空槽剪影
        if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_JEWELRY).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 14, y + 23, 176, 16, 16, 16);
        }
        if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_TOOL).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 14, y + 61, 192, 16, 16, 16);
        }
        if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_FUEL).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 40, y + 61, 208, 16, 16, 16);
        }
        if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_MATERIAL).hasItem()) {
            guiGraphics.blit(TEXTURE, x + 66, y + 61, 224, 16, 16, 16);
        }

        // 渲染可点击的部件选择条（展示当前各部件已镶嵌材料的图标）
        renderPartButtons(guiGraphics, mouseX, mouseY);

        // 就绪时点亮金色箭头
        if (this.menu.canReset()) {
            guiGraphics.blit(TEXTURE, x + 121, y + 24, 176, 0, 18, 15);
        }

        // 渲染未就绪时的半透明重铸成品预览；就绪后由真实输出槽（SLOT_RESULT）渲染成品与原生悬停高亮并支持左键直接取出
        if (!this.menu.getSlot(JewelryResettingStationMenu.SLOT_RESULT).hasItem()) {
            ItemStack preview = this.menu.getPreviewResultStack();
            if (!preview.isEmpty()) {
                int px = x + PREVIEW_BOX_X + 3;
                int py = y + PREVIEW_BOX_Y + 3;
                guiGraphics.renderFakeItem(preview, px, py);
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
                guiGraphics.fill(px, py, px + 16, py + 16, 0x4810241C);
                guiGraphics.pose().popPose();
            }
        }

        // 中部单行状态与部件提示
        renderMidCaption(guiGraphics, x, y);
    }

    private void renderPartButtons(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        List<PartIngredient> parts = this.menu.getOrderedParts();
        if (parts.isEmpty()) {
            return;
        }
        int selectedIdx = this.menu.getSelectedPartIndex();
        int maxOffset = Math.max(0, parts.size() - MAX_VISIBLE_PARTS);
        this.partScrollOffset = Mth.clamp(this.partScrollOffset, 0, maxOffset);
        int visibleCount = Math.min(MAX_VISIBLE_PARTS, parts.size() - this.partScrollOffset);
        int hoveredIdx = findHoveredPartIndex(mouseX, mouseY);

        for (int i = 0; i < visibleCount; i++) {
            int partIdx = this.partScrollOffset + i;
            PartIngredient part = parts.get(partIdx);
            int bx = this.leftPos + PART_STRIP_X + i * PART_BTN_STEP;
            int by = this.topPos + PART_STRIP_Y;

            int spriteU = partIdx == selectedIdx ? 212 : (partIdx == hoveredIdx ? 194 : 176);
            guiGraphics.blit(TEXTURE, bx, by, spriteU, 48, PART_BTN_SIZE, PART_BTN_SIZE);

            Holder<MaterialDefinition> currentMat = this.menu.getCurrentMaterialForPart(part);
            ItemStack icon = ResettingLogic.resolveRepresentativeStack(currentMat);
            if (!icon.isEmpty()) {
                guiGraphics.renderFakeItem(icon, bx + 1, by + 1);
            }
        }
    }

    private void renderMidCaption(GuiGraphics guiGraphics, int x, int y) {
        JewelryResettingStationMenu.ResetStatus status = this.menu.evaluateStatus();
        PartIngredient selected = this.menu.getSelectedPart();
        Component caption;
        int color;

        if (selected == null || status == JewelryResettingStationMenu.ResetStatus.NO_JEWELRY) {
            caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_empty");
            color = 0xFF9AC2B2;
        } else {
            Component partName = Component.translatable(selected.part().value().descriptionId());
            int cost = this.menu.getRequiredMaterialCost();
            switch (status) {
                case READY -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_ready", partName, cost);
                    color = 0xFF96F2AE;
                }
                case NO_MATERIAL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_need_material", partName, cost);
                    color = 0xFFEAD996;
                }
                case INCOMPATIBLE_MATERIAL, INVALID_MATERIAL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_incompatible", partName);
                    color = 0xFFFF8E7A;
                }
                case SAME_MATERIAL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_same", partName);
                    color = 0xFFFFC970;
                }
                case INSUFFICIENT_MATERIAL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_insufficient", partName, cost);
                    color = 0xFFFF8E7A;
                }
                case MISSING_TOOL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_missing_tool", partName);
                    color = 0xFFFFC970;
                }
                case MISSING_FUEL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_missing_fuel", partName);
                    color = 0xFFFFC970;
                }
                case REFUND_FULL -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_refund_full");
                    color = 0xFFFF8E7A;
                }
                default -> {
                    caption = Component.translatable("ui.irons_jewelry_addition.resetting.caption_invalid");
                    color = 0xFFFF8E7A;
                }
            }
        }

        int rawWidth = this.font.width(caption);
        float scale = rawWidth > CAPTION_MAX_WIDTH && rawWidth > 0 ? (float) CAPTION_MAX_WIDTH / (float) rawWidth : 1.0F;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + CAPTION_X, y + CAPTION_Y, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawString(this.font, caption, 0, 0, color, true);
        guiGraphics.pose().popPose();
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFEAF7F0, true);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }

    @Override
    protected void renderTooltip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        // 已悬停在非空真实槽位（含可取出的重铸输出槽）时，原生 super.renderTooltip 已完成渲染
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            return;
        }

        // 1. 悬停在部件按钮上：展示部件名、主品质标记、当前材料与替换所需数量
        int hoveredPart = findHoveredPartIndex(mouseX, mouseY);
        if (hoveredPart >= 0) {
            List<PartIngredient> parts = this.menu.getOrderedParts();
            if (hoveredPart < parts.size()) {
                renderPartTooltip(guiGraphics, parts.get(hoveredPart), hoveredPart == this.menu.getSelectedPartIndex(), mouseX, mouseY);
                return;
            }
        }

        // 2. 悬停在成品预览框上（空槽或仅处于半透明预览态，以及 2px 金边区域）：展示重铸成品 Tooltip 或空槽说明
        if (isHoveringPreviewBox(mouseX, mouseY)) {
            ItemStack resultSlotStack = this.menu.getSlot(JewelryResettingStationMenu.SLOT_RESULT).getItem();
            ItemStack preview = !resultSlotStack.isEmpty() ? resultSlotStack : this.menu.getPreviewResultStack();
            if (!preview.isEmpty()) {
                guiGraphics.renderTooltip(this.font, preview, mouseX, mouseY);
            } else {
                guiGraphics.renderComponentTooltip(this.font, List.of(
                        Component.translatable("ui.irons_jewelry_addition.resetting.preview_title").withStyle(ChatFormatting.GOLD),
                        Component.translatable("ui.irons_jewelry_addition.resetting.preview_empty_hint").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            return;
        }

        // 3. 悬停在空输入/输出槽上：展示对应槽位说明
        if (this.hoveredSlot == null) {
            return;
        }

        int slotIdx = this.hoveredSlot.index;
        ResettingSettings settings = this.menu.getSettings();
        if (slotIdx == JewelryResettingStationMenu.SLOT_JEWELRY) {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("ui.irons_jewelry_addition.resetting.slot_jewelry").withStyle(ChatFormatting.GOLD),
                    Component.translatable("ui.irons_jewelry_addition.resetting.slot_jewelry_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (slotIdx == JewelryResettingStationMenu.SLOT_MATERIAL) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.slot_material").withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.slot_material_hint").withStyle(ChatFormatting.GRAY));
            PartIngredient selected = this.menu.getSelectedPart();
            if (selected != null) {
                lines.add(Component.translatable(
                        "ui.irons_jewelry_addition.resetting.slot_material_need",
                        Component.translatable(selected.part().value().descriptionId()).withStyle(ChatFormatting.GOLD),
                        this.menu.getRequiredMaterialCost()
                ).withStyle(ChatFormatting.YELLOW));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        } else if (slotIdx == JewelryResettingStationMenu.SLOT_TOOL) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.slot_tool").withStyle(ChatFormatting.AQUA));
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
        } else if (slotIdx == JewelryResettingStationMenu.SLOT_FUEL) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.slot_fuel").withStyle(ChatFormatting.GOLD));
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
        } else if (slotIdx == JewelryResettingStationMenu.SLOT_REFUND && this.menu.isRefundSlotVisible()) {
            int percent = (int) Math.round(settings.oldReturnRatio() * 100.0D);
            guiGraphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("ui.irons_jewelry_addition.resetting.slot_refund").withStyle(ChatFormatting.YELLOW),
                    Component.translatable("ui.irons_jewelry_addition.resetting.slot_refund_hint", percent).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    private void renderPartTooltip(GuiGraphics guiGraphics, PartIngredient part, boolean isSelected, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        ItemStack jewelryStack = this.menu.getSlot(JewelryResettingStationMenu.SLOT_JEWELRY).getItem();
        JewelryData data = JewelryData.get(jewelryStack);
        boolean isPrimary = data.isValid() && data.pattern() != null
                && data.pattern().value().partForQuality().map(p -> p.equals(part.part())).orElse(false);

        Component titleLine = Component.translatable(part.part().value().descriptionId()).withStyle(ChatFormatting.GOLD);
        if (isPrimary) {
            titleLine = titleLine.copy()
                    .append(Component.literal(" "))
                    .append(Component.translatable("ui.irons_jewelry_addition.primary_badge").withStyle(ChatFormatting.YELLOW));
        }
        lines.add(titleLine);

        Holder<MaterialDefinition> currentMat = this.menu.getCurrentMaterialForPart(part);
        if (currentMat != null) {
            lines.add(Component.translatable(
                    "ui.irons_jewelry_addition.part_selected_tooltip",
                    Component.translatable(currentMat.value().descriptionId()).withStyle(ChatFormatting.WHITE)
            ).withStyle(ChatFormatting.GRAY));
        }
        int cost = ResettingLogic.computeRequiredMaterialCost(part, this.menu.getSettings());
        lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.part_replace_cost", cost).withStyle(ChatFormatting.GRAY));
        if (isSelected) {
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.part_is_selected").withStyle(ChatFormatting.GREEN));
        } else {
            lines.add(Component.translatable("ui.irons_jewelry_addition.resetting.part_click_select").withStyle(ChatFormatting.DARK_AQUA));
        }
        guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    // 自适应缩放文字的重镶按钮，保证中英文标签完整居中显示
    private final class ResetActionButton extends Button {
        private ResetActionButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, this.alpha);
            guiGraphics.blitSprite(SPRITES.get(this.active, this.isHoveredOrFocused()), this.getX(), this.getY(), this.getWidth(), this.getHeight());
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);

            Component msg = this.getMessage();
            int rawWidth = JewelryResettingStationScreen.this.font.width(msg);
            int maxTextWidth = this.getWidth() - 6;
            float scale = rawWidth > maxTextWidth && rawWidth > 0 ? (float) maxTextWidth / (float) rawWidth : 1.0F;
            int color = this.active ? (this.isHoveredOrFocused() ? 0xFFFFE58F : 0xFFFFFFFF) : 0xFFA0A0A0;

            guiGraphics.pose().pushPose();
            float centerX = this.getX() + this.getWidth() / 2.0F;
            float centerY = this.getY() + this.getHeight() / 2.0F;
            guiGraphics.pose().translate(centerX, centerY, 0.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.drawCenteredString(
                    JewelryResettingStationScreen.this.font,
                    msg,
                    0,
                    -JewelryResettingStationScreen.this.font.lineHeight / 2,
                    color
            );
            guiGraphics.pose().popPose();
        }
    }
}
