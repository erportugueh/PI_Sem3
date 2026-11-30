package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa02;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class Usfa02Main {

    public static void main(String[] args) throws Exception {
        ThermalBalanceCalculator calc = new ThermalBalanceCalculator();
        Path outDir = Path.of("output", "usfa02");
        Files.createDirectories(outDir);

        double lengthM = 0.50;
        double widthM = 0.40;
        double heightM = 0.40;
        double volumeM3 = calc.rectangularVolumeM3(lengthM, widthM, heightM);
        double areaM2 = calc.rectangularSurfaceAreaM2(lengthM, widthM, heightM);
        double exchangedAirPerOpeningM3 = 0.50 * volumeM3; // 50% por abertura de porta

        double ambientTempC = ThermalBalanceCalculator.AMBIENT_TEMP_C;     // 22.0 °C
        double interiorTempC = ThermalBalanceCalculator.INTERIOR_TEMP_C;   // 4.0 °C
        double maxSafeTempC = ThermalBalanceCalculator.MAX_SAFE_TEMP_C;    // 8.0 °C
        double tripDurationS = 3600.0;                                     // 60 min de exemplo
        double productCoolingHeatJ = 5000.0;                               // carga térmica dos produtos (J)

        List<ThermalBalanceCalculator.WallSegmentThermal> segments = List.of(
                new ThermalBalanceCalculator.WallSegmentThermal(2400.0, false), // 40 min sem clarabóia
                new ThermalBalanceCalculator.WallSegmentThermal(1200.0, true)   // 20 min sob clarabóia
        );
        int doorOpenings = 3;

        Path csvPath = outDir.resolve("usfa02-thermal-cooling-results.csv");
        writeThermalCsv(csvPath, calc, areaM2, exchangedAirPerOpeningM3, ambientTempC, interiorTempC,
                maxSafeTempC, segments, doorOpenings, productCoolingHeatJ, tripDurationS);

        Path svgFailurePath = outDir.resolve("usfa02-failure-temperature-curve.svg");
        writeFailureTemperatureSvg(svgFailurePath, calc, areaM2, ambientTempC, interiorTempC, maxSafeTempC);

        Path svgPowerPath = outDir.resolve("usfa02-cooling-power-comparison.svg");
        writeCoolingPowerSvg(svgPowerPath, calc, areaM2, exchangedAirPerOpeningM3, ambientTempC,
                interiorTempC, segments, doorOpenings, productCoolingHeatJ, tripDurationS);

        System.out.println("Ficheiros USFA02 gerados em: " + outDir.toAbsolutePath());
    }

    private static void writeThermalCsv(Path csvPath,
                                        ThermalBalanceCalculator calc,
                                        double areaM2,
                                        double exchangedAirPerOpeningM3,
                                        double ambientTempC,
                                        double interiorTempC,
                                        double maxSafeTempC,
                                        List<ThermalBalanceCalculator.WallSegmentThermal> segments,
                                        int doorOpenings,
                                        double productCoolingHeatJ,
                                        double tripDurationS) throws Exception {
        double rTot = calc.totalThermalResistanceKW(areaM2);
        double totalHeatJ = calc.totalTripThermalEnergyJ(
                areaM2, ambientTempC, interiorTempC, segments,
                doorOpenings, exchangedAirPerOpeningM3, productCoolingHeatJ
        );

        StringBuilder sb = new StringBuilder();
        sb.append("technology,cop,r_tot_k_per_w,total_thermal_energy_j,cooling_power_p_cold_w,")
          .append("thermal_capacity_j_per_k,time_constant_tau_s,time_to_tmax_8c_s,action_for_600s_remaining\n");

        double[] capacitiesJK = {500.0, 2000.0, 5000.0};
        for (CoolingTechnology tech : CoolingTechnology.values()) {
            double pColdW = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, tech);
            for (double cTh : capacitiesJK) {
                double tauS = calc.thermalTimeConstantS(areaM2, cTh);
                double tMaxS = calc.timeToReachMaxTempS(ambientTempC, interiorTempC, maxSafeTempC, tauS);
                String action = calc.failureAction(ambientTempC, interiorTempC, maxSafeTempC, tauS, 600.0);
                sb.append(String.format(Locale.US, "%s,%.1f,%.6f,%.2f,%.4f,%.1f,%.2f,%.2f,%s\n",
                        tech.getLabel(), tech.getCop(), rTot, totalHeatJ, pColdW, cTh, tauS, tMaxS, action));
            }
        }
        Files.writeString(csvPath, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeFailureTemperatureSvg(Path svgPath,
                                                 ThermalBalanceCalculator calc,
                                                 double areaM2,
                                                 double ambientTempC,
                                                 double initialTempC,
                                                 double maxSafeTempC) throws Exception {
        int width = 920;
        int height = 520;
        int ml = 80;
        int mr = 230;
        int mt = 55;
        int mb = 70;
        int pw = width - ml - mr;
        int ph = height - mt - mb;

        double maxTimeS = 3600.0;
        double minTempC = 0.0;
        double maxTempC = 24.0;

        double[] capacities = {500.0, 2000.0, 5000.0};
        String[] labels = {"C_th = 500 J/K", "C_th = 2000 J/K", "C_th = 5000 J/K"};
        String[] colors = {"#d62728", "#1f77b4", "#2ca02c"};

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"28\" font-family=\"sans-serif\" font-size=\"15\" font-weight=\"bold\" text-anchor=\"middle\">" +
                "USFA02: Cooling Failure Temperature T(t) (T_a = 22.0 °C, T_0 = 4.0 °C)</text>\n",
                ml + pw / 2));

        // Eixos em unidades SI
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt + ph, ml + pw, mt + ph));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt, ml, mt + ph));

        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">Elapsed time t (s)</text>\n",
                ml + pw / 2, height - 18));
        svg.append(String.format(Locale.US,
                "<text x=\"22\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\" " +
                "transform=\"rotate(-90 22 %d)\">Compartment temperature T (°C)</text>\n",
                mt + ph / 2, mt + ph / 2));

        // Linha limite T_max = 8 °C
        double yTmax = mt + ph - ((maxSafeTempC - minTempC) / (maxTempC - minTempC)) * ph;
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"black\" stroke-dasharray=\"6,4\"/>\n",
                ml, yTmax, ml + pw, yTmax));

        for (int i = 0; i < capacities.length; i++) {
            double tau = calc.thermalTimeConstantS(areaM2, capacities[i]);
            StringBuilder pts = new StringBuilder();
            for (int s = 0; s <= 3600; s += 120) {
                double temp = calc.temperatureAfterFailureC(ambientTempC, initialTempC, s, tau);
                double x = ml + (s / maxTimeS) * pw;
                double y = mt + ph - ((temp - minTempC) / (maxTempC - minTempC)) * ph;
                pts.append(String.format(Locale.US, "%.1f,%.1f ", x, y));
            }
            svg.append(String.format(Locale.US,
                    "<polyline fill=\"none\" stroke=\"%s\" stroke-width=\"2.2\" points=\"%s\"/>\n",
                    colors[i], pts.toString().trim()));

            int ly = mt + 20 + i * 22;
            svg.append(String.format(Locale.US,
                    "<rect x=\"%d\" y=\"%d\" width=\"14\" height=\"14\" fill=\"%s\"/>\n",
                    ml + pw + 16, ly - 11, colors[i]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\">%s</text>\n",
                    ml + pw + 36, ly, labels[i]));
        }

        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\">T_max = 8.0 °C</text>\n",
                ml + pw + 16, mt + 20 + capacities.length * 22));
        svg.append("</svg>\n");
        Files.writeString(svgPath, svg.toString(), StandardCharsets.UTF_8);
    }

    private static void writeCoolingPowerSvg(Path svgPath,
                                             ThermalBalanceCalculator calc,
                                             double areaM2,
                                             double exchangedAirPerOpeningM3,
                                             double ambientTempC,
                                             double interiorTempC,
                                             List<ThermalBalanceCalculator.WallSegmentThermal> segments,
                                             int doorOpenings,
                                             double productCoolingHeatJ,
                                             double tripDurationS) throws Exception {
        double totalHeatJ = calc.totalTripThermalEnergyJ(
                areaM2, ambientTempC, interiorTempC, segments,
                doorOpenings, exchangedAirPerOpeningM3, productCoolingHeatJ
        );
        double pPeltier = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, CoolingTechnology.PELTIER);
        double pCompressor = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, CoolingTechnology.COMPRESSOR);

        int width = 720;
        int height = 440;
        int ml = 80;
        int mr = 180;
        int mt = 55;
        int mb = 70;
        int pw = width - ml - mr;
        int ph = height - mt - mb;
        double maxPowerW = Math.max(50.0, Math.ceil(Math.max(pPeltier, pCompressor) / 10.0) * 10.0);

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"28\" font-family=\"sans-serif\" font-size=\"15\" font-weight=\"bold\" text-anchor=\"middle\">" +
                "USFA02: Cooling Electrical Power P_cold (W)</text>\n",
                ml + pw / 2));

        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt + ph, ml + pw, mt + ph));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt, ml, mt + ph));

        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">Cooling technology</text>\n",
                ml + pw / 2, height - 18));
        svg.append(String.format(Locale.US,
                "<text x=\"22\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\" " +
                "transform=\"rotate(-90 22 %d)\">Electrical power P_cold (W)</text>\n",
                mt + ph / 2, mt + ph / 2));

        double[] powers = {pPeltier, pCompressor};
        String[] names = {"Peltier (COP=0.5)", "Compressor (COP=2.0)"};
        String[] colors = {"#d95f02", "#1b9e77"};

        for (int i = 0; i < 2; i++) {
            double bh = (powers[i] / maxPowerW) * ph;
            double bx = ml + (i == 0 ? pw * 0.20 : pw * 0.60);
            double by = mt + ph - bh;
            svg.append(String.format(Locale.US,
                    "<rect x=\"%.1f\" y=\"%.1f\" width=\"80\" height=\"%.1f\" fill=\"%s\"/>\n",
                    bx, by, bh, colors[i]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%.1f\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">%.2f W</text>\n",
                    bx + 40, by - 6, powers[i]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">%s</text>\n",
                    bx + 40, mt + ph + 22, names[i]));
        }

        svg.append("</svg>\n");
        Files.writeString(svgPath, svg.toString(), StandardCharsets.UTF_8);
    }
}