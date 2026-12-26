package dev.enginestransmission.desk;

import dev.enginestransmission.seat.DriverSeatBlockEntity;
import dev.enginestransmission.util.Reach;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DeskPayload(BlockPos pos, int action, int value) implements CustomPacketPayload {
    public static final int KEY = 0;
    public static final int THROTTLE = 1;
    public static final int KEY_OUT = 2;
    public static final int PEDALS = 3;
    public static final int STEER = 4;
    public static final int CONTROLLER = 5;
    public static final int REVERSER = 6;
    public static final int REVERSER_KEY = 7;
    public static final Type<DeskPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "desk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeskPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, DeskPayload::pos, ByteBufCodecs.VAR_INT, DeskPayload::action, ByteBufCodecs.VAR_INT, DeskPayload::value, DeskPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
            .playToServer(TYPE, STREAM_CODEC, DeskPayload::handle)
            .playToServer(DeskPayload.Label.TYPE, DeskPayload.Label.STREAM_CODEC, DeskPayload.Label::handle)
            .playToServer(DeskPayload.Snap.TYPE, DeskPayload.Snap.STREAM_CODEC, DeskPayload.Snap::handle);
    }

    private static void handle(DeskPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player player = ctx.player();
            Level level = player.level();
            BlockPos pos = msg.pos();
            if (level.isLoaded(pos) && !(Reach.sqr(player, pos) > 64.0)) {
                if (level.getBlockEntity(pos) instanceof DriverSeatBlockEntity seat && (msg.action() == 6 || msg.action() == 7)) {
                    turn(seat.reverser, msg, level, player);
                }

                if (level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
                    if (msg.action() == 0 && be.has(DeskBlock.Instrument.LOCK)) {
                        int v = msg.value();
                        if (v < 0 || v > 3) {
                            return;
                        }

                        DeskBlockEntity.KeyPos k = DeskBlockEntity.KeyPos.values()[v];
                        if (k == DeskBlockEntity.KeyPos.START && be.key().ordinal() < DeskBlockEntity.KeyPos.ON.ordinal()) {
                            return;
                        }

                        be.setKey(k);
                    } else if (msg.action() != 2 || !be.has(DeskBlock.Instrument.LOCK)) {
                        if (msg.action() == 1 && be.has(DeskBlock.Instrument.THROTTLE)) {
                            be.setThrottle(msg.value());
                        } else if (msg.action() == 5 && be.has(DeskBlock.Instrument.MOTOR_CONTROLLER)) {
                            be.motorControl.setLever(msg.value());
                        } else if (msg.action() == 6 && be.has(DeskBlock.Instrument.REVERSER)) {
                            turn(be.reverser, msg, level, player);
                        } else if (msg.action() != 7 || !be.has(DeskBlock.Instrument.REVERSER)) {
                            if (msg.action() == 3) {
                                be.hold(msg.value());
                            } else if (msg.action() == 4) {
                                be.setSteer(msg.value() / 10.0F);
                            }
                        } else {
                            turn(be.reverser, msg, level, player);
                        }
                    } else if (msg.value() == 0) {
                        be.lock.takeOut(level, pos, player);
                    } else {
                        for (ItemStack stack : player.getInventory().items) {
                            if (be.lock.insert(level, pos, stack)) {
                                break;
                            }
                        }
                    }
                }
            }
        });
    }

    /** Turns a reverser, or takes its key out or puts it in, wherever it stands. */
    private static void turn(Reverser r, DeskPayload msg, Level level, Player player) {
        if (msg.action() == 6) {
            r.set(level, msg.pos(), player, msg.value() - 1);
        } else if (msg.value() == 0) {
            r.takeOut(level, msg.pos(), player);
        } else {
            for (ItemStack stack : player.getInventory().items) {
                if (r.insert(level, msg.pos(), stack)) {
                    break;
                }
            }
        }
    }

    /** The player pressed or let go of Ctrl. */
    public record Snap(boolean held) implements CustomPacketPayload {
        public static final Type<DeskPayload.Snap> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "desk_snap"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DeskPayload.Snap> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DeskPayload.Snap::held, DeskPayload.Snap::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void handle(DeskPayload.Snap msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> PixelSnap.set(ctx.player(), msg.held()));
        }
    }

    public record Label(BlockPos pos, int slot, String label) implements CustomPacketPayload {
        public static final Type<DeskPayload.Label> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "desk_label"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DeskPayload.Label> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            DeskPayload.Label::pos,
            ByteBufCodecs.VAR_INT,
            DeskPayload.Label::slot,
            ByteBufCodecs.stringUtf8(24),
            DeskPayload.Label::label,
            DeskPayload.Label::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void handle(DeskPayload.Label msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                Player player = ctx.player();
                Level level = player.level();
                if (level.isLoaded(msg.pos()) && !(Reach.sqr(player, msg.pos()) > 64.0)) {
                    if (level.getBlockEntity(msg.pos()) instanceof DeskBlockEntity be && be.bySlot(msg.slot()) != null) {
                        be.setLabel(be.bySlot(msg.slot()), msg.label());
                    }
                }
            });
        }
    }
}
