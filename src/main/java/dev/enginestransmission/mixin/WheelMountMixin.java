package dev.enginestransmission.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.enginestransmission.compat.SteeredWheel;
import dev.enginestransmission.compat.WheelControls;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity", remap = false)
public abstract class WheelMountMixin implements SteeredWheel {
    @Unique
    private final WheelControls engines_transmission$controls = new WheelControls();

    @Override
    public WheelControls engines_transmission$controls() {
        return this.engines_transmission$controls;
    }

    @Inject(method = "computeYaw", at = @At("HEAD"), cancellable = true)
    private void engines_transmission$yaw(CallbackInfoReturnable<Double> cir) {
        Level level = ((BlockEntity)(Object)this).getLevel();
        Double yaw = level == null ? null : this.engines_transmission$controls.yaw(level.getGameTime());
        if (yaw != null) {
            cir.setReturnValue(yaw);
        }
    }

    @ModifyExpressionValue(
        method = {"sable$physicsTick", "tick"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I")
    )
    private int engines_transmission$brake(int signal) {
        Level level = ((BlockEntity)(Object)this).getLevel();
        // Not the field: the second wheel of a double mount takes the orders of the first.
        return level == null ? signal : this.engines_transmission$controls().brake(level.getGameTime(), signal);
    }
}
