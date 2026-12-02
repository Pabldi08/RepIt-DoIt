package com.pad.repitdoit.features.gamification.data.repository

import com.pad.repitdoit.features.gamification.domain.model.Achievement
import com.pad.repitdoit.features.gamification.domain.repository.GamificationRepository

import com.pad.repitdoit.features.gamification.domain.model.Reward

// Usa los XP que recibe en el constructor y devuelve listas vacías de logros y recompensas.
class FakeGamificationRepositoryImpl(
    private val totalXp: () -> Long = { 0L }
) : GamificationRepository {
    override suspend fun awardCompletedAchievements() = Unit
    override suspend fun getTotalXp(): Long = totalXp()
    override suspend fun getAchievements(): List<Achievement> = emptyList()
    override suspend fun getRewards(): List<Reward> = emptyList()
    override suspend fun getAllowedAchievements(): List<Achievement> = emptyList()
}
