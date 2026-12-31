package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour;
import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour.SwitchState;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public final class Placed {
    public static final int LABEL_LENGTH = 24;
    /** A gauge stays so far from the near and the far edge of the panel. */
    static final double GAUGE_NEAR = 1.0;
    static final double GAUGE_FAR = 0.4;
    public final DeskBlock.Instrument kind;
    public final int slot;
    public final double u;
    public final double v;
    String label = "";
    boolean closed;
    final SwitchingBehaviour[] poles;
    long closedUntil;
    long lastClick = -100L;
    float shown;
    float prev;

    public Placed(DeskBlock.Instrument kind, int slot, double u, double v) {
        this.kind = kind;
        this.slot = slot;
        this.u = u;
        DeskGeometry.Rect all = kind.surface.bounds;
        this.v = kind.gauge() ? Math.clamp(v, all.v1() + 2.4 + GAUGE_NEAR, all.v2() - 2.4 - GAUGE_FAR) : v;
        this.closed = kind == DeskBlock.Instrument.EMERGENCY_STOP;
        this.poles = new SwitchingBehaviour[kind.poles];

        for (int i = 0; i < this.poles.length; i++) {
            this.poles[i] = new SwitchingBehaviour();
        }
    }

    public String label() {
        return this.label;
    }

    public boolean closed() {
        return this.closed;
    }

    int node(int pole, boolean out) {
        return 16 + this.slot * 4 + pole + (out ? this.kind.poles : 0);
    }

    /** The contacts of an instrument that is no switch and has no numbers of its own in {@link DeskBlock.Contact}. */
    int contact(int i) {
        return 16 + this.slot * 4 + i;
    }

    public DeskGeometry.Rect footprint() {
        return this.kind.footprint(this.u, this.v);
    }

    void clientTick() {
        this.prev = this.shown;
        this.shown += ((this.closed ? 1 : 0) - this.shown) * 0.6F;
    }

    CompoundTag write() {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", this.kind.id());
        t.putInt("Slot", this.slot);
        t.putDouble("U", this.u);
        t.putDouble("V", this.v);
        if (this.kind.isSwitch()) {
            t.putBoolean("Closed", this.closed);
            if (!this.label.isEmpty()) {
                t.putString("Label", this.label);
            }
        }

        return t;
    }

    @Nullable
    static Placed read(CompoundTag t, Iterable<Placed> old) {
        String id = t.getString("Kind");
        // Up to 0.4.0 there was a button for the doors; what is wired to them now is a switch.
        DeskBlock.Instrument kind = id.equals("door_button") ? DeskBlock.Instrument.MOMENTARY_SWITCH : DeskBlock.Instrument.byId(id);
        if (kind == null) {
            return null;
        }

        int slot = t.getInt("Slot");
        double u = t.getDouble("U");
        double v = t.getDouble("V");
        Placed p = null;

        for (Placed o : old) {
            if (o.slot == slot && o.kind == kind && o.u == u && o.v == v) {
                p = o;
            }
        }

        boolean fresh = p == null;
        if (fresh) {
            p = new Placed(kind, slot, u, v);
        }

        if (kind.isSwitch()) {
            p.closed = t.getBoolean("Closed");
            p.label = t.getString("Label");
        }

        if (fresh) {
            p.shown = p.prev = p.closed ? 1.0F : 0.0F;

            for (SwitchingBehaviour b : p.poles) {
                b.isClosed = p.closed;
                if (p.closed) {
                    b.state = SwitchState.CLOSED;
                }
            }
        }

        return p;
    }
}
