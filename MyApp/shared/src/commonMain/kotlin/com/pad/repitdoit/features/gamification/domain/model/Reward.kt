package com.pad.repitdoit.features.gamification.domain.model

// Representa una recompensa y su tipo.
enum class RewardType { KEY, BADGE, COSMETIC, COLLECTIBLE, PROFILE_FRAME }

data class Reward(
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val type: RewardType,
    val assetUrl: String?,
    // Guarda la fecha de obtención en milisegundos Unix, o null si el usuario aún no tiene la recompensa.
    val obtainedAt: Long?
) {
    val isOwned: Boolean get() = obtainedAt != null
}
