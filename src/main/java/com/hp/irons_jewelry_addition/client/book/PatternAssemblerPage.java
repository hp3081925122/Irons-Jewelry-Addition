package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.IronsJewelry;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.item.book.CyclicItemRenderer;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.hp.hpslib.render.TextWrapUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 指南书内的交互式蓝图预组装页面：左侧选择各部件材料，右侧实时查看最终成品效果或打开多材料网格选材。
public class PatternAssemblerPage extends GuideBookScreen.TableOfContentsPage implements AssemblerInteractivePage {
    private static final int BOOK_WIDTH = 267;
    private static final int XM = 15;
    private static final float ITEM_SCALE = 2.0f;
    private static final float TITLE_SCALE = 2.0f;
    private static final int MAX_TITLE_WIDTH = 80;

    private static final int PART_SECTION_X = 13;
    private static final int PART_HEADER_Y = 43;
    private static final int PART_LIST_Y = 55;
    private static final int PART_ROW_WIDTH = 100;
    private static final int PART_ROW_HEIGHT = 26;
    private static final int PART_ROW_STEP = 29;

    private static final int PANEL_X = 117;
    private static final int PANEL_Y = 43;
    private static final int PANEL_WIDTH = 138;
    private static final int PANEL_HEIGHT = 136;

    private static final int TAB_Y = PANEL_Y + 3;
    private static final int TAB_HEIGHT = 15;
    private static final int TAB_WIDTH = 64;
    private static final int EFFECT_TAB_X = PANEL_X + 4;
    private static final int MATERIAL_TAB_X = PANEL_X + 70;

    private static final int VIEWPORT_X = PANEL_X + 4;
    private static final int VIEWPORT_Y = PANEL_Y + 21;
    private static final int VIEWPORT_WIDTH = 130;
    private static final int VIEWPORT_HEIGHT = 112;

    private static final int SCROLLBAR_WIDTH = 6;
    private static final int SCROLLBAR_THUMB_HEIGHT = 24;
    private static final int SCROLLBAR_X = VIEWPORT_X + VIEWPORT_WIDTH - SCROLLBAR_WIDTH;

    private static final int MATERIAL_GRID_Y = VIEWPORT_Y + 12;
    private static final int MATERIAL_GRID_COLS = 6;
    private static final int MATERIAL_GRID_VISIBLE_ROWS = 4;
    private static final int MATERIAL_CELL_STEP = 19;
    private static final int MATERIAL_CELL_SIZE = 18;
    private static final int MATERIAL_GRID_HEIGHT = MATERIAL_GRID_VISIBLE_ROWS * MATERIAL_CELL_STEP;
    private static final int MATERIAL_SUMMARY_Y = MATERIAL_GRID_Y + MATERIAL_GRID_HEIGHT + 2;

    private static final int RESET_BTN_X = 13;
    private static final int RESET_BTN_Y = 183;
    private static final int RESET_BTN_WIDTH = 54;
    private static final int RESET_BTN_HEIGHT = 15;

    private static final int LINE_HEIGHT = 10;
    private static final int BULLET_INDENT = 7;

    private static final int PANEL_BG = 0xDD260F0C;
    private static final int PANEL_BORDER_START = 0xFFE0CA9F;
    private static final int PANEL_BORDER_END = 0xFFA09172;
    private static final int SELECTED_PART_BG = 0xBB260F0C;
    private static final int HOVER_PART_BG = 0x55260F0C;

    private static final ResourceLocation PART_FRAME_SPRITE = IronsJewelry.id("guidebook/guidebook_part_frame");
    private static final ResourceLocation INPUT_SLOT_SPRITE = IronsJewelry.id("jewelcrafting_station/input_slot");
    private static final ResourceLocation RECIPE_SPRITE = IronsJewelry.id("jewelcrafting_station/recipe");
    private static final ResourceLocation RECIPE_HOVER_SPRITE = IronsJewelry.id("jewelcrafting_station/recipe_highlighted");
    private static final ResourceLocation RECIPE_SELECTED_SPRITE = IronsJewelry.id("jewelcrafting_station/recipe_selected");
    private static final ResourceLocation SCROLLER_SPRITE = IronsJewelry.id("jewelcrafting_station/scroller");
    private static final ResourceLocation SCROLLER_DISABLED_SPRITE = IronsJewelry.id("jewelcrafting_station/scroller_disabled");

    private final GuideBookScreenBridge screenBridge;
    private final Holder<PatternDefinition> pattern;
    private final List<PartIngredient> orderedParts;
    private final Map<Holder<PartDefinition>, List<Holder<MaterialDefinition>>> allowedMaterialsByPart;
    private final Map<Holder<MaterialDefinition>, Integer> materialColors = new HashMap<>();
    private final Map<Holder<MaterialDefinition>, CyclicItemRenderer> materialIconRenderers = new HashMap<>();
    private final Map<Holder<PartDefinition>, Holder<MaterialDefinition>> selectedMaterials = new LinkedHashMap<>();

    private ItemStack previewStack = ItemStack.EMPTY;
    private ItemStack tocIconStack = ItemStack.EMPTY;
    private Component assembledName = Component.empty();
    private int titleColor = 0xFF8F756B;
    private double totalQuality = 1.0d;
    private List<Component> finalBonusLines = List.of();
    private List<JewelryPreviewHelper.MaterialCostSummary> costSummaries = List.of();

    private int activePartIndex = 0;
    private boolean materialPickerOpen = false;
    private int effectScrollPixels = 0;
    private int effectMaxScrollPixels = 0;
    private int materialScrollRow = 0;
    private boolean draggingScrollbar = false;

    @Nullable
    private ItemStack pendingItemTooltip = null;
    @Nullable
    private List<FormattedCharSequence> pendingTextTooltip = null;

    public PatternAssemblerPage(GuideBookScreen ownerScreen, GuideBookScreenBridge screenBridge, Holder<PatternDefinition> pattern) {
        ownerScreen.super(Component.translatable(pattern.value().descriptionId()), List.of());
        this.screenBridge = screenBridge;
        this.pattern = pattern;
        this.orderedParts = pattern.value().partTemplate().stream()
                .sorted(Comparator.comparingInt(PartIngredient::drawOrder))
                .toList();
        this.allowedMaterialsByPart = new LinkedHashMap<>();

        RegistryAccess access = Minecraft.getInstance().level.registryAccess();
        for (PartIngredient ingredient : this.orderedParts) {
            List<Holder<MaterialDefinition>> allowed = JewelryPreviewHelper.getAllowedMaterials(access, ingredient.part());
            this.allowedMaterialsByPart.put(ingredient.part(), allowed);
            for (Holder<MaterialDefinition> mat : allowed) {
                this.materialColors.computeIfAbsent(mat, holder -> screenBridge.ija$generateTextColor(holder.value().paletteLocation()));
                this.materialIconRenderers.computeIfAbsent(mat, holder -> new CyclicItemRenderer(JewelryPreviewHelper.getMaterialIcons(holder)));
            }
        }
        resetToDefaultMaterials(access);
        this.tocIconStack = this.previewStack.copy();
    }

    public Holder<PatternDefinition> getPattern() {
        return this.pattern;
    }

    public ItemStack getTocIconStack() {
        return this.tocIconStack;
    }

    private void resetToDefaultMaterials(RegistryAccess access) {
        this.selectedMaterials.clear();
        this.selectedMaterials.putAll(JewelryPreviewHelper.createDefaultSelections(
                access,
                this.pattern,
                this.orderedParts,
                this.allowedMaterialsByPart
        ));
        this.activePartIndex = 0;
        this.materialScrollRow = 0;
        rebuildPreview();
    }

    private void rebuildPreview() {
        this.previewStack = JewelryPreviewHelper.buildAssembledStack(this.pattern, this.selectedMaterials);
        this.assembledName = this.previewStack.isEmpty()
                ? Component.translatable(this.pattern.value().descriptionId())
                : this.previewStack.getHoverName();
        this.totalQuality = JewelryPreviewHelper.computeTotalQuality(this.pattern, this.selectedMaterials);
        this.finalBonusLines = JewelryPreviewHelper.collectFinalBonusLines(this.pattern, this.previewStack);
        this.costSummaries = JewelryPreviewHelper.summarizeMaterialCosts(this.orderedParts, this.selectedMaterials);
        this.effectScrollPixels = 0;

        if (!this.orderedParts.isEmpty()) {
            Holder<MaterialDefinition> primaryMat = this.pattern.value().partForQuality()
                    .map(this.selectedMaterials::get)
                    .orElseGet(() -> this.selectedMaterials.get(this.orderedParts.get(0).part()));
            if (primaryMat != null) {
                this.titleColor = getMaterialColor(primaryMat);
            }
        }
    }

    private int getMaterialColor(Holder<MaterialDefinition> material) {
        return this.materialColors.computeIfAbsent(material, holder -> this.screenBridge.ija$generateTextColor(holder.value().paletteLocation()));
    }

    @Nullable
    private CyclicItemRenderer getMaterialRenderer(Holder<MaterialDefinition> material) {
        CyclicItemRenderer renderer = this.materialIconRenderers.get(material);
        if (renderer == null) {
            List<ItemStack> icons = JewelryPreviewHelper.getMaterialIcons(material);
            if (!icons.isEmpty()) {
                renderer = new CyclicItemRenderer(icons);
                this.materialIconRenderers.put(material, renderer);
            }
        }
        return renderer;
    }

    @Override
    public List<? extends GuideBookButton> extraButtons() {
        return List.of();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int titleX, int titleBottomY, int mouseX, int mouseY, float partialTick) {
        this.pendingItemTooltip = null;
        this.pendingTextTooltip = null;

        Font font = Minecraft.getInstance().font;
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();

        renderHeader(guiGraphics, font, titleX, titleBottomY, mouseX, mouseY);
        renderPartColumn(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        renderRightPanel(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        renderFooterControls(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
    }

    @Override
    public void ija$renderDeferredOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        if (this.pendingItemTooltip != null && !this.pendingItemTooltip.isEmpty()) {
            guiGraphics.renderTooltip(font, this.pendingItemTooltip, mouseX, mouseY);
        } else if (this.pendingTextTooltip != null && !this.pendingTextTooltip.isEmpty()) {
            guiGraphics.renderTooltip(font, this.pendingTextTooltip, mouseX, mouseY);
        }
    }

    private void renderHeader(GuiGraphics guiGraphics, Font font, int titleX, int titleBottomY, int mouseX, int mouseY) {
        int iconSize = (int) (16 * ITEM_SCALE);
        int iconTopY = titleBottomY - iconSize;
        if (!this.previewStack.isEmpty()) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            guiGraphics.renderItem(this.previewStack, (int) (titleX / ITEM_SCALE), (int) (titleBottomY / ITEM_SCALE - 16));
            guiGraphics.pose().popPose();
            if (isInRect(mouseX, mouseY, titleX, iconTopY, iconSize, iconSize)) {
                this.pendingItemTooltip = this.previewStack;
            }
        }

        int xOffset = (int) (18 * ITEM_SCALE);
        float textWidth = Math.max(1, font.width(this.assembledName));
        float textScale = TITLE_SCALE * Math.clamp(MAX_TITLE_WIDTH / textWidth, 0.0f, 1.0f);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(textScale, textScale, textScale);
        guiGraphics.drawString(
                font,
                this.assembledName,
                (int) ((titleX + xOffset) / textScale),
                (int) ((titleBottomY - (2 * ITEM_SCALE)) / textScale) - font.lineHeight,
                this.titleColor,
                true
        );
        guiGraphics.pose().popPose();

        int lineLength = Math.min((int) (xOffset + (font.width(this.assembledName) + 24) * textScale), BOOK_WIDTH - XM * 2);
        int fadeColor = this.titleColor & 0x00FFFFFF;
        this.screenBridge.ija$drawLine(guiGraphics, 2, titleX - 3, titleBottomY, titleX + 15, titleBottomY, fadeColor, this.titleColor);
        this.screenBridge.ija$drawLine(guiGraphics, 2, titleX + 15, titleBottomY, titleX + lineLength, titleBottomY, this.titleColor, fadeColor);
    }

    private void renderPartColumn(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        int baseX = leftPos + PART_SECTION_X;
        guiGraphics.drawString(
                font,
                Component.translatable("ui.irons_jewelry_addition.parts_header").withStyle(ChatFormatting.UNDERLINE),
                baseX,
                topPos + PART_HEADER_Y,
                0xFF2B1B17,
                false
        );

        for (int index = 0; index < this.orderedParts.size(); index++) {
            PartIngredient ingredient = this.orderedParts.get(index);
            Holder<PartDefinition> part = ingredient.part();
            Holder<MaterialDefinition> selectedMat = this.selectedMaterials.get(part);
            int rowY = topPos + PART_LIST_Y + index * PART_ROW_STEP;
            boolean hovered = isInRect(mouseX, mouseY, baseX, rowY, PART_ROW_WIDTH, PART_ROW_HEIGHT);
            boolean selected = index == this.activePartIndex && this.materialPickerOpen;

            if (selected) {
                guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                        guiGraphics, baseX, rowY, PART_ROW_WIDTH - 2, PART_ROW_HEIGHT, 0,
                        SELECTED_PART_BG, SELECTED_PART_BG, 0xDDE0CA9F, 0xEEA09172
                ));
            } else if (hovered) {
                guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                        guiGraphics, baseX, rowY, PART_ROW_WIDTH - 2, PART_ROW_HEIGHT, 0,
                        HOVER_PART_BG, HOVER_PART_BG, 0x99E0CA9F, 0x99A09172
                ));
            }

            // 绘制原版 24×24 指南书部件框及当前选中材料图标。
            int frameY = rowY + 1;
            guiGraphics.blitSprite(PART_FRAME_SPRITE, baseX + 1, frameY, 0, 24, 24);
            if (selectedMat != null) {
                CyclicItemRenderer renderer = getMaterialRenderer(selectedMat);
                if (renderer != null) {
                    renderer.renderBottomLeft(guiGraphics, baseX + 5, frameY + 20, 1.0f);
                }
            }

            // 在框右下角用小号字标注该部件所需材料数量。
            String costText = "x" + ingredient.materialCost();
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(baseX + 24 - font.width(costText) * 0.72f, frameY + 17, 250);
            guiGraphics.pose().scale(0.72f, 0.72f, 1.0f);
            guiGraphics.drawString(font, costText, 0, 0, 0xFFFFFFFF, true);
            guiGraphics.pose().popPose();

            int textX = baseX + 27;
            int textWidth = PART_ROW_WIDTH - 29;
            boolean isPrimary = this.pattern.value().partForQuality().map(holder -> holder.equals(part)).orElse(false);
            MutableComponent partTitle = Component.translatable(part.value().descriptionId());
            if (isPrimary) {
                partTitle.append(Component.literal(" ★").withStyle(ChatFormatting.GOLD));
            }
            int partTitleColor = selected ? 0xFFFFF4DC : 0xFF2B1B17;
            TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, partTitle, textX, rowY + 3, textWidth, LINE_HEIGHT, partTitleColor, 1);

            if (selectedMat != null) {
                Component matName = Component.translatable(selectedMat.value().descriptionId());
                int matColor = selected ? 0xFFFFE082 : darkenForParchment(getMaterialColor(selectedMat));
                TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, matName, textX, rowY + 14, textWidth, LINE_HEIGHT, matColor, 1);
            }

            if (hovered) {
                this.pendingTextTooltip = buildPartRowTooltip(font, ingredient, selectedMat, isPrimary);
            }
        }
    }

    private void renderRightPanel(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        int panelX = leftPos + PANEL_X;
        int panelY = topPos + PANEL_Y;
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, 0,
                PANEL_BG, PANEL_BG, PANEL_BORDER_START, PANEL_BORDER_END
        ));

        // 顶部双页签：「最终效果」与「选择材料」。
        renderTabButton(
                guiGraphics,
                font,
                leftPos + EFFECT_TAB_X,
                topPos + TAB_Y,
                TAB_WIDTH,
                TAB_HEIGHT,
                Component.translatable("ui.irons_jewelry_addition.tab_effects"),
                !this.materialPickerOpen,
                mouseX,
                mouseY
        );
        renderTabButton(
                guiGraphics,
                font,
                leftPos + MATERIAL_TAB_X,
                topPos + TAB_Y,
                TAB_WIDTH,
                TAB_HEIGHT,
                Component.translatable("ui.irons_jewelry_addition.tab_materials"),
                this.materialPickerOpen,
                mouseX,
                mouseY
        );

        if (this.materialPickerOpen) {
            renderMaterialPicker(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        } else {
            renderEffectsView(guiGraphics, font, leftPos, topPos);
        }
    }

    private void renderTabButton(
            GuiGraphics guiGraphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            Component label,
            boolean active,
            int mouseX,
            int mouseY
    ) {
        boolean hovered = isInRect(mouseX, mouseY, x, y, width, height);
        int bg = active ? 0xEE6A4F38 : (hovered ? 0xEE4F382B : 0xDD331D17);
        int borderTop = active ? 0xFFFFE58F : (hovered ? 0xFFE8D4AC : 0xFFB89E78);
        int borderBottom = active ? 0xFFCFA862 : (hovered ? 0xFFB89E78 : 0xFF7D6952);
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, x + 2, y + 2, width - 4, height - 4, 0,
                bg, bg, borderTop, borderBottom
        ));

        int maxLabelWidth = width - 8;
        int labelWidth = font.width(label);
        float scale = labelWidth > maxLabelWidth ? maxLabelWidth / (float) labelWidth : 1.0f;
        int textColor = active ? 0xFFFFF2C2 : (hovered ? 0xFFFFFFFF : 0xFFD9C7B2);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + width / 2.0f, y + (height - font.lineHeight * scale) / 2.0f + 0.5f, 0);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, label, -labelWidth / 2, 0, textColor, true);
        guiGraphics.pose().popPose();
    }

    private void renderEffectsView(GuiGraphics guiGraphics, Font font, int leftPos, int topPos) {
        int vx = leftPos + VIEWPORT_X;
        int vy = topPos + VIEWPORT_Y;
        int textWidth = VIEWPORT_WIDTH - SCROLLBAR_WIDTH - 4;
        int bulletTextWidth = textWidth - BULLET_INDENT;

        // 先精确测量内容总高度，保证与绘制完全同源。
        Component metaLine = Component.translatable(
                "ui.irons_jewelry_addition.meta_summary",
                JewelryPreviewHelper.getSlotTypeName(this.pattern),
                JewelryPreviewHelper.formatNumber(this.totalQuality)
        ).withStyle(ChatFormatting.GOLD);
        Component bonusHeader = Component.translatable("ui.irons_jewelry_addition.effects_header").withStyle(ChatFormatting.YELLOW, ChatFormatting.UNDERLINE);
        Component costHeader = Component.translatable("ui.irons_jewelry_addition.costs_header").withStyle(ChatFormatting.YELLOW, ChatFormatting.UNDERLINE);

        int totalHeight = 2;
        totalHeight += TextWrapUtil.lineCount(font, metaLine, textWidth) * LINE_HEIGHT + 4;
        totalHeight += LINE_HEIGHT + 2;
        if (this.finalBonusLines.isEmpty()) {
            totalHeight += TextWrapUtil.lineCount(font, Component.translatable("ui.irons_jewelry_addition.no_bonuses"), textWidth) * LINE_HEIGHT + 4;
        } else {
            for (Component bonusLine : this.finalBonusLines) {
                boolean subLine = isSubDetailLine(bonusLine);
                int availWidth = subLine ? bulletTextWidth - 2 : bulletTextWidth;
                totalHeight += TextWrapUtil.lineCount(font, stripLeadingSpaces(bonusLine), availWidth) * LINE_HEIGHT + 2;
            }
            totalHeight += 3;
        }
        totalHeight += LINE_HEIGHT + 2;
        for (JewelryPreviewHelper.MaterialCostSummary summary : this.costSummaries) {
            Component costLine = Component.translatable(
                    "ui.irons_jewelry_addition.cost_entry",
                    Component.translatable(summary.material().value().descriptionId()),
                    summary.totalCost()
            );
            totalHeight += TextWrapUtil.lineCount(font, costLine, bulletTextWidth) * LINE_HEIGHT + 1;
        }
        totalHeight += 4;

        this.effectMaxScrollPixels = Math.max(0, totalHeight - VIEWPORT_HEIGHT);
        this.effectScrollPixels = Mth.clamp(this.effectScrollPixels, 0, this.effectMaxScrollPixels);

        guiGraphics.enableScissor(vx, vy, vx + VIEWPORT_WIDTH - SCROLLBAR_WIDTH - 2, vy + VIEWPORT_HEIGHT);
        int cursorY = vy + 2 - this.effectScrollPixels;

        cursorY += TextWrapUtil.drawWrapped(guiGraphics, font, metaLine, vx + 1, cursorY, textWidth, LINE_HEIGHT, 0xFFFFD54F, Integer.MAX_VALUE) * LINE_HEIGHT + 4;

        guiGraphics.drawString(font, bonusHeader, vx + 1, cursorY, 0xFFFFE58F, true);
        cursorY += LINE_HEIGHT + 2;
        if (this.finalBonusLines.isEmpty()) {
            Component empty = Component.translatable("ui.irons_jewelry_addition.no_bonuses").withStyle(ChatFormatting.GRAY);
            cursorY += TextWrapUtil.drawWrapped(guiGraphics, font, empty, vx + 1, cursorY, textWidth, LINE_HEIGHT, 0xFFBBBBBB, Integer.MAX_VALUE) * LINE_HEIGHT + 4;
        } else {
            for (Component bonusLine : this.finalBonusLines) {
                boolean subLine = isSubDetailLine(bonusLine);
                Component displayLine = stripLeadingSpaces(bonusLine);
                if (subLine) {
                    int lines = TextWrapUtil.drawWrapped(guiGraphics, font, displayLine, vx + 1 + BULLET_INDENT + 2, cursorY, bulletTextWidth - 2, LINE_HEIGHT, 0xFFE6E6E6, Integer.MAX_VALUE);
                    cursorY += lines * LINE_HEIGHT + 2;
                } else {
                    guiGraphics.drawString(font, "•", vx + 1, cursorY, 0xFFE0CA9F, false);
                    int lines = TextWrapUtil.drawWrapped(guiGraphics, font, displayLine, vx + 1 + BULLET_INDENT, cursorY, bulletTextWidth, LINE_HEIGHT, 0xFFFFFFFF, Integer.MAX_VALUE);
                    cursorY += lines * LINE_HEIGHT + 2;
                }
            }
            cursorY += 3;
        }

        guiGraphics.drawString(font, costHeader, vx + 1, cursorY, 0xFFFFE58F, true);
        cursorY += LINE_HEIGHT + 2;
        for (JewelryPreviewHelper.MaterialCostSummary summary : this.costSummaries) {
            Component costLine = Component.translatable(
                    "ui.irons_jewelry_addition.cost_entry",
                    Component.translatable(summary.material().value().descriptionId()).withColor(brightenForDarkPanel(getMaterialColor(summary.material()))),
                    summary.totalCost()
            ).withStyle(ChatFormatting.GRAY);
            guiGraphics.drawString(font, "•", vx + 1, cursorY, 0xFFE0CA9F, false);
            int lines = TextWrapUtil.drawWrapped(guiGraphics, font, costLine, vx + 1 + BULLET_INDENT, cursorY, bulletTextWidth, LINE_HEIGHT, 0xFFE6E6E6, Integer.MAX_VALUE);
            cursorY += lines * LINE_HEIGHT + 1;
        }
        guiGraphics.disableScissor();

        renderScrollbar(guiGraphics, leftPos + SCROLLBAR_X, vy, VIEWPORT_HEIGHT, this.effectScrollPixels, this.effectMaxScrollPixels);
    }

    private void renderMaterialPicker(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        if (this.orderedParts.isEmpty()) {
            return;
        }
        this.activePartIndex = Mth.clamp(this.activePartIndex, 0, this.orderedParts.size() - 1);
        PartIngredient activeIngredient = this.orderedParts.get(this.activePartIndex);
        Holder<PartDefinition> activePart = activeIngredient.part();
        List<Holder<MaterialDefinition>> allowed = this.allowedMaterialsByPart.getOrDefault(activePart, List.of());
        Holder<MaterialDefinition> currentSelected = this.selectedMaterials.get(activePart);

        int vx = leftPos + VIEWPORT_X;
        int vy = topPos + VIEWPORT_Y;
        Component pickerHeader = Component.translatable(
                "ui.irons_jewelry_addition.picker_header",
                Component.translatable(activePart.value().descriptionId()),
                allowed.size()
        );
        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, pickerHeader, vx + 1, vy + 1, VIEWPORT_WIDTH - 2, LINE_HEIGHT, 0xFFFFE58F, 1);

        int totalRows = (allowed.size() + MATERIAL_GRID_COLS - 1) / MATERIAL_GRID_COLS;
        int maxScrollRow = Math.max(0, totalRows - MATERIAL_GRID_VISIBLE_ROWS);
        this.materialScrollRow = Mth.clamp(this.materialScrollRow, 0, maxScrollRow);

        int gridX = vx + 1;
        int gridY = topPos + MATERIAL_GRID_Y;
        Holder<MaterialDefinition> hoveredMaterial = null;

        int startIndex = this.materialScrollRow * MATERIAL_GRID_COLS;
        int maxCells = MATERIAL_GRID_VISIBLE_ROWS * MATERIAL_GRID_COLS;
        for (int offset = 0; offset < maxCells; offset++) {
            int dataIndex = startIndex + offset;
            if (dataIndex >= allowed.size()) {
                break;
            }
            Holder<MaterialDefinition> candidate = allowed.get(dataIndex);
            int col = offset % MATERIAL_GRID_COLS;
            int row = offset / MATERIAL_GRID_COLS;
            int cellX = gridX + col * MATERIAL_CELL_STEP;
            int cellY = gridY + row * MATERIAL_CELL_STEP;
            boolean isSelected = candidate.equals(currentSelected);
            boolean isHovered = isInRect(mouseX, mouseY, cellX, cellY, MATERIAL_CELL_SIZE, MATERIAL_CELL_SIZE);

            ResourceLocation slotSprite = isSelected
                    ? RECIPE_SELECTED_SPRITE
                    : (isHovered ? RECIPE_HOVER_SPRITE : INPUT_SLOT_SPRITE);
            guiGraphics.blitSprite(slotSprite, cellX, cellY, MATERIAL_CELL_SIZE, MATERIAL_CELL_SIZE);

            CyclicItemRenderer renderer = getMaterialRenderer(candidate);
            if (renderer != null) {
                renderer.renderBottomLeft(guiGraphics, cellX + 1, cellY + 17, 1.0f);
            }
            if (isHovered) {
                hoveredMaterial = candidate;
                List<Component> rawTooltip = JewelryPreviewHelper.buildMaterialCellTooltip(
                        this.pattern,
                        activeIngredient,
                        candidate,
                        getMaterialColor(candidate)
                );
                this.pendingTextTooltip = splitTooltipComponents(font, rawTooltip, 210);
            }
        }

        renderScrollbar(guiGraphics, leftPos + SCROLLBAR_X, gridY, MATERIAL_GRID_HEIGHT - 1, this.materialScrollRow, maxScrollRow);

        // 网格下方展示当前悬停（或已选）材料的品质与部件效果速览。
        Holder<MaterialDefinition> previewMat = hoveredMaterial != null ? hoveredMaterial : currentSelected;
        if (previewMat != null) {
            int summaryY = topPos + MATERIAL_SUMMARY_Y;
            Component summaryTitle = Component.translatable(
                    "ui.irons_jewelry_addition.picker_summary_title",
                    Component.translatable(previewMat.value().descriptionId()).withColor(brightenForDarkPanel(getMaterialColor(previewMat))),
                    JewelryPreviewHelper.formatNumber(previewMat.value().quality())
            );
            TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, summaryTitle, vx + 1, summaryY, VIEWPORT_WIDTH - 2, LINE_HEIGHT, 0xFFFFD54F, 1);

            Component summaryBonus = JewelryPreviewHelper.describeMaterialForPart(this.pattern, activeIngredient, previewMat);
            TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, summaryBonus, vx + 1, summaryY + 10, VIEWPORT_WIDTH - 2, LINE_HEIGHT, 0xFFE6E6E6, 1);
        }
    }

    private void renderFooterControls(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        int btnX = leftPos + RESET_BTN_X;
        int btnY = topPos + RESET_BTN_Y;
        boolean hovered = isInRect(mouseX, mouseY, btnX, btnY, RESET_BTN_WIDTH, RESET_BTN_HEIGHT);
        int bg = hovered ? 0xEE59402F : 0xDD38221A;
        int borderTop = hovered ? 0xFFFFE58F : 0xFFE0CA9F;
        int borderBottom = hovered ? 0xFFCFA862 : 0xFFA09172;
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, btnX + 2, btnY + 2, RESET_BTN_WIDTH - 4, RESET_BTN_HEIGHT - 4, 0,
                bg, bg, borderTop, borderBottom
        ));

        Component resetLabel = Component.translatable("ui.irons_jewelry_addition.reset_button");
        int labelWidth = font.width(resetLabel);
        float scale = labelWidth > RESET_BTN_WIDTH - 8 ? (RESET_BTN_WIDTH - 8) / (float) labelWidth : 1.0f;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(btnX + RESET_BTN_WIDTH / 2.0f, btnY + (RESET_BTN_HEIGHT - font.lineHeight * scale) / 2.0f + 0.5f, 0);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, resetLabel, -labelWidth / 2, 0, hovered ? 0xFFFFE58F : 0xFFF3E7D3, true);
        guiGraphics.pose().popPose();

        Component hint = Component.translatable("ui.irons_jewelry_addition.scroll_hint");
        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, hint, leftPos + 71, topPos + 187, 102, LINE_HEIGHT, 0xFF6B5449, 1);
    }

    private void renderScrollbar(GuiGraphics guiGraphics, int x, int y, int trackHeight, int current, int max) {
        if (max <= 0) {
            guiGraphics.blitSprite(SCROLLER_DISABLED_SPRITE, x, y, SCROLLBAR_WIDTH, Math.min(SCROLLBAR_THUMB_HEIGHT, trackHeight));
            return;
        }
        int thumbHeight = Math.min(SCROLLBAR_THUMB_HEIGHT, trackHeight);
        int travel = Math.max(1, trackHeight - thumbHeight);
        int thumbY = y + Math.round((current / (float) max) * travel);
        guiGraphics.blitSprite(SCROLLER_SPRITE, x, thumbY, SCROLLBAR_WIDTH, thumbHeight);
    }

    @Override
    public boolean ija$handleMouseClicked(double mouseX, double mouseY, int button) {
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // 1. 左侧部件行点击：左键打开/切换该部件的选材面板，右键直接切回最终效果页。
        int partBaseX = leftPos + PART_SECTION_X;
        for (int index = 0; index < this.orderedParts.size(); index++) {
            int rowY = topPos + PART_LIST_Y + index * PART_ROW_STEP;
            if (isInRect(mx, my, partBaseX, rowY, PART_ROW_WIDTH, PART_ROW_HEIGHT)) {
                if (button == 1) {
                    this.materialPickerOpen = false;
                } else if (this.materialPickerOpen && this.activePartIndex == index) {
                    this.materialPickerOpen = false;
                } else {
                    this.activePartIndex = index;
                    this.materialPickerOpen = true;
                    this.materialScrollRow = 0;
                }
                playClickSound();
                return true;
            }
        }

        // 2. 右侧页签切换。
        if (button == 0 && isInRect(mx, my, leftPos + EFFECT_TAB_X, topPos + TAB_Y, TAB_WIDTH, TAB_HEIGHT)) {
            this.materialPickerOpen = false;
            playClickSound();
            return true;
        }
        if (button == 0 && isInRect(mx, my, leftPos + MATERIAL_TAB_X, topPos + TAB_Y, TAB_WIDTH, TAB_HEIGHT)) {
            this.materialPickerOpen = true;
            playClickSound();
            return true;
        }

        // 3. 左下角重置默认材料按钮。
        if (button == 0 && isInRect(mx, my, leftPos + RESET_BTN_X, topPos + RESET_BTN_Y, RESET_BTN_WIDTH, RESET_BTN_HEIGHT)) {
            if (Minecraft.getInstance().level != null) {
                resetToDefaultMaterials(Minecraft.getInstance().level.registryAccess());
                playClickSound();
            }
            return true;
        }

        // 4. 右侧滚动条点击拖拽。
        if (button == 0) {
            int barX = leftPos + SCROLLBAR_X;
            int barY = this.materialPickerOpen ? topPos + MATERIAL_GRID_Y : topPos + VIEWPORT_Y;
            int barHeight = this.materialPickerOpen ? MATERIAL_GRID_HEIGHT - 1 : VIEWPORT_HEIGHT;
            if (isInRect(mx, my, barX - 1, barY, SCROLLBAR_WIDTH + 2, barHeight)) {
                this.draggingScrollbar = true;
                updateScrollFromMouseY(my, barY, barHeight);
                return true;
            }
        }

        // 5. 材料网格格子点击：立即装配所选材料并实时刷新成品。
        if (button == 0 && this.materialPickerOpen && !this.orderedParts.isEmpty()) {
            PartIngredient activeIngredient = this.orderedParts.get(this.activePartIndex);
            Holder<PartDefinition> activePart = activeIngredient.part();
            List<Holder<MaterialDefinition>> allowed = this.allowedMaterialsByPart.getOrDefault(activePart, List.of());
            int gridX = leftPos + VIEWPORT_X + 1;
            int gridY = topPos + MATERIAL_GRID_Y;
            int startIndex = this.materialScrollRow * MATERIAL_GRID_COLS;
            int maxCells = MATERIAL_GRID_VISIBLE_ROWS * MATERIAL_GRID_COLS;
            for (int offset = 0; offset < maxCells; offset++) {
                int dataIndex = startIndex + offset;
                if (dataIndex >= allowed.size()) {
                    break;
                }
                int col = offset % MATERIAL_GRID_COLS;
                int row = offset / MATERIAL_GRID_COLS;
                int cellX = gridX + col * MATERIAL_CELL_STEP;
                int cellY = gridY + row * MATERIAL_CELL_STEP;
                if (isInRect(mx, my, cellX, cellY, MATERIAL_CELL_SIZE, MATERIAL_CELL_SIZE)) {
                    this.selectedMaterials.put(activePart, allowed.get(dataIndex));
                    rebuildPreview();
                    playClickSound();
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public boolean ija$handleMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();
        int mx = (int) mouseX;
        int my = (int) mouseY;
        int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
        if (delta == 0) {
            return false;
        }

        // 1. 鼠标悬停左侧部件行时：直接滚轮循环切换该部件的合法材料，不翻书页。
        int partBaseX = leftPos + PART_SECTION_X;
        for (int index = 0; index < this.orderedParts.size(); index++) {
            int rowY = topPos + PART_LIST_Y + index * PART_ROW_STEP;
            if (isInRect(mx, my, partBaseX, rowY, PART_ROW_WIDTH, PART_ROW_HEIGHT)) {
                cyclePartMaterial(index, delta);
                return true;
            }
        }

        // 2. 鼠标悬停右侧面板内时：滚动当前页签列表，不误翻书页。
        if (isInRect(mx, my, leftPos + PANEL_X, topPos + PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT)) {
            if (this.materialPickerOpen) {
                if (!this.orderedParts.isEmpty()) {
                    Holder<PartDefinition> activePart = this.orderedParts.get(this.activePartIndex).part();
                    List<Holder<MaterialDefinition>> allowed = this.allowedMaterialsByPart.getOrDefault(activePart, List.of());
                    int totalRows = (allowed.size() + MATERIAL_GRID_COLS - 1) / MATERIAL_GRID_COLS;
                    int maxRow = Math.max(0, totalRows - MATERIAL_GRID_VISIBLE_ROWS);
                    this.materialScrollRow = Mth.clamp(this.materialScrollRow + delta, 0, maxRow);
                }
            } else {
                this.effectScrollPixels = Mth.clamp(this.effectScrollPixels + delta * 14, 0, this.effectMaxScrollPixels);
            }
            return true;
        }

        return false;
    }

    @Override
    public boolean ija$handleMouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.draggingScrollbar || button != 0) {
            return false;
        }
        int topPos = this.screenBridge.ija$getTopPos();
        int barY = this.materialPickerOpen ? topPos + MATERIAL_GRID_Y : topPos + VIEWPORT_Y;
        int barHeight = this.materialPickerOpen ? MATERIAL_GRID_HEIGHT - 1 : VIEWPORT_HEIGHT;
        updateScrollFromMouseY((int) mouseY, barY, barHeight);
        return true;
    }

    @Override
    public boolean ija$handleMouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
        }
        return false;
    }

    private void updateScrollFromMouseY(int mouseY, int trackY, int trackHeight) {
        int thumbHeight = Math.min(SCROLLBAR_THUMB_HEIGHT, trackHeight);
        int travel = Math.max(1, trackHeight - thumbHeight);
        float ratio = Mth.clamp((mouseY - trackY - thumbHeight / 2.0f) / (float) travel, 0.0f, 1.0f);
        if (this.materialPickerOpen && !this.orderedParts.isEmpty()) {
            Holder<PartDefinition> activePart = this.orderedParts.get(this.activePartIndex).part();
            List<Holder<MaterialDefinition>> allowed = this.allowedMaterialsByPart.getOrDefault(activePart, List.of());
            int totalRows = (allowed.size() + MATERIAL_GRID_COLS - 1) / MATERIAL_GRID_COLS;
            int maxRow = Math.max(0, totalRows - MATERIAL_GRID_VISIBLE_ROWS);
            this.materialScrollRow = Math.round(ratio * maxRow);
        } else {
            this.effectScrollPixels = Math.round(ratio * this.effectMaxScrollPixels);
        }
    }

    private void cyclePartMaterial(int partIndex, int delta) {
        Holder<PartDefinition> part = this.orderedParts.get(partIndex).part();
        List<Holder<MaterialDefinition>> allowed = this.allowedMaterialsByPart.getOrDefault(part, List.of());
        if (allowed.size() <= 1) {
            return;
        }
        Holder<MaterialDefinition> current = this.selectedMaterials.get(part);
        int currentIdx = Math.max(0, allowed.indexOf(current));
        int nextIdx = Math.floorMod(currentIdx + delta, allowed.size());
        this.activePartIndex = partIndex;
        this.selectedMaterials.put(part, allowed.get(nextIdx));
        rebuildPreview();
        playClickSound();
    }

    private List<FormattedCharSequence> buildPartRowTooltip(
            Font font,
            PartIngredient ingredient,
            @Nullable Holder<MaterialDefinition> selectedMat,
            boolean isPrimary
    ) {
        List<Component> lines = new ArrayList<>();
        MutableComponent header = Component.translatable(ingredient.part().value().descriptionId()).withStyle(ChatFormatting.YELLOW);
        if (isPrimary) {
            header.append(Component.literal(" ")).append(Component.translatable("ui.irons_jewelry_addition.primary_badge").withStyle(ChatFormatting.GOLD));
        }
        lines.add(header);
        lines.add(Component.translatable("ui.irons_jewelry_addition.part_cost_tooltip", ingredient.materialCost()).withStyle(ChatFormatting.GRAY));
        if (selectedMat != null) {
            lines.add(Component.translatable(
                    "ui.irons_jewelry_addition.part_selected_tooltip",
                    Component.translatable(selectedMat.value().descriptionId()).withColor(getMaterialColor(selectedMat))
            ).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(
                    "ui.irons_jewelry_addition.tooltip_part_effect",
                    JewelryPreviewHelper.describeMaterialForPart(this.pattern, ingredient, selectedMat)
            ).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("ui.irons_jewelry_addition.part_click_hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        return splitTooltipComponents(font, lines, 210);
    }

    private static List<FormattedCharSequence> splitTooltipComponents(Font font, List<Component> lines, int maxWidth) {
        List<FormattedCharSequence> result = new ArrayList<>();
        for (Component line : lines) {
            result.addAll(TextWrapUtil.split(font, line, maxWidth));
        }
        return result;
    }

    // 提亮偏暗的材料主题色，确保下界合金、青金石等深色系材料在深棕底面板中清晰可见。
    private static int brightenForDarkPanel(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        if (max < 170) {
            float factor = max > 0 ? 170.0f / max : 1.0f;
            r = Math.min(255, Math.round(r * factor + 28));
            g = Math.min(255, Math.round(g * factor + 28));
            b = Math.min(255, Math.round(b * factor + 28));
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // 识别原模组以空格缩进表达的附属子行（如触发效果的冷却时间行）。
    private static boolean isSubDetailLine(Component component) {
        String raw = component.getString();
        return raw.startsWith(" ");
    }

    // 仅在原文本含前导空格时去除前导空格并保留原本样式。
    private static Component stripLeadingSpaces(Component component) {
        String raw = component.getString();
        if (!raw.startsWith(" ")) {
            return component;
        }
        String trimmed = raw.stripLeading();
        if (component.getSiblings().isEmpty()) {
            return Component.literal(trimmed).setStyle(component.getStyle());
        }
        // 保留子组件颜色（如冷却时间值的高亮样式），仅裁剪首个前导空白段。
        MutableComponent rebuilt = Component.empty().setStyle(component.getStyle());
        boolean stripped = false;
        for (Component sibling : component.getSiblings()) {
            if (!stripped) {
                String s = sibling.getString();
                if (s.isBlank()) {
                    continue;
                }
                if (s.startsWith(" ")) {
                    rebuilt.append(Component.literal(s.stripLeading()).setStyle(sibling.getStyle()));
                    stripped = true;
                    continue;
                }
                stripped = true;
            }
            rebuilt.append(sibling);
        }
        return rebuilt.getString().isBlank() ? Component.literal(trimmed).setStyle(component.getStyle()) : rebuilt;
    }

    // 将亮色材料主题色压暗，保证在浅色羊皮纸背景上依然清晰易读。
    private static int darkenForParchment(int color) {
        int r = (int) (((color >> 16) & 0xFF) * 0.62f);
        int g = (int) (((color >> 8) & 0xFF) * 0.62f);
        int b = (int) ((color & 0xFF) * 0.62f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static boolean isInRect(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0f));
    }
}
