package dev.enginestransmission.compat.offroad;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.enginestransmission.compat.SteeringHub;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Which way a steered mount was told to turn, see SteeringHub. An empty hand on its body changes it. */
final class HubTurning {
    private static final String TAG = "Turning";
    private static final String LANG = "create_engines_transmission.steered_mount.turning.";
    private final SmartBlockEntity mount;
    private int value = SteeringHub.BY_PLACE;

    HubTurning(SmartBlockEntity mount) {
        this.mount = mount;
    }

    int value() {
        return this.value;
    }

    private void next() {
        this.value = this.value == SteeringHub.BY_PLACE ? SteeringHub.WITH_WHEEL : (this.value == SteeringHub.WITH_WHEEL ? SteeringHub.OPPOSITE : SteeringHub.BY_PLACE);
        this.mount.setChanged();
        this.mount.sendData();
    }

    private Component describe() {
        return Component.translatable(LANG + (this.value == SteeringHub.BY_PLACE ? "auto" : (this.value == SteeringHub.WITH_WHEEL ? "with" : "opposite")));
    }

    void describe(List<Component> tooltip) {
        tooltip.add(Component.literal("    ").append(this.describe()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("    ").append(Component.translatable(LANG + "change")).withStyle(ChatFormatting.DARK_GRAY));
    }

    void write(CompoundTag tag) {
        tag.putInt(TAG, this.value);
    }

    void read(CompoundTag tag) {
        this.value = Integer.signum(tag.getInt(TAG));
    }

    /** A click on the body of a mount: null when it is not to change the way. */
    @Nullable
    static InteractionResult click(Level level, BlockPos pos, Player player) {
        if (player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof CableMount be)) {
            return null;
        }

        if (!level.isClientSide) {
            be.order().next();
            player.displayClientMessage(be.order().describe(), true);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
