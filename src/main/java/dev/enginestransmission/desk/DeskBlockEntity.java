package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.CEESoundEvents;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.client.DeskHold;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.engine.EngineBlockEntity;
import dev.enginestransmission.engine.EngineType;
import dev.enginestransmission.lock.IgnitionSwitch;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.seat.DriverSeatBlockEntity;
import dev.enginestransmission.util.Loaded;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class DeskBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final float RPM_SCALE = 256.0F;
    public static final float KMH_SCALE = 120.0F;
    /** The scales of the ammeter and of the voltmeter: they take the smallest one that the reading fits on. */
    private static final float[] AMP_SCALES = new float[]{100.0F, 500.0F, 1500.0F};
    private static final float[] VOLT_SCALES = new float[]{50.0F, 250.0F, 1000.0F, 5000.0F, 20000.0F, 75000.0F};
    private final List<Placed> items = new ArrayList<>();
    @Nullable
    private DeskGeometry.Shape shape;
    public final IgnitionSwitch lock = new IgnitionSwitch(() -> {
        this.setChanged();
        this.sendData();
    });
    public final Reverser reverser = new Reverser(this, () -> this.drivenBy(this.reverser()));
    public final MotorControl motorControl = new MotorControl(this);
    private int throttle;
    private float steer;
    private float gas;
    private float brake;
    private int route;
    private long routeClick = -100L;
    private boolean parked;
    private long parkedClick = -100L;
    private float shownParked;
    private float prevParked;
    private boolean loaded;
    private boolean settled;
    /** The most desks in a row to either side of one. */
    private static final int ROW = 8;
    private List<DeskBlockEntity> row = List.of();
    private long rowTime;
    private static final Loaded<DeskBlockEntity> LOADED = new Loaded<>();
    private long steerTime;
    private long gasUntil = -100L;
    private long brakeUntil = -100L;
    private boolean gasHeld;
    private boolean brakeHeld;
    private boolean steerUnsent;
    public boolean steeringHere;
    public static final float STEER_MAX = 270.0F;
    public static final float WHEEL_MAX = 30.0F;
    private static final float PEDAL_DOWN = 5.0F;
    private static final float PEDAL_UP = 12.0F;
    private final VehicleWheels wheels = new VehicleWheels();
    @Nullable
    private BlockPos engine;
    private String engineName = "";
    private boolean throttleLinked;
    private float rpm;
    private float amps;
    private float volts;
    private boolean tachoPowered;
    private float sentRpm = -1.0F;
    private float sentAmps = -1.0F;
    private float sentVolts = -1.0F;
    /** The contacts for these instruments and this state of the block. */
    @Nullable
    private List<DeskBlock.Stud> studs;
    private List<Placed> studsFor = List.of();
    @Nullable
    private BlockState studsIn;
    private long ampsTime = -100L;
    private long voltsTime = -100L;
    private long tachoTime = -100L;
    @Nullable
    private BlockPos tachoEngine;
    private Map<Integer, List<Component>> connections = new LinkedHashMap<>();
    private String sentConnections = "";
    public float shownRpm;
    public float prevRpm;
    /** The ammeter's scale at the moment and where its needle stands on it, 0 to 1. Only on the client. */
    private float ampScale = AMP_SCALES[0];
    public float shownAmps;
    public float prevAmps;
    private float voltScale = VOLT_SCALES[0];
    public float shownVolts;
    public float prevVolts;
    /** Blocks per second over the ground. Only on the client. */
    private float speed;
    private float prevSpeed;
    @Nullable
    private Vec3 speedAt;
    public float shownThrottle;
    public float prevThrottle;
    public float shownSteer;
    public float prevSteer;
    public float prevGas;
    public float prevBrake;
    private float shownController;
    private float prevController;
    private static final int[] SWITCH_COLOURS = new int[]{11546150, 15790320, 3949738, 3847130};

    public DeskBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public List<Placed> items() {
        return this.items;
    }

    private Reverser reverser() {
        return this.reverser;
    }

    /**
     * The desks that stand side by side with this one and face the same way, from the driver's right to the left. Together they are one desk:
     * a pedal, a lever or a reverser on any of them works for all.
     */
    public List<DeskBlockEntity> row() {
        if (this.level == null) {
            return List.of(this);
        }

        long now = this.level.getGameTime();
        boolean old = this.row.isEmpty() || now < this.rowTime || now - this.rowTime >= 5L;

        for (DeskBlockEntity d : this.row) {
            old |= d.isRemoved();
        }

        if (old) {
            LinkedList<DeskBlockEntity> out = new LinkedList<>(List.of(this));

            for (int way = -1; way <= 1; way += 2) {
                for (int i = 1; i <= ROW; i++) {
                    DeskBlockEntity d = DeskBlock.beside(this.level, this.worldPosition, this.getBlockState(), way * i);
                    if (d == null) {
                        break;
                    }

                    if (way < 0) {
                        out.addFirst(d);
                    } else {
                        out.addLast(d);
                    }
                }
            }

            this.row = List.copyOf(out);
            this.rowTime = now;
        }

        return this.row;
    }

    /** The desk so many places to the driver's left of this one (to the right if below 0) in the same row. */
    @Nullable
    public DeskBlockEntity beside(int places) {
        List<DeskBlockEntity> all = this.row();
        int i = all.indexOf(this) + places;
        return i >= 0 && i < all.size() ? all.get(i) : null;
    }

    /** The desk of the row that has this instrument: this one if it has it, or else the nearest. */
    @Nullable
    public DeskBlockEntity rowWith(DeskBlock.Instrument kind) {
        for (int i = 0; i < this.row().size(); i++) {
            for (int way = -1; way <= 1; way += 2) {
                DeskBlockEntity d = this.beside(way * i);
                if (d != null && d.has(kind)) {
                    return d;
                }
            }
        }

        return null;
    }

    /** The reverser that says which way this desk drives: one on the row, or one on a driver's seat close by. Null = there is none. */
    @Nullable
    public Reverser reverserInUse() {
        DeskBlockEntity d = this.rowWith(DeskBlock.Instrument.REVERSER);
        return d != null ? d.reverser : DriverSeatBlockEntity.reverserNear(this);
    }

    /** Whether a motor controller of this row, or an engine on its control cable, is pulling right now by this reverser. */
    public boolean drivenBy(Reverser r) {
        for (DeskBlockEntity d : this.row()) {
            if ((d.has(DeskBlock.Instrument.MOTOR_CONTROLLER) && d.motorControl.demand() > 0.0F || d.turnsEngine() && d.effectiveThrottle() > 0.0F)
                && d.reverserInUse() == r) {
                return true;
            }
        }

        return false;
    }

    /**
     * Whether the reverser turns the engine that hangs on this desk's control cable. With a motor controller on the row it is the motors that it
     * turns, and the engine is there for the generator.
     */
    private boolean turnsEngine() {
        return this.throttleLinked && this.rowWith(DeskBlock.Instrument.MOTOR_CONTROLLER) == null;
    }

    /** The reverser this desk drives by, if there is anything for it to turn: what the screen and the goggles show. */
    @Nullable
    public Reverser shownReverser() {
        boolean drives = this.rowWith(DeskBlock.Instrument.REVERSER) != null || this.rowWith(DeskBlock.Instrument.MOTOR_CONTROLLER) != null;

        for (DeskBlockEntity d : this.row()) {
            drives |= d.throttleLinked;
        }

        return drives ? this.reverserInUse() : null;
    }

    public static List<DeskBlockEntity> all(Level level) {
        return LOADED.in(level);
    }

    private DeskGeometry.Rect bounds(DeskGeometry.Surface f) {
        return new DeskGeometry.Rect(
            this.beside(-1) == null ? f.bounds.u1() : -16.0, f.bounds.v1(), this.beside(1) == null ? f.bounds.u2() : 32.0, f.bounds.v2()
        );
    }

    private DeskGeometry.Rect bounds(DeskBlock.Instrument kind) {
        DeskGeometry.Rect r = this.bounds(kind.surface);
        return kind.gauge() ? new DeskGeometry.Rect(r.u1(), r.v1() + Placed.GAUGE_NEAR, r.u2(), r.v2() - Placed.GAUGE_FAR) : r;
    }

    /** Where an instrument goes when put here: exactly there, or on whole pixels. */
    @Nullable
    public DeskGeometry.Aim placeAt(DeskBlock.Instrument kind, @Nullable DeskGeometry.Aim at, boolean byPixels) {
        return !byPixels || at == null || at.surface() != kind.surface ? at : DeskGeometry.onPixels(at, kind, this.bounds(kind));
    }

    public boolean has(DeskBlock.Instrument kind) {
        for (Placed p : this.items) {
            if (p.kind == kind) {
                return true;
            }
        }

        return false;
    }

    DeskGeometry.Shape shape() {
        if (this.shape == null) {
            this.shape = DeskGeometry.Shape.of(this.getBlockState().getValue(DeskBlock.FACING), this);
        }

        return this.shape;
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        this.shape = null;
    }

    public DeskGeometry.Motion motion(Placed p, float pt) {
        boolean client = this.level != null && this.level.isClientSide;

        return switch (p.kind) {
            case LOCK -> new DeskGeometry.Motion(1, -(client ? Mth.lerp(pt, this.lock.prev, this.lock.shown) : this.lock.key().angle), 0.0, this.lock.keyOut());
            case THROTTLE -> DeskGeometry.Motion.turned(0, leverAngle(client ? Mth.lerp(pt, this.prevThrottle, this.shownThrottle) : this.throttle));
            case MOTOR_CONTROLLER -> DeskGeometry.Motion.turned(
                0, motorLeverAngle(client ? Mth.lerp(pt, this.prevController, this.shownController) : this.motorControl.lever())
            );
            case REVERSER -> new DeskGeometry.Motion(
                1, 50.0F * (client ? Mth.lerp(pt, this.reverser.prev, this.reverser.shown) : this.reverser.way()), 0.0, this.reverser.keyOut()
            );
            case SWITCH, DOUBLE_SWITCH -> DeskGeometry.Motion.turned(0, -20.0F + 65.0F * this.closed(p, pt));
            case MOMENTARY_SWITCH -> new DeskGeometry.Motion(0, 0.0F, -0.55 * this.closed(p, pt), false);
            case EMERGENCY_STOP -> new DeskGeometry.Motion(1, -22.5F * (1.0F - this.closed(p, pt)), -2.0F * (1.0F - this.closed(p, pt)), false);
            case STEERING_WHEEL -> DeskGeometry.Motion.turned(1, -(client ? Mth.lerp(pt, this.prevSteer, this.shownSteer) : this.steer));
            case ROUTE_SELECTOR -> DeskGeometry.Motion.turned(1, -45 * this.route);
            case GAS_PEDAL -> DeskGeometry.Motion.turned(0, pedalAngle(client ? Mth.lerp(pt, this.prevGas, this.gas) : this.gas));
            case BRAKE_PEDAL -> DeskGeometry.Motion.turned(0, pedalAngle(client ? Mth.lerp(pt, this.prevBrake, this.brake) : this.brake));
            case PARKING_BRAKE -> DeskGeometry.Motion.turned(
                0, 35.0F - 70.0F * (client ? Mth.lerp(pt, this.prevParked, this.shownParked) : (this.parked ? 1.0F : 0.0F))
            );
            default -> DeskGeometry.Motion.REST;
        };
    }

    private float closed(Placed p, float pt) {
        return this.level != null && this.level.isClientSide ? Mth.lerp(pt, p.prev, p.shown) : (p.closed ? 1.0F : 0.0F);
    }

    private static float pedalAngle(float t) {
        return -28.0F + 22.0F * t / 100.0F;
    }

    public Component title(Placed p) {
        if (!p.label.isEmpty()) {
            return Component.literal(p.label);
        }

        if (!p.kind.isSwitch()) {
            return p.kind.title();
        }

        int n = 1;

        for (Placed o : this.items) {
            if (o.kind == p.kind && o.slot < p.slot) {
                n++;
            }
        }

        return Component.translatable("create_engines_transmission.desk.numbered", p.kind.title(), n);
    }

    @Nullable
    public Placed bySlot(int slot) {
        for (Placed p : this.items) {
            if (p.slot == slot) {
                return p;
            }
        }

        return null;
    }

    public static float leverAngle(float t) {
        return -25.0F + 50.0F * t / 100.0F;
    }

    /** The lever for the motors goes as far as it does in the mod it comes from. */
    private static float motorLeverAngle(float t) {
        float most = EnginesTransmission.AERONAUTICS ? 40.0F : 45.0F;
        return most * (t / 50.0F - 1.0F);
    }

    @Nullable
    public String placeProblem(DeskBlock.Instrument kind, @Nullable DeskGeometry.Aim at) {
        if (!kind.isSwitch() && (this.has(kind) || kind.onePerRow() && this.rowWith(kind) != null)) {
            return "has_it";
        }

        if (at != null && at.surface() == kind.surface) {
            DeskGeometry.Rect r = kind.footprint(at.u(), at.v());
            if (at.item() != null) {
                return "taken";
            }

            for (int i = -1; i <= 1; i++) {
                DeskBlockEntity d = this.beside(i);
                if (d != null) {
                    for (Placed p : d.items) {
                        if (p.kind.surface == kind.surface && p.footprint().aside(16.0 * i).overlaps(r)) {
                            return "taken";
                        }
                    }
                }
            }

            return r.inside(this.bounds(kind)) ? null : "edge";
        } else {
            return kind.surface == DeskGeometry.Surface.FRONT ? "front_only" : "wrong_side";
        }
    }

    void put(DeskBlock.Instrument kind, double u, double v, ItemStack from) {
        int slot = 0;
        boolean free = false;

        while (!free) {
            free = true;

            for (Placed p : this.items) {
                if (p.slot == slot) {
                    free = false;
                    slot++;
                    break;
                }
            }
        }

        Placed put = new Placed(kind, slot, u, v);
        Component name = from.get(DataComponents.CUSTOM_NAME);
        if (kind.isSwitch() && name != null) {
            put.label = cutLabel(name.getString());
        }

        this.items.add(put);
        if (kind == DeskBlock.Instrument.LOCK) {
            this.lock.install(LockItem.keyOut(from));
        }

        if (kind == DeskBlock.Instrument.REVERSER) {
            this.reverser.install(LockItem.keyOut(from));
        }

        this.itemsChanged();
    }

    ItemStack takeOff(Placed p) {
        ItemStack out = this.itemOf(p);
        this.items.remove(p);
        if (p.kind == DeskBlock.Instrument.LOCK) {
            this.lock.install(false);
        }

        if (p.kind == DeskBlock.Instrument.REVERSER) {
            this.reverser.install(false);
        }

        if (p.kind == DeskBlock.Instrument.MOTOR_CONTROLLER) {
            this.motorControl.clear();
        }

        if (p.kind == DeskBlock.Instrument.THROTTLE) {
            this.throttle = 0;
        }

        if (p.kind == DeskBlock.Instrument.STEERING_WHEEL) {
            this.steer = 0.0F;
        }

        if (p.kind == DeskBlock.Instrument.ROUTE_SELECTOR) {
            this.route = 0;
        }

        if (p.kind == DeskBlock.Instrument.GAS_PEDAL) {
            this.gas = 0.0F;
        }

        if (p.kind == DeskBlock.Instrument.BRAKE_PEDAL) {
            this.brake = 0.0F;
        }

        if (p.kind == DeskBlock.Instrument.PARKING_BRAKE) {
            this.parked = false;
        }

        this.itemsChanged();
        return out;
    }

    public ItemStack itemOf(Placed p) {
        if (p.kind == DeskBlock.Instrument.LOCK) {
            return this.lock.item();
        }

        if (p.kind == DeskBlock.Instrument.REVERSER) {
            return this.reverser.item();
        }

        ItemStack out = new ItemStack(p.kind.item());
        if (!p.label.isEmpty()) {
            out.set(DataComponents.CUSTOM_NAME, Component.literal(p.label));
        }

        return out;
    }

    private void itemsChanged() {
        this.setChanged();
        this.sendData();
        if (this.level instanceof ServerLevel sl && this.getBlockState().getBlock() instanceof DeskBlock b) {
            b.ensureNodesExist(sl, this.worldPosition, this.getBlockState());
        }
    }

    /** The contacts, each at its place. */
    public List<DeskBlock.Stud> studs() {
        BlockState s = this.getBlockState();
        if (this.studs == null || this.studsIn != s || !this.studsFor.equals(this.items)) {
            this.studsIn = s;
            this.studsFor = List.copyOf(this.items);
            this.studs = List.copyOf(
                DeskBlock.Stud.arrange(this.wantedStuds(), this.studsFor, s.getValue(DeskBlock.JOINED_RIGHT), s.getValue(DeskBlock.JOINED_LEFT))
            );
        }

        return this.studs;
    }

    private List<DeskBlock.Stud> wantedStuds() {
        List<DeskBlock.Stud> out = new ArrayList<>();

        for (Placed p : this.items) {
            for (DeskBlock.Contact c : DeskBlock.Contact.values()) {
                if (c.instrument == p.kind) {
                    out.add(DeskBlock.Stud.of(c.id, p, c.du, c.side, c.colour, c.label()));
                }
            }

            if (p.kind == DeskBlock.Instrument.GAS_PEDAL && !this.has(DeskBlock.Instrument.THROTTLE)) {
                DeskBlock.Contact c = DeskBlock.Contact.THROTTLE_CABLE;
                out.add(DeskBlock.Stud.of(c.id, p, c.du, c.side, c.colour, c.label()));
            }

            if (p.kind == DeskBlock.Instrument.VOLTMETER) {
                for (int i = 0; i < 2; i++) {
                    Component label = Component.translatable("create_engines_transmission.desk.contact.volts_" + (i == 0 ? "plus" : "minus"));
                    out.add(DeskBlock.Stud.of(p.contact(i), p, 0.0, i == 0 ? -1 : 1, i == 0 ? 11546150 : 1908001, label));
                }
            }

            for (int k = 0; k < p.kind.poles; k++) {
                for (int o = 0; o < 2; o++) {
                    Component label = Component.translatable(
                        "create_engines_transmission.desk.contact." + (o == 0 ? "switch_in" : "switch_out") + (p.kind.poles == 1 ? "" : "_n"), k + 1
                    );
                    out.add(DeskBlock.Stud.of(p.node(k, o == 1), p, p.kind.poles == 1 ? 0.0 : 1.4 - 2.8 * k, 1 - 2 * o, SWITCH_COLOURS[k * 2 + o], label));
                }
            }
        }

        return out;
    }

    private static String cutLabel(String s) {
        s = s.strip();
        return s.length() > 24 ? s.substring(0, 24) : s;
    }

    public void setLabel(Placed p, String label) {
        if (p.kind.isSwitch()) {
            p.label = cutLabel(StringUtil.filterText(label));
            this.setChanged();
            this.sendData();
        }
    }

    void clickSwitch(Placed p) {
        long time = this.level.getGameTime();
        boolean fresh = time - p.lastClick > 5L;
        p.lastClick = time;
        if (p.kind == DeskBlock.Instrument.MOMENTARY_SWITCH) {
            p.closedUntil = time + 6L;
            if (!p.closed) {
                this.setClosed(p, true);
            }
        } else if (fresh) {
            this.setClosed(p, !p.closed);
        }
    }

    private void setClosed(Placed p, boolean closed) {
        p.closed = closed;
        CEESoundEvents.playOnServer(this.level, this.worldPosition, closed ? CEESoundEvents.CONTACT_CLOSE.get() : CEESoundEvents.CONTACT_OPEN.get(), 0.6F, 1.2F);
        this.setChanged();
        this.sendData();
    }

    public int route() {
        return this.route;
    }

    public Component routeName() {
        return Component.translatable("create_engines_transmission.desk.route." + (this.route < 0 ? "left" : (this.route > 0 ? "right" : "off")));
    }

    public void turnRoute(int way) {
        long time = this.level.getGameTime();
        boolean fresh = time - this.routeClick > 5L;
        this.routeClick = time;
        int to = Math.clamp(this.route + way, -1, 1);
        if (fresh && to != this.route) {
            this.route = to;
            CEESoundEvents.playOnServer(this.level, this.worldPosition, CEESoundEvents.CONTACT_CLOSE.get(), 0.5F, 1.4F);
            this.setChanged();
            this.sendData();
        }
    }

    /** The parking brake holds by itself, with nobody at the desk. */
    public boolean parked() {
        return this.parked;
    }

    public boolean rowParked() {
        for (DeskBlockEntity d : this.row()) {
            if (d.parked) {
                return true;
            }
        }

        return false;
    }

    public Component parkedName() {
        return Component.translatable("create_engines_transmission.desk.parking." + (this.parked ? "on" : "off"));
    }

    public void pullParkingBrake(@Nullable Player player) {
        long time = this.level.getGameTime();
        boolean fresh = time - this.parkedClick > 5L;
        this.parkedClick = time;
        if (fresh && this.has(DeskBlock.Instrument.PARKING_BRAKE)) {
            this.parked = !this.parked;
            this.level.playSound(null, this.worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, this.parked ? 0.6F : 0.8F);
            this.level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.15F, this.parked ? 1.7F : 2.0F);
            this.setChanged();
            this.sendData();
            if (player != null) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.desk.parking", this.parkedName()), true);
            }
        }
    }

    /** How hard this desk brakes the wheels, 0 to 1. */
    float wheelBrake() {
        return this.parked ? 1.0F : (this.has(DeskBlock.Instrument.BRAKE_PEDAL) ? this.brake / 100.0F : 0.0F);
    }

    public static int route(Level level, BlockPos from) {
        Object body = SableCompanion.INSTANCE.getContaining(level, from);

        for (DeskBlockEntity be : LOADED.in(level)) {
            if (be.route != 0
                && SableCompanion.INSTANCE.getContaining(level, be.worldPosition) == body
                && (body != null || be.worldPosition.closerThan(from, 16.0))) {
                return be.route;
            }
        }

        return 0;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        LOADED.remove(this.level, this);
        this.loaded = false;
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this.level, this);
        this.loaded = false;
    }

    public float steer() {
        return this.steer;
    }

    public void setSteer(float degrees) {
        degrees = Mth.clamp(degrees, -270.0F, 270.0F);
        if (this.level != null && degrees != this.steer && this.has(DeskBlock.Instrument.STEERING_WHEEL)) {
            this.steer = degrees;
            this.steerTime = this.level.getGameTime();
            if (!this.level.isClientSide) {
                this.steerUnsent = true;
                this.setChanged();
            }
        }
    }

    public float wheelAngle() {
        return this.steer / 270.0F * this.wheels.max();
    }

    public float wheelMax() {
        return this.wheels.max();
    }

    public double wheelBase() {
        return this.wheels.base(this);
    }

    public float gas() {
        return this.gas;
    }

    public float brake() {
        return this.brake;
    }

    /** How far the gas of the whole row is pressed, 0 to 100. */
    public float rowGas() {
        float out = 0.0F;

        for (DeskBlockEntity d : this.row()) {
            out = Math.max(out, d.gas);
        }

        return out;
    }

    public float rowBrake() {
        float out = 0.0F;

        for (DeskBlockEntity d : this.row()) {
            out = Math.max(out, d.brake);
        }

        return out;
    }

    /** The feet are over the whole row: each pedal is taken where it is. */
    public void hold(int pedals) {
        long until = this.level.getGameTime() + 10L;

        for (DeskBlockEntity d : this.row()) {
            d.gasUntil = (pedals & 1) != 0 ? until : -100L;
            d.brakeUntil = (pedals & 2) != 0 ? until : -100L;
        }
    }

    private static float move(float at, boolean held) {
        return held ? Math.min(100.0F, at + 5.0F) : Math.max(0.0F, at - 12.0F);
    }

    public float effectiveThrottle() {
        if (this.rowBrake() > 0.0F) {
            return 0.0F;
        }

        // On the parking brake the pedal does nothing, but the lever still runs the engine up: it may be turning a generator.
        DeskBlockEntity lever = this.rowWith(DeskBlock.Instrument.THROTTLE);
        return Math.max(lever == null ? 0.0F : lever.throttle, this.rowParked() ? 0.0F : this.rowGas());
    }

    public int steeredWheels() {
        return this.wheels.steered();
    }

    public String wheelOrders() {
        return this.wheels.orders(this);
    }

    public int allWheels() {
        return this.wheels.all();
    }

    @Nullable
    public DeskBlock.Stud stud(int id) {
        for (DeskBlock.Stud s : this.studs()) {
            if (s.id() == id) {
                return s;
            }
        }

        return null;
    }

    private void takeOverOldInstruments() {
        BlockState s = this.getBlockState();
        LinkedHashMap<BooleanProperty, Placed> old = new LinkedHashMap<>();
        old.put(DeskBlock.LOCK, new Placed(DeskBlock.Instrument.LOCK, 0, 12.0, 5.5));
        old.put(DeskBlock.THROTTLE_LEVER, new Placed(DeskBlock.Instrument.THROTTLE, 1, 5.0, 5.9));
        old.put(DeskBlock.TACHOMETER, new Placed(DeskBlock.Instrument.TACHOMETER, 2, 11.0, 11.2));
        old.put(DeskBlock.AMMETER, new Placed(DeskBlock.Instrument.AMMETER, 3, 5.0, 11.2));
        BlockState now = s;

        for (Entry<BooleanProperty, Placed> e : old.entrySet()) {
            if (s.getValue(e.getKey())) {
                now = now.setValue(e.getKey(), false);
                if (!this.has(e.getValue().kind)) {
                    this.items.add(e.getValue());
                }
            }
        }

        if (now != s) {
            this.level.setBlock(this.worldPosition, now, 2);
            this.itemsChanged();
        }
    }

    /** Desks from before they joined into rows, or put side by side by a vehicle's assembly, learn of their neighbours here. */
    private void joinRow() {
        BlockState s = this.getBlockState();
        Direction side = s.getValue(DeskBlock.FACING).getClockWise();
        if (!this.level.isLoaded(this.worldPosition.relative(side)) || !this.level.isLoaded(this.worldPosition.relative(side.getOpposite()))) {
            return;
        }

        BlockState now = DeskBlock.joined(this.level, this.worldPosition, s);
        if (now != s) {
            this.level.setBlock(this.worldPosition, now, 2);
        }
    }

    public DeskBlockEntity.KeyPos key() {
        return this.lock.key();
    }

    public void setKey(DeskBlockEntity.KeyPos k) {
        if (this.level != null) {
            this.lock.set(this.level, this.worldPosition, k);
        }
    }

    public int throttle() {
        return this.throttle;
    }

    public void setThrottle(int t) {
        t = Math.max(0, Math.min(100, t));
        if (t != this.throttle) {
            this.throttle = t;
            this.setChanged();
            this.sendData();
        }
    }

    public static float engineThrottle(float t) {
        return 0.25F + 0.75F * t / 100.0F;
    }

    public String engineName() {
        return this.engineName;
    }

    private boolean wantsEngine() {
        return this.has(DeskBlock.Instrument.LOCK)
            || this.has(DeskBlock.Instrument.THROTTLE)
            || this.has(DeskBlock.Instrument.TACHOMETER)
            || this.has(DeskBlock.Instrument.GAS_PEDAL) && this.rowWith(DeskBlock.Instrument.MOTOR_CONTROLLER) == null;
    }

    public List<Component> drives() {
        List<Component> out = new ArrayList<>();
        if (!this.engineName.isEmpty()) {
            out.add(Component.translatable("create_engines_transmission.desk.goggles.engine", this.engineTitle()).withStyle(ChatFormatting.GOLD));
        } else if (this.wantsEngine()) {
            out.add(Component.translatable("create_engines_transmission.desk.goggles.no_engine").withStyle(ChatFormatting.RED));
        }

        if (this.has(DeskBlock.Instrument.MOTOR_CONTROLLER)) {
            out.add(
                Component.translatable("create_engines_transmission.desk.goggles.motor", this.motorControl.describe(true))
                    .withStyle(this.motorControl.ready() ? ChatFormatting.GOLD : ChatFormatting.RED)
            );
        }

        return out;
    }

    public Component engineTitle() {
        EngineType t = EngineType.byId(this.engineName);
        return t == null ? Component.literal(this.engineName) : t.title();
    }

    public float rpm() {
        return this.rpm;
    }

    public float amps() {
        return this.amps;
    }

    public float volts() {
        return this.volts;
    }

    /** With a digit after the point while it is a small one. */
    public Component voltsText() {
        return Component.translatable("create_engines_transmission.desk.screen.volts", String.format(this.volts < 100.0F ? "%.1f" : "%.0f", this.volts));
    }

    /** The number at the end of the ammeter's scale. */
    public float ampScale() {
        return this.ampScale;
    }

    public float voltScale() {
        return this.voltScale;
    }

    /** A bigger scale is taken at once, a smaller one only when the reading is well inside it. */
    private static float scale(float[] all, float reading, float now) {
        for (float s : all) {
            if (reading <= (s < now ? s * 0.8F : s)) {
                return s;
            }
        }

        return all[all.length - 1];
    }

    /** Speed over the ground, km/h. Only the client knows it. */
    public float kmh(float pt) {
        return Mth.lerp(pt, this.prevSpeed, this.speed) * 3.6F;
    }

    private void measureSpeed() {
        this.prevSpeed = this.speed;
        if (!this.has(DeskBlock.Instrument.SPEEDOMETER)) {
            this.speed = 0.0F;
            this.speedAt = null;
            return;
        }

        Vec3 at = SableCompanion.INSTANCE.projectOutOfSubLevel(this.level, Vec3.atCenterOf(this.worldPosition));
        double by = this.speedAt == null ? 0.0 : at.distanceTo(this.speedAt) * 20.0;
        this.speedAt = at;
        // Further than that in one tick is not a ride but a vehicle put to another place.
        if (by < 200.0) {
            this.speed += ((float)by - this.speed) * 0.2F;
            if (this.speed < 0.02F) {
                this.speed = 0.0F;
            }
        }
    }

    public boolean throttleLinked() {
        return this.throttleLinked;
    }

    public boolean tachoPowered() {
        return this.tachoPowered;
    }

    public List<Component> connections(int contact) {
        return this.connections.getOrDefault(contact, List.of());
    }

    void setAmps(double a) {
        this.amps = (float)a;
        this.ampsTime = this.level == null ? 0L : this.level.getGameTime();
    }

    void setVolts(double v) {
        this.volts = (float)v;
        this.voltsTime = this.level == null ? 0L : this.level.getGameTime();
    }

    void setTacho(boolean powered) {
        this.tachoPowered = powered;
        this.rpm = 0.0F;
        EngineBlockEntity e = powered && this.tachoEngine != null && this.level != null ? EngineBlock.controllerAt(this.level, this.tachoEngine) : null;
        if (e != null) {
            this.rpm = Math.abs(e.getSpeed());
        }

        this.tachoTime = this.level == null ? 0L : this.level.getGameTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null) {
            if (!this.loaded) {
                this.loaded = true;
                LOADED.add(this.level, this);
            }

            if (this.level.isClientSide) {
                this.prevRpm = this.shownRpm;
                this.prevAmps = this.shownAmps;
                this.prevThrottle = this.shownThrottle;
                this.shownThrottle += (this.throttle - this.shownThrottle) * 0.4F;
                this.shownRpm += (this.rpm - this.shownRpm) * 0.25F;
                this.ampScale = scale(AMP_SCALES, Math.abs(this.amps), this.ampScale);
                this.shownAmps += (Math.abs(this.amps) / this.ampScale - this.shownAmps) * 0.35F;
                this.prevVolts = this.shownVolts;
                this.voltScale = scale(VOLT_SCALES, this.volts, this.voltScale);
                this.shownVolts += (this.volts / this.voltScale - this.shownVolts) * 0.35F;
                this.prevParked = this.shownParked;
                this.shownParked += ((this.parked ? 1.0F : 0.0F) - this.shownParked) * 0.45F;
                this.measureSpeed();
                this.prevController = this.shownController;
                this.shownController += (this.motorControl.lever() - this.shownController) * 0.4F;
                this.lock.clientTick();
                this.reverser.clientTick();
                this.prevSteer = this.shownSteer;
                this.shownSteer += (this.steer - this.shownSteer) * (this.steeringHere ? 0.8F : 0.4F);
                this.prevGas = this.gas;
                this.prevBrake = this.brake;
                this.gas = move(this.gas, this.gasHeld);
                this.brake = move(this.brake, this.brakeHeld);

                for (Placed p : this.items) {
                    p.clientTick();
                }

                if (this.has(DeskBlock.Instrument.GAS_PEDAL) || this.has(DeskBlock.Instrument.BRAKE_PEDAL) || this.has(DeskBlock.Instrument.STEERING_WHEEL)) {
                    DeskHold.seen(this);
                }

                this.wheels.drive(this, this.shownSteer / 270.0F, this.steerTime);
            } else {
                long t = this.level.getGameTime();
                if (!this.settled) {
                    this.settled = true;
                    this.takeOverOldInstruments();
                    this.joinRow();
                    ((DeskBlock)this.getBlockState().getBlock()).ensureNodesExist((ServerLevel)this.level, this.worldPosition, this.getBlockState());
                }

                this.lock.tick(this.level, this.worldPosition);
                if (this.has(DeskBlock.Instrument.MOTOR_CONTROLLER)) {
                    this.motorControl.tick(t);
                }

                if (t % 20L == (this.worldPosition.asLong() & 15L)) {
                    this.joinRow();
                    this.findEngine();
                    this.findConnections();
                    if (this.wheels.find(this)) {
                        this.sendData();
                    }
                }

                boolean gasNow = t <= this.gasUntil && this.has(DeskBlock.Instrument.GAS_PEDAL);
                boolean brakeNow = t <= this.brakeUntil && this.has(DeskBlock.Instrument.BRAKE_PEDAL);
                this.gas = move(this.gas, gasNow);
                this.brake = move(this.brake, brakeNow);
                if (gasNow != this.gasHeld || brakeNow != this.brakeHeld || this.steerUnsent && t % 2L == 0L) {
                    this.gasHeld = gasNow;
                    this.brakeHeld = brakeNow;
                    this.steerUnsent = false;
                    this.sendData();
                }

                this.wheels.drive(this, this.steer / 270.0F, this.steerTime);

                for (Placed p : this.items) {
                    if (p.kind == DeskBlock.Instrument.MOMENTARY_SWITCH && p.closed && t > p.closedUntil) {
                        this.setClosed(p, false);
                    }
                }

                if (t - this.ampsTime > 5L) {
                    this.amps = 0.0F;
                }

                if (t - this.voltsTime > 5L) {
                    this.volts = 0.0F;
                }

                if (t - this.tachoTime > 5L) {
                    this.rpm = 0.0F;
                    this.tachoPowered = false;
                }

                EngineBlockEntity e = this.engine();
                if (e != null && this.throttleLinked && this.stud(DeskBlock.Contact.THROTTLE_CABLE.id) != null) {
                    // At 0 it runs as it always did: only "back" is something new for an engine.
                    boolean back = this.turnsEngine() && this.reverserInUse() instanceof Reverser r && r.way() < 0;
                    e.setThrottle(engineThrottle(this.effectiveThrottle()), back, t);
                }

                if (t % 4L == 0L
                    && (
                        Math.abs(this.rpm - this.sentRpm) > 0.5F
                            || Math.abs(this.amps - this.sentAmps) > 0.05F
                            || Math.abs(this.volts - this.sentVolts) > Math.max(0.05F, 0.004F * this.volts)
                    )) {
                    this.sentRpm = this.rpm;
                    this.sentVolts = this.volts;
                    this.sentAmps = this.amps;
                    this.sendData();
                }
            }
        }
    }

    @Nullable
    private EngineBlockEntity engine() {
        return this.engine != null && this.level != null ? EngineBlock.controllerAt(this.level, this.engine) : null;
    }

    private List<InWorldNode> farEnds(InfrastructureSavedData sd, InWorldNode start) {
        return Wiring.farEnds(this.level, sd, start);
    }

    private void findEngine() {
        if (this.level instanceof ServerLevel sl) {
            InfrastructureSavedData var11 = InfrastructureSavedData.load(sl);
            BlockPos found = null;
            boolean linked = false;
            if (this.stud(DeskBlock.Contact.THROTTLE_CABLE.id) != null) {
                InWorldNode eye = new InWorldNode(DeskBlock.Contact.THROTTLE_CABLE.id, this.worldPosition);

                for (InWorldNodeConnection c : var11.getConnections(eye)) {
                    WireData data = var11.getConnectionData(c);
                    if (data != null && ThrottleCable.is(data.wireType())) {
                        InWorldNode o = c.node1().equals(eye) ? c.node2() : c.node1();
                        if (o.id() == 5 && this.level.isLoaded(o.sourcePos()) && EngineBlock.typeAt(this.level, o.sourcePos()) != null) {
                            found = o.sourcePos();
                            linked = true;
                            break;
                        }
                    }
                }
            }

            for (DeskBlock.Contact c : new DeskBlock.Contact[]{DeskBlock.Contact.LOCK_15, DeskBlock.Contact.LOCK_50}) {
                if (found == null && this.has(c.instrument)) {
                    for (InWorldNode o : this.farEnds(var11, new InWorldNode(c.id, this.worldPosition))) {
                        if (EngineBlock.typeAt(this.level, o.sourcePos()) != null) {
                            found = o.sourcePos();
                            break;
                        }
                    }
                }
            }

            EngineType ft = found == null ? null : EngineBlock.typeAt(this.level, found);
            String name = ft == null ? "" : ft.id;
            if (!Objects.equals(found, this.engine) || !name.equals(this.engineName) || linked != this.throttleLinked) {
                this.engine = found;
                this.engineName = name;
                this.throttleLinked = linked;
                this.sendData();
            }
        }
    }

    private void findConnections() {
        if (this.level instanceof ServerLevel sl) {
            InfrastructureSavedData var10 = InfrastructureSavedData.load(sl);
            Map<Integer, List<Component>> map = new LinkedHashMap<>();
            BlockPos tacho = null;

            for (DeskBlock.Stud c : this.studs()) {
                List<Component> ends = new ArrayList<>();

                for (InWorldNode o : this.farEnds(var10, new InWorldNode(c.id(), this.worldPosition))) {
                    ends.add(this.describe(o));
                    if (c.id() == DeskBlock.Contact.TACHO_SIGNAL.id && o.id() == 4 && EngineBlock.typeAt(this.level, o.sourcePos()) != null) {
                        tacho = o.sourcePos();
                    }
                }

                map.put(c.id(), ends);
            }

            this.tachoEngine = tacho;
            String key = toTag(map, this.level.registryAccess()).toString();
            this.connections = map;
            if (!key.equals(this.sentConnections)) {
                this.sentConnections = key;
                this.sendData();
            }
        }
    }

    private Component describe(InWorldNode o) {
        return Wiring.describe(this.level, o);
    }

    private static ListTag toTag(Map<Integer, List<Component>> map, Provider registries) {
        ListTag list = new ListTag();
        map.forEach((id, ends) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", id);
            ListTag l = new ListTag();

            for (Component c : ends) {
                l.add(StringTag.valueOf(Serializer.toJson(c, registries)));
            }

            t.put("Ends", l);
            list.add(t);
        });
        return list;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().inflate(0.6);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("create_engines_transmission.desk.goggles.title")));

        for (Component c : this.drives()) {
            tooltip.add(Component.literal("    ").append(c));
        }

        if (this.has(DeskBlock.Instrument.LOCK)) {
            tooltip.add(Component.literal("    ").append(this.lock.describe()).withStyle(this.lock.ignition() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }

        if (this.stud(DeskBlock.Contact.THROTTLE_CABLE.id) != null && (this.throttleLinked || this.wantsEngine())) {
            tooltip.add(
                Component.literal("    ")
                    .append(
                        this.throttleLinked
                            ? Component.translatable("create_engines_transmission.desk.goggles.throttle", Math.round(this.effectiveThrottle()))
                                .withStyle(ChatFormatting.GRAY)
                            : Component.translatable("create_engines_transmission.desk.no_cable").withStyle(ChatFormatting.RED)
                    )
            );
        }

        Reverser r = this.has(DeskBlock.Instrument.REVERSER) || this.has(DeskBlock.Instrument.MOTOR_CONTROLLER) || this.throttleLinked
            ? this.reverserInUse()
            : null;
        if (r != null) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.reverser.is", r.describe()))
                    .withStyle(r.way() == 0 ? ChatFormatting.GRAY : ChatFormatting.GREEN)
            );
        }

        if (this.has(DeskBlock.Instrument.STEERING_WHEEL)) {
            tooltip.add(
                Component.literal("    ")
                    .append(
                        this.steeredWheels() > 0
                            ? Component.translatable("create_engines_transmission.desk.steer.wheels", this.steeredWheels(), Math.round(this.wheelAngle()))
                                .withStyle(ChatFormatting.GRAY)
                            : Component.translatable("create_engines_transmission.desk.steer.no_cable").withStyle(ChatFormatting.RED)
                    )
            );
        }

        if (this.has(DeskBlock.Instrument.TACHOMETER)) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.goggles.rpm", Math.round(this.rpm)))
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        if (this.has(DeskBlock.Instrument.SPEEDOMETER)) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.goggles.speed", Math.round(this.kmh(1.0F))))
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        if (this.has(DeskBlock.Instrument.PARKING_BRAKE)) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.parking", this.parkedName()))
                    .withStyle(this.parked ? ChatFormatting.RED : ChatFormatting.GRAY)
            );
        }

        if (this.has(DeskBlock.Instrument.AMMETER)) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.goggles.amps", String.format("%.1f", this.amps)))
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        if (this.has(DeskBlock.Instrument.VOLTMETER)) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.desk.goggles.volts", this.voltsText()))
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.engine != null) {
            tag.put("Engine", NbtUtils.writeBlockPos(this.engine));
        }

        tag.putString("EngineName", this.engineName);
        tag.putBoolean("ThrottleLinked", this.throttleLinked);
        tag.putInt("Throttle", this.throttle);
        this.lock.write(tag, clientPacket);
        this.reverser.write(tag);
        this.motorControl.write(tag, clientPacket);
        ListTag list = new ListTag();

        for (Placed p : this.items) {
            list.add(p.write());
        }

        tag.put("Items", list);
        tag.putFloat("Steer", this.steer);
        if (this.route != 0) {
            tag.putByte("Route", (byte)this.route);
        }

        if (this.parked) {
            tag.putBoolean("Parked", true);
        }

        if (clientPacket) {
            tag.putFloat("Gas", this.gas);
            tag.putFloat("Brake", this.brake);
            tag.putByte("Pedals", (byte)((this.gasHeld ? 1 : 0) | (this.brakeHeld ? 2 : 0)));
            this.wheels.write(tag);
            tag.putFloat("Rpm", this.rpm);
            tag.putFloat("Amps", this.amps);
            tag.putFloat("Volts", this.volts);
            tag.putBoolean("TachoPowered", this.tachoPowered);
            tag.put("Connections", toTag(this.connections, registries));
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.engine = NbtUtils.readBlockPos(tag, "Engine").orElse(null);
        this.engineName = tag.getString("EngineName");
        this.throttleLinked = tag.getBoolean("ThrottleLinked");
        this.throttle = tag.getInt("Throttle");
        this.lock.read(tag);
        this.reverser.read(tag);
        this.motorControl.read(tag, clientPacket);
        List<Placed> old = List.copyOf(this.items);
        this.items.clear();

        for (Tag e : tag.getList("Items", 10)) {
            Placed p = Placed.read((CompoundTag)e, old);
            if (p != null) {
                this.items.add(p);
            }
        }

        this.route = tag.getByte("Route");
        this.parked = tag.getBoolean("Parked");
        if (!this.steeringHere) {
            float to = tag.getFloat("Steer");
            if (to != this.steer && this.level != null) {
                this.steerTime = this.level.getGameTime();
            }

            this.steer = to;
        }

        if (clientPacket) {
            this.gas = tag.getFloat("Gas");
            this.brake = tag.getFloat("Brake");
            this.gasHeld = (tag.getByte("Pedals") & 1) != 0;
            this.brakeHeld = (tag.getByte("Pedals") & 2) != 0;
            this.wheels.read(tag);
            this.rpm = tag.getFloat("Rpm");
            this.amps = tag.getFloat("Amps");
            this.volts = tag.getFloat("Volts");
            this.tachoPowered = tag.getBoolean("TachoPowered");
            Map<Integer, List<Component>> map = new LinkedHashMap<>();

            for (Tag e : tag.getList("Connections", 10)) {
                CompoundTag t = (CompoundTag)e;
                List<Component> ends = new ArrayList<>();

                for (Tag s : t.getList("Ends", 8)) {
                    Component c = Serializer.fromJson(s.getAsString(), registries);
                    if (c != null) {
                        ends.add(c);
                    }
                }

                map.put(t.getInt("Id"), ends);
            }

            this.connections = map;
        }
    }

    public enum KeyPos {
        OFF(0.0F),
        ACC(30.0F),
        ON(60.0F),
        START(90.0F);

        public final float angle;

        KeyPos(float angle) {
            this.angle = angle;
        }

        public Component label() {
            return Component.translatable("create_engines_transmission.desk.key." + this.name().toLowerCase());
        }
    }
}
