package baritone.utils;

import baritone.api.BaritoneAPI;

import java.util.Random;

/**
 * Her eylem kanali (yurume, kirma, koyma, bakis) icin bagimsiz ve yumusak
 * (ani sicramayan) hiz rastgeleligi uretir.
 */
public final class SpeedRandomizer {

    public enum Channel { WALK, BREAK, PLACE, LOOK }

    /** Oyunda: #set speedRandomize true/false */
    private static boolean enabled() {
        return BaritoneAPI.getSettings().speedRandomize.value;
    }

    /** Oyunda: #set speedRandomizeAmount 0.15 (0.0 .. 0.4). Yurume hizi 1-2*amount .. 1.0 arasinda gezinir. */
    private static double amount() {
        return Math.max(0.0, Math.min(0.4, BaritoneAPI.getSettings().speedRandomizeAmount.value));
    }

    private static final Random RNG = new Random();
    private static final int N = Channel.values().length;
    private static final double[] current = new double[N];
    private static final double[] target = new double[N];
    private static final int[] holdTicks = new int[N];
    private static final int[] pauseTicks = new int[N];

    static {
        for (int i = 0; i < N; i++) {
            current[i] = 1.0;
            target[i] = 1.0;
        }
    }

    private SpeedRandomizer() {}

    /** 1.0 civarinda yumusak degisen carpan: [1-amount, 1+amount]. */
    public static double factor(Channel ch) {
        if (!enabled()) return 1.0;
        int i = ch.ordinal();

        // nadiren birkac tick yavasla (insan tereddudu)
        if (pauseTicks[i] > 0) {
            pauseTicks[i]--;
            current[i] += (1.0 - amount() - current[i]) * 0.3;
            return current[i];
        }
        if (RNG.nextInt(400) == 0) {
            pauseTicks[i] = 2 + RNG.nextInt(5);
        }

        if (holdTicks[i] <= 0) {
            target[i] = 1.0 + (RNG.nextDouble() * 2 - 1) * amount();
            holdTicks[i] = 10 + RNG.nextInt(40);
        }
        holdTicks[i]--;
        current[i] += (target[i] - current[i]) * 0.12;
        return current[i];
    }

    /** Sadece yavaslatan carpan: [1 - 2*amount, 1.0]. Yurume icin (hiz 1.0'i asmaz). */
    public static double slow(Channel ch) {
        if (!enabled()) return 1.0;
        return Math.min(1.0, factor(ch) - amount());
    }

    /** En yavas olasi yurume carpani (zaman asimi hesabi icin). */
    public static double slowestWalk() {
        return enabled() ? Math.max(0.1, 1.0 - 2 * amount()) : 1.0;
    }

    /** Gecikme (tick): taban gecikmeyi rastgele kaydirir, en az 0. */
    public static int delay(Channel ch, int baseTicks) {
        if (!enabled()) return baseTicks;
        double f = 1.0 + (RNG.nextDouble() * 2 - 1) * amount() * 2.0;
        int d = (int) Math.round(baseTicks * f);
        if (RNG.nextInt(8) == 0) d += 1 + RNG.nextInt(2); // parmak gecikmesi
        return Math.max(0, d);
    }
}
