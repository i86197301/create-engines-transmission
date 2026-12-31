package dev.enginestransmission.engine;

import dev.enginestransmission.lock.IgnitionSwitch;
import dev.enginestransmission.lock.LockItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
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
    private static final double LOCK_H = 4.6;
    private final EngineBlockEntity be;
    private boolean hasLock;
    public final IgnitionSwitch lock;
    private static final Map<EngineMounts.ShapeKey, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    @Nullable
    public static EngineMounts.Spot lock(EngineType t) {
        if (!t.big) {
            return null;
        } else if (t.industrial) {
            return new EngineMounts.Spot(-12.0, 24.0, 4.0, EngineMounts.Way.LEFT, 0.8F, 4.6);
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

    public boolean hasLock() {
        return this.hasLock;
    }

    public boolean start() {
        return this.hasLock && this.lock.start();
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

        EngineMounts.Spot l = m.hasLock ? lock(type) : null;
        boolean hasL = l != null && l.gx() == gx && l.gy() == gy;
        return !hasL ? base : SHAPES.computeIfAbsent(new EngineMounts.ShapeKey(base, type, facing), k -> Shapes.or(base, local(l, facing, gx, gy)));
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
        if (stack.getItem() instanceof LockItem && lock(type) != null && !this.hasLock) {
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
        if (this.hasLock && this.hit(lock(type), facing, player, at)) {
            if (!level.isClientSide) {
                this.lock.click(level, front, player, player.isShiftKeyDown());
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    public InteractionResult takeOff(Level level, @Nullable Player player, Direction facing, Vec3 at) {
        BlockPos front = this.be.getBlockPos();
        EngineType type = this.be.engineType();
        if (!this.hasLock || !this.hit(lock(type), facing, player, at)) {
            return InteractionResult.PASS;
        }

        ItemStack off = this.lock.item();

        if (!level.isClientSide) {
            this.hasLock = false;
            this.lock.install(false);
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
        if (this.hasLock) {
            out.add(this.lock.item());
        }

        return out;
    }

    void tick(Level level) {
        if (level.isClientSide) {
            this.lock.clientTick();
        } else if (this.hasLock) {
            this.lock.tick(level, this.be.getBlockPos());
        }
    }

    void write(CompoundTag tag, boolean clientPacket) {
        if (this.hasLock) {
            CompoundTag l = new CompoundTag();
            this.lock.write(l, clientPacket);
            tag.put("Lock", l);
        }
    }

    void read(CompoundTag tag, boolean clientPacket) {
        this.hasLock = tag.contains("Lock");
        this.lock.read(tag.getCompound("Lock"));
    }

    private record ShapeKey(VoxelShape base, EngineType type, Direction facing) {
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
