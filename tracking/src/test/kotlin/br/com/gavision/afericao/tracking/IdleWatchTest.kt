package br.com.gavision.afericao.tracking

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdleWatchTest {
    @Test
    fun becomesIdleOnlyAfterTimeoutWithoutActivity() {
        val w = IdleWatch(20.0)
        w.reset(0.0)
        assertFalse(w.update(10.0, false))
        assertFalse(w.update(19.9, false))
        assertTrue(w.update(20.0, false))
    }

    @Test
    fun activityRestartsTheCountdown() {
        val w = IdleWatch(20.0)
        w.reset(0.0)
        assertFalse(w.update(15.0, true))
        assertFalse(w.update(34.0, false))
        assertTrue(w.update(35.0, false))
    }

    @Test
    fun resetClearsIdle() {
        val w = IdleWatch(5.0)
        w.reset(0.0)
        assertTrue(w.update(6.0, false))
        w.reset(6.0)
        assertFalse(w.update(7.0, false))
    }
}
