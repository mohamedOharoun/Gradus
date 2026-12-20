package es.ulpgc.pamn.dominio.ui.screens.detail

import es.ulpgc.pamn.dominio.ui.navigation.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTabTest {

    @Test
    fun `initialDetailTab opens OPINIONS when openOpinions is true`() {
        assertEquals(DetailTab.OPINIONS, initialDetailTab(openOpinions = true))
    }

    @Test
    fun `initialDetailTab opens ABOUT when openOpinions is false`() {
        assertEquals(DetailTab.ABOUT, initialDetailTab(openOpinions = false))
    }

    @Test
    fun `Route CourseDetail defaults openOpinions to false and opens ABOUT`() {
        val defaultRoute = Route.CourseDetail("course-1")
        val opinionsRoute = Route.CourseDetail("course-1", openOpinions = true)

        assertFalse(defaultRoute.openOpinions)
        assertTrue(opinionsRoute.openOpinions)
        assertEquals(DetailTab.ABOUT, initialDetailTab(defaultRoute.openOpinions))
        assertEquals(DetailTab.OPINIONS, initialDetailTab(opinionsRoute.openOpinions))
    }
}
