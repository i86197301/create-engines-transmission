package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour;
import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour.SwitchState;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public final class Placed {
    public static final int LABEL_LENGTH = 24;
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
        this.v = v;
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
        DeskBlock.Instrument kind = DeskBlock.Instrument.byId(t.getString("Kind"));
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
