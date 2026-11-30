package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa03;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class Usfa03Main {

    public static void main(String[] args) throws Exception {
        BrakingAndDetectionCalculator calc = new BrakingAndDetectionCalculator();
        Path outDir = Path.of("output", "usfa03");
        Files.createDirectories(outDir);

        double boxFrictionCoeff = 0.40;  // coeficiente estático produto-caixa justificado
        double detectionRangeM = 3.0;    // alcance efetivo de deteção (m)
        double safetyMarginM = 1.0;      // margem de segurança (m)

        // 1. Exportar CSV de travagem e velocidade máxima segura (NFR03)
        Path csvPath = outDir.resolve("usfa03-braking-and-safe-speed.csv");
        writeBrakingCsv(csvPath, calc, boxFrictionCoeff, detectionRangeM, safetyMarginM);

        // 2. Exportar gráfico SVG da distância de paragem vs. carga (robô standard, v = 1.5 m/s)
        Path svgStoppingStd = outDir.resolve("usfa03-stopping-distance-standard-v1.5.svg");
        writeStoppingDistanceSvg(svgStoppingStd, calc,
                BrakingAndDetectionCalculator.STANDARD_ROBOT_MASS_KG,
                "USFA03: Stopping Distance vs Load — Standard (35 kg, v = 1.5 m/s)",
                1.5);

        // 3. Exportar gráfico SVG da distância de paragem vs. carga (robô refrigerado, v = 1.5 m/s)
        Path svgStoppingRef = outDir.resolve("usfa03-stopping-distance-refrigerated-v1.5.svg");
        writeStoppingDistanceSvg(svgStoppingRef, calc,
                BrakingAndDetectionCalculator.REFRIGERATED_ROBOT_MASS_KG,
                "USFA03: Stopping Distance vs Load — Refrigerated (45 kg, v = 1.5 m/s)",
                1.5);

        System.out.println("Ficheiros USFA03 gerados em: " + outDir.toAbsolutePath());
    }

    private static void writeBrakingCsv(Path csvPath,
                                         BrakingAndDetectionCalculator calc,
                                         double boxFrictionCoeff,
                                         double detectionRangeM,
                                         double safetyMarginM) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("robot_type,robot_mass_kg,load_mass_kg,surface,speed_m_s,deceleration_m_s2,")
          .append("limited_by_motor,reaction_distance_m,braking_distance_m,stopping_distance_m,")
          .append("stopping_time_s,load_slides,max_safe_speed_m_s\n");

        double[][] robots = {
                {BrakingAndDetectionCalculator.STANDARD_ROBOT_MASS_KG, 0.0},
                {BrakingAndDetectionCalculator.REFRIGERATED_ROBOT_MASS_KG, 1.0}
        };
        String[] robotNames = {"standard", "refrigerated"};
        double[] loads = {0.0, 15.0, 30.0};
        double[] speeds = {0.5, 1.0, 1.5};

        for (int r = 0; r < robots.length; r++) {
            double mR = robots[r][0];
            for (SurfaceCondition surface : SurfaceCondition.values()) {
                for (double mC : loads) {
                    for (double v : speeds) {
                        BrakingAndDetectionCalculator.BrakingMetrics m =
                                calc.computeBrakingMetrics(mR, mC, v, surface);
                        boolean slides = calc.willLoadSlide(m.effectiveDecelMps2(), boxFrictionCoeff);
                        double vSafe = calc.maxSafeSpeedMps(mR, mC, surface, detectionRangeM, safetyMarginM);

                        sb.append(String.format(Locale.US, "%s,%.1f,%.1f,%s,%.1f,%.4f,%b,%.4f,%.4f,%.4f,%.4f,%b,%.4f\n",
                                robotNames[r], mR, mC, surface.getLabel(), v, m.effectiveDecelMps2(),
                                m.limitedByMotor(), m.reactionDistanceM(), m.brakingDistanceM(),
                                m.stoppingDistanceM(), m.stoppingTimeS(), slides, vSafe));
                    }
                }
            }
        }

        Files.writeString(csvPath, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeStoppingDistanceSvg(Path svgPath,
                                                  BrakingAndDetectionCalculator calc,
                                                  double robotMassKg,
                                                  String title,
                                                  double speedMps) throws Exception {
        int width = 880;
        int height = 500;
        int ml = 80;
        int mr = 220;
        int mt = 55;
        int mb = 70;
        int pw = width - ml - mr;
        int ph = height - mt - mb;

        double maxLoadKg = 30.0;
        double maxDistM = 2.4;

        String[] colors = {"#1f77b4", "#ff7f0e"};
        SurfaceCondition[] surfaces = SurfaceCondition.values();

        StringBuilder svg = new StringBuilder();
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n");
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"28\" font-family=\"sans-serif\" font-size=\"15\" font-weight=\"bold\" text-anchor=\"middle\">%s</text>\n",
                ml + pw / 2, title));

        // Eixos em unidades SI
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt + ph, ml + pw, mt + ph));
        svg.append(String.format(Locale.US,
                "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"black\" stroke-width=\"1.5\"/>\n",
                ml, mt, ml, mt + ph));

        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\">Load mass m_c (kg)</text>\n",
                ml + pw / 2, height - 18));
        svg.append(String.format(Locale.US,
                "<text x=\"22\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\" text-anchor=\"middle\" " +
                "transform=\"rotate(-90 22 %d)\">Stopping distance d_stop (m)</text>\n",
                mt + ph / 2, mt + ph / 2));

        for (int s = 0; s < surfaces.length; s++) {
            StringBuilder pts = new StringBuilder();
            for (int load = 0; load <= 30; load += 5) {
                BrakingAndDetectionCalculator.BrakingMetrics m =
                        calc.computeBrakingMetrics(robotMassKg, load, speedMps, surfaces[s]);
                double x = ml + (load / maxLoadKg) * pw;
                double y = mt + ph - (Math.min(m.stoppingDistanceM(), maxDistM) / maxDistM) * ph;
                pts.append(String.format(Locale.US, "%.1f,%.1f ", x, y));
            }
            svg.append(String.format(Locale.US,
                    "<polyline fill=\"none\" stroke=\"%s\" stroke-width=\"2.3\" points=\"%s\"/>\n",
                    colors[s], pts.toString().trim()));

            int ly = mt + 20 + s * 24;
            svg.append(String.format(Locale.US,
                    "<rect x=\"%d\" y=\"%d\" width=\"14\" height=\"14\" fill=\"%s\"/>\n",
                    ml + pw + 16, ly - 11, colors[s]));
            svg.append(String.format(Locale.US,
                    "<text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"12\">%s (μ_s=%.1f)</text>\n",
                    ml + pw + 36, ly, surfaces[s].getLabel(), surfaces[s].getStaticFrictionCoeff()));
        }

        svg.append("</svg>\n");
        Files.writeString(svgPath, svg.toString(), StandardCharsets.UTF_8);
    }
}