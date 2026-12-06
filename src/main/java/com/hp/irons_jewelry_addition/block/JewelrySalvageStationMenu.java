package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.registry.ModRegistries;
import com.hp.irons_jewelry_addition.salvage.SalvageLogic;
import com.hp.irons_jewelry_addition.salvage.SalvageSettings;
import io.redspace.ironsjewelry.core.data.JewelryData;
import io.redspace.ironsjewelry.registry.SoundRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// 饰品拆解台容器菜单：直接绑定方块实体 9 格持久化容器，关闭界面保留物品并支持多玩家同步。
public class JewelrySalvageStationMenu extends AbstractContainerMenu {
    public static final int SLOT_JEWELRY = 0;
    public static final int SLOT_TOOL = 1;
    public static final int SLOT_FUEL = 2;
    public static final int OUTPUT_SLOT_START = 3;
    public static final int OUTPUT_SLOT_COUNT = 6;
    public static final int CONTAINER_SLOT_COUNT = OUTPUT_SLOT_START + OUTPUT_SLOT_COUNT;
    public static final int BUTTON_SALVAGE = 0;

    // 当前拆解台就绪状态，服务端执行与客户端校验共用同一套规则。
    public enum SalvageStatus {
        READY,
        NO_JEWELRY,
        INVALID_JEWELRY,
        MISSING_TOOL,
        MISSING_FUEL,
        NO_RECOVERABLE_OUTPUT,
        OUTPUT_FULL
    }

    private final Container stationContainer;
    private final ContainerLevelAccess access;
    private final SalvageSettings settings;

    public static JewelrySalvageStationMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        SalvageSettings syncedSettings = SalvageSettings.readFromBuf(buf);
        return new JewelrySalvageStationMenu(
                containerId,
                playerInventory,
                new SimpleContainer(CONTAINER_SLOT_COUNT),
                ContainerLevelAccess.NULL,
                syncedSettings
        );
    }

    public JewelrySalvageStationMenu(
            int containerId,
            Inventory playerInventory,
            Container stationContainer,
            ContainerLevelAccess access,
            SalvageSettings settings
    ) {
        super(ModRegistries.JEWELRY_SALVAGE_STATION_MENU.get(), containerId);
        checkContainerSize(stationContainer, CONTAINER_SLOT_COUNT);
        this.stationContainer = stationContainer;
        this.access = access;
        this.settings = settings;
        this.stationContainer.startOpen(playerInventory.player);

        // 槽位 0：饰品输入槽（仅接受含有效 JewelryData 的物品，单次拆解 1 件）
        this.addSlot(new Slot(this.stationContainer, SLOT_JEWELRY, 28, 21) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelryData.get(stack).isValid();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 槽位 1：工具槽（默认珠宝拆解钳，匹配配置项）
        this.addSlot(new Slot(this.stationContainer, SLOT_TOOL, 13, 45) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelrySalvageStationMenu.this.settings.requiresTool()
                        && SalvageLogic.matchesSpec(stack, JewelrySalvageStationMenu.this.settings.toolSpec());
            }
        });

        // 槽位 2：助熔剂/耗材槽（默认烈焰粉，匹配配置项）
        this.addSlot(new Slot(this.stationContainer, SLOT_FUEL, 43, 45) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JewelrySalvageStationMenu.this.settings.requiresFuel()
                        && SalvageLogic.matchesSpec(stack, JewelrySalvageStationMenu.this.settings.fuelSpec());
            }
        });

        // 槽位 3..8：6 个只可取出的材料返还槽（3 列 × 2 行）
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = OUTPUT_SLOT_START + row * 3 + col;
                this.addSlot(new Slot(this.stationContainer, slotIdx, 111 + col * 18, 24 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // 玩家背包（3×9）
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        // 玩家快捷栏（1×9）
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    public SalvageSettings getSettings() {
        return this.settings;
    }

    public boolean isOutputAreaEmpty() {
        for (int i = 0; i < OUTPUT_SLOT_COUNT; i++) {
            if (!this.stationContainer.getItem(OUTPUT_SLOT_START + i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public SalvageLogic.SalvageAnalysis analyzeCurrentJewelry() {
        return SalvageLogic.analyzeJewelry(this.stationContainer.getItem(SLOT_JEWELRY), this.settings);
    }

    public SalvageStatus evaluateStatus() {
        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        if (jewelryStack.isEmpty()) {
            return SalvageStatus.NO_JEWELRY;
        }
        SalvageLogic.SalvageAnalysis analysis = SalvageLogic.analyzeJewelry(jewelryStack, this.settings);
        if (!analysis.validJewelry()) {
            return SalvageStatus.INVALID_JEWELRY;
        }
        if (!analysis.hasRecoverableOutput()) {
            return SalvageStatus.NO_RECOVERABLE_OUTPUT;
        }
        if (this.settings.requiresTool() && !SalvageLogic.hasEnoughCost(this.stationContainer.getItem(SLOT_TOOL), this.settings.toolSpec(), this.settings.toolCost())) {
            return SalvageStatus.MISSING_TOOL;
        }
        if (this.settings.requiresFuel() && !SalvageLogic.hasEnoughCost(this.stationContainer.getItem(SLOT_FUEL), this.settings.fuelSpec(), this.settings.fuelCost())) {
            return SalvageStatus.MISSING_FUEL;
        }
        List<ItemStack> maxOutputs = SalvageLogic.buildMaxOutputStacks(analysis);
        if (!SalvageLogic.canFitAll(this.stationContainer, OUTPUT_SLOT_START, OUTPUT_SLOT_COUNT, maxOutputs)) {
            return SalvageStatus.OUTPUT_FULL;
        }
        return SalvageStatus.READY;
    }

    public boolean canSalvage() {
        return evaluateStatus() == SalvageStatus.READY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_SALVAGE) {
            return false;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return canSalvage();
        }
        if (!canSalvage()) {
            return false;
        }

        ItemStack jewelryStack = this.stationContainer.getItem(SLOT_JEWELRY);
        SalvageLogic.SalvageAnalysis analysis = SalvageLogic.analyzeJewelry(jewelryStack, this.settings);
        if (!analysis.validJewelry() || !analysis.hasRecoverableOutput()) {
            return false;
        }

        List<ItemStack> outputs = SalvageLogic.rollActualOutputStacks(analysis, serverPlayer.getRandom());
        if (!SalvageLogic.canFitAll(this.stationContainer, OUTPUT_SLOT_START, OUTPUT_SLOT_COUNT, outputs)) {
            return false;
        }

        // 1. 扣除饰品
        jewelryStack.shrink(1);
        if (jewelryStack.isEmpty()) {
            this.stationContainer.setItem(SLOT_JEWELRY, ItemStack.EMPTY);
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

        // 4. 将拆解产物写入输出槽并标记持久化脏数据
        SalvageLogic.insertOutputs(this.stationContainer, OUTPUT_SLOT_START, OUTPUT_SLOT_COUNT, outputs, serverPlayer);
        this.stationContainer.setChanged();

        // 5. 在拆解台位置播放原版珠宝工艺 + 剪钳音效
        this.access.execute((level, pos) -> {
            level.playSound(null, pos, SoundRegistry.JEWELCRAFT.get(), SoundSource.BLOCKS, 0.85F, 0.92F + level.getRandom().nextFloat() * 0.16F);
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.65F, 1.25F + level.getRandom().nextFloat() * 0.15F);
        });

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

            int playerInvStart = CONTAINER_SLOT_COUNT;
            int playerHotbarStart = playerInvStart + 27;
            int playerInvEnd = playerHotbarStart + 9;

            if (index < CONTAINER_SLOT_COUNT) {
                if (!this.moveItemStackTo(stackInSlot, playerInvStart, playerInvEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                boolean moved = false;
                if (JewelryData.get(stackInSlot).isValid()) {
                    moved = this.moveItemStackTo(stackInSlot, SLOT_JEWELRY, SLOT_JEWELRY + 1, false);
                } else if (this.settings.requiresTool() && SalvageLogic.matchesSpec(stackInSlot, this.settings.toolSpec())) {
                    moved = this.moveItemStackTo(stackInSlot, SLOT_TOOL, SLOT_TOOL + 1, false);
                } else if (this.settings.requiresFuel() && SalvageLogic.matchesSpec(stackInSlot, this.settings.fuelSpec())) {
                    moved = this.moveItemStackTo(stackInSlot, SLOT_FUEL, SLOT_FUEL + 1, false);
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
        }
        return originalCopy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.stationContainer.stillValid(player)
                && stillValid(this.access, player, ModRegistries.JEWELRY_SALVAGE_STATION_BLOCK.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // 物品持久化保留在拆解台方块实体内，关闭界面不再清空返还
        this.stationContainer.stopOpen(player);
    }
}
