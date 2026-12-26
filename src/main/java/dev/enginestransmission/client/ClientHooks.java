package dev.enginestransmission.client;

import dev.enginestransmission.cable.ThrottleCableSpoolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

public final class ClientHooks {
    private ClientHooks() {
    }

    public static boolean holdingThrottleCable() {
        Player p = Minecraft.getInstance().player;
        return p != null && (p.getMainHandItem().getItem() instanceof ThrottleCableSpoolItem || p.getOffhandItem().getItem() instanceof ThrottleCableSpoolItem);
    }
}
