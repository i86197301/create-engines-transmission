package dev.enginestransmission.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class Loaded<T extends BlockEntity> {
    private final Map<Level, Set<T>> all = Collections.synchronizedMap(new WeakHashMap<>());

    public void add(Level level, T be) {
        this.all.computeIfAbsent(level, l -> Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()))).add(be);
    }

    public void remove(Level level, T be) {
        Set<T> s = level == null ? null : this.all.get(level);
        if (s != null) {
            s.remove(be);
        }
    }

    public List<T> in(Level level) {
        Set<T> s = this.all.get(level);
        if (s == null) {
            return List.of();
        }

        List<T> out = new ArrayList<>();
        synchronized (s) {
            for (T be : s) {
                if (!be.isRemoved()) {
                    out.add(be);
                }
            }
        }

        return out;
    }
}
