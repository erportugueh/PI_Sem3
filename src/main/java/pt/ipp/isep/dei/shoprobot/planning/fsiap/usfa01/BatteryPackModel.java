package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

public class BatteryPackModel {

    public static final int DEFAULT_SERIES = 7;
    public static final int DEFAULT_PARALLEL = 10;
    public static final double DEFAULT_CELL_EMF_V = 3.6;
    public static final double DEFAULT_CELL_CAPACITY_AH = 3.0;
    public static final double DEFAULT_CELL_INTERNAL_RES_OHM = 0.030;
    public static final double MIN_RESERVE_FRACTION = 0.20;

    private final int seriesCount;
    private final int parallelCount;
    private final double cellEmfV;
    private final double cellCapacityAh;
    private final double cellInternalResOhm;

    public BatteryPackModel() {
        this(DEFAULT_SERIES, DEFAULT_PARALLEL, DEFAULT_CELL_EMF_V,
             DEFAULT_CELL_CAPACITY_AH, DEFAULT_CELL_INTERNAL_RES_OHM);
    }

    public BatteryPackModel(int seriesCount, int parallelCount, double cellEmfV,
                            double cellCapacityAh, double cellInternalResOhm) {
        if (seriesCount <= 0 || parallelCount <= 0) {
            throw new IllegalArgumentException("Series and parallel counts must be positive.");
        }
        this.seriesCount = seriesCount;
        this.parallelCount = parallelCount;
        this.cellEmfV = cellEmfV;
        this.cellCapacityAh = cellCapacityAh;
        this.cellInternalResOhm = cellInternalResOhm;
    }

    public double packEmfV() {
        return seriesCount * cellEmfV;
    }

    public double packInternalResistanceOhm() {
        return (seriesCount * cellInternalResOhm) / parallelCount;
    }

    public double packCapacityAh() {
        return parallelCount * cellCapacityAh;
    }

    public double maxEnergyJ() {
        return packEmfV() * packCapacityAh() * 3600.0;
    }

    public double minimumReserveEnergyJ() {
        return MIN_RESERVE_FRACTION * maxEnergyJ();
    }

    public double currentA(double loadPowerW) {
        if (loadPowerW < 0.0) {
            throw new IllegalArgumentException("Load power cannot be negative.");
        }
        if (loadPowerW == 0.0) {
            return 0.0;
        }
        double emf = packEmfV();
        double r = packInternalResistanceOhm();
        double discriminant = emf * emf - 4.0 * r * loadPowerW;
        if (discriminant < 0.0) {
            throw new IllegalStateException("Power exceeds maximum transfer capability of battery pack.");
        }
        return (emf - Math.sqrt(discriminant)) / (2.0 * r);
    }

    public double terminalVoltageV(double loadPowerW) {
        return packEmfV() - currentA(loadPowerW) * packInternalResistanceOhm();
    }

    public double jouleLossPowerW(double loadPowerW) {
        double i = currentA(loadPowerW);
        return i * i * packInternalResistanceOhm();
    }

    public boolean hasSufficientReserveAfterTrip(double initialEnergyJ, double totalConsumedEnergyJ) {
        double remainingJ = initialEnergyJ - totalConsumedEnergyJ;
        return remainingJ >= minimumReserveEnergyJ();
    }

    public String recommendedAction(double initialEnergyJ, double totalConsumedEnergyJ) {
        return hasSufficientReserveAfterTrip(initialEnergyJ, totalConsumedEnergyJ)
                ? "Continue / Complete Trip"
                : "Return to Base Station";
    }
}