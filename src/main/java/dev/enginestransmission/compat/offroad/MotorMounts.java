package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import java.util.List;
import net.minecraft.world.item.CreativeModeTab.Output;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Wheel mounts with an electric motor inside, a straight and a steered one. The one with wheels on both sides is in DoubleMounts. */
public final class MotorMounts {
    private static final String NAME = "motor_wheel_mount";
    private static final String STEERED = "steered_motor_wheel_mount";
    public static final DeferredBlock<MotorMountBlock> BLOCK = ETBlocks.BLOCKS.register(NAME, () -> new MotorMountBlock(SteeredMounts.properties()));
    public static final DeferredBlock<SteeredMotorMountBlock> STEERED_BLOCK = ETBlocks.BLOCKS
        .register(STEERED, () -> new SteeredMotorMountBlock(SteeredMounts.properties()));
    public static final DeferredItem<MountItem> ITEM = ETItems.ITEMS.register(NAME, () -> new MountItem(BLOCK.get(), "motor_mount.tooltip"));
    public static final DeferredItem<MountItem> STEERED_ITEM = ETItems.ITEMS
        .register(STEERED, () -> new MountItem(STEERED_BLOCK.get(), "steered_motor_mount.tooltip"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MotorMountBlockEntity>> TYPE = ETBlockEntities.TYPES
        .register(NAME, () -> Builder.of((pos, state) -> new MotorMountBlockEntity(MotorMounts.TYPE.get(), pos, state), BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteeredMotorMountBlockEntity>> STEERED_TYPE = ETBlockEntities.TYPES
        .register(
            STEERED,
            () -> Builder.of((pos, state) -> new SteeredMotorMountBlockEntity(MotorMounts.STEERED_TYPE.get(), pos, state), STEERED_BLOCK.get()).build(null)
        );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<CableEyeDevice>> DEVICE = ETDevices.DEVICES
        .register(
            NAME,
            () -> new SimulatedDeviceType<>(
                EnginesTransmission.rl(NAME),
                (type, level, pos, sd) -> new WheelMotorDevice(level, pos, sd, type),
                List.of(BLOCK.get(), STEERED_BLOCK.get(), DoubleMounts.MOTOR_BLOCK.get())
            )
        );

    private MotorMounts() {
    }

    /** Loads this class, and with it everything above. */
    public static void init() {
    }

    public static void addTo(Output out) {
        out.accept(ITEM.get());
        out.accept(STEERED_ITEM.get());
    }
}
