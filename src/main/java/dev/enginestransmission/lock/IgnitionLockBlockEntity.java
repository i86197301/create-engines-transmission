package dev.enginestransmission.lock;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.electric.Wiring;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class IgnitionLockBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public final IgnitionSwitch lock = new IgnitionSwitch(() -> {
        this.setChanged();
        this.sendData();
    });
    private ListTag ends = new ListTag();

    public IgnitionLockBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null) {
            if (this.level.isClientSide) {
                this.lock.clientTick();
            } else {
                this.lock.tick(this.level, this.worldPosition);
                if (this.level.getGameTime() % 20L == (this.worldPosition.asLong() & 15L) && this.level instanceof ServerLevel sl) {
                    InfrastructureSavedData sd = InfrastructureSavedData.load(sl);
                    ListTag now = new ListTag();

                    for (int n = 0; n < 4; n++) {
                        List<Component> list = new ArrayList<>();

                        for (InWorldNode o : Wiring.farEnds(this.level, sd, new InWorldNode(n, this.worldPosition))) {
                            list.add(Wiring.describe(this.level, o));
                        }

                        now.add(Wiring.toTag(list, this.level.registryAccess()));
                    }

                    if (!now.equals(this.ends)) {
                        this.ends = now;
                        this.sendData();
                    }
                }
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("    ").append(this.lock.describe()).withStyle(this.lock.ignition() ? ChatFormatting.GREEN : ChatFormatting.GRAY));

        for (int n = 0; n < 4 && n < this.ends.size() && this.level != null; n++) {
            MutableComponent line = Component.literal("    ").append(DeskBlock.Contact.byId(n).label()).append(": ");
            List<Component> to = Wiring.fromTag(this.ends.getList(n), this.level.registryAccess());
            if (to.isEmpty()) {
                line.append(Component.translatable("create_engines_transmission.desk.screen.not_connected").withStyle(ChatFormatting.DARK_GRAY));
            }

            for (int i = 0; i < to.size(); i++) {
                line.append(i > 0 ? ", " : "").append(to.get(i).copy().withStyle(ChatFormatting.AQUA));
            }

            tooltip.add(line.withStyle(ChatFormatting.GRAY));
        }

        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.lock.write(tag, clientPacket);
        if (clientPacket) {
            tag.put("Ends", this.ends);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.lock.read(tag);
        if (clientPacket && tag.get("Ends") instanceof ListTag l) {
            this.ends = l;
        }
    }
}
