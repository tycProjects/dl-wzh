package com.droidstore.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/** Позиция прокрутки каталога: фигуры на фоне сдвигаются вслед за ней. */
object ScrollFx {
    var offset by mutableFloatStateOf(0f)
}
