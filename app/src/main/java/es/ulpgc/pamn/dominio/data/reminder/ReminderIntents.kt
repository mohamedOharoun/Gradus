package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import android.content.Intent
import es.ulpgc.pamn.dominio.MainActivity

// El id del curso del aviso. MainActivity lo lee con reminderCourseId (recordatorios.md, D9).
const val EXTRA_REMINDER_COURSE_ID = "es.ulpgc.pamn.dominio.extra.REMINDER_COURSE_ID"

// El Intent que abre la app al tocar el aviso. Con courseId, lleva el extra; con null (varios cursos),
// no lo lleva y la app solo se abre: los cursos se ven en Inicio.
// - NEW_TASK: lo pide PendingIntent.getActivity, porque se abre desde fuera de una actividad.
// - CLEAR_TOP + SINGLE_TOP: si la app ya está abierta, se reutiliza su MainActivity (onNewIntent).
fun reminderIntent(context: Context, courseId: String?): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (courseId != null) putExtra(EXTRA_REMINDER_COURSE_ID, courseId)
    }

// MainActivity está exportada: otra app puede mandar cualquier texto en el extra. El id acaba en la dirección que
// pide HttpCourseGateway, y Ktor no codifica los puntos (con «..» se pediría otra dirección del servidor); además
// la longitud no tiene límite. Por eso solo se aceptan ids con la forma de los nuestros (UUID del servidor o
// ids como «teoria-de-grafos»): letras, dígitos y guiones, de 1 a 64 caracteres, comprobando el texto entero.
private val COURSE_ID_FORMAT = Regex("[A-Za-z0-9-]{1,64}")

// El curso que pide este Intent al abrir la app, o null si no hay que abrir ninguno:
// - falta el extra (varios cursos vencidos, o un arranque normal) o no tiene la forma de un id
//   (COURSE_ID_FORMAT: vacío, en blanco, con símbolos, demasiado largo…);
// - el Intent viene de «Recientes» (FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY): Android puede repetir el Intent de un
//   aviso antiguo al reabrir la app, y ese aviso ya se atendió.
fun Intent.reminderCourseId(): String? =
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) {
        null
    } else {
        getStringExtra(EXTRA_REMINDER_COURSE_ID)?.takeIf { COURSE_ID_FORMAT.matches(it) }
    }
