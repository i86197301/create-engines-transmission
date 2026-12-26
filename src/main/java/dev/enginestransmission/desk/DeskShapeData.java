package dev.enginestransmission.desk;

final class DeskShapeData {
    static final double[] LOCK_FOOT = new double[]{-1.6, -1.6, 1.6, 1.6};
    static final double[] LOCK_PIVOT = new double[]{0.0, 1.5, 0.0};
    static final double[][] LOCK_FIXED = new double[][]{
        {-1.5, 0.0, -1.5, 1.5, 1.0, 1.5}, {-1.0, 1.0, -1.0, 1.0, 1.5, 1.0}, {-0.25, 1.5, -0.25, 0.25, 1.55, 0.25}
    };
    static final double[][] LOCK_MOVING = new double[][]{{-0.4, 0.0, -0.4, 0.4, 1.0, 0.4}, {-1.6, 1.0, -0.4, 1.6, 3.0, 0.4}, {-0.8, 1.5, -0.5, 0.8, 2.7, 0.5}};
    static final double[] THROTTLE_FOOT = new double[]{-1.5, -2.8, 1.5, 2.8};
    static final double[] THROTTLE_PIVOT = new double[]{0.0, 0.5, 0.0};
    static final double[][] THROTTLE_FIXED = new double[][]{{-1.5, 0.0, -2.8, 1.5, 0.5, 2.8}, {-0.4, 0.5, -2.4, 0.4, 0.55, 2.4}};
    static final double[][] THROTTLE_MOVING = new double[][]{{-0.4, 0.0, -0.4, 0.4, 3.0, 0.4}, {-1.0, 3.0, -1.0, 1.0, 4.4, 1.0}};
    static final double[] TACHOMETER_FOOT = new double[]{-2.4, -2.4, 2.4, 2.4};
    static final double[] TACHOMETER_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] TACHOMETER_FIXED = new double[][]{
        {-2.4, 0.0, -2.4, 2.4, 0.6, 2.4}, {-2.0, 0.6, -2.0, 2.0, 0.7, 2.0}, {-2.0, 0.7, 1.2, -1.2, 0.72, 2.0}, {-0.4, 0.7, -0.4, 0.4, 0.9, 0.4}
    };
    static final double[][] TACHOMETER_MOVING = new double[0][];
    static final double[] AMMETER_FOOT = new double[]{-2.4, -2.4, 2.4, 2.4};
    static final double[] AMMETER_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] AMMETER_FIXED = new double[][]{
        {-2.4, 0.0, -2.4, 2.4, 0.6, 2.4}, {-2.0, 0.6, -2.0, 2.0, 0.7, 2.0}, {-2.0, 0.7, 1.2, -1.2, 0.72, 2.0}, {-0.4, 0.7, -0.4, 0.4, 0.9, 0.4}
    };
    static final double[][] AMMETER_MOVING = new double[0][];
    static final double[] SPEEDOMETER_FOOT = new double[]{-2.4, -2.4, 2.4, 2.4};
    static final double[] SPEEDOMETER_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] SPEEDOMETER_FIXED = new double[][]{
        {-2.4, 0.0, -2.4, 2.4, 0.6, 2.4}, {-2.0, 0.6, -2.0, 2.0, 0.7, 2.0}, {-0.4, 0.7, -0.4, 0.4, 0.9, 0.4}
    };
    static final double[][] SPEEDOMETER_MOVING = new double[0][];
    static final double[] PARKING_BRAKE_FOOT = new double[]{-1.5, -2.1, 1.5, 2.1};
    static final double[] PARKING_BRAKE_PIVOT = new double[]{0.0, 0.8, 0.0};
    static final double[][] PARKING_BRAKE_FIXED = new double[][]{
        {-1.5, 0.0, -2.1, 1.5, 0.4, 2.1}, {-0.75, 0.4, -0.75, 0.75, 1.1, 0.75}, {-0.4, 0.4, 1.1, 0.4, 0.65, 1.8}
    };
    static final double[][] PARKING_BRAKE_MOVING = new double[][]{{-0.25, 0.0, -0.25, 0.25, 2.1, 0.25}, {-0.95, 2.1, -0.45, 0.95, 3.0, 0.45}};
    static final double[] SWITCH_FOOT = new double[]{-1.42, -2.3, 1.42, 1.42};
    static final double[] SWITCH_PIVOT = new double[]{0.0, 0.7, 0.0};
    static final double[][] SWITCH_FIXED = new double[][]{{-1.4, -2.1, -1.4, 1.4, 1.4, 1.4}, {-1.4, 0.0, -2.28, 1.4, 1.3, -1.46}};
    static final double[][] SWITCH_MOVING = new double[][]{{-0.7, 0.0, -0.7, 0.7, 2.8, 0.7}};
    static final double[] DOUBLE_SWITCH_FOOT = new double[]{-2.82, -2.3, 2.82, 1.42};
    static final double[] DOUBLE_SWITCH_PIVOT = new double[]{0.0, 0.7, 0.0};
    static final double[][] DOUBLE_SWITCH_FIXED = new double[][]{
        {-2.8, -2.1, -1.4, 0.0, 1.4, 1.4}, {0.0, -2.1, -1.4, 2.8, 1.4, 1.4}, {-2.8, 0.0, -2.28, 2.8, 1.3, -1.46}
    };
    static final double[][] DOUBLE_SWITCH_MOVING = new double[][]{
        {-2.1, 0.0, -0.7, -0.7, 2.8, 0.7}, {0.7, 0.0, -0.7, 2.1, 2.8, 0.7}, {-0.7, 1.9, -0.4, 0.7, 2.6, 0.4}
    };
    static final double[] MOMENTARY_SWITCH_FOOT = new double[]{-1.42, -2.3, 1.42, 1.42};
    static final double[] MOMENTARY_SWITCH_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] MOMENTARY_SWITCH_FIXED = new double[][]{{-1.4, -2.1, -1.4, 1.4, 1.4, 1.4}, {-1.4, 0.0, -2.28, 1.4, 1.3, -1.46}};
    static final double[][] MOMENTARY_SWITCH_MOVING = new double[][]{{-1.05, 0.7, -1.05, 1.05, 2.1, 1.05}};
    static final double[] EMERGENCY_STOP_FOOT = new double[]{-1.52, -2.38, 1.52, 1.52};
    static final double[] EMERGENCY_STOP_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] EMERGENCY_STOP_FIXED = new double[][]{{-1.5, -1.5, -1.5, 1.5, 1.0, 1.5}, {-1.5, 0.0, -2.36, 1.5, 1.3, -1.54}};
    static final double[][] EMERGENCY_STOP_MOVING = new double[][]{{-0.5, 1.0, -0.5, 0.5, 2.5, 0.5}, {-1.0, 2.5, -1.0, 1.0, 3.5, 1.0}};
    static final double[] ROUTE_SELECTOR_FOOT = new double[]{-2.0, -1.8, 2.0, 2.2};
    static final double[] ROUTE_SELECTOR_PIVOT = new double[]{0.0, 0.5, 0.0};
    static final double[][] ROUTE_SELECTOR_FIXED = new double[][]{
        {-2.0, 0.0, -1.8, 2.0, 0.5, 2.2}, {1.1, 0.5, 0.9, 1.8, 0.55, 1.6}, {-0.3, 0.5, 1.4, 0.3, 0.55, 2.0}, {-1.8, 0.5, 0.9, -1.1, 0.55, 1.6}
    };
    static final double[][] ROUTE_SELECTOR_MOVING = new double[][]{
        {-0.9, 0.0, -0.9, 0.9, 0.9, 0.9}, {-0.35, 0.1, -1.1, 0.35, 1.5, 1.3}, {-0.15, 1.5, 0.3, 0.15, 1.55, 1.2}
    };
    static final double[] DOOR_BUTTON_FOOT = new double[]{-1.7, -1.8, 1.7, 2.2};
    static final double[] DOOR_BUTTON_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] DOOR_BUTTON_FIXED = new double[][]{
        {-1.7, 0.0, -1.8, 1.7, 0.5, 2.2},
        {-1.3, 0.5, 1.0, -0.2, 0.54, 1.9},
        {0.2, 0.5, 1.0, 1.3, 0.54, 1.9},
        {-1.05, 0.54, 1.35, -0.45, 0.56, 1.75},
        {0.45, 0.54, 1.35, 1.05, 0.56, 1.75},
        {-1.1, 0.5, -1.5, 1.1, 0.75, 0.7}
    };
    static final double[][] DOOR_BUTTON_MOVING = new double[][]{{-0.85, 0.0, -1.25, 0.85, 1.4, 0.45}};
    static final double[] MOTOR_CONTROLLER_FOOT = new double[]{-1.6, -2.95, 1.6, 2.95};
    static final double[] MOTOR_CONTROLLER_PIVOT = new double[]{0.0, 0.5, 0.0};
    static final double[][] MOTOR_CONTROLLER_FIXED = new double[][]{
        {-1.6, 0.0, -2.95, 1.6, 0.45, 2.95},
        {-1.38, 0.45, -2.7, 1.38, 0.6, 2.7},
        {-0.3, 0.6, -2.4, 0.3, 0.64, 2.4},
        {-1.2, 0.6, -2.2, -0.6, 0.64, -1.96},
        {0.6, 0.6, -2.2, 1.2, 0.64, -1.96},
        {-1.2, 0.6, -1.36, -0.6, 0.64, -1.12},
        {0.6, 0.6, -1.36, 1.2, 0.64, -1.12},
        {-1.2, 0.6, -0.52, -0.6, 0.64, -0.28},
        {0.6, 0.6, -0.52, 1.2, 0.64, -0.28},
        {-1.2, 0.6, 0.32, -0.6, 0.64, 0.56},
        {0.6, 0.6, 0.32, 1.2, 0.64, 0.56},
        {-1.2, 0.6, 1.16, -0.6, 0.64, 1.4},
        {0.6, 0.6, 1.16, 1.2, 0.64, 1.4},
        {-1.2, 0.6, 2.0, -0.6, 0.64, 2.24},
        {0.6, 0.6, 2.0, 1.2, 0.64, 2.24}
    };
    static final double[][] MOTOR_CONTROLLER_MOVING = new double[][]{
        {-0.3, 0.0, -0.3, 0.3, 3.1, 0.3}, {-1.35, 3.1, -0.55, 1.35, 4.2, 0.55}, {-1.6, 3.2, -0.45, -1.35, 4.1, 0.45}, {1.35, 3.2, -0.45, 1.6, 4.1, 0.45}
    };
    static final double[] REVERSER_FOOT = new double[]{-2.0, -1.9, 1.6, 1.9};
    static final double[] REVERSER_PIVOT = new double[]{0.0, 1.1, 0.0};
    static final double[][] REVERSER_FIXED = new double[][]{
        {-1.6, 0.0, -1.6, 1.6, 0.5, 1.6},
        {-0.9, 0.5, -0.9, 0.9, 1.1, 0.9},
        {-0.4, 1.1, -0.4, 0.4, 1.13, 0.4},
        {-1.55, 0.5, -0.25, -1.05, 0.54, 0.25},
        {-1.4, 0.5, 0.95, -0.8, 0.54, 1.5},
        {-1.4, 0.5, -1.5, -0.8, 0.54, -0.95}
    };
    static final double[][] REVERSER_MOVING = new double[][]{
        {-0.4, -0.4, -0.4, 0.4, 0.6, 0.4}, {-1.6, 0.6, -0.45, 0.6, 1.35, 0.45}, {-1.95, 0.55, -0.6, -1.15, 2.2, 0.6}
    };
    static final double[] STEERING_WHEEL_FOOT = new double[]{-3.86, -3.86, 3.86, 3.86};
    static final double[] STEERING_WHEEL_PIVOT = new double[]{0.0, 0.0, 0.0};
    static final double[][] STEERING_WHEEL_FIXED = new double[][]{{-1.65, -1.1, -1.65, 1.65, 1.65, 1.65}};
    static final double[][] STEERING_WHEEL_MOVING = new double[][]{
        {-1.1, 1.65, -1.1, 1.1, 2.75, 1.1},
        {-1.0725, 2.7225, 2.7225, 1.0725, 3.8775, 3.8775},
        {1.1, 1.705, -0.55, 3.85, 2.805, 0.55, 2.0, 22.5, 1.1, 1.705, 0.0},
        {-3.85, 1.705, -0.55, -1.1, 2.805, 0.55, 2.0, -22.5, -1.1, 1.705, 0.0},
        {2.75, 2.75, -1.595, 3.85, 3.85, 1.595},
        {2.75, 2.75, -1.595, 3.85, 3.85, 1.595, 1.0, -45.0, 0.0, 3.3, 0.0},
        {-1.595, 2.75, 2.75, 1.595, 3.85, 3.85},
        {-3.85, 2.75, -1.595, -2.75, 3.85, 1.595, 1.0, 45.0, 0.0, 3.3, 0.0},
        {-3.85, 2.75, -1.595, -2.75, 3.85, 1.595},
        {-1.595, 2.75, -3.85, 1.595, 3.85, -2.75, 1.0, 45.0, 0.0, 3.3, 0.0},
        {-1.595, 2.75, -3.85, 1.595, 3.85, -2.75},
        {2.75, 2.75, -1.595, 3.85, 3.85, 1.595, 1.0, 45.0, 0.0, 3.3, 0.0}
    };
    static final double[] GAS_PEDAL_FOOT = new double[]{-1.2, -3.0, 1.2, 3.0};
    static final double[] GAS_PEDAL_PIVOT = new double[]{0.0, 0.6, -2.4};
    static final double[][] GAS_PEDAL_FIXED = new double[][]{{-1.1, 0.0, -3.0, 1.1, 0.3, -1.4}, {-0.8, 0.3, -2.8, 0.8, 0.9, -2.0}};
    static final double[][] GAS_PEDAL_MOVING = new double[][]{
        {-1.0, 0.0, -0.2, 1.0, 0.35, 4.8}, {-0.85, 0.35, 0.6, 0.85, 0.5, 1.3}, {-0.85, 0.35, 1.8, 0.85, 0.5, 2.5}, {-0.85, 0.35, 3.0, 0.85, 0.5, 3.7}
    };
    static final double[] BRAKE_PEDAL_FOOT = new double[]{-1.6, -3.0, 1.6, 3.0};
    static final double[] BRAKE_PEDAL_PIVOT = new double[]{0.0, 0.6, -2.4};
    static final double[][] BRAKE_PEDAL_FIXED = new double[][]{{-1.1, 0.0, -3.0, 1.1, 0.3, -1.4}, {-0.8, 0.3, -2.8, 0.8, 0.9, -2.0}};
    static final double[][] BRAKE_PEDAL_MOVING = new double[][]{
        {-0.4, 0.0, -0.2, 0.4, 0.35, 3.0}, {-1.5, 0.0, 2.8, 1.5, 0.35, 4.8}, {-1.4, 0.35, 2.9, 1.4, 0.6, 4.7}, {-1.4, 0.6, 3.6, 1.4, 0.65, 4.0}
    };

    private DeskShapeData() {
    }
}
