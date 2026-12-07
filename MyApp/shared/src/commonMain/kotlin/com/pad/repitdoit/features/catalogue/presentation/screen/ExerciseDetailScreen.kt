package com.pad.repitdoit.features.catalogue.presentation.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pad.repitdoit.core.ui.common.ReturnButton
import com.pad.repitdoit.features.catalogue.domain.model.Exercise

// Muestra la información de un ejercicio del catálogo.
@Composable
fun ExerciseDetailScreen(
    exercise: Exercise,
    onBack: () -> Unit,
    onAddExercise: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ReturnButton(onBack = onBack) }
        item { Text(exercise.name, style = MaterialTheme.typography.headlineMedium) }
        item { Text(exercise.description?.takeIf { it.isNotBlank() } ?: "Sin descripción disponible") }
        item {
            Button(onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) {
                Text("Añadir")
            }
        }
    }
}
