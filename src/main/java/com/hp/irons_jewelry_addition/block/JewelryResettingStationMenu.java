package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.registry.ModRegistries;
import com.hp.irons_jewelry_addition.resetting.ResettingLogic;
import com.hp.irons_jewelry_addition.resetting.ResettingSettings;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.core.data.PartDefinition;
import io.redspace.ironsjewelry.core.data.PartIngredient;
import io.redspace.ironsjewelry.registry.SoundRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

// 珠宝重铸台容器菜单：绑定 5 格持久化方块实体与 1 格临时成品输出槽，支持按钮原地重铸以及左键/Shift+左键直接取出重铸成品。
public class JewelryResettingStationMenu extends AbstractContainerMenu {
    public static final int SLOT_JEWELRY = 0;
    public static final int SLOT_MATERIAL = 1;
    public static final int SLOT_TOOL = 2;
    public static final int SLOT_FUEL = 3;
    public static final int SLOT_REFUND = 4;
    public static final int CONTAINER_SLOT_COUNT = 5;
    public static final int SLOT_RESULT = 5;
    private static final int MENU_SLOT_COUNT = CONTAINER_SLOT_COUNT + 1;

    public static final int BUTTON_RESET = 0;
    public static final int BUTTON_SELECT_PART_BASE = 10;

    // 重镶台当前校验状态，客户端预览提示与服务端权威执行共用一套判定
    public enum ResetStatus {
        READY,
        NO_JEWELRY,
        INVALID_JEWELRY,
        NO_MATERIAL,
        INVALID_MATERIAL,
        INCOMPATIBLE_MATERIAL,
        SAME_MATERIAL,
        INSUFFICIENT_MATERIAL,
        MISSING_TOOL,
        MISSING_FUEL,
        REFUND_FULL
    }

    private final Container stationContainer;
    private final SimpleContainer resultContainer = new SimpleContainer(1);
    private final ContainerLevelAccess access;
    private final RegistryAccess registryAccess;
    private final ResettingSettings settings;
    private final boolean showRefundSlot;
    private final DataSlot selectedPartIndex = DataSlot.standalone();

    public static JewelryResettingStationMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        ResettingSettings syncedSettings = ResettingSettings.readFromBuf(buf);
        boolean syncedShowRefund = buf.readBoolean();
        return new JewelryResettingStationMenu(
                containerId,
                playerInventory,
                new SimpleContainer(CONTAINER_SLOT_COUNT),
                ContainerLevelAccess.NULL,
                syncedSettings,
                syncedShowRefund
        );
    }

    public JewelryResettingStationMenu(
            int containerId,
            Inventory playerInventory,
            Container stationContainer,
            ContainerLevelAccess access,
            ResettingSettings settings,
            boolean showRefundSlot
    ) {
        super(ModRegistries.JEWELRY_RESETTING_STATION_MENU.get(), containerId);
        checkContainerSize(stationContainer, CONTAINER_SLOT_COUNT);
        this.stationContainer = stationContainer;
        this.access = access;
        this.registryAccess = playerInventory.player.level().registryAccess();
        this.settings = settings;
        this.showRefundSlot = showRefundSlot;
        this.stationContainer.startOpen(playerInventory.player);
        this.addDataSlot(this.selectedPartIndex);

        // 槽位 0：饰品输入/原地重铸槽
        this.addSlot(new Slot(this.stationContainer, SLOT_JEWELRY, 14, 23) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelryData.get(stack).isValid();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                clampSelectedPartIndex();
                refreshResultSlot();
            }
        });

        // 槽位 1：新替换材料槽（接受任意已启用的珠宝材料物品）
        this.addSlot(new Slot(this.stationContainer, SLOT_MATERIAL, 66, 61) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ResettingLogic.findEnabledMaterial(JewelryResettingStationMenu.this.registryAccess, stack).isPresent();
            }

            @Override
            public void setChanged() {
                super.setChanged();
                refreshResultSlot();
            }
        });

        // 槽位 2：工具槽（默认复用珠宝拆解钳）
        this.addSlot(new Slot(this.stationContainer, SLOT_TOOL, 14, 61) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelryResettingStationMenu.this.settings.requiresTool()
                        && SalvageLogic.matchesSpec(stack, JewelryResettingStationMenu.this.settings.toolSpec());
            }

            @Override
            public void setChanged() {
                super.setChanged();
                refreshResultSlot();
            }
        });

        // 槽位 3：助熔剂槽（默认烈焰粉）
        this.addSlot(new Slot(this.stationContainer, SLOT_FUEL, 40, 61) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelryResettingStationMenu.this.settings.requiresFuel()
                        && SalvageLogic.matchesSpec(stack, JewelryResettingStationMenu.this.settings.fuelSpec());
            }

            @Override
            public void setChanged() {
                super.setChanged();
                refreshResultSlot();
            }
        });

        // 槽位 4：可选旧材料返还槽（默认 oldMaterialReturnRatio=0 且空槽时隐藏在屏外保持极简面板）
        int refundX = this.showRefundSlot ? 145 : -2000;
        int refundY = this.showRefundSlot ? 61 : -2000;
        this.addSlot(new Slot(this.stationContainer, SLOT_REFUND, refundX, refundY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                refreshResultSlot();
            }
        });

        // 槽位 5：右侧重铸成品输出槽（仅满足全部重铸条件时产出实际成品，支持左键/Shift+左键直接重铸并取出，不存入方块实体）
        this.addSlot(new Slot(this.resultContainer, 0, 145, 23) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return canReset() && !getPreviewResultStack().isEmpty();
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                handleTakeResult(player);
            }
        });

        // 玩家背包（3×9）
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 100 + row * 18));
            }
        }
        // 玩家快捷栏（1×9）
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 158));
        }

        clampSelectedPartIndex();
        refreshResultSlot();
    }

    public ResettingSettings getSettings() {
        return this.settings;
    }

    public boolean isRefundSlotVisible() {
        return this.showRefundSlot;
    }

    public List<PartIngredient> getOrderedParts() {
        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        if (jewelryStack.isEmpty()) {
            return List.of();
        }
        return ResettingLogic.getOrderedParts(JewelryData.get(jewelryStack));
    }

    public int getSelectedPartIndex() {
        List<PartIngredient> parts = getOrderedParts();
        if (parts.isEmpty()) {
            return 0;
        }
        return Mth.clamp(this.selectedPartIndex.get(), 0, parts.size() - 1);
    }

    @Nullable
    public PartIngredient getSelectedPart() {
        List<PartIngredient> parts = getOrderedParts();
        if (parts.isEmpty()) {
            return null;
        }
        return parts.get(getSelectedPartIndex());
    }

    @Nullable
    public Holder<MaterialDefinition> getCurrentMaterialForPart(PartIngredient partIngredient) {
        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        if (jewelryStack.isEmpty()) {
            return null;
        }
        JewelryData data = JewelryData.get(jewelryStack);
        if (!data.isValid()) {
            return null;
        }
        return data.parts().get(partIngredient.part());
    }

    public int getRequiredMaterialCost() {
        PartIngredient selected = getSelectedPart();
        if (selected == null) {
            return 0;
        }
        return ResettingLogic.computeRequiredMaterialCost(selected, this.settings);
    }

    private void clampSelectedPartIndex() {
        List<PartIngredient> parts = getOrderedParts();
        if (parts.isEmpty()) {
            this.selectedPartIndex.set(0);
        } else {
            this.selectedPartIndex.set(Mth.clamp(this.selectedPartIndex.get(), 0, parts.size() - 1));
        }
    }

    // 实时构造预览成品：只要饰品合法且放入了适用且不同于当前材料的新材料，即显示成品预览供玩家核对新属性
    public ItemStack getPreviewResultStack() {
        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        if (jewelryStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        JewelryData data = JewelryData.get(jewelryStack);
        if (!data.isValid()) {
            return ItemStack.EMPTY;
        }
        PartIngredient selected = getSelectedPart();
        if (selected == null) {
            return ItemStack.EMPTY;
        }
        ItemStack materialStack = this.stationContainer.getItem(SLOT_MATERIAL);
        Optional<Holder<MaterialDefinition>> newMatOpt = ResettingLogic.findEnabledMaterial(this.registryAccess, materialStack);
        if (newMatOpt.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Holder<MaterialDefinition> newMat = newMatOpt.get();
        if (!selected.part().value().canUseMaterial(newMat)) {
            return ItemStack.EMPTY;
        }
        Holder<MaterialDefinition> currentMat = data.parts().get(selected.part());
        if (newMat.equals(currentMat)) {
            return ItemStack.EMPTY;
        }
        return ResettingLogic.buildResetResultStack(jewelryStack, selected.part(), newMat);
    }

    public ResetStatus evaluateStatus() {
        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        if (jewelryStack.isEmpty()) {
            return ResetStatus.NO_JEWELRY;
        }
        JewelryData data = JewelryData.get(jewelryStack);
        List<PartIngredient> parts = ResettingLogic.getOrderedParts(data);
        if (!data.isValid() || parts.isEmpty()) {
            return ResetStatus.INVALID_JEWELRY;
        }
        PartIngredient selected = parts.get(Mth.clamp(this.selectedPartIndex.get(), 0, parts.size() - 1));
        ItemStack materialStack = this.stationContainer.getItem(SLOT_MATERIAL);
        if (materialStack.isEmpty()) {
            return ResetStatus.NO_MATERIAL;
        }
        Optional<Holder<MaterialDefinition>> newMatOpt = ResettingLogic.findEnabledMaterial(this.registryAccess, materialStack);
        if (newMatOpt.isEmpty()) {
            return ResetStatus.INVALID_MATERIAL;
        }
        Holder<MaterialDefinition> newMat = newMatOpt.get();
        if (!selected.part().value().canUseMaterial(newMat)) {
            return ResetStatus.INCOMPATIBLE_MATERIAL;
        }
        Holder<MaterialDefinition> currentMat = data.parts().get(selected.part());
        if (newMat.equals(currentMat)) {
            return ResetStatus.SAME_MATERIAL;
        }
        int requiredCost = ResettingLogic.computeRequiredMaterialCost(selected, this.settings);
        if (requiredCost > 0 && materialStack.getCount() < requiredCost) {
            return ResetStatus.INSUFFICIENT_MATERIAL;
        }
        if (this.settings.requiresTool() && !SalvageLogic.hasEnoughCost(this.stationContainer.getItem(SLOT_TOOL), this.settings.toolSpec(), this.settings.toolCost())) {
            return ResetStatus.MISSING_TOOL;
        }
        if (this.settings.requiresFuel() && !SalvageLogic.hasEnoughCost(this.stationContainer.getItem(SLOT_FUEL), this.settings.fuelSpec(), this.settings.fuelCost())) {
            return ResetStatus.MISSING_FUEL;
        }
        if (this.settings.hasOldReturn()) {
            SalvageLogic.MaterialReturnEntry oldReturn = ResettingLogic.computeOldMaterialReturn(currentMat, selected.materialCost(), this.settings);
            List<ItemStack> maxRefund = ResettingLogic.buildMaxRefundStacks(oldReturn);
            if (!maxRefund.isEmpty() && !SalvageLogic.canFitAll(this.stationContainer, SLOT_REFUND, 1, maxRefund)) {
                return ResetStatus.REFUND_FULL;
            }
        }
        return ResetStatus.READY;
    }

    public boolean canReset() {
        return evaluateStatus() == ResetStatus.READY;
    }

    // 同步右侧重铸成品槽：仅满足全部重铸条件时放入真实成品，未就绪时保持空槽防止未付费取出与刷物品
    public void refreshResultSlot() {
        ItemStack desired = canReset() ? getPreviewResultStack() : ItemStack.EMPTY;
        ItemStack current = this.resultContainer.getItem(0);
        if (!ItemStack.matches(current, desired)) {
            this.resultContainer.setItem(0, desired);
        }
    }

    @Override
    public void broadcastChanges() {
        refreshResultSlot();
        super.broadcastChanges();
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.stationContainer) {
            clampSelectedPartIndex();
            refreshResultSlot();
        }
    }

    @Override
    public void setData(int id, int data) {
        super.setData(id, data);
        refreshResultSlot();
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.resultContainer && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId == SLOT_RESULT) {
            refreshResultSlot();
        }
        super.clicked(slotId, button, clickType, player);
    }

    private void handleTakeResult(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            executeReset(serverPlayer, false);
            return;
        }
        // 客户端预测：取出重铸成品后立刻清空原饰品槽与输出槽，由服务端随后同步精确材料与返还槽状态
        if (canReset()) {
            this.stationContainer.setItem(SLOT_JEWELRY, ItemStack.EMPTY);
            refreshResultSlot();
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= BUTTON_SELECT_PART_BASE) {
            int targetIdx = id - BUTTON_SELECT_PART_BASE;
            List<PartIngredient> parts = getOrderedParts();
            if (targetIdx >= 0 && targetIdx < parts.size()) {
                this.selectedPartIndex.set(targetIdx);
                refreshResultSlot();
                this.broadcastChanges();
                return true;
            }
            return false;
        }
        if (id != BUTTON_RESET) {
            return false;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return canReset();
        }
        return executeReset(serverPlayer, true);
    }

    // 服务端权威执行重铸：keepInPlace=true 时原地更新槽位 0（按钮重铸，方便连续换多部件）；false 时清空槽位 0（成品已被玩家从右侧槽直接取走）
    private boolean executeReset(ServerPlayer serverPlayer, boolean keepInPlace) {
        if (!canReset()) {
            return false;
        }

        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        JewelryData data = JewelryData.get(jewelryStack);
        List<PartIngredient> parts = ResettingLogic.getOrderedParts(data);
        PartIngredient selected = parts.get(Mth.clamp(this.selectedPartIndex.get(), 0, parts.size() - 1));
        ItemStack materialStack = this.stationContainer.getItem(SLOT_MATERIAL);
        Optional<Holder<MaterialDefinition>> newMatOpt = ResettingLogic.findEnabledMaterial(this.registryAccess, materialStack);
        if (newMatOpt.isEmpty()) {
            return false;
        }
        Holder<MaterialDefinition> newMat = newMatOpt.get();
        Holder<MaterialDefinition> oldMat = data.parts().get(selected.part());
        ItemStack updatedJewelry = ResettingLogic.buildResetResultStack(jewelryStack, selected.part(), newMat);
        if (updatedJewelry.isEmpty()) {
            return false;
        }

        // 若启用了旧材料返还，先校验并掷出实际返还数量
        List<ItemStack> actualRefund = List.of();
        if (this.settings.hasOldReturn()) {
            SalvageLogic.MaterialReturnEntry refundEntry = ResettingLogic.computeOldMaterialReturn(oldMat, selected.materialCost(), this.settings);
            actualRefund = ResettingLogic.rollActualRefundStacks(refundEntry, serverPlayer.getRandom());
            if (!actualRefund.isEmpty() && !SalvageLogic.canFitAll(this.stationContainer, SLOT_REFUND, 1, actualRefund)) {
                return false;
            }
        }

        // 1. 扣除新材料数量
        int requiredCost = ResettingLogic.computeRequiredMaterialCost(selected, this.settings);
        if (requiredCost > 0) {
            materialStack.shrink(requiredCost);
            if (materialStack.isEmpty()) {
                this.stationContainer.setItem(SLOT_MATERIAL, ItemStack.EMPTY);
            }
        }

        // 2. 扣除工具耐久/数量
        if (this.settings.requiresTool()) {
            ItemStack toolStack = this.stationContainer.getItem(SLOT_TOOL);
            SalvageLogic.consumeCost(toolStack, this.settings.toolCost(), serverPlayer);
            if (toolStack.isEmpty()) {
                this.stationContainer.setItem(SLOT_TOOL, ItemStack.EMPTY);
            }
        }

        // 3. 扣除助熔剂数量/耐久
        if (this.settings.requiresFuel()) {
            ItemStack fuelStack = this.stationContainer.getItem(SLOT_FUEL);
            SalvageLogic.consumeCost(fuelStack, this.settings.fuelCost(), serverPlayer);
            if (fuelStack.isEmpty()) {
                this.stationContainer.setItem(SLOT_FUEL, ItemStack.EMPTY);
            }
        }

        // 4. 按模式更新或清空槽位 0 中的原饰品
        this.stationContainer.setItem(SLOT_JEWELRY, keepInPlace ? updatedJewelry : ItemStack.EMPTY);

        // 5. 若有旧材料返还则写入槽位 4
        if (!actualRefund.isEmpty()) {
            SalvageLogic.insertOutputs(this.stationContainer, SLOT_REFUND, 1, actualRefund, serverPlayer);
        }
        this.stationContainer.setChanged();

        // 6. 播放珠宝工艺与锻造台重铸音效
        this.access.execute((level, pos) -> {
            level.playSound(null, pos, SoundRegistry.JEWELCRAFT.get(), SoundSource.BLOCKS, 0.9F, 1.0F + level.random.nextFloat() * 0.14F);
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.55F, 1.15F + level.random.nextFloat() * 0.12F);
        });

        refreshResultSlot();
        this.broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack originalCopy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            originalCopy = stackInSlot.copy();

            int playerInvStart = MENU_SLOT_COUNT;
            int playerHotbarStart = playerInvStart + 27;
            int playerInvEnd = playerHotbarStart + 9;

            if (index == SLOT_RESULT) {
                if (!canReset()) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stackInSlot, playerInvStart, playerInvEnd, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, originalCopy);
                slot.setByPlayer(ItemStack.EMPTY);
                slot.onTake(player, originalCopy);
                return ItemStack.EMPTY;
            }

            if (index < CONTAINER_SLOT_COUNT) {
                if (!this.moveItemStackTo(stackInSlot, playerInvStart, playerInvEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                boolean moved = false;
                if (JewelryData.get(stackInSlot).isValid()) {
                    moved = this.moveItemStackTo(stackInSlot, SLOT_JEWELRY, SLOT_JEWELRY + 1, false);
                } else {
                    if (this.settings.requiresTool() && SalvageLogic.matchesSpec(stackInSlot, this.settings.toolSpec())) {
                        moved = this.moveItemStackTo(stackInSlot, SLOT_TOOL, SLOT_TOOL + 1, false);
                    }
                    if (!moved && this.settings.requiresFuel() && SalvageLogic.matchesSpec(stackInSlot, this.settings.fuelSpec())) {
                        moved = this.moveItemStackTo(stackInSlot, SLOT_FUEL, SLOT_FUEL + 1, false);
                    }
                    if (!moved && ResettingLogic.findEnabledMaterial(this.registryAccess, stackInSlot).isPresent()) {
                        moved = this.moveItemStackTo(stackInSlot, SLOT_MATERIAL, SLOT_MATERIAL + 1, false);
                    }
                }

                if (!moved) {
                    if (index >= playerHotbarStart) {
                        if (!this.moveItemStackTo(stackInSlot, playerInvStart, playerHotbarStart, false)) {
                            return ItemStack.EMPTY;
                        }
                    } else if (!this.moveItemStackTo(stackInSlot, playerHotbarStart, playerInvEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stackInSlot.getCount() == originalCopy.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stackInSlot);
            refreshResultSlot();
        }
        return originalCopy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.stationContainer.stillValid(player)
                && stillValid(this.access, player, ModRegistries.JEWELRY_RESETTING_STATION_BLOCK.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.stationContainer.stopOpen(player);
    }
}
