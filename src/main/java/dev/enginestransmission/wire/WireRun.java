package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.CEEDataComponents;
import com.george_vi.electroenergetics.CEEItems;
import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.config.CEEConfigs;
import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.WireType.Dyeable;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.simibubi.create.AllSoundEvents;
import dev.enginestransmission.cable.ThrottleCableSpoolItem;
import dev.enginestransmission.registry.ETBlocks;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WireRun {
    /** A wire ends in a fastening that is this near instead of getting one of its own. */
    static final double JOINS = 0.04;
    private static final long TAUT = 5904357L;
    private static final long TAUT_BITS = 16777215L;

    private WireRun() {
    }

    public static double taut(double length) {
        return Double.longBitsToDouble(Double.doubleToLongBits(length) & -16777216L | 5904357L);
    }

    public static boolean isTaut(double length) {
        return (Double.doubleToLongBits(length) & 16777215L) == 5904357L;
    }

    @Nullable
    public static WireType type(ItemStack stack) {
        if (stack.getItem() instanceof WireSpoolItem && !(stack.getItem() instanceof ThrottleCableSpoolItem)) {
            for (WireType t : CEERegistries.WIRE_TYPE) {
                if (!t.isDecorative() && t.getSpooledItem() == stack.getItem()) {
                    return t;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    public static WireRun.Plan plan(Level level, ItemStack stack, WireType type, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState s = level.getBlockState(pos);
        double off = 0.02 + type.getThickness() / 2.0F;
        InWorldNode from = stack.get(CEEDataComponents.SELECTED_NODE);
        InWorldNode to = null;
        Vec3 start = from == null ? null : at(level, from);
        if (start == null) {
            from = null;
        }

        if (s.getBlock() instanceof ElectricalDeviceBlock) {
            to = InWorldNode.closestNode(level, hit.getLocation(), s.getBlock() instanceof WireClipBlock ? 0.6F : 0.3F, pos);
        }

        WireRun.Spot end = null;
        if (to == null) {
            end = spot(level, hit, off);
            if (end == null) {
                return new WireRun.Plan(from, start, null, null, hit.getLocation(), "no_surface");
            }

            if (level.getBlockEntity(end.cell) instanceof WireClipBlockEntity be && be.near(end.at, JOINS) >= 0) {
                to = new InWorldNode(be.near(end.at, JOINS), end.cell);
            }
        }

        Vec3 finish = to != null ? at(level, to) : end.at;
        if (finish == null) {
            return new WireRun.Plan(from, start, null, null, hit.getLocation(), "no_surface");
        }

        if (from == null) {
            return new WireRun.Plan(null, null, to, end, finish, null);
        }

        if (from.equals(to)) {
            return new WireRun.Plan(from, start, to, end, finish, "same");
        }

        // Straight from one to the other: which way a wire goes round something is the player's to say.
        return new WireRun.Plan(from, start, to, end, finish, far(level, start, finish) > type.getMaxLength() ? "too_long" : null);
    }

    private static double far(Level level, Vec3 a, Vec3 b) {
        return Math.sqrt(SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, a, b));
    }

    @Nullable
    private static Vec3 at(Level level, InWorldNode n) {
        Vec3 p = n.getLocalPosition(level);
        return p == null ? null : p.add(n.sourcePos().getX(), n.sourcePos().getY(), n.sourcePos().getZ());
    }

    @Nullable
    private static WireRun.Spot spot(Level level, BlockHitResult hit, double off) {
        BlockState s = level.getBlockState(hit.getBlockPos());
        if (!(s.getBlock() instanceof WireClipBlock) && !s.getShape(level, hit.getBlockPos()).isEmpty()) {
            Direction f = hit.getDirection();
            // Exactly where the player looks, only off the surface by the thickness of the wire.
            Vec3 p = hit.getLocation().relative(f, off);
            BlockPos cell = BlockPos.containing(p);
            if (!room(level, cell)) {
                cell = cell.relative(f);
            }

            return room(level, cell) ? new WireRun.Spot(p, f, null, cell) : null;
        } else {
            return null;
        }
    }

    static boolean room(Level level, BlockPos p) {
        if (level.isLoaded(p) && !level.isOutsideBuildHeight(p)) {
            BlockState s = level.getBlockState(p);
            return s.getBlock() instanceof WireClipBlock || s.canBeReplaced() && s.getFluidState().isEmpty();
        } else {
            return false;
        }
    }

    public static void use(ServerLevel level, Player player, ItemStack stack, WireType type, BlockHitResult hit) {
        WireRun.Plan plan = plan(level, stack, type, hit);
        if (plan.problem != null) {
            if (!plan.problem.equals("same")) {
                say(player, plan.problem);
                AllSoundEvents.DENY.playOnServer(level, hit.getBlockPos());
            }
        } else {
            InfrastructureSavedData sd = InfrastructureSavedData.load(level);
            if (type instanceof Dyeable d && player.getOffhandItem().getItem() instanceof DyeItem di) {
                type = d.getDyed(di.getDyeColor());
            }

            InWorldNode from = plan.from;
            InWorldNode to = plan.to != null ? plan.to : put(level, plan.end);
            if (from != null && to != null && ready(level, sd, from) && ready(level, sd, to) && !sd.isConnected(from, to)) {
                Vec3 a = sd.getNodePosition(from);
                Vec3 b = sd.getNodePosition(to);
                if (a != null && b != null && a.distanceTo(b) > 0.01) {
                    sd.connect(from, to, new WireData(type, 0.0F, Collections.emptyList(), taut(a.distanceTo(b))));
                    if (!player.isCreative()) {
                        stack.shrink(1);
                        if (!CEEConfigs.server().alternateWirePlacement.get()) {
                            player.getInventory().placeItemBackInInventory(CEEItems.EMPTY_SPOOL.asStack());
                        }
                    }
                }
            }

            InWorldNode last = to != null ? to : from;

            if (last == null || stack.isEmpty() || plan.from != null && !(level.getBlockState(last.sourcePos()).getBlock() instanceof WireClipBlock)) {
                stack.remove(CEEDataComponents.SELECTED_NODE);
            } else {
                stack.set(CEEDataComponents.SELECTED_NODE, last);
            }

            level.playSound((Player)null, BlockPos.containing(plan.finish), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
            if (plan.from == null) {
                say(player, "started");
            }
        }
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable("create_engines_transmission.wire." + key), true);
    }

    private static boolean ready(ServerLevel level, InfrastructureSavedData sd, InWorldNode n) {
        BlockState s = level.getBlockState(n.sourcePos());
        if (s.getBlock() instanceof ElectricalDeviceBlock<?> db) {
            db.ensureNodesExist(level, n.sourcePos(), s);
        }

        return sd.getNodeData(n) != null;
    }

    @Nullable
    private static InWorldNode put(ServerLevel level, WireRun.Spot s) {
        if (!(level.getBlockState(s.cell).getBlock() instanceof WireClipBlock)) {
            if (!room(level, s.cell)) {
                return null;
            }

            level.setBlock(s.cell, ETBlocks.WIRE_CLIP.get().defaultBlockState(), 3);
        }

        return level.getBlockEntity(s.cell) instanceof WireClipBlockEntity be ? new InWorldNode(be.add(s), s.cell) : null;
    }

    /** One stretch of wire: from a contact to the next one, or only the place where it begins. */
    public record Plan(
        @Nullable InWorldNode from, @Nullable Vec3 start, @Nullable InWorldNode to, @Nullable WireRun.Spot end, Vec3 finish, @Nullable String problem
    ) {
        public List<Vec3> points() {
            return this.start == null ? List.of(this.finish) : List.of(this.start, this.finish);
        }
    }

    public record Spot(Vec3 at, Direction face, @Nullable Direction other, BlockPos cell) {
    }
}
