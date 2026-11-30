package pt.ipp.isep.dei.shoprobot.planning.fsiap.usfa03;

public enum SurfaceCondition {
    DRY("Dry", 0.6),
    WET("Wet", 0.3);

    private final String label;
    private final double staticFrictionCoeff;

    SurfaceCondition(String label, double staticFrictionCoeff) {
        this.label = label;
        this.staticFrictionCoeff = staticFrictionCoeff;
    }

    public String getLabel() {
        return label;
    }

    public double getStaticFrictionCoeff() {
        return staticFrictionCoeff;
    }
}