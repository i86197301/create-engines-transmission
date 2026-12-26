package dev.enginestransmission.panel;

import com.george_vi.electroenergetics.content.electrical_panel.attachments.MCBItem;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.util.Reach;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class BreakerPanelBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, MenuProvider {
    private PanelState local = new PanelState();
    private final List<List<Component>> wiring = new ArrayList<>();
    private String sentWiring = "";

    public BreakerPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);

        for (int i = 0; i < 12; i++) {
            this.wiring.add(List.of());
        }

        this.setLazyTickRate(10);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    PanelState localState() {
        return this.local;
    }

    public PanelState state() {
        if (this.level instanceof ServerLevel sl) {
            BreakerPanelDevice d = DevicesSavedData.load(sl).getDevice(this.worldPosition, BreakerPanelDevice.class);
            if (d != null && d.state != this.local) {
                if (d.state.isEmpty() && !this.local.isEmpty()) {
                    d.state = this.local;
                } else {
                    this.local = d.state;
                }
            }
        }

        return this.local;
    }

    public List<Component> wiring(int node) {
        return node >= 0 && node < this.wiring.size() ? this.wiring.get(node) : List.of();
    }

    public void toggle(int k) {
        PanelState s = this.state();
        if (s.modules[k].present()) {
            boolean close = !s.modules[k].closed;
            s.setGroup(k, close);
            BreakerPanelBlock.playSwitch(this.level, this.worldPosition, close);
            this.changed(false);
        }
    }

    public void toggleLink(int k) {
        PanelState s = this.state();
        if (k >= 0 && k < 3) {
            if (s.modules[k].linkRight) {
                s.unlink(k);
            } else {
                s.link(k);
            }

            this.changed(false);
        }
    }

    public void cycleBus(int k) {
        PanelState.Module m = this.state().modules[k];
        if (m.present()) {
            m.bus = (m.bus + 1) % PanelState.BUS.length;
            this.state().dirty = true;
            this.changed(false);
        }
    }

    void changed(boolean nodes) {
        this.setChanged();
        this.sendData();
        this.state().dirty = false;
        if (nodes && this.level instanceof ServerLevel sl && this.getBlockState().getBlock() instanceof BreakerPanelBlock b) {
            b.ensureNodesExist(sl, this.worldPosition, this.getBlockState());
            this.findWiring();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && !this.level.isClientSide && this.state().dirty) {
            this.changed(false);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (this.level != null && !this.level.isClientSide) {
            this.findWiring();
        }
    }

    private void findWiring() {
        if (this.level instanceof ServerLevel sl) {
            InfrastructureSavedData var8 = InfrastructureSavedData.load(sl);
            StringBuilder key = new StringBuilder();

            for (int n = 0; n < 12; n++) {
                List<Component> ends = new ArrayList<>();

                for (InWorldNode o : Wiring.farEnds(this.level, var8, new InWorldNode(n, this.worldPosition))) {
                    ends.add(Wiring.describe(this.level, o));
                }

                this.wiring.set(n, ends);

                for (Component c : ends) {
                    key.append(n).append(c.getString()).append('|');
                }
            }

            if (!key.toString().equals(this.sentWiring)) {
                this.sentWiring = key.toString();
                this.sendData();
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.state().write(tag, registries, clientPacket);
        if (clientPacket) {
            ListTag l = new ListTag();

            for (List<Component> w : this.wiring) {
                l.add(Wiring.toTag(w, registries));
            }

            tag.put("Wiring", l);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.local.read(tag, registries, clientPacket);
        if (clientPacket && tag.contains("Wiring")) {
            ListTag l = tag.getList("Wiring", 9);

            for (int n = 0; n < 12; n++) {
                this.wiring.set(n, Wiring.fromTag(Wiring.listOf(l, n), registries));
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new BreakerPanelMenu(id, inv, this);
    }

    public Container modules() {
        return new Container() {
            @Override
            public int getContainerSize() {
                return 4;
            }

            @Override
            public boolean isEmpty() {
                for (PanelState.Module m : BreakerPanelBlockEntity.this.state().modules) {
                    if (m.present()) {
                        return false;
                    }
                }

                return true;
            }

            @Override
            public ItemStack getItem(int k) {
                return BreakerPanelBlockEntity.this.state().modules[k].stack;
            }

            @Override
            public ItemStack removeItem(int k, int count) {
                if (count > 0 && BreakerPanelBlockEntity.this.state().modules[k].present()) {
                    ItemStack out = BreakerPanelBlockEntity.this.state().remove(k);
                    BreakerPanelBlockEntity.this.changed(true);
                    return out;
                } else {
                    return ItemStack.EMPTY;
                }
            }

            @Override
            public ItemStack removeItemNoUpdate(int k) {
                return BreakerPanelBlockEntity.this.state().modules[k].present() ? BreakerPanelBlockEntity.this.state().remove(k) : ItemStack.EMPTY;
            }

            @Override
            public void setItem(int k, ItemStack stack) {
                if (stack.isEmpty()) {
                    if (BreakerPanelBlockEntity.this.state().modules[k].present()) {
                        BreakerPanelBlockEntity.this.state().remove(k);
                    }
                } else {
                    BreakerPanelBlockEntity.this.state().insert(k, stack);
                }

                BreakerPanelBlockEntity.this.changed(true);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean canPlaceItem(int k, ItemStack stack) {
                return stack.getItem() instanceof MCBItem;
            }

            @Override
            public void setChanged() {
                BreakerPanelBlockEntity.this.setChanged();
            }

            @Override
            public boolean stillValid(Player player) {
                return !BreakerPanelBlockEntity.this.isRemoved() && Reach.sqr(player, BreakerPanelBlockEntity.this.worldPosition) <= 64.0;
            }

            @Override
            public void clearContent() {
                for (int k = 0; k < 4; k++) {
                    if (BreakerPanelBlockEntity.this.state().modules[k].present()) {
                        BreakerPanelBlockEntity.this.state().remove(k);
                    }
                }

                BreakerPanelBlockEntity.this.changed(true);
            }
        };
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()).withStyle(ChatFormatting.WHITE));
        PanelState s = this.local;
        boolean any = false;

        for (int k = 0; k < 4; k++) {
            PanelState.Module m = s.modules[k];
            if (m.present()) {
                any = true;
                int g = s.groupSize(k);
                tooltip.add(
                    Component.literal("     ")
                        .append(
                            Component.translatable(
                                "create_engines_transmission.panel.goggles.module",
                                k + 1,
                                m.amps,
                                g,
                                Component.translatable("create_engines_transmission.panel." + (m.closed ? "on" : "off")),
                                String.format("%.1f", m.current),
                                PanelState.BUS[m.bus]
                            )
                        )
                        .withStyle(m.closed ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                );
            }
        }

        if (!any) {
            tooltip.add(Component.literal("     ").append(Component.translatable("create_engines_transmission.panel.empty")).withStyle(ChatFormatting.GRAY));
        }

        return true;
    }
}
