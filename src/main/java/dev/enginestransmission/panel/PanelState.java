package dev.enginestransmission.panel;

import com.george_vi.electroenergetics.CEEDataComponents;
import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

public class PanelState {
    public static final int SLOTS = 4;
    public static final int MAX_GROUP = 3;
    public static final String[] BUS = new String[]{"-", "L1", "L2", "L3", "N"};
    public final PanelState.Module[] modules = new PanelState.Module[4];
    public volatile boolean dirty;

    public PanelState() {
        for (int k = 0; k < 4; k++) {
            this.modules[k] = new PanelState.Module();
        }
    }

    public boolean isEmpty() {
        for (PanelState.Module m : this.modules) {
            if (m.present()) {
                return false;
            }
        }

        return true;
    }

    public int groupStart(int k) {
        while (k > 0 && this.modules[k - 1].linkRight) {
            k--;
        }

        return k;
    }

    public int groupEnd(int k) {
        while (k < 3 && this.modules[k].linkRight) {
            k++;
        }

        return k;
    }

    public int groupSize(int k) {
        return this.groupEnd(k) - this.groupStart(k) + 1;
    }

    public boolean canLink(int k) {
        if (k < 0 || k >= 3 || this.modules[k].linkRight) {
            return false;
        } else {
            return this.modules[k].present() && this.modules[k + 1].present() ? this.groupEnd(k + 1) - this.groupStart(k) + 1 <= 3 : false;
        }
    }

    public void link(int k) {
        if (this.canLink(k)) {
            this.modules[k].linkRight = true;
            boolean on = true;

            for (int i = this.groupStart(k); i <= this.groupEnd(k); i++) {
                on &= this.modules[i].closed;
            }

            this.setGroup(k, on);
            this.dirty = true;
        }
    }

    public void unlink(int k) {
        if (k >= 0 && k < 3 && this.modules[k].linkRight) {
            this.modules[k].linkRight = false;
            this.dirty = true;
        }
    }

    public void setGroup(int k, boolean closed) {
        for (int i = this.groupStart(k); i <= this.groupEnd(k); i++) {
            this.modules[i].closed = closed && this.modules[i].present();
            if (!closed) {
                this.modules[i].temp = 0.0F;
            }
        }

        this.dirty = true;
    }

    public void insert(int k, ItemStack stack) {
        PanelState.Module m = this.modules[k];
        m.stack = stack.copyWithCount(1);
        m.closed = false;
        m.temp = 0.0F;
        m.bus = 0;
        m.current = 0.0;
        m.amps = stack.getOrDefault(CEEDataComponents.FUSE_AMPERAGE, 100);
        m.behaviour = new SwitchingBehaviour();
        this.unlink(k - 1);
        this.unlink(k);
        this.dirty = true;
    }

    public ItemStack remove(int k) {
        PanelState.Module m = this.modules[k];
        ItemStack out = m.stack;
        this.unlink(k - 1);
        this.unlink(k);
        m.stack = ItemStack.EMPTY;
        m.closed = false;
        m.temp = 0.0F;
        m.bus = 0;
        m.current = 0.0;
        this.dirty = true;
        return out;
    }

    public void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        ListTag list = new ListTag();

        for (PanelState.Module m : this.modules) {
            CompoundTag t = new CompoundTag();
            if (m.present()) {
                t.put("Item", m.stack.save(registries));
                t.putBoolean("Closed", m.closed);
                t.putFloat("Temp", m.temp);
                t.putInt("Bus", m.bus);
                t.putBoolean("Link", m.linkRight);
                t.putInt("Amps", m.amps);
                t.putDouble("Current", m.current);
                if (!clientPacket) {
                    t.put("Behaviour", m.behaviour.write());
                }
            }

            list.add(t);
        }

        tag.put("Modules", list);
    }

    public void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        ListTag list = tag.getList("Modules", 10);

        for (int k = 0; k < 4; k++) {
            PanelState.Module m = this.modules[k];
            CompoundTag t = k < list.size() ? list.getCompound(k) : new CompoundTag();
            m.stack = t.contains("Item") ? ItemStack.parseOptional(registries, t.getCompound("Item")) : ItemStack.EMPTY;
            m.closed = t.getBoolean("Closed");
            m.temp = t.getFloat("Temp");
            m.bus = t.getInt("Bus");
            m.linkRight = t.getBoolean("Link");
            m.amps = t.contains("Amps") ? t.getInt("Amps") : 100;
            m.current = t.getDouble("Current");
            if (!clientPacket) {
                m.behaviour = t.contains("Behaviour") ? new SwitchingBehaviour(t.getCompound("Behaviour")) : new SwitchingBehaviour();
            }
        }
    }

    public static class Module {
        public ItemStack stack = ItemStack.EMPTY;
        public boolean closed;
        public float temp;
        public int bus;
        public boolean linkRight;
        public int amps = 100;
        public double current;
        public SwitchingBehaviour behaviour = new SwitchingBehaviour();

        public boolean present() {
            return !this.stack.isEmpty();
        }
    }
}
