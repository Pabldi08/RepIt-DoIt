package com.pad.repitdoit.features.home.data.dto

import com.pad.repitdoit.features.home.domain.model.HomeDailyWorkout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class HomeDailyWorkoutDto(
    val workout: WorkoutSummary
) {
    fun toDomain(): HomeDailyWorkout = HomeDailyWorkout(
        id = workout.id,
        name = workout.name,
        exerciseCount = (workout.exerciseCounts.singleOrNull()?.count ?: 0L).toInt()
    )

    @Serializable
    data class WorkoutSummary(
        val id: String,
        val name: String,
        @SerialName("workout_exercise")
        val exerciseCounts: List<ExerciseCount>
    )

    @Serializable
    data class ExerciseCount(val count: Long)
}
