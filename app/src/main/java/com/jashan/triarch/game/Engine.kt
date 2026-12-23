package com.jashan.triarch.game

/** Pure rules engine for three-player hexagonal chess. No Android dependencies. */
object Engine {
    private val EDGE = arrayOf(
        intArrayOf(1, 0), intArrayOf(1, -1), intArrayOf(0, -1),
        intArrayOf(-1, 0), intArrayOf(-1, 1), intArrayOf(0, 1)
    )
    private val VERT = arrayOf(
        intArrayOf(1, 1), intArrayOf(2, -1), intArrayOf(1, -2),
        intArrayOf(-1, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    private val KNIGHT = arrayOf(
        intArrayOf(1, -3), intArrayOf(2, -3), intArrayOf(3, -2), intArrayOf(3, -1),
        intArrayOf(2, 1), intArrayOf(1, 2), intArrayOf(-1, 3), intArrayOf(-2, 3),
        intArrayOf(-3, 2), intArrayOf(-3, 1), intArrayOf(-2, -1), intArrayOf(-1, -2)
    )
    private val PAWN_FWD = Array(3) { Hex.rotVec(1, -2, it) }
    private val PAWN_CAP = Array(3) { arrayOf(Hex.rotVec(0, -1, it), Hex.rotVec(1, -1, it)) }

    // ---------------------------------------------------------------- setup

    /** Seat 0 layout (bottom side). Other seats are this layout rotated by 120° / 240°. */
    private fun baseLayout(): List<Triple<Int, Int, Int>> { // (q, r, type)
        val list = ArrayList<Triple<Int, Int, Int>>()
        fun put(u: Int, r: Int, type: Int) { list.add(Triple((u - r) / 2, r, type)) }
        // back row, 6 cells, u = -5..5
        val back = intArrayOf(Piece.ROOK, Piece.KNIGHT, Piece.QUEEN, Piece.KING, Piece.KNIGHT, Piece.ROOK)
        for (i in back.indices) put(-5 + 2 * i, 5, back[i])
        // three bishops, one on each cell colour
        put(-2, 4, Piece.BISHOP); put(0, 4, Piece.BISHOP); put(2, 4, Piece.BISHOP)
        // eight pawns
        for (i in 0 until 8) put(-7 + 2 * i, 3, Piece.PAWN)
        return list
    }

    fun initial(mode: String): GameState {
        val b = IntArray(Hex.size)
        for ((q, r, t) in baseLayout()) {
            val c = Hex.idx(q, r)
            for (seat in 0..2) b[Hex.rotate(c, seat)] = Piece.make(seat, t)
        }
        return GameState(board = b.toList(), mode = mode, log = emptyList())
    }

    // ------------------------------------------------------------ movement

    /** True if [from] is on its owner's starting pawn row. */
    private fun onPawnHome(seat: Int, from: Int): Boolean = Hex.rs[Hex.rotate(from, 3 - seat)] == 3

    /**
     * Pseudo-legal targets for the piece on [from].
     * With attack = true, returns the squares the piece attacks (pawns attack diagonally even when empty,
     * kings count as capturable). With attack = false, kings can never be captured.
     */
    private fun gen(b: IntArray, from: Int, attack: Boolean): ArrayList<Int> {
        val out = ArrayList<Int>()
        val v = b[from]
        val owner = Piece.owner(v)
        val type = Piece.type(v)
        val q = Hex.qs[from]; val r = Hex.rs[from]

        fun canLand(t: Int): Boolean {
            val tv = b[t]
            if (tv == 0) return true
            if (Piece.owner(tv) == owner) return false
            return attack || Piece.type(tv) != Piece.KING
        }
        fun slide(d: IntArray) {
            var cq = q + d[0]; var cr = r + d[1]
            while (true) {
                val t = Hex.idx(cq, cr)
                if (t < 0) break
                val tv = b[t]
                if (tv == 0) { out.add(t) } else {
                    if (canLand(t)) out.add(t)
                    break
                }
                cq += d[0]; cr += d[1]
            }
        }
        fun step(d: IntArray) {
            val t = Hex.idx(q + d[0], r + d[1])
            if (t >= 0 && canLand(t)) out.add(t)
        }

        when (type) {
            Piece.PAWN -> {
                val f = PAWN_FWD[owner]
                if (!attack) {
                    val t1 = Hex.idx(q + f[0], r + f[1])
                    if (t1 >= 0 && b[t1] == 0) {
                        out.add(t1)
                        if (onPawnHome(owner, from)) {
                            val t2 = Hex.idx(q + 2 * f[0], r + 2 * f[1])
                            if (t2 >= 0 && b[t2] == 0) out.add(t2)
                        }
                    }
                }
                for (d in PAWN_CAP[owner]) {
                    val t = Hex.idx(q + d[0], r + d[1])
                    if (t < 0) continue
                    if (attack) out.add(t)
                    else if (b[t] != 0 && Piece.owner(b[t]) != owner && Piece.type(b[t]) != Piece.KING) out.add(t)
                }
            }
            Piece.KNIGHT -> for (d in KNIGHT) step(d)
            Piece.KING -> { for (d in EDGE) step(d); for (d in VERT) step(d) }
            Piece.ROOK -> for (d in EDGE) slide(d)
            Piece.BISHOP -> for (d in VERT) slide(d)
            Piece.QUEEN -> { for (d in EDGE) slide(d); for (d in VERT) slide(d) }
        }
        return out
    }

    fun inCheck(b: IntArray, seat: Int): Boolean {
        val kv = Piece.make(seat, Piece.KING)
        var king = -1
        for (i in b.indices) if (b[i] == kv) { king = i; break }
        if (king < 0) return false
        for (i in b.indices) {
            val v = b[i]
            if (v == 0 || Piece.owner(v) == seat) continue
            if (gen(b, i, true).contains(king)) return true
        }
        return false
    }

    private fun legalFor(b: IntArray, from: Int): List<Int> {
        val owner = Piece.owner(b[from])
        val res = ArrayList<Int>()
        for (t in gen(b, from, false)) {
            val mv = b[from]; val saved = b[t]
            b[t] = mv; b[from] = 0
            val bad = inCheck(b, owner)
            b[from] = mv; b[t] = saved
            if (!bad) res.add(t)
        }
        return res
    }

    private fun hasAnyLegal(b: IntArray, seat: Int): Boolean {
        for (i in b.indices) {
            val v = b[i]
            if (v != 0 && Piece.owner(v) == seat && legalFor(b, i).isNotEmpty()) return true
        }
        return false
    }

    /** Legal destination cells for the piece on [from], for the player whose turn it is. */
    fun legalTargets(s: GameState, from: Int): List<Int> {
        if (s.over || from < 0) return emptyList()
        val b = s.board.toIntArray()
        val v = b[from]
        if (v == 0 || Piece.owner(v) != s.turn || !s.alive[s.turn]) return emptyList()
        return legalFor(b, from)
    }

    fun checkedSeats(s: GameState): List<Int> {
        if (s.over) return emptyList()
        val b = s.board.toIntArray()
        return (0..2).filter { s.alive[it] && inCheck(b, it) }
    }

    // ---------------------------------------------------------------- moves

    private fun nextAlive(alive: List<Boolean>, from: Int): Int {
        for (k in 1..3) {
            val i = (from + k) % 3
            if (alive[i]) return i
        }
        return from
    }

    private fun pushLog(s: GameState, vararg entries: String): List<String> =
        (s.log + entries.toList()).takeLast(40)

    /** Applies a move that must already be legal (see [legalTargets]). */
    fun apply(s: GameState, from: Int, to: Int): GameState {
        require(!s.over) { "game over" }
        val b = s.board.toIntArray()
        val v = b[from]
        val owner = Piece.owner(v)
        val type = Piece.type(v)
        val target = b[to]
        val entries = ArrayList<String>()
        val scores = s.scores.toMutableList()
        if (target != 0) {
            val vt = Piece.type(target)
            scores[owner] = scores[owner] + Piece.VALUE[vt]
            entries.add("cap $owner ${Piece.owner(target)} $vt")
        }
        b[to] = v; b[from] = 0
        if (type == Piece.PAWN) {
            val f = PAWN_FWD[owner]
            if (Hex.idx(Hex.qs[to] + f[0], Hex.rs[to] + f[1]) < 0) {
                b[to] = Piece.make(owner, Piece.QUEEN)
                entries.add("promo $owner")
            }
        }
        val next = s.copy(
            board = b.toList(),
            turn = nextAlive(s.alive, owner),
            scores = scores,
            lastFrom = from, lastTo = to,
            moveNo = s.moveNo + 1,
            log = pushLog(s, *entries.toTypedArray())
        )
        return settle(next)
    }

    fun resign(s: GameState, seat: Int): GameState {
        if (s.over || !s.alive[seat]) return s
        var n = eliminate(s, seat, Out.RESIGNED)
        if (n.mode == Mode.POINTS) return endPoints(n)
        if (n.alive.count { it } <= 1) return endLastKing(n)
        if (s.turn == seat) n = n.copy(turn = nextAlive(n.alive, seat))
        return settle(n)
    }

    private fun eliminate(s: GameState, seat: Int, reason: Int): GameState {
        val b = s.board.toIntArray()
        for (i in b.indices) if (b[i] != 0 && Piece.owner(b[i]) == seat) b[i] = 0
        val alive = s.alive.toMutableList(); alive[seat] = false
        val out = s.out.toMutableList(); out[seat] = reason
        val tag = if (reason == Out.MATED) "mate $seat" else "resign $seat"
        return s.copy(board = b.toList(), alive = alive, out = out, log = pushLog(s, tag))
    }

    private fun endLastKing(s: GameState): GameState {
        val winners = (0..2).filter { s.alive[it] }
        return s.copy(over = true, winners = winners)
    }

    private fun endPoints(s: GameState): GameState {
        val eligible = (0..2).filter { s.out[it] != Out.RESIGNED }
        val best = eligible.maxOfOrNull { s.scores[it] } ?: 0
        val winners = eligible.filter { s.scores[it] == best }
        return s.copy(over = true, winners = winners, draw = winners.size > 1)
    }

    /** Resolves checkmates / stalemates for the player to move until someone can actually move. */
    private fun settle(s0: GameState): GameState {
        var s = s0
        var guard = 0
        while (!s.over) {
            if (guard++ > 12) return s.copy(over = true, draw = true, winners = (0..2).filter { s.alive[it] },
                log = pushLog(s, "draw"))
            val aliveCount = s.alive.count { it }
            if (aliveCount <= 1) return endLastKing(s)
            val seat = s.turn
            val b = s.board.toIntArray()
            if (hasAnyLegal(b, seat)) return s
            if (inCheck(b, seat)) {
                s = eliminate(s, seat, Out.MATED)
                if (s.mode == Mode.POINTS) return endPoints(s)
                if (s.alive.count { it } <= 1) return endLastKing(s)
                s = s.copy(turn = nextAlive(s.alive, seat))
            } else {
                if (aliveCount == 2) {
                    return s.copy(over = true, draw = true, winners = (0..2).filter { s.alive[it] },
                        log = pushLog(s, "draw"))
                }
                s = s.copy(turn = nextAlive(s.alive, seat), log = pushLog(s, "skip $seat"))
            }
        }
        return s
    }
}
