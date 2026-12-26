package dev.enginestransmission.client;

import com.simibubi.create.AllItems;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.trolley.Frame;
import dev.enginestransmission.trolley.PoleSectionItem;
import dev.enginestransmission.trolley.TrolleyBaseBlockEntity;
import dev.enginestransmission.trolley.TrolleyLimits;
import dev.enginestransmission.trolley.TrolleyPayload;
import dev.enginestransmission.trolley.TrolleyPole;
import dev.enginestransmission.trolley.TrolleyRopeItem;
import dev.enginestransmission.util.Reach;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class TrolleyHands {
    private static final int NOTCH = 40;
    private static final int FINE = 8;
    @Nullable
    private static TrolleyRopeItem.Start aimed;
    private static boolean pressed;
    private static double wheel;
    private static int held;

    private TrolleyHands() {
    }

    public static boolean isAimedAt(TrolleyBaseBlockEntity be, int pole) {
        return aimed != null && aimed.pole() == pole && aimed.base().equals(be.getBlockPos());
    }

    public static void connector(BlockPos at, int node, @Nullable TrolleyRopeItem.Start rope, @Nullable TrolleyRopeItem.Start mine) {
        if (!pressed) {
            pressed = true;
            if (rope != null && !rope.equals(mine)) {
                send(rope, 1, 0, at);
            } else if (mine != null) {
                send(mine, 2, node, at);
            }
        }
    }

    public static boolean wheel(double notches) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.screen == null) {
            TrolleyRopeItem.Start mine = TrolleyBaseBlockEntity.heldBy(mc.player);
            if (mine == null) {
                return false;
            }

            wheel += notches * (mc.player.isShiftKeyDown() ? 8 : 40);
            int whole = (int)wheel;
            wheel -= whole;
            held = Math.max(held, 90);
            if (whole != 0) {
                send(mine, 3, whole, mine.base());
            }

            return true;
        } else {
            return false;
        }
    }

    private static void send(TrolleyRopeItem.Start pole, int action, int value, BlockPos at) {
        PacketDistributor.sendToServer(new TrolleyPayload(pole.base(), pole.pole(), action, value, at));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        aimed = null;
        if (!mc.options.keyUse.isDown()) {
            pressed = false;
        }

        if (player != null && mc.level != null) {
            if (mc.screen == null) {
                aimed = findAimed(mc, player);
            }

            TrolleyRopeItem.Start mine = TrolleyBaseBlockEntity.heldBy(player);
            if (mine != null && mc.level.getBlockEntity(mine.base()) instanceof TrolleyBaseBlockEntity be) {
                player.displayClientMessage(
                    ++held < 90
                        ? Component.translatable("create_engines_transmission.trolley.rope.in_hand_help")
                        : Component.translatable(
                            "create_engines_transmission.trolley.rope.in_hand",
                            be.poleName(mine.pole()),
                            be.stateName(mine.pole()),
                            String.format(Locale.ROOT, "%.1f", be.poles[mine.pole()].rope.length)
                        ),
                    true
                );
            } else {
                held = 0;
            }
        }
    }

    public static boolean click() {
        if (aimed == null) {
            return false;
        }

        if (pressed) {
            return true;
        }

        pressed = true;
        send(aimed, 0, 0, aimed.base());
        return true;
    }

    @Nullable
    private static TrolleyRopeItem.Start findAimed(Minecraft mc, LocalPlayer player) {
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!stack.is(ETItems.TROLLEY_ROPE.get())
            && !(stack.getItem() instanceof PoleSectionItem)
            && !stack.is(ETItems.GRAPHITE_INSERT.get())
            && !AllItems.WRENCH.isIn(stack)) {
            return null;
        }

        double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + 1.5;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double free = mc.hitResult != null && mc.hitResult.getType() != Type.MISS
            ? Math.sqrt(SableCompanion.INSTANCE.distanceSquaredWithSubLevels(mc.level, eye, mc.hitResult.getLocation())) + 0.1
            : reach;
        TrolleyLimits lim = TrolleyLimits.get();
        TrolleyRopeItem.Start best = null;
        double least = 0.2;

        for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(mc.level)) {
            double near = Math.sqrt(Reach.sqr(player, be.getBlockPos()));
            Frame f = be.frame();

            for (TrolleyPole p : be.poles) {
                double length = p.length(lim);
                if (!(near > length + reach)) {
                    Vec3 a = f.world(p.point(p.yaw, p.pitch, 0.6));
                    Vec3 b = f.world(p.point(p.yaw, p.pitch, length));
                    int steps = (int)(length * 12.0);

                    for (int i = 0; i <= steps; i++) {
                        Vec3 q = a.lerp(b, (double)i / steps);
                        double along = q.subtract(eye).dot(look);
                        if (!(along < 0.1) && !(along > Math.min(reach, free))) {
                            double d = q.distanceTo(eye.add(look.scale(along)));
                            if (d < least) {
                                least = d;
                                best = new TrolleyRopeItem.Start(be.getBlockPos(), p.index);
                            }
                        }
                    }
                }
            }
        }

        return best;
    }
}
