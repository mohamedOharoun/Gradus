package es.ulpgc.pamn.dominio.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// El curso pendiente de abrir que trae el aviso. Vive con la Activity: este ViewModel solo lo guarda y lo borra.
class PendingCourseViewModelTest {

    private val viewModel = PendingCourseViewModel()

    @Test
    fun `it starts with no pending course`() {
        assertNull(viewModel.courseId)
    }

    @Test
    fun `open keeps the course`() {
        viewModel.open("algebra")

        assertEquals("algebra", viewModel.courseId)
    }

    // Un Intent sin curso (varios vencidos o un arranque normal) no borra el que aún esté pendiente.
    @Test
    fun `open with null changes nothing`() {
        viewModel.open("algebra")
        viewModel.open(null)

        assertEquals("algebra", viewModel.courseId)
    }

    @Test
    fun `open with null on an empty view model keeps it empty`() {
        viewModel.open(null)

        assertNull(viewModel.courseId)
    }

    @Test
    fun `the last course replaces the previous one`() {
        viewModel.open("algebra")
        viewModel.open("kotlin")

        assertEquals("kotlin", viewModel.courseId)
    }

    @Test
    fun `onHandled clears the course`() {
        viewModel.open("algebra")
        viewModel.onHandled()

        assertNull(viewModel.courseId)
    }

    @Test
    fun `onHandled with nothing pending does nothing`() {
        viewModel.onHandled()

        assertNull(viewModel.courseId)
    }

    @Test
    fun `the same course can be opened again after it was handled`() {
        viewModel.open("algebra")
        viewModel.onHandled()
        viewModel.open("algebra")

        assertEquals("algebra", viewModel.courseId)
    }
}
