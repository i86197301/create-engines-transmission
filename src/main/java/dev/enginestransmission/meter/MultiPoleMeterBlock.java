package dev.enginestransmission.meter;

import com.george_vi.electroenergetics.content.energy_meter.EnergyMeterBlockEntity;
import com.george_vi.electroenergetics.content.energy_meter.TriPolarEnergyMeterBlock;
import com.george_vi.electroenergetics.content.energy_meter.TriPolarEnergyMeterDevice;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator;
import com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator.Builder;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import java.util.Map;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MultiPoleMeterBlock extends TriPolarEnergyMeterBlock {
    public final int poles;
    private final NodeConfigurator nodes;
    private final NodeConfigurator nodesInverted;
    private final VoxelShaper shape;

    public MultiPoleMeterBlock(Properties props, int poles) {
        super(props);
        this.poles = poles;
        float[] x = centres(poles);
        Builder b = new Builder();
        Builder bi = new Builder();

        for (int i = 0; i < 2 * poles; i++) {
            boolean in = i < poles;
            float cx = x[i % poles];
            b.add(cx, in ? 14.0F : 2.0F, 14.0F);
            bi.add(cx, in ? 2.0F : 14.0F, 14.0F);
        }

        this.nodes = b.simple(Direction.NORTH);
        this.nodesInverted = bi.simple(Direction.NORTH);
        float s = x[0] - 1.0F - margin(poles);
        float e = x[poles - 1] + 1.0F + margin(poles);
        this.shape = new com.simibubi.create.AllShapes.Builder(Block.box(s, 2.0, 9.0, e, 14.0, 16.0))
            .add(Block.box(s, 0.0, 12.0, e, 16.0, 16.0))
            .forHorizontal(Direction.NORTH);
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        return Wiring.isWireItem(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    static float pitch(int poles) {
        return poles >= 6 ? 2.5F : 3.0F;
    }

    static float margin(int poles) {
        return poles == 4 ? 1.0F : 0.5F;
    }

    static float[] centres(int poles) {
        float[] x = new float[poles];

        for (int k = 0; k < poles; k++) {
            x[k] = 8.0F + (k - (poles - 1) / 2.0F) * pitch(poles);
        }

        return x;
    }

    public static String poleName(int poles, int k) {
        return k == poles - 1 ? "N" : "L" + (k + 1);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape.get(state.getValue(FACING));
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        return (state.getValue(INVERTED) ? this.nodesInverted : this.nodes).getNodes(state.getValue(FACING));
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int id) {
        return (state.getValue(INVERTED) ? this.nodesInverted : this.nodes).getNodePos(state.getValue(FACING), id);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int id) {
        boolean in = id < this.poles;
        return Component.translatable("create_engines_transmission.meter." + (in ? "in" : "out"), poleName(this.poles, id % this.poles));
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int id) {
        return 0.1F;
    }

    @Override
    public SimulatedDeviceType<TriPolarEnergyMeterDevice> getDevice() {
        return (SimulatedDeviceType<TriPolarEnergyMeterDevice>)(SimulatedDeviceType<?>)ETDevices.METERS.get(this.poles).get();
    }

    @Override
    public BlockEntityType<? extends EnergyMeterBlockEntity> getBlockEntityType() {
        return ETBlockEntities.METER.get();
    }
}
