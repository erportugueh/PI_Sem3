package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa02;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class Usfa02Main {

    private record ScenarioSpec(String csvKey, String chartLabel, List<ThermalBalanceCalculator.WallSegmentThermal> segments, int doorOpenings) {}

    public static void main(String[] args) throws Exception {
        ThermalBalanceCalculator calc = new ThermalBalanceCalculator();
        Path outDir = Path.of("output", "usfa02");
        Files.createDirectories(outDir);

        // Dimensões interiores compatíveis com 80 L: 0.50 m x 0.40 m x 0.40 m = 0.080 m^3
        double lengthM = 0.50;
        double widthM = 0.40;
        double heightM = 0.40;
        double volumeM3 = calc.rectangularVolumeM3(lengthM, widthM, heightM);
        double areaM2 = calc.rectangularSurfaceAreaM2(lengthM, widthM, heightM);
        double exchangedAirPerOpeningM3 = 0.50 * volumeM3; // 50% de troca de ar por abertura

        double ambientTempC = ThermalBalanceCalculator.AMBIENT_TEMP_C;     // 22.0 °C
        double interiorTempC = ThermalBalanceCalculator.INTERIOR_TEMP_C;   // 4.0 °C
        double maxSafeTempC = ThermalBalanceCalculator.MAX_SAFE_TEMP_C;    // 8.0 °C
        double tripDurationS = 3600.0;                                     // 60 min (3600 s)
        double productCoolingHeatJ = 0.0;                                  // carga adicional dos produtos (J)

        List<ScenarioSpec> scenarios = List.of(
                new ScenarioSpec(
                        "shade_only_0_openings",
                        "1. Paredes (sombra)",
                        List.of(new ThermalBalanceCalculator.WallSegmentThermal(tripDurationS, false)),
                        0
                ),
                new ScenarioSpec(
                        "shade_3_door_openings",
                        "2. Paredes + 3 portas",
                        List.of(new ThermalBalanceCalculator.WallSegmentThermal(tripDurationS, false)),
                        3
                ),
                new ScenarioSpec(
                        "50pct_skylight_3_openings",
                        "3. 50% clarabóia + 3 portas",
                        List.of(
                                new ThermalBalanceCalculator.WallSegmentThermal(tripDurationS * 0.5, false),
                                new ThermalBalanceCalculator.WallSegmentThermal(tripDurationS * 0.5, true)
                        ),
                        3
                ),
                new ScenarioSpec(
                        "100pct_skylight_3_openings",
                        "4. 100% clarabóia + 3 portas",
                        List.of(new ThermalBalanceCalculator.WallSegmentThermal(tripDurationS, true)),
                        3
                )
        );

        // 1. Exportar CSV completo (NFR03)
        writeFullThermalCsv(
                outDir.resolve("usfa02-thermal-cooling-results.csv"),
                calc, areaM2, exchangedAirPerOpeningM3, ambientTempC, interiorTempC,
                maxSafeTempC, scenarios, productCoolingHeatJ, tripDurationS
        );

        // 2. Gráfico SVG 1: Evolução térmica T(t) após falha de refrigeração (com grelha, ticks SI e 4 curvas)
        writeDetailedFailureTemperatureSvg(
                outDir.resolve("usfa02-failure-temperature-curve.svg"),
                calc, areaM2, ambientTempC, interiorTempC, maxSafeTempC
        );

        // 3. Gráfico SVG 2: Potência elétrica P_cold (W) — Peltier vs. Compressor nos 4 cenários
        writeDetailedCoolingPowerSvg(
                outDir.resolve("usfa02-cooling-power-comparison.svg"),
                calc, areaM2, exchangedAirPerOpeningM3, ambientTempC, interiorTempC,
                scenarios, productCoolingHeatJ, tripDurationS
        );

        System.out.println("Artefactos USFA02 completos gerados em: " + outDir.toAbsolutePath());
    }

    private static void writeFullThermalCsv(Path csvPath,
                                            ThermalBalanceCalculator calc,
                                            double areaM2,
                                            double exchangedAirPerOpeningM3,
                                            double ambientTempC,
                                            double interiorTempC,
                                            double maxSafeTempC,
                                            List<ScenarioSpec> scenarios,
                                            double productCoolingHeatJ,
                                            double tripDurationS) throws Exception {
        double rTot = calc.totalThermalResistanceKW(areaM2);
        double[] capacitiesJK = {500.0, 2000.0, 5000.0, 10000.0};

        StringBuilder sb = new StringBuilder();
        sb.append("scenario,technology,cop,r_tot_k_per_w,avg_thermal_load_w,cooling_electrical_power_p_cold_w,")
          .append("thermal_capacity_j_per_k,time_constant_tau_s,time_to_tmax_8c_s,time_to_tmax_8c_min,action_for_600s_remaining\n");

        for (ScenarioSpec scen : scenarios) {
            double totalHeatJ = calc.totalTripThermalEnergyJ(
                    areaM2, ambientTempC, interiorTempC, scen.segments(),
                    scen.doorOpenings(), exchangedAirPerOpeningM3, productCoolingHeatJ
            );
            double avgThermalPowerW = totalHeatJ / tripDurationS;

            for (CoolingTechnology tech : CoolingTechnology.values()) {
                double pColdW = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, tech);
                for (double cTh : capacitiesJK) {
                    double tauS = calc.thermalTimeConstantS(areaM2, cTh);
                    double tMaxS = calc.timeToReachMaxTempS(ambientTempC, interiorTempC, maxSafeTempC, tauS);
                    String action = calc.failureAction(ambientTempC, interiorTempC, maxSafeTempC, tauS, 600.0);

                    sb.append(String.format(Locale.US,
                            "%s,%s,%.1f,%.6f,%.4f,%.4f,%.1f,%.2f,%.2f,%.2f,%s\n",
                            scen.csvKey(), tech.getLabel(), tech.getCop(), rTot,
                            avgThermalPowerW, pColdW, cTh, tauS, tMaxS, tMaxS / 60.0, action));
                }
            }
        }

        Files.writeString(csvPath, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeDetailedFailureTemperatureSvg(Path svgPath,
                                                         ThermalBalanceCalculator calc,
                                                         double areaM2,
                                                         double ambientTempC,
                                                         double initialTempC,
                                                         double maxSafeTempC) throws Exception {
        int width = 980;
        int height = 540;
        int ml = 85;
        int mr = 255;
        int mt = 60;
        int mb = 75;
        int pw = width - ml - mr;
        int ph = height - mt - mb;

        double maxTimeS = 3600.0;
        double minTempC = 0.0;
        double maxTempC = 24.0;

        double[] capacities = {500.0, 2000.0, 5000.0, 10000.0};
        String[] labels = {
                "Compartimento vazio (C_th = 500 J/K)",
                "Carga leve (C_th = 2000 J/K)",
                "Carga média (C_th = 5000 J/K)",
                "Carga elevada (C_th = 10000 J/K)"
        };
        String[] colors = {"#d62728", "#1f77b4", "#ff7f0e", "#2ca02c"};

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%.1f\" y=\"32\" font-family=\"Arial, sans-serif\" font-size=\"15\" font-weight=\"bold\" " +
                "text-anchor=\"middle\" fill=\"#111111\">USFA02: Evolução Térmica após Falha de Refrigeração (T_a = 22 °C, T_0 = 4 °C)</text>\n",
                ml + pw / 2.0));

        // Grelha horizontal e ticks Y (°C)
        for (int yVal = 0; yVal <= 24; yVal += 4) {
            double yPx = mt + ph - ((yVal - minTempC) / (maxTempC - minTempC)) * ph;
            svg.append(String.format(Locale.US,
                    "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"#e2e2e2\" stroke-width=\"1\"/>\n",
                    ml, yPx, ml + pw, yPx));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"12\" text-anchor=\"end\" fill=\"#333333\">%d</text>\n",
                    ml - 10, yPx + 4.0, yVal));
        }

        // Grelha vertical e ticks X (s)
        for (int tS = 0; tS <= 3600; tS += 600) {
            double xPx = ml + (tS / maxTimeS) * pw;
            svg.append(String.format(Locale.US,
                    "<line x1=\"%.1f\" y1=\"%d\" x2=\"%.1f\" y2=\"%d\" stroke=\"#f2f2f2\" stroke-width=\"1\"/>\n",
                    xPx, mt, xPx, mt + ph));
            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"12\" text-anchor=\"middle\" fill=\"#333333\">%d</text>\n",
                    xPx, mt + ph + 22, tS));
        }

        // Linha limite T_max = 8 °C
        double yTmax = mt + ph - ((maxSafeTempC - minTempC) / (maxTempC - minTempC)) * ph;
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"#000000\" stroke-width=\"1.8\" stroke-dasharray=\"8,5\"/>\n",
                ml, yTmax, ml + pw, yTmax));

        // Eixos
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#000000\" stroke-width=\"1.5\"/>\n",
                ml, mt + ph, ml + pw, mt + ph));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#000000\" stroke-width=\"1.5\"/>\n",
                ml, mt, ml, mt + ph));

        svg.append(String.format(Locale.US,
                "<text x=\"%.1f\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" text-anchor=\"middle\" fill=\"#111111\">" +
                "Tempo após falha, t (s)</text>\n",
                ml + pw / 2.0, height - 20));
        svg.append(String.format(Locale.US,
                "<text x=\"24\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" text-anchor=\"middle\" fill=\"#111111\" " +
                "transform=\"rotate(-90 24 %.1f)\">Temperatura interior, T (°C)</text>\n",
                mt + ph / 2.0, mt + ph / 2.0));

        // Legenda à direita
        int legX = ml + pw + 18;
        int legY = mt + 10;
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" fill=\"#111111\">Capacidade Térmica</text>\n",
                legX, legY));

        for (int i = 0; i < capacities.length; i++) {
            double tau = calc.thermalTimeConstantS(areaM2, capacities[i]);
            StringBuilder pts = new StringBuilder();
            for (int s = 0; s <= 3600; s += 60) {
                double temp = calc.temperatureAfterFailureC(ambientTempC, initialTempC, s, tau);
                double x = ml + (s / maxTimeS) * pw;
                double y = mt + ph - ((temp - minTempC) / (maxTempC - minTempC)) * ph;
                pts.append(String.format(Locale.US, "%.1f,%.1f ", x, y));
            }
            svg.append(String.format(Locale.US,
                    "<polyline fill=\"none\" stroke=\"%s\" stroke-width=\"2.3\" points=\"%s\"/>\n",
                    colors[i], pts.toString().trim()));

            int itemY = legY + 26 + i * 26;
            svg.append(String.format(Locale.US,
                    "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"%s\" stroke-width=\"2.5\"/>\n",
                    legX, itemY - 4, legX + 24, itemY - 4, colors[i]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"11\" fill=\"#222222\">%s</text>\n",
                    legX + 30, itemY, labels[i]));
        }

        int limY = legY + 26 + capacities.length * 26;
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#000000\" stroke-width=\"1.8\" stroke-dasharray=\"8,5\"/>\n",
                legX, limY - 4, legX + 24, limY - 4));
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"11\" fill=\"#222222\">Limite T_max = 8 °C</text>\n",
                legX + 30, limY));

        svg.append("</svg>\n");
        Files.writeString(svgPath, svg.toString(), StandardCharsets.UTF_8);
    }

    private static void writeDetailedCoolingPowerSvg(Path svgPath,
                                                     ThermalBalanceCalculator calc,
                                                     double areaM2,
                                                     double exchangedAirPerOpeningM3,
                                                     double ambientTempC,
                                                     double interiorTempC,
                                                     List<ScenarioSpec> scenarios,
                                                     double productCoolingHeatJ,
                                                     double tripDurationS) throws Exception {
        int width = 980;
        int height = 520;
        int ml = 85;
        int mr = 230;
        int mt = 60;
        int mb = 85;
        int pw = width - ml - mr;
        int ph = height - mt - mb;

        double maxPowerW = 50.0;

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%.1f\" y=\"32\" font-family=\"Arial, sans-serif\" font-size=\"15\" font-weight=\"bold\" " +
                "text-anchor=\"middle\" fill=\"#111111\">USFA02: Potência Elétrica de Refrigeração — Peltier vs. Compressor</text>\n",
                ml + pw / 2.0));

        // Grelha horizontal e ticks Y (W)
        for (int yVal = 0; yVal <= 50; yVal += 10) {
            double yPx = mt + ph - (yVal / maxPowerW) * ph;
            svg.append(String.format(Locale.US,
                    "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"#e2e2e2\" stroke-width=\"1\"/>\n",
                    ml, yPx, ml + pw, yPx));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"12\" text-anchor=\"end\" fill=\"#333333\">%d</text>\n",
                    ml - 10, yPx + 4.0, yVal));
        }

        // Eixos
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#000000\" stroke-width=\"1.5\"/>\n",
                ml, mt + ph, ml + pw, mt + ph));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#000000\" stroke-width=\"1.5\"/>\n",
                ml, mt, ml, mt + ph));

        svg.append(String.format(Locale.US,
                "<text x=\"%.1f\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" text-anchor=\"middle\" fill=\"#111111\">" +
                "Cenário operacional da entrega (duração = 3600 s)</text>\n",
                ml + pw / 2.0, height - 20));
        svg.append(String.format(Locale.US,
                "<text x=\"24\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" text-anchor=\"middle\" fill=\"#111111\" " +
                "transform=\"rotate(-90 24 %.1f)\">Potência elétrica, P_cold (W)</text>\n",
                mt + ph / 2.0, mt + ph / 2.0));

        double groupW = (double) pw / scenarios.size();
        double barW = 42.0;

        for (int i = 0; i < scenarios.size(); i++) {
            ScenarioSpec scen = scenarios.get(i);
            double totalHeatJ = calc.totalTripThermalEnergyJ(
                    areaM2, ambientTempC, interiorTempC, scen.segments(),
                    scen.doorOpenings(), exchangedAirPerOpeningM3, productCoolingHeatJ
            );
            double pPeltier = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, CoolingTechnology.PELTIER);
            double pComp = calc.coolingElectricalPowerW(totalHeatJ, tripDurationS, CoolingTechnology.COMPRESSOR);

            double centerX = ml + (i + 0.5) * groupW;
            double hPel = (pPeltier / maxPowerW) * ph;
            double hCmp = (pComp / maxPowerW) * ph;

            double xPel = centerX - barW - 4.0;
            double xCmp = centerX + 4.0;

            svg.append(String.format(Locale.US,
                    "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" fill=\"#d95f02\"/>\n",
                    xPel, mt + ph - hPel, barW, hPel));
            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"11\" text-anchor=\"middle\" fill=\"#111111\">%.1f W</text>\n",
                    xPel + barW / 2.0, mt + ph - hPel - 6.0, pPeltier));

            svg.append(String.format(Locale.US,
                    "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" fill=\"#1b9e77\"/>\n",
                    xCmp, mt + ph - hCmp, barW, hCmp));
            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%.1f\" font-family=\"Arial, sans-serif\" font-size=\"11\" text-anchor=\"middle\" fill=\"#111111\">%.1f W</text>\n",
                    xCmp + barW / 2.0, mt + ph - hCmp - 6.0, pComp));

            svg.append(String.format(Locale.US,
                    "<text x=\"%.1f\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"11\" text-anchor=\"middle\" fill=\"#222222\">%s</text>\n",
                    centerX, mt + ph + 22, scen.chartLabel()));
        }

        // Legenda à direita
        int legX = ml + pw + 18;
        int legY = mt + 15;
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"13\" font-weight=\"bold\" fill=\"#111111\">Tecnologia</text>\n",
                legX, legY));
        svg.append(String.format(Locale.US,
                "<rect x=\"%d\" y=\"%d\" width=\"16\" height=\"16\" fill=\"#d95f02\"/>\n",
                legX, legY + 14));
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"12\" fill=\"#222222\">Peltier (COP = 0.5)</text>\n",
                legX + 24, legY + 27));
        svg.append(String.format(Locale.US,
                "<rect x=\"%d\" y=\"%d\" width=\"16\" height=\"16\" fill=\"#1b9e77\"/>\n",
                legX, legY + 42));
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"Arial, sans-serif\" font-size=\"12\" fill=\"#222222\">Compressor (COP = 2.0)</text>\n",
                legX + 24, legY + 55));

        svg.append("</svg>\n");
        Files.writeString(svgPath, svg.toString(), StandardCharsets.UTF_8);
    }
}