package com.droidstore.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Режим «смотреть как пользователь» для администратора: показывает экран технических работ. */
object MaintenancePreview {
    var asUser by mutableStateOf(false)
}
