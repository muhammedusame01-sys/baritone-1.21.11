package baritone.utils;

import baritone.api.BaritoneAPI;
import baritone.api.Settings;
import baritone.api.utils.Helper;
import baritone.api.utils.SpeedSettings.Mode;

/**
 * Central, deterministic movement-speed controller.
 * Profiles are deterministic; a smooth random factor (SpeedRandomizer) is applied on top.
 * Intended for permitted test/simulation environments.
 */
public final class SpeedController {

    public static final SpeedController INSTANCE = new SpeedController();

    // slew limit per tick: no abrupt stop/start when the target changes
    private static final double MAX_STEP_PER_TICK = 0.02;

    private double current = 1.0;
    private long ticks;
    private int lastLoggedPct = -1;
    private boolean lastStable = true;
    private double randFactor = 1.0;

    private SpeedController() {}

    private Settings s() {
        return BaritoneAPI.getSettings();
    }

    public void reset() {
        current = 1.0;
        ticks = 0;
        lastLoggedPct = -1;
    }

    /** Target multiplier from settings only. Always within 0.1 .. 1.0. */
    public double targetMultiplier() {
        Mode mode = s().speedMode.value;
        double base = clamp(s().speedMultiplier.value);
        switch (mode) {
            case CONSTANT:
                return base;
            case RAMP: {
                int n = Math.max(1, s().speedRampTicks.value);
                return clamp(1.0 + (base - 1.0) * Math.min(1.0, ticks / (double) n));
            }
            case PROFILE: {
                double[] st = s().speedProfile.value.steps;
                int seg = Math.max(1, s().speedProfileSegmentTicks.value);
                return clamp(st[(int) ((ticks / seg) % st.length)]);
            }
            default:
                return 1.0;
        }
    }

    /**
     * Called once per tick from PlayerMovementInput.
     *
     * @param stable true when speed may change right now (on ground, not jumping).
     *               Otherwise the speed is frozen so planned jumps keep their momentum.
     * @return multiplier to apply to the movement impulses (0.1 .. 1.0)
     */
    public double tick(boolean stable) {
        if (s().speedMode.value == Mode.OFF) {
            current = 1.0;
            ticks = 0;
            // mod kapali olsa bile rastgelelik uygulanir (havadayken donuk kalir)
            if (stable) {
                randFactor = SpeedRandomizer.slow(SpeedRandomizer.Channel.WALK);
            }
            return randFactor;
        }
        ticks++;
        lastStable = stable;
        if (stable) {
            double d = targetMultiplier() - current;
            current += Math.max(-MAX_STEP_PER_TICK, Math.min(MAX_STEP_PER_TICK, d));
        }
        if (s().speedDebug.value) {
            int pct = (int) Math.round(current * 100);
            if (pct != lastLoggedPct) {
                lastLoggedPct = pct;
                Helper.HELPER.logDirect(String.format("[speed] mode=%s current=%d%% target=%d%% %s",
                        s().speedMode.value, pct, (int) Math.round(targetMultiplier() * 100),
                        lastStable ? "" : "(frozen: airborne/jumping)"));
            }
        }
        if (stable) {
            randFactor = SpeedRandomizer.slow(SpeedRandomizer.Channel.WALK);
        }
        return Math.max(0.1, current * randFactor);
    }

    /**
     * PathExecutor timeouts assume speed 1.0. Dividing by the slowest relevant speed keeps a slow but
     * healthy movement from being flagged as failed, WITHOUT touching A* costs (paths/targets stay identical).
     */
    public double scale(double ticks) {
        if (s().speedMode.value == Mode.OFF) {
            return ticks / SpeedRandomizer.slowestWalk();
        }
        return ticks / (Math.max(0.1, Math.min(current, targetMultiplier())) * SpeedRandomizer.slowestWalk());
    }

    private static double clamp(double v) {
        return Math.max(0.1, Math.min(1.0, v));
    }
}
