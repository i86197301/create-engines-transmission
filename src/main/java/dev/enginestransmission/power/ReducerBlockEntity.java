package dev.enginestransmission.power;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One turn of Create at the back is 60 of the mod's own at the front, and it works both ways. Turned by Create, it turns the line and puts on
 * Create as stress what the line needs. Turned by the line, it is a source for Create and puts on the line what Create needs.
 */
public class ReducerBlockEntity extends GeneratingKineticBlockEntity implements LineDriver {
    private final LineEnd line = new LineEnd();
    private float appliedLoad = -1.0F;
    private float appliedSpeed;
    /** What it gives to Create while the line turns it: RPM of Create and stress units. */
    private float outSpeed;
    private float outCapacity;
    /** The speed of the shaft at the front, whoever turns it. */
    private float frontRpm;
    private int cooldown;

    public ReducerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Direction out() {
        return this.getBlockState().getValue(ReducerBlock.FACING);
    }

    @Override
    public float lineRpm(Direction out, boolean meant) {
        return out == this.out() && this.outSpeed == 0.0F ? (meant ? this.getTheoreticalSpeed() : this.getSpeed()) * TurningBlockEntity.PER_CREATE : 0.0F;
    }

    @Override
    public float lineSpare(Direction out) {
        return out == this.out() && this.outSpeed == 0.0F && LineDriver.hasRealSource(this)
            ? Math.max(0.0F, this.capacity - this.stress + this.line.taken())
            : -1.0F;
    }

    /** Several reducers may turn the same network: each carries its share. */
    @Override
    public float lineTaken(Direction out) {
        return out == this.out() && this.outSpeed != 0.0F && !this.overStressed && this.capacity > 0.0F
            ? this.stress * Math.min(1.0F, this.outCapacity / this.capacity)
            : 0.0F;
    }

    @Override
    public float getGeneratedSpeed() {
        return this.outSpeed;
    }

    @Override
    public float calculateAddedStressCapacity() {
        this.lastCapacityProvided = this.outSpeed == 0.0F ? 0.0F : this.outCapacity / Math.abs(this.outSpeed);
        return this.lastCapacityProvided;
    }

    /** Whether the line should turn Create here, and how fast. */
    private void turnCreate() {
        LineDriver far = this.line.far();
        Direction there = this.out().getOpposite();
        float spare = far == null || LineDriver.hasRealSource(this) ? -1.0F : far.lineSpare(there);
        float rpm = spare < 0.0F ? 0.0F : far.lineRpm(there, false);
        float speed = 0.0F;
        if (rpm != 0.0F) {
            int most = AllConfigs.server().kinetics.maxRotationSpeed.get();
            speed = Math.signum(rpm) * Math.clamp(Math.round(Math.abs(rpm) / TurningBlockEntity.PER_CREATE), 1, most);
        }

        if (this.cooldown > 0) {
            this.cooldown--;
        }

        if (speed != this.outSpeed) {
            boolean stop = speed == 0.0F || this.outSpeed != 0.0F && Math.signum(speed) != Math.signum(this.outSpeed);
            if (stop) {
                if (this.outSpeed != 0.0F) {
                    this.give(0.0F, 0.0F);
                    this.cooldown = 20;
                }
            } else if (this.cooldown == 0) {
                this.give(speed, spare);
                this.cooldown = 5;
            }
        } else if (this.outSpeed != 0.0F && Math.abs(spare - this.outCapacity) > Math.max(1.0F, 0.005F * this.outCapacity)) {
            this.outCapacity = spare;
            if (this.hasNetwork()) {
                this.notifyStressCapacityChange(this.calculateAddedStressCapacity());
            }

            this.sendData();
        }

        float front = this.outSpeed != 0.0F ? rpm : this.line.rpm();
        if (front != this.frontRpm) {
            this.frontRpm = front;
            this.sendData();
        }
    }

    private void give(float speed, float capacity) {
        this.outSpeed = speed;
        this.outCapacity = capacity;
        this.updateGeneratedRotation();
        this.setChanged();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && !this.level.isClientSide) {
            boolean changed = this.line.tick(this, this.out());
            // Just loaded, it does not know yet what is at the other end.
            if (this.line.looked()) {
                this.turnCreate();
            }

            if (changed) {
                this.setChanged();
                this.sendData();
            }

            if (this.appliedLoad != this.line.load() || this.appliedSpeed != this.getTheoreticalSpeed()) {
                this.appliedLoad = this.line.load();
                this.appliedSpeed = this.getTheoreticalSpeed();
                if (this.hasNetwork()) {
                    this.getOrCreateNetwork().updateStressFor(this, this.calculateStressApplied());
                }
            }
        }
    }

    @Override
    public float calculateStressApplied() {
        float speed = Math.abs(this.getTheoreticalSpeed());
        this.lastStressApplied = speed == 0.0F ? 0.0F : this.line.load() / speed;
        return this.lastStressApplied;
    }

    public float frontRpm() {
        return this.frontRpm;
    }

    /** How far the shaft at the front is turned, degrees. */
    public float angle() {
        return TurningBlockEntity.angle(this.frontRpm);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));
        tooltip.add(PowerShaftBlockEntity.speed(this.frontRpm));
        tooltip.add(
            Component.literal("    ")
                .append(
                    this.outSpeed != 0.0F
                        ? Component.translatable("create_engines_transmission.goggles.reducer_gives", String.format("%,d", Math.round(this.outCapacity)))
                        : Component.translatable(
                            "create_engines_transmission.goggles.reducer_load", String.format("%,d", Math.round(this.line.load())), this.line.parts()
                        )
                )
                .withStyle(ChatFormatting.GRAY)
        );
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Load", this.line.load());
        tag.putInt("Parts", this.line.parts());
        if (clientPacket) {
            tag.putFloat("LineRpm", this.frontRpm);
        }

        tag.putFloat("OutSpeed", this.outSpeed);
        tag.putFloat("OutCapacity", this.outCapacity);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.line.show(tag.getFloat("Load"), 0.0F, tag.getInt("Parts"));
        this.outSpeed = tag.getFloat("OutSpeed");
        this.outCapacity = tag.getFloat("OutCapacity");
        if (clientPacket) {
            this.frontRpm = tag.getFloat("LineRpm");
        }
    }
}
