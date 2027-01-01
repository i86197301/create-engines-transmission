package dev.enginestransmission.engine;

import net.minecraft.network.chat.Component;

public enum EngineType {
    I2("i2", 'I', 2),
    I3("i3", 'I', 3),
    I4("i4", 'I', 4),
    I5("i5", 'I', 5),
    I6("i6", 'I', 6),
    I8("i8", 'I', 8),
    I10("i10", 'I', 10),
    I12("i12", 'I', 12),
    I14("i14", 'I', 14),
    V4("v4", 'V', 4),
    V6("v6", 'V', 6),
    V8("v8", 'V', 8),
    V10("v10", 'V', 10),
    V12("v12", 'V', 12),
    V16("v16", 'V', 16),
    V20("v20", 'V', 20),
    V24("v24", 'V', 24),
    W8("w8", 'W', 8),
    W12("w12", 'W', 12),
    W16("w16", 'W', 16),
    W20("w20", 'W', 20),
    W24("w24", 'W', 24),
    B2("b2", 'B', 2),
    B4("b4", 'B', 4),
    B6("b6", 'B', 6),
    B8("b8", 'B', 8),
    B12("b12", 'B', 12),
    B16("b16", 'B', 16),
    B24("b24", 'B', 24),
    BIG_I2(I2),
    BIG_I3(I3),
    BIG_I4(I4),
    BIG_I5(I5),
    BIG_I6(I6),
    BIG_I8(I8),
    BIG_I10(I10),
    BIG_I12(I12),
    BIG_I14(I14),
    BIG_V4(V4),
    BIG_V6(V6),
    BIG_V8(V8),
    BIG_V10(V10),
    BIG_V12(V12),
    BIG_V16(V16),
    BIG_V20(V20),
    BIG_V24(V24),
    BIG_W8(W8),
    BIG_W12(W12),
    BIG_W16(W16),
    BIG_W20(W20),
    BIG_W24(W24),
    BIG_B2(B2),
    BIG_B4(B4),
    BIG_B6(B6),
    BIG_B8(B8),
    BIG_B12(B12),
    BIG_B16(B16),
    BIG_B24(B24),
    INDUSTRIAL_I6(I6, 6),
    INDUSTRIAL_I8(I8, 8),
    INDUSTRIAL_V12(V12, 6),
    INDUSTRIAL_V16(V16, 8),
    INDUSTRIAL_V20(V20, 10);

    public static final int TANK_PER_4_CYL = 2000;
    public static final int MAX_RPM = 256;
    public static final int BIG_MAX_RPM = 160;
    public static final float BIG_POWER = 4.0F;
    public static final float BIG_FUEL = 2.5F;
    public static final float INDUSTRIAL_POWER = 16.0F;
    public static final float INDUSTRIAL_FUEL = 8.0F;
    public final String id;
    public final char layout;
    public final int cylinders;
    public final EngineType base;
    /** Takes several blocks across: the crank in the middle and casings around it. */
    public final boolean big;
    /** The biggest and slowest ones, 3 blocks wide and 3 tall. Always big too. */
    public final boolean industrial;
    private final int bigCells;
    private float[][] cells;
    private float[] terminals;

    EngineType(String id, char layout, int cylinders) {
        this.id = id;
        this.layout = layout;
        this.cylinders = cylinders;
        this.base = null;
        this.big = false;
        this.industrial = false;
        this.bigCells = 0;
    }

    EngineType(EngineType base) {
        this.id = "big_" + base.id;
        this.layout = base.layout;
        this.cylinders = base.cylinders;
        this.base = base;
        this.big = true;
        this.industrial = false;
        this.bigCells = 2 * base.length();
    }

    EngineType(EngineType base, int cells) {
        this.id = "industrial_" + base.id;
        this.layout = base.layout;
        this.cylinders = base.cylinders;
        this.base = base;
        this.big = true;
        this.industrial = true;
        this.bigCells = cells;
    }

    /** Blocks from the floor to the top. */
    public int height() {
        return this.industrial ? 3 : (this.big ? 2 : 1);
    }

    public float[][] cellBoxes() {
        if (this.cells == null) {
            this.cells = EngineShapeData.cells(this.id);
        }

        return this.cells;
    }

    public float[] terminals() {
        if (this.terminals == null) {
            this.terminals = this.big ? BigEngineShapeData.terminals(this.id) : EngineShapeData.terminals(this.id);
        }

        return this.terminals;
    }

    public int length() {
        return this.big ? this.bigCells : this.cellBoxes().length;
    }

    public int rearCell() {
        return this.length() - 1;
    }

    /** How many times 4 cylinders: fuels are given for an engine with 4. */
    public float cylinderScale() {
        return this.cylinders / 4.0F;
    }

    public int maxRpm() {
        return this.industrial ? 96 : (this.big ? 160 : 256);
    }

    public float powerScale() {
        return this.cylinderScale() * (this.industrial ? INDUSTRIAL_POWER : (this.big ? BIG_POWER : 1.0F));
    }

    public float fuelScale() {
        return this.cylinderScale() * (this.industrial ? INDUSTRIAL_FUEL : (this.big ? BIG_FUEL : 1.0F));
    }

    public int tankCapacity() {
        return Math.round(2000.0F * this.fuelScale());
    }

    public String displayName() {
        return (this.big ? this.base.id : this.id).toUpperCase();
    }

    public Component title() {
        return this.big
            ? Component.translatable("create_engines_transmission.engine." + (this.industrial ? "industrial_title" : "big_title"), this.displayName())
            : Component.literal(this.displayName());
    }

    public static EngineType byId(String id) {
        for (EngineType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }

        return null;
    }
}
