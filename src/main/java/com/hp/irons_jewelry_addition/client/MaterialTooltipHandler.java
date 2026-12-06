package com.hp.irons_jewelry_addition.client;

import com.hp.irons_jewelry_addition.IronsJewelryAddition;
import com.hp.irons_jewelry_addition.client.book.JewelryPreviewHelper;
import com.hp.irons_jewelry_addition.config.ClientConfig;
import io.redspace.ironsjewelry.IronsJewelry;
import io.redspace.ironsjewelry.core.MaterialModifierDataHandler;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.parameters.IBonusParameterType;
import io.redspace.ironsjewelry.registry.IronsJewelryRegistries;
import io.redspace.ironsjewelry.registry.ParameterTypeRegistry;
import io.redspace.ironsjewelry.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 监听物品 Tooltip 事件：为珠宝材料物品提供按住 Ctrl 展开材料属性功能（受客户端配置开关控制）。
@EventBusSubscriber(modid = IronsJewelryAddition.MOD_ID, value = Dist.CLIENT)
public final class MaterialTooltipHandler {
    private static final TagKey<MaterialDefinition> TAG_METAL = TagKey.create(IronsJewelryRegistries.Keys.MATERIAL_REGISTRY_KEY, IronsJewelry.id("metal"));
    private static final TagKey<MaterialDefinition> TAG_GEM = TagKey.create(IronsJewelryRegistries.Keys.MATERIAL_REGISTRY_KEY, IronsJewelry.id("gem"));

    @Nullable
    private static RegistryAccess cachedRegistryAccess;
    private static Map<Item, List<Holder<MaterialDefinition>>> materialByItem = Map.of();

    private MaterialTooltipHandler() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!ClientConfig.ENABLE_CTRL_MATERIAL_TOOLTIP.get()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Holder<MaterialDefinition> material = findMaterial(mc.level.registryAccess(), stack);
        if (material == null) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        if (!Screen.hasControlDown()) {
            if (ClientConfig.SHOW_CTRL_HINT.get()) {
                tooltip.add(Component.translatable(
                        "tooltip.irons_jewelry_addition.hold_ctrl_hint",
                        Component.literal("Ctrl").withStyle(ChatFormatting.YELLOW)
                ).withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        appendMaterialDetails(tooltip, material);
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        clearCache();
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearCache();
    }

    public static void clearCache() {
        cachedRegistryAccess = null;
        materialByItem = Map.of();
    }

    @Nullable
    private static Holder<MaterialDefinition> findMaterial(RegistryAccess access, ItemStack stack) {
        ensureCache(access);
        List<Holder<MaterialDefinition>> candidates = materialByItem.get(stack.getItem());
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        for (Holder<MaterialDefinition> candidate : candidates) {
            if (candidate.value().ingredient().map(ing -> ing.test(stack)).orElse(false)) {
                return candidate;
            }
        }
        return null;
    }

    private static void ensureCache(RegistryAccess access) {
        if (cachedRegistryAccess == access) {
            return;
        }
        Map<Item, List<Holder<MaterialDefinition>>> index = new IdentityHashMap<>();
        for (Holder<MaterialDefinition> material : Utils.getEnabledMaterials(access)) {
            material.value().getIngredientItems().forEach(itemHolder -> {
                List<Holder<MaterialDefinition>> list = index.computeIfAbsent(itemHolder.value(), ignored -> new ArrayList<>(1));
                if (!list.contains(material)) {
                    list.add(material);
                }
            });
        }
        cachedRegistryAccess = access;
        materialByItem = index;
    }

    public static void appendMaterialDetails(List<Component> tooltip, Holder<MaterialDefinition> material) {
        MaterialDefinition def = material.value();
        tooltip.add(Component.translatable(
                "tooltip.irons_jewelry_addition.material_header",
                Component.translatable(def.descriptionId()).withStyle(ChatFormatting.GOLD),
                Component.literal("×" + JewelryPreviewHelper.formatNumber(def.quality())).withStyle(ChatFormatting.YELLOW)
        ).withStyle(ChatFormatting.GRAY));

        List<Component> categories = resolveCategoryNames(material);
        if (!categories.isEmpty()) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < categories.size(); i++) {
                if (i > 0) {
                    joined.append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY));
                }
                joined.append(categories.get(i));
            }
            tooltip.add(Component.translatable(
                    "tooltip.irons_jewelry_addition.material_param_line",
                    Component.translatable("tooltip.irons_jewelry_addition.material_category").withStyle(ChatFormatting.DARK_AQUA),
                    joined.withStyle(ChatFormatting.GRAY)
            ).withStyle(ChatFormatting.DARK_GRAY));
        }

        Map<IBonusParameterType<?>, Object> params = MaterialModifierDataHandler.getParametersWithOverrides(material);
        List<Map.Entry<IBonusParameterType<?>, Object>> orderedEntries = new ArrayList<>(params.entrySet());
        orderedEntries.sort(Comparator.comparingInt(e -> parameterSortOrder(e.getKey())));

        for (Map.Entry<IBonusParameterType<?>, Object> entry : orderedEntries) {
            IBonusParameterType<?> paramType = entry.getKey();
            Optional<Component> desc = paramType.getSimpleDescriptionCast(entry.getValue());
            if (desc.isEmpty()) {
                continue;
            }
            tooltip.add(Component.translatable(
                    "tooltip.irons_jewelry_addition.material_param_line",
                    JewelryPreviewHelper.getParameterDisplayName(paramType).copy().withStyle(ChatFormatting.DARK_AQUA),
                    desc.get().copy().withStyle(ChatFormatting.WHITE)
            ).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static List<Component> resolveCategoryNames(Holder<MaterialDefinition> material) {
        List<Component> result = new ArrayList<>(2);
        if (material.is(TAG_METAL)) {
            result.add(Component.translatable("tooltip.irons_jewelry_addition.category_metal"));
        }
        if (material.is(TAG_GEM)) {
            result.add(Component.translatable("tooltip.irons_jewelry_addition.category_gem"));
        }
        return result;
    }

    private static int parameterSortOrder(IBonusParameterType<?> paramType) {
        if (paramType == ParameterTypeRegistry.ATTRIBUTE_PARAMETER.get()) {
            return 0;
        }
        if (paramType == ParameterTypeRegistry.ACTION_PARAMETER.get()) {
            return 1;
        }
        if (paramType == ParameterTypeRegistry.POSITIVE_EFFECT_PARAMETER.get()) {
            return 2;
        }
        if (paramType == ParameterTypeRegistry.NEGATIVE_EFFECT_PARAMETER.get()) {
            return 3;
        }
        ResourceLocation key = IronsJewelryRegistries.PARAMETER_TYPE_REGISTRY.getKey(paramType);
        return key == null ? 100 : 10 + (key.toString().hashCode() & 0xFF);
    }
}
