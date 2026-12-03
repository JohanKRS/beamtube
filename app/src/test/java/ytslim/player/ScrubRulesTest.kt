package ytslim.player

import org.junit.Assert.assertEquals
import org.junit.Test

/** Segurar a seta na barra de tempo acelera ([ScrubRules.stepMs], 1.0.21). */
class ScrubRulesTest {
    private val hour = 3_600_000L

    @Test
    fun aTapMovesTenSeconds() {
        assertEquals(10_000L, ScrubRules.stepMs(0, 2 * hour))
        assertEquals(10_000L, ScrubRules.stepMs(900, 2 * hour))
    }

    @Test
    fun holdingGrowsTheStep() {
        assertEquals(30_000L, ScrubRules.stepMs(1_000, 2 * hour))
        assertEquals(60_000L, ScrubRules.stepMs(2_500, 2 * hour))
        assertEquals(120_000L, ScrubRules.stepMs(4_500, 2 * hour))
        assertEquals(120_000L, ScrubRules.stepMs(60_000, 2 * hour))
    }

    @Test
    fun twoMinutesOnlyInVideosOfAnHourOrMore() {
        assertEquals(120_000L, ScrubRules.stepMs(10_000, hour))
        assertEquals(60_000L, ScrubRules.stepMs(10_000, hour - 1))
    }

    @Test
    fun aShortVideoGrowsLess() {
        // 5 min: sempre 10 s. 15 min: até 30 s. Meia hora: até 1 min.
        assertEquals(10_000L, ScrubRules.stepMs(10_000, 5 * 60_000L))
        assertEquals(30_000L, ScrubRules.stepMs(10_000, 15 * 60_000L))
        assertEquals(60_000L, ScrubRules.stepMs(10_000, 30 * 60_000L))
    }
}
