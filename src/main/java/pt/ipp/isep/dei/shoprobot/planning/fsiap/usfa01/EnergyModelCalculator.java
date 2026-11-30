package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

import java.util.List;

public class EnergyModelCalculator {

    public static final double GRAVITY_M_S2 = 9.81;
    public static final double STANDARD_ROBOT_MASS_KG = 35.0;
    public static final double REFRIGERATED_ROBOT_MASS_KG = 45.0;
    public static final double MAX_LOAD_KG = 30.0;
    public static final double MOTOR_EFFICIENCY = 0.80;
    public static final double AUXILIARY_POWER_W = 30.0;
    public static final double AIR_DENSITY_KG_M3 = 1.2;

    public record Segment(double distanceM, double speedMps, double coolingPowerW) {}

    public double rollingResistanceForceN(double robotMassKg, double loadMassKg, FloorType floor) {
        validateMass(robotMassKg, "robotMassKg");
        validateLoad(loadMassKg);
        return floor.getCrr() * (robotMassKg + loadMassKg) * GRAVITY_M_S2;
    }

    public double electricalPowerW(double robotMassKg, double loadMassKg, double speedMps,
                                   FloorType floor, double coolingPowerW) {
        validateSpeed(speedMps);
        validateNonNegative(coolingPowerW, "coolingPowerW");
        double fRr = rollingResistanceForceN(robotMassKg, loadMassKg, floor);
        return (fRr * speedMps) / MOTOR_EFFICIENCY + AUXILIARY_POWER_W + coolingPowerW;
    }

    public double energyPerMeterJPerM(double robotMassKg, double loadMassKg, double speedMps,
                                      FloorType floor, double coolingPowerW) {
        validateSpeed(speedMps);
        double pEl = electricalPowerW(robotMassKg, loadMassKg, speedMps, floor, coolingPowerW);
        return pEl / speedMps;
    }

    public double tripEnergyJ(double robotMassKg, double loadMassKg, FloorType floor,
                              List<Segment> segments, double waitTimeS, double waitCoolingPowerW) {
        validateNonNegative(waitTimeS, "waitTimeS");
        validateNonNegative(waitCoolingPowerW, "waitCoolingPowerW");

        double movingEnergyJ = 0.0;
        if (segments != null) {
            for (Segment seg : segments) {
                validateNonNegative(seg.distanceM(), "distanceM");
                validateSpeed(seg.speedMps());
                double pEl = electricalPowerW(robotMassKg, loadMassKg, seg.speedMps(), floor, seg.coolingPowerW());
                movingEnergyJ += pEl * (seg.distanceM() / seg.speedMps());
            }
        }

        double stationaryEnergyJ = (AUXILIARY_POWER_W + waitCoolingPowerW) * waitTimeS;
        return movingEnergyJ + stationaryEnergyJ;
    }

    public double dragForceN(double dragCoefficient, double frontalAreaM2, double speedMps) {
        validateNonNegative(dragCoefficient, "dragCoefficient");
        validateNonNegative(frontalAreaM2, "frontalAreaM2");
        validateSpeed(speedMps);
        return 0.5 * AIR_DENSITY_KG_M3 * dragCoefficient * frontalAreaM2 * speedMps * speedMps;
    }

    private void validateMass(double value, String name) {
        if (value <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive.");
        }
    }

    private void validateLoad(double loadMassKg) {
        if (loadMassKg < 0.0 || loadMassKg > MAX_LOAD_KG) {
            throw new IllegalArgumentException("Load must be between 0 and " + MAX_LOAD_KG + " kg.");
        }
    }

    private void validateSpeed(double speedMps) {
        if (speedMps <= 0.0) {
            throw new IllegalArgumentException("Speed must be positive.");
        }
    }

    private void validateNonNegative(double value, String name) {
        if (value < 0.0) {
            throw new IllegalArgumentException(name + " cannot be negative.");
        }
    }
}