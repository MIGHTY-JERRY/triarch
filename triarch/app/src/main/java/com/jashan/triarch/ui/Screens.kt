package com.jashan.triarch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jashan.triarch.game.Mode
import com.jashan.triarch.vm.AppViewModel
import com.jashan.triarch.vm.Screen

// ------------------------------------------------------------------ branding

@Composable
fun Splash() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Display("TRIARCH", 64.sp, color = C.Lemon, letterSpacing = 2.sp)
            Body("by Jashan", color = C.Muted, letterSpacing = 3.sp)
        }
    }
}

// ---------------------------------------------------------------------- auth

@Composable
fun AuthScreen(vm: AppViewModel) {
    var create by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize()) {
        HexBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Display("TRIARCH", 92.sp, color = C.Lemon, letterSpacing = 2.sp, lineHeight = 96.sp)
            Body("by Jashan", color = C.Ink, letterSpacing = 4.sp, size = 15.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            Display("THREE KINGS.\nONE THRONE.", 30.sp, lineHeight = 34.sp)
            Spacer(Modifier.height(44.dp))

            Row(Modifier.fillMaxWidth()) {
                AuthTab("SIGN IN", !create, Modifier.weight(1f)) { create = false }
                Spacer(Modifier.width(10.dp))
                AuthTab("CREATE ACCOUNT", create, Modifier.weight(1f)) { create = true }
            }
            Spacer(Modifier.height(18.dp))
            TriField(
                user, { user = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Username",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Ascii),
                maxLen = 16,
            )
            Spacer(Modifier.height(12.dp))
            TriField(
                pass, { pass = it }, "Password", password = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Spacer(Modifier.height(20.dp))
            BlockButton(
                if (create) "CREATE ACCOUNT" else "SIGN IN",
                onClick = { vm.authenticate(user, pass, create) },
                modifier = Modifier.fillMaxWidth(),
                loading = vm.busy,
            )
            Spacer(Modifier.height(14.dp))
            Body(
                if (create) "Pick any username (3–16 letters, numbers or _). No e-mail needed."
                else "New here? Tap Create account — it takes ten seconds.",
                color = C.Muted, size = 14.sp,
            )
            if (!vm.configured) {
                Spacer(Modifier.height(18.dp))
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(C.Panel).padding(16.dp)) {
                    Body(
                        "Backend not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY as GitHub repo variables and rebuild (see README).",
                        color = C.Lemon, size = 14.sp,
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun AuthTab(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) C.Lemon else C.Panel)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Display(label, 18.sp, color = if (active) C.Charcoal else C.Muted, letterSpacing = 1.sp, maxLines = 1)
    }
}

// ---------------------------------------------------------------------- home

@Composable
fun HomeScreen(vm: AppViewModel) {
    val p = vm.profile
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Display("TRIARCH", 34.sp, color = C.Lemon, letterSpacing = 1.sp)
                Body("by Jashan", size = 13.sp, color = C.Muted, letterSpacing = 2.sp)
            }
            Box(Modifier.clip(CircleShape).clickable { vm.go(Screen.Profile) }) {
                Avatar(p?.display_name ?: "?", p?.avatar_color ?: 0, 52.dp)
            }
        }
        Spacer(Modifier.height(26.dp))
        Display("HEY, ${(p?.display_name ?: "PLAYER").uppercase()}", 46.sp, lineHeight = 48.sp, maxLines = 2)
        Spacer(Modifier.height(16.dp))

        val games = p?.games_played ?: 0
        val wins = p?.wins ?: 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBlock("GAMES", games.toString(), Modifier.weight(1f))
            StatBlock("WINS", wins.toString(), Modifier.weight(1f))
            StatBlock("WIN RATE", if (games == 0) "–" else "${wins * 100 / games}%", Modifier.weight(1f))
        }

        val resume = vm.resumeLobby
        if (resume != null) {
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Panel)
                    .clickable { vm.resume() }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(5.dp).height(44.dp).clip(RoundedCornerShape(3.dp)).background(C.Lemon))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Display(if (resume.status == "playing") "GAME IN PROGRESS" else "LOBBY OPEN", 22.sp)
                    Body("Code ${resume.code} · tap to rejoin", color = C.Muted, size = 14.sp)
                }
                Display("RESUME", 20.sp, color = C.Lemon)
            }
        }

        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(C.Lemon)
                .clickable { showCreate = true }.padding(22.dp),
        ) {
            Display("CREATE\nLOBBY", 48.sp, color = C.Charcoal, lineHeight = 46.sp, modifier = Modifier.align(Alignment.CenterStart))
            Body("Host a game for two friends", color = C.Charcoal, size = 14.sp, weight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd))
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(20.dp)).background(C.Panel)
                .clickable { showJoin = true }.padding(22.dp),
        ) {
            Display("JOIN LOBBY", 40.sp, color = C.Lemon, modifier = Modifier.align(Alignment.CenterStart))
            Body("Enter a 5-letter code", color = C.Muted, size = 14.sp, weight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BlockButton("HOW TO PLAY", { vm.go(Screen.Rules) }, Modifier.weight(1f), filled = false, size = 18.sp, height = 52.dp)
            BlockButton("MY PROFILE", { vm.go(Screen.Profile) }, Modifier.weight(1f), filled = false, size = 18.sp, height = 52.dp)
        }
        Spacer(Modifier.height(28.dp))
        Body("TRIARCH · by Jashan", color = C.Muted, size = 12.sp, letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(24.dp))
    }

    if (showCreate) CreateLobbyDialog(vm, onClose = { showCreate = false })
    if (showJoin) JoinLobbyDialog(vm, onClose = { showJoin = false })
}

@Composable
private fun StatBlock(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(C.Panel).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Display(value, 34.sp, color = C.Ink)
        Body(label, size = 12.sp, color = C.Muted, letterSpacing = 1.5.sp, weight = FontWeight.Bold)
    }
}

@Composable
private fun CreateLobbyDialog(vm: AppViewModel, onClose: () -> Unit) {
    var mode by remember { mutableStateOf(Mode.LAST_KING) }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(C.Charcoal).padding(22.dp)) {
            Display("NEW LOBBY", 36.sp, color = C.Lemon)
            Spacer(Modifier.height(4.dp))
            Body("Choose how the game is won.", color = C.Muted)
            Spacer(Modifier.height(16.dp))
            ModeCard(
                "LAST KING STANDING", "Checkmate your rivals. Their pieces vanish. The final king wins.",
                mode == Mode.LAST_KING,
            ) { mode = Mode.LAST_KING }
            Spacer(Modifier.height(10.dp))
            ModeCard(
                "MATERIAL POINTS", "Captures score points (P1 N3 B3 R5 Q9). The game ends at the first checkmate or resignation; most points wins.",
                mode == Mode.POINTS,
            ) { mode = Mode.POINTS }
            Spacer(Modifier.height(20.dp))
            BlockButton(
                "CREATE LOBBY", { vm.createLobby(mode); onClose() },
                Modifier.fillMaxWidth(), loading = vm.busy,
            )
        }
    }
}

@Composable
private fun ModeCard(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) C.Lemon else C.Panel)
            .clickable(onClick = onClick).padding(16.dp),
    ) {
        Display(title, 24.sp, color = if (selected) C.Charcoal else C.Ink, letterSpacing = 0.5.sp)
        Spacer(Modifier.height(4.dp))
        Body(desc, size = 14.sp, color = if (selected) C.Charcoal else C.Muted, lineHeight = 18.sp)
    }
}

@Composable
private fun JoinLobbyDialog(vm: AppViewModel, onClose: () -> Unit) {
    var code by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(C.Charcoal).padding(22.dp)) {
            Display("JOIN LOBBY", 36.sp, color = C.Lemon)
            Spacer(Modifier.height(4.dp))
            Body("Type the code your friend shared.", color = C.Muted)
            Spacer(Modifier.height(16.dp))
            TriField(
                code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() } }, "Lobby code",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
                maxLen = 5,
            )
            Spacer(Modifier.height(18.dp))
            BlockButton(
                "JOIN", { vm.joinLobby(code); onClose() },
                Modifier.fillMaxWidth(), enabled = code.length >= 4, loading = vm.busy,
            )
        }
    }
}

// ------------------------------------------------------------------- profile

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val p = vm.profile ?: return
    var name by remember(p.id) { mutableStateOf(p.display_name) }
    var bio by remember(p.id) { mutableStateOf(p.bio) }
    var color by remember(p.id) { mutableIntStateOf(p.avatar_color) }
    val dirty = name.trim() != p.display_name || bio.trim() != p.bio || color != p.avatar_color

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("PROFILE", onBack = { vm.go(Screen.Home) })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(name.ifBlank { "?" }, color, 84.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Display(name.ifBlank { "PLAYER" }.uppercase(), 34.sp, maxLines = 1)
                    Body("@${p.username}", color = C.Muted)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBlock("GAMES", p.games_played.toString(), Modifier.weight(1f))
                StatBlock("WINS", p.wins.toString(), Modifier.weight(1f))
                StatBlock(
                    "WIN RATE",
                    if (p.games_played == 0) "–" else "${p.wins * 100 / p.games_played}%",
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(24.dp))
            Display("AVATAR COLOUR", 22.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                C.Avatars.forEachIndexed { i, c ->
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(c)
                            .then(if (i == color) Modifier.background(Color.Transparent) else Modifier)
                            .clickable { color = i },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (i == color) Box(Modifier.size(12.dp).clip(CircleShape).background(C.Charcoal))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            TriField(name, { name = it }, "Display name", maxLen = 24)
            Spacer(Modifier.height(12.dp))
            TriField(bio, { bio = it }, "Bio (optional)", maxLen = 140, singleLine = false)
            Spacer(Modifier.height(22.dp))
            BlockButton(
                "SAVE CHANGES", { vm.saveProfile(name, bio, color) },
                Modifier.fillMaxWidth(), enabled = dirty && name.isNotBlank(), loading = vm.busy,
            )
            Spacer(Modifier.height(12.dp))
            BlockButton("SIGN OUT", { vm.signOut() }, Modifier.fillMaxWidth(), filled = false, size = 18.sp, height = 50.dp)
            Spacer(Modifier.height(30.dp))
        }
    }
}

// --------------------------------------------------------------------- rules

@Composable
fun RulesScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("HOW TO PLAY", onBack = { vm.go(Screen.Home) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Rule("THE GAME",
                "Three players, one hexagonal board. White, Black and Gray each start with 17 pieces on their own side. " +
                    "Turns go you → the player on your right → the player on your left. Your army always faces you.")
            Rule("PIECES",
                "Rook – slides across hex edges (6 directions).\n" +
                    "Bishop – slides through hex corners (6 directions) and stays on its colour. You have three, one per shade.\n" +
                    "Queen – rook and bishop together.\n" +
                    "Knight – leaps over others to one of 12 cells three steps away that aren't on a straight line.\n" +
                    "King – one step to any of the 12 touching cells.\n" +
                    "Pawn – moves one cell straight ahead (two on its first move) and captures on the two cells diagonally ahead. " +
                    "A pawn that reaches the edge of the board becomes a queen.")
            Rule("CHECK AND CHECKMATE",
                "Either rival can check you. You may never end your move with your king attacked by anyone. " +
                    "If you have no legal move while in check, you are checkmated and all of your pieces vanish from the board.")
            Rule("STALEMATE",
                "No legal move but not in check: your turn is skipped. If only two players remain, it's a draw.")
            Rule("LAST KING STANDING",
                "Keep going until only one king is left. That player wins.")
            Rule("MATERIAL POINTS",
                "Every capture scores: pawn 1, knight 3, bishop 3, rook 5, queen 9. " +
                    "The game ends at the first checkmate or resignation, and the player with the most points wins.")
            Rule("GOOD TO KNOW",
                "Kings can't be captured, there's no castling and no en passant. " +
                    "You can leave a match and come back with Resume. Resigning removes your pieces for good.")
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun Rule(title: String, text: String) {
    Column(Modifier.padding(bottom = 22.dp)) {
        Display(title, 26.sp, color = C.Lemon, letterSpacing = 0.5.sp)
        Spacer(Modifier.height(6.dp))
        Body(text, size = 16.sp, lineHeight = 22.sp, weight = FontWeight.Normal, color = C.Ink)
    }
}
