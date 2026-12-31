package dev.enginestransmission.client;

import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import dev.enginestransmission.wire.WireClipBlockEntity;
import dev.enginestransmission.wire.WireClipBlock;
import com.george_vi.electroenergetics.simulation.WireType;
import dev.enginestransmission.wire.WireRun;
import java.util.List;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "create_engines_transmission", value = Dist.CLIENT)
public final class WirePreview {
    private static final int GOOD = 6866310;
    private static final int BAD = 12937327;
    private static final int HERE = 0xFFFFFF;
    private static final int AROUND = 4;

    private WirePreview() {
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.screen == null && mc.hitResult instanceof BlockHitResult hit && hit.getType() != Type.MISS) {
            if (WireClipBlock.shows(mc.player)) {
                fastenings(mc.level, hit.getBlockPos());
            }

            ItemStack stack = mc.player.getMainHandItem();
            WireType type = mc.player.isShiftKeyDown() ? WireRun.type(stack) : null;
            if (type != null) {
                WireRun.Plan plan = WireRun.plan(mc.level, stack, type, hit);
                if (!"same".equals(plan.problem())) {
                    int colour = plan.problem() == null ? GOOD : BAD;
                    List<Vec3> points = plan.points();

                    for (int i = 0; i < points.size(); i++) {
                        box("et_wire_end" + i, points.get(i), 0.17, colour);
                    }

                    if (points.size() > 1) {
                        Outliner.getInstance()
                            .showLine("et_wire", points.get(0), points.get(1))
                            .colored(colour)
                            .disableLineNormals()
                            .lineWidth(0.0625F);
                    }

                    if (plan.problem() != null) {
                        say(Component.translatable("create_engines_transmission.wire." + plan.problem()).withStyle(ChatFormatting.RED));
                    }
                }
            }
        }
    }

    /** Where wires are fastened near the place one looks at. */
    private static void fastenings(Level level, BlockPos middle) {
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-AROUND, -AROUND, -AROUND), middle.offset(AROUND, AROUND, AROUND))) {
            if (level.getBlockState(p).getBlock() instanceof WireClipBlock && level.getBlockEntity(p) instanceof WireClipBlockEntity be) {
                be.points().forEach((id, at) -> box("et_wire_at" + p.asLong() + "_" + id, at.at().add(Vec3.atLowerCornerOf(p)), 0.2, HERE));
            }
        }
    }

    private static void box(String key, Vec3 at, double size, int colour) {
        Outliner.getInstance().showAABB(key, AABB.ofSize(at, size, size, size)).colored(colour).disableLineNormals().lineWidth(0.020833334F);
    }

    private static void say(Component c) {
        Minecraft.getInstance().player.displayClientMessage(c, true);
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (WireRun.type(event.getItemStack()) != null) {
            event.getToolTip().add(Component.translatable("create_engines_transmission.wire.tooltip").withStyle(ChatFormatting.GRAY));
        }
    }
}
