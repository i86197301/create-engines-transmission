package dev.enginestransmission.electric;

import com.george_vi.electroenergetics.content.bundled_wire.BundledWireItem;
import com.george_vi.electroenergetics.content.voxel_wire.VoxelWireItem;
import com.george_vi.electroenergetics.content.wire_spool.EmptySpoolItem;
import com.george_vi.electroenergetics.content.wire_spool.HangingWireSpoolItem;
import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.engine.EngineType;
import dev.enginestransmission.wire.WireClipBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class Wiring {
    private Wiring() {
    }

    public static boolean isWireItem(ItemStack stack) {
        Item i = stack.getItem();
        return i instanceof WireSpoolItem
            || i instanceof HangingWireSpoolItem
            || i instanceof EmptySpoolItem
            || i instanceof BundledWireItem
            || i instanceof VoxelWireItem;
    }

    public static boolean passThrough(BlockState bs) {
        String n = bs.getBlock().getClass().getName();
        return n.contains(".connector.")
            || n.contains(".pole.")
            || n.contains("Insulator")
            || n.contains(".bundled_wire.")
            || bs.getBlock() instanceof WireClipBlock;
    }

    public static List<InWorldNode> farEnds(Level level, InfrastructureSavedData sd, InWorldNode start) {
        List<InWorldNode> out = new ArrayList<>();
        Deque<InWorldNode> todo = new ArrayDeque<>();
        Set<InWorldNode> seen = new HashSet<>();
        todo.add(start);
        seen.add(start);

        while (!todo.isEmpty() && seen.size() < 64) {
            InWorldNode n = todo.poll();

            for (InWorldNodeConnection c : sd.getConnections(n)) {
                InWorldNode o = c.node1().equals(n) ? c.node2() : c.node1();
                if (seen.add(o)) {
                    BlockPos p = o.sourcePos();
                    if (level.isLoaded(p)) {
                        if (passThrough(level.getBlockState(p))) {
                            todo.add(o);
                        } else {
                            out.add(o);
                        }
                    }
                }
            }
        }

        return out;
    }

    public static Component describe(Level level, InWorldNode o) {
        BlockPos p = o.sourcePos();
        BlockState bs = level.getBlockState(p);
        EngineType et = EngineBlock.typeAt(level, p);
        MutableComponent name = et == null
            ? bs.getBlock().getName().copy()
            : (et.big ? et.title().copy() : Component.translatable("create_engines_transmission.desk.engine_named", et.title()));
        MutableComponent label = bs.getBlock() instanceof ElectricalDeviceBlock<?> db ? db.getNodeLabel(level, p, bs, o.id()) : null;
        return label == null ? name : name.append(": ").append(label);
    }

    public static ListTag toTag(List<Component> list, Provider registries) {
        ListTag l = new ListTag();

        for (Component c : list) {
            l.add(StringTag.valueOf(Serializer.toJson(c, registries)));
        }

        return l;
    }

    public static List<Component> fromTag(ListTag l, Provider registries) {
        List<Component> out = new ArrayList<>();

        for (int i = 0; i < l.size(); i++) {
            Component c = Serializer.fromJson(l.getString(i), registries);
            if (c != null) {
                out.add(c);
            }
        }

        return out;
    }

    public static ListTag listOf(ListTag parent, int i) {
        return i < parent.size() && parent.get(i) instanceof ListTag l ? l : new ListTag();
    }
}
