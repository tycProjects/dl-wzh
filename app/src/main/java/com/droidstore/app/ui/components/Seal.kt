package com.droidstore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Круглая галочка рядом с названием проверенной студии. Ничего не показывает, если галочки нет. */
@Composable
fun VerifiedSeal(badges: List<String>, size: Int = 16) {
    if (badges.none { it.startsWith("verified") }) return
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, contentDescription = "Проверенная студия", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size((size - 5).dp))
    }
}
