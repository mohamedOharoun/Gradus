package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import android.content.Intent
import es.ulpgc.pamn.dominio.MainActivity

// El id del curso del aviso. MainActivity todavía no lo lee: eso es el paso 7 (recordatorios.md, D9).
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
