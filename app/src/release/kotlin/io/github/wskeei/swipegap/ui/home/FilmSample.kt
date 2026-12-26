package io.github.wskeei.swipegap.ui.home

import androidx.compose.runtime.Composable

@Composable
internal fun WithFilmSample(page: FilmPage, content: @Composable (FilmPage) -> Unit) {
    content(page)
}

internal const val PREVIEW_FILM_BEFORE_SETUP = false
