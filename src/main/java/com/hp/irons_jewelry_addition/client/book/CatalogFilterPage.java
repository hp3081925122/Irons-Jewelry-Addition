package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.IronsJewelry;
import io.redspace.ironsjewelry.core.MaterialModifierDataHandler;
import io.redspace.ironsjewelry.core.bonuses.BonusType;
import io.redspace.ironsjewelry.core.data.Bonus;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.core.parameters.IBonusParameterType;
import io.redspace.ironsjewelry.item.book.CyclicItemRenderer;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.GuideBookState;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import io.redspace.ironsjewelry.registry.BonusTypeRegistry;
import io.redspace.ironsjewelry.registry.IronsJewelryRegistries;
import io.redspace.ironsjewelry.registry.ParameterTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Tuple;
import net.minecraft.world.item.ItemStack;
import org.hp.hpslib.render.TextWrapUtil;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// 指南书「筛选与排序」双页签页面：支持材料与蓝图的关键字搜索、分类/词条多维筛选、多指标升降序排序及点击直达详情/预组装页。
public class CatalogFilterPage extends GuideBookScreen.TableOfContentsPage implements AssemblerInteractivePage {
    private static final TagKey<MaterialDefinition> TAG_METAL = TagKey.create(IronsJewelryRegistries.Keys.MATERIAL_REGISTRY_KEY, IronsJewelry.id("metal"));
    private static final TagKey<MaterialDefinition> TAG_GEM = TagKey.create(IronsJewelryRegistries.Keys.MATERIAL_REGISTRY_KEY, IronsJewelry.id("gem"));

    // 顶部双页签 + 搜索框坐标（书页宽 267、高 210，左右安全边界 x=13..254）
    private static final int CONTENT_X = 13;
    private static final int CONTENT_RIGHT = 254;
    private static final int CONTENT_WIDTH = CONTENT_RIGHT - CONTENT_X;

    private static final int TOP_ROW_Y = 13;
    private static final int TOP_ROW_H = 15;
    private static final int MAT_TAB_X = CONTENT_X;
    private static final int PAT_TAB_X = CONTENT_X + 46;
    private static final int MODE_TAB_W = 44;
    private static final int SEARCH_X = CONTENT_X + 94;
    private static final int SEARCH_W = CONTENT_RIGHT - SEARCH_X;
    private static final int SEARCH_CLEAR_W = 13;

    // 筛选与排序两行控件坐标
    private static final int FILTER_ROW1_Y = 31;
    private static final int FILTER_ROW2_Y = 47;
    private static final int CHIP_H = 14;
    private static final int SORT_FIELD_X = CONTENT_X + 106;
    private static final int SORT_FIELD_W = 88;
    private static final int SORT_DIR_X = SORT_FIELD_X + SORT_FIELD_W + 3;
    private static final int SORT_DIR_W = CONTENT_RIGHT - SORT_DIR_X;

    // 结果滚动列表面板坐标（y=64..180，底部留足空间避免挡住原版翻页按钮 x=180..257）
    private static final int LIST_X = CONTENT_X;
    private static final int LIST_Y = 64;
    private static final int LIST_W = CONTENT_WIDTH;
    private static final int LIST_H = 116;
    private static final int SCROLLBAR_W = 6;
    private static final int SCROLLBAR_THUMB_H = 24;
    private static final int SCROLLBAR_X = LIST_X + LIST_W - SCROLLBAR_W - 3;
    private static final int SCROLLBAR_Y = LIST_Y + 3;
    private static final int SCROLLBAR_TRACK_H = LIST_H - 6;

    private static final int VISIBLE_ROWS = 5;
    private static final int ROW_X = LIST_X + 4;
    private static final int ROW_Y_START = LIST_Y + 3;
    private static final int ROW_W = LIST_W - SCROLLBAR_W - 10;
    private static final int ROW_H = 21;
    private static final int ROW_STEP = 22;

    // 底部重置按钮与统计文字（左下安全区 x=13..172）
    private static final int RESET_X = CONTENT_X;
    private static final int RESET_Y = 183;
    private static final int RESET_W = 44;
    private static final int RESET_H = 15;
    private static final int COUNT_X = RESET_X + RESET_W + 6;
    private static final int COUNT_Y = 187;
    private static final int COUNT_W = 110;

    private static final int PANEL_BG = 0xDD260F0C;
    private static final int PANEL_BORDER_TOP = 0xFFE0CA9F;
    private static final int PANEL_BORDER_BOTTOM = 0xFFA09172;
    private static final int ROW_BG = 0x88351A13;
    private static final int ROW_BG_HOVER = 0xCC553123;

    private static final ResourceLocation SCROLLER_SPRITE = IronsJewelry.id("jewelcrafting_station/scroller");
    private static final ResourceLocation SCROLLER_DISABLED_SPRITE = IronsJewelry.id("jewelcrafting_station/scroller_disabled");

    private enum FilterMode {
        MATERIALS,
        PATTERNS
    }

    private enum MaterialCategory {
        ALL,
        METAL,
        GEM
    }

    private enum MaterialParamFilter {
        ALL,
        ATTRIBUTE,
        ACTION,
        POSITIVE_EFFECT,
        NEGATIVE_EFFECT
    }

    private enum MaterialSort {
        QUALITY,
        NAME,
        BONUS_COUNT
    }

    private enum PatternSlotFilter {
        ALL,
        RING,
        NECKLACE
    }

    private enum PatternUnlockFilter {
        ALL,
        DEFAULT_UNLOCKED,
        SCROLL_REQUIRED
    }

    private enum PatternBonusFilter {
        ALL,
        ATTRIBUTE,
        TRIGGER,
        EFFECT,
        UTILITY
    }

    private enum PatternSort {
        QUALITY_MULT,
        NAME,
        TOTAL_COST
    }

    private record MaterialRecord(
            Holder<MaterialDefinition> holder,
            @Nullable Object targetPage,
            String displayName,
            String searchHaystack,
            String summaryLine,
            int textColor,
            double quality,
            boolean isMetal,
            boolean isGem,
            int bonusCount,
            Set<IBonusParameterType<?>> paramTypes,
            @Nullable CyclicItemRenderer iconRenderer,
            List<Component> tooltipLines
    ) {
    }

    private record PatternRecord(
            Holder<PatternDefinition> holder,
            @Nullable PatternAssemblerPage assemblerPage,
            @Nullable Object vanillaPage,
            ItemStack iconStack,
            String displayName,
            String slotId,
            String slotName,
            String searchHaystack,
            String summaryLine,
            double qualityMultiplier,
            int totalCost,
            boolean unlockedByDefault,
            Set<PatternBonusFilter> bonusCategories,
            List<Component> tooltipLines
    ) {
    }

    private final GuideBookScreenBridge screenBridge;
    private final List<MaterialRecord> allMaterials;
    private final List<PatternRecord> allPatterns;

    private FilterMode mode = FilterMode.MATERIALS;
    private MaterialCategory materialCategory = MaterialCategory.ALL;
    private MaterialParamFilter materialParamFilter = MaterialParamFilter.ALL;
    private MaterialSort materialSort = MaterialSort.QUALITY;
    private boolean materialDescending = true;

    private PatternSlotFilter patternSlotFilter = PatternSlotFilter.ALL;
    private PatternUnlockFilter patternUnlockFilter = PatternUnlockFilter.ALL;
    private PatternBonusFilter patternBonusFilter = PatternBonusFilter.ALL;
    private PatternSort patternSort = PatternSort.QUALITY_MULT;
    private boolean patternDescending = true;

    private String searchQuery = "";
    private int searchCursor = 0;
    private boolean searchFocused = false;

    private List<MaterialRecord> filteredMaterials = List.of();
    private List<PatternRecord> filteredPatterns = List.of();
    private int scrollOffset = 0;
    private boolean draggingScrollbar = false;

    @Nullable
    private List<FormattedCharSequence> pendingTooltip = null;

    public CatalogFilterPage(
            GuideBookScreen ownerScreen,
            GuideBookScreenBridge screenBridge,
            List<Holder<MaterialDefinition>> materials,
            Map<ResourceLocation, Object> materialPages,
            List<PatternAssemblerPage> assemblerPages,
            Map<ResourceLocation, Object> vanillaPatternPages
    ) {
        ownerScreen.super(Component.translatable("ui.irons_jewelry_addition.guide_book.filter_entry"), List.of());
        this.screenBridge = screenBridge;
        this.allMaterials = buildMaterialRecords(materials, materialPages);
        this.allPatterns = buildPatternRecords(assemblerPages, vanillaPatternPages);
        rebuildFilteredResults();
    }

    private List<MaterialRecord> buildMaterialRecords(
            List<Holder<MaterialDefinition>> materials,
            Map<ResourceLocation, Object> materialPages
    ) {
        List<MaterialRecord> records = new ArrayList<>(materials.size());
        for (Holder<MaterialDefinition> holder : materials) {
            MaterialDefinition def = holder.value();
            ResourceLocation key = holder.unwrapKey().map(k -> k.location()).orElse(null);
            Object targetPage = key != null ? materialPages.get(key) : null;
            String displayName = Component.translatable(def.descriptionId()).getString();
            int color = this.screenBridge.ija$generateTextColor(def.paletteLocation());
            boolean isMetal = holder.is(TAG_METAL);
            boolean isGem = holder.is(TAG_GEM);

            Map<IBonusParameterType<?>, Object> params = MaterialModifierDataHandler.getParametersWithOverrides(holder);
            Set<IBonusParameterType<?>> paramTypes = new LinkedHashSet<>();
            List<String> snippets = new ArrayList<>();
            StringBuilder haystack = new StringBuilder();
            haystack.append(displayName).append(' ');
            if (key != null) {
                haystack.append(key).append(' ');
            }
            if (isMetal) {
                haystack.append(Component.translatable("tooltip.irons_jewelry_addition.category_metal").getString()).append(" metal ");
            }
            if (isGem) {
                haystack.append(Component.translatable("tooltip.irons_jewelry_addition.category_gem").getString()).append(" gem ");
            }

            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable(def.descriptionId()).withColor(brightenForDarkPanel(color)));
            tooltip.add(Component.translatable("ui.irons_jewelry_addition.tooltip_quality", JewelryPreviewHelper.formatNumber(def.quality()))
                    .withStyle(ChatFormatting.GOLD));

            List<String> catNames = new ArrayList<>(2);
            if (isMetal) {
                catNames.add(Component.translatable("tooltip.irons_jewelry_addition.category_metal").getString());
            }
            if (isGem) {
                catNames.add(Component.translatable("tooltip.irons_jewelry_addition.category_gem").getString());
            }
            if (!catNames.isEmpty()) {
                tooltip.add(Component.translatable(
                        "tooltip.irons_jewelry_addition.material_param_line",
                        Component.translatable("tooltip.irons_jewelry_addition.material_category").withStyle(ChatFormatting.DARK_AQUA),
                        Component.literal(String.join(" / ", catNames)).withStyle(ChatFormatting.GRAY)
                ));
            }

            for (Map.Entry<IBonusParameterType<?>, Object> entry : params.entrySet()) {
                IBonusParameterType<?> pType = entry.getKey();
                Optional<Component> desc = pType.getSimpleDescriptionCast(entry.getValue());
                if (desc.isEmpty()) {
                    continue;
                }
                paramTypes.add(pType);
                Component pName = JewelryPreviewHelper.getParameterDisplayName(pType);
                String descText = desc.get().getString();
                snippets.add(descText);
                haystack.append(pName.getString()).append(' ').append(descText).append(' ');
                tooltip.add(Component.translatable(
                        "tooltip.irons_jewelry_addition.material_param_line",
                        pName.copy().withStyle(ChatFormatting.DARK_AQUA),
                        desc.get().copy().withStyle(ChatFormatting.WHITE)
                ));
            }
            if (targetPage != null) {
                tooltip.add(Component.translatable("ui.irons_jewelry_addition.filter.click_material_hint").withStyle(ChatFormatting.GREEN));
            }

            List<ItemStack> icons = JewelryPreviewHelper.getMaterialIcons(holder);
            CyclicItemRenderer renderer = icons.isEmpty() ? null : new CyclicItemRenderer(icons);
            String summary = snippets.isEmpty()
                    ? Component.translatable("ui.irons_jewelry_addition.filter.no_bonus_summary").getString()
                    : String.join(" · ", snippets);

            records.add(new MaterialRecord(
                    holder,
                    targetPage,
                    displayName,
                    haystack.toString().toLowerCase(Locale.ROOT),
                    summary,
                    color,
                    def.quality(),
                    isMetal,
                    isGem,
                    paramTypes.size(),
                    Set.copyOf(paramTypes),
                    renderer,
                    List.copyOf(tooltip)
            ));
        }
        return records;
    }

    private List<PatternRecord> buildPatternRecords(
            List<PatternAssemblerPage> assemblerPages,
            Map<ResourceLocation, Object> vanillaPatternPages
    ) {
        List<PatternRecord> records = new ArrayList<>(assemblerPages.size());
        for (PatternAssemblerPage assemblerPage : assemblerPages) {
            Holder<PatternDefinition> holder = assemblerPage.getPattern();
            PatternDefinition def = holder.value();
            ResourceLocation key = holder.unwrapKey().map(k -> k.location()).orElse(null);
            Object vanillaPage = key != null ? vanillaPatternPages.get(key) : null;
            String displayName = Component.translatable(def.descriptionId()).getString();
            String slotId = def.jewelryType().getCuriosSlotIdentifier().orElse("");
            String slotName = JewelryPreviewHelper.getSlotTypeName(holder).getString();

            int totalCost = 0;
            StringBuilder haystack = new StringBuilder();
            haystack.append(displayName).append(' ').append(slotName).append(' ').append(slotId).append(' ');
            if (key != null) {
                haystack.append(key).append(' ');
            }
            for (PartIngredient part : def.partTemplate()) {
                totalCost += Math.max(0, part.materialCost());
                haystack.append(Component.translatable(part.part().value().descriptionId()).getString()).append(' ');
            }

            Set<PatternBonusFilter> bonusCats = new LinkedHashSet<>();
            List<String> bonusSnippets = new ArrayList<>();
            for (Tuple<PartIngredient, Bonus> tuple : def.bonuses()) {
                BonusType bonusType = tuple.getB().bonusType();
                PatternBonusFilter cat = classifyPatternBonus(bonusType);
                if (cat != PatternBonusFilter.ALL) {
                    bonusCats.add(cat);
                }
                String bonusDesc = Component.translatable(bonusType.getDescriptionId()).getString();
                if (!bonusSnippets.contains(bonusDesc)) {
                    bonusSnippets.add(bonusDesc);
                }
                haystack.append(bonusDesc).append(' ');
            }
            if (def.unlockedByDefault()) {
                haystack.append(Component.translatable("ui.irons_jewelry_addition.filter.unlock_default").getString()).append(' ');
            } else {
                haystack.append(Component.translatable("ui.irons_jewelry_addition.filter.unlock_scroll").getString()).append(' ');
            }

            List<Component> tooltip = new ArrayList<>(def.getFullPatternTooltip());
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable(
                    "ui.irons_jewelry_addition.filter.pattern_meta_tooltip",
                    slotName,
                    JewelryPreviewHelper.formatNumber(def.qualityMultiplier()),
                    totalCost
            ).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("ui.irons_jewelry_addition.filter.click_pattern_hint").withStyle(ChatFormatting.GREEN));

            String summary = Component.translatable(
                    "ui.irons_jewelry_addition.filter.pattern_summary",
                    def.partTemplate().size(),
                    bonusSnippets.isEmpty() ? "-" : String.join(" / ", bonusSnippets)
            ).getString();

            records.add(new PatternRecord(
                    holder,
                    assemblerPage,
                    vanillaPage,
                    assemblerPage.getTocIconStack().copy(),
                    displayName,
                    slotId,
                    slotName,
                    haystack.toString().toLowerCase(Locale.ROOT),
                    summary,
                    def.qualityMultiplier(),
                    totalCost,
                    def.unlockedByDefault(),
                    Set.copyOf(bonusCats),
                    List.copyOf(tooltip)
            ));
        }
        return records;
    }

    private static PatternBonusFilter classifyPatternBonus(BonusType bonusType) {
        if (bonusType == BonusTypeRegistry.ATTRIBUTE_BONUS.get()) {
            return PatternBonusFilter.ATTRIBUTE;
        }
        if (bonusType == BonusTypeRegistry.ON_ATTACK_BONUS.get()
                || bonusType == BonusTypeRegistry.ON_PROJECTILE_HIT_BONUS.get()
                || bonusType == BonusTypeRegistry.ON_SHIELD_BLOCK_BONUS.get()
                || bonusType == BonusTypeRegistry.ON_TAKE_DAMAGE_BONUS.get()) {
            return PatternBonusFilter.TRIGGER;
        }
        if (bonusType == BonusTypeRegistry.EFFECT_ON_HIT_BONUS.get()
                || bonusType == BonusTypeRegistry.EFFECT_IMMUNITY_BONUS.get()) {
            return PatternBonusFilter.EFFECT;
        }
        if (bonusType == BonusTypeRegistry.PIGLIN_NEUTRAL_BONUS.get()
                || bonusType == BonusTypeRegistry.TRADE_DISCOUNT_BONUS.get()
                || bonusType.getParameterType() == ParameterTypeRegistry.EMPTY.get()) {
            return PatternBonusFilter.UTILITY;
        }
        return PatternBonusFilter.UTILITY;
    }

    private void rebuildFilteredResults() {
        String[] tokens = parseQueryTokens(this.searchQuery);

        List<MaterialRecord> mats = new ArrayList<>();
        for (MaterialRecord rec : this.allMaterials) {
            if (!matchesMaterialFilters(rec, tokens)) {
                continue;
            }
            mats.add(rec);
        }
        Comparator<MaterialRecord> matCmp = switch (this.materialSort) {
            case QUALITY -> Comparator.comparingDouble(MaterialRecord::quality)
                    .thenComparing(MaterialRecord::displayName, Comparator.reverseOrder());
            case NAME -> Comparator.comparing(MaterialRecord::displayName, String.CASE_INSENSITIVE_ORDER);
            case BONUS_COUNT -> Comparator.comparingInt(MaterialRecord::bonusCount)
                    .thenComparingDouble(MaterialRecord::quality);
        };
        if (this.materialDescending) {
            matCmp = matCmp.reversed();
        }
        mats.sort(matCmp);
        this.filteredMaterials = mats;

        List<PatternRecord> pats = new ArrayList<>();
        for (PatternRecord rec : this.allPatterns) {
            if (!matchesPatternFilters(rec, tokens)) {
                continue;
            }
            pats.add(rec);
        }
        Comparator<PatternRecord> patCmp = switch (this.patternSort) {
            case QUALITY_MULT -> Comparator.comparingDouble(PatternRecord::qualityMultiplier)
                    .thenComparingInt(PatternRecord::totalCost);
            case NAME -> Comparator.comparing(PatternRecord::displayName, String.CASE_INSENSITIVE_ORDER);
            case TOTAL_COST -> Comparator.comparingInt(PatternRecord::totalCost)
                    .thenComparingDouble(PatternRecord::qualityMultiplier);
        };
        if (this.patternDescending) {
            patCmp = patCmp.reversed();
        }
        pats.sort(patCmp);
        this.filteredPatterns = pats;

        clampScrollOffset();
    }

    private boolean matchesMaterialFilters(MaterialRecord rec, String[] tokens) {
        if (this.materialCategory == MaterialCategory.METAL && !rec.isMetal()) {
            return false;
        }
        if (this.materialCategory == MaterialCategory.GEM && !rec.isGem()) {
            return false;
        }
        IBonusParameterType<?> requiredParam = switch (this.materialParamFilter) {
            case ATTRIBUTE -> ParameterTypeRegistry.ATTRIBUTE_PARAMETER.get();
            case ACTION -> ParameterTypeRegistry.ACTION_PARAMETER.get();
            case POSITIVE_EFFECT -> ParameterTypeRegistry.POSITIVE_EFFECT_PARAMETER.get();
            case NEGATIVE_EFFECT -> ParameterTypeRegistry.NEGATIVE_EFFECT_PARAMETER.get();
            case ALL -> null;
        };
        if (requiredParam != null && !rec.paramTypes().contains(requiredParam)) {
            return false;
        }
        return matchesTokens(rec.searchHaystack(), tokens);
    }

    private boolean matchesPatternFilters(PatternRecord rec, String[] tokens) {
        if (this.patternSlotFilter == PatternSlotFilter.RING && !"ring".equals(rec.slotId())) {
            return false;
        }
        if (this.patternSlotFilter == PatternSlotFilter.NECKLACE && !"necklace".equals(rec.slotId())) {
            return false;
        }
        if (this.patternUnlockFilter == PatternUnlockFilter.DEFAULT_UNLOCKED && !rec.unlockedByDefault()) {
            return false;
        }
        if (this.patternUnlockFilter == PatternUnlockFilter.SCROLL_REQUIRED && rec.unlockedByDefault()) {
            return false;
        }
        if (this.patternBonusFilter != PatternBonusFilter.ALL && !rec.bonusCategories().contains(this.patternBonusFilter)) {
            return false;
        }
        return matchesTokens(rec.searchHaystack(), tokens);
    }

    private static String[] parseQueryTokens(String query) {
        String trimmed = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return new String[0];
        }
        return trimmed.split("\\s+");
    }

    private static boolean matchesTokens(String haystack, String[] tokens) {
        for (String token : tokens) {
            if (!haystack.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private int currentResultCount() {
        return this.mode == FilterMode.MATERIALS ? this.filteredMaterials.size() : this.filteredPatterns.size();
    }

    private int currentTotalCount() {
        return this.mode == FilterMode.MATERIALS ? this.allMaterials.size() : this.allPatterns.size();
    }

    private int maxScrollOffset() {
        return Math.max(0, currentResultCount() - VISIBLE_ROWS);
    }

    private void clampScrollOffset() {
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, maxScrollOffset());
    }

    private void resetCurrentFilters() {
        this.searchQuery = "";
        this.searchCursor = 0;
        if (this.mode == FilterMode.MATERIALS) {
            this.materialCategory = MaterialCategory.ALL;
            this.materialParamFilter = MaterialParamFilter.ALL;
            this.materialSort = MaterialSort.QUALITY;
            this.materialDescending = true;
        } else {
            this.patternSlotFilter = PatternSlotFilter.ALL;
            this.patternUnlockFilter = PatternUnlockFilter.ALL;
            this.patternBonusFilter = PatternBonusFilter.ALL;
            this.patternSort = PatternSort.QUALITY_MULT;
            this.patternDescending = true;
        }
        this.scrollOffset = 0;
        rebuildFilteredResults();
    }

    @Override
    public List<? extends GuideBookButton> extraButtons() {
        return List.of();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int titleX, int titleBottomY, int mouseX, int mouseY, float partialTick) {
        this.pendingTooltip = null;
        Font font = Minecraft.getInstance().font;
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();

        renderTopBar(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        renderFilterBars(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        renderResultList(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
        renderFooter(guiGraphics, font, leftPos, topPos, mouseX, mouseY);
    }

    @Override
    public void ija$renderDeferredOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.pendingTooltip != null && !this.pendingTooltip.isEmpty()) {
            guiGraphics.renderTooltip(Minecraft.getInstance().font, this.pendingTooltip, mouseX, mouseY);
        }
    }

    private void renderTopBar(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        // 顶部左侧双页签：材料 / 蓝图
        renderChipButton(
                guiGraphics, font,
                leftPos + MAT_TAB_X, topPos + TOP_ROW_Y, MODE_TAB_W, TOP_ROW_H,
                Component.translatable("ui.irons_jewelry_addition.filter.tab_materials"),
                this.mode == FilterMode.MATERIALS, mouseX, mouseY
        );
        renderChipButton(
                guiGraphics, font,
                leftPos + PAT_TAB_X, topPos + TOP_ROW_Y, MODE_TAB_W, TOP_ROW_H,
                Component.translatable("ui.irons_jewelry_addition.filter.tab_patterns"),
                this.mode == FilterMode.PATTERNS, mouseX, mouseY
        );

        // 顶部右侧搜索框
        int sx = leftPos + SEARCH_X;
        int sy = topPos + TOP_ROW_Y;
        boolean hovered = isInRect(mouseX, mouseY, sx, sy, SEARCH_W, TOP_ROW_H);
        int bg = this.searchFocused ? 0xEE2B1610 : 0xDD1F100C;
        int bTop = this.searchFocused ? 0xFFFFE58F : (hovered ? 0xFFE8D4AC : 0xFFB89E78);
        int bBot = this.searchFocused ? 0xFFCFA862 : 0xFF7D6952;
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, sx + 2, sy + 2, SEARCH_W - 4, TOP_ROW_H - 4, 0,
                bg, bg, bTop, bBot
        ));

        int textX = sx + 5;
        int textY = sy + (TOP_ROW_H - font.lineHeight) / 2 + 1;
        int availW = SEARCH_W - 10 - (this.searchQuery.isEmpty() ? 0 : SEARCH_CLEAR_W);

        if (this.searchQuery.isEmpty() && !this.searchFocused) {
            Component placeholder = Component.translatable("ui.irons_jewelry_addition.filter.search_placeholder");
            TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, placeholder, textX, textY, availW, 10, 0xFF9C8878, 1);
        } else {
            String display = font.plainSubstrByWidth(this.searchQuery, Math.max(8, availW), true);
            guiGraphics.drawString(font, display, textX, textY, 0xFFFFF4DC, true);
            if (this.searchFocused && (System.currentTimeMillis() / 450L) % 2L == 0L) {
                int caretX = textX + font.width(display);
                guiGraphics.fill(caretX, sy + 3, caretX + 1, sy + TOP_ROW_H - 3, 0xFFFFE58F);
            }
        }

        // 有输入文字时在右侧绘制 × 清空按钮
        if (!this.searchQuery.isEmpty()) {
            int cx = sx + SEARCH_W - SEARCH_CLEAR_W;
            boolean clearHover = isInRect(mouseX, mouseY, cx, sy, SEARCH_CLEAR_W, TOP_ROW_H);
            guiGraphics.drawString(font, "×", cx + 3, textY, clearHover ? 0xFFFF6E6E : 0xFFD9C7B2, true);
        }
    }

    private void renderFilterBars(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        int y1 = topPos + FILTER_ROW1_Y;
        int y2 = topPos + FILTER_ROW2_Y;

        if (this.mode == FilterMode.MATERIALS) {
            // 第一行：全部 / 金属 / 宝石 + 排序方式 + 升降序
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X, y1, 32, CHIP_H,
                    Component.translatable("ui.irons_jewelry_addition.filter.all"), this.materialCategory == MaterialCategory.ALL, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 34, y1, 32, CHIP_H,
                    Component.translatable("tooltip.irons_jewelry_addition.category_metal"), this.materialCategory == MaterialCategory.METAL, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 68, y1, 32, CHIP_H,
                    Component.translatable("tooltip.irons_jewelry_addition.category_gem"), this.materialCategory == MaterialCategory.GEM, mouseX, mouseY);

            Component sortLabel = Component.translatable("ui.irons_jewelry_addition.filter.sort_prefix", getMaterialSortLabel());
            renderChipButton(guiGraphics, font, leftPos + SORT_FIELD_X, y1, SORT_FIELD_W, CHIP_H, sortLabel, false, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + SORT_DIR_X, y1, SORT_DIR_W, CHIP_H,
                    Component.translatable(this.materialDescending ? "ui.irons_jewelry_addition.filter.sort_desc" : "ui.irons_jewelry_addition.filter.sort_asc"),
                    false, mouseX, mouseY);

            // 第二行：全部词条 / 属性 / 触发效果 / 正面效果 / 负面效果
            int[] widths = {46, 38, 50, 50, 49};
            MaterialParamFilter[] values = MaterialParamFilter.values();
            String[] keys = {
                    "ui.irons_jewelry_addition.filter.param_all",
                    "ui.irons_jewelry_addition.param.attribute",
                    "ui.irons_jewelry_addition.param.action",
                    "ui.irons_jewelry_addition.param.positive_effect",
                    "ui.irons_jewelry_addition.param.negative_effect"
            };
            int cx = leftPos + CONTENT_X;
            for (int i = 0; i < values.length; i++) {
                renderChipButton(guiGraphics, font, cx, y2, widths[i], CHIP_H,
                        Component.translatable(keys[i]), this.materialParamFilter == values[i], mouseX, mouseY);
                cx += widths[i] + 2;
            }
        } else {
            // 第一行：全部 / 戒指 / 项链 + 排序方式 + 升降序
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X, y1, 32, CHIP_H,
                    Component.translatable("ui.irons_jewelry_addition.filter.all"), this.patternSlotFilter == PatternSlotFilter.ALL, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 34, y1, 32, CHIP_H,
                    Component.translatable("curios.identifier.ring"), this.patternSlotFilter == PatternSlotFilter.RING, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 68, y1, 32, CHIP_H,
                    Component.translatable("curios.identifier.necklace"), this.patternSlotFilter == PatternSlotFilter.NECKLACE, mouseX, mouseY);

            Component sortLabel = Component.translatable("ui.irons_jewelry_addition.filter.sort_prefix", getPatternSortLabel());
            renderChipButton(guiGraphics, font, leftPos + SORT_FIELD_X, y1, SORT_FIELD_W, CHIP_H, sortLabel, false, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + SORT_DIR_X, y1, SORT_DIR_W, CHIP_H,
                    Component.translatable(this.patternDescending ? "ui.irons_jewelry_addition.filter.sort_desc" : "ui.irons_jewelry_addition.filter.sort_asc"),
                    false, mouseX, mouseY);

            // 第二行：全部状态 / 默认解锁 / 需卷轴 + 加成类型切换
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X, y2, 50, CHIP_H,
                    Component.translatable("ui.irons_jewelry_addition.filter.unlock_all"), this.patternUnlockFilter == PatternUnlockFilter.ALL, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 52, y2, 50, CHIP_H,
                    Component.translatable("ui.irons_jewelry_addition.filter.unlock_default"), this.patternUnlockFilter == PatternUnlockFilter.DEFAULT_UNLOCKED, mouseX, mouseY);
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 104, y2, 42, CHIP_H,
                    Component.translatable("ui.irons_jewelry_addition.filter.unlock_scroll"), this.patternUnlockFilter == PatternUnlockFilter.SCROLL_REQUIRED, mouseX, mouseY);

            Component bonusLabel = Component.translatable("ui.irons_jewelry_addition.filter.bonus_prefix", getPatternBonusLabel());
            renderChipButton(guiGraphics, font, leftPos + CONTENT_X + 150, y2, CONTENT_WIDTH - 150, CHIP_H,
                    bonusLabel, this.patternBonusFilter != PatternBonusFilter.ALL, mouseX, mouseY);
        }
    }

    private void renderResultList(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        int px = leftPos + LIST_X;
        int py = topPos + LIST_Y;
        guiGraphics.drawManaged(() -> TooltipRenderUtil.renderTooltipBackground(
                guiGraphics, px, py, LIST_W, LIST_H, 0,
                PANEL_BG, PANEL_BG, PANEL_BORDER_TOP, PANEL_BORDER_BOTTOM
        ));

        int total = currentResultCount();
        clampScrollOffset();

        if (total == 0) {
            Component empty = Component.translatable("ui.irons_jewelry_addition.filter.no_results");
            int ew = font.width(empty);
            guiGraphics.drawString(font, empty, px + (LIST_W - SCROLLBAR_W - ew) / 2, py + LIST_H / 2 - 4, 0xFFB8A695, false);
            renderScrollbar(guiGraphics, leftPos + SCROLLBAR_X, topPos + SCROLLBAR_Y, SCROLLBAR_TRACK_H, 0, 0);
            return;
        }

        int visible = Math.min(VISIBLE_ROWS, total - this.scrollOffset);
        for (int i = 0; i < visible; i++) {
            int dataIdx = this.scrollOffset + i;
            int rx = leftPos + ROW_X;
            int ry = topPos + ROW_Y_START + i * ROW_STEP;
            boolean hovered = isInRect(mouseX, mouseY, rx, ry, ROW_W, ROW_H);

            guiGraphics.fill(rx, ry, rx + ROW_W, ry + ROW_H, hovered ? ROW_BG_HOVER : ROW_BG);
            int borderColor = hovered ? 0xFFE0CA9F : 0x55A09172;
            guiGraphics.fill(rx, ry, rx + ROW_W, ry + 1, borderColor);
            guiGraphics.fill(rx, ry + ROW_H - 1, rx + ROW_W, ry + ROW_H, borderColor);

            if (this.mode == FilterMode.MATERIALS) {
                renderMaterialRow(guiGraphics, font, this.filteredMaterials.get(dataIdx), rx, ry, hovered);
            } else {
                renderPatternRow(guiGraphics, font, this.filteredPatterns.get(dataIdx), rx, ry, hovered);
            }
        }

        renderScrollbar(guiGraphics, leftPos + SCROLLBAR_X, topPos + SCROLLBAR_Y, SCROLLBAR_TRACK_H, this.scrollOffset, maxScrollOffset());
    }

    private void renderMaterialRow(GuiGraphics guiGraphics, Font font, MaterialRecord rec, int rx, int ry, boolean hovered) {
        if (rec.iconRenderer() != null) {
            rec.iconRenderer().renderBottomLeft(guiGraphics, rx + 3, ry + 18, 1.0f);
        }

        String qualityBadge = "×" + JewelryPreviewHelper.formatNumber(rec.quality());
        int qualityWidth = font.width(qualityBadge);
        guiGraphics.drawString(font, qualityBadge, rx + ROW_W - qualityWidth - 4, ry + 2, 0xFFFFD54F, true);

        MutableComponent title = Component.literal(rec.displayName()).withColor(brightenForDarkPanel(rec.textColor()));
        if (rec.isMetal() || rec.isGem()) {
            String tag = rec.isMetal() && rec.isGem()
                    ? Component.translatable("tooltip.irons_jewelry_addition.category_metal").getString() + "/" + Component.translatable("tooltip.irons_jewelry_addition.category_gem").getString()
                    : (rec.isMetal() ? Component.translatable("tooltip.irons_jewelry_addition.category_metal").getString()
                    : Component.translatable("tooltip.irons_jewelry_addition.category_gem").getString());
            title.append(Component.literal(" [" + tag + "]").withStyle(ChatFormatting.GRAY));
        }
        int maxTitleW = ROW_W - 24 - qualityWidth - 8;
        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, title, rx + 22, ry + 2, maxTitleW, 10, 0xFFFFFFFF, 1);

        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, Component.literal(rec.summaryLine()), rx + 22, ry + 12, ROW_W - 26, 9, 0xFFC8BFB4, 1);

        if (hovered) {
            this.pendingTooltip = splitTooltip(font, rec.tooltipLines(), 220);
        }
    }

    private void renderPatternRow(GuiGraphics guiGraphics, Font font, PatternRecord rec, int rx, int ry, boolean hovered) {
        if (!rec.iconStack().isEmpty()) {
            guiGraphics.renderItem(rec.iconStack(), rx + 3, ry + 2);
        }

        String rightBadge = "×" + JewelryPreviewHelper.formatNumber(rec.qualityMultiplier()) + " · " + rec.totalCost();
        int badgeW = font.width(rightBadge);
        guiGraphics.drawString(font, rightBadge, rx + ROW_W - badgeW - 4, ry + 2, 0xFFFFD54F, true);

        MutableComponent title = Component.literal(rec.displayName()).withColor(0xFFFFF4DC);
        title.append(Component.literal(" [" + rec.slotName() + "]").withStyle(ChatFormatting.AQUA));
        if (!rec.unlockedByDefault()) {
            title.append(Component.literal(" [" + Component.translatable("ui.irons_jewelry_addition.filter.scroll_tag").getString() + "]").withStyle(ChatFormatting.GOLD));
        }
        int maxTitleW = ROW_W - 24 - badgeW - 8;
        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, title, rx + 22, ry + 2, maxTitleW, 10, 0xFFFFFFFF, 1);

        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, Component.literal(rec.summaryLine()), rx + 22, ry + 12, ROW_W - 26, 9, 0xFFC8BFB4, 1);

        if (hovered) {
            this.pendingTooltip = splitTooltip(font, rec.tooltipLines(), 220);
        }
    }

    private void renderFooter(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
        renderChipButton(
                guiGraphics, font,
                leftPos + RESET_X, topPos + RESET_Y, RESET_W, RESET_H,
                Component.translatable("ui.irons_jewelry_addition.filter.reset"),
                false, mouseX, mouseY
        );
        Component countText = Component.translatable(
                "ui.irons_jewelry_addition.filter.count_summary",
                currentResultCount(),
                currentTotalCount()
        );
        TextWrapUtil.drawWrappedEllipsis(guiGraphics, font, countText, leftPos + COUNT_X, topPos + COUNT_Y, COUNT_W, 10, 0xFF5A4035, 1);
    }

    private void renderChipButton(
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

        int maxW = Math.max(4, width - 6);
        int labelW = font.width(label);
        float scale = labelW > maxW ? maxW / (float) labelW : 1.0f;
        int color = active ? 0xFFFFF2C2 : (hovered ? 0xFFFFFFFF : 0xFFD9C7B2);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + width / 2.0f, y + (height - font.lineHeight * scale) / 2.0f + 0.5f, 0);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, label, -labelW / 2, 0, color, true);
        guiGraphics.pose().popPose();
    }

    private void renderScrollbar(GuiGraphics guiGraphics, int x, int y, int trackHeight, int current, int max) {
        if (max <= 0) {
            guiGraphics.blitSprite(SCROLLER_DISABLED_SPRITE, x, y, SCROLLBAR_W, Math.min(SCROLLBAR_THUMB_H, trackHeight));
            return;
        }
        int thumbHeight = Math.min(SCROLLBAR_THUMB_H, trackHeight);
        int travel = Math.max(1, trackHeight - thumbHeight);
        int thumbY = y + Math.round((current / (float) max) * travel);
        guiGraphics.blitSprite(SCROLLER_SPRITE, x, thumbY, SCROLLBAR_W, thumbHeight);
    }

    @Override
    public boolean ija$handleMouseClicked(double mouseX, double mouseY, int button) {
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // 1. 搜索框点击（含右侧 × 清空按钮）
        int sx = leftPos + SEARCH_X;
        int sy = topPos + TOP_ROW_Y;
        if (isInRect(mx, my, sx, sy, SEARCH_W, TOP_ROW_H)) {
            if (!this.searchQuery.isEmpty() && isInRect(mx, my, sx + SEARCH_W - SEARCH_CLEAR_W, sy, SEARCH_CLEAR_W, TOP_ROW_H)) {
                this.searchQuery = "";
                this.searchCursor = 0;
                this.scrollOffset = 0;
                rebuildFilteredResults();
                playClickSound();
                return true;
            }
            this.searchFocused = true;
            this.searchCursor = this.searchQuery.length();
            return true;
        } else {
            this.searchFocused = false;
        }

        // 2. 顶部双模式页签
        if (button == 0 && isInRect(mx, my, leftPos + MAT_TAB_X, topPos + TOP_ROW_Y, MODE_TAB_W, TOP_ROW_H)) {
            if (this.mode != FilterMode.MATERIALS) {
                this.mode = FilterMode.MATERIALS;
                this.scrollOffset = 0;
            }
            playClickSound();
            return true;
        }
        if (button == 0 && isInRect(mx, my, leftPos + PAT_TAB_X, topPos + TOP_ROW_Y, MODE_TAB_W, TOP_ROW_H)) {
            if (this.mode != FilterMode.PATTERNS) {
                this.mode = FilterMode.PATTERNS;
                this.scrollOffset = 0;
            }
            playClickSound();
            return true;
        }

        // 3. 筛选与排序按钮行
        int y1 = topPos + FILTER_ROW1_Y;
        int y2 = topPos + FILTER_ROW2_Y;
        if (handleFilterBarClicks(leftPos, y1, y2, mx, my, button)) {
            return true;
        }

        // 4. 底部重置按钮
        if (button == 0 && isInRect(mx, my, leftPos + RESET_X, topPos + RESET_Y, RESET_W, RESET_H)) {
            resetCurrentFilters();
            playClickSound();
            return true;
        }

        // 5. 滚动条点击拖拽
        if (button == 0 && isInRect(mx, my, leftPos + SCROLLBAR_X - 1, topPos + SCROLLBAR_Y, SCROLLBAR_W + 2, SCROLLBAR_TRACK_H)) {
            this.draggingScrollbar = true;
            updateScrollFromMouseY(my, topPos + SCROLLBAR_Y, SCROLLBAR_TRACK_H);
            return true;
        }

        // 6. 结果行点击跳转
        int total = currentResultCount();
        int visible = Math.min(VISIBLE_ROWS, total - this.scrollOffset);
        for (int i = 0; i < visible; i++) {
            int rx = leftPos + ROW_X;
            int ry = topPos + ROW_Y_START + i * ROW_STEP;
            if (isInRect(mx, my, rx, ry, ROW_W, ROW_H)) {
                int dataIdx = this.scrollOffset + i;
                GuideBookState state = this.screenBridge.ija$getBookState();
                if (!(state instanceof GuideBookStateBridge stateBridge)) {
                    return true;
                }
                Object target = null;
                if (this.mode == FilterMode.MATERIALS) {
                    target = this.filteredMaterials.get(dataIdx).targetPage();
                } else {
                    PatternRecord rec = this.filteredPatterns.get(dataIdx);
                    target = button == 1 && rec.vanillaPage() != null ? rec.vanillaPage() : rec.assemblerPage();
                }
                if (target != null && stateBridge.ija$navigateToObject(target)) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
                }
                return true;
            }
        }

        return false;
    }

    private boolean handleFilterBarClicks(int leftPos, int y1, int y2, int mx, int my, int button) {
        if (button != 0 && button != 1) {
            return false;
        }
        int step = button == 1 ? -1 : 1;

        if (this.mode == FilterMode.MATERIALS) {
            if (isInRect(mx, my, leftPos + CONTENT_X, y1, 32, CHIP_H)) {
                this.materialCategory = MaterialCategory.ALL;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 34, y1, 32, CHIP_H)) {
                this.materialCategory = this.materialCategory == MaterialCategory.METAL ? MaterialCategory.ALL : MaterialCategory.METAL;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 68, y1, 32, CHIP_H)) {
                this.materialCategory = this.materialCategory == MaterialCategory.GEM ? MaterialCategory.ALL : MaterialCategory.GEM;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + SORT_FIELD_X, y1, SORT_FIELD_W, CHIP_H)) {
                MaterialSort[] sorts = MaterialSort.values();
                this.materialSort = sorts[Math.floorMod(this.materialSort.ordinal() + step, sorts.length)];
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + SORT_DIR_X, y1, SORT_DIR_W, CHIP_H)) {
                this.materialDescending = !this.materialDescending;
                onFilterChanged();
                return true;
            }

            int[] widths = {46, 38, 50, 50, 49};
            MaterialParamFilter[] values = MaterialParamFilter.values();
            int cx = leftPos + CONTENT_X;
            for (int i = 0; i < values.length; i++) {
                if (isInRect(mx, my, cx, y2, widths[i], CHIP_H)) {
                    MaterialParamFilter clicked = values[i];
                    this.materialParamFilter = (clicked != MaterialParamFilter.ALL && this.materialParamFilter == clicked)
                            ? MaterialParamFilter.ALL : clicked;
                    onFilterChanged();
                    return true;
                }
                cx += widths[i] + 2;
            }
        } else {
            if (isInRect(mx, my, leftPos + CONTENT_X, y1, 32, CHIP_H)) {
                this.patternSlotFilter = PatternSlotFilter.ALL;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 34, y1, 32, CHIP_H)) {
                this.patternSlotFilter = this.patternSlotFilter == PatternSlotFilter.RING ? PatternSlotFilter.ALL : PatternSlotFilter.RING;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 68, y1, 32, CHIP_H)) {
                this.patternSlotFilter = this.patternSlotFilter == PatternSlotFilter.NECKLACE ? PatternSlotFilter.ALL : PatternSlotFilter.NECKLACE;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + SORT_FIELD_X, y1, SORT_FIELD_W, CHIP_H)) {
                PatternSort[] sorts = PatternSort.values();
                this.patternSort = sorts[Math.floorMod(this.patternSort.ordinal() + step, sorts.length)];
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + SORT_DIR_X, y1, SORT_DIR_W, CHIP_H)) {
                this.patternDescending = !this.patternDescending;
                onFilterChanged();
                return true;
            }

            if (isInRect(mx, my, leftPos + CONTENT_X, y2, 50, CHIP_H)) {
                this.patternUnlockFilter = PatternUnlockFilter.ALL;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 52, y2, 50, CHIP_H)) {
                this.patternUnlockFilter = this.patternUnlockFilter == PatternUnlockFilter.DEFAULT_UNLOCKED
                        ? PatternUnlockFilter.ALL : PatternUnlockFilter.DEFAULT_UNLOCKED;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 104, y2, 42, CHIP_H)) {
                this.patternUnlockFilter = this.patternUnlockFilter == PatternUnlockFilter.SCROLL_REQUIRED
                        ? PatternUnlockFilter.ALL : PatternUnlockFilter.SCROLL_REQUIRED;
                onFilterChanged();
                return true;
            }
            if (isInRect(mx, my, leftPos + CONTENT_X + 150, y2, CONTENT_WIDTH - 150, CHIP_H)) {
                PatternBonusFilter[] bonusFilters = PatternBonusFilter.values();
                this.patternBonusFilter = bonusFilters[Math.floorMod(this.patternBonusFilter.ordinal() + step, bonusFilters.length)];
                onFilterChanged();
                return true;
            }
        }
        return false;
    }

    private void onFilterChanged() {
        this.scrollOffset = 0;
        rebuildFilteredResults();
        playClickSound();
    }

    @Override
    public boolean ija$handleMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int leftPos = this.screenBridge.ija$getLeftPos();
        int topPos = this.screenBridge.ija$getTopPos();
        int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
        if (delta == 0) {
            return false;
        }
        if (isInRect((int) mouseX, (int) mouseY, leftPos + LIST_X, topPos + LIST_Y, LIST_W, LIST_H)) {
            this.scrollOffset = Mth.clamp(this.scrollOffset + delta, 0, maxScrollOffset());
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
        updateScrollFromMouseY((int) mouseY, topPos + SCROLLBAR_Y, SCROLLBAR_TRACK_H);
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

    @Override
    public boolean ija$handleKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.searchFocused) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.searchFocused = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            this.searchFocused = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!this.searchQuery.isEmpty() && this.searchCursor > 0) {
                if (Screen.hasControlDown()) {
                    this.searchQuery = this.searchQuery.substring(this.searchCursor);
                    this.searchCursor = 0;
                } else {
                    this.searchQuery = this.searchQuery.substring(0, this.searchCursor - 1) + this.searchQuery.substring(this.searchCursor);
                    this.searchCursor--;
                }
                this.scrollOffset = 0;
                rebuildFilteredResults();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE) {
            if (this.searchCursor < this.searchQuery.length()) {
                this.searchQuery = this.searchQuery.substring(0, this.searchCursor) + this.searchQuery.substring(this.searchCursor + 1);
                this.scrollOffset = 0;
                rebuildFilteredResults();
            }
            return true;
        }
        if (Screen.isPaste(keyCode)) {
            String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
            if (clip != null && !clip.isEmpty()) {
                insertSearchText(clip);
            }
            return true;
        }
        if (Screen.isCopy(keyCode)) {
            Minecraft.getInstance().keyboardHandler.setClipboard(this.searchQuery);
            return true;
        }
        if (Screen.isSelectAll(keyCode)) {
            this.searchCursor = this.searchQuery.length();
            return true;
        }
        // 搜索框聚焦期间拦截所有字母/数字按键，防止按 E 误关指南书
        return true;
    }

    @Override
    public boolean ija$handleCharTyped(char codePoint, int modifiers) {
        if (!this.searchFocused) {
            return false;
        }
        if (StringUtil.isAllowedChatCharacter(codePoint)) {
            insertSearchText(String.valueOf(codePoint));
            return true;
        }
        return false;
    }

    private void insertSearchText(String text) {
        String sanitized = StringUtil.filterText(text);
        if (sanitized.isEmpty()) {
            return;
        }
        int remaining = Math.max(0, 48 - this.searchQuery.length());
        if (remaining == 0) {
            return;
        }
        if (sanitized.length() > remaining) {
            sanitized = sanitized.substring(0, remaining);
        }
        this.searchCursor = Mth.clamp(this.searchCursor, 0, this.searchQuery.length());
        this.searchQuery = this.searchQuery.substring(0, this.searchCursor) + sanitized + this.searchQuery.substring(this.searchCursor);
        this.searchCursor += sanitized.length();
        this.scrollOffset = 0;
        rebuildFilteredResults();
    }

    private void updateScrollFromMouseY(int mouseY, int trackY, int trackHeight) {
        int thumbHeight = Math.min(SCROLLBAR_THUMB_H, trackHeight);
        int travel = Math.max(1, trackHeight - thumbHeight);
        float ratio = Mth.clamp((mouseY - trackY - thumbHeight / 2.0f) / (float) travel, 0.0f, 1.0f);
        this.scrollOffset = Math.round(ratio * maxScrollOffset());
    }

    private Component getMaterialSortLabel() {
        return switch (this.materialSort) {
            case QUALITY -> Component.translatable("ui.irons_jewelry_addition.filter.sort_quality");
            case NAME -> Component.translatable("ui.irons_jewelry_addition.filter.sort_name");
            case BONUS_COUNT -> Component.translatable("ui.irons_jewelry_addition.filter.sort_bonus_count");
        };
    }

    private Component getPatternSortLabel() {
        return switch (this.patternSort) {
            case QUALITY_MULT -> Component.translatable("ui.irons_jewelry_addition.filter.sort_quality_mult");
            case NAME -> Component.translatable("ui.irons_jewelry_addition.filter.sort_name");
            case TOTAL_COST -> Component.translatable("ui.irons_jewelry_addition.filter.sort_cost");
        };
    }

    private Component getPatternBonusLabel() {
        return switch (this.patternBonusFilter) {
            case ALL -> Component.translatable("ui.irons_jewelry_addition.filter.all");
            case ATTRIBUTE -> Component.translatable("ui.irons_jewelry_addition.param.attribute");
            case TRIGGER -> Component.translatable("ui.irons_jewelry_addition.filter.bonus_trigger");
            case EFFECT -> Component.translatable("ui.irons_jewelry_addition.filter.bonus_effect");
            case UTILITY -> Component.translatable("ui.irons_jewelry_addition.filter.bonus_utility");
        };
    }

    private static List<FormattedCharSequence> splitTooltip(Font font, List<Component> lines, int maxWidth) {
        List<FormattedCharSequence> result = new ArrayList<>();
        for (Component line : lines) {
            if (line.getString().isEmpty()) {
                result.add(FormattedCharSequence.EMPTY);
            } else {
                result.addAll(TextWrapUtil.split(font, line, maxWidth));
            }
        }
        return result;
    }

    private static int brightenForDarkPanel(int rgb) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + 38);
        int g = Math.min(255, ((rgb >> 8) & 0xFF) + 38);
        int b = Math.min(255, (rgb & 0xFF) + 38);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    private static boolean isInRect(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
}
