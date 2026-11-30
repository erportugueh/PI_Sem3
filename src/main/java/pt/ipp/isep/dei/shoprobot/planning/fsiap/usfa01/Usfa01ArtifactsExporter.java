package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class Usfa01ArtifactsExporter {

    private final EnergyModelCalculator energyCalc;

    public Usfa01ArtifactsExporter(EnergyModelCalculator energyCalc) {
        this.energyCalc = energyCalc;
    }

 
    public void exportStepEnergyCsv(Path outputPath, double robotMassKg, double loadMassKg,
                                    double speedMps, FloorType floor, double coolingPowerW,
                                    double sampleSegmentDistanceM, double stepDurationS) throws IOException {
        double pMovingW = energyCalc.electricalPowerW(robotMassKg, loadMassKg, speedMps, floor, coolingPowerW);
        double eMovingJ = pMovingW * (sampleSegmentDistanceM / speedMps);
        double eStationaryJ = (EnergyModelCalculator.AUXILIARY_POWER_W + coolingPowerW) * stepDurationS;

        StringBuilder sb = new StringBuilder();
        sb.append("step_type,power_w,duration_s,energy_j,energy_wh\n");
        sb.append(String.format(Locale.US, "moving,%.4f,%.2f,%.4f,%.6f\n",
                pMovingW, sampleSegmentDistanceM / speedMps, eMovingJ, eMovingJ / 3600.0));
        sb.append(String.format(Locale.US, "stationary_pause_elevator_delivery,%.4f,%.2f,%.4f,%.6f\n",
                EnergyModelCalculator.AUXILIARY_POWER_W + coolingPowerW, stepDurationS,
                eStationaryJ, eStationaryJ / 3600.0));

        Files.createDirectories(outputPath.getParent());
        Files.writeString(outputPath, sb.toString(), StandardCharsets.UTF_8);
    }


    public void exportEnergyPerMeterSvg(Path outputPath, boolean refrigerated,
                                       double speedMps, double coolingPowerW) throws IOException {
        double robotMass = refrigerated
                ? EnergyModelCalculator.REFRIGERATED_ROBOT_MASS_KG
                : EnergyModelCalculator.STANDARD_ROBOT_MASS_KG;

        int width = 760;
        int height = 460;
        int marginLeft = 80;
        int marginRight = 40;
        int marginTop = 50;
        int marginBottom = 70;
        int plotW = width - marginLeft - marginRight;
        int plotH = height - marginTop - marginBottom;

        double maxLoad = 30.0;
        double maxEnergyJPerM = 120.0;

        String[] colors = {"#1f77b4", "#ff7f0e", "#2ca02c"};
        FloorType[] floors = FloorType.values();

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"28\" font-family=\"sans-serif\" font-size=\"15\" font-weight=\"bold\" text-anchor=\"middle\">" +
                "Energy per Meter vs Load (%s, v = %.1f m/s)</text>\n",
                width / 2, refrigerated ? "Refrigerated" : "Standard", speedMps));

        // Eixos
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                marginLeft, marginTop + plotH, marginLeft + plotW, marginTop + plotH));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                marginLeft, marginTop, marginLeft, marginTop + plotH));

        // Rótulos dos eixos (SI)
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">Load mass m_c (kg)</text>\n",
                marginLeft + plotW / 2, height - 18));
        svg.append(String.format(Locale.US,
                "<text x=\"22\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\" " +
                "transform=\"rotate(-90 22 %d)\">Energy per meter (J/m)</text>\n",
                marginTop + plotH / 2, marginTop + plotH / 2));

        // Curvas por piso
        for (int f = 0; f < floors.length; f++) {
            StringBuilder points = new StringBuilder();
            for (int load = 0; load <= 30; load += 5) {
                double eM = energyCalc.energyPerMeterJPerM(robotMass, load, speedMps, floors[f], coolingPowerW);
                double x = marginLeft + (load / maxLoad) * plotW;
                double y = marginTop + plotH - (Math.min(eM, maxEnergyJPerM) / maxEnergyJPerM) * plotH;
                points.append(String.format(Locale.US, "%.1f,%.1f ", x, y));
            }
            svg.append(String.format(Locale.US,
                    "<polyline fill=\"none\" stroke=\"%s\" stroke-width=\"2.5\" points=\"%s\"/>\n",
                    colors[f], points.toString().trim()));

            // Legenda
            int legX = marginLeft + 20 + f * 180;
            int legY = marginTop + 18;
            svg.append(String.format(Locale.US,
                    "<rect x=\"%d\" y=\"%d\" width=\"14\" height=\"14\" fill=\"%s\"/>\n",
                    legX, legY - 11, colors[f]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\">%s (C_rr=%.3f)</text>\n",
                    legX + 20, legY, floors[f].getLabel(), floors[f].getCrr()));
        }

        svg.append("</svg>\n");
        Files.createDirectories(outputPath.getParent());
        Files.writeString(outputPath, svg.toString(), StandardCharsets.UTF_8);
    }
}