package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa01;

public enum LedColor {
    RED("Red", 2.0),
    YELLOW("Yellow", 2.1),
    GREEN("Green", 2.2);

    private final String label;
    private final double forwardVoltageV;

    LedColor(String label, double forwardVoltageV) {
        this.label = label;
        this.forwardVoltageV = forwardVoltageV;
    }

    public String getLabel() {
        return label;
    }

    public double getForwardVoltageV() {
        return forwardVoltageV;
    }
}