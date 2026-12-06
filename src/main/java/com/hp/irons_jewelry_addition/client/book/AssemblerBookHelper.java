package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.GuideBookState;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import io.redspace.ironsjewelry.item.book.buttons.TextButton;
import io.redspace.ironsjewelry.registry.IronsJewelryRegistries;
import io.redspace.ironsjewelry.registry.ItemRegistry;
import io.redspace.ironsjewelry.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// 指南书「蓝图预组装」章节装配器及原版 Patterns 详情页快捷跳转按钮绘制/点击处理。
public final class AssemblerBookHelper {
    private static final int BOOK_WIDTH = 267;
    private static final int BOOK_HEIGHT = 210;
    private static final int XM = 15;
    private static final int YM = 15;

    private static final int JUMP_BTN_X = 13;
    private static final int JUMP_BTN_Y = 183;
    private static final int JUMP_BTN_WIDTH = 86;
    private static final int JUMP_BTN_HEIGHT = 15;

    private AssemblerBookHelper() {
    }

    // 在原版指南书状态构建完成后，追加「蓝图预组装」目录页与各蓝图预组装页，并在主目录加入入口按钮。
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static GuideBookState appendAssemblerSection(
            GuideBookScreen ownerScreen,
            GuideBookScreenBridge screenBridge,
            GuideBookState originalState
    ) {
        if (Minecraft.getInstance().level == null) {
            return originalState;
        }
        var patternRegistry = IronsJewelryRegistries.patternRegistry(Minecraft.getInstance().level.registryAccess());
        List<Holder.Reference<PatternDefinition>> sortedPatterns = patternRegistry.holders()
                .sorted(Comparator.comparing(holder -> Component.translatable(holder.value().descriptionId()).getString()))
                .toList();
        if (sortedPatterns.isEmpty()) {
            return originalState;
        }

        // 1. 为所有已注册蓝图创建独立的预组装页面并登记索引，供原版 Patterns 详情页一键跳转。
        List<PatternAssemblerPage> assemblerPages = new ArrayList<>(sortedPatterns.size());
        for (Holder.Reference<PatternDefinition> holder : sortedPatterns) {
            PatternAssemblerPage page = new PatternAssemblerPage(ownerScreen, screenBridge, holder);
            assemblerPages.add(page);
            screenBridge.ija$registerAssemblerPage(holder.key().location(), page);
        }

        // 2. 完全复用原版指南书的 Patterns 目录网格布局，生成「蓝图预组装」类型选择页。
        List<Function<GuideBookScreen.TableOfContentsPage.EntryPreparation, GuideBookButton>> tocEntries = new ArrayList<>(assemblerPages.size());
        for (PatternAssemblerPage page : assemblerPages) {
            Holder<PatternDefinition> pattern = page.getPattern();
            ItemStack icon = page.getTocIconStack();
            List<ItemStack> icons = icon.isEmpty() ? List.of() : List.of(icon);
            tocEntries.add(prep -> new TextButton(
                    prep.x(),
                    prep.y(),
                    prep.width(),
                    prep.height(),
                    Component.translatable(pattern.value().descriptionId()),
                    0xFF000000,
                    ChatFormatting.YELLOW.getColor(),
                    icons,
                    state -> ((GuideBookStateBridge) state).ija$navigateToObject(page)
            ));
        }
        List<GuideBookScreen.TableOfContentsPage> tocPages = screenBridge.ija$createTableOfContentsPages(
                Component.translatable("ui.irons_jewelry_addition.guide_book.assembler_title"),
                tocEntries,
                75
        );

        List sectionPages = new ArrayList(tocPages.size() + assemblerPages.size());
        sectionPages.addAll(tocPages);
        sectionPages.addAll(assemblerPages);

        // 3. 收集原版 Materials 与 Patterns 详情页引用，构建「筛选与排序」双页签页面。
        List<GuideBookState.BookSection> originalSections = ((GuideBookStateBridge) originalState).ija$getSections();
        Map<ResourceLocation, Object> materialPagesById = new LinkedHashMap<>();
        Map<ResourceLocation, Object> vanillaPatternPagesById = new LinkedHashMap<>();
        for (GuideBookState.BookSection section : originalSections) {
            for (Object page : section.pages()) {
                if (page instanceof MaterialPageBridge matBridge && matBridge.ija$getMaterial().unwrapKey().isPresent()) {
                    materialPagesById.put(matBridge.ija$getMaterial().unwrapKey().get().location(), page);
                } else if (page instanceof PatternPageBridge patBridge && patBridge.ija$getPattern().unwrapKey().isPresent()) {
                    vanillaPatternPagesById.put(patBridge.ija$getPattern().unwrapKey().get().location(), page);
                }
            }
        }
        List<Holder<MaterialDefinition>> enabledMaterials = Utils.getEnabledMaterials(Minecraft.getInstance().level.registryAccess());
        CatalogFilterPage filterPage = new CatalogFilterPage(
                ownerScreen,
                screenBridge,
                enabledMaterials,
                materialPagesById,
                assemblerPages,
                vanillaPatternPagesById
        );

        // 4. 在主目录（Table of Contents）依次追加「蓝图预组装」与「筛选与排序」入口按钮。
        if (!originalSections.isEmpty() && !tocPages.isEmpty()) {
            List<?> masterPages = originalSections.get(0).pages();
            if (!masterPages.isEmpty() && masterPages.get(masterPages.size() - 1) instanceof TableOfContentsPageBridge masterToc) {
                List<GuideBookButton> entries = masterToc.ija$getEntries();
                GuideBookScreen.TableOfContentsPage targetFirstPage = tocPages.get(0);
                appendMasterTocEntry(
                        entries,
                        Component.translatable("ui.irons_jewelry_addition.guide_book.assembler_entry"),
                        ItemRegistry.JEWELCRAFTING_STATION_BLOCK_ITEM.get().getDefaultInstance(),
                        targetFirstPage
                );
                appendMasterTocEntry(
                        entries,
                        Component.translatable("ui.irons_jewelry_addition.guide_book.filter_entry"),
                        Items.SPYGLASS.getDefaultInstance(),
                        filterPage
                );
            }
        }

        List filterSectionPages = new ArrayList(1);
        filterSectionPages.add(filterPage);

        List<GuideBookState.BookSection> updatedSections = new ArrayList<>(originalSections.size() + 2);
        updatedSections.addAll(originalSections);
        updatedSections.add(new GuideBookState.BookSection(sectionPages));
        updatedSections.add(new GuideBookState.BookSection(filterSectionPages));
        return new GuideBookState(updatedSections);
    }

    private static void appendMasterTocEntry(
            List<GuideBookButton> entries,
            Component label,
            ItemStack icon,
            Object targetPage
    ) {
        int nextIndex = entries.size();
        int startingY = YM / 2 + 32 + 10;
        int availableHeight = BOOK_HEIGHT - startingY - YM * 2;
        int entryHeight = 16;
        int yStep = entryHeight + 1;
        int maxPerColumn = Math.max(1, (availableHeight - entryHeight) / yStep + 1);
        int col = nextIndex / maxPerColumn;
        int row = nextIndex % maxPerColumn;
        int xMargin = Math.max(3, (BOOK_WIDTH - XM * 2 - 75 * 3) / 2 - 1);
        int entryX = XM + col * (75 + xMargin);
        int entryY = startingY + row * yStep;
        int entryWidth = nextIndex < maxPerColumn ? 120 : 75;
        entries.add(new TextButton(
                entryX,
                entryY,
                entryWidth,
                entryHeight,
                label,
                0xFF000000,
                ChatFormatting.YELLOW.getColor(),
                List.of(icon),
                state -> ((GuideBookStateBridge) state).ija$navigateToObject(targetPage)
        ));
    }

    // 在原版 Patterns 蓝图详情页左下角绘制快捷跳转按钮。
    public static void renderPatternJumpButton(
            GuiGraphics guiGraphics,
            GuideBookScreenBridge screenBridge,
            PatternPageBridge patternPage,
            int mouseX,
            int mouseY
    ) {
        if (screenBridge.ija$getAssemblerPage(patternPage.ija$getPattern()) == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int x = screenBridge.ija$getLeftPos() + JUMP_BTN_X;
        int y = screenBridge.ija$getTopPos() + JUMP_BTN_Y;
        boolean hovered = isInRect(mouseX, mouseY, x, y, JUMP_BTN_WIDTH, JUMP_BTN_HEIGHT);
        int bg = hovered ? 0xEE59402F : 0xDD38221A;
        int borderTop = hovered ? 0xFFFFE58F : 0xFFE0CA9F;
        int borderBottom = hovered ? 0xFFCFA862 : 0xFFA09172;
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, x + 2, y + 2, JUMP_BTN_WIDTH - 4, JUMP_BTN_HEIGHT - 4, 0,
                bg, bg, borderTop, borderBottom
        ));

        // 左侧绘制微缩饰品台图标，右侧居中显示按钮文字。
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + 3, y + 2, 0);
        guiGraphics.pose().scale(0.68f, 0.68f, 1.0f);
        guiGraphics.renderItem(ItemRegistry.JEWELCRAFTING_STATION_BLOCK_ITEM.get().getDefaultInstance(), 0, 0);
        guiGraphics.pose().popPose();

        Component label = Component.translatable("ui.irons_jewelry_addition.pattern_jump_button");
        int textAreaX = x + 16;
        int textAreaWidth = JUMP_BTN_WIDTH - 19;
        int labelWidth = font.width(label);
        float scale = labelWidth > textAreaWidth ? textAreaWidth / (float) labelWidth : 1.0f;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textAreaX + textAreaWidth / 2.0f, y + (JUMP_BTN_HEIGHT - font.lineHeight * scale) / 2.0f + 0.5f, 0);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, label, -labelWidth / 2, 0, hovered ? 0xFFFFE58F : 0xFFF3E7D3, true);
        guiGraphics.pose().popPose();
    }

    // 处理原版 Patterns 蓝图详情页左下角快捷跳转按钮点击，直接跳转到对应蓝图的预组装页。
    public static boolean handlePatternJumpClick(
            GuideBookScreenBridge screenBridge,
            PatternPageBridge patternPage,
            double mouseX,
            double mouseY,
            int button
    ) {
        if (button != 0) {
            return false;
        }
        PatternAssemblerPage target = screenBridge.ija$getAssemblerPage(patternPage.ija$getPattern());
        if (target == null) {
            return false;
        }
        int x = screenBridge.ija$getLeftPos() + JUMP_BTN_X;
        int y = screenBridge.ija$getTopPos() + JUMP_BTN_Y;
        if (!isInRect((int) mouseX, (int) mouseY, x, y, JUMP_BTN_WIDTH, JUMP_BTN_HEIGHT)) {
            return false;
        }
        GuideBookState state = screenBridge.ija$getBookState();
        if (state instanceof GuideBookStateBridge stateBridge && stateBridge.ija$navigateToObject(target)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
            return true;
        }
        return false;
    }

    private static boolean isInRect(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
}
