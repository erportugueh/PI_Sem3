package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Usfa01TddTest {

    private final EnergyModelCalculator energyCalc = new EnergyModelCalculator();
    private final BatteryPackModel batteryModel = new BatteryPackModel();
    private final LedResistorCalculator ledCalc = new LedResistorCalculator();

    @Test
    void shouldMatchHandCalculatedPowerAndEnergyPerMeterStandardCeramic() {
        double pEl = energyCalc.electricalPowerW(
                EnergyModelCalculator.STANDARD_ROBOT_MASS_KG, 
                30.0,                                       
                1.0,                                      
                FloorType.CERAMIC,                           
                0.0                                     
        );
        double ePerM = energyCalc.energyPerMeterJPerM(
                EnergyModelCalculator.STANDARD_ROBOT_MASS_KG,
                30.0,
                1.0,
                FloorType.CERAMIC,
                0.0
        );

        assertEquals(37.970625, pEl, 1e-6);
        assertEquals(37.970625, ePerM, 1e-6);
    }

    @Test
    void shouldMatchHandCalculatedWorstCaseRefrigeratedCarpet() {
        double pEl = energyCalc.electricalPowerW(
                EnergyModelCalculator.REFRIGERATED_ROBOT_MASS_KG, 
                30.0,                                          
                1.5,                                             
                FloorType.CARPET,                                
                50.0                                             
        );
        double ePerM = energyCalc.energyPerMeterJPerM(
                EnergyModelCalculator.REFRIGERATED_ROBOT_MASS_KG,
                30.0,
                1.5,
                FloorType.CARPET,
                50.0
        );

    
        assertEquals(121.3859375, pEl, 1e-6);
        assertEquals(80.9239583333, ePerM, 1e-5);
    }

    @Test
    void shouldMatchHandCalculatedBatteryPackParametersAndDischarge() {
        assertEquals(25.2, batteryModel.packEmfV(), 1e-9);
        assertEquals(0.021, batteryModel.packInternalResistanceOhm(), 1e-9);
        assertEquals(30.0, batteryModel.packCapacityAh(), 1e-9);
        assertEquals(2_721_600.0, batteryModel.maxEnergyJ(), 1e-6);
        assertEquals(544_320.0, batteryModel.minimumReserveEnergyJ(), 1e-6);

        double powerW = 121.3859375;
        assertEquals(4.8364, batteryModel.currentA(powerW), 1e-4);
        assertEquals(25.0984, batteryModel.terminalVoltageV(powerW), 1e-4);
        assertEquals(0.4912, batteryModel.jouleLossPowerW(powerW), 1e-4);

        assertEquals("Return to Base Station",
                batteryModel.recommendedAction(2_721_600.0, 2_300_000.0));
        assertEquals("Continue / Complete Trip",
                batteryModel.recommendedAction(2_721_600.0, 1_000_000.0));
    }

    @Test
    void shouldMatchHandCalculatedLedResistorsE12AndPower() {
        LedResistorCalculator.ResistorSpec red = ledCalc.calculateForLed(LedColor.RED);
        LedResistorCalculator.ResistorSpec yellow = ledCalc.calculateForLed(LedColor.YELLOW);
        LedResistorCalculator.ResistorSpec green = ledCalc.calculateForLed(LedColor.GREEN);

        assertEquals(130.0, red.exactResistanceOhm(), 1e-9);
        assertEquals(150.0, red.e12ResistanceOhm(), 1e-9);
        assertEquals(0.0112667, red.powerDissipatedW(), 1e-6);

        assertEquals(120.0, yellow.exactResistanceOhm(), 1e-9);
        assertEquals(120.0, yellow.e12ResistanceOhm(), 1e-9);
        assertEquals(0.0120, yellow.powerDissipatedW(), 1e-6);

        assertEquals(110.0, green.exactResistanceOhm(), 1e-9);
        assertEquals(120.0, green.e12ResistanceOhm(), 1e-9);
        assertEquals(0.0100833, green.powerDissipatedW(), 1e-6);
    }
}