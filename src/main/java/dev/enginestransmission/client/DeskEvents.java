package dev.enginestransmission.client;

import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.Placed;
import dev.enginestransmission.desk.DeskPayload;
import dev.enginestransmission.desk.PixelSnap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = "create_engines_transmission", value = Dist.CLIENT)
public final class DeskEvents {
    private DeskEvents() {
    }

    @SubscribeEvent
    public static void outline(Block event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(event.getTarget().getBlockPos()) instanceof DeskBlockEntity) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tick(Post event) {
        ctrl();
        DriverSeats.tick();
        DeskHold.tick();
        TrolleyHands.tick();
        SupportReach.tick();
        FittingPreview.tick();
        WirePreview.tick();
        CableHands.tick();
        DeskRenderer.tick();
    }

    @Nullable
    private static LocalPlayer told;
    private static boolean ctrlWas;

    /** Tells the server when Ctrl goes down or up: it has to put an instrument exactly where the preview shows it. */
    private static void ctrl() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            boolean now = mc.screen == null && Screen.hasControlDown();
            if (now != (ctrlWas && told == mc.player)) {
                told = mc.player;
                ctrlWas = now;
                PixelSnap.set(mc.player, now);
                PacketDistributor.sendToServer(new DeskPayload.Snap(now));
            }
        }
    }

    @SubscribeEvent
    public static void click(InteractionKeyMappingTriggered event) {
        if (event.isUseItem()) {
            ctrl();
            boolean pole = event.getHand() == InteractionHand.MAIN_HAND && TrolleyHands.click();
            if (pole || DeskHold.busy()) {
                event.setCanceled(true);
                event.setSwingHand(pole);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void wheel(MouseScrollingEvent event) {
        double by = event.getScrollDeltaY();
        if (TrolleyHands.wheel(by) || DeskHold.wheel(by) || FittingTurns.wheel(by) || SupportReach.wheel(by)) {
            event.setCanceled(true);
        }
    }

    /** What the instruments of other mods do on the desk; ours say it themselves. */
    @SubscribeEvent
    public static void hint(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        DeskBlock.Instrument i = DeskBlock.Instrument.of(event.getItemStack());
        if (i != null && i.borrowed()) {
            event.getToolTip()
                .add(Component.translatable("create_engines_transmission.instrument." + i.id() + ".tooltip").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    @SubscribeEvent
    public static void switchName(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.hideGui
            && mc.screen == null
            && mc.level != null
            && mc.hitResult instanceof BlockHitResult h
            && h.getType() == Type.BLOCK
            && mc.level.getBlockEntity(h.getBlockPos()) instanceof DeskBlockEntity be) {
            DeskBlock.Spot at = DeskBlock.spot(be, h.getLocation());
            Component state = at == null || at.item() == null ? null : state(at.desk(), at.item());
            if (state != null) {
                Component t = Component.translatable("create_engines_transmission.desk.contact_full", at.desk().title(at.item()), state);
                GuiGraphics g = event.getGuiGraphics();
                g.drawCenteredString(mc.font, t, g.guiWidth() / 2, g.guiHeight() / 2 + 12, lit(at.desk(), at.item()) ? -9379728 : -2039584);
            }
        }
    }

    /** What stands under the crosshair on an instrument that is looked at; null: nothing. */
    @Nullable
    private static Component state(DeskBlockEntity be, Placed p) {
        return switch (p.kind) {
            case ROUTE_SELECTOR -> be.routeName();
            case PARKING_BRAKE -> be.parkedName();
            case REVERSER -> be.reverser.describe();
            case SPEEDOMETER -> Component.translatable("create_engines_transmission.desk.screen.kmh", Math.round(be.kmh(1.0F)));
            case TACHOMETER -> be.tachoPowered()
                ? Component.translatable("create_engines_transmission.desk.screen.rpm", Math.round(be.rpm()))
                : Component.translatable("create_engines_transmission.desk.screen.no_power");
            case AMMETER -> Component.translatable("create_engines_transmission.desk.screen.amps", String.format("%.1f", be.amps()));
            case VOLTMETER -> be.voltsText();
            default -> p.kind.isSwitch() ? switchState(p.closed()) : null;
        };
    }

    private static boolean lit(DeskBlockEntity be, Placed p) {
        return switch (p.kind) {
            case ROUTE_SELECTOR -> be.route() != 0;
            case PARKING_BRAKE -> be.parked();
            case REVERSER -> be.reverser.way() != 0;
            default -> p.closed();
        };
    }

    static Component switchState(boolean closed) {
        return Component.translatable("create_engines_transmission.desk.switch." + (closed ? "on" : "off"));
    }
}
