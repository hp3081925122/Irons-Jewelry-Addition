package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.registry.ModRegistries;
import com.hp.irons_jewelry_addition.resetting.ResettingLogic;
import com.hp.irons_jewelry_addition.resetting.ResettingSettings;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import io.redspace.ironsjewelry.core.data.JewelryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

// 珠宝重镶台方块实体：持久化保存饰品、新材料、拆解钳、助熔剂与可选返还槽，支持漏斗自动补充耗材与抽出返还材料。
public class JewelryResettingStationBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    private static final Component CONTAINER_TITLE = Component.translatable("container.irons_jewelry_addition.jewelry_resetting_station");

    private static final int[] AUTOMATION_INPUT_AND_REFUND_SLOTS = {
            JewelryResettingStationMenu.SLOT_TOOL,
            JewelryResettingStationMenu.SLOT_FUEL,
            JewelryResettingStationMenu.SLOT_REFUND
    };
    private static final int[] REFUND_ONLY_SLOTS = {
            JewelryResettingStationMenu.SLOT_REFUND
    };

    private NonNullList<ItemStack> items = NonNullList.withSize(JewelryResettingStationMenu.CONTAINER_SLOT_COUNT, ItemStack.EMPTY);

    public JewelryResettingStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.JEWELRY_RESETTING_STATION_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(JewelryResettingStationMenu.CONTAINER_SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items, registries);
    }

    @Override
    public @NotNull Component getDisplayName() {
        return CONTAINER_TITLE;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        ContainerLevelAccess access = this.level != null
                ? ContainerLevelAccess.create(this.level, this.worldPosition)
                : ContainerLevelAccess.NULL;
        ResettingSettings settings = ResettingSettings.fromConfig();
        boolean showRefundSlot = settings.hasOldReturn() || !this.items.get(JewelryResettingStationMenu.SLOT_REFUND).isEmpty();
        return new JewelryResettingStationMenu(containerId, playerInventory, this, access, settings, showRefundSlot);
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public @NotNull ItemStack getItem(int slot) {
        if (slot < 0 || slot >= this.items.size()) {
            return ItemStack.EMPTY;
        }
        return this.items.get(slot);
    }

    @Override
    public @NotNull ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) {
            this.setChanged();
        }
        return result;
    }

    @Override
    public @NotNull ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, @NotNull ItemStack stack) {
        if (slot < 0 || slot >= this.items.size()) {
            return;
        }
        this.items.set(slot, stack);
        int limit = getMaxStackSize(stack);
        if (slot == JewelryResettingStationMenu.SLOT_JEWELRY) {
            limit = 1;
        }
        if (stack.getCount() > limit) {
            stack.setCount(limit);
        }
        this.setChanged();
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResettingSettings settings = ResettingSettings.fromConfig();
        if (slot == JewelryResettingStationMenu.SLOT_JEWELRY) {
            return this.items.get(slot).isEmpty() && JewelryData.get(stack).isValid();
        }
        if (slot == JewelryResettingStationMenu.SLOT_MATERIAL) {
            return this.level == null || ResettingLogic.findEnabledMaterial(this.level.registryAccess(), stack).isPresent();
        }
        if (slot == JewelryResettingStationMenu.SLOT_TOOL) {
            return settings.requiresTool() && SalvageLogic.matchesSpec(stack, settings.toolSpec());
        }
        if (slot == JewelryResettingStationMenu.SLOT_FUEL) {
            return settings.requiresFuel() && SalvageLogic.matchesSpec(stack, settings.fuelSpec());
        }
        return false;
    }

    @Override
    public int @NotNull [] getSlotsForFace(@NotNull Direction side) {
        // 漏斗/管道仅自动补充工具与助熔剂，并仅从返还槽抽出；绝不误抽玩家手动放入的饰品与新材料
        return side == Direction.DOWN ? REFUND_ONLY_SLOTS : AUTOMATION_INPUT_AND_REFUND_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, @NotNull ItemStack stack, @Nullable Direction direction) {
        if (direction == Direction.DOWN) {
            return false;
        }
        if (slot != JewelryResettingStationMenu.SLOT_TOOL && slot != JewelryResettingStationMenu.SLOT_FUEL) {
            return false;
        }
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, @NotNull ItemStack stack, @NotNull Direction direction) {
        return slot == JewelryResettingStationMenu.SLOT_REFUND;
    }
}
