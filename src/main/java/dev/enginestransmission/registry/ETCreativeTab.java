package dev.enginestransmission.registry;

import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.compat.offroad.DoubleMounts;
import dev.enginestransmission.compat.offroad.MotorMounts;
import dev.enginestransmission.compat.offroad.SteeredMounts;
import dev.enginestransmission.engine.EngineType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ETCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "create_engines_transmission");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register(
        "main",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.create_engines_transmission"))
            .icon(() -> ETItems.ENGINES.get(EngineType.V8).get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(ETItems.GUIDE.get());
                ETItems.ENGINES.values().forEach(i -> out.accept(i.get()));
                ETItems.TURBINES.forEach(i -> out.accept(i.get()));
                out.accept(ETItems.REDUCER.get());
                ETItems.MAGNETS.forEach(i -> out.accept(i.get()));
                out.accept(ETItems.MAGNETIZER.get());
                out.accept(ETItems.IRON_GOLD_INGOT.get());
                out.accept(ETItems.CHARGED_IRON_GOLD_INGOT.get());
                out.accept(ETItems.CHARGED_IRON_GOLD_BLOCK.get());
                out.accept(ETItems.NETHERITE_DIAMOND_INGOT.get());
                out.accept(ETItems.CHARGED_NETHERITE_DIAMOND_INGOT.get());
                out.accept(ETItems.CHARGED_NETHERITE_DIAMOND_BLOCK.get());
                out.accept(ETItems.TILTED_SHAFT.get());
                out.accept(ETItems.GENERATOR.get());
                out.accept(ETItems.DESK.get());
                ETItems.INSTRUMENTS.values().forEach(i -> out.accept(i.get()));
                out.accept(ETItems.REVERSER_KEY.get());
                out.accept(ETItems.KEY.get());
                out.accept(ETItems.THROTTLE_CABLE_SPOOL.get());
                out.accept(ETItems.THROTTLE_CABLE.get());
                out.accept(ETItems.DRIVER_SEAT.get());
                out.accept(ETItems.TROLLEY_DOOR.get());
                if (EnginesTransmission.OFFROAD) {
                    SteeredMounts.addTo(out);
                    MotorMounts.addTo(out);
                    DoubleMounts.addTo(out);
                }

                out.accept(ETItems.POWER_WIRE_SPOOL.get());
                out.accept(ETItems.POWER_WIRE.get());
                out.accept(ETItems.TROLLEY_BASE.get());
                out.accept(ETItems.TROLLEY_ROPE.get());
                ETItems.POLE_SECTIONS.forEach(i -> out.accept(i.get()));
                out.accept(ETItems.GRAPHITE_INSERT.get());
                out.accept(ETItems.LINE_SUPPORT.get());
                out.accept(ETItems.WIRE_TENSIONER.get());
                out.accept(ETItems.CARRYING_CABLE.get());
                out.accept(ETItems.LINE_CROSSING.get());
                ETItems.LINE_CURVES.forEach(i -> out.accept(i.get()));
                ETItems.LINE_SWITCHES.forEach(i -> out.accept(i.get()));
                ETItems.METERS.forEach(i -> out.accept(i.get()));
                ETItems.SMALL_ACCUMULATORS.forEach(i -> out.accept(i.get()));
                ETItems.ACCUMULATORS.forEach(i -> out.accept(i.get()));
            })
            .build()
    );

    private ETCreativeTab() {
    }

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
