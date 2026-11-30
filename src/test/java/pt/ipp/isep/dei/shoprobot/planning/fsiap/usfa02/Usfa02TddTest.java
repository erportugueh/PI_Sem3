package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa02;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Usfa02TddTest {

    private final ThermalBalanceCalculator calc = new ThermalBalanceCalculator();

    @Test
    void shouldMatchHandCalculatedVolumeAreaAndThermalResistances() {
        double volumeM3 = calc.rectangularVolumeM3(0.50, 0.40, 0.40);
        double areaM2 = calc.rectangularSurfaceAreaM2(0.50, 0.40, 0.40);
        ThermalBalanceCalculator.LayerResistanceBreakdown res = calc.resistanceBreakdownKW(areaM2);

        assertEquals(0.080, volumeM3, 1e-9);
        assertEquals(1.12, areaM2, 1e-9);
        assertEquals(0.1785714, res.interiorConvectionKW(), 1e-6);
        assertEquals(1.0714286, res.insulationConductionKW(), 1e-6);
        assertEquals(0.0892857, res.exteriorConvectionKW(), 1e-6);
        assertEquals(1.3392857, res.totalResistanceKW(), 1e-6);
    }

    @Test
    void shouldMatchHandCalculatedSolAirWallHeatDoorOpeningAndCopPower() {
        double areaM2 = 1.12;
        assertEquals(31.0, calc.solAirTemperatureC(22.0), 1e-9);

        assertEquals(13.44, calc.wallHeatTransferW(areaM2, 22.0, 4.0, false), 1e-6);
        assertEquals(20.16, calc.wallHeatTransferW(areaM2, 22.0, 4.0, true), 1e-6);

        assertEquals(868.32, calc.doorOpeningHeatJ(0.040, 22.0, 4.0), 1e-6);

        assertEquals(26.88, calc.coolingElectricalPowerW(13.44, 1.0, CoolingTechnology.PELTIER), 1e-6);
        assertEquals(6.72, calc.coolingElectricalPowerW(13.44, 1.0, CoolingTechnology.COMPRESSOR), 1e-6);
    }

    @Test
    void shouldMatchHandCalculatedTimeToMaxTempAndFailureAction() {
        double areaM2 = 1.12;
        double cThermal = 2000.0; // J/K (caso de teste manual)
        double tauS = calc.thermalTimeConstantS(areaM2, cThermal); // 2678.5714 s
        double tMaxS = calc.timeToReachMaxTempS(22.0, 4.0, 8.0, tauS); // 673.1636 s

        assertEquals(2678.5714286, tauS, 1e-5);
        assertEquals(673.1636, tMaxS, 1e-3);

        assertEquals("Continue", calc.failureAction(22.0, 4.0, 8.0, tauS, 480.0));
        assertEquals("Call António", calc.failureAction(22.0, 4.0, 8.0, tauS, 1200.0));
    }
}