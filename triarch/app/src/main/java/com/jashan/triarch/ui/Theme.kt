package com.jashan.triarch.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.jashan.triarch.R

/** Palette: charcoal + lemon (poster-style), with a classic green chess board. */
object C {
    val Charcoal = Color(0xFF2E2E2E)
    val Deep = Color(0xFF262626)
    val Panel = Color(0xFF383838)
    val Panel2 = Color(0xFF454545)
    val Line = Color(0xFF4F4F4F)
    val Lemon = Color(0xFFFFF44F)
    val Ink = Color(0xFFF5F5F0)
    val Muted = Color(0xFFA4A49C)
    val Danger = Color(0xFFFF6B5B)

    val BoardLight = Color(0xFFEEEED2)
    val BoardMid = Color(0xFFB4C58F)
    val BoardDark = Color(0xFF769656)
    val HiFrom = Color(0xFFF5F682)
    val HiTo = Color(0xFFBBCB4A)

    /** Seat colours: white, black, gray. */
    val Seat = listOf(Color(0xFFF2F2F2), Color(0xFF111111), Color(0xFF9AA4B0))
    val SeatName = listOf("White", "Black", "Gray")

    val Avatars = listOf(
        Color(0xFFFFF44F), Color(0xFFFF7A6B), Color(0xFF6FE3B2), Color(0xFF6FB8FF),
        Color(0xFFB79CFF), Color(0xFFFFB347), Color(0xFFFF8FC7), Color(0xFFE9E9E4),
    )
}

val Anton = FontFamily(Font(R.font.anton_regular))

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

@Composable
fun TriarchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Lemon,
            onPrimary = C.Charcoal,
            secondary = C.Lemon,
            onSecondary = C.Charcoal,
            background = C.Charcoal,
            onBackground = C.Ink,
            surface = C.Panel,
            onSurface = C.Ink,
            surfaceVariant = C.Panel2,
            onSurfaceVariant = C.Muted,
            outline = C.Line,
            error = C.Danger,
        ),
        content = content,
    )
}
