package dev.enginestransmission.compat.offroad;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A wheel mount with a wheel on both sides: this one is the wheel in front, FarWheel the one behind. One shaft, one steering and one suspension strength for both. */
public class DoubleMountBlockEntity extends WheelMountBlockEntity {
    private static final String FAR_TYRE = "FarStack";
    private final FarWheel far;
    /** Both are made in addBehaviours, which the parent's constructor calls: they must not be set here again. */
    private MountStrength strength;
    private ScrollValueBehaviour ownStrength;
    private double yaw;
    private boolean settled;

    public DoubleMountBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.far = new FarWheel(this);
    }

    FarWheel far() {
        return this.far;
    }

    /** The wheel on this side of the block. */
    WheelMountBlockEntity wheel(Direction side) {
        return side == this.getBlockState().getValue(WheelMountBlock.HORIZONTAL_FACING) ? this : this.far;
    }

    int strength() {
        return this.strength.getValue();
    }

    /** Which way both wheels are to turn, as it was found last. */
    double yaw() {
        return this.yaw;
    }

    /** How far this wheel is turned aside in the picture. */
    double yaw(float pt) {
        return this.getLerpedYaw(pt);
    }

    /** Takes the box that the usual mount sets its strength with: the wheel reads its number, but it is not for the player. */
    static ScrollValueBehaviour usualStrength(List<BlockEntityBehaviour> usual) {
        return (ScrollValueBehaviour)usual.getFirst();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        List<BlockEntityBehaviour> usual = new ArrayList<>();
        super.addBehaviours(usual);
        this.ownStrength = usualStrength(usual);
        this.strength = new MountStrength(this, this.ownStrength.getValue());
        behaviours.add(this.strength);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        this.far.setLevel(level);
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        this.far.setBlockState(FarWheel.turned(state));
        this.settled = false;
    }

    @Override
    public void tick() {
        super.tick();
        this.far.tick();
        if (!this.settled && this.level instanceof ServerLevel sl && this.getBlockState().getBlock() instanceof DoubleWiredMountBlock b) {
            this.settled = true;
            b.ensureNodesExist(sl, this.worldPosition, this.getBlockState());
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel vehicle, RigidBodyHandle handle, double timeStep) {
        this.ownStrength.value = this.strength();
        super.sable$physicsTick(vehicle, handle, timeStep);
        this.far.sable$physicsTick(vehicle, handle, timeStep);
    }

    @Override
    protected double computeYaw() {
        return this.yaw = super.computeYaw();
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        return super.getRequiredItems(state).union(this.far.getRequiredItems(state));
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put(FAR_TYRE, this.far.getHeldItem().saveOptional(registries));
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        this.far.load(ItemStack.parseOptional(registries, tag.getCompound(FAR_TYRE)));
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            // The lamps show the same sides of the block, and the far wheel sees them the other way round.
            this.far.lamps(this.clientSteeringSignalRight, this.clientSteeringSignalLeft);
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        this.far.clearContent();
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().minmax(this.far.createRenderBoundingBox());
    }
}
