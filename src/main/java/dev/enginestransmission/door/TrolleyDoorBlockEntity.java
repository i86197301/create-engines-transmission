package dev.enginestransmission.door;

import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlockEntity;
import dev.enginestransmission.util.Loaded;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import org.jetbrains.annotations.Nullable;

public class TrolleyDoorBlockEntity extends SlidingDoorBlockEntity {
    static final Loaded<TrolleyDoorBlockEntity> LOADED = new Loaded<>();
    /** From this voltage on the drive opens the door, and it holds it open down to the lower one. */
    static final double OPENS_AT = 4.0;
    static final double HOLDS_TO = 2.0;
    /** Volts at which the door would open in one tick: 12 V take 4 seconds, 48 V one second. */
    private static final double VOLTS_PER_SPEED = 960.0;
    private static final float SLOWEST = 0.00625F;
    private static final float FASTEST = 0.25F;
    /** Share of the way per tick when the door is moved by hand, by redstone or otherwise. */
    private static final float HAND = 0.15F;
    /** The spring that closes the door when the voltage is gone. */
    private static final float SPRING = 0.05F;
    /** The collector may lose the line for a moment: the door waits so many ticks before it closes. */
    private static final int PATIENCE = 10;
    private boolean loaded;
    private boolean settled;
    private double volts;
    private long measuredAt = -100L;
    private boolean powered;
    /** The voltage was there no longer than that: someone pressed a button. The door then stays as it was put, until the next press. */
    private static final int PRESS = 15;
    private long poweredAt = -1000L;
    private boolean openedIt;
    private int without;
    private int since;
    private boolean toward;
    private float speed = HAND;

    public TrolleyDoorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.toward = isOpen(state);
    }

    void measured(double v) {
        this.volts = v;
        this.measuredAt = this.level.getGameTime();
    }

    /** Share of its way that the door moves in a tick. */
    public float speed() {
        return this.speed;
    }

    static float speedAt(double v) {
        return (float)Math.clamp(v / VOLTS_PER_SPEED, SLOWEST, FASTEST);
    }

    @Override
    public void tick() {
        if (this.level != null) {
            if (!this.loaded) {
                this.loaded = true;
                LOADED.add(this.level, this);
            }

            if (this.level instanceof ServerLevel sl) {
                if (!this.settled) {
                    this.settled = true;
                    BlockPos top = this.worldPosition.above();
                    BlockState s = sl.getBlockState(top);
                    if (s.getBlock() instanceof TrolleyDoorBlock b && TrolleyDoorBlock.hasContacts(s)) {
                        b.ensureNodesExist(sl, top, s);
                    }
                }

                this.byVoltage();
            }

            // Whoever else moved the door did it at the usual speed.
            boolean open = isOpen(this.getBlockState());
            if (open != this.toward) {
                this.toward = open;
                this.speed = HAND;
            }
        }

        super.tick();
    }

    /** The door follows the voltage only when it comes or goes: in between it can be moved by hand. A switch holds it open, a button opens and shuts it in turn. */
    private void byVoltage() {
        double v = this.level.getGameTime() - this.measuredAt > 5L ? 0.0 : this.volts;
        if (v >= (this.powered ? HOLDS_TO : OPENS_AT)) {
            this.without = 0;
            if (!this.powered) {
                TrolleyDoorBlockEntity other = this.pair();
                boolean second = other != null && other.powered;
                this.openedIt = second ? other.openedIt : !isOpen(this.getBlockState());
                this.poweredAt = second ? other.poweredAt : this.level.getGameTime();
                this.powered = true;
                this.since = 0;
                this.setChanged();
                this.move(true, speedAt(v));
            } else if (this.since < 5) {
                // The load comes in over a few ticks, the voltage settles meanwhile.
                this.since++;
                float s = speedAt(v);
                if (this.speed != HAND && this.toward && Math.abs(s - this.speed) > 0.1F * this.speed) {
                    this.pace(true, s);
                }
            }
        } else if (this.powered && ++this.without >= PATIENCE) {
            this.powered = false;
            this.without = 0;
            this.setChanged();
            boolean pressed = this.level.getGameTime() - PATIENCE - this.poweredAt <= PRESS;
            TrolleyDoorBlockEntity other = this.pair();
            if (!(pressed && this.openedIt) && !this.getBlockState().getValue(DoorBlock.POWERED) && (other == null || !other.powered)) {
                this.move(false, SPRING);
            }
        }
    }

    private void move(boolean open, float speed) {
        BlockState s = this.getBlockState();
        if (s.getBlock() instanceof TrolleyDoorBlock b) {
            this.pace(open, speed);
            b.setOpen(null, this.level, s, this.worldPosition, open);
        }
    }

    private void pace(boolean open, float speed) {
        for (TrolleyDoorBlockEntity d : new TrolleyDoorBlockEntity[]{this, this.pair()}) {
            if (d != null) {
                d.toward = open;
                d.speed = speed;
                d.sendData();
            }
        }
    }

    /** The other half of a double door. */
    @Nullable
    private TrolleyDoorBlockEntity pair() {
        BlockState s = this.getBlockState();
        Direction facing = s.getValue(DoorBlock.FACING);
        boolean left = s.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT;
        BlockPos at = this.worldPosition.relative(left ? facing.getClockWise() : facing.getCounterClockWise());
        BlockState o = this.level.getBlockState(at);
        return o.is(s.getBlock())
                && o.getValue(DoorBlock.FACING) == facing
                && o.getValue(DoorBlock.HINGE) != s.getValue(DoorBlock.HINGE)
                && this.level.getBlockEntity(at) instanceof TrolleyDoorBlockEntity be
            ? be
            : null;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("Voltage", this.powered);
        tag.putBoolean("Toward", this.toward);
        tag.putFloat("Speed", this.speed);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.powered = tag.getBoolean("Voltage");
        if (tag.contains("Speed")) {
            this.toward = tag.getBoolean("Toward");
            this.speed = Math.clamp(tag.getFloat("Speed"), SLOWEST, FASTEST);
        }
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        this.settled = false;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        LOADED.remove(this.level, this);
        this.loaded = false;
    }
}
