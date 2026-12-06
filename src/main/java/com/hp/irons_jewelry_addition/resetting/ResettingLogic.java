package com.hp.irons_jewelry_addition.resetting;

import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import io.redspace.ironsjewelry.utils.Utils;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 珠宝重镶核心逻辑：解析饰品有序部件、匹配合法启用材料、计算重镶消耗、构造替换后的成品与可选旧材料返还。
public final class ResettingLogic {
    private static final double EPSILON = 1.0E-6D;

    private ResettingLogic() {
    }

    // 返回饰品按绘制顺序排列的全部部件列表，保证客户端按钮顺序与服务端索引 100% 一致
    public static List<PartIngredient> getOrderedParts(JewelryData data) {
        if (!data.isValid() || data.pattern() == null) {
            return List.of();
        }
        return data.pattern().value().partTemplate().stream()
                .sorted(Comparator.comparingInt(PartIngredient::drawOrder))
                .toList();
    }

    // 在全部已启用的珠宝材料中查找与当前物品匹配的材质定义，确保禁用材料无法通过重镶台绕过限制
    public static Optional<Holder<MaterialDefinition>> findEnabledMaterial(@Nullable RegistryAccess access, ItemStack stack) {
        if (access == null || stack.isEmpty()) {
            return Optional.empty();
        }
        for (Holder<MaterialDefinition> material : Utils.getEnabledMaterials(access)) {
            if (material.value().ingredient().map(ing -> ing.test(stack)).orElse(false)) {
                return Optional.of(material);
            }
        }
        return Optional.empty();
    }

    // 计算替换指定部件所需的新材料数量（默认倍率 1.0 与部件原消耗一致）
    public static int computeRequiredMaterialCost(PartIngredient part, ResettingSettings settings) {
        int baseCost = Math.max(0, part.materialCost());
        if (baseCost <= 0 || settings.materialCostMultiplier() <= EPSILON) {
            return 0;
        }
        return Math.max(1, (int) Math.ceil(baseCost * settings.materialCostMultiplier() - EPSILON));
    }

    // 获取材质的首个代表物品图标栈（同时用于部件图标渲染与旧材料返还模板）
    public static ItemStack resolveRepresentativeStack(@Nullable Holder<MaterialDefinition> material) {
        if (material == null) {
            return ItemStack.EMPTY;
        }
        return material.value().getIngredientItems()
                .map(ItemStack::new)
                .filter(stack -> !stack.isEmpty())
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }

    // 构造替换单个部件材料后的新饰品物品栈，完整保留原物品的自定义名称、附魔及其他数据组件
    public static ItemStack buildResetResultStack(
            ItemStack originalJewelry,
            Holder<PartDefinition> targetPart,
            Holder<MaterialDefinition> newMaterial
    ) {
        if (originalJewelry.isEmpty()) {
            return ItemStack.EMPTY;
        }
        JewelryData data = JewelryData.get(originalJewelry);
        if (!data.isValid() || data.pattern() == null) {
            return ItemStack.EMPTY;
        }
        Map<Holder<PartDefinition>, Holder<MaterialDefinition>> updatedParts = new HashMap<>(data.parts());
        updatedParts.put(targetPart, newMaterial);
        ItemStack result = originalJewelry.copyWithCount(1);
        JewelryData.set(result, new JewelryData(data.pattern(), updatedParts));
        return result;
    }

    // 按配置计算被替换下来的旧材料返还预期（默认 oldReturnRatio=0.0 时返回空返还）
    @Nullable
    public static SalvageLogic.MaterialReturnEntry computeOldMaterialReturn(
            @Nullable Holder<MaterialDefinition> oldMaterial,
            int originalPartCost,
            ResettingSettings settings
    ) {
        if (oldMaterial == null || originalPartCost <= 0 || !settings.hasOldReturn()) {
            return null;
        }
        ItemStack representative = resolveRepresentativeStack(oldMaterial);
        if (representative.isEmpty()) {
            return null;
        }
        double ratio = Math.max(0.0D, Math.min(1.0D, settings.oldReturnRatio()));
        double exact = originalPartCost * ratio;
        int minCount;
        int maxCount;
        double bonusChance = 0.0D;

        switch (settings.oldRoundingMode()) {
            case FLOOR -> {
                int floored = (int) Math.floor(exact + EPSILON);
                minCount = floored;
                maxCount = floored;
            }
            case CEIL -> {
                int ceiled = exact <= EPSILON ? 0 : (int) Math.ceil(exact - EPSILON);
                minCount = ceiled;
                maxCount = ceiled;
            }
            case PROBABILITY -> {
                int base = (int) Math.floor(exact + EPSILON);
                double frac = Math.max(0.0D, exact - base);
                minCount = base;
                if (frac > EPSILON) {
                    maxCount = base + 1;
                    bonusChance = Math.min(1.0D, frac);
                } else {
                    maxCount = base;
                }
            }
            default -> {
                int floored = (int) Math.floor(exact + EPSILON);
                minCount = floored;
                maxCount = floored;
            }
        }

        SalvageLogic.MaterialReturnEntry entry = new SalvageLogic.MaterialReturnEntry(
                oldMaterial,
                representative,
                originalPartCost,
                minCount,
                maxCount,
                bonusChance
        );
        return entry.hasAnyReturn() ? entry : null;
    }

    public static List<ItemStack> buildMaxRefundStacks(@Nullable SalvageLogic.MaterialReturnEntry entry) {
        if (entry == null || !entry.hasAnyReturn()) {
            return List.of();
        }
        return splitStacks(entry.templateStack(), entry.maxCount());
    }

    public static List<ItemStack> rollActualRefundStacks(@Nullable SalvageLogic.MaterialReturnEntry entry, RandomSource random) {
        if (entry == null || !entry.hasAnyReturn()) {
            return List.of();
        }
        int count = entry.minCount();
        if (entry.maxCount() > entry.minCount() && random.nextDouble() < entry.bonusChance()) {
            count = entry.maxCount();
        }
        return count > 0 ? splitStacks(entry.templateStack(), count) : List.of();
    }

    private static List<ItemStack> splitStacks(ItemStack template, int count) {
        List<ItemStack> target = new ArrayList<>();
        int remaining = count;
        int maxStack = Math.max(1, template.getMaxStackSize());
        while (remaining > 0) {
            int batch = Math.min(maxStack, remaining);
            target.add(template.copyWithCount(batch));
            remaining -= batch;
        }
        return target;
    }
}
