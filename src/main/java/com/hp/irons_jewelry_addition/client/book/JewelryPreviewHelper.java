package com.hp.irons_jewelry_addition.client.book;

import com.google.common.collect.Multimap;
import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import io.redspace.ironsjewelry.IronsJewelry;
import io.redspace.ironsjewelry.core.MaterialModifierDataHandler;
import io.redspace.ironsjewelry.core.bonuses.AttributeBonusType;
import io.redspace.ironsjewelry.core.data.Bonus;
import io.redspace.ironsjewelry.core.data.BonusInstance;
import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.core.parameters.IBonusParameterType;
import io.redspace.ironsjewelry.item.CurioBaseItem;
import io.redspace.ironsjewelry.registry.IronsJewelryRegistries;
import io.redspace.ironsjewelry.registry.ParameterTypeRegistry;
import io.redspace.ironsjewelry.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import org.hp.hpslib.render.TextWrapUtil;
import top.theillusivec4.curios.api.SlotContext;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// 负责蓝图预组装的材料筛选、成品构造、最终属性合并与部件加成预览计算。
public final class JewelryPreviewHelper {
    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private JewelryPreviewHelper() {
    }

    // 收集指定部件可用的全部已启用材料，并按当前语言名称稳定排序。
    public static List<Holder<MaterialDefinition>> getAllowedMaterials(RegistryAccess access, Holder<PartDefinition> part) {
        List<Holder<MaterialDefinition>> enabled = Utils.getEnabledMaterials(access);
        List<Holder<MaterialDefinition>> result = new ArrayList<>();
        for (Holder<MaterialDefinition> material : enabled) {
            if (part.value().canUseMaterial(material)) {
                result.add(material);
            }
        }
        // 兜底：若注册表中无已启用材料，退回遍历全部材料避免空指针。
        if (result.isEmpty()) {
            IronsJewelryRegistries.materialRegistry(access).holders().forEach(holder -> {
                if (part.value().canUseMaterial(holder)) {
                    result.add(holder);
                }
            });
        }
        result.sort(Comparator.comparing(holder -> Component.translatable(holder.value().descriptionId()).getString()));
        return result;
    }

    // 为蓝图生成默认选材方案：优先选用金/钻石，与原版指南书默认预览保持一致。
    public static Map<Holder<PartDefinition>, Holder<MaterialDefinition>> createDefaultSelections(
            RegistryAccess access,
            Holder<PatternDefinition> pattern,
            List<PartIngredient> orderedParts,
            Map<Holder<PartDefinition>, List<Holder<MaterialDefinition>>> allowedByPart
    ) {
        var materialRegistry = IronsJewelryRegistries.materialRegistry(access);
        Optional<Holder.Reference<MaterialDefinition>> gold = materialRegistry.getHolder(IronsJewelry.id("gold"));
        Optional<Holder.Reference<MaterialDefinition>> diamond = materialRegistry.getHolder(IronsJewelry.id("diamond"));

        Map<Holder<PartDefinition>, Holder<MaterialDefinition>> selections = new LinkedHashMap<>();
        for (PartIngredient ingredient : orderedParts) {
            Holder<PartDefinition> part = ingredient.part();
            List<Holder<MaterialDefinition>> allowed = allowedByPart.getOrDefault(part, List.of());
            Holder<MaterialDefinition> chosen = null;
            if (gold.isPresent() && allowed.contains(gold.get())) {
                chosen = gold.get();
            } else if (diamond.isPresent() && allowed.contains(diamond.get())) {
                chosen = diamond.get();
            } else if (!allowed.isEmpty()) {
                chosen = allowed.get(0);
            }
            if (chosen != null) {
                selections.put(part, chosen);
            }
        }
        return selections;
    }

    // 使用原模组完整 JewelryData 构造真实可渲染且带全部最终加成的成品物品栈。
    public static ItemStack buildAssembledStack(
            Holder<PatternDefinition> pattern,
            Map<Holder<PartDefinition>, Holder<MaterialDefinition>> selections
    ) {
        ItemStack stack = new ItemStack(pattern.value().jewelryType().item());
        JewelryData data = new JewelryData(pattern, new HashMap<>(selections));
        JewelryData.set(stack, data);
        return stack;
    }

    // 获取材料对应的首个原料图标物品栈。
    public static ItemStack getMaterialIcon(Holder<MaterialDefinition> material) {
        return material.value().getIngredientItems()
                .map(ItemStack::new)
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }

    // 获取材料对应的全部原料图标列表。
    public static List<ItemStack> getMaterialIcons(Holder<MaterialDefinition> material) {
        return material.value().getIngredientItems()
                .map(ItemStack::new)
                .toList();
    }

    // 计算当前组装方案的最终总品质倍率（蓝图倍率 × 主品质部件材料倍率）。
    public static double computeTotalQuality(
            Holder<PatternDefinition> pattern,
            Map<Holder<PartDefinition>, Holder<MaterialDefinition>> selections
    ) {
        double patternQuality = pattern.value().qualityMultiplier();
        double primaryQuality = pattern.value().partForQuality()
                .map(selections::get)
                .map(holder -> holder.value().quality())
                .orElse(1.0d);
        return patternQuality * primaryQuality;
    }

    // 获取蓝图所属饰品部位的本地化名称。
    public static Component getSlotTypeName(Holder<PatternDefinition> pattern) {
        String slotKey = pattern.value().jewelryType().getCuriosSlotIdentifier()
                .map(id -> "curios.identifier." + id)
                .orElse("ui.irons_jewelry_addition.slot_unknown");
        return Component.translatable(slotKey);
    }

    // 收集成品的所有最终生效加成行（合并后的属性修饰符 + 全部原模组非属性效果说明）。
    public static List<Component> collectFinalBonusLines(
            Holder<PatternDefinition> pattern,
            ItemStack assembledStack
    ) {
        List<Component> lines = new ArrayList<>();
        JewelryData data = JewelryData.get(assembledStack);
        if (!data.isValid()) {
            return lines;
        }

        // 1. 直接复用 CurioBaseItem.getAttributeModifiers 获取完全一致的合并属性修饰符。
        if (assembledStack.getItem() instanceof CurioBaseItem curioItem) {
            String slotId = pattern.value().jewelryType().getCuriosSlotIdentifier().orElse("ring");
            SlotContext slotContext = new SlotContext(slotId, Minecraft.getInstance().player, 0, false, true);
            Multimap<Holder<Attribute>, AttributeModifier> modifiers = curioItem.getAttributeModifiers(
                    slotContext,
                    ResourceLocation.fromNamespaceAndPath(IronsJewelryAddition.MOD_ID, "preview"),
                    assembledStack
            );
            for (Map.Entry<Holder<Attribute>, AttributeModifier> entry : modifiers.entries()) {
                Component formatted = formatAttributeModifier(entry.getKey(), entry.getValue());
                if (formatted != null) {
                    lines.add(formatted);
                }
            }
        }

        // 2. 收集全部非属性加成（正面效果、负面效果、效果免疫、猪灵中立、各类触发效果等）。
        for (BonusInstance bonus : data.getBonuses()) {
            if (bonus.bonusType() instanceof AttributeBonusType) {
                continue;
            }
            for (Component desc : bonus.getTooltipDescription()) {
                if (!desc.getString().isBlank()) {
                    lines.add(desc);
                }
            }
        }
        return lines;
    }

    // 按材料汇总本次组装所需的原料总消耗，保持蓝图部件顺序。
    public static List<MaterialCostSummary> summarizeMaterialCosts(
            List<PartIngredient> orderedParts,
            Map<Holder<PartDefinition>, Holder<MaterialDefinition>> selections
    ) {
        Map<Holder<MaterialDefinition>, Integer> totals = new LinkedHashMap<>();
        for (PartIngredient ingredient : orderedParts) {
            Holder<MaterialDefinition> selected = selections.get(ingredient.part());
            if (selected != null) {
                totals.merge(selected, ingredient.materialCost(), Integer::sum);
            }
        }
        List<MaterialCostSummary> summaries = new ArrayList<>(totals.size());
        for (Map.Entry<Holder<MaterialDefinition>, Integer> entry : totals.entrySet()) {
            summaries.add(new MaterialCostSummary(entry.getKey(), entry.getValue()));
        }
        return summaries;
    }

    // 计算某材料装入指定部件时带来的简明效果预览，供选材面板底部速览展示。
    public static Component describeMaterialForPart(
            Holder<PatternDefinition> pattern,
            PartIngredient partIngredient,
            Holder<MaterialDefinition> material
    ) {
        List<String> snippets = new ArrayList<>();
        Map<IBonusParameterType<?>, Object> params = MaterialModifierDataHandler.getParametersWithOverrides(material);
        for (Bonus bonus : partIngredient.bonuses()) {
            IBonusParameterType<?> paramType = bonus.bonusType().getParameterType();
            if (paramType.equals(ParameterTypeRegistry.EMPTY.get())) {
                snippets.add(Component.translatable(bonus.bonusType().getDescriptionId()).getString());
                continue;
            }
            if (bonus.parameterValue().containsKey(paramType)) {
                paramType.getSimpleDescriptionCast(bonus.parameterValue().get(paramType))
                        .ifPresent(c -> snippets.add(c.getString()));
            } else if (params.containsKey(paramType)) {
                paramType.getSimpleDescriptionCast(params.get(paramType))
                        .ifPresent(c -> snippets.add(c.getString()));
            }
        }
        if (!snippets.isEmpty()) {
            return Component.literal(String.join(" / ", snippets)).withStyle(ChatFormatting.AQUA);
        }
        boolean isPrimary = pattern.value().partForQuality()
                .map(holder -> holder.equals(partIngredient.part()))
                .orElse(false);
        if (isPrimary) {
            return Component.translatable("ui.irons_jewelry_addition.material_quality_only", formatNumber(material.value().quality()))
                    .withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("ui.irons_jewelry_addition.material_no_part_bonus").withStyle(ChatFormatting.GRAY);
    }

    // 获取材料参数类型的本地化名称（优先使用本模组补齐的中文译名，未知扩展回退原键）。
    public static Component getParameterDisplayName(IBonusParameterType<?> paramType) {
        ResourceLocation id = IronsJewelryRegistries.PARAMETER_TYPE_REGISTRY.getKey(paramType);
        if (id != null && IronsJewelry.MODID.equals(id.getNamespace())) {
            String localKey = "ui.irons_jewelry_addition.param." + id.getPath();
            if (TextWrapUtil.hasTranslation(localKey)) {
                return Component.translatable(localKey);
            }
        }
        return Component.translatable(paramType.getDescriptionId());
    }

    // 构造选材网格中单个材料的完整悬停提示。
    public static List<Component> buildMaterialCellTooltip(
            Holder<PatternDefinition> pattern,
            PartIngredient partIngredient,
            Holder<MaterialDefinition> material,
            int materialColor
    ) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(material.value().descriptionId()).withColor(materialColor));
        lines.add(Component.translatable("ui.irons_jewelry_addition.tooltip_quality", formatNumber(material.value().quality()))
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("ui.irons_jewelry_addition.tooltip_part_effect",
                describeMaterialForPart(pattern, partIngredient, material)).withStyle(ChatFormatting.GRAY));

        Map<IBonusParameterType<?>, Object> params = MaterialModifierDataHandler.getParametersWithOverrides(material);
        for (Map.Entry<IBonusParameterType<?>, Object> entry : params.entrySet()) {
            IBonusParameterType<?> paramType = entry.getKey();
            Optional<Component> desc = paramType.getSimpleDescriptionCast(entry.getValue());
            if (desc.isPresent()) {
                MutableComponent line = getParameterDisplayName(paramType).copy().withStyle(ChatFormatting.DARK_AQUA)
                        .append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(desc.get().copy().withStyle(ChatFormatting.GRAY));
                lines.add(line);
            }
        }
        return lines;
    }

    public static String formatNumber(double value) {
        return NUMBER_FORMAT.format(value);
    }

    private static Component formatAttributeModifier(Holder<Attribute> attribute, AttributeModifier modifier) {
        double rawAmount = modifier.amount();
        if (Math.abs(rawAmount) < 1.0E-6d) {
            return null;
        }
        double displayAmount;
        if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                || modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
            displayAmount = rawAmount * 100.0d;
        } else if (attribute.is(Attributes.KNOCKBACK_RESISTANCE)) {
            displayAmount = rawAmount * 10.0d;
        } else {
            displayAmount = rawAmount;
        }

        boolean positive = displayAmount > 0.0d;
        String key = (positive ? "attribute.modifier.plus." : "attribute.modifier.take.") + modifier.operation().id();
        MutableComponent text = Component.translatable(
                key,
                formatNumber(Math.abs(displayAmount)),
                Component.translatable(attribute.value().getDescriptionId())
        );
        return text.withColor(positive ? 0xFF7EB6FF : 0xFFFF6E6E);
    }

    public record MaterialCostSummary(Holder<MaterialDefinition> material, int totalCost) {
    }
}
