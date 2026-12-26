package dev.enginestransmission.engine;

import dev.enginestransmission.lock.IgnitionSwitch;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class EngineMounts {
    private static final int HOLD = 6;
    private static final double BUTTON_H = 2.4;
    private static final double LOCK_H = 4.6;
    private final EngineBlockEntity be;
    private boolean button;
    private boolean pressed;
    private boolean hasLock;
    private long pressedUntil;
    public final IgnitionSwitch lock;
    public float shownPress;
    public float prevPress;
    private static final Map<EngineMounts.ShapeKey, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public static EngineMounts.Spot button(EngineType t) {
        if (t.big) {
            return t.layout == 'B'
                ? new EngineMounts.Spot(13.0, 12.0, 2.0, EngineMounts.Way.RIGHT, 1.0F, 2.4)
                : new EngineMounts.Spot(2.0, 16.5, 2.0, EngineMounts.Way.UP, 1.0F, 2.4);
        }

        return switch (t.layout) {
            case 'B' -> new EngineMounts.Spot(0.0, 11.0, 13.5, EngineMounts.Way.LEFT, 0.75F, 2.4);
            case 'I' -> new EngineMounts.Spot(-0.5, 5.0, 12.5, EngineMounts.Way.LEFT, 0.75F, 2.4);
            default -> new EngineMounts.Spot(-1.5, 5.0, 12.5, EngineMounts.Way.LEFT, 0.75F, 2.4);
        };
    }

    @Nullable
    public static EngineMounts.Spot lock(EngineType t) {
        if (!t.big) {
            return null;
        } else {
            return t.layout == 'B'
                ? new EngineMounts.Spot(3.0, 12.0, 2.0, EngineMounts.Way.LEFT, 1.0F, 4.6)
                : new EngineMounts.Spot(-2.0, 14.25, 2.0, EngineMounts.Way.LEFT, 1.0F, 4.6);
        }
    }

    EngineMounts(EngineBlockEntity be) {
        this.be = be;
        this.lock = new IgnitionSwitch(this::changed);
    }

    private void changed() {
        this.be.setChanged();
        this.be.sendData();
    }

    public boolean hasButton() {
        return this.button;
    }

    public boolean hasLock() {
        return this.hasLock;
    }

    public boolean start() {
        return this.button && this.pressed || this.hasLock && this.lock.start();
    }

    public boolean ignition() {
        return this.hasLock && this.lock.ignition();
    }

    @Nullable
    public static EngineMounts at(BlockGetter level, BlockPos front) {
        return level.getBlockEntity(front) instanceof EngineBlockEntity e ? e.mounts : null;
    }

    static VoxelShape with(VoxelShape base, BlockGetter level, BlockPos front, EngineType type, Direction facing, int gx, int gy) {
        EngineMounts m = at(level, front);
        if (m == null) {
            return base;
        }

        EngineMounts.Spot b = m.button ? button(type) : null;
        EngineMounts.Spot l = m.hasLock ? lock(type) : null;
        boolean hasB = b != null && b.gx() == gx && b.gy() == gy;
        boolean hasL = l != null && l.gx() == gx && l.gy() == gy;
        return !hasB && !hasL ? base : SHAPES.computeIfAbsent(new EngineMounts.ShapeKey(base, type, facing, hasB, hasL), k -> {
            VoxelShape s = base;
            if (hasB) {
                s = Shapes.or(s, local(b, facing, gx, gy));
            }

            if (hasL) {
                s = Shapes.or(s, local(l, facing, gx, gy));
            }

            return s;
        });
    }

    private static VoxelShape local(EngineMounts.Spot s, Direction facing, int gx, int gy) {
        double[] b = s.box();
        int dx = (gx - 1) * 16;
        int dy = gy * 16;
        return EngineBlock.rotatedBox(new float[]{(float)b[0] - dx, (float)b[1] - dy, (float)b[2], (float)b[3] - dx, (float)b[4] - dy, (float)b[5]}, facing);
    }

    private boolean hit(@Nullable EngineMounts.Spot s, Direction facing, @Nullable Player player, Vec3 at) {
        if (s == null) {
            return false;
        }

        double[] b = s.box();
        AABB box = new AABB(b[0], b[1], b[2], b[3], b[4], b[5]).inflate(0.3);
        Vec3 to = this.toEngine(at, facing);
        if (box.contains(to)) {
            return true;
        }

        if (player == null) {
            return false;
        }

        Vec3 eye = this.toEngine(player.getEyePosition(), facing);
        Vec3 dir = to.subtract(eye).normalize();

        double into = switch (s.way) {
            case UP -> -dir.y;
            case LEFT -> dir.x;
            case RIGHT -> -dir.x;
        };
        return into > 0.05 && box.clip(eye, to.add(dir.scale(this.be.engineType().big ? 0.3 : 16.0))).isPresent();
    }

    private Vec3 toEngine(Vec3 at, Direction facing) {
        BlockPos front = this.be.getBlockPos();
        double x = (at.x - front.getX()) * 16.0;
        double y = (at.y - front.getY()) * 16.0;
        double z = (at.z - front.getZ()) * 16.0;

        for (int i = (facing.get2DDataValue() + 2) % 4; i > 0; i--) {
            double nz = 16.0 - x;
            x = z;
            z = nz;
        }

        return new Vec3(x, y, z);
    }

    public boolean useItem(ItemStack stack, Level level, Player player) {
        BlockPos pos = this.be.getBlockPos();
        EngineType type = this.be.engineType();
        if (stack.is(ETItems.START_BUTTON.get())) {
            if (this.button) {
                if (level.isClientSide) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.engine.has_button"), true);
                }
            } else if (!level.isClientSide) {
                this.button = true;
                this.putOn(stack, level, player);
            }

            return true;
        } else if (stack.getItem() instanceof LockItem && lock(type) != null && !this.hasLock) {
            if (!level.isClientSide) {
                this.hasLock = true;
                this.lock.install(LockItem.keyOut(stack));
                this.putOn(stack, level, player);
            }

            return true;
        } else {
            return this.hasLock && this.lock.insert(level, pos, stack);
        }
    }

    private void putOn(ItemStack stack, Level level, Player player) {
        if (!player.isCreative()) {
            stack.shrink(1);
        }

        level.playSound((Player)null, this.be.getBlockPos(), SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
        this.changed();
    }

    public InteractionResult click(Level level, Player player, Direction facing, Vec3 at) {
        BlockPos front = this.be.getBlockPos();
        EngineType type = this.be.engineType();
        if (this.button && this.hit(button(type), facing, player, at)) {
            if (!level.isClientSide) {
                this.press(level, player);
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        } else if (this.hasLock && this.hit(lock(type), facing, player, at)) {
            if (!level.isClientSide) {
                this.lock.click(level, front, player, player.isShiftKeyDown());
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    private void press(Level level, Player player) {
        this.pressedUntil = level.getGameTime() + 6L;
        if (!this.pressed) {
            this.pressed = true;
            this.changed();
            level.playSound((Player)null, this.be.getBlockPos(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 0.9F);
            EngineBlockEntity c = this.be.controller();
            if (c != null && !c.isRunning()) {
                String why = c.starterVolts() <= -18.0
                    ? "reversed"
                    : (c.starterVolts() < 18.0 ? "no_power" : (!c.ignitionOn() ? (this.hasLock ? "ignition_off_lock" : "ignition_off") : null));
                if (why != null) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.engine.button." + why), true);
                }
            }
        }
    }

    public InteractionResult takeOff(Level level, @Nullable Player player, Direction facing, Vec3 at) {
        BlockPos front = this.be.getBlockPos();
        EngineType type = this.be.engineType();
        ItemStack off;
        if (this.button && this.hit(button(type), facing, player, at)) {
            off = new ItemStack(ETItems.START_BUTTON.get());
        } else {
            if (!this.hasLock || !this.hit(lock(type), facing, player, at)) {
                return InteractionResult.PASS;
            }

            off = this.lock.item();
        }

        if (!level.isClientSide) {
            if (off.is(ETItems.START_BUTTON.get())) {
                this.button = false;
                this.pressed = false;
            } else {
                this.hasLock = false;
                this.lock.install(false);
            }

            this.changed();
            if (player == null) {
                Block.popResource(level, front, off);
            } else if (!player.isCreative()) {
                player.getInventory().placeItemBackInInventory(off);
            }

            EngineBlock.IWrenchableSounds.play(level, front);
        }

        return InteractionResult.SUCCESS;
    }

    public List<ItemStack> drops() {
        List<ItemStack> out = new ArrayList<>();
        if (this.button) {
            out.add(new ItemStack(ETItems.START_BUTTON.get()));
        }

        if (this.hasLock) {
            out.add(this.lock.item());
        }

        return out;
    }

    void tick(Level level) {
        if (level.isClientSide) {
            this.prevPress = this.shownPress;
            this.shownPress += ((this.pressed ? 1 : 0) - this.shownPress) * 0.6F;
            this.lock.clientTick();
        } else {
            if (this.pressed && level.getGameTime() > this.pressedUntil) {
                this.pressed = false;
                this.changed();
                level.playSound((Player)null, this.be.getBlockPos(), SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.4F, 0.8F);
            }

            if (this.hasLock) {
                this.lock.tick(level, this.be.getBlockPos());
            }
        }
    }

    void write(CompoundTag tag, boolean clientPacket) {
        if (this.button) {
            tag.putBoolean("StartButton", true);
        }

        if (this.hasLock) {
            CompoundTag l = new CompoundTag();
            this.lock.write(l, clientPacket);
            tag.put("Lock", l);
        }

        if (clientPacket && this.pressed) {
            tag.putBoolean("Pressed", true);
        }
    }

    void read(CompoundTag tag, boolean clientPacket) {
        this.button = tag.getBoolean("StartButton");
        this.hasLock = tag.contains("Lock");
        this.lock.read(tag.getCompound("Lock"));
        if (clientPacket) {
            this.pressed = tag.getBoolean("Pressed");
        }
    }

    private record ShapeKey(VoxelShape base, EngineType type, Direction facing, boolean button, boolean lock) {
    }

    public record Spot(double x, double y, double z, EngineMounts.Way way, float scale, double height) {
        double[] box() {
            double r = 1.8 * this.scale;
            double h = this.height * this.scale;

            return switch (this.way) {
                case UP -> new double[]{this.x - r, this.y, this.z - r, this.x + r, this.y + h, this.z + r};
                case LEFT -> new double[]{this.x - h, this.y - r, this.z - r, this.x, this.y + r, this.z + r};
                case RIGHT -> new double[]{this.x, this.y - r, this.z - r, this.x + h, this.y + r, this.z + r};
            };
        }

        int gx() {
            return (int)Math.floor((this.x - 0.01 * (this.way == EngineMounts.Way.LEFT ? 1 : 0)) / 16.0) + 1;
        }

        int gy() {
            return (int)Math.floor(this.y / 16.0);
        }
    }

    public enum Way {
        UP,
        LEFT,
        RIGHT;
    }
}
