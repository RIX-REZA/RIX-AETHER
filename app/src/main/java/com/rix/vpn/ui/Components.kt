package com.rix.vpn.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rix.vpn.core.RixRuntime

/** Canvas with two soft colour wells so the UI is not flat. */
@Composable
fun RixSurface(content: @Composable () -> Unit) {
    val palette = LocalRixPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.teal.copy(alpha = palette.wellTeal), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.10f),
                    radius = size.minDimension * 0.75f
                ),
                radius = size.minDimension * 0.75f,
                center = Offset(size.width * 0.16f, size.height * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.teal.copy(alpha = palette.wellTeal), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.88f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.92f, size.height * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(RixColors.SurfaceHigh.copy(alpha = 0.92f), RixColors.Surface.copy(alpha = 0.86f))
                )
            )
            .border(1.dp, RixColors.Stroke.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 4.dp, bottom = 8.dp),
        color = RixColors.TextMuted,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium
    )
}

/** Monospace-ish LTR text for addresses, ports and numbers. */
@Composable
fun MonoText(
    text: String,
    color: Color = RixColors.Text,
    size: Int = 13,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        textAlign = TextAlign.Start,
        // Text has no textDirection parameter; direction lives on the style.
        style = TextStyle(textDirection = TextDirection.Ltr)
    )
}

@Composable
fun SegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RixColors.Surface)
            .border(1.dp, RixColors.Stroke, RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.45f)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (active) RixColors.Teal.copy(alpha = 0.22f) else Color.Transparent,
                animationSpec = tween(220),
                label = "seg-bg"
            )
            val fg by animateColorAsState(
                targetValue = if (active) RixColors.Text else RixColors.TextMuted,
                animationSpec = tween(220),
                label = "seg-fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .clickable(enabled = enabled) { onSelect(index) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = RixColors.Text, fontSize = 14.sp)
            if (subtitle != null) {
                Text(subtitle, color = RixColors.TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RixColors.Background,
                checkedTrackColor = RixColors.Teal,
                uncheckedThumbColor = RixColors.TextMuted,
                uncheckedTrackColor = RixColors.SurfaceHigh,
                uncheckedBorderColor = RixColors.Stroke
            )
        )
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(RixColors.Surface.copy(alpha = 0.75f))
            .border(1.dp, RixColors.Stroke.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, color = RixColors.TextMuted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        MonoText(text = value, color = RixColors.Text, size = 15)
    }
}

@Composable
fun RixChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) RixColors.Teal.copy(alpha = 0.20f) else RixColors.Surface,
        animationSpec = tween(180),
        label = "chip-bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) RixColors.Teal.copy(alpha = 0.65f) else RixColors.Stroke,
        animationSpec = tween(180),
        label = "chip-border"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (selected) RixColors.Text else RixColors.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    }
}

/**
 * The connect orb.
 *
 * Three expanding rings tied to one infinite transition: they stay in phase so
 * the pulse reads as a single heartbeat instead of noise.
 *
 * Two deliberate performance choices, because this composable is on screen the
 * whole time the user is looking at the app:
 *  - the infinite transition is only *created* while there is something to
 *    animate. A transition left running on an idle screen keeps a frame
 *    callback and a redraw alive forever for a picture that never changes;
 *  - the animated value is kept as a [State] and read inside the draw lambda,
 *    so a frame invalidates drawing only. Reading it in the composable body
 *    would recompose this whole subtree sixty times a second.
 */
@Composable
fun PowerOrb(
    phase: RixRuntime.Phase,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val active = phase == RixRuntime.Phase.RUNNING
    // Both waiting phases are cancellable, and they are cancellable for the
    // same reason: the user has asked for a connection they no longer want, and
    // waiting for the attempt to give up on its own takes minutes. STOPPING is
    // the one phase that is not -- a teardown is already on its way.
    val cancellable = phase == RixRuntime.Phase.STARTING || phase == RixRuntime.Phase.CONNECTING
    val stopping = phase == RixRuntime.Phase.STOPPING
    val failed = phase == RixRuntime.Phase.ERROR
    val animating = active || cancellable || stopping

    val accent = when {
        active -> RixColors.Teal
        failed -> RixColors.Danger
        cancellable || stopping -> RixColors.Warning
        else -> RixColors.Teal
    }
    val deep = when {
        active -> RixColors.TealDeep
        failed -> RixColors.Danger
        else -> RixColors.TealDeep
    }

    // Created only while there is something to animate: an infinite transition
    // left on an idle screen keeps a frame callback alive forever for a picture
    // that never changes.
    val pulse: State<Float>? = if (animating) {
        val transition = rememberInfiniteTransition(label = "orb")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse"
        )
    } else {
        null
    }

    // A separate, faster, linear turn for the sweep. It is an indeterminate
    // spinner on purpose: how long a connect takes depends on the network, and
    // a bar that filled on a timer would be inventing a number.
    val spin: State<Float>? = if (cancellable || stopping) {
        val transition = rememberInfiniteTransition(label = "orb-sweep")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sweep"
        )
    } else {
        null
    }

    val (glyph, label) = when {
        active -> Icons.Rounded.PowerSettingsNew to s.s("قطع", "Disconnect")
        cancellable -> Icons.Rounded.Close to s.s("لغو", "Cancel")
        stopping -> Icons.Rounded.Close to s.s("قطع...", "Stopping")
        else -> Icons.Rounded.Security to s.s("اتصال", "Connect")
    }

    Box(
        modifier = modifier.size(232.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val base = size.minDimension / 2f

            if (active || cancellable) {
                val phase0 = pulse?.value ?: 0f
                repeat(3) { index ->
                    val phase = (phase0 + index / 3f) % 1f
                    val radius = base * (0.58f + 0.42f * phase)
                    val alpha = (1f - phase) * 0.28f
                    drawCircle(
                        color = accent.copy(alpha = alpha),
                        radius = radius,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
                    )
                }
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (active) 0.30f else 0.14f),
                        Color.Transparent
                    )
                ),
                radius = base * 0.72f
            )

            // The track the sweep runs on, so the arc reads as something moving
            // along a rail rather than a stray line.
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = base * 0.86f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2f)
            )
            spin?.let {
                val arcRadius = base * 0.86f
                drawArc(
                    color = accent,
                    startAngle = it.value * 360f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 3.2f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .size(150.dp)
                .clip(CircleShape)
                // A two-stop diagonal rather than a fill: the orb is the one
                // large surface on the home screen, and a gradient makes it
                // read as lit from the top-left instead of painted on.
                .background(Brush.linearGradient(listOf(deep, accent)))
                .border(1.5.dp, accent.copy(alpha = 0.75f), CircleShape)
                // Enabled wherever a press means something. It used to be
                // `enabled = !busy`, which is the whole reason a second tap
                // during a connect did nothing: the control the user was
                // pressing to cancel had been switched off until the thing they
                // wanted to cancel had finished.
                .clickable(
                    enabled = phase != RixRuntime.Phase.STOPPING,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = glyph,
                    contentDescription = null,
                    tint = RixColors.OnAccent,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    color = RixColors.OnAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Small pill used for "پیشنهادی" style hints on [SelectCard]. */
@Composable
fun RixBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = if (RixColors.isDark) 0.18f else 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * One row of a chooser: icon, title, explanation and a radio mark.
 *
 * Used for both "نوع اتصال" and "پروتکل" so the two lists read as one design
 * instead of two different widget styles.
 */
@Composable
fun SelectCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = RixColors.Teal,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.8f) else RixColors.Stroke,
        animationSpec = tween(180),
        label = "sel-border"
    )
    val background by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = if (RixColors.isDark) 0.15f else 0.09f)
        } else {
            RixColors.Surface
        },
        animationSpec = tween(180),
        label = "sel-bg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = if (RixColors.isDark) 0.16f else 0.11f))
                .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }

        Spacer(Modifier.width(11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = RixColors.Text,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
                if (badge != null) {
                    Spacer(Modifier.width(7.dp))
                    RixBadge(badge, accent)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = RixColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) accent else RixColors.TextMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * The app's profile mark: a gradient ring around the RIX bolt.
 *
 * Drawn in Compose rather than shipped as a bitmap so it stays sharp at any
 * size, follows the palette when the skin changes, and costs no APK weight.
 * It is the same mark as the launcher icon, so the icon the user taps and the
 * badge inside the app read as one identity.
 */
@Composable
fun RixLogo(sizeDp: Int = 56, modifier: Modifier = Modifier) {
    val accent = RixColors.Teal
    val teal = RixColors.Teal
    val disc = RixColors.BackgroundLift

    Canvas(modifier = modifier.size(sizeDp.dp)) {
        val d = size.minDimension
        val mid = Offset(size.width / 2f, size.height / 2f)

        // Sweep ring: accent on one side, teal on the other.
        drawCircle(brush = Brush.sweepGradient(listOf(accent, teal, accent)), radius = d / 2f)
        drawCircle(color = disc, radius = d / 2f - d * 0.06f)

        // Soft inner glow so the mark does not look like a flat sticker.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.38f), Color.Transparent),
                center = mid,
                radius = d * 0.42f
            ),
            radius = d * 0.42f,
            center = mid
        )

        val bolt = Path().apply {
            moveTo(mid.x + d * 0.085f, mid.y - d * 0.215f)
            lineTo(mid.x - d * 0.115f, mid.y + d * 0.030f)
            lineTo(mid.x - d * 0.005f, mid.y + d * 0.030f)
            lineTo(mid.x - d * 0.075f, mid.y + d * 0.220f)
            lineTo(mid.x + d * 0.120f, mid.y - d * 0.040f)
            lineTo(mid.x + d * 0.010f, mid.y - d * 0.040f)
            close()
        }
        drawPath(bolt, brush = Brush.linearGradient(listOf(teal, accent)))
    }
}

/**
 * The address the far end sees, shown between the up and down tiles.
 *
 * Reads as a placeholder until the first probe answers, so the row never
 * collapses and the layout does not jump when the address arrives.
 */
@Composable
fun IpTile(
    ip: String,
    colo: String?,
    loc: String?,
    country: String?,
    city: String?,
    isp: String?,
    live: Boolean,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val accent = if (ip.isNotBlank()) RixColors.Teal else RixColors.TextMuted

    // Where the address is registered, then whose network it is on. The trace
    // only knows the edge that answered, so the city, the country and the ISP
    // are whatever the lookup managed to add.
    val place = buildList {
        city?.takeIf { it.isNotBlank() }?.let { add(it) }
        (country?.takeIf { it.isNotBlank() } ?: loc?.takeIf { it.isNotBlank() })
            ?.let { add(it) }
        isp?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" \u00b7 ")

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(RixColors.Surface.copy(alpha = 0.75f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Public,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                s.s("\u0622\u06cc\u200c\u067e\u06cc \u062e\u0631\u0648\u062c\u06cc", "Exit IP"),
                color = RixColors.TextMuted,
                fontSize = 10.5.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (ip.isNotBlank()) ip else if (live) "..." else "\u2014",
            color = if (ip.isNotBlank()) RixColors.Text else RixColors.TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(textDirection = TextDirection.Ltr)
        )
        val caption = if (place.isNotBlank()) {
            place
        } else {
            listOfNotNull(
                colo?.takeIf { it.isNotBlank() },
                loc?.takeIf { it.isNotBlank() }
            ).joinToString(" \u00b7 ")
        }
        if (caption.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = caption,
                color = RixColors.TextMuted,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * A settings group that folds away.
 *
 * The options screen had grown to nine stacked cards of equal weight, which is
 * a wall of controls with no hierarchy. Folding the rarely-touched groups keeps
 * the common ones visible and makes the screen scannable.
 */
@Composable
fun ExpandableCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    initiallyExpanded: Boolean = false,
    accent: Color = RixColors.Teal,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "chevron"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        RixColors.SurfaceHigh.copy(alpha = 0.92f),
                        RixColors.Surface.copy(alpha = 0.86f)
                    )
                )
            )
            .border(1.dp, RixColors.Stroke.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = if (RixColors.isDark) 0.16f else 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(11.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = RixColors.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, color = RixColors.TextMuted, fontSize = 11.sp)
                }
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = RixColors.TextMuted,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(arrow)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                content()
            }
        }
    }
}

/**
 * Switches between the two skins.
 *
 * The previous control cycled through three modes, so from «خودکار» a tap landed
 * on روشن in the middle of the night and the next one on تاریک: the icon said
 * nothing about what the app currently looked like, and the button did not do
 * the one thing it looks like it does. It now shows the skin the app is actually
 * drawing -- the system one included -- and a tap moves it to the other, which
 * turns «خودکار» into an explicit choice only when the user makes one.
 */
@Composable
fun ThemeIconButton(dark: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(RixColors.Surface.copy(alpha = 0.8f))
            .border(1.dp, RixColors.Stroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = dark,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
            label = "theme-icon"
        ) { isDark ->
            Icon(
                imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = if (isDark) {
                    s.s("روشن کردن", "Switch to light")
                } else {
                    s.s("تاریک کردن", "Switch to dark")
                },
                tint = if (isDark) RixColors.Teal else RixColors.Warning,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}