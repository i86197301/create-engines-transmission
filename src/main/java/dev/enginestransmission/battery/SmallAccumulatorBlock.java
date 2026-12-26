package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlockEntity;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorDevice;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.registries.DeferredItem;

public class SmallAccumulatorBlock extends AccumulatorBlock {
    public SmallAccumulatorBlock(Properties props) {
        super(props);
    }

    public static ItemStack item(int volts) {
        for (DeferredItem<SmallAccumulatorItem> i : ETItems.SMALL_ACCUMULATORS) {
            if (i.get().volts == volts) {
                return new ItemStack(i.get());
            }
        }

        return new ItemStack(ETItems.SMALL_ACCUMULATORS.getFirst().get());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, Builder params) {
        List<ItemStack> out = new ArrayList<>();
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        int v1 = be instanceof BigAccumulatorBlockEntity a ? a.cellVolts(1) : 48;
        out.add(item(v1));
        if (state.getValue(STACK).isDouble()) {
            out.add(item(be instanceof BigAccumulatorBlockEntity a ? a.cellVolts(2) : v1));
        }

        return out;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return item(level.getBlockEntity(pos) instanceof BigAccumulatorBlockEntity a ? a.cellVolts(1) : 48);
    }

    @Override
    public SimulatedDeviceType<AccumulatorDevice> getDevice() {
        SimulatedDeviceType<?> type = ETDevices.ACCUMULATOR.get();
        return (SimulatedDeviceType<AccumulatorDevice>)type;
    }

    @Override
    public Class<AccumulatorBlockEntity> getBlockEntityClass() {
        return (Class<AccumulatorBlockEntity>)(Class<?>)BigAccumulatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AccumulatorBlockEntity> getBlockEntityType() {
        return ETBlockEntities.ACCUMULATOR.get();
    }
}
