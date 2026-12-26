package dev.enginestransmission.client;

import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import com.george_vi.electroenergetics.client.ElectricStatsTooltipModifier;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.enginestransmission.cable.PowerWire;
import com.simibubi.create.AllPartialModels;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.battery.BigAccumulatorBlock;
import dev.enginestransmission.battery.BigAccumulatorBlockEntity;
import dev.enginestransmission.battery.SmallAccumulatorItem;
import dev.enginestransmission.compat.offroad.MountRenderer;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.registry.ETMenus;
import net.createmod.catnip.data.Couple;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block;

@EventBusSubscriber(modid = "create_engines_transmission", value = Dist.CLIENT)
public final class ETClient {
    private ETClient() {
    }

    /** The button "Config" in the list of mods. */
    public static void settings(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    public static void renderers(RegisterRenderers event) {
        event.registerBlockEntityRenderer(ETBlockEntities.ENGINE.get(), EngineRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.DESK.get(), DeskRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.IGNITION_LOCK.get(), LockRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.DRIVER_SEAT.get(), DriverSeatRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.TROLLEY_BASE.get(), TrolleyRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.LINE_FITTING.get(), FittingRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.WIRE_CLIP.get(), WireClipRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.TROLLEY_DOOR.get(), TrolleyDoorRenderer::new);
        event.registerBlockEntityRenderer(ETBlockEntities.BREAKER_PANEL.get(), BreakerPanelRenderer::new);
        if (EnginesTransmission.OFFROAD) {
            MountRenderer.register(event);
        }
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AllPartialModels.FOLDING_DOORS.put(ETBlocks.TROLLEY_DOOR.getId(), Couple.create(ETPartials.DOOR_LEFT, ETPartials.DOOR_RIGHT));

            Item wire = ETItems.POWER_WIRE_SPOOL.get();
            ElectricStatsTooltipModifier.ALL_ENTRIES
                .register(
                    wire,
                    new ElectricStatsTooltipModifier.ElectricStatSet()
                        .addResistancePerMeter(() -> PowerWire.TYPE.get().getResistance())
                        .addMaxCurrent(() -> PowerWire.MOST_AMPS)
                );
            TooltipModifier.REGISTRY.register(wire, new ElectricStatsTooltipModifier(wire));

            for (Item item : new Item[]{ETItems.IGNITION_LOCK.get(), ETItems.INSTRUMENTS.get(DeskBlock.Instrument.REVERSER).get()}) {
                ItemProperties.register(item, EnginesTransmission.rl("key_out"), (stack, level, entity, seed) -> LockItem.keyOut(stack) ? 1.0F : 0.0F);
            }
        });
    }

    @SubscribeEvent
    public static void models(ModifyBakingResult event) {
        FittingModel.wrap(event);
    }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        event.register(ETMenus.BREAKER_PANEL.get(), BreakerPanelScreen::new);
    }

    public static int bandColour(int volts) {
        return switch (volts) {
            case 48 -> 15777840;
            case 96 -> 15234603;
            case 192 -> 8177210;
            case 384 -> 3974880;
            case 768 -> 10112976;
            default -> 14700442;
        };
    }

    @SubscribeEvent
    public static void blockColours(Block event) {
        event.register(
            (state, level, pos, tint) -> tint == 0 && state.getBlock() instanceof BigAccumulatorBlock b ? bandColour(b.volts) : -1,
            ETBlocks.ACCUMULATORS.stream().map(b -> b.get()).toArray(net.minecraft.world.level.block.Block[]::new)
        );
        event.register(
            (state, level, pos, tint) -> level != null
                    && pos != null
                    && tint >= 0
                    && tint <= 1
                    && level.getBlockEntity(pos) instanceof BigAccumulatorBlockEntity a
                ? bandColour(a.cellVolts(tint + 1))
                : -1,
            ETBlocks.SMALL_ACCUMULATOR.get()
        );
    }

    @SubscribeEvent
    public static void itemColours(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register(
            (stack, tint) -> tint == 0 && stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof BigAccumulatorBlock b
                ? 0xFF000000 | bandColour(b.volts)
                : -1,
            ETBlocks.ACCUMULATORS.stream().map(b -> b.get()).toArray(ItemLike[]::new)
        );
        event.register(
            (stack, tint) -> tint == 0 && stack.getItem() instanceof SmallAccumulatorItem si ? 0xFF000000 | bandColour(si.volts) : -1,
            ETItems.SMALL_ACCUMULATORS.stream().map(i -> i.get()).toArray(ItemLike[]::new)
        );
    }
}
