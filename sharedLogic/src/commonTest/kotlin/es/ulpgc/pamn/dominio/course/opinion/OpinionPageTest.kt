package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpinionPageTest {

    private fun page(page: Int, total: Int, size: Int = 20) =
        OpinionPage(items = emptyList(), page = page, size = size, total = total)

    @Test
    fun firstPageHasMoreWhenTotalExceedsIt() {
        assertTrue(page(page = 0, total = 45).hasMore)
    }

    @Test
    fun middlePageHasMore() {
        assertTrue(page(page = 1, total = 45).hasMore)
    }

    @Test
    fun lastPartialPageHasNoMore() {
        assertFalse(page(page = 2, total = 45).hasMore)
    }

    @Test
    fun lastFullPageHasNoMore() {
        assertFalse(page(page = 1, total = 40).hasMore)
    }

    @Test
    fun pageBeyondTheEndHasNoMore() {
        assertFalse(page(page = 5, total = 45).hasMore)
    }

    @Test
    fun noOpinionsHasNoMore() {
        assertFalse(page(page = 0, total = 0).hasMore)
    }

    @Test
    fun singlePageHasNoMore() {
        assertFalse(page(page = 0, total = 20).hasMore)
    }

    @Test
    fun oneOpinionOverThePageHasMore() {
        assertTrue(page(page = 0, total = 21).hasMore)
    }

    @Test
    fun hugeValuesDoNotOverflow() {
        assertFalse(page(page = Int.MAX_VALUE, total = Int.MAX_VALUE, size = 100).hasMore)
    }

    @Test
    fun defaultsAreTwentyAndMaxIsOneHundred() {
        assertEquals(20, OpinionPage.DEFAULT_SIZE)
        assertEquals(100, OpinionPage.MAX_SIZE)
    }

    @Test
    fun sizeOneAndOneHundredAreValid() {
        assertEquals(1, page(page = 0, total = 0, size = 1).size)
        assertEquals(100, page(page = 0, total = 0, size = 100).size)
    }

    @Test
    fun rejectsSizeZeroAndAboveTheMaximum() {
        assertFailsWith<IllegalArgumentException> { page(page = 0, total = 0, size = 0) }
        assertFailsWith<IllegalArgumentException> { page(page = 0, total = 0, size = 101) }
    }

    @Test
    fun rejectsNegativePage() {
        assertFailsWith<IllegalArgumentException> { page(page = -1, total = 0) }
    }

    @Test
    fun rejectsNegativeTotal() {
        assertFailsWith<IllegalArgumentException> { page(page = 0, total = -1) }
    }
}
