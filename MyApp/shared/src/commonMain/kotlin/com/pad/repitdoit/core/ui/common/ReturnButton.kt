package com.pad.repitdoit.core.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ReturnButton(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    DefaultRepItButton(
        text = "Volver",
        modifier = modifier,
        onClick = onBack
    )
}