package dev.enginestransmission.power;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** One side of a driver with the line of shafts that begins there: turns it and tells what it costs. */
public final class LineEnd {
    public static final int LONGEST = 64;
    private static final int LOOKS = 5;
    private float load;
    private float rpm;
    private int parts;
    private float taken;
    private boolean looked;
    @Nullable
    private BlockEntity far;

    /** Stress units, at the speed the line has now. */
    public float load() {
        return this.load;
    }

    public float rpm() {
        return this.rpm;
    }

    public int parts() {
        return this.parts;
    }

    /** How much of the load is what a reducer at the other end hands on to Create. */
    public float taken() {
        return this.taken;
    }

    boolean looked() {
        return this.looked;
    }

    /** What turns the line from its other end, if there is anything that could. */
    @Nullable
    LineDriver far() {
        return this.far instanceof LineDriver d && !this.far.isRemoved() ? d : null;
    }

    void show(float load, float rpm, int parts) {
        this.load = load;
        this.rpm = rpm;
        this.parts = parts;
    }

    /** True if something about the line has changed. */
    public <T extends BlockEntity & LineDriver> boolean tick(T self, Direction out) {
        Level level = self.getLevel();
        BlockPos pos = self.getBlockPos();
        float real = self.lineRpm(out, false);
        if (real != 0.0F == (this.rpm != 0.0F) && level.getGameTime() % LOOKS != Math.floorMod(pos.hashCode(), LOOKS)) {
            return false;
        }

        List<TurningBlockEntity> line = new ArrayList<>();
        BlockEntity far = null;
        BlockPos p = pos;

        for (int i = 0; i < LONGEST; i++) {
            p = p.relative(out);
            BlockEntity be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
            if (PowerShaftBlock.joinLine(level, p, out.getAxis())) {
                be = level.getBlockEntity(p);
            }

            if (be instanceof TurningBlockEntity t && t.axis() == out.getAxis()) {
                line.add(t);
                if (t instanceof PowerShaftBlockEntity shaft) {
                    shaft.hold();
                }
            } else if (!Brushes.in(be, out.getAxis())) {
                far = be;
                break;
            }
        }

        this.far = far;
        this.looked = true;

        // With a driver at each end the faster one turns the line and carries all of it, two equally fast ones share.
        float mine = self.lineRpm(out, true);
        float theirs = far instanceof LineDriver d ? d.lineRpm(out.getOpposite(), true) : 0.0F;
        float ahead = Math.abs(mine) - Math.abs(theirs);
        boolean even = Math.abs(ahead) < 0.5F && far != null;
        float share = mine == 0.0F ? 0.0F : (even ? 0.5F : (ahead > 0.0F ? 1.0F : 0.0F));
        double watts = 0.0;
        if (share > 0.0F) {
            boolean leads = !even || pos.asLong() < far.getBlockPos().asLong();

            for (TurningBlockEntity t : line) {
                watts += t.demand(Math.abs(mine));
                if (leads && real != 0.0F) {
                    t.drive(real);
                }
            }
        }

        this.taken = share > 0.0F && far instanceof LineDriver d ? d.lineTaken(out.getOpposite()) * share : 0.0F;
        float load = (float)(watts * GeneratorMath.stressPerWatt()) * share + this.taken;
        boolean changed = load != this.load || real != this.rpm || line.size() != this.parts;
        this.show(load, real, line.size());
        return changed;
    }
}
