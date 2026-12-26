package dev.enginestransmission.client;

import dev.enginestransmission.trolley.Fitting;
import dev.enginestransmission.trolley.FittingBlock;
import dev.enginestransmission.trolley.FittingItem;
import dev.enginestransmission.trolley.FittingLayout;
import dev.enginestransmission.trolley.LineAnchor;
import dev.enginestransmission.trolley.SupportBlock;
import dev.enginestransmission.trolley.Frame;
import java.util.List;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class FittingPreview {
    private static final int GOOD = 6866310;
    private static final int BAD = 12937327;

    private FittingPreview() {
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.screen == null && mc.hitResult instanceof BlockHitResult hit && hit.getType() != Type.MISS) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = mc.player.getItemInHand(hand);
                if (stack.getItem() instanceof FittingItem item) {
                    BlockPlaceContext ctx = item.spot(new BlockPlaceContext(mc.player, hand, stack, hit));
                    if (!ctx.canPlace()) {
                        return;
                    }

                    FittingBlock block = (FittingBlock)item.getBlock();
                    BlockPos at = ctx.getClickedPos();
                    Fitting f = block.placement(ctx);
                    int colour = FittingBlock.fits(mc.level, f, List.of(at)) ? 6866310 : 12937327;
                    Outliner.getInstance().showCluster("et_fitting", f.places()).colored(colour).disableLineNormals().lineWidth(0.03125F);
                    FittingLayout layout = f.layout();
                    Frame frame = f.frame();

                    for (int i = 0; i < layout.rails.size(); i++) {
                        List<Vec3> path = layout.path(layout.rails.get(i));

                        for (int k = 1; k < path.size(); k++) {
                            Outliner.getInstance()
                                .showLine("et_fitting" + i + "_" + k, frame.world(path.get(k - 1)), frame.world(path.get(k)))
                                .colored(colour)
                                .disableLineNormals()
                                .lineWidth(0.0625F);
                        }
                    }

                    if (block instanceof SupportBlock) {
                        LineAnchor a = LineAnchor.find(mc.level, f.master(), f.angle());
                        if (a != null) {
                            Vec3 corner = Vec3.atLowerCornerOf(f.master());
                            Vec3 from = a.kind() == LineAnchor.Kind.CEILING ? new Vec3(0.5, LineAnchor.LOW, 0.5) : new Vec3(0.5, a.to().y, 0.5);
                            Outliner.getInstance()
                                .showLine("et_fitting_arm", corner.add(from), corner.add(a.to()))
                                .colored(colour)
                                .disableLineNormals()
                                .lineWidth(0.0625F);
                        }
                    }

                    return;
                }
            }
        }
    }
}
