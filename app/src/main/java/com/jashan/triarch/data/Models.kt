package com.jashan.triarch.data

import com.jashan.triarch.game.GameState
import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val id: String = "",
    val username: String = "",
    val display_name: String = "Player",
    val bio: String = "",
    val avatar_color: Int = 0,
    val games_played: Int = 0,
    val wins: Int = 0,
)

@Serializable
data class ProfileLite(
    val username: String = "",
    val display_name: String = "Player",
    val avatar_color: Int = 0,
)

@Serializable
data class PlayerRow(
    val seat: Int,
    val user_id: String,
    val profiles: ProfileLite? = null,
)

@Serializable
data class Lobby(
    val id: String,
    val code: String,
    val host_id: String,
    val mode: String = "last_king",
    val status: String = "waiting",
    val state: GameState? = null,
    val version: Int = 0,
    val lobby_players: List<PlayerRow> = emptyList(),
)

@Serializable
data class AuthUser(val id: String = "")

@Serializable
data class AuthResponse(
    val access_token: String = "",
    val refresh_token: String = "",
    val user: AuthUser? = null,
)
