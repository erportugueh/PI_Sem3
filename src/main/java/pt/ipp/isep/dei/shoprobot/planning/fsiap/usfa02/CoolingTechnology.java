package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa02;

public enum CoolingTechnology {
    PELTIER("Peltier", 0.5),
    COMPRESSOR("Compressor", 2.0);

    private final String label;
    private final double cop;

    CoolingTechnology(String label, double cop) {
        this.label = label;
        this.cop = cop;
    }

    public String getLabel() {
        return label;
    }

    public double getCop() {
        return cop;
    }
}