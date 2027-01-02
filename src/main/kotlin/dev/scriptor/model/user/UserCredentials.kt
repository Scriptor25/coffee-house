package dev.scriptor.model.user

import kotlin.uuid.Uuid

data class UserCredentials(
    val id: Uuid,
    val hash: String,
)
