package dev.enginestransmission.compat.offroad;

import com.simibubi.create.content.contraptions.actors.roller.RollerBlockItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public class MountItem extends RollerBlockItem {
    private static final String KEY = "create_engines_transmission.";
    private final String tooltip;

    /** tooltip: which lines tell what it does, two of them: this name and the same with a 2. */
    public MountItem(Block block, String tooltip) {
        super(block, new Properties());
        this.tooltip = KEY + tooltip;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(this.tooltip).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(this.tooltip + "2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
