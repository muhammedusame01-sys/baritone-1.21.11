package baritone.api.utils;

/** API-side enums so Settings (api module) does not depend on the main module. */
public final class SpeedSettings {
    private SpeedSettings() {}

    public enum Mode { OFF, CONSTANT, RAMP, PROFILE }

    public enum Profile {
        SLOW(new double[]{0.5}),
        MEDIUM(new double[]{0.75}),
        STEPS(new double[]{1.0, 0.75, 0.5, 0.75}),
        WAVE(new double[]{1.0, 0.9, 0.8, 0.7, 0.6, 0.7, 0.8, 0.9});

        public final double[] steps;
        Profile(double[] s) { this.steps = s; }
    }
}
