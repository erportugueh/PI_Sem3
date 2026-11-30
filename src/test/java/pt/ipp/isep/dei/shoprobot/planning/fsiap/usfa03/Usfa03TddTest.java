package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa03;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Usfa03TddTest {

    private final BrakingAndDetectionCalculator calc = new BrakingAndDetectionCalculator();

    @Test
    void shouldMatchHandCalculatedBrakingStandardUnloadedDry() {
        // m_r = 35 kg, m_c = 0 kg, v = 1.0 m/s, piso seco (mu_s = 0.6)
        BrakingAndDetectionCalculator.BrakingMetrics metrics =
                calc.computeBrakingMetrics(35.0, 0.0, 1.0, SurfaceCondition.DRY);

        assertEquals(1.7142857, metrics.motorLimitDecelMps2(), 1e-6);
        assertEquals(5.8860, metrics.gripLimitDecelMps2(), 1e-4);
        assertEquals(1.7142857, metrics.effectiveDecelMps2(), 1e-6);
        assertTrue(metrics.limitedByMotor());
        assertEquals(0.3000, metrics.reactionDistanceM(), 1e-6);
        assertEquals(0.2916667, metrics.brakingDistanceM(), 1e-6);
        assertEquals(0.5916667, metrics.stoppingDistanceM(), 1e-6);
        assertEquals(0.8833333, metrics.stoppingTimeS(), 1e-6);
        assertFalse(calc.willLoadSlide(metrics.effectiveDecelMps2(), 0.40));
    }

    @Test
    void shouldMatchHandCalculatedBrakingMaxLoadWet() {
        // m_r = 35 kg, m_c = 30 kg (65 kg), v = 1.5 m/s, piso molhado (mu_s = 0.3)
        BrakingAndDetectionCalculator.BrakingMetrics metrics =
                calc.computeBrakingMetrics(35.0, 30.0, 1.5, SurfaceCondition.WET);

        assertEquals(0.9230769, metrics.motorLimitDecelMps2(), 1e-6);
        assertEquals(2.9430, metrics.gripLimitDecelMps2(), 1e-4);
        assertEquals(0.9230769, metrics.effectiveDecelMps2(), 1e-6);
        assertTrue(metrics.limitedByMotor());
        assertEquals(0.4500, metrics.reactionDistanceM(), 1e-6);
        assertEquals(1.21875, metrics.brakingDistanceM(), 1e-6);
        assertEquals(1.66875, metrics.stoppingDistanceM(), 1e-6);
        assertEquals(1.9250, metrics.stoppingTimeS(), 1e-6);
    }

    @Test
    void shouldMatchHandCalculatedLidarPhysicsAndGlassReflection() {
        double freq = calc.photonFrequencyHz(BrakingAndDetectionCalculator.LIDAR_WAVELENGTH_M);
        double energy = calc.photonEnergyJ(BrakingAndDetectionCalculator.LIDAR_WAVELENGTH_M);
        double dt1cm = calc.requiredTimeResolutionS(0.01); // 1 cm = 0.01 m
        BrakingAndDetectionCalculator.OpticalGlassReflection glass =
                calc.normalGlassReflection(1.0, 1.5);

        assertEquals(3.314917e14, freq, 1e9);
        assertEquals(2.196487e-19, energy, 1e-24);
        assertEquals(6.666667e-11, dt1cm, 1e-16);
        assertEquals(0.04, glass.reflectedFractionR0(), 1e-9);
        assertEquals(0.96, glass.transmittedFractionT0(), 1e-9);
    }
}