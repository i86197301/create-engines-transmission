package dev.enginestransmission.client;

import com.george_vi.electroenergetics.foundation.CEEHoldInteractionHandler;
import com.george_vi.electroenergetics.foundation.HoldInteractionBehavior;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.DeskPayload;
import dev.enginestransmission.desk.Reverser;
import dev.enginestransmission.seat.DriverSeatBlock;
import dev.enginestransmission.seat.DriverSeatBlockEntity;
import dev.enginestransmission.util.Reach;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class DeskHold {
    private static final double DRIVER = 4.0;
    private static final double FEET = 3.0;
    private static final float TURN = 12.0F;
    private static final float BACK = 8.0F;
    private static final int NOTCH = 10;
    private static final double PUSH = 5.0;
    private static final Set<DeskBlockEntity> DESKS = Collections.newSetFromMap(new WeakHashMap<>());
    @Nullable
    private static BlockPos pressed;
    private static int pressedPedal;
    @Nullable
    private static BlockPos sentTo;
    private static int sent;
    private static int sentAgo;
    @Nullable
    private static BlockPos steered;
    private static float angle;
    private static int angleSent;
    @Nullable
    private static Vec3 was;
    private static double speed;

    private DeskHold() {
    }

    public static void seen(DeskBlockEntity be) {
        DESKS.add(be);
    }

    public static void use(BlockPos pos, DeskBlock.Instrument kind) {
        if (kind == DeskBlock.Instrument.STEERING_WHEEL) {
            if (!CEEHoldInteractionHandler.isInteracting() && desk(pos) != null) {
                CEEHoldInteractionHandler.startInteraction(new DeskHold.Wheel(pos));
            }
        } else {
            pressed = pos;
            pressedPedal = kind == DeskBlock.Instrument.GAS_PEDAL ? 1 : 2;
        }
    }

    public static boolean busy() {
        return pressed != null || CEEHoldInteractionHandler.getInteractionPos() instanceof DeskHold.Wheel;
    }

    public static boolean wheel(double notches) {
        Minecraft mc = Minecraft.getInstance();
        if (notches != 0.0 && mc.screen == null && mc.player != null && mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK) {
            if (mc.level.getBlockEntity(h.getBlockPos()) instanceof DriverSeatBlockEntity seat) {
                return DriverSeatBlock.onReverser(seat.getBlockState(), h.getBlockPos(), h.getLocation()) && turn(mc, seat.reverser, notches);
            }

            DeskBlockEntity hit = desk(h.getBlockPos());
            DeskBlock.Spot at = hit == null ? null : DeskBlock.spot(hit, h.getLocation());
            DeskBlockEntity be = at == null ? hit : at.desk();
            DeskBlock.Instrument kind = at != null && at.item() != null ? at.item().kind : null;
            if (kind == DeskBlock.Instrument.REVERSER) {
                return turn(mc, be.reverser, notches);
            } else {
                boolean motor = kind == DeskBlock.Instrument.MOTOR_CONTROLLER;
                if (!motor && kind != DeskBlock.Instrument.THROTTLE) {
                    return false;
                }

                int was = motor ? be.motorControl.lever() : be.throttle();
                int to = Mth.clamp(was + (notches > 0.0 ? 10 : -10), 0, 100);
                if (to != was) {
                    if (motor) {
                        be.motorControl.setLever(to);
                    } else {
                        be.setThrottle(to);
                    }

                    PacketDistributor.sendToServer(new DeskPayload(be.getBlockPos(), motor ? 5 : 1, to));
                    mc.player.playSound(SoundEvents.LEVER_CLICK, 0.15F, 0.7F + to * 0.006F);
                }

                mc.player.displayClientMessage(Component.translatable("create_engines_transmission.desk." + (motor ? "controller" : "throttle"), to), true);
                return true;
            }
        } else {
            return false;
        }
    }

    /** One notch of the mouse wheel is one place of the reverser. */
    private static boolean turn(Minecraft mc, Reverser r, double notches) {
        int way = Mth.clamp(r.way() + (notches > 0.0 ? 1 : -1), -1, 1);
        if (r.keyOut()) {
            mc.player.displayClientMessage(Component.translatable("create_engines_transmission.desk.reverser.no_key"), true);
        } else if (way != r.way()) {
            PacketDistributor.sendToServer(new DeskPayload(r.pos(), 6, way + 1));
        }

        return true;
    }

    @Nullable
    private static DeskBlockEntity desk(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof DeskBlockEntity be ? be : null;
    }

    private static boolean inReach(BlockPos pos) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }

        double r = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + 1.0;
        return Reach.sqr(player, pos) <= r * r;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            steerByKeys(mc);
            if (pressed != null && (!mc.options.keyUse.isDown() || desk(pressed) == null || !inReach(pressed))) {
                pressed = null;
            }

            BlockPos at = pressed;
            int pedals = pressed == null ? 0 : pressedPedal;
            if (mc.player.isPassenger() && mc.screen == null) {
                int keys = (mc.options.keyUp.isDown() ? 1 : 0) | (mc.options.keyDown.isDown() ? 2 : 0);
                DeskBlockEntity near = keys != 0 && at == null
                    ? nearest(bex -> bex.has(DeskBlock.Instrument.GAS_PEDAL) || bex.has(DeskBlock.Instrument.BRAKE_PEDAL))
                    : null;
                if (near != null) {
                    at = near.getBlockPos();
                }

                if (at != null) {
                    pedals |= keys;
                }
            }

            if (sentTo != null && sent != 0 && !sentTo.equals(at)) {
                PacketDistributor.sendToServer(new DeskPayload(sentTo, 3, 0));
                sent = 0;
            }

            if (at != null && (pedals & 1) != 0 && (sent & 1) == 0 && desk(at) instanceof DeskBlockEntity be) {
                if (be.rowParked()) {
                    mc.player.displayClientMessage(Component.translatable("create_engines_transmission.desk.parking.holds"), true);
                } else if (!(be.rowWith(DeskBlock.Instrument.MOTOR_CONTROLLER) instanceof DeskBlockEntity control)) {
                    // An engine on a cable needs nothing else.
                } else if (be.reverserInUse() instanceof Reverser r && r.way() == 0) {
                    mc.player
                        .displayClientMessage(
                            Component.translatable("create_engines_transmission.desk.reverser." + (r.keyOut() ? "no_key" : "at_zero")), true
                        );
                } else if (control.motorControl.lever() == 0) {
                    mc.player.displayClientMessage(Component.translatable("create_engines_transmission.desk.controller.at_zero"), true);
                }
            }

            if (at != null && (pedals != sent || ++sentAgo >= 4)) {
                PacketDistributor.sendToServer(new DeskPayload(at, 3, pedals));
                sentTo = at;
                sent = pedals;
                sentAgo = 0;
            }
        } else {
            pressed = sentTo = steered = null;
            was = null;
            sent = 0;
            DESKS.clear();
        }
    }

    @Nullable
    private static DeskBlockEntity nearest(Predicate<DeskBlockEntity> which) {
        Minecraft mc = Minecraft.getInstance();
        boolean driver = DriverSeats.driving();
        DeskBlockEntity best = null;
        double dist = driver ? 16.0 : 9.0;

        for (DeskBlockEntity be : DESKS) {
            if (!be.isRemoved() && be.getLevel() == mc.level && which.test(be)) {
                double d = Reach.sqr(mc.player, be.getBlockPos());
                if (d < dist && (driver || !hasDriversSeat(be))) {
                    dist = d;
                    best = be;
                }
            }
        }

        return best;
    }

    private static boolean hasDriversSeat(DeskBlockEntity be) {
        BlockPos p = be.getBlockPos();

        for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -2, -3), p.offset(3, 2, 3))) {
            if (be.getLevel().getBlockState(q).getBlock() instanceof DriverSeatBlock) {
                return true;
            }
        }

        return false;
    }

    static boolean anyDesk() {
        return nearest(be -> true) != null;
    }

    private static void steerByKeys(Minecraft mc) {
        Vec3 at = SableCompanion.INSTANCE.projectOutOfSubLevel(mc.level, mc.player.position());
        speed = was != null && mc.player.isPassenger() ? Mth.lerp(0.3, speed, Math.min(60.0, at.distanceTo(was) * 20.0)) : 0.0;
        was = at;
        int way = mc.player.isPassenger() && mc.screen == null ? (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0) : 0;
        DeskBlockEntity near = way == 0 ? null : nearest(bex -> bex.has(DeskBlock.Instrument.STEERING_WHEEL));
        boolean byMouse = CEEHoldInteractionHandler.getInteractionPos() instanceof DeskHold.Wheel;
        if (steered != null && (byMouse || near != null && !near.getBlockPos().equals(steered) || desk(steered) == null)) {
            DeskBlockEntity old = desk(steered);
            if (old != null && !byMouse) {
                old.steeringHere = false;
            }

            steered = null;
        }

        if (!byMouse) {
            if (steered == null) {
                if (near == null) {
                    return;
                }

                steered = near.getBlockPos();
                if (near.steeredWheels() == 0) {
                    mc.player.displayClientMessage(Component.translatable("create_engines_transmission.desk.steer.no_cable"), true);
                }

                angle = near.steer();
                angleSent = Math.round(angle * 10.0F);
            }

            DeskBlockEntity be = desk(steered);
            be.steeringHere = true;
            float end = keysEnd(be);
            float to = near == null ? 0.0F : way * end;
            angle = Mth.approach(angle, to, Math.abs(angle) > end + 1.0F ? 22.5F : Math.max(4.0F, end / (to == 0.0F ? 8.0F : 12.0F)));
            be.setSteer(angle);
            int now = Math.round(angle * 10.0F);
            if (now != angleSent) {
                PacketDistributor.sendToServer(new DeskPayload(steered, 4, now));
            }

            angleSent = now;
            if (near == null && angle == 0.0F) {
                be.steeringHere = false;
                steered = null;
            }
        }
    }

    private static float keysEnd(DeskBlockEntity be) {
        double base = be.wheelBase() < 1.0 ? 4.0 : be.wheelBase();
        double most = speed < 1.0 ? 90.0 : Math.max(1.5, Math.toDegrees(Math.atan(5.0 * base / (speed * speed))));
        return 270.0F * (float)Math.min(1.0, most / be.wheelMax());
    }

    private static final class Wheel implements HoldInteractionBehavior {
        private static final float PER_UNIT = 0.45F;
        private final BlockPos pos;
        private float angle;
        private int told;

        Wheel(BlockPos pos) {
            this.pos = pos;
            DeskBlockEntity be = DeskHold.desk(pos);
            this.angle = be == null ? 0.0F : be.steer();
            this.told = Math.round(this.angle * 10.0F);
            if (be != null) {
                be.steeringHere = true;
            }
        }

        @Override
        public void release() {
            DeskBlockEntity be = DeskHold.desk(this.pos);
            if (be != null) {
                be.steeringHere = false;
            }
        }

        @Override
        public void tick() {
            DeskBlockEntity be = DeskHold.desk(this.pos);
            if (be != null) {
                be.setSteer(this.angle);
                int now = Math.round(this.angle * 10.0F);
                if (now != this.told) {
                    PacketDistributor.sendToServer(new DeskPayload(this.pos, 4, now));
                }

                this.told = now;
                int road = Math.round(be.wheelAngle());
                String way = be.steeredWheels() == 0 ? "no_cable" : (road == 0 ? "straight" : (road > 0 ? "right" : "left"));
                Minecraft.getInstance()
                    .player
                    .displayClientMessage(Component.translatable("create_engines_transmission.desk.steer." + way, Math.abs(road)), true);
            }
        }

        @Override
        public void onMouseMove(double y, double x) {
            this.angle = Mth.clamp(this.angle + (float)x * 0.45F, -270.0F, 270.0F);
        }

        @Override
        public boolean isStillActive() {
            DeskBlockEntity be = DeskHold.desk(this.pos);
            return be != null && be.has(DeskBlock.Instrument.STEERING_WHEEL) && DeskHold.inReach(this.pos);
        }
    }
}
