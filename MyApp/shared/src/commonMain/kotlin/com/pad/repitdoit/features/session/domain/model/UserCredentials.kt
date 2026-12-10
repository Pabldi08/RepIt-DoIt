package com.pad.repitdoit.features.session.domain.model

data class UserCredentials(
    val identifier: String,
    val password: String
) {
    override fun toString(): String = "UserCredentials"
}
