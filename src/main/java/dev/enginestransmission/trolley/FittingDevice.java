package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class FittingDevice extends SimpleElectricalDevice {
    private static final double OHM = 0.002;
    private static final Vec3i[] SIDES = new Vec3i[]{new Vec3i(0, 0, 1), new Vec3i(1, 0, 0), new Vec3i(1, 0, 1), new Vec3i(-1, 0, 1)};
    private List<FittingDevice.Join> rails = List.of();
    private List<FittingDevice.Join> beside = List.of();
    @Nullable
    private BlockState known;
    private int wait;

    public FittingDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Override
    public void preTick(BridgeCollector collector) {
        this.look();
        if (!this.rails.isEmpty() || !this.beside.isEmpty()) {
            Builder b = collector.builder(this.pos);

            for (FittingDevice.Join j : this.rails) {
                b.resistor(j.a, j.b, 0.002);
            }

            for (FittingDevice.Join j : this.beside) {
                b.resistor(j.a, j.b, 0.002);
            }
        }
    }

    private void look() {
        if (this.level.isLoaded(this.pos)) {
            BlockState s = this.level.getBlockState(this.pos);
            if (s.getBlock() instanceof LineCell && (s != this.known || this.wait-- <= 0)) {
                Fitting f = Fitting.at(this.level, this.pos, s);
                this.known = s;
                this.wait = 10;
                this.rails = f != null && f.master().equals(this.pos) ? rails(f) : List.of();
                this.beside = f == null ? List.of() : this.beside(f);
            }
        }
    }

    /** The fitting was turned or changed: its contacts are other ones now. */
    void again() {
        this.known = null;
    }

    private static List<FittingDevice.Join> rails(Fitting f) {
        List<FittingDevice.Join> out = new ArrayList<>();
        FittingLayout l = f.layout();

        for (FittingLayout.Rail r : l.rails) {
            out.add(new FittingDevice.Join(f.node(l.contacts.get(r.from())), f.node(l.contacts.get(r.to()))));
        }

        return out;
    }

    /** Contacts of other fittings that touch the ones here. Each pair of blocks is looked at from one of its sides only. */
    private List<FittingDevice.Join> beside(Fitting f) {
        Map<Integer, Vec3> mine = f.nodes(this.pos);
        if (mine.isEmpty()) {
            return List.of();
        }

        List<FittingDevice.Join> out = new ArrayList<>();

        for (Vec3i d : SIDES) {
            BlockPos next = this.pos.offset(d);
            if (!this.level.isLoaded(next)) {
                for (FittingDevice.Join j : this.beside) {
                    if (j.b.sourcePos().equals(next)) {
                        out.add(j);
                    }
                }
            } else {
                Fitting g = Fitting.at(this.level, next);
                if (g != null && !g.master().equals(f.master())) {
                    Vec3 off = Vec3.atLowerCornerOf(d);
                    g.nodes(next).forEach((k, q) -> mine.forEach((i, p) -> {
                        if (q.add(off).distanceToSqr(p) < 1.0E-4) {
                            out.add(new FittingDevice.Join(new InWorldNode(i, this.pos), new InWorldNode(k, next)));
                        }
                    }));
                }
            }
        }

        return out;
    }

    @Override
    public void write(CompoundTag tag) {
        super.write(tag);
        ListTag r = new ListTag();
        ListTag b = new ListTag();

        for (FittingDevice.Join j : this.rails) {
            r.add(j.write());
        }

        for (FittingDevice.Join j : this.beside) {
            b.add(j.write());
        }

        tag.put("Rails", r);
        tag.put("Beside", b);
    }

    @Override
    public void read(CompoundTag tag) {
        super.read(tag);
        this.rails = joins(tag.getList("Rails", 11));
        this.beside = joins(tag.getList("Beside", 11));
        this.known = null;
    }

    private static List<FittingDevice.Join> joins(ListTag l) {
        List<FittingDevice.Join> out = new ArrayList<>();

        for (int i = 0; i < l.size(); i++) {
            int[] j = l.getIntArray(i);
            if (j.length == 8) {
                out.add(new FittingDevice.Join(new InWorldNode(j[0], j[1], j[2], j[3]), new InWorldNode(j[4], j[5], j[6], j[7])));
            }
        }

        return out;
    }

    private record Join(InWorldNode a, InWorldNode b) {
        IntArrayTag write() {
            BlockPos p = this.a.sourcePos();
            BlockPos q = this.b.sourcePos();
            return new IntArrayTag(new int[]{this.a.id(), p.getX(), p.getY(), p.getZ(), this.b.id(), q.getX(), q.getY(), q.getZ()});
        }
    }
}
