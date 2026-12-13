package es.ulpgc.pamn.dominio.ui.screens.search

// Las acciones de la pantalla conectadas a este ViewModel, para que MainNavGraph las pase con una
// sola llamada. Es una extensión, fuera de la clase: el ViewModel no depende de SearchActions, y
// SearchActions sigue sin depender de nada (previews y tests). La navegación no es del ViewModel:
// `onCourseClick` llega de fuera y pasa tal cual.
fun SearchViewModel.actions(onCourseClick: (String) -> Unit): SearchActions = SearchActions(
    onTextChange = this::onTextChange,
    onSearch = this::onSearch,
    onLoadMore = this::onLoadMore,
    onRetry = this::onRetry,
    onCourseClick = onCourseClick,
    onOpenFilters = this::onOpenFilters,
    onToggleTag = this::onToggleTag,
    onResetFilters = this::onResetFilters,
    onShowAllTags = this::onShowAllTags,
    onAuthorChange = this::onAuthorChange,
    onPublishedChange = this::onPublishedChange,
    onApplyFilters = this::onApplyFilters,
    onCloseFilters = this::onCloseFilters,
    onRemoveFilter = this::onRemoveFilter,
    onSortChange = this::onSortChange,
    onToggleSortDirection = this::onToggleSortDirection,
    onTagTextChange = this::onTagTextChange,
    onChooseSuggestion = this::onChooseSuggestion,
    onChoosePreferred = this::onChoosePreferred,
    onRetryTagSearch = this::onRetryTagSearch,
)
