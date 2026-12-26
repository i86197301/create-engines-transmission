package dev.enginestransmission.desk;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;

/** Who holds Ctrl right now, so that instruments go onto whole pixels of the desk. Each side keeps its own players here. */
public final class PixelSnap {
    private static final Map<Player, Boolean> HELD = Collections.synchronizedMap(new WeakHashMap<>());

    private PixelSnap() {
    }

    public static void set(Player player, boolean held) {
        if (held) {
            HELD.put(player, true);
        } else {
            HELD.remove(player);
        }
    }

    public static boolean on(Player player) {
        return HELD.containsKey(player);
    }
}
