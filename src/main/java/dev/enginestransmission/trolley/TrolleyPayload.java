package dev.enginestransmission.trolley;

import com.simibubi.create.AllItems;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.util.Reach;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TrolleyPayload(BlockPos base, int pole, int action, int value, BlockPos at) implements CustomPacketPayload {
    public static final int CLICK = 0;
    public static final int TAKE = 1;
    public static final int TIE = 2;
    public static final int REEL = 3;
    /** Turns the fitting at this place by so many degrees. */
    public static final int TURN = 4;
    /** How far from a pole the player wants the supports of the line. */
    public static final int OUT = 5;
    /** Degrees at once with Shift held as well. */
    public static final int FAST_TURN = 15;
    public static final Type<TrolleyPayload> TYPE = new Type<>(EnginesTransmission.rl("trolley"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrolleyPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC,
        TrolleyPayload::base,
        ByteBufCodecs.VAR_INT,
        TrolleyPayload::pole,
        ByteBufCodecs.VAR_INT,
        TrolleyPayload::action,
        ByteBufCodecs.VAR_INT,
        TrolleyPayload::value,
        BlockPos.STREAM_CODEC,
        TrolleyPayload::at,
        TrolleyPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToServer(TYPE, STREAM_CODEC, TrolleyPayload::handle);
    }

    private static void handle(TrolleyPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> msg.act(ctx.player()));
    }

    public void act(Player player) {
        Level level = player.level();
        if (this.action == OUT) {
            SupportItem.set(player, this.value);
            return;
        }

        if (this.action == TURN) {
            if (player.mayBuild() && AllItems.WRENCH.isIn(player.getMainHandItem()) && level.isLoaded(this.base) && Reach.sqr(player, this.base) < 64.0) {
                FittingBlock.turn(level, this.base, player, Math.clamp(this.value, -FAST_TURN, FAST_TURN));
            }

            return;
        }

        if (this.pole >= 0 && this.pole <= 1 && level.isLoaded(this.base) && level.getBlockEntity(this.base) instanceof TrolleyBaseBlockEntity be) {
            TrolleyPole var8 = be.poles[this.pole];
            switch (this.action) {
                case 0:
                    double r = var8.length(TrolleyLimits.get()) + 7.0;
                    if (Reach.sqr(player, this.base) > r * r) {
                        return;
                    }

                    ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
                    if (stack.is(ETItems.TROLLEY_ROPE.get())) {
                        TrolleyRopeItem.start(level, stack, player, be, this.pole);
                    } else if (stack.getItem() instanceof PoleSectionItem) {
                        PoleSectionItem.put(be, this.pole, player, stack);
                    } else if (stack.is(ETItems.GRAPHITE_INSERT.get())) {
                        GraphiteInsertItem.put(be, this.pole, player, stack);
                    } else if (AllItems.WRENCH.isIn(stack)) {
                        if (player.isShiftKeyDown()) {
                            PoleSectionItem.take(be, this.pole, player);
                        } else {
                            TrolleyBaseBlock.swap(be, player);
                        }
                    }
                    break;
                case 1:
                    if (var8.rope == null || Reach.sqr(player, be.ropeBlock(var8.rope)) > 64.0) {
                        return;
                    }

                    if (be.take(this.pole, player)) {
                        sound(be.ropeBlock(var8.rope), level, true);
                    } else if (var8.rope.inHand()) {
                        player.displayClientMessage(Component.translatable("create_engines_transmission.trolley.rope.other_hand"), true);
                    }
                    break;
                case 2:
                    if (var8.rope == null || var8.rope.holder != player || Reach.sqr(player, this.at) > 64.0) {
                        return;
                    }

                    String problem = be.tieTo(this.pole, this.at, this.value);
                    if (problem == null) {
                        sound(this.at, level, false);
                    }

                    player.displayClientMessage(
                        problem == null
                            ? Component.translatable("create_engines_transmission.trolley.rope.tied", be.poleName(this.pole))
                            : Component.translatable("create_engines_transmission.trolley.rope." + problem),
                        true
                    );
                    break;
                case 3:
                    if (var8.rope != null && var8.rope.holder == player) {
                        be.reel(this.pole, Math.clamp(this.value, -200, 200) / 100.0);
                    }
            }
        }
    }

    private static void sound(BlockPos at, Level level, boolean off) {
        level.playSound((Player)null, at, off ? SoundEvents.LEASH_KNOT_BREAK : SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
