package dev.enginestransmission.panel;

import com.george_vi.electroenergetics.content.electrical_panel.attachments.MCBItem;
import dev.enginestransmission.registry.ETMenus;
import dev.enginestransmission.util.Reach;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class BreakerPanelMenu extends AbstractContainerMenu {
    public static final int TOP = 104;
    public static final int COL = 40;
    public static final int COL_X = 9;
    public static final int SLOT_Y = 44;
    public final BlockPos pos;
    private final Container modules;
    private final Player player;

    public BreakerPanelMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(4), buf.readBlockPos());
    }

    public BreakerPanelMenu(int id, Inventory inv, BreakerPanelBlockEntity be) {
        this(id, inv, be.modules(), be.getBlockPos());
    }

    private BreakerPanelMenu(int id, Inventory inv, Container modules, BlockPos pos) {
        super(ETMenus.BREAKER_PANEL.get(), id);
        this.pos = pos;
        this.modules = modules;
        this.player = inv.player;

        for (int k = 0; k < 4; k++) {
            this.addSlot(new Slot(modules, k, 9 + k * 40 + 11, 44) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof MCBItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        int y0 = 122;

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, y0 + r * 18));
            }
        }

        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(inv, c, 8 + c * 18, y0 + 58));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player.level().getBlockEntity(this.pos) instanceof BreakerPanelBlockEntity be)) {
            return false;
        } else {
            if (id >= 0 && id < 4) {
                be.toggle(id);
            } else if (id >= 10 && id < 13) {
                be.toggleLink(id - 10);
            } else {
                if (id < 20 || id >= 24) {
                    return false;
                }

                be.cycleBus(id - 20);
            }

            return true;
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 4) {
            if (!this.moveItemStackTo(stack, 4, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!(stack.getItem() instanceof MCBItem) || !this.moveItemStackTo(stack, 0, 4, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(this.pos) instanceof BreakerPanelBlockEntity && Reach.sqr(player, this.pos) <= 64.0;
    }

    public BreakerPanelBlockEntity blockEntity() {
        return this.player.level().getBlockEntity(this.pos) instanceof BreakerPanelBlockEntity be ? be : null;
    }
}
