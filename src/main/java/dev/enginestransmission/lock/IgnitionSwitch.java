package dev.enginestransmission.lock;

import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.registry.ETItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class IgnitionSwitch {
    private static final int HOLD = 6;
    private final Runnable changed;
    private DeskBlockEntity.KeyPos key = DeskBlockEntity.KeyPos.OFF;
    private boolean keyOut;
    private long startUntil;
    private long lastStep = -100L;
    private long lastClick = -100L;
    private boolean justInserted;
    public float shown;
    public float prev;

    public IgnitionSwitch(Runnable changed) {
        this.changed = changed;
    }

    public DeskBlockEntity.KeyPos key() {
        return this.key;
    }

    public boolean keyOut() {
        return this.keyOut;
    }

    public boolean acc() {
        return this.key == DeskBlockEntity.KeyPos.ACC || this.key == DeskBlockEntity.KeyPos.ON;
    }

    public boolean ignition() {
        return this.key == DeskBlockEntity.KeyPos.ON || this.key == DeskBlockEntity.KeyPos.START;
    }

    public boolean start() {
        return this.key == DeskBlockEntity.KeyPos.START;
    }

    public void install(boolean withoutKey) {
        this.key = DeskBlockEntity.KeyPos.OFF;
        this.keyOut = withoutKey;
        this.changed.run();
    }

    public void set(Level level, BlockPos at, DeskBlockEntity.KeyPos k) {
        if (!this.keyOut || k == DeskBlockEntity.KeyPos.OFF) {
            if (k == DeskBlockEntity.KeyPos.START) {
                this.startUntil = level.getGameTime() + 6L;
            }

            if (k != this.key) {
                boolean up = k.ordinal() > this.key.ordinal();
                this.key = k;
                this.changed.run();
                sound(level, at, up, k == DeskBlockEntity.KeyPos.START ? 2.0F : 1.6F);
            }
        }
    }

    private static void sound(Level level, BlockPos at, boolean up, float pitch) {
        if (!level.isClientSide) {
            level.playSound((Player)null, at, up ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.35F, pitch);
        }
    }

    public void click(Level level, BlockPos at, Player player, boolean back) {
        long time = level.getGameTime();
        boolean fresh = time - this.lastClick > 5L;
        this.lastClick = time;
        if (!this.justInserted || fresh) {
            this.justInserted = false;
            if (this.keyOut) {
                if (fresh) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.lock.no_key"), true);
                }
            } else if (back) {
                if (this.key == DeskBlockEntity.KeyPos.OFF) {
                    if (fresh) {
                        this.takeOut(level, at, player);
                    }
                } else if (time - this.lastStep >= 8L) {
                    this.lastStep = time;
                    this.set(level, at, DeskBlockEntity.KeyPos.values()[Math.min(this.key.ordinal(), DeskBlockEntity.KeyPos.ON.ordinal()) - 1]);
                }
            } else {
                if (this.key != DeskBlockEntity.KeyPos.START && (this.key != DeskBlockEntity.KeyPos.ON || time - this.lastStep < 4L)) {
                    if (time - this.lastStep >= 8L) {
                        this.lastStep = time;
                        this.set(level, at, DeskBlockEntity.KeyPos.values()[this.key.ordinal() + 1]);
                    }
                } else {
                    this.lastStep = time;
                    this.set(level, at, DeskBlockEntity.KeyPos.START);
                }
            }
        }
    }

    public boolean takeOut(Level level, BlockPos at, Player player) {
        if (!this.keyOut && this.key == DeskBlockEntity.KeyPos.OFF) {
            this.keyOut = true;
            ItemStack stack = new ItemStack(ETItems.KEY.get());
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            } else {
                player.getInventory().placeItemBackInInventory(stack);
            }

            this.changed.run();
            sound(level, at, false, 1.9F);
            return true;
        } else {
            return false;
        }
    }

    public boolean insert(Level level, BlockPos at, ItemStack stack) {
        if (this.keyOut && stack.is(ETItems.KEY.get())) {
            if (!level.isClientSide) {
                long time = level.getGameTime();
                boolean fresh = time - this.lastClick > 5L;
                this.lastClick = time;
                if (!fresh) {
                    return true;
                }

                this.justInserted = true;
                stack.shrink(1);
                this.keyOut = false;
                this.key = DeskBlockEntity.KeyPos.OFF;
                this.changed.run();
                sound(level, at, true, 1.9F);
            }

            return true;
        } else {
            return false;
        }
    }

    public void tick(Level level, BlockPos at) {
        if (this.key == DeskBlockEntity.KeyPos.START && level.getGameTime() > this.startUntil) {
            this.set(level, at, DeskBlockEntity.KeyPos.ON);
        }
    }

    public void clientTick() {
        this.prev = this.shown;
        this.shown += (this.key.angle - this.shown) * 0.5F;
    }

    public ItemStack item() {
        return LockItem.stack(this.keyOut);
    }

    public Component describe() {
        return this.keyOut
            ? Component.translatable("create_engines_transmission.lock.no_key")
            : Component.translatable("create_engines_transmission.desk.goggles.key", this.key.label());
    }

    public void write(CompoundTag tag, boolean clientPacket) {
        tag.putInt("Key", this.key == DeskBlockEntity.KeyPos.START && !clientPacket ? DeskBlockEntity.KeyPos.ON.ordinal() : this.key.ordinal());
        tag.putBoolean("KeyOut", this.keyOut);
    }

    public void read(CompoundTag tag) {
        this.key = DeskBlockEntity.KeyPos.values()[Math.max(0, Math.min(3, tag.getInt("Key")))];
        this.keyOut = tag.getBoolean("KeyOut");
        if (this.keyOut) {
            this.key = DeskBlockEntity.KeyPos.OFF;
        }
    }
}
