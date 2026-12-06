package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.registry.ModRegistries;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import com.hp.irons_jewelry_addition.salvage.SalvageSettings;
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

// 饰品拆解台方块实体：持久化保存 9 个槽位物品，并通过 WorldlyContainer 支持漏斗与管道自动输入/输出。
public class JewelrySalvageStationBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    private static final Component CONTAINER_TITLE = Component.translatable("container.irons_jewelry_addition.jewelry_salvage_station");

    private static final int[] ALL_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] OUTPUT_SLOTS = {3, 4, 5, 6, 7, 8};

    private NonNullList<ItemStack> items = NonNullList.withSize(JewelrySalvageStationMenu.CONTAINER_SLOT_COUNT, ItemStack.EMPTY);

    public JewelrySalvageStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.JEWELRY_SALVAGE_STATION_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(JewelrySalvageStationMenu.CONTAINER_SLOT_COUNT, ItemStack.EMPTY);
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
        return new JewelrySalvageStationMenu(containerId, playerInventory, this, access, SalvageSettings.fromConfig());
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
        if (slot == JewelrySalvageStationMenu.SLOT_JEWELRY) {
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
        SalvageSettings settings = SalvageSettings.fromConfig();
        if (slot == JewelrySalvageStationMenu.SLOT_JEWELRY) {
            return this.items.get(slot).isEmpty() && JewelryData.get(stack).isValid();
        }
        if (slot == JewelrySalvageStationMenu.SLOT_TOOL) {
            return settings.requiresTool() && SalvageLogic.matchesSpec(stack, settings.toolSpec());
        }
        if (slot == JewelrySalvageStationMenu.SLOT_FUEL) {
            return settings.requiresFuel() && SalvageLogic.matchesSpec(stack, settings.fuelSpec());
        }
        return false;
    }

    @Override
    public int @NotNull [] getSlotsForFace(@NotNull Direction side) {
        // 底面仅暴露输出槽，避免下方漏斗抽走拆解钳或助熔剂；顶面与侧面支持智能分流注入及输出提取
        return side == Direction.DOWN ? OUTPUT_SLOTS : ALL_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, @NotNull ItemStack stack, @Nullable Direction direction) {
        if (direction == Direction.DOWN) {
            return false;
        }
        if (slot >= JewelrySalvageStationMenu.OUTPUT_SLOT_START) {
            return false;
        }
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, @NotNull ItemStack stack, @NotNull Direction direction) {
        // 漏斗/管道仅允许抽出右侧 6 个返还输出槽，绝不抽走输入饰品、拆解钳和助熔剂
        return slot >= JewelrySalvageStationMenu.OUTPUT_SLOT_START;
    }
}
