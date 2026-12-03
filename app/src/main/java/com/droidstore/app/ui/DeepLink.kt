package com.droidstore.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Ожидающая открытия страница приложения по ссылке droidstore://app/<номер>. */
object DeepLink {
    var pendingAppId by mutableStateOf<Int?>(null)
}
