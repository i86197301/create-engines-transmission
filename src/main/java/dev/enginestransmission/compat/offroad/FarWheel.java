package dev.enginestransmission.compat.offroad;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.enginestransmission.compat.SteeredWheel;
import dev.enginestransmission.compat.WheelControls;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountInventory;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The second wheel of a double mount: a usual mount at the same place that looks the other way. The world knows nothing of it, the double mount
 * keeps it, ticks it and saves its tyre. Speed, steering, brakes and strength it takes from there.
 */
final class FarWheel extends WheelMountBlockEntity implements SteeredWheel {
    private final DoubleMountBlockEntity mount;
    /** Made in addBehaviours, which the parent's constructor calls: it must not be set here again. */
    private ScrollValueBehaviour strength;

    FarWheel(DoubleMountBlockEntity mount) {
        super(mount.getType(), mount.getBlockPos(), turned(mount.getBlockState()));
        this.mount = mount;
    }

    static BlockState turned(BlockState state) {
        return state.setValue(WheelMountBlock.HORIZONTAL_FACING, state.getValue(WheelMountBlock.HORIZONTAL_FACING).getOpposite());
    }

    /** Puts a saved tyre on, without telling the world. */
    void load(ItemStack tyre) {
        WheelMountInventory inventory = (WheelMountInventory)this.getInventory();
        inventory.suppressUpdate = true;
        inventory.slot.setStack(tyre);
        inventory.suppressUpdate = false;
        this.onStackChanged();
    }

    double yaw(float pt) {
        return this.getLerpedYaw(pt);
    }

    void lamps(int left, int right) {
        this.clientSteeringSignalLeft = left;
        this.clientSteeringSignalRight = right;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        List<BlockEntityBehaviour> usual = new ArrayList<>();
        super.addBehaviours(usual);
        this.strength = DoubleMountBlockEntity.usualStrength(usual);
    }

    @Override
    public WheelControls engines_transmission$controls() {
        return ((SteeredWheel)this.mount).engines_transmission$controls();
    }

    @Override
    public void sable$physicsTick(ServerSubLevel vehicle, RigidBodyHandle handle, double timeStep) {
        this.strength.value = this.mount.strength();
        super.sable$physicsTick(vehicle, handle, timeStep);
    }

    @Override
    public float getSpeed() {
        return this.mount.getSpeed();
    }

    @Override
    protected double computeYaw() {
        return this.mount.yaw();
    }

    @Override
    public boolean isRemoved() {
        return this.mount.isRemoved();
    }

    @Override
    public void setChanged() {
        this.mount.setChanged();
    }

    @Override
    public void sendData() {
        this.mount.sendData();
    }

    /** The shaft is the mount's. */
    @Override
    public void attachKinetics() {
        this.updateSpeed = false;
    }

    @Override
    public void detachKinetics() {
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void tickAudio() {
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox();
    }
}
