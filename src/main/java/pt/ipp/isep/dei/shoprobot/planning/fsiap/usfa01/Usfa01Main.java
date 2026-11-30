package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

import java.nio.file.Path;

public class Usfa01Main {

    public static void main(String[] args) throws Exception {
        EnergyModelCalculator energyCalc = new EnergyModelCalculator();
        Usfa01ArtifactsExporter exporter = new Usfa01ArtifactsExporter(energyCalc);

        Path outDir = Path.of("output", "usfa01");

        Path csvPath = outDir.resolve("usfa01-step-energy-calibration.csv");
        exporter.exportStepEnergyCsv(
                csvPath,
                EnergyModelCalculator.STANDARD_ROBOT_MASS_KG,
                15.0,
                1.0,
                FloorType.CERAMIC,
                0.0,
                100.0, 
                600.0 
        );

        Path svgStdPath = outDir.resolve("usfa01-energy-per-meter-standard-v1.0.svg");
        exporter.exportEnergyPerMeterSvg(svgStdPath, false, 1.0, 0.0);

        Path svgRefPath = outDir.resolve("usfa01-energy-per-meter-refrigerated-v1.0.svg");
        exporter.exportEnergyPerMeterSvg(svgRefPath, true, 1.0, 50.0);

        System.out.println("Ficheiros gerados com sucesso em: " + outDir.toAbsolutePath());
    }
}