package dev.enginestransmission.client;

import com.george_vi.electroenergetics.CEEDataComponents;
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
    private static WireRun.Plan plan;
    private static Object planFor;
    private static int age;

    private WirePreview() {
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
            && mc.level != null
            && mc.screen == null
            && mc.player.isShiftKeyDown()
            && mc.hitResult instanceof BlockHitResult hit
            && hit.getType() != Type.MISS) {
            ItemStack stack = mc.player.getMainHandItem();
            WireType type = WireRun.type(stack);
            if (type != null) {
                Vec3 h = hit.getLocation().scale(12.0);
                Object now = List.of(
                    hit.getBlockPos(),
                    hit.getDirection(),
                    (int)Math.floor(h.x),
                    (int)Math.floor(h.y),
                    (int)Math.floor(h.z),
                    String.valueOf(stack.get(CEEDataComponents.SELECTED_NODE)),
                    type
                );
                if (!now.equals(planFor) || ++age > 10) {
                    plan = WireRun.plan(mc.level, stack, type, hit);
                    planFor = now;
                    age = 0;
                }

                if (!"same".equals(plan.problem())) {
                    int spools = plan.spools(type);
                    boolean enough = mc.player.isCreative() || stack.getCount() >= spools;
                    int colour = plan.problem() == null && enough ? 6866310 : 12937327;
                    List<Vec3> points = plan.points();

                    for (int i = 0; i < points.size(); i++) {
                        Outliner.getInstance()
                            .showAABB("et_wire_clip" + i, AABB.ofSize(points.get(i), 0.17, 0.17, 0.17))
                            .colored(colour)
                            .disableLineNormals()
                            .lineWidth(0.020833334F);
                        if (i > 0) {
                            Outliner.getInstance()
                                .showLine("et_wire" + i, points.get(i - 1), points.get(i))
                                .colored(colour)
                                .disableLineNormals()
                                .lineWidth(0.0625F);
                        }
                    }

                    if (plan.problem() != null) {
                        say(Component.translatable("create_engines_transmission.wire." + plan.problem()).withStyle(ChatFormatting.RED));
                    } else if (!enough) {
                        say(Component.translatable("create_engines_transmission.wire.spools", spools).withStyle(ChatFormatting.RED));
                    } else if (spools > 1) {
                        say(Component.translatable("create_engines_transmission.wire.takes", spools));
                    }
                }
            }
        } else {
            planFor = null;
        }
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
