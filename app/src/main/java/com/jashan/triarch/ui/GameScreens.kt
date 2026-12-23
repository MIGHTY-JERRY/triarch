package com.jashan.triarch.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jashan.triarch.game.Engine
import com.jashan.triarch.game.GameState
import com.jashan.triarch.game.Mode
import com.jashan.triarch.game.Out
import com.jashan.triarch.game.Piece
import com.jashan.triarch.vm.AppViewModel

private val PIECE_NAMES = listOf("pawn", "knight", "bishop", "rook", "queen", "king")

fun modeTitle(mode: String) = if (mode == Mode.POINTS) "MATERIAL POINTS" else "LAST KING STANDING"

// -------------------------------------------------------------------- lobby

@Composable
fun LobbyScreen(vm: AppViewModel) {
    val lobby = vm.lobby ?: return
    val share = rememberShare()
    val clipboard = LocalClipboardManager.current
    val full = lobby.lobby_players.size == 3

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("LOBBY", onBack = { vm.leaveLobby() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        ) {
            Pill(modeTitle(lobby.mode), bg = C.Panel2, fg = C.Lemon)
            Spacer(Modifier.height(14.dp))
            Body("Share this code with your friends", color = C.Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Display(
                    lobby.code.toCharArray().joinToString(" "), 70.sp, color = C.Lemon,
                    modifier = Modifier.weight(1f).clickable {
                        clipboard.setText(AnnotatedString(lobby.code)); vm.toast("Code copied")
                    },
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BlockButton("SHARE", { share("Join my Triarch lobby! Code: ${lobby.code}") }, Modifier.weight(1f),
                    filled = false, size = 18.sp, height = 48.dp)
                BlockButton("COPY", { clipboard.setText(AnnotatedString(lobby.code)); vm.toast("Code copied") },
                    Modifier.weight(1f), filled = false, size = 18.sp, height = 48.dp)
            }
            Spacer(Modifier.height(26.dp))
            Display("PLAYERS ${lobby.lobby_players.size}/3", 26.sp)
            Spacer(Modifier.height(10.dp))
            for (seat in 0..2) SeatRow(vm, seat)
            Spacer(Modifier.height(24.dp))
            if (vm.isHost) {
                BlockButton(
                    if (full) "START GAME" else "WAITING FOR PLAYERS",
                    { vm.startGame() }, Modifier.fillMaxWidth(), enabled = full, loading = vm.busy,
                )
            } else {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Panel).padding(18.dp),
                    contentAlignment = Alignment.Center) {
                    Body(if (full) "Waiting for the host to start…" else "Waiting for players…", color = C.Muted)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun SeatRow(vm: AppViewModel, seat: Int) {
    val row = vm.playerAt(seat)
    val pulse = rememberInfiniteTransition(label = "wait")
    val a by pulse.animateFloat(
        0.35f, 0.9f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "waitAlpha",
    )
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(C.Panel).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(C.BoardDark),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(PIECE_RES[seat][Piece.KING]), null, Modifier.size(48.dp))
        }
        Spacer(Modifier.width(14.dp))
        if (row != null) {
            val prof = row.profiles
            val name = prof?.display_name ?: "Player"
            Column(Modifier.weight(1f)) {
                Display(name.uppercase(), 24.sp, maxLines = 1)
                Body("${C.SeatName[seat]} · @${prof?.username ?: ""}", color = C.Muted, size = 14.sp, maxLines = 1)
            }
            if (row.user_id == vm.lobby?.host_id) Pill("HOST", bg = C.Lemon, fg = C.Charcoal)
            Spacer(Modifier.width(8.dp))
            Avatar(name, prof?.avatar_color ?: 0, 38.dp)
        } else {
            Column(Modifier.weight(1f)) {
                Display("OPEN SEAT", 24.sp, color = C.Muted, modifier = Modifier.alpha(a))
                Body("${C.SeatName[seat]} · waiting…", color = C.Muted, size = 14.sp)
            }
        }
    }
}

// --------------------------------------------------------------------- game

private fun pointsLabel(n: Int) = "$n"

private fun describe(token: String, name: (Int) -> String): String {
    val p = token.split(" ")
    return try {
        when (p[0]) {
            "cap" -> "${name(p[1].toInt())} took ${name(p[2].toInt())}'s ${PIECE_NAMES[p[3].toInt()]}"
            "promo" -> "${name(p[1].toInt())} promoted a pawn to queen"
            "mate" -> "${name(p[1].toInt())} was checkmated"
            "resign" -> "${name(p[1].toInt())} resigned"
            "skip" -> "${name(p[1].toInt())} had no moves, turn skipped"
            "draw" -> "The game is a draw"
            else -> ""
        }
    } catch (e: Exception) { "" }
}

@Composable
fun GameScreen(vm: AppViewModel) {
    val lobby = vm.lobby ?: return
    val g = vm.game
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmResign by remember { mutableStateOf(false) }
    BackHandler { confirmLeave = true }

    if (g == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Body("Loading game…", color = C.Muted) }
        return
    }
    val mySeat = vm.mySeat ?: 0
    val left = (mySeat + 2) % 3
    val right = (mySeat + 1) % 3
    val checked = remember(g) { Engine.checkedSeats(g) }
    val kingCells = checked.mapNotNull { s ->
        val kv = Piece.make(s, Piece.KING)
        g.board.indexOf(kv).takeIf { it >= 0 }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BackChevron({ confirmLeave = true })
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Display(modeTitle(g.mode), 18.sp, color = C.Lemon, letterSpacing = 0.5.sp)
                    Body("Lobby ${lobby.code}", size = 12.sp, color = C.Muted)
                }
                if (!g.over && g.alive[mySeat]) {
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(C.Panel)
                            .clickable { confirmResign = true }.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) { Display("RESIGN", 16.sp, color = C.Danger, letterSpacing = 1.sp) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerChip(vm, g, left, checked.contains(left), Modifier.weight(1f))
                PlayerChip(vm, g, right, checked.contains(right), Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                HexBoard(
                    state = g, viewSeat = mySeat, selected = vm.selected, targets = vm.targets,
                    checkedKings = kingCells, onTap = { vm.tapCell(it) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(6.dp))
            StatusBar(vm, g, mySeat, checked.contains(mySeat))
            Spacer(Modifier.height(8.dp))
            PlayerChip(vm, g, mySeat, checked.contains(mySeat), Modifier.fillMaxWidth(), me = true)
            Spacer(Modifier.height(10.dp))
        }

        if (g.over) GameOver(vm, g, mySeat)
    }

    if (confirmLeave) ConfirmDialog(
        "LEAVE MATCH?", "You can come back any time with Resume on the home screen. Your game keeps going.",
        "LEAVE", onYes = { confirmLeave = false; if (g.over) vm.finishAndExit() else vm.leaveLobby() },
        onNo = { confirmLeave = false },
    )
    if (confirmResign) ConfirmDialog(
        "RESIGN?", "All of your pieces will be removed from the board for good.",
        "RESIGN", onYes = { confirmResign = false; vm.resign() }, onNo = { confirmResign = false },
    )
}

@Composable
private fun StatusBar(vm: AppViewModel, g: GameState, mySeat: Int, inCheck: Boolean) {
    val last = g.log.lastOrNull { describe(it, vm::nameOf).isNotEmpty() }
    val text: String
    val hot: Boolean
    if (g.over) { text = "Game over"; hot = false }
    else if (g.turn == mySeat) { text = if (inCheck) "Your move · you are in check!" else "Your move"; hot = true }
    else { text = "${vm.nameOf(g.turn)} is thinking…"; hot = false }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (hot) C.Lemon else C.Panel).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Display(text.uppercase(), 20.sp, color = if (hot) C.Charcoal else C.Ink, letterSpacing = 0.5.sp, maxLines = 1)
        if (last != null) {
            Body(describe(last, vm::nameOf), size = 13.sp, color = if (hot) C.Charcoal else C.Muted, maxLines = 1)
        }
    }
}

@Composable
private fun PlayerChip(vm: AppViewModel, g: GameState, seat: Int, inCheck: Boolean, modifier: Modifier, me: Boolean = false) {
    val prof = vm.playerAt(seat)?.profiles
    val name = prof?.display_name ?: "Player"
    val active = !g.over && g.turn == seat && g.alive[seat]
    val out = !g.alive[seat]
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (active) C.Panel2 else C.Panel)
            .padding(horizontal = 10.dp, vertical = 8.dp).alpha(if (out) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, prof?.avatar_color ?: 0, if (me) 46.dp else 40.dp, ring = if (active) C.Lemon else null)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Body(if (me) "$name (you)" else name, size = 15.sp, weight = FontWeight.Bold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(12.dp).clip(CircleShape).background(C.Seat[seat])
                        .border(1.dp, C.Muted, CircleShape)
                )
                Spacer(Modifier.width(5.dp))
                Body(
                    when {
                        out && g.out[seat] == Out.MATED -> "Checkmated"
                        out -> "Resigned"
                        inCheck -> "In check"
                        else -> C.SeatName[seat]
                    },
                    size = 12.sp, color = if (inCheck && !out) C.Danger else C.Muted, maxLines = 1,
                )
            }
        }
        Display(pointsLabel(g.scores[seat]), 30.sp, color = if (active) C.Lemon else C.Ink)
    }
}

@Composable
private fun GameOver(vm: AppViewModel, g: GameState, mySeat: Int) {
    val iWon = g.winners.contains(mySeat) && !g.draw
    val title = when {
        g.draw -> "DRAW"
        iWon -> "YOU WIN"
        else -> "${vm.nameOf(g.winners.firstOrNull() ?: 0).uppercase()} WINS"
    }
    Box(
        Modifier.fillMaxSize().background(Color(0xCC1E1E1E)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(24.dp).clip(RoundedCornerShape(26.dp)).background(C.Charcoal).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Display(title, 56.sp, color = if (iWon) C.Lemon else C.Ink, align = TextAlign.Center, maxLines = 2, lineHeight = 58.sp)
            Body(modeTitle(g.mode), color = C.Muted, size = 13.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(18.dp))
            val order = (0..2).sortedByDescending { g.scores[it] }
            for (s in order) {
                val prof = vm.playerAt(s)?.profiles
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(prof?.display_name ?: "?", prof?.avatar_color ?: 0, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Body(prof?.display_name ?: "Player", weight = FontWeight.Bold, maxLines = 1)
                        Body(
                            when {
                                g.winners.contains(s) && !g.draw -> "Winner"
                                g.out[s] == Out.MATED -> "Checkmated"
                                g.out[s] == Out.RESIGNED -> "Resigned"
                                else -> "Survived"
                            }, size = 12.sp, color = C.Muted,
                        )
                    }
                    Display("${g.scores[s]} pts", 24.sp, color = if (g.winners.contains(s)) C.Lemon else C.Ink)
                }
            }
            Spacer(Modifier.height(20.dp))
            if (vm.isHost) {
                BlockButton("REMATCH", { vm.startGame() }, Modifier.fillMaxWidth(), loading = vm.busy)
            } else {
                Body("Waiting for the host to start a rematch…", color = C.Muted, size = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            BlockButton("BACK HOME", { vm.finishAndExit() }, Modifier.fillMaxWidth(), filled = false, size = 18.sp, height = 50.dp)
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    Dialog(onDismissRequest = onNo) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(C.Charcoal).padding(22.dp)) {
            Display(title, 34.sp, color = C.Lemon)
            Spacer(Modifier.height(8.dp))
            Body(text, color = C.Ink, lineHeight = 21.sp)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BlockButton("CANCEL", onNo, Modifier.weight(1f), filled = false, size = 18.sp, height = 50.dp)
                BlockButton(yes, onYes, Modifier.weight(1f), size = 18.sp, height = 50.dp)
            }
        }
    }
}
