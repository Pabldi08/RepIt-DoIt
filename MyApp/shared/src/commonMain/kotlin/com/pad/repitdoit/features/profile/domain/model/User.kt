package com.pad.repitdoit.features.profile.domain.model

// Representa los datos del perfil del usuario.
data class User(
    val username: String,
    val displayName: String,
    val email: String?
)
