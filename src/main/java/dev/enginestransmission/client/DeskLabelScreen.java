package dev.enginestransmission.client;

import dev.enginestransmission.desk.DeskPayload;
import dev.enginestransmission.desk.Placed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class DeskLabelScreen extends Screen {
    private final BlockPos pos;
    private final int slot;
    private final String was;
    @Nullable
    private final Screen parent;
    private EditBox box;

    DeskLabelScreen(BlockPos pos, Placed p, @Nullable Screen parent) {
        super(Component.translatable("create_engines_transmission.desk.label.title"));
        this.pos = pos;
        this.slot = p.slot;
        this.was = p.label();
        this.parent = parent;
    }

    public static void open(BlockPos pos, Placed p) {
        Minecraft.getInstance().setScreen(new DeskLabelScreen(pos, p, null));
    }

    @Override
    protected void init() {
        String text = this.box == null ? this.was : this.box.getValue();
        this.box = new EditBox(this.font, this.width / 2 - 100, this.height / 2 - 12, 200, 20, this.title);
        this.box.setMaxLength(24);
        this.box.setValue(text);
        this.box.setHint(Component.translatable("create_engines_transmission.desk.label.hint"));
        this.addRenderableWidget(this.box);
        this.setInitialFocus(this.box);
        this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, b -> this.save()).bounds(this.width / 2 - 100, this.height / 2 + 14, 200, 20).build()
        );
    }

    private void save() {
        PacketDistributor.sendToServer(new DeskPayload.Label(this.pos, this.slot, this.box.getValue()));
        this.onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key != 257 && key != 335) {
            return super.keyPressed(key, scan, modifiers);
        }

        this.save();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        g.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 28, -1523600);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
