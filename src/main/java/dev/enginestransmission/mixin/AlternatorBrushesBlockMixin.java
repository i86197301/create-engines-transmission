package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesBlock;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.enginestransmission.power.Brushes;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Next to the mod's own shaft line the brushes are put on along it. */
@Mixin(value = AlternatorBrushesBlock.class, remap = false)
public abstract class AlternatorBrushesBlockMixin {
    @ModifyReturnValue(method = "getStateForPlacement", at = @At("RETURN"))
    private BlockState engines_transmission$placed(BlockState state, BlockPlaceContext ctx) {
        return Brushes.placed(state, ctx);
    }
}
