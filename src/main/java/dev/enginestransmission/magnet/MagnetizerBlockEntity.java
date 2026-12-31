package dev.enginestransmission.magnet;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.foundation.SendSparkPacket;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.registry.ETRecipes;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class MagnetizerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** Ticks from one impulse to the next. */
    private static final int PAUSE = 10;
    private int pause;
    /** Joules for one item of what lies below, 0 if there is nothing to magnetize. */
    private double need;
    private long needSeen;
    private int capacitors;
    private double volts;
    private double stored;
    private double shownNeed;

    public MagnetizerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(
            new BeltProcessingBehaviour(this)
                .whenItemEnters((item, handler) -> this.recipe(item.stack) == null ? ProcessingResult.PASS : ProcessingResult.HOLD)
                .whileItemHeld(this::held)
        );
    }

    @Nullable
    private MagnetizingRecipe recipe(ItemStack stack) {
        return this.level == null || stack.isEmpty()
            ? null
            : this.level.getRecipeManager().getRecipeFor(ETRecipes.MAGNETIZING.get(), new SingleRecipeInput(stack), this.level).map(RecipeHolder::value).orElse(null);
    }

    @Nullable
    private MagnetizerDevice device() {
        return this.level instanceof ServerLevel sl ? DevicesSavedData.load(sl).getDevice(this.worldPosition, MagnetizerDevice.class) : null;
    }

    private ProcessingResult held(TransportedItemStack item, TransportedItemStackHandlerBehaviour handler) {
        MagnetizingRecipe r = this.recipe(item.stack);
        if (r == null) {
            return ProcessingResult.PASS;
        }

        MagnetizerDevice d = this.device();
        if (d == null) {
            return ProcessingResult.HOLD;
        }

        this.need = r.energy();
        this.needSeen = this.level.getGameTime();
        int paid = Math.min(item.stack.getCount(), (int)Math.floor(d.takePaid() / r.energy() + 1.0E-6));
        if (paid > 0) {
            this.pause = PAUSE;
            this.magnetize(r, paid, item, handler);
        } else if (this.pause == 0) {
            // As many at once as there is energy for.
            int many = (int)Math.min(item.stack.getCount(), Math.floor(d.stored() / r.energy()));
            if (many > 0) {
                d.ask(many * r.energy());
            }
        }

        return ProcessingResult.HOLD;
    }

    private void magnetize(MagnetizingRecipe r, int count, TransportedItemStack item, TransportedItemStackHandlerBehaviour handler) {
        Vec3 at = handler.getWorldPositionOf(item);
        List<TransportedItemStack> made = new ArrayList<>();
        int all = r.result().getCount() * count;

        while (all > 0) {
            TransportedItemStack one = item.copy();
            one.stack = r.result().copyWithCount(Math.min(all, r.result().getMaxStackSize()));
            one.locked = true;
            made.add(one);
            all -= one.stack.getCount();
        }

        TransportedItemStack left = item.copy();
        left.stack.shrink(count);
        handler.handleProcessingOnItem(
            item, left.stack.isEmpty() ? TransportedResult.convertTo(made) : TransportedResult.convertToAndLeaveHeld(made, left)
        );
        ServerLevel sl = (ServerLevel)this.level;
        CatnipServices.NETWORK.sendToClientsAround(sl, at, 40.0, new SendSparkPacket(at.add(0.0, 0.3, 0.0), SendSparkPacket.SparkSize.MEDIUM));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.25, at.z, 24, 0.25, 0.15, 0.25, 0.1);
        sl.playSound((Player)null, this.worldPosition, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.5F, 1.7F);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.pause > 0) {
            this.pause--;
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        MagnetizerDevice d = this.device();
        if (d != null) {
            if (this.level.getGameTime() - this.needSeen > 5L) {
                this.need = 0.0;
            }

            if (d.capacitors() != this.capacitors
                || this.need != this.shownNeed
                || Math.abs(d.volts() - this.volts) > 0.5
                || Math.abs(d.stored() - this.stored) > 0.002 * Math.max(500.0, this.stored)) {
                this.capacitors = d.capacitors();
                this.volts = d.volts();
                this.stored = d.stored();
                this.shownNeed = this.need;
                this.sendData();
            }
        }
    }

    private static String kj(double joules) {
        return String.format(joules < 100000.0 ? "%.1f" : "%.0f", joules / 1000.0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String k = "create_engines_transmission.goggles.";
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));
        if (this.capacitors == 0) {
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "no_capacitor")).withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable(k + "capacitors", this.capacitors, String.format("%.0f", this.volts)))
                    .withStyle(ChatFormatting.GRAY)
            );
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "charge", kj(this.stored))).withStyle(ChatFormatting.AQUA));
        }

        if (this.shownNeed > 0.0) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable(k + "charge_need", kj(this.shownNeed)))
                    .withStyle(this.stored >= this.shownNeed ? ChatFormatting.GREEN : ChatFormatting.GOLD)
            );
        }

        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Capacitors", this.capacitors);
            tag.putDouble("ShownVolts", this.volts);
            tag.putDouble("Stored", this.stored);
            tag.putDouble("Need", this.shownNeed);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            this.capacitors = tag.getInt("Capacitors");
            this.volts = tag.getDouble("ShownVolts");
            this.stored = tag.getDouble("Stored");
            this.shownNeed = tag.getDouble("Need");
        }
    }
}
