package com.aurelia.seatselect.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.aurelia.seatselect.core.designsystem.theme.Aurelia
import com.aurelia.seatselect.core.designsystem.theme.AureliaType

/** Motion is the interface: everything eases in 400–700ms. */
object Motion {
    const val Quick = 420
    const val Standard = 600
    /** Room-to-room moves inside the aircraft (seat → suite → residence). */
    const val Camera = 1000
    /** Landing ⇄ x-ray orbit, scan and dive: the big continuous camera moves. */
    const val CameraMove = 1400
    const val ScanIn = 1200
    const val ScanOut = 700
    const val Dive = 1300
    const val Lift = 600
    /** Seat ⇄ seat truck along the cabin wall. */
    const val Truck = 750
    /** Chrome waits for the camera to settle before it fades in. */
    const val ChromeDelay = 650
}

fun Modifier.glass(shape: Shape, strong: Boolean = false) = this
    .clip(shape)
    .background(if (strong) Aurelia.GlassStrong else Aurelia.Glass, shape)
    .border(1.dp, Aurelia.Hairline, shape)

@Composable
private fun Modifier.pressable(onClick: () -> Unit, role: Role = Role.Button): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return this
        .scale(if (pressed) 0.97f else 1f)
        .clickable(interactionSource = source, indication = null, role = role, onClick = onClick)
}

@Composable
fun Eyebrow(text: String, color: Color = Aurelia.TextMuted, modifier: Modifier = Modifier) =
    Text(text.uppercase(), style = AureliaType.Eyebrow, color = color, modifier = modifier)

/** Primary pill: the one action per stage. Label changes cross-fade instead of jumping. */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String = "→",
    confirmed: Boolean = false,
) {
    val bg by animateColorAsState(if (confirmed) Color(0xFF2B3A33) else Aurelia.TextPrimary, tween(Motion.Quick), label = "btn")
    val fg by animateColorAsState(if (confirmed) Color(0xFF9FE3C9) else Aurelia.Ink, tween(Motion.Quick), label = "btnText")
    Row(
        modifier
            .height(60.dp)
            .shadow(16.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(bg)
            .pressable(onClick)
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AnimatedContent(label, transitionSpec = { fadeIn(tween(Motion.Quick)) togetherWith fadeOut(tween(Motion.Quick)) }, label = "label") {
            Text(it, style = AureliaType.Button, color = fg)
        }
        Spacer(Modifier.width(16.dp))
        Text(if (confirmed) "✓" else trailing, style = AureliaType.Button, color = fg)
    }
}

/** Persistent "back to map" affordance. */
@Composable
fun BackPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(40.dp)
            .glass(CircleShape)
            .pressable(onClick)
            .padding(start = 14.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("←", style = AureliaType.Small, color = Aurelia.TextPrimary)
        Spacer(Modifier.width(10.dp))
        Text(label, style = AureliaType.Small, color = Aurelia.TextPrimary)
    }
}

/** Floating price chip: a coloured dot, a small label and a price line. */
@Composable
fun PriceChip(label: String, accent: Color, priceText: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(12.dp, RoundedCornerShape(28.dp))
            .glass(RoundedCornerShape(28.dp), strong = true)
            .padding(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).background(accent, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column {
            Eyebrow(label)
            Text(priceText, style = AureliaType.Value.copy(fontSize = AureliaType.Small.fontSize * 1.2f), color = Aurelia.TextPrimary)
        }
    }
}

/** Bottom-left "you are here": current cabin + seat. */
@Composable
fun Breadcrumb(path: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .glass(RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)
            .semantics { contentDescription = "You are in $path" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(2.dp).height(34.dp).background(accent, RoundedCornerShape(1.dp)))
        Spacer(Modifier.width(14.dp))
        Column {
            Eyebrow("You are in")
            AnimatedContent(path, transitionSpec = {
                (fadeIn(tween(Motion.Quick)) + slideInVertically(tween(Motion.Quick)) { it / 2 }) togetherWith
                    (fadeOut(tween(Motion.Quick)) + slideOutVertically(tween(Motion.Quick)) { -it / 2 })
            }, label = "crumb") {
                Text(it, style = AureliaType.Body.copy(fontSize = AureliaType.Small.fontSize * 1.15f), color = Aurelia.TextPrimary)
            }
        }
    }
}

/** Glass round arrow for moving between adjacent seats. */
@Composable
fun SeatArrow(glyph: String, caption: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(48.dp)
                .glass(CircleShape)
                .pressable(onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { Text(glyph, style = AureliaType.Title.copy(fontSize = AureliaType.Title.fontSize * 0.75f), color = Aurelia.TextPrimary) }
        Spacer(Modifier.height(6.dp))
        Text(caption, style = AureliaType.Eyebrow, color = Color(0xFF4A433A))
    }
}

/** Horizontal progress: dots joined by lines, the current step lit in [accent]. */
@Composable
fun StepIndicator(labels: List<String>, step: Int, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.glass(CircleShape).padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            if (i > 0) {
                val on by animateColorAsState(if (i <= step) accent else Color(0x33FFFFFF), tween(Motion.Standard), label = "conn")
                Box(Modifier.padding(horizontal = 10.dp).width(22.dp).height(1.dp).background(on))
            }
            val dot by animateColorAsState(
                when { i < step -> Aurelia.TextMuted; i == step -> accent; else -> Color(0x59FFFFFF) }, tween(Motion.Standard), label = "dot",
            )
            val text by animateColorAsState(
                when { i < step -> Aurelia.TextMuted; i == step -> Aurelia.TextPrimary; else -> Color(0x66FFFFFF) }, tween(Motion.Standard), label = "txt",
            )
            Box(Modifier.size(7.dp).background(dot, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(label, style = AureliaType.Small.copy(fontSize = AureliaType.Eyebrow.fontSize * 1.05f), color = text)
        }
    }
}

/** Charcoal sheet that holds the stage's details, price and action. */
@Composable
fun ChromeSheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(24.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .glass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), strong = true)
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(36.dp).height(4.dp).background(Color(0x33FFFFFF), CircleShape))
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
fun PriceStack(label: String, priceText: String, modifier: Modifier = Modifier, alignEnd: Boolean = false, large: Boolean = true) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Eyebrow(label)
        AnimatedContent(priceText, transitionSpec = {
            (fadeIn(tween(Motion.Quick)) + slideInVertically(tween(Motion.Quick)) { it / 3 }) togetherWith fadeOut(tween(Motion.Quick / 2))
        }, label = "price") {
            Text(it, style = if (large) AureliaType.Price else AureliaType.PriceSmall, color = Aurelia.TextPrimary)
        }
    }
}

@Composable
fun TextLink(text: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Text(
        text,
        style = AureliaType.Small.copy(textDecoration = TextDecoration.Underline),
        color = color,
        modifier = modifier.pressable(onClick).padding(vertical = 8.dp),
    )
