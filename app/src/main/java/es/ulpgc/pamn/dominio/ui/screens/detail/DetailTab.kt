package es.ulpgc.pamn.dominio.ui.screens.detail

// Las dos pestañas de la ficha. Se guarda cuál está elegida en el destino (rememberSaveable), no en la pantalla.
enum class DetailTab { ABOUT, OPINIONS }

// Pestaña inicial de la ficha: Opiniones si se abre desde «Ver opiniones», Sobre el curso en el resto.
fun initialDetailTab(openOpinions: Boolean): DetailTab =
    if (openOpinions) DetailTab.OPINIONS else DetailTab.ABOUT
