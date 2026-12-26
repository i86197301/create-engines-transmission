package dev.enginestransmission.client;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import dev.enginestransmission.panel.BreakerPanelBlock;
import dev.enginestransmission.panel.BreakerPanelBlockEntity;
import dev.enginestransmission.panel.BreakerPanelMenu;
import dev.enginestransmission.panel.PanelState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;

public class BreakerPanelScreen extends AbstractContainerScreen<BreakerPanelMenu> {
    private static final int[] BUS_COLOUR = new int[]{-6645094, -7644629, -13619152, -5197648, -12817208};
    private final Button[] power = new Button[4];
    private final Button[] bus = new Button[4];
    private final Button[] tie = new Button[3];

    public BreakerPanelScreen(BreakerPanelMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 104 + AllGuiTextures.PLAYER_INVENTORY.getHeight();
    }

    private void press(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos + 9;
        int y = this.topPos;

        for (int k = 0; k < 4; k++) {
            int id = k;
            int cx = x + k * 40;
            this.power[k] = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.press(id)).bounds(cx + 1, y + 22, 38, 16).build());
            this.bus[k] = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.press(20 + id)).bounds(cx + 1, y + 66, 38, 16).build());
            if (k < 3) {
                this.tie[k] = this.addRenderableWidget(
                    Button.builder(Component.empty(), b -> this.press(10 + id)).bounds(cx + 40 - 7, y + 44 + 1, 14, 16).build()
                );
            }
        }

        this.refresh();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.menu.blockEntity() == null) {
            this.onClose();
        } else {
            this.refresh();
        }
    }

    private void refresh() {
        BreakerPanelBlockEntity be = this.menu.blockEntity();
        if (be != null && this.power[0] != null) {
            PanelState s = be.state();

            for (int k = 0; k < 4; k++) {
                PanelState.Module m = s.modules[k];
                this.power[k].active = m.present();
                this.power[k]
                    .setMessage(
                        !m.present()
                            ? Component.literal("-")
                            : Component.translatable("create_engines_transmission.panel." + (m.closed ? "on" : "off"))
                                .withStyle(m.closed ? ChatFormatting.GREEN : ChatFormatting.RED)
                    );
                this.bus[k].active = m.present();
                this.bus[k].setMessage(Component.literal(m.present() ? PanelState.BUS[m.bus] : "-"));
                this.bus[k].setTooltip(Tooltip.create(Component.translatable("create_engines_transmission.panel.bus_tip")));
                if (k < 3) {
                    boolean linked = m.linkRight;
                    this.tie[k].active = linked || s.canLink(k);
                    this.tie[k].setMessage(Component.literal(linked ? "=" : "+"));
                    this.tie[k]
                        .setTooltip(Tooltip.create(Component.translatable("create_engines_transmission.panel." + (linked ? "untie" : "tie"), k + 1, k + 2)));
                }
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = 100;
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, -7710165);
        g.fill(x, y, x + w, y + h, -13749448);
        BreakerPanelBlockEntity be = this.menu.blockEntity();
        PanelState s = be == null ? null : be.state();
        int ry = y + 44 + 6;
        g.fill(x + 6, ry, x + w - 6, ry + 6, -9538696);

        for (int k = 0; k < 4; k++) {
            int cx = x + 9 + k * 40;
            g.fill(cx + 10, y + 44 - 1, cx + 28, y + 44 + 17, -7631989);
            g.fill(cx + 11, y + 44, cx + 27, y + 44 + 16, -14803426);
            if (s != null && s.modules[k].present()) {
                PanelState.Module m = s.modules[k];
                g.fill(cx + 3, y + 84, cx + 37, y + 86, BUS_COLOUR[m.bus]);
            }

            if (s != null && k < 3 && s.modules[k].linkRight) {
                g.fill(cx + 26, y + 44 - 4, cx + 40 + 14, y + 44 - 2, -2056128);
            }
        }

        AllGuiTextures.PLAYER_INVENTORY.render(g, x, y + 104);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, 6, -1122885, false);
        g.drawString(this.font, this.playerInventoryTitle, 8, 110, 4210752, false);
        BreakerPanelBlockEntity be = this.menu.blockEntity();
        if (be != null) {
            PanelState s = be.state();

            for (int k = 0; k < 4; k++) {
                int cx = 9 + k * 40;
                g.drawString(this.font, String.valueOf(k + 1), cx + 2, 49, -5592406, false);
                PanelState.Module m = s.modules[k];
                if (m.present()) {
                    String line = m.amps + "A " + String.format("%.1f", m.current) + "A";
                    g.drawString(this.font, line, cx + 20 - this.font.width(line) / 2, 90, m.closed ? -7348081 : -7303024, false);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        this.renderTooltip(g, mouseX, mouseY);
        BreakerPanelBlockEntity be = this.menu.blockEntity();
        if (be != null && this.hoveredSlot != null && this.hoveredSlot.index < 4 && this.hoveredSlot.hasItem()) {
            int k = this.hoveredSlot.index;
            PanelState s = be.state();
            PanelState.Module m = s.modules[k];
            List<Component> lines = new ArrayList<>();
            lines.add(this.hoveredSlot.getItem().getHoverName().copy().withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("create_engines_transmission.panel.tip.rating", m.amps, s.groupSize(k)).withStyle(ChatFormatting.GRAY));
            this.addEnds(
                lines,
                Component.translatable("create_engines_transmission.panel.node.in", k + 1),
                be.wiring(BreakerPanelBlock.in(k)),
                m.bus > 0 ? Component.translatable("create_engines_transmission.panel.node.bus", PanelState.BUS[m.bus]) : null
            );
            this.addEnds(lines, Component.translatable("create_engines_transmission.panel.node.out", k + 1), be.wiring(BreakerPanelBlock.out(k)), null);
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY + 20);
        }
    }

    private void addEnds(List<Component> lines, MutableComponent head, List<Component> ends, Component bus) {
        lines.add(head.withStyle(ChatFormatting.GOLD));
        if (bus != null) {
            lines.add(Component.literal("  → ").append(bus).withStyle(ChatFormatting.AQUA));
        }

        for (Component e : ends) {
            lines.add(Component.literal("  → ").append(e).withStyle(ChatFormatting.AQUA));
        }

        if (bus == null && ends.isEmpty()) {
            lines.add(
                Component.literal("  ")
                    .append(Component.translatable("create_engines_transmission.desk.screen.not_connected"))
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }
}
