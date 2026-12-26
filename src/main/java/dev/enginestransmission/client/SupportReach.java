package dev.enginestransmission.client;

import dev.enginestransmission.trolley.LineAnchor;
import dev.enginestransmission.trolley.SupportItem;
import dev.enginestransmission.trolley.TrolleyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Ctrl and the mouse wheel with a line support in the hand: how far from the pole it goes. */
final class SupportReach {
    private static int blocks = SupportItem.USUAL;
    private static double left;
    @Nullable
    private static LocalPlayer told;
    private static int toldBlocks;

    private SupportReach() {
    }

    private static boolean inHand(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof SupportItem || player.getOffhandItem().getItem() instanceof SupportItem;
    }

    /** The server puts the block, so it has to know as well. */
    static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && inHand(player) && (told != player || toldBlocks != blocks)) {
            told = player;
            toldBlocks = blocks;
            SupportItem.set(player, blocks);
            PacketDistributor.sendToServer(new TrolleyPayload(BlockPos.ZERO, 0, TrolleyPayload.OUT, blocks, BlockPos.ZERO));
        }
    }

    static boolean wheel(double notches) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && Screen.hasControlDown() && inHand(mc.player)) {
            left += notches;
            int whole = (int)left;
            left -= whole;
            if (whole != 0) {
                blocks = Math.clamp(blocks + whole, 1, LineAnchor.REACH);
                mc.player.displayClientMessage(Component.translatable("create_engines_transmission.fitting.support.out", blocks), true);
                tick();
            }

            return true;
        } else {
            left = 0.0;
            return false;
        }
    }
}
