package com.pad.repitdoit.features.profile.data.repository

import com.pad.repitdoit.features.profile.data.dto.WorkoutHistoryEntryDto
import com.pad.repitdoit.features.profile.domain.model.WorkoutHistoryEntry
import com.pad.repitdoit.features.profile.domain.repository.WorkoutHistoryRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order

internal class RemoteWorkoutHistoryRepositoryImpl(
    private val client: SupabaseClient
) : WorkoutHistoryRepository {

    override suspend fun getCompletedSessions(
        userId: String,
        fromTimestamp: Long,
        toTimestamp: Long
    ): List<WorkoutHistoryEntry> = buildList {
        var offset = 0L

        while (true) {
            val page = client.from("workout_session")
                .select(columns = Columns.raw(SESSION_COLUMNS)) {
                    filter {
                        eq("user_id", userId)
                        eq("status", "COMPLETED")
                        gte("finished_at", fromTimestamp)
                        lt("finished_at", toTimestamp)
                    }
                    order("finished_at", Order.DESCENDING)
                    order("id", Order.ASCENDING)
                    range(offset..(offset + PAGE_SIZE - 1))
                }
                .decodeList<WorkoutHistoryEntryDto>()

            if (page.isEmpty()) break

            addAll(page.map(WorkoutHistoryEntryDto::toDomain))
            offset += page.size
        }
    }

    private companion object {
        const val SESSION_COLUMNS = "id,workout_name_snapshot,started_at,finished_at"
        const val PAGE_SIZE = 500L
    }
}
