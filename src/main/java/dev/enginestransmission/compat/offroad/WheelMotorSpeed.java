package dev.enginestransmission.compat.offroad;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The speed of a wheel's motor at the full voltage. It stands next to the strength of the suspension, so it needs a name of its own everywhere. */
final class WheelMotorSpeed extends ScrollValueBehaviour {
    static final BehaviourType<WheelMotorSpeed> TYPE = new BehaviourType<>("wheel_motor_speed");
    private static final String TAG = "MotorRpm";
    private static final int MOST = 256;
    private static final int USUAL = 128;

    WheelMotorSpeed(SmartBlockEntity be, boolean wheelsOnBothSides) {
        super(Component.translatable("create_engines_transmission.motor_mount.speed"), be, wheelsOnBothSides ? new DoubleSlot() : new Slot());
        this.between(1, MOST);
        this.value = USUAL;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public int netId() {
        return 1;
    }

    @Override
    public String getClipboardKey() {
        return "Wheel Motor Speed";
    }

    @Override
    public void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        tag.putInt(TAG, this.value);
    }

    @Override
    public void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        this.value = tag.contains(TAG) ? Math.clamp(tag.getInt(TAG), 1, MOST) : USUAL;
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return new ValueSettingsBoard(
            this.label,
            MOST,
            32,
            ImmutableList.of(Component.translatable("create_engines_transmission.motor_mount.rpm")),
            new ValueSettingsFormatter(s -> new ValueSettings(0, Math.max(1, s.value())).format())
        );
    }

    /** At the back and on both sides; on top, on the wheel's side of the suspension's own box. */
    private static class Slot extends ValueBoxTransform.Sided {
        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8.0, 7.0, 15.5);
        }

        private static float turn(BlockState state) {
            return AngleHelper.horizontalAngle(state.getValue(WheelMountBlock.HORIZONTAL_FACING)) + 180.0F;
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            if (this.getSide() == Direction.UP) {
                return VecHelper.rotateCentered(VecHelper.voxelSpace(8.0, 15.5, 4.5), turn(state), Direction.Axis.Y);
            }

            Vec3 at = super.getLocalOffset(level, pos, state);
            return this.isLid(state, this.getSide())
                ? at.add(Vec3.atLowerCornerOf(this.getSide().getNormal()).scale(0.0625))
                : at;
        }

        /** Whether the lid of the motor stands out of this side: out of the back. */
        protected boolean isLid(BlockState state, Direction side) {
            return side == state.getValue(WheelMountBlock.HORIZONTAL_FACING).getOpposite();
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            if (this.getSide() == Direction.UP) {
                ((PoseTransformStack)TransformStack.of(ms).rotateYDegrees(turn(state))).rotateXDegrees(90.0F);
            } else {
                super.rotate(level, pos, state, ms);
            }
        }

        /** Less than usual, so that it does not cover the suspension's box. */
        @Override
        public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
            return this.isSideActive(state, this.getSide()) && hit.distanceTo(this.getLocalOffset(level, pos, state)) < this.scale / 3.0F;
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction side) {
            return side != Direction.DOWN && side != state.getValue(WheelMountBlock.HORIZONTAL_FACING);
        }
    }

    /** On the lids: with wheels on both sides they are on the two other ones. On top there is only the suspension's box. */
    private static final class DoubleSlot extends Slot {
        @Override
        protected boolean isLid(BlockState state, Direction side) {
            return side.getAxis() == state.getValue(WheelMountBlock.HORIZONTAL_FACING).getClockWise().getAxis();
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction side) {
            return this.isLid(state, side);
        }
    }
}
