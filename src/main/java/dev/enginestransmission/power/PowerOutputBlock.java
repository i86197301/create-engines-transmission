package dev.enginestransmission.power;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.registry.ETDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A block with a plus and a minus that gives current. An empty hand sets the voltage. */
public abstract class PowerOutputBlock<T extends BlockEntity> extends StudBlock<T, PowerSourceDevice> {
    protected PowerOutputBlock(Properties props) {
        super(props);
    }

    protected abstract PowerOutput output(BlockEntity be);

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        PowerOutput out = this.output(level.getBlockEntity(pos));
        if (out == null) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            out.volts = GeneratorMath.nextVolts(out.volts, player.isShiftKeyDown());
            level.getBlockEntity(pos).setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            player.displayClientMessage(Component.translatable("create_engines_transmission.generator.volts", out.volts), true);
            level.playSound((Player)null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.2F);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public SimulatedDeviceType<PowerSourceDevice> getDevice() {
        return ETDevices.POWER_SOURCE.get();
    }
}
