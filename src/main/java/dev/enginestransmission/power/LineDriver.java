package dev.enginestransmission.power;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.Direction;

/** Something that turns a line of the mod's own shafts: a reducer. */
public interface LineDriver {
    /**
     * How fast it turns the line that begins at this side, in the mod's own RPM and with a sign, or 0.
     *
     * @param meant the speed it would have if Create were not overstressed
     */
    float lineRpm(Direction out, boolean meant);

    /** Stress units that a reducer at the other end may hand on to Create, with what it takes already; below 0 = there is nothing that turns. */
    float lineSpare(Direction out);

    /** Stress units that Create takes from the line through this one. */
    default float lineTaken(Direction out) {
        return 0.0F;
    }

    /**
     * Whether something real turns this network of Create, not just other reducers. Only such a one may be handed on over a line: otherwise two
     * reducers in a ring would keep each other going for ever.
     */
    static boolean hasRealSource(KineticBlockEntity be) {
        if (be.hasNetwork()) {
            for (KineticBlockEntity s : be.getOrCreateNetwork().sources.keySet()) {
                if (!(s instanceof ReducerBlockEntity) && !s.isRemoved() && s.getGeneratedSpeed() != 0.0F) {
                    return true;
                }
            }
        }

        return false;
    }
}
