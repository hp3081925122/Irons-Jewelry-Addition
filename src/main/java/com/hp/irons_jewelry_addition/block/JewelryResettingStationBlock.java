package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.resetting.ResettingSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

// 珠宝重镶台方块：关联持久化方块实体，右键打开重镶界面、破坏时掉落内部物品并支持红石比较器信号。
public class JewelryResettingStationBlock extends Block implements EntityBlock {
    public JewelryResettingStationBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new JewelryResettingStationBlockEntity(pos, state);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof JewelryResettingStationBlockEntity)) {
            // 兜底：若世界加载时方块实体缺失，自动补建保证右键可用
            JewelryResettingStationBlockEntity created = new JewelryResettingStationBlockEntity(pos, state);
            level.setBlockEntity(created);
            blockEntity = created;
        }
        if (player instanceof ServerPlayer serverPlayer && blockEntity instanceof JewelryResettingStationBlockEntity station) {
            ResettingSettings settings = ResettingSettings.fromConfig();
            boolean showRefundSlot = settings.hasOldReturn() || !station.getItem(JewelryResettingStationMenu.SLOT_REFUND).isEmpty();
            serverPlayer.openMenu(station, buf -> {
                settings.writeToBuf(buf);
                buf.writeBoolean(showRefundSlot);
            });
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof JewelryResettingStationBlockEntity station) {
                Containers.dropContents(level, pos, station);
                level.updateNeighbourForOutputSignal(pos, this);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(@NotNull BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(@NotNull BlockState state, Level level, @NotNull BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
