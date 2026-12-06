package com.hp.irons_jewelry_addition.block;

import com.hp.irons_jewelry_addition.resetting.ResettingSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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

// 珠宝重镶台方块：关联持久化方块实体，右键打开重镶界面、破坏时由方块实体副作用掉落内容并支持红石比较器信号。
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
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof JewelryResettingStationBlockEntity)) {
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
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        // 内部物品掉落由 BlockEntity.preRemoveSideEffects 自动触发，此处同步更新相邻红石比较器输出
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(@NotNull BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
