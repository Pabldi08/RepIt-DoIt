package com.pad.repitdoit.features.catalogue.data.dto

import com.pad.repitdoit.features.catalogue.domain.model.Exercise
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ExerciseDto(
    val id: String,
    val name: String,
    val description: String?,
    @SerialName("image_url")
    val imageUrl: String?
) {
    //Mapper que transforma el modelo de dato recibido desde la BD remota
    //al modelo de dominio
    fun toDomain(): Exercise = Exercise(
        id = id,
        name = name,
        description = description,
        image = imageUrl
    )
}
