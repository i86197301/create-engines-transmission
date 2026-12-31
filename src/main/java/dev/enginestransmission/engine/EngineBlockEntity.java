package dev.enginestransmission.engine;

import dev.enginestransmission.ETConfig;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.enginestransmission.client.EngineSound;
import dev.enginestransmission.fuel.EngineFuel;
import dev.enginestransmission.fuel.Fuels;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

public class EngineBlockEntity extends GeneratingKineticBlockEntity {
    private static final int STOP_DELAY = 20;
    private static final int CHANGE_COOLDOWN = 40;
    private static final int START_FUEL = 10;
    private static final int MAX_GROUP = 16;
    public final FluidTank tank;
    private float fuelDebt;
    private float runSpeed;
    private float runCapacity;
    private int emptyTicks;
    private boolean fueled;
    private int cooldown;
    public static final double MIN_VOLTS = 18.0;
    private static final double HOLD_VOLTS = 6.0;
    private static final int CRANK_TICKS = 20;
    private static final double CRANK_WATTS = 1500.0;
    private static final double MAX_CRANK_AMPS = 100.0;
    public static final double IGNITION_WATTS = 20.0;
    public static final double SOLENOID_WATTS = 30.0;
    private double starterVolts;
    private double starterAmps;
    private double solenoidVolts;
    private double ignitionVolts;
    private double nominalVolts = 24.0;
    private long starterTime = -100L;
    private boolean running;
    private boolean armed = true;
    private boolean cranking;
    private int crankTicks;
    private int offTicks;
    private int stressTicks;
    private static final int NO_CABLE_DELAY = 20;
    private float throttle = 1.0F;
    private boolean back;
    private float groupThrottle = 1.0F;
    private boolean groupBack;
    private int noCableTicks = 20;
    private float runBase;
    private long throttleTime = -100L;
    public final EngineMounts mounts = new EngineMounts(this);
    private Fluid cachedFluid;
    @Nullable
    private EngineFuel cachedFuel;
    private Object sound;
    private int turbine;

    /** What the desk on the other end of the control cable wants: how much gas and whether to turn backwards. */
    public void setThrottle(float t, boolean back, long time) {
        this.throttle = t;
        this.back = back;
        this.throttleTime = time;
    }

    public EngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        int capacity = state.getBlock() instanceof EngineBlock b ? b.type.tankCapacity() : 1000;
        this.tank = new FluidTank(capacity, this::isFuel) {
            @Override
            protected void onContentsChanged() {
                EngineBlockEntity.this.setChanged();
                EngineBlockEntity.this.sendData();
            }
        };
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public EngineType engineType() {
        return ((EngineBlock)this.getBlockState().getBlock()).type;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (this.level != null && this.level.isClientSide) {
            this.sound = EngineSound.stop(this.sound);
        }
    }

    public boolean isController() {
        return this.getBlockState().getBlock() instanceof EngineBlock b && b.isController(this.getBlockState());
    }

    @Nullable
    public EngineBlockEntity controller() {
        if (this.isController()) {
            return this;
        } else if (this.level != null && this.getBlockState().getBlock() instanceof EngineBlock b) {
            return this.level.getBlockEntity(b.controllerPos(this.getBlockState(), this.worldPosition)) instanceof EngineBlockEntity e && e.isController()
                ? e
                : null;
        } else {
            return null;
        }
    }

    @Nullable
    public EngineBlockEntity front() {
        if (this.level == null) {
            return null;
        }

        BlockPos p = EngineBlock.frontPos(this.getBlockState(), this.worldPosition);
        return this.level.isLoaded(p) && this.level.getBlockEntity(p) instanceof EngineBlockEntity e ? e : null;
    }

    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        EngineBlockEntity c = this.controller();
        return c == null ? null : c.tank;
    }

    public List<EngineBlockEntity> group() {
        List<EngineBlockEntity> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<EngineBlockEntity> todo = new ArrayDeque<>();
        out.add(this);
        seen.add(this.worldPosition);
        todo.add(this);

        while (!todo.isEmpty() && out.size() < 16) {
            EngineBlockEntity c = todo.poll();
            BlockState cs = c.getBlockState();
            Direction facing = cs.getValue(EngineBlock.FACING);
            BlockPos front = EngineBlock.frontPos(cs, c.worldPosition);

            for (int end = 0; end < 2; end++) {
                Direction out1 = end == 0 ? facing : facing.getOpposite();
                BlockPos np = (end == 0 ? front : c.worldPosition).relative(out1);
                if (this.level.isLoaded(np)) {
                    BlockState ns = this.level.getBlockState(np);
                    if (ns.getBlock() instanceof EngineBlock eb && eb.isShaftEnd(ns, out1.getOpposite())) {
                        BlockPos cp = eb.controllerPos(ns, np);
                        if (seen.add(cp) && this.level.getBlockEntity(cp) instanceof EngineBlockEntity e && e.isController()) {
                            out.add(e);
                            todo.add(e);
                        }
                    }
                }
            }
        }

        return out;
    }

    private static EngineBlockEntity master(List<EngineBlockEntity> group) {
        EngineBlockEntity m = group.get(0);

        for (EngineBlockEntity e : group) {
            if (e.worldPosition.asLong() < m.worldPosition.asLong()) {
                m = e;
            }
        }

        return m;
    }

    public static String groupName(List<EngineBlockEntity> group) {
        EngineType first = group.get(0).engineType();
        int cyl = 0;
        boolean same = true;

        for (EngineBlockEntity e : group) {
            cyl += e.engineType().cylinders;
            same &= e.engineType().layout == first.layout;
        }

        return same ? "" + first.layout + cyl : group.size() + " x " + cyl + " cyl";
    }

    /** null = the engine does not burn this. */
    @Nullable
    private EngineFuel fuelOf(Fluid fluid) {
        if (this.level == null) {
            return null;
        }

        if (fluid != this.cachedFluid || this.cachedFuel == null) {
            this.cachedFluid = fluid;
            this.cachedFuel = Fuels.of(this.level, fluid);
        }

        return this.cachedFuel;
    }

    private boolean isFuel(FluidStack stack) {
        return !stack.isEmpty() && this.fuelOf(stack.getFluid()) != null;
    }

    /** 1 to 3, 0 = none. Up to 0.3.1 an engine only knew that it had the turbocharger of Diesel Generators: that one counts as Mk. III now. */
    public int turbine() {
        return !this.getBlockState().getValue(EngineBlock.TURBO) ? 0 : (this.turbine == 0 ? Turbines.MOST : this.turbine);
    }

    void setTurbine(int mk) {
        this.turbine = mk;
        this.setChanged();
        this.sendData();
    }

    /** An engine turns as fast as Create does, up to its limit, and a turbine changes only its power. The mod's own speed begins behind a reducer. */
    private float fullSpeed(EngineFuel fuel) {
        float rpm = this.engineType().maxRpm() * fuel.speed() / 96.0F;
        return Math.min(rpm, AllConfigs.server().kinetics.maxRotationSpeed.get().intValue());
    }

    @Nullable
    private EngineFuel fuelProps() {
        FluidStack fs = this.tank.getFluid();
        return fs.isEmpty() ? null : this.fuelOf(fs.getFluid());
    }

    private static void shareFuel(List<EngineBlockEntity> group) {
        FluidStack kind = FluidStack.EMPTY;

        for (EngineBlockEntity e : group) {
            if (!e.tank.isEmpty() && (kind.isEmpty() || e.tank.getFluidAmount() > kind.getAmount())) {
                kind = e.tank.getFluid();
            }
        }

        if (!kind.isEmpty()) {
            List<EngineBlockEntity> share = new ArrayList<>();
            long total = 0L;
            long capacity = 0L;

            for (EngineBlockEntity e : group) {
                if (e.tank.isEmpty() || FluidStack.isSameFluidSameComponents(e.tank.getFluid(), kind)) {
                    share.add(e);
                    total += e.tank.getFluidAmount();
                    capacity += e.tank.getCapacity();
                }
            }

            if (share.size() >= 2 && capacity != 0L) {
                long given = 0L;

                for (int i = 0; i < share.size(); i++) {
                    EngineBlockEntity e = share.get(i);
                    int amount = i == share.size() - 1 ? (int)(total - given) : (int)(total * e.tank.getCapacity() / capacity);
                    given += amount;
                    if (amount != e.tank.getFluidAmount()) {
                        e.tank.setFluid(amount <= 0 ? FluidStack.EMPTY : kind.copyWithAmount(amount));
                        e.setChanged();
                        e.sendData();
                    }
                }
            }
        }
    }

    public void onStarterPower(double volts, double amps, double solenoid, double ignition) {
        this.starterVolts = volts;
        this.starterAmps = amps;
        this.solenoidVolts = solenoid;
        this.ignitionVolts = ignition;
        this.starterTime = this.level == null ? 0L : this.level.getGameTime();
        if (!this.cranking && Math.abs(volts) > 1.0) {
            this.nominalVolts = Math.abs(volts);
        }

        if (this.starterTime % 10L == 0L) {
            this.sendData();
        }
    }

    public double starterResistance() {
        if (!this.cranking) {
            return 1.0E7;
        }

        double v = Math.max(this.nominalVolts, 12.0);
        return Math.max(v / 100.0, v * v / (1500.0 * this.engineType().fuelScale()));
    }

    public double smallLoadResistance(double watts) {
        double v = Math.max(this.nominalVolts, 12.0);
        return Math.max(1.0, v * v / watts);
    }

    private boolean fresh() {
        return this.level != null && this.level.getGameTime() - this.starterTime <= 5L;
    }

    public boolean ignitionOn() {
        return this.fresh() && this.ignitionVolts >= (!this.cranking && !this.running ? 18.0 : 6.0);
    }

    public boolean startRequested() {
        return this.fresh() && this.solenoidVolts >= (this.cranking ? 6.0 : 18.0);
    }

    public boolean isRunning() {
        return this.running;
    }

    public double starterVolts() {
        if (this.level != null && this.level.isClientSide) {
            return this.starterVolts;
        } else {
            return this.fresh() ? this.starterVolts : 0.0;
        }
    }

    public double ignitionVolts() {
        if (this.level != null && this.level.isClientSide) {
            return this.ignitionVolts;
        } else {
            return this.fresh() ? this.ignitionVolts : 0.0;
        }
    }

    public double starterAmps() {
        if (this.level != null && this.level.isClientSide) {
            return this.starterAmps;
        } else {
            return this.level != null && this.level.getGameTime() - this.starterTime <= 5L ? this.starterAmps : 0.0;
        }
    }

    private boolean updateStarter(List<EngineBlockEntity> group) {
        boolean ign = false;
        boolean start = false;
        boolean fuel = false;
        boolean wasRunning = false;
        boolean wasArmed = true;

        for (EngineBlockEntity e : group) {
            ign |= e.ignitionOn();
            start |= e.startRequested();
            fuel |= e.fueled && e.fuelProps() != null;
            wasRunning |= e.running;
            wasArmed &= e.armed;
        }

        boolean run = wasRunning;
        boolean arm = wasArmed;
        boolean crank = false;
        if (!ign) {
            if (++this.offTicks > 3) {
                run = false;
            }
        } else {
            this.offTicks = 0;
        }

        if (run) {
            this.stressTicks = this.isOverStressed() ? this.stressTicks + 1 : 0;
            if (!fuel || this.stressTicks > 20) {
                run = false;
                arm = false;
                this.stressTicks = 0;
            }
        } else if (start) {
            crank = true;
            arm = true;
            if (ign && fuel && ++this.crankTicks >= 20) {
                run = true;
                crank = false;
            }
        }

        if (!crank) {
            this.crankTicks = 0;
        }

        for (EngineBlockEntity e : group) {
            if (e.running != run || e.armed != arm || e.cranking != crank) {
                e.running = run;
                e.armed = arm;
                e.cranking = crank;
                e.sendData();
            }
        }

        return run;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (this.level != null && !this.level.isClientSide && this.engineType().big) {
            BigCasingBlock.restoreSides(this.level, this.worldPosition, this.getBlockState());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && this.getBlockState().getValue(EngineBlock.CELL) == 0) {
            this.mounts.tick(this.level);
        }

        if (this.level != null && this.level.isClientSide && this.isController()) {
            boolean running = this.getSpeed() != 0.0F;
            float pitch = Math.max(0.6F, Math.min(1.4F, Math.abs(this.getSpeed()) / this.engineType().maxRpm()))
                * (1.15F - Math.min(this.engineType().cylinders, 24) / 80.0F)
                * (this.turbine() > 0 ? 1.05F + 0.03F * this.turbine() : 1.0F)
                * (this.engineType().industrial ? 0.6F : (this.engineType().big ? 0.75F : 1.0F));
            float volume = 0.35F + Math.min(this.engineType().cylinders, 24) / 60.0F + (this.engineType().big ? 0.3F : 0.0F);
            this.sound = EngineSound.tick(this.sound, this.getBlockPos(), running, pitch, volume);
        }

        if (this.level != null && !this.level.isClientSide && this.isController()) {
            if (this.cooldown > 0) {
                this.cooldown--;
            }

            long since = this.level.getGameTime() - this.starterTime;
            if (since > 5L && since <= 15L && since % 10L == 6L) {
                this.sendData();
            }

            EngineFuel props = this.fuelProps();
            if (props != null && !this.tank.isEmpty()) {
                this.emptyTicks = 0;
                if (this.tank.getFluidAmount() >= 10) {
                    this.fueled = true;
                }
            } else if (this.fueled && ++this.emptyTicks > 20) {
                this.fueled = false;
            }

            List<EngineBlockEntity> group = this.group();
            EngineBlockEntity master = master(group);
            if (master == this && group.size() > 1 && this.level.getGameTime() % 5L == 0L) {
                shareFuel(group);
            }

            if (master != this) {
                if (this.runSpeed != 0.0F) {
                    this.apply(0.0F, 0.0F);
                }
            } else {
                boolean run = this.updateStarter(group);
                float thr = -1.0F;
                boolean back = false;

                for (EngineBlockEntity e : group) {
                    if (this.level.getGameTime() - e.throttleTime <= 5L) {
                        thr = Math.max(thr, e.throttle);
                        back |= e.back;
                    }
                }

                if (thr >= 0.0F) {
                    this.noCableTicks = 0;
                } else {
                    boolean wait = this.noCableTicks < 20 && ++this.noCableTicks < 20;
                    thr = wait ? this.groupThrottle : 1.0F;
                    back = wait && this.groupBack;
                }

                for (EngineBlockEntity e : group) {
                    e.groupThrottle = thr;
                    e.groupBack = back;
                }

                float speed = 0.0F;
                float capacity = 0.0F;
                boolean othersQuiet = true;

                for (EngineBlockEntity e : group) {
                    if (e != this && e.runSpeed != 0.0F) {
                        othersQuiet = false;
                    }

                    EngineFuel p = e.fuelProps();
                    if (run && e.fueled && p != null) {
                        speed = speed == 0.0F ? e.fullSpeed(p) : Math.min(speed, e.fullSpeed(p));
                        capacity += p.strength() * e.engineType().powerScale() * Turbines.factor(e.turbine()) * (float)ETConfig.value(ETConfig.ENGINE_POWER);
                    }
                }

                // Below 0 = backwards. The other way is another base, so the engine stops for a while before it turns there.
                float base = back ? -speed : speed;
                if (speed > 0.0F) {
                    speed = Math.max(1, Math.round(speed * thr));
                    speed = back ? -speed : speed;
                    capacity *= thr;
                }

                if ((speed != this.runSpeed || capacity != this.runCapacity) && this.cooldown == 0 && othersQuiet) {
                    boolean throttleOnly = this.runSpeed != 0.0F && speed != 0.0F && base == this.runBase;
                    if (this.runSpeed != 0.0F && speed != 0.0F && speed != this.runSpeed && !throttleOnly) {
                        this.apply(0.0F, 0.0F);
                    } else {
                        this.apply(speed, capacity);
                        this.runBase = speed == 0.0F ? 0.0F : base;
                        if (throttleOnly) {
                            this.cooldown = 5;
                        }
                    }
                }
            }

            if (master.runSpeed != 0.0F && this.fueled && props != null) {
                this.fuelDebt += props.burn()
                    * this.engineType().fuelScale()
                    * Turbines.fuel(this.turbine())
                    * this.groupThrottle
                    * (float)ETConfig.value(ETConfig.ENGINE_FUEL);

                while (this.fuelDebt >= 1.0F && !this.tank.isEmpty()) {
                    this.tank.drain(1, FluidAction.EXECUTE);
                    this.fuelDebt--;
                }
            }
        }
    }

    private void apply(float speed, float capacity) {
        this.runSpeed = speed;
        this.runCapacity = capacity;
        this.cooldown = 40;
        if (speed == 0.0F) {
            this.fuelDebt = 0.0F;
        }

        this.updateGeneratedRotation();
        this.setChanged();
        this.sendData();
    }

    @Override
    public float getGeneratedSpeed() {
        return this.isController() ? this.runSpeed : 0.0F;
    }

    @Override
    public float calculateAddedStressCapacity() {
        float perRpm = this.runSpeed == 0.0F ? 0.0F : this.runCapacity / Math.abs(this.runSpeed);
        this.lastCapacityProvided = perRpm;
        return perRpm;
    }

    @Override
    public float calculateStressApplied() {
        this.lastStressApplied = 0.0F;
        return 0.0F;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        EngineBlockEntity c = this.controller();
        if (c == null) {
            return false;
        }

        if (c != this) {
            return c.addToGoggleTooltip(tooltip, isPlayerSneaking);
        }

        EngineType t = this.engineType();
        tooltip.add(Component.literal("    ").append(Component.translatable("create_engines_transmission.goggles.engine", t.title())));
        boolean turning = this.getSpeed() != 0.0F;
        tooltip.add(
            Component.literal("    ")
                .append(
                    turning
                        ? Component.translatable("create_engines_transmission.goggles.running" + (this.getSpeed() < 0.0F && this.groupBack ? "_back" : ""))
                            .withStyle(ChatFormatting.GREEN)
                        : Component.translatable("create_engines_transmission.goggles.stopped").withStyle(ChatFormatting.RED)
                )
        );
        if (turning) {
            tooltip.add(
                Component.literal("    ")
                    .append(
                        Component.translatable("create_engines_transmission.goggles.engine_rpm", Math.round(Math.abs(this.getSpeed())))
                    )
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        List<EngineBlockEntity> group = this.group();
        if (group.size() > 1) {
            float total = master(group).runCapacity;
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.goggles.group", groupName(group), group.size(), Math.round(total)))
                    .withStyle(ChatFormatting.GOLD)
            );
        }

        if (this.cranking) {
            tooltip.add(
                Component.literal("    ").append(Component.translatable("create_engines_transmission.goggles.cranking")).withStyle(ChatFormatting.YELLOW)
            );
        } else if (!this.running && !this.armed) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_engines_transmission.goggles.stalled")).withStyle(ChatFormatting.RED));
        } else if (!this.running && this.ignitionVolts() <= -18.0) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_engines_transmission.goggles.reversed")).withStyle(ChatFormatting.RED));
        } else if (!this.running && this.ignitionVolts() < 18.0) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.goggles.ignition_off"))
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        } else if (!this.running) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_engines_transmission.goggles.ready")).withStyle(ChatFormatting.GRAY));
        }

        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable("create_engines_transmission.goggles.ignition", String.format("%.1f", this.ignitionVolts())))
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(
            Component.literal("    ")
                .append(
                    Component.translatable(
                        "create_engines_transmission.goggles.starter",
                        String.format("%.1f", this.starterVolts()),
                        String.format("%.1f", Math.abs(this.starterAmps()))
                    )
                )
                .withStyle(ChatFormatting.GRAY)
        );
        if (this.turbine() > 0) {
            tooltip.add(
                Component.literal("    ")
                    .append(
                        Component.translatable(
                            "create_engines_transmission.goggles.turbine",
                            Turbines.name(this.turbine()),
                            Turbines.percent(Turbines.factor(this.turbine())),
                            Turbines.percent(Turbines.fuel(this.turbine()))
                        )
                    )
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        EngineBlockEntity f = this.front();
        if (f != null && f.mounts.hasLock()) {
            tooltip.add(Component.literal("    ").append(f.mounts.lock.describe()).withStyle(ChatFormatting.GRAY));
        }

        FluidStack fs = this.tank.getFluid();
        Component fuel = fs.isEmpty() ? Component.translatable("create_engines_transmission.goggles.no_fuel") : fs.getHoverName();
        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable("create_engines_transmission.goggles.fuel", fuel, this.tank.getFluidAmount(), this.tank.getCapacity()))
                .withStyle(ChatFormatting.GRAY)
        );
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.mounts.write(tag, clientPacket);
        if (this.isController()) {
            tag.put("Tank", this.tank.writeToNBT(registries, new CompoundTag()));
            tag.putInt("Turbine", this.turbine);
            tag.putFloat("RunSpeed", this.runSpeed);
            tag.putFloat("RunCapacity", this.runCapacity);
            tag.putFloat("RunBase", this.runBase);
            tag.putBoolean("Fueled", this.fueled);
            tag.putBoolean("Running", this.running);
            tag.putBoolean("Armed", this.armed);
            tag.putBoolean("Cranking", this.cranking);
            tag.putBoolean("Back", this.groupBack);
            tag.putDouble("StarterVolts", this.starterVolts());
            tag.putDouble("StarterAmps", this.starterAmps());
            tag.putDouble("IgnitionVolts", this.ignitionVolts());
            if (!clientPacket) {
                tag.putFloat("FuelDebt", this.fuelDebt);
                tag.putFloat("GroupThrottle", this.groupThrottle);
                tag.putInt("Cooldown", this.cooldown);
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.mounts.read(tag, clientPacket);
        if (tag.contains("Tank")) {
            this.tank.readFromNBT(registries, tag.getCompound("Tank"));
        }

        this.turbine = tag.getInt("Turbine");
        this.runSpeed = tag.getFloat("RunSpeed");
        this.runCapacity = tag.getFloat("RunCapacity");
        this.runBase = tag.contains("RunBase") ? tag.getFloat("RunBase") : this.runSpeed;
        this.fueled = tag.getBoolean("Fueled");
        this.running = tag.getBoolean("Running");
        this.armed = !tag.contains("Armed") || tag.getBoolean("Armed");
        this.cranking = tag.getBoolean("Cranking");
        this.groupBack = tag.getBoolean("Back");
        if (clientPacket) {
            this.starterVolts = tag.getDouble("StarterVolts");
            this.starterAmps = tag.getDouble("StarterAmps");
            this.ignitionVolts = tag.getDouble("IgnitionVolts");
            this.starterTime = this.level == null ? 0L : this.level.getGameTime();
        }

        if (!clientPacket) {
            this.fuelDebt = tag.getFloat("FuelDebt");
            this.groupThrottle = tag.contains("GroupThrottle") ? tag.getFloat("GroupThrottle") : 1.0F;
            this.noCableTicks = 0;
            this.cooldown = tag.getInt("Cooldown");
        }
    }
}
