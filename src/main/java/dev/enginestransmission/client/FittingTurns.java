package dev.enginestransmission.client;

import com.simibubi.create.AllItems;
import dev.enginestransmission.trolley.LineCell;
import dev.enginestransmission.trolley.TrolleyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.network.PacketDistributor;

/** Ctrl and the mouse wheel turn the fitting the wrench points at: by a degree a notch, with Shift by more. */
public final class FittingTurns {
    private static double left;

    private FittingTurns() {
    }

    static boolean wheel(double notches) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
            && mc.level != null
            && mc.screen == null
            && Screen.hasControlDown()
            && AllItems.WRENCH.isIn(mc.player.getMainHandItem())
            && mc.hitResult instanceof BlockHitResult hit
            && hit.getType() == Type.BLOCK
            && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof LineCell) {
            left += notches;
            int whole = (int)left;
            left -= whole;
            if (whole != 0) {
                int by = Math.clamp(whole, -3, 3) * (Screen.hasShiftDown() ? TrolleyPayload.FAST_TURN : 1);
                PacketDistributor.sendToServer(new TrolleyPayload(hit.getBlockPos(), 0, TrolleyPayload.TURN, by, hit.getBlockPos()));
            }

            return true;
        } else {
            left = 0.0;
            return false;
        }
    }
}
