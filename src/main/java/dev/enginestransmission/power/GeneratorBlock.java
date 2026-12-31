package dev.enginestransmission.power;

import com.george_vi.electroenergetics.CEEItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A whole generator in one block, on the mod's own shaft. A better magnet and more wires make it stronger. */
public class GeneratorBlock extends PowerOutputBlock<GeneratorBlockEntity> {
    public static final IntegerProperty MAGNET = PowerShaftBlock.MAGNET;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0), Block.box(3.0, 14.0, 5.0, 13.0, 16.0, 11.0));
    private static final VoxelShape TURNED = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0), Block.box(5.0, 14.0, 3.0, 11.0, 16.0, 13.0));

    public GeneratorBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(MAGNET, 0));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MAGNET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ctx.isSecondaryUseActive()) {
            for (Direction d : Plane.HORIZONTAL) {
                BlockState s = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
                if (s.getBlock() instanceof PowerShaftBlock && s.getValue(PowerShaftBlock.AXIS) == d.getAxis()
                    || s.getBlock() instanceof ReducerBlock && s.getValue(ReducerBlock.FACING) == d.getOpposite()
                    || s.getBlock() instanceof GeneratorBlock && s.getValue(FACING).getAxis() == d.getAxis()) {
                    return this.defaultBlockState().setValue(FACING, d.getOpposite());
                }
            }
        }

        return super.getStateForPlacement(ctx);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE : TURNED;
    }

    @Override
    protected double[] stud(int node) {
        return new double[]{node == 0 ? 5.0 : 11.0, 16.0, 8.0};
    }

    @Override
    protected PowerOutput output(BlockEntity be) {
        return be instanceof GeneratorBlockEntity g ? g.output : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        int mk = GeneratorMath.magnet(stack);
        if (mk == 0 && !stack.is(ETItems.STATOR_WIRES) || !(level.getBlockEntity(pos) instanceof GeneratorBlockEntity be)) {
            // A spool of wire is for the studs here, single wires go inside.
            return Wiring.isWireItem(stack)
                ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        int old = state.getValue(MAGNET);
        // A whole set of magnets goes in at once.
        if (mk > 0 && mk != old && !player.isCreative() && stack.getCount() < GeneratorMath.MOST_MAGNETS) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.generator.need_magnets", GeneratorMath.MOST_MAGNETS), true);
            }

            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (mk > 0 ? mk == old : be.wires >= GeneratorMath.MOST_WIRES) {
            if (level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("create_engines_transmission.power_shaft." + (mk > 0 ? "same_magnet" : "all_wires")), true
                );
            }

            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide) {
            if (mk > 0) {
                level.setBlock(pos, state.setValue(MAGNET, mk), 3);
            } else {
                be.wires++;
                be.setChanged();
                be.sendData();
            }

            if (!player.isCreative()) {
                stack.shrink(mk > 0 ? GeneratorMath.MOST_MAGNETS : 1);
                if (mk > 0 && old > 0) {
                    player.getInventory().placeItemBackInInventory(GeneratorMath.magnetStack(old, GeneratorMath.MOST_MAGNETS));
                }
            }

            player.displayClientMessage(
                Component.translatable(
                    "create_engines_transmission.generator.upgraded",
                    GeneratorMath.kw(GeneratorMath.block(mk > 0 ? mk : old, be.wires, GeneratorMath.RATED_RPM)),
                    GeneratorMath.RATED_RPM
                ),
                true
            );
            level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static List<ItemStack> parts(BlockState state, @Nullable BlockEntity be) {
        List<ItemStack> out = new ArrayList<>();
        if (state.getValue(MAGNET) > 0) {
            out.add(GeneratorMath.magnetStack(state.getValue(MAGNET), GeneratorMath.MOST_MAGNETS));
        }

        if (be instanceof GeneratorBlockEntity g && g.wires > 0) {
            out.add(CEEItems.COPPER_WIRE.asStack(g.wires));
        }

        return out;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        List<ItemStack> parts = parts(state, level.getBlockEntity(pos));
        if (parts.isEmpty()) {
            return super.onWrenched(state, ctx);
        }

        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof GeneratorBlockEntity be) {
                be.wires = 0;
                be.setChanged();
                be.sendData();
            }

            level.setBlock(pos, state.setValue(MAGNET, 0), 3);
            PowerShaftBlock.give(ctx, parts);
            IWrenchable.playRemoveSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = parts(state, params.getOptionalParameter(LootContextParams.BLOCK_ENTITY));
        out.add(new ItemStack(this));
        return out;
    }

    @Override
    public Class<GeneratorBlockEntity> getBlockEntityClass() {
        return GeneratorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GeneratorBlockEntity> getBlockEntityType() {
        return ETBlockEntities.GENERATOR.get();
    }
}
