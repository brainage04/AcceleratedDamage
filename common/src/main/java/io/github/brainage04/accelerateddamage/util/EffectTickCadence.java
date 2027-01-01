package io.github.brainage04.accelerateddamage.util;

public final class EffectTickCadence {
    private EffectTickCadence() {}

    public static boolean crossesScheduledTick(
            final int duration, final int interval, final int ticksAdvanced) {
        if (duration <= 0 || ticksAdvanced <= 0) {
            return false;
        }
        final int activeTicksAdvanced = Math.min(ticksAdvanced, duration);
        return countScheduledTicks(duration, interval, activeTicksAdvanced, false) > 0;
    }

    public static int scheduledTick(
            final int currentTick, final int offset, final boolean ascending) {
        return ascending ? currentTick + offset : currentTick - offset;
    }

    public static int countScheduledTicks(
            final int currentTick,
            final int interval,
            final int ticksAdvanced,
            final boolean ascending) {
        int applications = 0;
        final int safeInterval = Math.max(interval, 1);
        for (int offset = 0; offset < ticksAdvanced; offset++) {
            final int tick = scheduledTick(currentTick, offset, ascending);
            if (Math.floorMod(tick, safeInterval) == 0) {
                applications++;
            }
        }
        return applications;
    }
}
