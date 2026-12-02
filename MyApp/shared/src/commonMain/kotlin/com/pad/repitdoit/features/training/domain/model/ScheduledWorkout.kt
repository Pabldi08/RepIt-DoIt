package com.pad.repitdoit.features.training.domain.model

// Representa una asignación del plan semanal. La misma rutina puede tener varias asignaciones.
data class ScheduledWorkout(
    val id: String,
    val workoutId: String,
    val workoutName: String,
    val numEx: Int,
    // Usa la numeración ISO de la semana: lunes = 1 y domingo = 7.
    val weekday: Int,
    val position: Int
)
