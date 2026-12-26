package dev.enginestransmission.compat.offroad;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.data.OffroadLang;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The strength of the suspension, as on the usual mount, but in the middle of the top: it is for the wheels on both sides. */
final class MountStrength extends ScrollValueBehaviour {
    private static final int LEAST = 5;
    private static final int MOST = 180;

    MountStrength(SmartBlockEntity be, int usual) {
        super(OffroadLang.translate("scroll_option.suspension_strength").component(), be, new Slot());
        this.between(LEAST, MOST);
        this.value = usual;
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return new ValueSettingsBoard(
            this.label,
            MOST,
            20,
            ImmutableList.of(OffroadLang.translate("scroll_option.suspension_strength_label").component()),
            new ValueSettingsFormatter(ValueSettings::format)
        );
    }

    private static final class Slot extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return VecHelper.voxelSpace(8.0, 15.5, 8.0);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            float turn = AngleHelper.horizontalAngle(state.getValue(WheelMountBlock.HORIZONTAL_FACING)) + 180.0F;
            ((PoseTransformStack)TransformStack.of(ms).rotateYDegrees(turn)).rotateXDegrees(90.0F);
        }

        @Override
        public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
            return hit.distanceTo(this.getLocalOffset(level, pos, state)) < this.scale / 3.0F;
        }
    }
}
