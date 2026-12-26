package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import dev.enginestransmission.ETConfig;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.compat.SteeredWheel;
import dev.enginestransmission.compat.SteeringHub;
import dev.ryanhcode.sable.companion.SableCompanion;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

final class VehicleWheels {
    private static final int CHUNKS = 4;
    private static final int BLOCKS = 12;
    private static final double INNER = 12.0;
    private static final int MOST_EYES = 64;
    private long[] steered = new long[0];
    private long[] all = new long[0];
    @Nullable
    private VehicleWheels.Layout layout;

    int steered() {
        return this.steered.length;
    }

    int all() {
        return this.all.length;
    }

    boolean find(DeskBlockEntity desk) {
        if (!desk.has(DeskBlock.Instrument.STEERING_WHEEL)
            && !desk.has(DeskBlock.Instrument.BRAKE_PEDAL)
            && !desk.has(DeskBlock.Instrument.PARKING_BRAKE)) {
            boolean had = this.all.length > 0;
            this.steered = this.all = new long[0];
            this.layout = null;
            return had;
        }

        Level level = desk.getLevel();
        BlockPos at = desk.getBlockPos();
        Object vehicle = SableCompanion.INSTANCE.getContaining(level, at);
        int r = vehicle == null ? 1 : 4;
        LongArrayList found = new LongArrayList();

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
                if (chunk != null) {
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (be instanceof SteeredWheel) {
                            BlockPos p = be.getBlockPos();
                            if (vehicle == null ? p.distManhattan(at) <= 12 : vehicle.equals(SableCompanion.INSTANCE.getContaining(level, p))) {
                                found.add(p.asLong());
                            }
                        }
                    }
                }
            }
        }

        long[] now = found.toLongArray();
        Arrays.sort(now);
        Set<Long> cabled = desk.has(DeskBlock.Instrument.STEERING_WHEEL) && level instanceof ServerLevel sl ? cabled(desk, sl) : Set.of();
        long[] turned = Arrays.stream(now).filter(cabled::contains).toArray();
        if (Arrays.equals(now, this.all) && Arrays.equals(turned, this.steered)) {
            return false;
        }

        this.all = now;
        this.steered = turned;
        this.layout = null;
        return true;
    }

    /** The mounts that the cable from the steering wheel comes to, straight or from mount to mount. */
    private static Set<Long> cabled(DeskBlockEntity desk, ServerLevel level) {
        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
        Set<Long> out = new HashSet<>();
        InWorldNode eye = new InWorldNode(DeskBlock.Contact.STEERING_CABLE.id, desk.getBlockPos());
        Set<InWorldNode> seen = new HashSet<>(Set.of(eye));
        Deque<InWorldNode> todo = new ArrayDeque<>(seen);

        while (!todo.isEmpty() && seen.size() < MOST_EYES) {
            InWorldNode n = todo.poll();
            if (sd.getNodeData(n) != null) {
                for (InWorldNodeConnection c : sd.getConnections(n)) {
                    WireData data = sd.getConnectionData(c);
                    InWorldNode o = c.node1().equals(n) ? c.node2() : c.node1();
                    if (data != null
                        && ThrottleCable.is(data.wireType())
                        && seen.add(o)
                        && level.isLoaded(o.sourcePos())
                        && level.getBlockEntity(o.sourcePos()) instanceof SteeringHub hub
                        && o.id() >= hub.firstEye()) {
                        out.add(o.sourcePos().asLong());

                        for (int id = hub.firstEye(); id < hub.firstEye() + SteeringHub.EYES; id++) {
                            InWorldNode next = new InWorldNode(id, o.sourcePos());
                            if (id == o.id() || seen.add(next)) {
                                todo.add(next);
                            }
                        }
                    }
                }
            }
        }

        return out;
    }

    private VehicleWheels.Layout layout(Direction ahead) {
        if (this.layout != null && this.layout.ahead == ahead) {
            return this.layout;
        }

        Direction right = ahead.getClockWise();
        double first = -1.0E9;
        double last = 1.0E9;
        double left = 1.0E9;
        double far = -1.0E9;
        double sum = 0.0;
        int straight = 0;

        for (long l : this.all) {
            BlockPos p = BlockPos.of(l);
            int a = along(p, ahead);
            int s = along(p, right);
            left = Math.min(left, s);
            far = Math.max(far, s);
            if (Arrays.binarySearch(this.steered, l) < 0) {
                sum += a;
                straight++;
            } else {
                first = Math.max(first, a);
                last = Math.min(last, a);
            }
        }

        double centre = straight > 0 ? sum / straight : (first + last) / 2.0;
        return this.layout = new VehicleWheels.Layout(
            ahead, centre, (left + far) / 2.0, this.steered.length == 0 ? 0.0 : Math.max(first - centre, centre - last)
        );
    }

    float max() {
        return (float)ETConfig.value(ETConfig.STEERED_ANGLE);
    }

    double base(DeskBlockEntity desk) {
        return this.all.length == 0 ? 0.0 : this.layout(ahead(desk)).base;
    }

    static Direction ahead(DeskBlockEntity desk) {
        return desk.getBlockState().getValue(DeskBlock.FACING).getOpposite();
    }

    /** turning: which way the mount was told to turn, see SteeringHub. */
    private double angle(long wheel, Direction ahead, double turn, int turning) {
        double max = this.max();
        double wanted = Math.toRadians(turn * max);
        VehicleWheels.Layout l = this.layout(ahead);
        if (!(l.base < 0.5)) {
            BlockPos p = BlockPos.of(wheel);
            double k = Math.tan(wanted) / l.base;
            double a = along(p, ahead) - l.centre;
            if (turning != SteeringHub.BY_PLACE) {
                a = turning * (Math.abs(a) < 0.5 ? l.base : Math.abs(a));
            }

            double aside = along(p, ahead.getClockWise()) - l.middle;
            double lim = Math.toRadians(max + 12.0);
            return Math.clamp(Math.atan(a * k / Math.max(0.35, 1.0 - aside * k)), -lim, lim);
        } else {
            return turning == SteeringHub.OPPOSITE ? -wanted : wanted;
        }
    }

    private static int along(BlockPos p, Direction d) {
        return p.getX() * d.getStepX() + p.getZ() * d.getStepZ();
    }

    void drive(DeskBlockEntity desk, float turn, long changed) {
        if (this.all.length != 0) {
            Level level = desk.getLevel();
            long now = level.getGameTime();
            long who = desk.getBlockPos().asLong();
            boolean steers = desk.has(DeskBlock.Instrument.STEERING_WHEEL);
            float brake = desk.wheelBrake();
            Direction ahead = ahead(desk);

            for (long p : this.all) {
                BlockPos at = BlockPos.of(p);
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SteeredWheel w) {
                    boolean mine = steers && Arrays.binarySearch(this.steered, p) >= 0;
                    int turning = w instanceof SteeringHub hub ? hub.turning() : SteeringHub.BY_PLACE;
                    w.engines_transmission$controls().set(who, mine, mine ? -this.angle(p, ahead, turn, turning) : 0.0, changed, brake, now);
                }
            }
        }
    }

    String orders(DeskBlockEntity desk) {
        StringBuilder sb = new StringBuilder();
        long now = desk.getLevel().getGameTime();

        for (long p : this.all) {
            if (desk.getLevel().getBlockEntity(BlockPos.of(p)) instanceof SteeredWheel w) {
                Double yaw = w.engines_transmission$controls().yaw(now);
                sb.append(" ")
                    .append(BlockPos.of(p).toShortString())
                    .append(yaw == null ? " free" : String.format(" yaw %.1f", Math.toDegrees(yaw)))
                    .append(" brake ")
                    .append(w.engines_transmission$controls().brake(now, 0))
                    .append(";");
            }
        }

        return sb.toString();
    }

    void write(CompoundTag tag) {
        tag.putLongArray("SteeredWheels", this.steered);
        tag.putLongArray("Wheels", this.all);
    }

    void read(CompoundTag tag) {
        this.steered = tag.getLongArray("SteeredWheels");
        this.all = tag.getLongArray("Wheels");
        this.layout = null;
    }

    private record Layout(Direction ahead, double centre, double middle, double base) {
    }
}
