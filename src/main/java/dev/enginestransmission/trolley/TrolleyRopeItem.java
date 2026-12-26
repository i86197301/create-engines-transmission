package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETComponents;
import dev.enginestransmission.registry.ETItems;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class TrolleyRopeItem extends Item {
    public static final TagKey<Block> ANCHORS = TagKey.create(Registries.BLOCK, EnginesTransmission.rl("trolley_rope_anchors"));

    public TrolleyRopeItem(Properties properties) {
        super(properties);
    }

    public static int contactAt(Level level, BlockPos pos, Vec3 hit) {
        BlockState s = level.getBlockState(pos);
        if (s.is(ANCHORS) && s.getBlock() instanceof ElectricalDeviceBlock<?> db) {
            int var12 = -1;
            double least = Double.MAX_VALUE;

            for (Entry<Integer, Vec3> e : db.getNodePositions(level, pos, s).entrySet()) {
                double d = e.getValue().add(pos.getX(), pos.getY(), pos.getZ()).distanceToSqr(hit);
                if (d < least) {
                    least = d;
                    var12 = e.getKey();
                }
            }

            return var12;
        } else {
            return -1;
        }
    }

    public static TrolleyRopeItem.Start ropeAt(Level level, BlockPos pos, int node) {
        if (node >= 0) {
            for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(level)) {
                int p = be.ropeAt(pos, node);
                if (p >= 0) {
                    return new TrolleyRopeItem.Start(be.getBlockPos(), p);
                }
            }
        }

        return null;
    }

    private static void say(Player player, String key, Object... args) {
        if (player != null) {
            player.displayClientMessage(Component.translatable("create_engines_transmission.trolley.rope." + key, args), true);
        }
    }

    public static void start(Level level, ItemStack stack, Player player, TrolleyBaseBlockEntity be, int pole) {
        if (!level.isClientSide) {
            if (be.poles[pole].rope != null) {
                say(player, "has_rope");
            } else {
                stack.set(ETComponents.ROPE_START.get(), new TrolleyRopeItem.Start(be.getBlockPos(), pole));
                say(player, "started", be.poleName(pole));
            }
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        if (level.getBlockEntity(pos) instanceof TrolleyBaseBlockEntity be) {
            start(level, stack, player, be, TrolleyBaseBlock.poleAt(be.getBlockState(), pos, ctx.getClickLocation()));
            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            int node = contactAt(level, pos, ctx.getClickLocation());
            if (node < 0) {
                return InteractionResult.PASS;
            }

            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }

            TrolleyRopeItem.Start from = stack.get(ETComponents.ROPE_START.get());
            if (from != null && level.isLoaded(from.base) && level.getBlockEntity(from.base) instanceof TrolleyBaseBlockEntity be) {
                String problem = be.ropeProblem(from.pole, pos, node);
                if (problem != null) {
                    say(player, problem);
                    return InteractionResult.SUCCESS;
                }

                be.attachRope(from.pole, pos, node);
                level.playSound((Player)null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
                say(player, "tied", be.poleName(from.pole));
                stack.remove(ETComponents.ROPE_START.get());
                if (player == null || !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                return InteractionResult.SUCCESS;
            } else {
                stack.remove(ETComponents.ROPE_START.get());
                if (!untie(level, pos, node, player)) {
                    say(player, "pole_first");
                }

                return InteractionResult.SUCCESS;
            }
        }
    }

    public static boolean untie(Level level, BlockPos pos, int node, Player player) {
        TrolleyRopeItem.Start on = ropeAt(level, pos, node);
        if (on != null && !level.isClientSide && level.getBlockEntity(on.base) instanceof TrolleyBaseBlockEntity be) {
            be.removeRope(on.pole);
            level.playSound((Player)null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (player == null) {
                Block.popResource(level, pos, new ItemStack(ETItems.TROLLEY_ROPE.get()));
            } else if (!player.getAbilities().instabuild) {
                player.getInventory().placeItemBackInInventory(new ItemStack(ETItems.TROLLEY_ROPE.get()));
            }

            say(player, "untied", be.poleName(on.pole));
            return true;
        } else {
            return false;
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(ETComponents.ROPE_START.get())) {
            stack.remove(ETComponents.ROPE_START.get());
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        } else {
            return InteractionResultHolder.pass(stack);
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ETComponents.ROPE_START.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) {
            tooltip.add(Component.translatable("create_engines_transmission.trolley.rope.tooltip" + i).withStyle(ChatFormatting.GRAY));
        }
    }

    public record Start(BlockPos base, int pole) {
        public static final Codec<TrolleyRopeItem.Start> CODEC = RecordCodecBuilder.create(
            i -> i.group(
                    BlockPos.CODEC.fieldOf("base").forGetter(TrolleyRopeItem.Start::base), Codec.INT.fieldOf("pole").forGetter(TrolleyRopeItem.Start::pole)
                )
                .apply(i, TrolleyRopeItem.Start::new)
        );
        public static final StreamCodec<ByteBuf, TrolleyRopeItem.Start> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TrolleyRopeItem.Start::base, ByteBufCodecs.VAR_INT, TrolleyRopeItem.Start::pole, TrolleyRopeItem.Start::new
        );
    }
}
