package com.pad.repitdoit.features.training.presentation.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import com.pad.repitdoit.core.ui.common.ReturnButton
import com.pad.repitdoit.core.ui.common.hapticClick
import com.pad.repitdoit.core.utility.loadImage
import com.pad.repitdoit.features.training.domain.model.Workout
import com.pad.repitdoit.features.training.presentation.components.TrainingDialog
import org.jetbrains.compose.resources.painterResource

// Muestra el contenido del entrenamiento y sus acciones de edición e inicio.
@Composable
fun TrainingWorkoutDetailScreen(
    workout: Workout,
    onExercise: (String) -> Unit,
    onBack: () -> Unit,
    onShowDialog: (TrainingDialog) -> Unit,
    onStart: () -> Unit = {},
    onDeleteExercise: (String) -> Unit = {},
    onAddExercise: () -> Unit
) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ReturnButton(
                    onBack = onBack
                )
            }
            item {
                Row (
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        workout.name,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    TextButton(
                        onClick = { onShowDialog(TrainingDialog.RenameWorkout(workout.id)) }
                    ) {
                        Icon (
                            painterResource(loadImage("icon_edit")),
                            contentDescription = "Edit button"
                        )
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(all = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val size = workout.workoutExercises.size
                        Text(
                            text = "$size ejercicios · +${workout.completionXp} XP",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = hapticClick(HapticFeedbackType.Confirm, onStart),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(painterResource(loadImage("icon_play")),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(text = "Iniciar entrenamiento")
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ejercicios",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onAddExercise
                    ) {
                        Text (
                            text = "+ añadir"
                        )
                    }
                }
                Text(
                    text = "Toca un ejercicio para ver sus series y su historial.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            itemsIndexed(
                workout.workoutExercises,
                key = { _, exercise -> exercise.id }
            ) { index, exercise ->
                OutlinedCard(
                    onClick = { onExercise(exercise.id) },
                    shape = RoundedCornerShape(size = 20.dp)
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(all = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column() {
                                Text(
                                    text = "EJERCICIO ${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = exercise.name,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Button (
                                onClick = hapticClick(HapticFeedbackType.Reject) {
                                    onDeleteExercise(exercise.id)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    painterResource(loadImage("iconTrash")),
                                    contentDescription = "Delete Button"
                                )
                            }
                        }
                        Text(
                            text = "${exercise.numSets} series · Descanso ${exercise.restSec} s",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${exercise.numReps} repeticiones · ${exercise.weight} kg por serie"
                        )
                    }
                }
            }
        }
    }
}
