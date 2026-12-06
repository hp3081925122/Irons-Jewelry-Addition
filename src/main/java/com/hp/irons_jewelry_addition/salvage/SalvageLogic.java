package com.hp.irons_jewelry_addition.salvage;

import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 饰品拆解核心逻辑：解析饰品配方部件、按材料合并计算返还数量、校验槽位容量与扣除耗材。
public final class SalvageLogic {
    private static final double EPSILON = 1.0E-6D;

    private SalvageLogic() {
    }

    // 单种材料的返还分析结果
    public record MaterialReturnEntry(
            Holder<MaterialDefinition> material,
            ItemStack templateStack,
            int originalCost,
            int minCount,
            int maxCount,
            double bonusChance
    ) {
        public boolean hasAnyReturn() {
            return this.maxCount > 0 && !this.templateStack.isEmpty();
        }
    }

    // 整件饰品的拆解分析结果（同时记录有效返还项与向下取整归零项，便于界面向玩家透明提示）
    public record SalvageAnalysis(
            boolean validJewelry,
            List<MaterialReturnEntry> recoverableEntries,
            List<MaterialReturnEntry> zeroedEntries
    ) {
        public static final SalvageAnalysis EMPTY = new SalvageAnalysis(false, List.of(), List.of());

        public boolean hasRecoverableOutput() {
            return !this.recoverableEntries.isEmpty();
        }
    }

    // 校验给定物品是否匹配配置中的物品 ID 或 #标签（支持英文逗号分隔多项）
    public static boolean matchesSpec(ItemStack stack, String spec) {
        if (stack.isEmpty() || spec == null || spec.isBlank()) {
            return false;
        }
        for (String part : spec.split(",")) {
            if (matchesSingleSpec(stack, part.trim())) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesSingleSpec(ItemStack stack, String trimmed) {
        if (trimmed.isEmpty()) {
            return false;
        }
        if (trimmed.startsWith("#")) {
            ResourceLocation tagId = ResourceLocation.tryParse(trimmed.substring(1));
            if (tagId == null) {
                return false;
            }
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, tagId);
            return stack.is(tagKey);
        }
        ResourceLocation itemId = ResourceLocation.tryParse(trimmed);
        if (itemId == null) {
            return false;
        }
        ResourceLocation actualId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return itemId.equals(actualId);
    }

    // 判断输入槽中的物品是否满足所需消耗（耐久物品看剩余耐久，堆叠物品看数量）
    public static boolean hasEnoughCost(ItemStack stack, String spec, int cost) {
        if (cost <= 0 || spec == null || spec.isBlank()) {
            return true;
        }
        if (!matchesSpec(stack, spec)) {
            return false;
        }
        if (stack.isDamageableItem()) {
            int remaining = stack.getMaxDamage() - stack.getDamageValue();
            return remaining >= cost;
        }
        return stack.getCount() >= cost;
    }

    // 在服务端执行一次耗材/工具耐久扣除（带耐久物品走原版 hurtAndBreak，堆叠物品直接 shrink）
    public static void consumeCost(ItemStack stack, int cost, ServerPlayer player) {
        if (cost <= 0 || stack.isEmpty()) {
            return;
        }
        if (stack.isDamageableItem()) {
            stack.hurtAndBreak(cost, player.serverLevel(), player, broken -> {});
        } else {
            stack.shrink(cost);
        }
    }

    // 解析配置物品/标签的可读名称（支持逗号分隔多项），用于空槽提示
    public static Component getSpecDisplayName(String spec) {
        if (spec == null || spec.isBlank()) {
            return Component.literal("-");
        }
        String[] parts = spec.split(",");
        net.minecraft.network.chat.MutableComponent result = Component.empty();
        int added = 0;
        for (String raw : parts) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (added > 0) {
                result.append(Component.literal(" / "));
            }
            result.append(getSingleSpecDisplayName(trimmed));
            added++;
        }
        return added == 0 ? Component.literal("-") : result;
    }

    private static Component getSingleSpecDisplayName(String trimmed) {
        if (trimmed.startsWith("#")) {
            ResourceLocation tagId = ResourceLocation.tryParse(trimmed.substring(1));
            if (tagId != null) {
                String tagKey = "tag.item." + tagId.getNamespace() + "." + tagId.getPath().replace('/', '.');
                if (Language.getInstance().has(tagKey)) {
                    return Component.translatable(tagKey);
                }
            }
            return Component.literal(trimmed);
        }
        ResourceLocation id = ResourceLocation.tryParse(trimmed);
        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                return item.getDescription();
            }
        }
        return Component.literal(trimmed);
    }

    // 分析饰品可拆解出的全部材料（先合并相同材料的总消耗再乘以返还比例）
    public static SalvageAnalysis analyzeJewelry(ItemStack jewelryStack, SalvageSettings settings) {
        if (jewelryStack.isEmpty()) {
            return SalvageAnalysis.EMPTY;
        }
        JewelryData data = JewelryData.get(jewelryStack);
        if (!data.isValid() || data.pattern() == null) {
            return SalvageAnalysis.EMPTY;
        }

        Map<Holder<MaterialDefinition>, Integer> totalCostByMaterial = new LinkedHashMap<>();
        Map<Holder<PartDefinition>, Holder<MaterialDefinition>> partsMap = data.parts();
        for (PartIngredient partIngredient : data.pattern().value().partTemplate()) {
            Holder<MaterialDefinition> material = partsMap.get(partIngredient.part());
            if (material == null) {
                continue;
            }
            int cost = Math.max(0, partIngredient.materialCost());
            if (cost <= 0) {
                continue;
            }
            totalCostByMaterial.merge(material, cost, Integer::sum);
        }

        List<MaterialReturnEntry> recoverable = new ArrayList<>();
        List<MaterialReturnEntry> zeroed = new ArrayList<>();
        double ratio = Math.max(0.0D, Math.min(1.0D, settings.returnRatio()));

        for (Map.Entry<Holder<MaterialDefinition>, Integer> entry : totalCostByMaterial.entrySet()) {
            Holder<MaterialDefinition> material = entry.getKey();
            int originalCost = entry.getValue();
            ItemStack representative = resolveRepresentativeStack(material.value());
            if (representative.isEmpty()) {
                continue;
            }

            double exact = originalCost * ratio;
            int minCount;
            int maxCount;
            double bonusChance = 0.0D;

            switch (settings.roundingMode()) {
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

            MaterialReturnEntry returnEntry = new MaterialReturnEntry(
                    material,
                    representative,
                    originalCost,
                    minCount,
                    maxCount,
                    bonusChance
            );
            if (returnEntry.hasAnyReturn()) {
                recoverable.add(returnEntry);
            } else {
                zeroed.add(returnEntry);
            }
        }

        return new SalvageAnalysis(true, List.copyOf(recoverable), List.copyOf(zeroed));
    }

    // 计算最大可能产物堆叠列表，用于拆解前校验输出槽空间是否绝对足够
    public static List<ItemStack> buildMaxOutputStacks(SalvageAnalysis analysis) {
        List<ItemStack> stacks = new ArrayList<>();
        for (MaterialReturnEntry entry : analysis.recoverableEntries()) {
            appendSplitStacks(stacks, entry.templateStack(), entry.maxCount());
        }
        return stacks;
    }

    // 实际执行拆解产出（FLOOR/CEIL 下确定产出，PROBABILITY 下按小数概率随机判定额外 +1）
    public static List<ItemStack> rollActualOutputStacks(SalvageAnalysis analysis, RandomSource random) {
        List<ItemStack> stacks = new ArrayList<>();
        for (MaterialReturnEntry entry : analysis.recoverableEntries()) {
            int count = entry.minCount();
            if (entry.maxCount() > entry.minCount() && random.nextDouble() < entry.bonusChance()) {
                count = entry.maxCount();
            }
            if (count > 0) {
                appendSplitStacks(stacks, entry.templateStack(), count);
            }
        }
        return stacks;
    }

    // 模拟将全部目标产物合并进容器指定输出区间，确保不丢弃任何一件物品
    public static boolean canFitAll(Container container, int startSlot, int slotCount, List<ItemStack> toInsert) {
        ItemStack[] sim = new ItemStack[slotCount];
        for (int i = 0; i < slotCount; i++) {
            sim[i] = container.getItem(startSlot + i).copy();
        }
        for (ItemStack raw : toInsert) {
            if (raw.isEmpty()) {
                continue;
            }
            int remaining = raw.getCount();
            int maxStack = Math.min(raw.getMaxStackSize(), container.getMaxStackSize());
            // 先尝试叠加到已有相同物品的槽位
            for (int i = 0; i < slotCount && remaining > 0; i++) {
                if (!sim[i].isEmpty() && ItemStack.isSameItemSameComponents(sim[i], raw)) {
                    int space = maxStack - sim[i].getCount();
                    if (space > 0) {
                        int moved = Math.min(space, remaining);
                        sim[i].grow(moved);
                        remaining -= moved;
                    }
                }
            }
            // 再放入空槽位
            for (int i = 0; i < slotCount && remaining > 0; i++) {
                if (sim[i].isEmpty()) {
                    int moved = Math.min(maxStack, remaining);
                    sim[i] = raw.copyWithCount(moved);
                    remaining -= moved;
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    // 将拆解产物写入容器指定输出区间，若因异常情况仍有剩余则安全返还玩家背包
    public static void insertOutputs(Container container, int startSlot, int slotCount, List<ItemStack> outputs, ServerPlayer player) {
        for (ItemStack raw : outputs) {
            if (raw.isEmpty()) {
                continue;
            }
            ItemStack remaining = raw.copy();
            int maxStack = Math.min(remaining.getMaxStackSize(), container.getMaxStackSize());
            for (int i = 0; i < slotCount && !remaining.isEmpty(); i++) {
                ItemStack existing = container.getItem(startSlot + i);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                    int space = maxStack - existing.getCount();
                    if (space > 0) {
                        int moved = Math.min(space, remaining.getCount());
                        existing.grow(moved);
                        remaining.shrink(moved);
                    }
                }
            }
            for (int i = 0; i < slotCount && !remaining.isEmpty(); i++) {
                if (container.getItem(startSlot + i).isEmpty()) {
                    int moved = Math.min(maxStack, remaining.getCount());
                    container.setItem(startSlot + i, remaining.copyWithCount(moved));
                    remaining.shrink(moved);
                }
            }
            if (!remaining.isEmpty()) {
                player.getInventory().placeItemBackInInventory(remaining);
            }
        }
        container.setChanged();
    }

    private static ItemStack resolveRepresentativeStack(MaterialDefinition material) {
        Optional<Ingredient> opt = material.ingredient();
        if (opt.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack[] items = opt.get().getItems();
        for (ItemStack candidate : items) {
            if (!candidate.isEmpty()) {
                return candidate.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    private static void appendSplitStacks(List<ItemStack> target, ItemStack template, int count) {
        int remaining = count;
        int maxStack = Math.max(1, template.getMaxStackSize());
        while (remaining > 0) {
            int batch = Math.min(maxStack, remaining);
            target.add(template.copyWithCount(batch));
            remaining -= batch;
        }
    }
}
