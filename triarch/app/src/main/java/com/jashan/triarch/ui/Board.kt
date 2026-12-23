package com.jashan.triarch.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import com.jashan.triarch.R
import com.jashan.triarch.game.GameState
import com.jashan.triarch.game.Hex
import com.jashan.triarch.game.Piece
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val SQ3 = 1.7320508f
private const val BOARD_W = SQ3 * 11f   // total width in units of the hex corner radius
private const val BOARD_H = 17f         // total height in the same units

val PIECE_RES: Array<IntArray> = arrayOf(
    intArrayOf(R.drawable.pc_w_p, R.drawable.pc_w_n, R.drawable.pc_w_b, R.drawable.pc_w_r, R.drawable.pc_w_q, R.drawable.pc_w_k),
    intArrayOf(R.drawable.pc_b_p, R.drawable.pc_b_n, R.drawable.pc_b_b, R.drawable.pc_b_r, R.drawable.pc_b_q, R.drawable.pc_b_k),
    intArrayOf(R.drawable.pc_g_p, R.drawable.pc_g_n, R.drawable.pc_g_b, R.drawable.pc_g_r, R.drawable.pc_g_q, R.drawable.pc_g_k),
)

private fun cellCenter(cell: Int, viewSeat: Int, s: Float, ox: Float, oy: Float): Offset {
    val v = Hex.rotate(cell, -viewSeat)
    val q = Hex.qs[v]
    val r = Hex.rs[v]
    return Offset(ox + s * SQ3 * (q + r / 2f), oy + s * 1.5f * r)
}

private fun buildHex(path: Path, c: Offset, s: Float) {
    path.reset()
    for (i in 0 until 6) {
        val a = Math.toRadians(60.0 * i - 30.0)
        val x = c.x + s * cos(a).toFloat()
        val y = c.y + s * sin(a).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

/**
 * The hexagonal board. [viewSeat] is rotated to the bottom of the screen so every player
 * sees their own army in front of them.
 */
@Composable
fun HexBoard(
    state: GameState,
    viewSeat: Int,
    selected: Int,
    targets: List<Int>,
    checkedKings: List<Int>,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val painters: List<List<Painter>> = PIECE_RES.map { row -> row.map { painterResource(it) } }
    val tap by rememberUpdatedState(onTap)

    // slide animation of the piece that just moved
    val prog = remember { Animatable(1f) }
    var animatedFor by remember { mutableIntStateOf(state.moveNo) }
    LaunchedEffect(state.moveNo) {
        if (state.moveNo != animatedFor) {
            animatedFor = state.moveNo
            prog.snapTo(0f)
            prog.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
    }
    val pending = state.moveNo != animatedFor

    val path = remember { Path() }

    Canvas(
        modifier = modifier
            .aspectRatio(BOARD_W / BOARD_H)
            .pointerInput(viewSeat) {
                detectTapGestures { pos ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val s = min(w / BOARD_W, h / BOARD_H)
                    var best = -1
                    var bestD = Float.MAX_VALUE
                    for (c in 0 until Hex.size) {
                        val d = (cellCenter(c, viewSeat, s, w / 2f, h / 2f) - pos).getDistance()
                        if (d < bestD) { bestD = d; best = c }
                    }
                    if (best >= 0 && bestD <= s * SQ3 / 2f * 1.15f) tap(best)
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val s = min(w / BOARD_W, h / BOARD_H)
        val ox = w / 2f
        val oy = h / 2f
        val shades = arrayOf(C.BoardLight, C.BoardMid, C.BoardDark)

        // 1. cells
        for (c in 0 until Hex.size) {
            buildHex(path, cellCenter(c, viewSeat, s, ox, oy), s * 1.0f)
            drawPath(path, shades[Hex.shade(c)])
        }

        // 2. last move + selection highlights
        fun tint(cell: Int, color: Color) {
            buildHex(path, cellCenter(cell, viewSeat, s, ox, oy), s)
            drawPath(path, color)
        }
        if (state.lastFrom >= 0) tint(state.lastFrom, C.HiTo.copy(alpha = 0.55f))
        if (state.lastTo >= 0) tint(state.lastTo, C.HiFrom.copy(alpha = 0.75f))
        if (selected >= 0) tint(selected, C.HiFrom.copy(alpha = 0.95f))

        // 3. check glow
        for (k in checkedKings) {
            val c = cellCenter(k, viewSeat, s, ox, oy)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFF2D20).copy(alpha = 0.95f), Color(0xFFFF2D20).copy(alpha = 0f)),
                    center = c, radius = s * 1.0f,
                ),
                radius = s * 1.0f, center = c,
            )
        }

        // 4. pieces (the one that just moved is drawn last, sliding)
        val t = if (pending) 0f else prog.value
        val sliding = !pending && t < 1f || pending
        val movingCell = if (state.lastTo >= 0 && state.lastFrom >= 0 && sliding) state.lastTo else -1
        val box = s * 1.78f

        fun drawPiece(v: Int, center: Offset) {
            val p = painters[Piece.owner(v)][Piece.type(v)]
            translate(left = center.x - box / 2f, top = center.y - box / 2f) {
                with(p) { draw(size = Size(box, box)) }
            }
        }
        for (c in 0 until Hex.size) {
            val v = state.board[c]
            if (v == 0 || c == movingCell) continue
            drawPiece(v, cellCenter(c, viewSeat, s, ox, oy))
        }

        // 5. move hints (drawn above pieces so captures are obvious)
        for (tcell in targets) {
            val c = cellCenter(tcell, viewSeat, s, ox, oy)
            if (state.board[tcell] == 0) {
                drawCircle(Color(0x59000000), radius = s * 0.27f, center = c)
            } else {
                drawCircle(Color(0x66000000), radius = s * 0.84f, center = c, style = Stroke(width = s * 0.14f))
            }
        }

        if (movingCell >= 0) {
            val a = cellCenter(state.lastFrom, viewSeat, s, ox, oy)
            val b = cellCenter(state.lastTo, viewSeat, s, ox, oy)
            val p = if (t < 0f) 0f else t
            val pos = Offset(a.x + (b.x - a.x) * p, a.y + (b.y - a.y) * p)
            drawPiece(state.board[state.lastTo], pos)
        }
    }
}

/** Decorative hex lattice for the sign-in backdrop. */
@Composable
fun HexBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.width / 7.5f
        val path = Path()
        val shades = arrayOf(Color(0xFF343434), Color(0xFF313131), Color(0xFF2E2E2E))
        for (r in -2..14) {
            for (q in -6..10) {
                val cx = s * SQ3 * (q + r / 2f)
                val cy = s * 1.5f * r
                if (cx < -s * 2 || cx > size.width + s * 2 || cy > size.height + s * 2) continue
                buildHex(path, Offset(cx, cy), s * 0.97f)
                drawPath(path, shades[(((q - r) % 3) + 3) % 3])
            }
        }
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.55f to C.Charcoal.copy(alpha = 0.85f),
                0.8f to C.Charcoal,
            )
        )
    }
}
