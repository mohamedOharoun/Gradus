package es.ulpgc.pamn.dominio.course.progress

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

// Puerto (patrón Strategy): qué cursos tienen al estudiante inscrito, todos de golpe. Va aparte de
// EnrollmentStore (segregación de interfaces): quien solo pinta «Inscrito» en una lista no necesita
// inscribir ni dar de baja, y así EnrollmentStore y sus dobles de test no cambian.
// Lo implementan los mismos almacenes que EnrollmentStore; deben cumplir lo que dicen estos comentarios.
interface EnrolledCourses {

    // Los ids de los cursos en los que está inscrito el estudiante de la sesión actual. Es un Flow:
    // quien lo escucha recibe el conjunto actual y, después, cada cambio.
    // - La sesión se lee al empezar a escuchar: quien ya escucha sigue con su usuario aunque luego
    //   entre otro.
    // - Sin sesión emite emptySet() y termina.
    // - Avisa de cada inscripción y de cada baja, también de las que llegan por sincronización
    //   (settle), como una inscripción hecha en otro móvil.
    // - No repite el valor si cambia otra cosa (un módulo dominado, o un settle que deja el conjunto
    //   igual).
    fun enrolledCourseIds(): Flow<Set<String>>

    companion object {
        // Patrón Null Object: valor por defecto donde no hay almacén (previews y tests). Emite
        // emptySet() y termina, como cuando no hay sesión.
        val NONE: EnrolledCourses = object : EnrolledCourses {
            override fun enrolledCourseIds(): Flow<Set<String>> = flowOf(emptySet())
        }
    }
}
