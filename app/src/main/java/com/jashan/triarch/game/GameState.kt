package com.jashan.triarch.game

import kotlinx.serialization.Serializable

object Piece {
    const val PAWN = 0
    const val KNIGHT = 1
    const val BISHOP = 2
    const val ROOK = 3
    const val QUEEN = 4
    const val KING = 5

    val VALUE = intArrayOf(1, 3, 3, 5, 9, 0)

    fun make(owner: Int, type: Int): Int = 1 + owner * 6 + type
    fun owner(v: Int): Int = (v - 1) / 6
    fun type(v: Int): Int = (v - 1) % 6
}

object Mode {
    const val LAST_KING = "last_king"
    const val POINTS = "points"
}

object Out {
    const val IN = 0
    const val MATED = 1
    const val RESIGNED = 2
}

/**
 * Whole game state. This is exactly what is stored (as JSON) in Supabase.
 * board: 91 ints, 0 = empty, otherwise 1 + owner * 6 + pieceType.
 * log tokens: "cap actor victimSeat pieceType", "promo seat", "mate seat", "resign seat", "skip seat", "draw".
 */
@Serializable
data class GameState(
    val board: List<Int>,
    val turn: Int = 0,
    val alive: List<Boolean> = listOf(true, true, true),
    val out: List<Int> = listOf(0, 0, 0),
    val scores: List<Int> = listOf(0, 0, 0),
    val mode: String = Mode.LAST_KING,
    val over: Boolean = false,
    val draw: Boolean = false,
    val winners: List<Int> = emptyList(),
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val moveNo: Int = 0,
    val log: List<String> = emptyList(),
)
