package dev.enginestransmission.client;

import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import dev.enginestransmission.seat.DriverSeatBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class DriverSeats {
    private static final float NECK = 75.0F;
    @Nullable
    private static BlockPos mine;

    private DriverSeats() {
    }

    static boolean driving() {
        return mine != null;
    }

    @Nullable
    private static Direction front(Player p) {
        if (p.getVehicle() instanceof SeatEntity s) {
            BlockState b = s.level().getBlockState(s.blockPosition());
            return b.getBlock() instanceof DriverSeatBlock ? b.getValue(DriverSeatBlock.FACING) : null;
        } else {
            return null;
        }
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            for (Player p : mc.level.players()) {
                Direction d = front(p);
                if (d != null) {
                    float off = Mth.wrapDegrees(p.getYHeadRot() - d.toYRot());
                    p.yBodyRot = d.toYRot() + (Math.abs(off) > 75.0F ? off - Math.copySign(75.0F, off) : 0.0F);
                }
            }

            Direction d = front(mc.player);
            if (d == null) {
                mine = null;
            } else {
                BlockPos at = mc.player.getVehicle().blockPosition();
                if (!at.equals(mine)) {
                    mine = at;
                    mc.player.setYRot(d.toYRot());
                    mc.player.yRotO = mc.player.getYRot();
                    mc.player.setYHeadRot(d.toYRot());
                    mc.player.setXRot(12.0F);
                    mc.player.xRotO = 12.0F;
                    Options o = mc.options;
                    mc.player
                        .displayClientMessage(
                            DeskHold.anyDesk()
                                ? Component.translatable(
                                    "create_engines_transmission.driver_seat.keys",
                                    o.keyLeft.getTranslatedKeyMessage(),
                                    o.keyRight.getTranslatedKeyMessage(),
                                    o.keyUp.getTranslatedKeyMessage(),
                                    o.keyDown.getTranslatedKeyMessage(),
                                    o.keyShift.getTranslatedKeyMessage()
                                )
                                : Component.translatable("create_engines_transmission.driver_seat.no_desk"),
                            true
                        );
                }
            }
        } else {
            mine = null;
        }
    }
}
