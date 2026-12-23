package com.jashan.triarch.game

import kotlin.math.abs

/**
 * Hexagonal board of radius 5 (91 cells) in axial coordinates (q, r).
 * Cells are "pointy-top" so every player's home edge is a flat side of the board.
 * A 120° rotation of the board maps (q, r, s) -> (r, s, q); each seat is the previous seat rotated by 120°.
 */
object Hex {
    const val RADIUS = 5
    private const val W = 2 * RADIUS + 1

    val qs: IntArray
    val rs: IntArray
    val size: Int
    private val lookup = IntArray(W * W) { -1 }

    /** rotTable[k][cell] = cell rotated by k * 120° */
    val rotTable: Array<IntArray>

    init {
        val ql = ArrayList<Int>()
        val rl = ArrayList<Int>()
        for (r in -RADIUS..RADIUS) {
            for (q in -RADIUS..RADIUS) {
                if (abs(-q - r) <= RADIUS) {
                    lookup[(q + RADIUS) * W + (r + RADIUS)] = ql.size
                    ql.add(q); rl.add(r)
                }
            }
        }
        qs = ql.toIntArray()
        rs = rl.toIntArray()
        size = qs.size
        val t = Array(3) { IntArray(size) }
        for (i in 0 until size) {
            var q = qs[i]; var r = rs[i]
            for (k in 0..2) {
                t[k][i] = idxRaw(q, r)
                val nq = r; val nr = -q - r
                q = nq; r = nr
            }
        }
        rotTable = t
    }

    private fun idxRaw(q: Int, r: Int): Int {
        if (q < -RADIUS || q > RADIUS || r < -RADIUS || r > RADIUS) return -1
        return lookup[(q + RADIUS) * W + (r + RADIUS)]
    }

    /** Cell index for axial (q, r), or -1 if off the board. */
    fun idx(q: Int, r: Int): Int = idxRaw(q, r)

    /** Rotate a direction vector by k * 120°. */
    fun rotVec(dq: Int, dr: Int, k: Int): IntArray {
        var q = dq; var r = dr
        repeat(((k % 3) + 3) % 3) {
            val nq = r; val nr = -q - r
            q = nq; r = nr
        }
        return intArrayOf(q, r)
    }

    /** Rotate a cell by k * 120° (k may be negative). */
    fun rotate(cell: Int, k: Int): Int = rotTable[((k % 3) + 3) % 3][cell]

    /** Colour class 0..2 (three-colouring of the hex grid). */
    fun shade(cell: Int): Int = (((qs[cell] - rs[cell]) % 3) + 3) % 3
}
