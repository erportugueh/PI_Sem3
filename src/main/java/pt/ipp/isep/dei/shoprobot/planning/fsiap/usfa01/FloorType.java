package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

public enum FloorType {
    CERAMIC("Ceramic", 0.010),
    VINYL("Vinyl", 0.015),
    CARPET("Carpet", 0.030);

    private final String label;
    private final double crr;

    FloorType(String label, double crr) {
        this.label = label;
        this.crr = crr;
    }

    public String getLabel() {
        return label;
    }

    public double getCrr() {
        return crr;
    }
}