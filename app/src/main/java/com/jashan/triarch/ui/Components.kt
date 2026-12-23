package com.jashan.triarch.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.LocalIndication
import kotlinx.coroutines.delay

/** Big condensed display type (Anton). */
@Composable
fun Display(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = C.Ink,
    letterSpacing: TextUnit = 0.sp,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Text(
        text = text, modifier = modifier, color = color, fontSize = size,
        fontFamily = Anton, letterSpacing = letterSpacing, textAlign = align,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, lineHeight = lineHeight,
    )
}

/** Body copy (Barlow). */
@Composable
fun Body(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    color: Color = C.Ink,
    weight: FontWeight = FontWeight.Medium,
    align: TextAlign? = null,
    letterSpacing: TextUnit = 0.sp,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Text(
        text = text, modifier = modifier, color = color, fontSize = size,
        fontFamily = Barlow, fontWeight = weight, textAlign = align,
        letterSpacing = letterSpacing, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        lineHeight = lineHeight,
    )
}

/** Solid block button with a soft press-scale. */
@Composable
fun BlockButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = true,
    loading: Boolean = false,
    size: TextUnit = 22.sp,
    height: Dp = 56.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.97f else 1f, tween(110), label = "press")
    val shape = RoundedCornerShape(14.dp)
    val bg = when {
        !enabled -> C.Panel
        filled -> C.Lemon
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> C.Muted
        filled -> C.Charcoal
        else -> C.Lemon
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(height)
            .clip(shape)
            .background(bg)
            .then(if (!filled && enabled) Modifier.border(BorderStroke(2.dp, C.Lemon), shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled && !loading,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = fg, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
        } else {
            Display(text, size, color = fg, letterSpacing = 1.sp, maxLines = 1)
        }
    }
}

/** Text field in the app's style. */
@Composable
fun TriField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    maxLen: Int = 40,
) {
    var visible by remember { mutableStateOf(false) }
    val trailing: (@Composable () -> Unit)? = if (password) {
        @Composable {
            Body(
                if (visible) "HIDE" else "SHOW", size = 13.sp, color = C.Lemon, weight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { visible = !visible }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    } else null
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= maxLen) onChange(it) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        label = { Body(label, size = 15.sp, color = C.Muted) },
        textStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = C.Ink),
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(14.dp),
        trailingIcon = trailing,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Lemon,
            unfocusedBorderColor = C.Line,
            focusedContainerColor = C.Panel,
            unfocusedContainerColor = C.Panel,
            cursorColor = C.Lemon,
            focusedTextColor = C.Ink,
            unfocusedTextColor = C.Ink,
            focusedLabelColor = C.Lemon,
            unfocusedLabelColor = C.Muted,
        ),
    )
}

/** Round avatar with the player's initial. */
@Composable
fun Avatar(name: String, colorIdx: Int, size: Dp, modifier: Modifier = Modifier, ring: Color? = null) {
    val c = C.Avatars[((colorIdx % C.Avatars.size) + C.Avatars.size) % C.Avatars.size]
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
    Box(
        modifier = modifier
            .size(size)
            .then(if (ring != null) Modifier.border(3.dp, ring, CircleShape) else Modifier)
            .padding(if (ring != null) 3.dp else 0.dp)
            .clip(CircleShape)
            .background(c),
        contentAlignment = Alignment.Center,
    ) {
        Display(initial, (size.value * 0.52f).sp, color = C.Charcoal)
    }
}

/** Slide-down message banner. Put inside a Box. */
@Composable
fun BoxScope.Banner(message: String?, offline: Boolean, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf("") }
    if (message != null) shown = message
    LaunchedEffect(message) {
        if (message != null) {
            delay(3800)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        Box(
            Modifier
                .padding(16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.Lemon)
                .clickable { onDismiss() }
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Body(shown, color = C.Charcoal, weight = FontWeight.Bold, size = 16.sp)
        }
    }
    AnimatedVisibility(
        visible = offline && message == null,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = fadeIn(), exit = fadeOut(),
    ) {
        Box(
            Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(C.Danger)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Body("Reconnecting…", color = C.Charcoal, weight = FontWeight.Bold, size = 13.sp)
        }
    }
}

/** Small pill label. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, bg: Color = C.Panel2, fg: Color = C.Ink) {
    Box(modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Body(text, size = 13.sp, color = fg, weight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1)
    }
}

/** Simple back chevron button drawn with text so we need no icon library. */
@Composable
fun BackChevron(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(C.Panel)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Display("‹", 30.sp, color = C.Ink)
    }
}

@Composable
fun ScreenTitle(title: String, onBack: (() -> Unit)?, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BackChevron(onBack)
            Spacer(Modifier.width(14.dp))
        }
        Display(title, 34.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}

/** Opens the Android share sheet with some text. */
@Composable
fun rememberShare(): (String) -> Unit {
    val ctx = LocalContext.current
    return remember(ctx) {
        { text: String ->
            val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(android.content.Intent.createChooser(i, "Share lobby code"))
        }
    }
}

