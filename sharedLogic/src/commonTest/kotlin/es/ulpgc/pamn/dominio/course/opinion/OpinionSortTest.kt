package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals

class OpinionSortTest {

    @Test
    fun apiNamesMatchTheContract() {
        assertEquals("recent", OpinionSort.RECENT.apiName)
        assertEquals("highest", OpinionSort.HIGHEST.apiName)
        assertEquals("lowest", OpinionSort.LOWEST.apiName)
    }

    @Test
    fun defaultIsRecent() {
        assertEquals(OpinionSort.RECENT, OpinionSort.DEFAULT)
    }

    @Test
    fun thereAreExactlyThreeSorts() {
        assertEquals(3, OpinionSort.entries.size)
    }
}
