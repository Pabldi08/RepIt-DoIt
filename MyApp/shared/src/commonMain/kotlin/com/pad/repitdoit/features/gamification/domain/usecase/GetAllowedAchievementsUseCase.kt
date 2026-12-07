package com.pad.repitdoit.features.gamification.domain.usecase

import com.pad.repitdoit.features.gamification.domain.model.Achievement
import com.pad.repitdoit.features.gamification.domain.repository.GamificationRepository

// Consulta los logros accesibles con al menos una condición, incluidos los ya concedidos.
class GetAllowedAchievementsUseCase (
    private val repository: GamificationRepository
){
    suspend operator fun invoke(): List<Achievement>{
        return repository.getAllowedAchievements()
    }
}