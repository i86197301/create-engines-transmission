package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.content.wire.WireAttachment;
import com.george_vi.electroenergetics.content.wire.WireAttachmentType;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.enginestransmission.client.TensionRenderer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A wire with one of these on it does not sag. */
public class TautAttachment extends WireAttachmentType {
    private final Supplier<? extends Item> item;
    final boolean cable;

    TautAttachment(Supplier<? extends Item> item, boolean cable) {
        this.item = item;
        this.cable = cable;
    }

    @Override
    public float getWidth(WireAttachment attachment) {
        return this.cable ? 0.5F : 1.0F;
    }

    @Override
    public float getHeight(WireAttachment attachment) {
        return 0.25F;
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, WireAttachment attachment, Vec3 pos, int light, float pitch) {
        TensionRenderer.onWire(this.cable, pose, buffer, light, pitch);
    }

    @Override
    public List<ItemStack> getDrops(WireAttachment attachment, Level level) {
        return List.of(new ItemStack(this.item.get()));
    }

    @Override
    public List<ItemStack> getItemRequirements(WireAttachment attachment) {
        return List.of(new ItemStack(this.item.get()));
    }
}
