package com.pad.repitdoit.features.home.data.repository

import com.pad.repitdoit.features.home.data.dto.HomeDailyWorkoutDto
import com.pad.repitdoit.features.home.domain.model.HomeDailyWorkout
import com.pad.repitdoit.features.home.domain.repository.HomeRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber

internal class RemoteHomeRepositoryImpl(
    private val client: SupabaseClient
) : HomeRepository {

    override suspend fun getDailyWorkouts(
        userId: String,
        weekday: DayOfWeek
    ): List<HomeDailyWorkout> =
        client.from("public", "workout_schedule")
            .select(columns = Columns.raw(DAILY_WORKOUT_COLUMNS)) {
                filter {
                    eq("user_id", userId)
                    eq("weekday", weekday.isoDayNumber)
                    eq("training_plan.user_id", userId)
                    eq("training_plan.is_active", true)
                    eq("workout.user_id", userId)
                    exact("workout.archived_at", null)
                }
                order("position", Order.ASCENDING)
            }
            .decodeList<HomeDailyWorkoutDto>()
            .map(HomeDailyWorkoutDto::toDomain)

    private companion object {
        const val DAILY_WORKOUT_COLUMNS =
            "training_plan!inner(),workout!inner(id,name,workout_exercise(count()))"
    }
}
