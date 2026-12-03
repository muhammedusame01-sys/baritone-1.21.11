package baritone.utils;

import baritone.api.BaritoneAPI;
import baritone.api.Settings;
import baritone.api.utils.SpeedSettings.Mode;

/**
 * Central, deterministic movement-speed controller (task 10).
 * No randomness: every profile is a fixed, reproducible schedule so test runs
 * can be repeated exactly. Intended for permitted test/simulation environments.
 */
public final class SpeedController {

    // Vanilla only starts/keeps sprinting at forward impulse >= 0.8, so below that we
    // do not pretend sprint works; PathExecutor sees isSprinting()==false and plans accordingly.
    private static final double MAX_STEP_PER_TICK = 0.02; // slew limit: no abrupt stop/start

    private double current = 1.0;
    private long ticks;
    private String lastReason = "off";

    public void reset() { current = 1.0; ticks = 0; lastReason = "reset"; }

    private Settings s() { return BaritoneAPI.getSettings(); }

    /** Target multiplier for this tick, from settings only. */
    public double targetMultiplier() {
        Mode mode = s().speedMode.value;
        double base = clamp(s().speedMultiplier.value);
        switch (mode) {
            case CONSTANT: return base;
            case RAMP: {
                int n = Math.max(1, s().speedRampTicks.value);
                return 1.0 + (base - 1.0) * Math.min(1.0, ticks / (double) n);
            }
            case PROFILE: {
                double[] st = s().speedProfile.value.steps;
                int seg = Math.max(1, s().speedProfileSegmentTicks.value);
                return clamp(st[(int) ((ticks / seg) % st.length)]);
            }
            default: return 1.0;
        }
    }

    /**
     * @param stable true when the current movement is safe to change speed during
     *               (grounded, not mid-parkour/fall/ascend). Speed is frozen otherwise
     *               so jumps keep the momentum they were planned with.
     */
    public double tick(boolean stable) {
        ticks++;
        if (s().speedMode.value == Mode.OFF) { current = 1.0; lastReason = "off"; return 1.0; }
        if (stable) {
            double t = targetMultiplier();
            double d = t - current;
            current += Math.max(-MAX_STEP_PER_TICK, Math.min(MAX_STEP_PER_TICK, d));
            lastReason = "slew->" + String.format("%.2f", t);
        } else {
            lastReason = "frozen(unstable movement)";
        }
        return current;
    }

    public double current() { return current; }

    /**
     * Movement timeouts/cost estimates in PathExecutor assume speed 1.0. Dividing by the
     * current multiplier keeps a slow-but-healthy movement from being flagged as failed,
     * WITHOUT touching A* costs (so paths/targets stay identical across speeds).
     */
    public int scaleTimeout(int ticks) {
        double c = Math.max(0.1, current);
        return (int) Math.ceil(ticks / c);
    }

    public String debugLine(String movementName) {
        return String.format("[speed] mode=%s cur=%.2f tgt=%.2f move=%s (%s)",
                s().speedMode.value, current, targetMultiplier(), movementName, lastReason);
    }

    private static double clamp(double v) { return Math.max(0.1, Math.min(1.0, v)); }
}
