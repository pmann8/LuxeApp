package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The after-brew puck photo in the coach's advice. */
class CoachPuckTest {
    /** A single espresso: 12 matches RECOMMENDED, main run 18 s (fast), so sour + fast → grind nudge without a puck. */
    private fun shot(drink: String = "espresso_single", seconds: Double = 28.0) = ShotEntity(
        atMillis = 10, drinkId = drink, beanId = 1, grindUsed = 12, grindRec = 12, strengthDots = 2,
        brewTemp = "M", seconds = seconds, firstDripSeconds = null, yieldMl = null, mainStartS = 10.0,
    )

    private fun advise(taste: Taste, puck: PuckIssue?, s: ShotEntity = shot()) =
        Coach.advise(s, taste, emptyList(), null, null, null, puck = puck)

    @Test fun withoutPuckFastSourShotGetsAGrindClick() {
        assertEquals(CoachStep.GRIND_NUDGE, advise(Taste.SOUR, null).step)
    }

    @Test fun channelingComesBeforeTheGrind() {
        val a = advise(Taste.SOUR, PuckIssue.CHANNELING)
        assertEquals(CoachStep.PUCK_PREP, a.step)
        assertEquals(Source.COMMUNITY, a.source)
        assertEquals(PuckIssue.CHANNELING, a.puck)
    }

    @Test fun unevenTampAlsoComesFirst() {
        assertEquals(CoachStep.PUCK_PREP, advise(Taste.BITTER, PuckIssue.UNEVEN).step)
    }

    @Test fun goodPuckKeepsTheUsualOrder() {
        assertEquals(CoachStep.GRIND_NUDGE, advise(Taste.SOUR, PuckIssue.OK).step)
    }

    @Test fun balancedButChanneledKeepsSettingsWithANote() {
        val a = advise(Taste.BALANCED, PuckIssue.CHANNELING)
        assertEquals(CoachStep.KEEP, a.step)
        assertEquals(CoachNote.PUCK_CHANNELING, a.notes.first())
    }

    @Test fun mixedSignalNoteDropsWhenThePuckIsFine() {
        // Sour but slow (main run 32 s): without a photo the coach suspects channeling.
        val slow = shot(seconds = 42.0)
        // (Since the flow evaluator, the time contradicting the taste asks for a repeat with careful prep instead.)
        assertTrue(advise(Taste.SOUR, null, slow).let { it.notes.contains(CoachNote.MIXED) || it.step == CoachStep.REPEAT })
        assertFalse(advise(Taste.SOUR, PuckIssue.OK, slow).notes.contains(CoachNote.MIXED))
    }

    @Test fun wetQuadPuckIsNormal() {
        // Manual: a quad may leave water on the puck.
        assertFalse(advise(Taste.BITTER, PuckIssue.WET, shot("espresso_quad")).notes.contains(CoachNote.PUCK_WET))
        assertFalse(advise(Taste.BITTER, PuckIssue.WET, shot("espresso_quad")).reason == Reason.PUCK_AND_TASTE)
        assertTrue(advise(Taste.BALANCED, PuckIssue.WET).notes.contains(CoachNote.PUCK_WET))
    }

    @Test fun bitterAndWetMeansCoarserEvenInTheWindow() {
        // Main run 28 s: in the 25–30 s window, so time alone would not move the grind.
        val inWindow = shot(seconds = 38.0)
        assertEquals(CoachStep.STRENGTH, advise(Taste.BITTER, null, inWindow).step)
        val a = advise(Taste.BITTER, PuckIssue.WET, inWindow)
        assertEquals(CoachStep.GRIND_NUDGE, a.step)
        assertEquals(Reason.PUCK_AND_TASTE, a.reason)
        assertEquals(13, a.grindTo)
        assertFalse(a.notes.contains(CoachNote.PUCK_WET))
    }

    @Test fun sourAndWetNeverGoesFiner() {
        // Fast and sour would be one click finer; the wet puck says the grind is already too fine.
        val a = advise(Taste.SOUR, PuckIssue.WET)
        assertTrue(a.step != CoachStep.GRIND_NUDGE)
        assertTrue(a.notes.contains(CoachNote.PUCK_WET_SOUR))
        // Strength and temperature already tried for this sour shot: still no finer click.
        val s = shot()
        val earlier = listOf(
            s.copy(id = 2, strengthDots = 3, taste = Taste.SOUR.key),
            s.copy(id = 3, brewTemp = "LO", taste = Taste.SOUR.key),
        )
        val b = Coach.advise(s, Taste.SOUR, earlier, null, null, null, puck = PuckIssue.WET)
        assertEquals(CoachStep.DONE_ALL, b.step)
    }

    @Test fun beansAreStaleOnlyAfterTheOwnersThreeMonths() {
        val s = shot()
        assertFalse(Coach.advise(s, Taste.SOUR, emptyList(), null, 60, null).notes.contains(CoachNote.STALE))
        assertTrue(Coach.advise(s, Taste.SOUR, emptyList(), null, 91, null).notes.contains(CoachNote.STALE))
    }
}
