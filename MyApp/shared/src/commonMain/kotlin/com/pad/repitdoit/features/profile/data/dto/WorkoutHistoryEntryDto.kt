package com.pad.repitdoit.features.profile.data.dto

import com.pad.repitdoit.features.profile.domain.model.WorkoutHistoryEntry
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class WorkoutHistoryEntryDto(
    val id: String,
    @SerialName("workout_name_snapshot")
    val workoutNameSnapshot: String,
    @SerialName("started_at")
    val startedAt: Long,
    @SerialName("finished_at")
    val finishedAt: Long?
) {
    fun toDomain(): WorkoutHistoryEntry = WorkoutHistoryEntry(
        sessionId = id,
        workoutName = workoutNameSnapshot,
        startedAt = startedAt,
        finishedAt = checkNotNull(finishedAt)
    )
}
