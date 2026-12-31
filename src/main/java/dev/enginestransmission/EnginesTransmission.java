package dev.enginestransmission;

import dev.enginestransmission.cable.PowerWire;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.client.DevShots;
import dev.enginestransmission.client.ETClient;
import dev.enginestransmission.client.ETPartials;
import dev.enginestransmission.compat.offroad.DoubleMounts;
import dev.enginestransmission.compat.offroad.MotorMounts;
import dev.enginestransmission.compat.offroad.MountRenderer;
import dev.enginestransmission.compat.offroad.SteeredMounts;
import dev.enginestransmission.desk.DeskPayload;
import dev.enginestransmission.electric.DevWireCommand;
import dev.enginestransmission.fuel.Fuels;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETComponents;
import dev.enginestransmission.registry.ETCreativeTab;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.registry.ETRecipes;
import dev.enginestransmission.seat.DriverSeatBlock;
import dev.enginestransmission.trolley.TrolleyPayload;
import dev.enginestransmission.wire.Tension;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod("create_engines_transmission")
public class EnginesTransmission {
    public static final String ID = "create_engines_transmission";
    public static final boolean OFFROAD = ModList.get().isLoaded("offroad");
    /** Create Aeronautics: its throttle lever and velocity sensor go onto the desk. */
    public static final boolean AERONAUTICS = ModList.get().isLoaded("simulated");
    /** The commands and the camera for tests: only in a jar built with -Pdev, and only while the mod is being worked on. */
    private static final boolean TOOLS = !FMLEnvironment.production && EnginesTransmission.class.getResource("electric/DevWireCommand.class") != null;

    public EnginesTransmission(IEventBus modBus, ModContainer container) {
        container.registerConfig(Type.SERVER, ETConfig.SPEC);
        if (TOOLS) {
            NeoForge.EVENT_BUS.addListener(DevWireCommand::register);
            NeoForge.EVENT_BUS.addListener(DevWireCommand::tick);
        }

        if (OFFROAD) {
            SteeredMounts.register(modBus);
            MotorMounts.init();
            DoubleMounts.register(modBus);
        }

        ETComponents.register(modBus);
        ETBlocks.register(modBus);
        ETItems.register(modBus);
        ETBlockEntities.register(modBus);
        ETDevices.register(modBus);
        ETRecipes.register(modBus);
        ThrottleCable.register(modBus);
        PowerWire.register(modBus);
        Tension.register(modBus);
        ETCreativeTab.register(modBus);
        modBus.addListener(Fuels::register);
        modBus.addListener(DriverSeatBlock::setup);
        modBus.addListener(DeskPayload::register);
        modBus.addListener(TrolleyPayload::register);
        if (FMLEnvironment.dist.isClient()) {
            ETClient.settings(container);
            ETPartials.init();
            if (OFFROAD) {
                MountRenderer.init();
            }
        }

        if (TOOLS && FMLEnvironment.dist.isClient() && System.getProperty("et.shots") != null) {
            NeoForge.EVENT_BUS.addListener(DevShots::tick);
        }
    }

    public static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath("create_engines_transmission", path);
    }
}
