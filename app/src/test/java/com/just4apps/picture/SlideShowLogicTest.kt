package com.just4apps.picture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideShowLogicTest {

    @Test
    fun secondsInput_acceptsPositiveNumbersAndEmpty() {
        assertTrue(isValidSecondsInput("1"))
        assertTrue(isValidSecondsInput("3600"))
        assertTrue("empty means the default", isValidSecondsInput(""))
    }

    @Test
    fun secondsInput_rejectsZeroNegativeTextAndOverflow() {
        listOf("0", "-1", "abc", "1.5", "99999999999").forEach {
            assertFalse(it, isValidSecondsInput(it))
        }
    }

    @Test
    fun firstLoad_selectsSavedImagesThatStillExist() {
        assertEquals(setOf(1L, 2L), select(accessible = setOf(1, 2, 3), saved = setOf(1, 2, 9)))
    }

    @Test
    fun firstLoad_withFullAccessAndNothingSaved_selectsNothing() {
        assertEquals(emptySet<Long>(), select(accessible = setOf(1, 2)))
    }

    @Test
    fun firstLoad_withPartialAccessAndNothingSaved_selectsAllAllowedImages() {
        assertEquals(setOf(1L, 2L), select(accessible = setOf(1, 2), partial = true))
    }

    @Test
    fun firstLoad_withPartialAccess_prefersSavedImages() {
        assertEquals(setOf(1L), select(accessible = setOf(1, 2), saved = setOf(1), partial = true))
    }

    @Test
    fun reload_keepsCurrentSelectionInsteadOfSavedOne() {
        assertEquals(setOf(2L), select(accessible = setOf(1, 2), saved = setOf(1), current = setOf(2)))
    }

    @Test
    fun reload_keepsEmptySelection() {
        assertEquals(
            emptySet<Long>(),
            select(accessible = setOf(1, 2), saved = setOf(1), current = emptySet(), partial = true)
        )
    }

    @Test
    fun reload_dropsImagesThatAreGone() {
        assertEquals(setOf(1L), select(accessible = setOf(1, 3), current = setOf(1, 2)))
    }

    @Test
    fun choosingMorePhotos_selectsOnlyTheAddedOnes() {
        // 2 was known and deselected by the user, 3 is new
        assertEquals(
            setOf(1L, 3L),
            select(accessible = setOf(1, 2, 3), current = setOf(1), known = setOf(1, 2), partial = true, choosing = true)
        )
    }

    @Test
    fun newImages_areNotSelectedUnlessTheUserChoseThem() {
        assertEquals(
            setOf(1L),
            select(accessible = setOf(1, 2), current = setOf(1), known = setOf(1), partial = true)
        )
        assertEquals(
            "full access was granted while choosing", setOf(1L),
            select(accessible = setOf(1, 2), current = setOf(1), known = setOf(1), choosing = true)
        )
    }

    @Test
    fun isVideo_isBasedOnTheUri() {
        assertTrue(isVideo("content://media/external/video/media/12"))
        assertFalse(isVideo("content://media/external/images/media/12"))
    }

    @Test
    fun columnCount_dependsOnTheScreenWidth() {
        assertEquals("small phone", 3, columnCount(320))
        assertEquals("phone", 3, columnCount(411))
        assertEquals("tablet", 6, columnCount(800))
        assertEquals("tablet in landscape", 9, columnCount(1280))
    }

    @Test
    fun itemAfterReload_followsTheSameImage() {
        assertEquals(2, itemAfterReload(listOf("a", "b"), 1, listOf("new", "a", "b")))
    }

    @Test
    fun itemAfterReload_keepsThePositionOfADeletedImage() {
        assertEquals(1, itemAfterReload(listOf("a", "b", "c"), 1, listOf("a", "c")))
        assertEquals("last image deleted", 1, itemAfterReload(listOf("a", "b", "c"), 2, listOf("a", "b")))
    }

    @Test
    fun itemAfterReload_startsAtTheFirstImage() {
        assertEquals(0, itemAfterReload(emptyList(), 0, listOf("a", "b")))
    }

    private fun select(
        accessible: Set<Long>,
        saved: Set<Long> = emptySet(),
        current: Set<Long>? = null,
        known: Set<Long> = emptySet(),
        partial: Boolean = false,
        choosing: Boolean = false
    ) = updateSelection(accessible, saved, current, known, partial, choosing)
}
