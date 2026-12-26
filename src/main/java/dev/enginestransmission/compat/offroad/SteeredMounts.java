package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.simibubi.create.api.stress.BlockStressValues;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import dev.ryanhcode.offroad.index.OffroadBlocks;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.world.item.CreativeModeTab.Output;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class SteeredMounts {
    public static final DeferredBlock<SteeredMountBlock> BLOCK = ETBlocks.BLOCKS
        .register(
            "steered_wheel_mount",
            () -> new SteeredMountBlock(properties())
        );
    public static final DeferredItem<MountItem> ITEM = ETItems.ITEMS
        .register("steered_wheel_mount", () -> new MountItem(BLOCK.get(), "steered_mount.tooltip"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteeredMountBlockEntity>> TYPE = ETBlockEntities.TYPES
        .register("steered_wheel_mount", () -> Builder.of((pos, state) -> new SteeredMountBlockEntity(SteeredMounts.TYPE.get(), pos, state), BLOCK.get()).build(null));

    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<CableEyeDevice>> DEVICE = ETDevices.DEVICES
        .register(
            "steered_wheel_mount",
            () -> new SimulatedDeviceType<>(
                EnginesTransmission.rl("steered_wheel_mount"),
                (type, level, pos, sd) -> new CableEyeDevice(level, pos, sd, type),
                List.of(BLOCK.get(), DoubleMounts.STEERED_BLOCK.get())
            )
        );

    private SteeredMounts() {
    }

    static Properties properties() {
        return Properties.of()
            .mapColor(MapColor.COLOR_GRAY)
            .strength(1.5F, 6.0F)
            .sound(SoundType.STONE)
            .noOcclusion()
            .isRedstoneConductor((s, l, p) -> false)
            .noLootTable();
    }

    public static void register(IEventBus bus) {
        bus.addListener(
            (FMLCommonSetupEvent e) -> e.enqueueWork(
                () -> BlockStressValues.IMPACTS.register(BLOCK.get(), (DoubleSupplier)() -> BlockStressValues.getImpact(OffroadBlocks.WHEEL_MOUNT.get()))
            )
        );
    }

    public static void addTo(Output out) {
        out.accept(ITEM.get());
    }
}
