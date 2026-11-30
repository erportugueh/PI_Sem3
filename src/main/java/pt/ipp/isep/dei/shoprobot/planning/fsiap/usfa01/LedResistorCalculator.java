package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

public class LedResistorCalculator {

    public static final double GPIO_VOLTAGE_V = 3.3;
    public static final double TARGET_CURRENT_A = 0.010; // 10 mA

    private static final double[] E12_BASE = {
        1.0, 1.2, 1.5, 1.8, 2.2, 2.7, 3.3, 3.9, 4.7, 5.6, 6.8, 8.2
    };

    public record ResistorSpec(double exactResistanceOhm, double e12ResistanceOhm,
                               double actualCurrentA, double powerDissipatedW) {}

    public double exactResistanceOhm(LedColor color) {
        return (GPIO_VOLTAGE_V - color.getForwardVoltageV()) / TARGET_CURRENT_A;
    }

 
    public double selectE12AtLeast(double requiredOhm) {
        if (requiredOhm <= 0.0) {
            throw new IllegalArgumentException("Required resistance must be positive.");
        }
        for (int decade = 1; decade <= 1000; decade *= 10) {
            for (double base : E12_BASE) {
                double candidate = base * decade;
                if (candidate + 1e-9 >= requiredOhm) {
                    return candidate;
                }
            }
        }
        throw new IllegalArgumentException("No E12 value found for resistance: " + requiredOhm);
    }

    public ResistorSpec calculateForLed(LedColor color) {
        double exactR = exactResistanceOhm(color);
        double e12R = selectE12AtLeast(exactR);
        double actualI = (GPIO_VOLTAGE_V - color.getForwardVoltageV()) / e12R;
        double powerW = actualI * actualI * e12R;
        return new ResistorSpec(exactR, e12R, actualI, powerW);
    }
}