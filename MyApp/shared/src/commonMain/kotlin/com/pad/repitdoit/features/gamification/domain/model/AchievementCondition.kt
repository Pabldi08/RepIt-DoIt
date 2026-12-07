package com.pad.repitdoit.features.gamification.domain.model

// Describe un requisito que cuenta para completar un logro.
data class AchievementCondition(
    val id: String,
    val type: String,
    val comparisonOperator: String,
    val targetValue: Double,
    val exerciseId: String?,
    val workoutId: String?,
    val workoutType: String?,
    val periodDays: Long?,
    // Usa null si el progreso aún no está disponible o la condición no es compatible. Cero indica un progreso medido de 0.
    val progress: Long?
) {
    val isSatisfied: Boolean? get() {
        if (comparisonOperator != ">=" || !targetValue.isFinite() || targetValue < 0) return null
        return progress?.let { it.toDouble() >= targetValue }
    }
}
