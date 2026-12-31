package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.enginestransmission.compat.LineBrushes;
import dev.enginestransmission.power.Brushes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The brushes also take the current off a rotor that is built with this mod. */
@Mixin(value = AlternatorBrushesBlockEntity.class, remap = false)
public abstract class AlternatorBrushesMixin extends KineticBlockEntity implements LineBrushes {
    @Shadow
    float voltage;
    @Unique
    private final Brushes engines_transmission$line = new Brushes();

    protected AlternatorBrushesMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public Brushes engines_transmission$brushes() {
        return this.engines_transmission$line;
    }

    /** Only for the eye: the line is no part of a network of Create. */
    @Override
    public float getSpeed() {
        float drawn = this.level != null && this.level.isClientSide ? this.engines_transmission$line.drawn() : 0.0F;
        return drawn != 0.0F ? drawn : super.getSpeed();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void engines_transmission$tick(CallbackInfo ci) {
        this.engines_transmission$line.tick((AlternatorBrushesBlockEntity)(Object)this);
    }

    @Inject(method = "addToGoggleTooltip", at = @At("HEAD"), cancellable = true)
    private void engines_transmission$tooltip(List<Component> tooltip, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        if (this.engines_transmission$line.tooltip(tooltip, this.voltage)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void engines_transmission$write(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            this.engines_transmission$line.write(tag);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void engines_transmission$read(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            this.engines_transmission$line.read(tag);
        }
    }
}
