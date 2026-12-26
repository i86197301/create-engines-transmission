package dev.enginestransmission.compat.offroad;

import com.simibubi.create.api.stress.BlockStressValues;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETItems;
import dev.ryanhcode.offroad.index.OffroadBlocks;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.world.item.CreativeModeTab.Output;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The wheel mounts with a wheel on both sides: the usual one, one with motors and a steered one. */
public final class DoubleMounts {
    private static final String NAME = "double_wheel_mount";
    private static final String MOTOR = "double_motor_wheel_mount";
    private static final String STEERED = "steered_double_wheel_mount";
    public static final DeferredBlock<DoubleMountBlock> BLOCK = ETBlocks.BLOCKS.register(NAME, () -> new DoubleMountBlock(SteeredMounts.properties()));
    public static final DeferredBlock<DoubleMotorMountBlock> MOTOR_BLOCK = ETBlocks.BLOCKS
        .register(MOTOR, () -> new DoubleMotorMountBlock(SteeredMounts.properties()));
    public static final DeferredBlock<DoubleSteeredMountBlock> STEERED_BLOCK = ETBlocks.BLOCKS
        .register(STEERED, () -> new DoubleSteeredMountBlock(SteeredMounts.properties()));
    public static final DeferredItem<MountItem> ITEM = ETItems.ITEMS.register(NAME, () -> new MountItem(BLOCK.get(), "double_mount.tooltip"));
    public static final DeferredItem<MountItem> MOTOR_ITEM = ETItems.ITEMS
        .register(MOTOR, () -> new MountItem(MOTOR_BLOCK.get(), "double_motor_mount.tooltip"));
    public static final DeferredItem<MountItem> STEERED_ITEM = ETItems.ITEMS
        .register(STEERED, () -> new MountItem(STEERED_BLOCK.get(), "steered_double_mount.tooltip"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoubleMountBlockEntity>> TYPE = ETBlockEntities.TYPES
        .register(NAME, () -> Builder.of((pos, state) -> new DoubleMountBlockEntity(DoubleMounts.TYPE.get(), pos, state), BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoubleMotorMountBlockEntity>> MOTOR_TYPE = ETBlockEntities.TYPES
        .register(
            MOTOR, () -> Builder.of((pos, state) -> new DoubleMotorMountBlockEntity(DoubleMounts.MOTOR_TYPE.get(), pos, state), MOTOR_BLOCK.get()).build(null)
        );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoubleSteeredMountBlockEntity>> STEERED_TYPE = ETBlockEntities.TYPES
        .register(
            STEERED,
            () -> Builder.of((pos, state) -> new DoubleSteeredMountBlockEntity(DoubleMounts.STEERED_TYPE.get(), pos, state), STEERED_BLOCK.get()).build(null)
        );

    private DoubleMounts() {
    }

    /** Two wheels ask for twice as much as one. The one with motors has no shaft and asks for nothing. */
    public static void register(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            for (DeferredBlock<?> b : List.of(BLOCK, STEERED_BLOCK)) {
                BlockStressValues.IMPACTS.register(b.get(), (DoubleSupplier)() -> 2.0 * BlockStressValues.getImpact(OffroadBlocks.WHEEL_MOUNT.get()));
            }
        }));
    }

    public static void addTo(Output out) {
        out.accept(ITEM.get());
        out.accept(STEERED_ITEM.get());
        out.accept(MOTOR_ITEM.get());
    }
}
