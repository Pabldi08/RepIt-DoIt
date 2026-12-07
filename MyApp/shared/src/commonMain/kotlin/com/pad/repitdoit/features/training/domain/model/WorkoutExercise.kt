package com.pad.repitdoit.features.training.domain.model

// Representa una entrada de la rutina. Su id identifica la entrada y exerciseId identifica el ejercicio del catálogo.
data class WorkoutExercise (
    val id: String,
    val exerciseId: String,
    val name: String,
    val weight: Double,
    val numReps: Int,
    val numSets: Int,
    val restSec: Int,
    val muscleGroups: Set<MuscleGroup> = emptySet()
)
