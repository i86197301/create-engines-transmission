package dev.enginestransmission.power;

import com.george_vi.electroenergetics.CEEItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETItems;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/** Winds the coils of a stator: a click with wire on one shaft, then on the other, as with a belt. Every next click on the coil lays more wires. */
final class Winder {
    private static final int SPOOL = 4;
    /** The longest coil, blocks from one shaft to the other. */
    static final int REACH = 15;
    /** The shaft that the wire in a player's hand comes from. Only the server knows. */
    private static final Map<Player, GlobalPos> FROM = new WeakHashMap<>();

    private Winder() {
    }

    static boolean isWire(ItemStack stack) {
        return CEEItems.COPPER_WIRE_SPOOL.isIn(stack) || stack.is(ETItems.STATOR_WIRES);
    }

    private static boolean isShaft(BlockState s) {
        return AllBlocks.SHAFT.has(s) || s.getBlock() instanceof PowerShaftBlock || s.getBlock() instanceof TiltedShaftBlock;
    }

    /** The line of a shaft, straight or tilted. */
    private static Vec3i looks(BlockState s) {
        return s.getBlock() instanceof TiltedShaftBlock ? TiltedShaftBlock.looks(s) : Vec3i.ZERO.relative(s.getValue(BlockStateProperties.AXIS), 1);
    }

    /** Why there can be no wire on this shaft, or null. */
    @Nullable
    private static String problem(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof PowerShaftBlock && s.getValue(PowerShaftBlock.MAGNET) > 0) {
            return "is_rotor";
        }

        boolean turns = level.getBlockEntity(pos) instanceof KineticBlockEntity k && k.getTheoreticalSpeed() != 0.0F
            || level.getBlockEntity(pos) instanceof TurningBlockEntity t && t.turning();
        return turns ? "turns" : null;
    }

    static ItemInteractionResult click(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof StatorCoilBlock) {
            return more(stack, level, pos, StatorCoilBlock.wires(level, pos), player);
        }

        String problem = problem(level, pos);
        if (problem != null) {
            say(player, problem);
            return ItemInteractionResult.CONSUME;
        }

        GlobalPos here = GlobalPos.of(level.dimension(), pos);
        GlobalPos before = FROM.get(player);
        BlockPos from = before != null && before.dimension().equals(level.dimension()) && level.isLoaded(before.pos()) ? before.pos() : null;
        if (from == null || !isShaft(level.getBlockState(from)) || problem(level, from) != null) {
            FROM.put(player, here);
            sound(level, pos, 0);
            say(player, "from", REACH);
            return ItemInteractionResult.SUCCESS;
        }

        if (from.equals(pos)) {
            FROM.remove(player);
            say(player, "cancelled");
            return ItemInteractionResult.SUCCESS;
        }

        Vec3i looks = looks(state);
        BlockPos d = pos.subtract(from);
        Axis along = d.getX() != 0 ? Axis.X : (d.getY() != 0 ? Axis.Y : Axis.Z);
        int length = Math.abs(d.get(along));
        if (d.distManhattan(BlockPos.ZERO) != length || length > REACH || looks.get(along) != 0 || !looks(level.getBlockState(from)).equals(looks)) {
            FROM.put(player, here);
            say(player, "too_far", REACH);
            return ItemInteractionResult.SUCCESS;
        }

        BlockPos start = d.get(along) > 0 ? from : pos;
        for (int i = 1; i < length; i++) {
            BlockPos p = start.relative(along, i);
            if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced()) {
                say(player, "in_the_way");
                return ItemInteractionResult.CONSUME;
            }
        }

        int wires = CEEItems.COPPER_WIRE_SPOOL.isIn(stack) ? SPOOL : 1;
        StatorCoilBlock coil = ETBlocks.STATOR_COIL.get();

        for (int i = 0; i <= length; i++) {
            level.setBlock(start.relative(along, i), coil.of(along, looks, i == 0 ? 0 : (i == length ? 2 : 1), 1), 3);
        }

        StatorCoilBlock.wind(level, StatorCoilBlock.pieces(level, start), wires);

        FROM.remove(player);
        pay(stack, wires, player);
        sound(level, pos, wires);
        player.displayClientMessage(StatorCoilBlock.about(wires, length + 1), true);
        return ItemInteractionResult.SUCCESS;
    }

    /** More wires on a coil that is there already. */
    private static ItemInteractionResult more(ItemStack stack, Level level, BlockPos pos, int wires, Player player) {
        List<BlockPos> pieces = StatorCoilBlock.pieces(level, pos);
        int add = Math.min(CEEItems.COPPER_WIRE_SPOOL.isIn(stack) ? SPOOL : 1, StatorCoilBlock.most(pieces.size()) - wires);
        if (add <= 0) {
            say(player, "all_wires");
            return ItemInteractionResult.CONSUME;
        }

        StatorCoilBlock.wind(level, pieces, wires + add);
        pay(stack, add, player);
        sound(level, pos, wires + add);
        player.displayClientMessage(StatorCoilBlock.about(wires + add, pieces.size()), true);
        return ItemInteractionResult.SUCCESS;
    }

    private static void pay(ItemStack stack, int wires, Player player) {
        if (!player.isCreative()) {
            boolean spool = CEEItems.COPPER_WIRE_SPOOL.isIn(stack);
            stack.shrink(1);
            if (spool) {
                player.getInventory().placeItemBackInInventory(CEEItems.EMPTY_SPOOL.asStack());
                if (wires < SPOOL) {
                    player.getInventory().placeItemBackInInventory(CEEItems.COPPER_WIRE.asStack(SPOOL - wires));
                }
            }
        }
    }

    private static void sound(Level level, BlockPos pos, int wires) {
        level.playSound((Player)null, pos, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.8F, 0.9F + 0.05F * Math.min(wires, 16));
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("create_engines_transmission.power_shaft." + key, args), true);
    }
}
