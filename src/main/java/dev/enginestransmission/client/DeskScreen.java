package dev.enginestransmission.client;

import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.DeskPayload;
import dev.enginestransmission.desk.MotorControl;
import dev.enginestransmission.desk.Placed;
import dev.enginestransmission.desk.Reverser;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.util.Reach;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class DeskScreen extends Screen {
    private static final int W = 330;
    private static final int LINE = 11;
    private final BlockPos pos;
    private final Button[] keys = new Button[4];
    private Button keyOut;
    private DeskScreen.Lever throttle;
    private DeskScreen.Lever controller;
    private final Button[] ways = new Button[3];
    private Button reverserKey;
    private boolean startHeld;
    private int startTicks;
    private List<Object> shown = List.of();
    private double scroll;
    @Nullable
    private Placed named;
    private BlockPos namedAt = BlockPos.ZERO;

    public DeskScreen(BlockPos pos) {
        super(Component.translatable("create_engines_transmission.desk.screen.title"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new DeskScreen(pos));
    }

    @Nullable
    private DeskBlockEntity be() {
        return this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.pos) instanceof DeskBlockEntity b ? b : null;
    }

    /** The desk of the row that has this instrument. */
    @Nullable
    private DeskBlockEntity with(DeskBlock.Instrument kind) {
        DeskBlockEntity be = this.be();
        return be == null ? null : be.rowWith(kind);
    }

    /** The reverser this desk drives by: on the row or on the seat. */
    @Nullable
    private static Reverser reverser(DeskBlockEntity be) {
        return be.shownReverser();
    }

    /** What the window was built for: when it changes, the buttons are made anew. */
    private static List<Object> kinds(DeskBlockEntity be) {
        List<Object> out = new ArrayList<>();

        for (DeskBlockEntity d : be.row()) {
            out.add(d.getBlockPos());
            d.items().forEach(p -> out.add(p.kind));
        }

        Reverser r = reverser(be);
        out.add(r == null ? BlockPos.ZERO : r.pos());
        return out;
    }

    private static int headHeight(DeskBlockEntity be) {
        int rows = 0;

        for (DeskBlock.Instrument i : new DeskBlock.Instrument[]{
            DeskBlock.Instrument.LOCK, DeskBlock.Instrument.THROTTLE, DeskBlock.Instrument.MOTOR_CONTROLLER
        }) {
            if (be.rowWith(i) != null) {
                rows++;
            }
        }

        return 40 + 24 * (reverser(be) == null ? rows : rows + 1);
    }

    private static int listHeight(DeskBlockEntity be) {
        int h = 0;

        for (DeskBlockEntity d : be.row()) {
            h += 11 * d.studs().size() + 18 * d.items().size();
        }

        return Math.max(h, 15);
    }

    private int viewHeight(DeskBlockEntity be) {
        return Math.max(33, Math.min(listHeight(be), this.height - 8 - headHeight(be) - 6));
    }

    private int top(DeskBlockEntity be) {
        return Math.max(4, (this.height - headHeight(be) - this.viewHeight(be) - 6) / 2);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        DeskBlockEntity be = this.be();
        if (be != null) {
            this.scroll = Math.max(0.0, Math.min(listHeight(be) - this.viewHeight(be), this.scroll - scrollY * 11.0 * 2.0));
        }

        return true;
    }

    @Override
    protected void init() {
        DeskBlockEntity be = this.be();
        if (be == null) {
            this.onClose();
        } else {
            this.shown = kinds(be);
            int x = (this.width - 330) / 2;
            int y = this.top(be) + 34;
            if (this.with(DeskBlock.Instrument.LOCK) != null) {
                int bw = 60;
                this.keyOut = this.addRenderableWidget(
                    Button.builder(Component.empty(), b -> this.send(2, this.with(DeskBlock.Instrument.LOCK).lock.keyOut() ? 1 : 0))
                        .bounds(x + 8, y, 58, 20)
                        .build()
                );

                for (DeskBlockEntity.KeyPos k : DeskBlockEntity.KeyPos.values()) {
                    int bx = x + 70 + k.ordinal() * (bw + 3);
                    if (k == DeskBlockEntity.KeyPos.START) {
                        this.keys[k.ordinal()] = this.addRenderableWidget(new DeskScreen.StartButton(bx, y, bw, 20));
                    } else {
                        this.keys[k.ordinal()] = this.addRenderableWidget(
                            Button.builder(k.label(), b -> this.send(0, k.ordinal()))
                                .bounds(bx, y, bw, 20)
                                .build()
                        );
                    }
                }

                y += 24;
            }

            DeskBlockEntity lever = this.with(DeskBlock.Instrument.THROTTLE);
            if (lever != null) {
                this.throttle = this.addRenderableWidget(new DeskScreen.Lever(x + 70, y, 250, 20, lever.throttle(), 1, "throttle"));
                y += 24;
            }

            DeskBlockEntity motor = this.with(DeskBlock.Instrument.MOTOR_CONTROLLER);
            if (motor != null) {
                this.controller = this.addRenderableWidget(new DeskScreen.Lever(x + 70, y, 250, 20, motor.motorControl.lever(), 5, "controller"));
                y += 24;
            }

            if (reverser(be) != null) {
                int bw = 58;

                for (int i = 0; i < 3; i++) {
                    int to = i;
                    this.ways[i] = this.addRenderableWidget(
                        Button.builder(
                                Component.translatable("create_engines_transmission.desk.reverser." + (i == 0 ? "back" : (i == 1 ? "zero" : "forward"))),
                                b -> this.send(6, to)
                            )
                            .bounds(x + 70 + i * (bw + 3), y, bw, 20)
                            .build()
                    );
                }

                this.reverserKey = this.addRenderableWidget(
                    Button.builder(Component.empty(), b -> this.send(7, reverser(this.be()).keyOut() ? 1 : 0)).bounds(x + 330 - 76, y, 66, 20).build()
                );
            }
        }
    }

    /** To the block that has the instrument in question. */
    private void send(int action, int value) {
        DeskBlockEntity be = this.be();
        if (be != null) {
            BlockPos to;
            if (action == 6 || action == 7) {
                Reverser r = reverser(be);
                to = r == null ? null : r.pos();
            } else {
                DeskBlockEntity d = be.rowWith(
                    action == 1 ? DeskBlock.Instrument.THROTTLE : (action == 5 ? DeskBlock.Instrument.MOTOR_CONTROLLER : DeskBlock.Instrument.LOCK)
                );
                to = d == null ? null : d.getBlockPos();
            }

            if (to != null) {
                PacketDistributor.sendToServer(new DeskPayload(to, action, value));
            }
        }
    }

    @Override
    public void tick() {
        DeskBlockEntity be = this.be();
        if (be == null || this.minecraft.player == null || Reach.sqr(this.minecraft.player, this.pos) > 64.0) {
            this.onClose();
        } else if (!this.shown.equals(kinds(be))) {
            this.rebuildWidgets();
        } else {
            if (this.keys[0] != null) {
                DeskBlockEntity lock = this.with(DeskBlock.Instrument.LOCK);
                boolean out = lock.lock.keyOut();
                this.keyOut.setMessage(Component.translatable("create_engines_transmission.desk.screen." + (out ? "insert_key" : "take_key")));
                this.keyOut.active = out
                    ? this.minecraft.player.getInventory().contains(s2 -> s2.is(ETItems.KEY.get()))
                    : lock.key() == DeskBlockEntity.KeyPos.OFF;

                for (DeskBlockEntity.KeyPos k : DeskBlockEntity.KeyPos.values()) {
                    this.keys[k.ordinal()].active = k == DeskBlockEntity.KeyPos.START
                        ? !out && lock.key().ordinal() >= DeskBlockEntity.KeyPos.ON.ordinal()
                        : !out && lock.key() != k;
                }

                if (this.startHeld && ++this.startTicks % 3 == 0) {
                    this.send(0, DeskBlockEntity.KeyPos.START.ordinal());
                }
            }

            if (this.throttle != null && !this.throttle.held) {
                this.throttle.show(this.with(DeskBlock.Instrument.THROTTLE).throttle());
            }

            if (this.controller != null) {
                MotorControl motor = this.with(DeskBlock.Instrument.MOTOR_CONTROLLER).motorControl;
                if (!this.controller.held) {
                    this.controller.show(motor.lever());
                }
            }

            if (this.reverserKey != null) {
                Reverser r = reverser(be);
                boolean out = r.keyOut();
                boolean still = !be.drivenBy(r);

                for (int i = 0; i < 3; i++) {
                    this.ways[i].active = !out && still && r.way() != i - 1;
                }

                this.reverserKey.setMessage(Component.translatable("create_engines_transmission.desk.screen." + (out ? "insert_key" : "take_key")));
                this.reverserKey.active = out ? this.minecraft.player.getInventory().contains(s -> s.is(ETItems.REVERSER_KEY.get())) : r.way() == 0;
            }
        }
    }

    @Override
    protected void rebuildWidgets() {
        this.throttle = this.controller = null;
        this.reverserKey = null;
        Arrays.fill(this.keys, null);
        this.startHeld = false;
        super.rebuildWidgets();
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.startHeld = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        DeskBlockEntity be = this.be();
        if (be != null) {
            int x = (this.width - 330) / 2;
            int y = this.top(be);
            g.drawCenteredString(this.font, this.title, this.width / 2, y + 6, -1523600);
            List<Component> drives = be.drives();
            if (!drives.isEmpty()) {
                g.drawCenteredString(this.font, drives.getFirst(), this.width / 2, y + 19, -1);
            }

            if (this.throttle != null) {
                g.drawString(this.font, Component.translatable("create_engines_transmission.desk.screen.throttle"), x + 10, this.throttle.getY() + 6, -2039584);
            }

            if (this.controller != null) {
                g.drawString(
                    this.font, Component.translatable("create_engines_transmission.desk.screen.controller"), x + 10, this.controller.getY() + 6, -2039584
                );
            }

            if (this.reverserKey != null) {
                g.drawString(
                    this.font, Component.translatable("create_engines_transmission.desk.instrument.reverser"), x + 10, this.reverserKey.getY() + 6, -2039584
                );
            }

            int from = y + headHeight(be);
            int view = this.viewHeight(be);
            int all = listHeight(be);
            g.fill(x + 8, from - 5, x + 330 - 8, from - 4, -7710165);
            this.scroll = Math.max(0.0, Math.min(all - view, this.scroll));
            if (all > view) {
                int bar = Math.max(12, view * view / all);
                int at = from + (int)((view - bar) * this.scroll / (all - view));
                g.fill(x + 330 - 5, from, x + 330 - 2, from + view, -14671840);
                g.fill(x + 330 - 5, at, x + 330 - 2, at + bar, -7710165);
            }

            this.named = null;
            g.enableScissor(x, from - 3, x + 330 - 6, from + view);
            y = from - (int)this.scroll;

            for (DeskBlockEntity d : be.row()) {
                y = this.items(g, d, x, y, from, view, mouseX, mouseY);
            }

            g.disableScissor();
            if (this.named != null) {
                g.renderTooltip(this.font, Component.translatable("create_engines_transmission.desk.label.click"), mouseX, mouseY);
            }
        }
    }

    /** The instruments of one desk with what is hooked onto them; gives back the height below them. */
    private int items(GuiGraphics g, DeskBlockEntity be, int x, int y, int from, int view, int mouseX, int mouseY) {
        for (Placed p : be.items()) {
            g.renderItem(be.itemOf(p), x + 8, y - 3);
            boolean over = p.kind.isSwitch()
                && mouseX >= x + 8
                && mouseX < x + 330 - 10
                && mouseY >= y - 2
                && mouseY < y + 11
                && mouseY >= from - 3
                && mouseY < from + view;
            if (over) {
                this.named = p;
                this.namedAt = be.getBlockPos();
            }

            g.drawString(this.font, be.title(p), x + 28, y + 1, over ? -1 : -1523600);
            this.reading(g, p, be, x + 330 - 10, y + 1);
            y += 14;

            for (DeskBlock.Stud c : be.studs()) {
                if (c.item() == p) {
                    g.fill(x + 30, y + 1, x + 37, y + 8, -10864101);
                    g.fill(x + 31, y + 2, x + 36, y + 7, 0xFF000000 | c.colour());
                    g.drawString(this.font, c.label(), x + 41, y + 1, -3092272);
                    List<Component> ends = be.connections(c.id());
                    MutableComponent to = Component.literal("→ ");
                    if (ends.isEmpty()) {
                        to.append(Component.translatable("create_engines_transmission.desk.screen.not_connected").withStyle(ChatFormatting.DARK_GRAY));
                    } else {
                        for (int k = 0; k < ends.size(); k++) {
                            if (k > 0) {
                                to.append(", ");
                            }

                            to.append(ends.get(k).copy().withStyle(ChatFormatting.AQUA));
                        }
                    }

                    int tx = x + 150;
                    List<FormattedCharSequence> lines = this.font.split(to, 320 - (tx - x));
                    if (!lines.isEmpty()) {
                        g.drawString(this.font, lines.get(0), tx, y + 1, ends.isEmpty() ? -9408400 : -10432272);
                    }

                    y += 11;
                }
            }

            y += 4;
        }

        return y;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (this.named == null) {
            return false;
        }

        this.minecraft.setScreen(new DeskLabelScreen(this.namedAt, this.named, this));
        return true;
    }

    private void reading(GuiGraphics g, Placed p, DeskBlockEntity be, int right, int y) {
        switch (p.kind) {
            case LOCK: {
                Component t = be.lock.describe();
                g.drawString(this.font, t, right - this.font.width(t), y, be.key().ordinal() >= DeskBlockEntity.KeyPos.ON.ordinal() ? -9379728 : -5197648);
                break;
            }
            case THROTTLE: {
                Component t = be.throttleLinked()
                    ? Component.translatable("create_engines_transmission.desk.throttle", be.throttle())
                    : Component.translatable("create_engines_transmission.desk.no_cable");
                g.drawString(this.font, t, right - this.font.width(t), y, be.throttleLinked() ? -5197648 : -36768);
                break;
            }
            case TACHOMETER:
                this.bar(
                    g,
                    right,
                    y,
                    be.tachoPowered()
                        ? Component.translatable("create_engines_transmission.desk.screen.rpm", Math.round(be.rpm()))
                        : Component.translatable("create_engines_transmission.desk.screen.no_power"),
                    be.rpm() / 256.0F,
                    -12537616
                );
                break;
            case AMMETER:
                this.bar(
                    g,
                    right,
                    y,
                    Component.translatable("create_engines_transmission.desk.screen.amps", String.format("%.1f", be.amps())),
                    Math.abs(be.amps()) / be.ampScale(),
                    -1003456
                );
                break;
            case SPEEDOMETER:
                this.bar(
                    g,
                    right,
                    y,
                    Component.translatable("create_engines_transmission.desk.screen.kmh", Math.round(be.kmh(1.0F))),
                    be.kmh(1.0F) / DeskBlockEntity.KMH_SCALE,
                    -12537616
                );
                break;
            case PARKING_BRAKE:
                g.drawString(this.font, be.parkedName(), right - this.font.width(be.parkedName()), y, be.parked() ? -36768 : -5197648);
                break;
            case STEERING_WHEEL: {
                Component t = be.allWheels() == 0 || be.steeredWheels() == 0
                    ? Component.translatable("create_engines_transmission.desk." + (be.allWheels() == 0 ? "screen.no_wheels" : "steer.no_cable"))
                    : Component.translatable("create_engines_transmission.desk.screen.wheels", be.steeredWheels(), be.allWheels(), Math.round(be.wheelAngle()));
                g.drawString(this.font, t, right - this.font.width(t), y, be.allWheels() == 0 || be.steeredWheels() == 0 ? -36768 : -5197648);
                break;
            }
            case MOTOR_CONTROLLER:
                this.bar(g, right, y, be.motorControl.describe(false), be.motorControl.part(), be.motorControl.ready() ? -999376 : -2076608);
                break;
            case REVERSER: {
                Component t = be.reverser.describe();
                g.drawString(this.font, t, right - this.font.width(t), y, be.reverser.way() == 0 ? -5197648 : -9379728);
                break;
            }
            case ROUTE_SELECTOR:
                g.drawString(this.font, be.routeName(), right - this.font.width(be.routeName()), y, be.route() == 0 ? -5197648 : -12224);
                break;
            case DOOR_BUTTON:
                g.drawString(this.font, be.doorsName(), right - this.font.width(be.doorsName()), y, be.doors() > 0 ? -12224 : -5197648);
                break;
            case GAS_PEDAL:
                this.bar(g, right, y, Component.literal(Math.round(be.gas()) + " %"), be.gas() / 100.0F, -9387968);
                break;
            case BRAKE_PEDAL:
                this.bar(g, right, y, Component.literal(Math.round(be.brake()) + " %"), be.brake() / 100.0F, -2076608);
                break;
            case SWITCH:
            case DOUBLE_SWITCH:
            case MOMENTARY_SWITCH:
            case EMERGENCY_STOP: {
                Component t = DeskEvents.switchState(p.closed());
                g.drawString(this.font, t, right - this.font.width(t), y, p.closed() ? -9379728 : -5197648);
            }
        }
    }

    private void bar(GuiGraphics g, int right, int y, Component label, float f, int colour) {
        int bw = 70;
        int bx = right - bw;
        g.fill(bx, y, bx + bw, y + 8, -14671840);
        g.fill(bx, y, bx + Math.round(bw * Math.max(0.0F, Math.min(1.0F, f))), y + 8, colour);
        g.drawString(this.font, label, bx - 6 - this.font.width(label), y, -1);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.renderBackground(g, mouseX, mouseY, pt);
        DeskBlockEntity be = this.be();
        if (be != null) {
            int x = (this.width - 330) / 2;
            int y = this.top(be);
            int h = headHeight(be) + this.viewHeight(be) + 6;
            g.fill(x - 2, y - 2, x + 330 + 2, y + h + 2, -7710165);
            g.fill(x, y, x + 330, y + h, -13749448);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private class Lever extends AbstractSliderButton {
        private final int action;
        private final String text;
        boolean held;
        int sent;

        Lever(int x, int y, int w, int h, int t, int action, String text) {
            super(x, y, w, h, Component.empty(), t / 100.0);
            this.action = action;
            this.text = "create_engines_transmission.desk." + text;
            this.sent = t;
            this.updateMessage();
        }

        void show(int t) {
            this.value = t / 100.0;
            this.sent = t;
            this.updateMessage();
        }

        int percent() {
            return (int)Math.round(this.value * 100.0);
        }

        @Override
        protected void updateMessage() {
            if (this.text != null) {
                this.setMessage(Component.translatable(this.text, this.percent()));
            }
        }

        @Override
        protected void applyValue() {
            int t = this.percent();
            if (t != this.sent) {
                this.sent = t;
                DeskScreen.this.send(this.action, t);
            }
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.held = true;
            super.onClick(mouseX, mouseY);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            this.held = false;
            super.onRelease(mouseX, mouseY);
        }
    }

    private class StartButton extends Button {
        StartButton(int x, int y, int w, int h) {
            super(x, y, w, h, DeskBlockEntity.KeyPos.START.label(), b -> {}, DEFAULT_NARRATION);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            DeskScreen.this.startHeld = true;
            DeskScreen.this.startTicks = 0;
            DeskScreen.this.send(0, DeskBlockEntity.KeyPos.START.ordinal());
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            DeskScreen.this.startHeld = false;
        }
    }
}
