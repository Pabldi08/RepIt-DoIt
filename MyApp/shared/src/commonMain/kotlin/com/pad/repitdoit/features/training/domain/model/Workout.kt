package com.pad.repitdoit.features.training.domain.model

import com.pad.repitdoit.features.training.domain.logic.WorkoutClassifier

// Agrupa la información y los ejercicios de un entrenamiento.
data class Workout(
    val id: String,
    val name: String,
    val workoutExercises: List<WorkoutExercise> = emptyList()
) {
    // Completar la rutina concede 5 XP por cada entrada de ejercicio.
    val completionXp: Long
        get() = workoutExercises.size * 5L

    val category: WorkoutCategory
        get() = WorkoutClassifier.classify(workoutExercises)
}
