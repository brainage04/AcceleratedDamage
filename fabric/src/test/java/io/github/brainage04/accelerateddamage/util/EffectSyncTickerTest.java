package io.github.brainage04.accelerateddamage.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EffectSyncTickerTest {
    @Test
    void resendsEveryTenServerTicksWhileTheRuleIsOn() {
        assertTrue(EffectSyncTicker.shouldSync(0, true, true));
        assertTrue(EffectSyncTicker.shouldSync(10, true, true));
        assertTrue(EffectSyncTicker.shouldSync(1230, true, true));
        assertFalse(EffectSyncTicker.shouldSync(1, true, true));
        assertFalse(EffectSyncTicker.shouldSync(9, true, true));
        assertFalse(EffectSyncTicker.shouldSync(11, true, true));
    }

    @Test
    void sendsNothingWhileTheRuleIsOff() {
        assertFalse(EffectSyncTicker.shouldSync(0, false, false));
        assertFalse(EffectSyncTicker.shouldSync(10, false, false));
    }

    @Test
    void resendsOnceWhenTheRuleTurnsOff() {
        assertTrue(EffectSyncTicker.shouldSync(13, false, true));
    }
}
