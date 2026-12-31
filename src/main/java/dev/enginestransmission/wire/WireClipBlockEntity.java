package dev.enginestransmission.wire;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.CEEDataComponents;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class WireClipBlockEntity extends SmartBlockEntity {
    /** So many looks in a row without a wire or a wall, and it is gone. */
    private static final int LOST = 3;
    private final Map<Integer, WireClipBlockEntity.Point> points = new TreeMap<>();
    private final Map<Integer, Integer> alone = new HashMap<>();
    private final Map<Integer, Integer> loose = new HashMap<>();

    public WireClipBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.setLazyTickRate(10);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public Map<Integer, WireClipBlockEntity.Point> points() {
        return Collections.unmodifiableMap(this.points);
    }

    public int near(Vec3 at, double r) {
        int best = -1;

        for (Entry<Integer, WireClipBlockEntity.Point> e : this.points.entrySet()) {
            double d = e.getValue().at.add(Vec3.atLowerCornerOf(this.worldPosition)).distanceTo(at);
            if (!(d > r)) {
                r = d;
                best = e.getKey();
            }
        }

        return best;
    }

    int add(WireRun.Spot s) {
        int id = this.near(s.at(), WireRun.JOINS);
        if (id >= 0) {
            return id;
        }

        id = 0;

        while (this.points.containsKey(id)) {
            id++;
        }

        this.points.put(id, new WireClipBlockEntity.Point(s.at().subtract(Vec3.atLowerCornerOf(this.worldPosition)), s.face(), s.other()));
        this.changed();
        return id;
    }

    void remove(int id) {
        this.points.remove(id);
        this.alone.remove(id);
        this.loose.remove(id);
        if (this.points.isEmpty()) {
            this.level.removeBlock(this.worldPosition, false);
        } else {
            this.changed();
        }
    }

    private void changed() {
        this.setChanged();
        this.sendData();
        if (this.level instanceof ServerLevel sl && this.getBlockState().getBlock() instanceof WireClipBlock b) {
            b.ensureNodesExist(sl, this.worldPosition, this.getBlockState());
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (this.level instanceof ServerLevel sl && !this.isRemoved()) {
            for (int id : List.copyOf(this.points.keySet())) {
                boolean used = WireClipBlock.used(sl, this.worldPosition, id) || this.begun(sl, id);
                if (over(this.alone, id, !used) || over(this.loose, id, !this.held(this.points.get(id)))) {
                    this.remove(id);
                    if (this.isRemoved() || this.points.isEmpty()) {
                        return;
                    }
                }
            }
        }
    }

    /** Somebody has begun a wire here and still holds its other end. */
    private boolean begun(ServerLevel level, int id) {
        InWorldNode n = new InWorldNode(id, this.worldPosition);

        for (Player player : level.players()) {
            Inventory all = player.getInventory();

            for (int i = 0; i < all.getContainerSize(); i++) {
                if (n.equals(all.getItem(i).get(CEEDataComponents.SELECTED_NODE))) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean over(Map<Integer, Integer> count, int id, boolean bad) {
        if (bad) {
            return count.merge(id, 1, Integer::sum) >= LOST;
        }

        count.remove(id);
        return false;
    }

    private boolean held(WireClipBlockEntity.Point p) {
        Vec3 at = p.at.add(Vec3.atLowerCornerOf(this.worldPosition));

        List<Vec3> behind = p.other == null
            ? List.of(at.relative(p.face, -0.2))
            : List.of(at.relative(p.face, -0.2), at.relative(p.other, -0.2), at.relative(p.face, -0.2).relative(p.other, -0.2));

        for (Vec3 b : behind) {
            BlockPos q = BlockPos.containing(b);
            if (!this.level.isLoaded(q)) {
                return true;
            }

            BlockState s = this.level.getBlockState(q);
            if (!(s.getBlock() instanceof WireClipBlock) && !s.getShape(this.level, q).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        ListTag l = new ListTag();
        this.points.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", id);
            t.putDouble("X", p.at.x);
            t.putDouble("Y", p.at.y);
            t.putDouble("Z", p.at.z);
            t.putByte("Face", (byte)p.face.get3DDataValue());
            if (p.other != null) {
                t.putByte("Other", (byte)p.other.get3DDataValue());
            }

            l.add(t);
        });
        tag.put("Clips", l);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.points.clear();
        ListTag l = tag.getList("Clips", 10);

        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            this.points
                .put(
                    t.getInt("Id"),
                    new WireClipBlockEntity.Point(
                        new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")),
                        Direction.from3DDataValue(t.getByte("Face")),
                        t.contains("Other") ? Direction.from3DDataValue(t.getByte("Other")) : null
                    )
                );
        }

        if (clientPacket && this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8);
        }
    }

    public record Point(Vec3 at, Direction face, @Nullable Direction other) {
    }
}
