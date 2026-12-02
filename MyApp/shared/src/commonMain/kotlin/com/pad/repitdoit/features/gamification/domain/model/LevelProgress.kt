package com.pad.repitdoit.features.gamification.domain.model

// Representa el nivel y el avance que corresponden a la experiencia acumulada.
// Completar el primer nivel cuesta 100 XP y cada nivel siguiente cuesta 50 XP más que el anterior.
data class LevelProgress(
    val level: Int,
    val currentXp: Long,
    val nextLevelXp: Long
)

fun calculateLevelProgress(totalXp: Long): LevelProgress {
    require(totalXp >= 0) { "Total XP cannot be negative" }
    // Completar n niveles cuesta 25 * n * (n + 3) XP.
    // Divide los XP acumulados entre 25 antes de comparar para evitar un desbordamiento.
    var low = 0L
    var high = Int.MAX_VALUE.toLong() - 1
    while (low < high) {
        val middle = low + (high - low + 1) / 2
        if (middle * (middle + 3) <= totalXp / 25) low = middle
        else high = middle - 1
    }
    val spentXp = 25 * low * (low + 3)
    return LevelProgress(
        level = (low + 1).toInt(),
        currentXp = totalXp - spentXp,
        nextLevelXp = 100 + low * 50
    )
}
