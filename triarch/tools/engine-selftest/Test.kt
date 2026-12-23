import com.jashan.triarch.game.*
import kotlin.random.Random

fun check(c: Boolean, m: String) { if (!c) throw IllegalStateException("FAIL: $m") }

fun main() {
    check(Hex.size == 91, "91 cells")
    // rotation is a bijection and order 3
    for (k in 0..2) check(Hex.rotTable[k].toSet().size == 91 && !Hex.rotTable[k].contains(-1), "rot bij")
    for (i in 0 until 91) check(Hex.rotate(Hex.rotate(Hex.rotate(i,1),1),1) == i, "rot^3")
    // shade is a proper colouring
    val E = arrayOf(intArrayOf(1,0), intArrayOf(1,-1), intArrayOf(0,-1), intArrayOf(-1,0), intArrayOf(-1,1), intArrayOf(0,1))
    for (i in 0 until 91) for (d in E) { val j = Hex.idx(Hex.qs[i]+d[0], Hex.rs[i]+d[1]); if (j>=0) check(Hex.shade(i)!=Hex.shade(j), "shade") }

    val s0 = Engine.initial(Mode.LAST_KING)
    val cnt = IntArray(3); val types = Array(3){IntArray(6)}
    for (v in s0.board) if (v != 0) { cnt[Piece.owner(v)]++; types[Piece.owner(v)][Piece.type(v)]++ }
    println("pieces per seat: ${cnt.toList()}  types seat0: ${types[0].toList()}")
    check(cnt.all { it == 17 }, "17 each")
    // bishops on 3 distinct shades
    for (seat in 0..2) {
        val sh = s0.board.indices.filter { s0.board[it]==Piece.make(seat,Piece.BISHOP) }.map{Hex.shade(it)}.toSet()
        check(sh.size==3, "bishop shades seat $seat")
    }
    // no one starts in check; symmetric move counts
    val bb = s0.board.toIntArray()
    for (seat in 0..2) check(!Engine.inCheck(bb, seat), "start check $seat")
    val moveCounts = (0..2).map { seat ->
        val st = s0.copy(turn = seat)
        s0.board.indices.filter { s0.board[it]!=0 && Piece.owner(s0.board[it])==seat }.sumOf { Engine.legalTargets(st, it).size }
    }
    println("opening legal moves per seat: $moveCounts")
    check(moveCounts.toSet().size == 1, "symmetric")

    // random playouts
    val rnd = Random(42)
    var games = 0; var ends = mutableMapOf<String,Int>(); var maxPlies = 0; var mates = 0; var promos = 0; var skips=0
    for (g in 0 until 300) {
        val mode = if (g % 2 == 0) Mode.LAST_KING else Mode.POINTS
        var s = Engine.initial(mode)
        var plies = 0
        while (!s.over && plies < 600) {
            val b = s.board.toIntArray()
            // invariants
            for (seat in 0..2) {
                val kings = b.count { it == Piece.make(seat, Piece.KING) }
                check(if (s.alive[seat]) kings == 1 else kings == 0, "king count seat $seat alive=${s.alive[seat]}")
                if (!s.alive[seat]) check(b.none { it != 0 && Piece.owner(it) == seat }, "ghost pieces")
            }
            check(s.alive[s.turn], "turn on dead seat")
            val moves = ArrayList<Pair<Int,Int>>()
            for (i in b.indices) if (b[i]!=0 && Piece.owner(b[i])==s.turn) for (t in Engine.legalTargets(s,i)) moves.add(i to t)
            check(moves.isNotEmpty(), "mover has no legal moves but game continues")
            // never capture a king, never leave own king in check
            val (f,t) = moves[rnd.nextInt(moves.size)]
            check(b[t]==0 || Piece.type(b[t]) != Piece.KING, "king captured")
            val before = s.log.size
            s = Engine.apply(s, f, t)
            plies++
            if (s.log.any{it.startsWith("promo")}) promos++
        }
        maxPlies = maxOf(maxPlies, plies)
        mates += s.out.count { it == Out.MATED }
        skips += s.log.count { it.startsWith("skip") }
        val key = if (s.over) (if (s.draw) "draw" else "won") else "unfinished(cap)"
        ends[key] = (ends[key] ?: 0) + 1
        games++
    }
    println("games=$games ends=$ends maxPlies=$maxPlies mates=$mates games-with-promo-logs=$promos skips=$skips")

    // resign test
    var r = Engine.resign(Engine.initial(Mode.LAST_KING), 1)
    check(r.alive == listOf(true,false,true) && !r.over && r.turn == 0, "resign off-turn")
    r = Engine.resign(r, 2); check(r.over && r.winners == listOf(0), "last king wins")
    var p = Engine.resign(Engine.initial(Mode.POINTS), 0)
    check(p.over, "points ends on elimination"); println("points resign winners=${p.winners} draw=${p.draw}")

    // scripted: pawn push + capture accounting
    var s = Engine.initial(Mode.POINTS)
    println("seat0 pawn double-step targets from u=-1: " + run {
        val c = Hex.idx((-1-3)/2, 3); Engine.legalTargets(s, c).map { "(${Hex.qs[it]},${Hex.rs[it]})" } })
    println("ALL OK")
}
