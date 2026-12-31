package dev.enginestransmission.magnet;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.power.StudBlock;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Hangs two blocks above a depot or a belt, as a press does, and magnetizes what lies there with one impulse out of high voltage capacitors. */
public class MagnetizerBlock extends StudBlock<MagnetizerBlockEntity, MagnetizerDevice> {
    private static final VoxelShape BODY = Block.box(0.0, 2.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape SHAPE = Shapes.or(BODY, Block.box(2.3, 16.0, 6.8, 13.7, 17.0, 9.2));
    private static final VoxelShape TURNED = Shapes.or(BODY, Block.box(6.8, 16.0, 2.3, 9.2, 17.0, 13.7));

    public MagnetizerBlock(Properties props) {
        super(props);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE : TURNED;
    }

    @Override
    protected double[] stud(int node) {
        return new double[]{node == 0 ? 3.5 : 12.5, 17.0, 8.0};
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return Component.translatable("create_engines_transmission.magnetizer.node");
    }

    @Override
    public SimulatedDeviceType<MagnetizerDevice> getDevice() {
        return ETDevices.MAGNETIZER.get();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.magnetizer.hint1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.magnetizer.hint2").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Class<MagnetizerBlockEntity> getBlockEntityClass() {
        return MagnetizerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MagnetizerBlockEntity> getBlockEntityType() {
        return ETBlockEntities.MAGNETIZER.get();
    }
}
