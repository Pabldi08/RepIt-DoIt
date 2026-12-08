package com.pad.repitdoit.features.catalogue.data.repository

import com.pad.repitdoit.features.catalogue.data.dto.ExerciseDto
import com.pad.repitdoit.features.catalogue.domain.model.Exercise
import com.pad.repitdoit.features.catalogue.domain.repository.CatalogueRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order

internal class RemoteCatalogueRepositoryImpl(
    private val client: SupabaseClient
) : CatalogueRepository {

    override suspend fun getExercises(): List<Exercise> =
        client.from("exercise")
            .select(columns = Columns.raw(EXERCISE_COLUMNS)) {
                filter { eq("is_active", true) }
                order("name", Order.ASCENDING)
            }
            .decodeList<ExerciseDto>()
            .map(ExerciseDto::toDomain)

    override suspend fun getExercisesByMachine(machineId: String): List<Exercise> =
        client.from("exercise")
            .select(columns = Columns.raw("$EXERCISE_COLUMNS,exercise_equipment!inner()")) {
                filter {
                    eq("exercise_equipment.equipment_id", machineId)
                    eq("is_active", true)
                }
            }
            .decodeList<ExerciseDto>()
            .map(ExerciseDto::toDomain)

    private companion object {
        const val EXERCISE_COLUMNS = "id,name,description,image_url"
    }
}
