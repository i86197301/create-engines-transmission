package dev.enginestransmission.desk;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.enginestransmission.registry.ETItems;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class Reverser {
    static final double PLATE = 0.5;
    private final SmartBlockEntity on;
    private final BooleanSupplier driving;
    private int way;
    private boolean keyOut;
    private long lastClick = -100L;
    public float shown;
    public float prev;

    /** On a desk or on a seat; driving: whether motors run by it at the moment. */
    public Reverser(SmartBlockEntity on, BooleanSupplier driving) {
        this.on = on;
        this.driving = driving;
    }

    /** The block it stands on. */
    public BlockPos pos() {
        return this.on.getBlockPos();
    }

    public int way() {
        return this.keyOut ? 0 : this.way;
    }

    public boolean keyOut() {
        return this.keyOut;
    }

    public void install(boolean withoutKey) {
        this.way = 0;
        this.keyOut = withoutKey;
        this.on.setChanged();
    }

    private boolean fresh(Level level) {
        long time = level.getGameTime();
        boolean fresh = time - this.lastClick > 5L;
        this.lastClick = time;
        return fresh;
    }

    public void click(Level level, BlockPos at, Player player, int step, boolean sneaking) {
        if (this.fresh(level)) {
            if (this.keyOut) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.desk.reverser.no_key"), true);
            } else if (sneaking && this.way == 0) {
                this.takeOut(level, at, player);
            } else {
                this.set(level, at, player, sneaking ? 0 : Math.clamp(this.way + step, -1, 1));
            }
        }
    }

    public void set(Level level, BlockPos at, Player player, int to) {
        if (!this.keyOut && to != this.way && to >= -1 && to <= 1) {
            if (this.driving.getAsBoolean()) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.desk.reverser.driving"), true);
            } else {
                this.way = to;
                level.playSound((Player)null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4F, to == 0 ? 1.2F : 1.5F);
                player.displayClientMessage(Component.translatable("create_engines_transmission.desk.reverser.is", this.describe()), true);
                this.changed();
            }
        }
    }

    public void takeOut(Level level, BlockPos at, Player player) {
        if (!this.keyOut && this.way == 0) {
            this.keyOut = true;
            ItemStack stack = new ItemStack(ETItems.REVERSER_KEY.get());
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            } else {
                player.getInventory().placeItemBackInInventory(stack);
            }

            level.playSound((Player)null, at, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.35F, 1.9F);
            this.changed();
        }
    }

    public boolean insert(Level level, BlockPos at, ItemStack stack) {
        if (!this.keyOut || !stack.is(ETItems.REVERSER_KEY.get())) {
            return false;
        } else if (!level.isClientSide && this.fresh(level)) {
            stack.shrink(1);
            this.keyOut = false;
            this.way = 0;
            level.playSound((Player)null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.35F, 1.9F);
            this.changed();
            return true;
        } else {
            return true;
        }
    }

    private void changed() {
        this.on.setChanged();
        this.on.sendData();
    }

    public void clientTick() {
        this.prev = this.shown;
        this.shown += (this.way - this.shown) * 0.5F;
    }

    public ItemStack item() {
        return ReverserItem.stack(this.keyOut);
    }

    public Component describe() {
        return Component.translatable(
            "create_engines_transmission.desk.reverser." + (this.keyOut ? "key_out" : (this.way > 0 ? "forward" : (this.way < 0 ? "back" : "zero")))
        );
    }

    public void write(CompoundTag tag) {
        tag.putByte("Reverser", (byte)this.way);
        tag.putBoolean("ReverserKeyOut", this.keyOut);
    }

    public void read(CompoundTag tag) {
        this.way = Math.clamp(tag.getByte("Reverser"), -1, 1);
        this.keyOut = tag.getBoolean("ReverserKeyOut");
    }
}
