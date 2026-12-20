package com.example.ui.mascot

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.CardSurface
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.WarmBorder
import com.example.util.AppConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class DakbhaiMood {
    HAPPY,
    SLEEPY,
    EXCITED,
    WORRIED,
    PARTY
}

enum class DakbhaiReaction {
    HAPPY,
    FLYING,
    CURIOUS_STAMP,
    THUMBS_UP,
    RUNNING_BAG,
    PARTY,
    WORRIED
}

/**
 * Reusable Path/Paint scratchpad kept per mascot instance so 60fps Canvas draws
 * do not allocate Path objects on every frame.
 */
private class DakbhaiDrawCache {
    val tailPath = Path()
    val crownPath = Path()
    val dropPath = Path()
    val zPath = Path()
    val upperBeakPath = Path()
    val lowerBeakPath = Path()
    val heartPath = Path()
    val planePath = Path()
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
}

@Composable
fun DakbhaiMascot(
    mood: DakbhaiMood,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    holdingParcel: Boolean = false,
    reaction: DakbhaiReaction? = null,
    interactive: Boolean = false,
    showPlaneProp: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val drawCache = remember { DakbhaiDrawCache() }

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animateNow = isResumed && !reduceMotion

    // Touch & gesture state
    var lastTouchMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isIdleAsleep by remember { mutableStateOf(false) }
    var isPetted by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragTarget by remember { mutableStateOf(Offset.Zero) }
    var lookTarget by remember { mutableStateOf(Offset.Zero) }
    var sensorTilt by remember { mutableStateOf(Offset.Zero) }

    var speechLineIndex by remember { mutableStateOf<Int?>(null) }
    val hopAnim = remember { Animatable(0f) }
    val spinAnim = remember { Animatable(0f) }
    val heartProgress = remember { Animatable(0f) }

    // Natural blink trigger
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(animateNow) {
        if (!animateNow) {
            isBlinking = false
            return@LaunchedEffect
        }
        while (true) {
            delay(3400L)
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    // 20-second inactivity sleep check for interactive mascots
    LaunchedEffect(interactive, lastTouchMs, animateNow) {
        if (!interactive) return@LaunchedEffect
        isIdleAsleep = false
        delay(AppConfig.MASCOT_SLEEP_IDLE_TIMEOUT_MS)
        isIdleAsleep = true
    }

    // Optional sensor parallax (registered only while visible & resumed & interactive)
    DisposableEffect(interactive, isResumed, reduceMotion) {
        if (!interactive || !isResumed || reduceMotion) {
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val listener = object : SensorEventListener {
            private var smoothX = 0f
            private var smoothY = 0f

            override fun onSensorChanged(event: SensorEvent) {
                val rawX: Float
                val rawY: Float
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    rawX = (event.values.getOrElse(1) { 0f } * 2.4f).coerceIn(-1f, 1f)
                    rawY = (event.values.getOrElse(0) { 0f } * 2.4f).coerceIn(-1f, 1f)
                } else {
                    rawX = (-event.values.getOrElse(0) { 0f } / 6f).coerceIn(-1f, 1f)
                    rawY = ((event.values.getOrElse(1) { 0f } - 4.5f) / 6f).coerceIn(-1f, 1f)
                }
                val alpha = 0.14f
                smoothX += (rawX - smoothX) * alpha
                smoothY += (rawY - smoothY) * alpha
                sensorTilt = Offset(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    val effectiveMood by remember(mood, reaction, isIdleAsleep, isPetted) {
        derivedStateOf {
            when {
                isPetted -> DakbhaiMood.PARTY
                reaction == DakbhaiReaction.PARTY -> DakbhaiMood.PARTY
                reaction == DakbhaiReaction.WORRIED -> DakbhaiMood.WORRIED
                reaction == DakbhaiReaction.FLYING || reaction == DakbhaiReaction.RUNNING_BAG -> DakbhaiMood.EXCITED
                reaction == null && mood == DakbhaiMood.SLEEPY -> DakbhaiMood.SLEEPY
                isIdleAsleep && reaction == null -> DakbhaiMood.SLEEPY
                else -> mood
            }
        }
    }

    // Spring-back drag offset
    val animatedDrag by animateOffsetAsState(
        targetValue = if (isDragging) dragTarget else Offset.Zero,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drag_spring"
    )

    val combinedParallax by remember {
        derivedStateOf {
            if (isDragging) {
                lookTarget
            } else {
                Offset(
                    x = (sensorTilt.x * 0.85f + lookTarget.x * 0.5f).coerceIn(-1f, 1f),
                    y = (sensorTilt.y * 0.85f + lookTarget.y * 0.5f).coerceIn(-1f, 1f)
                )
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "dakbhai_life")
    val lifePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (animateNow) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "life_phase"
    )

    val sleepyZPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (animateNow) 1f else 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sleep_z"
    )

    val maxDragPx = with(density) { (size * 0.18f).toPx() }
    val sizePx = with(density) { size.toPx() }

    val cooLines = listOf(
        stringResource(R.string.dakbhai_coo_1),
        stringResource(R.string.dakbhai_coo_2),
        stringResource(R.string.dakbhai_coo_3),
        stringResource(R.string.dakbhai_coo_4)
    )
    val accessibilityDesc = stringResource(R.string.dakbhai_content_desc)

    val gestureMod = if (interactive) {
        Modifier
            .semantics {
                contentDescription = accessibilityDesc
                role = Role.Button
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        lastTouchMs = System.currentTimeMillis()
                        isIdleAsleep = false
                        speechLineIndex = ((speechLineIndex ?: -1) + 1) % cooLines.size
                        scope.launch {
                            hopAnim.snapTo(0f)
                            hopAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(160, easing = FastOutSlowInEasing)
                            )
                            hopAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                            delay(2400L)
                            speechLineIndex = null
                        }
                    },
                    onDoubleTap = {
                        lastTouchMs = System.currentTimeMillis()
                        isIdleAsleep = false
                        scope.launch {
                            spinAnim.snapTo(0f)
                            spinAnim.animateTo(
                                targetValue = 360f,
                                animationSpec = tween(520, easing = FastOutSlowInEasing)
                            )
                            spinAnim.snapTo(0f)
                        }
                    },
                    onLongPress = {
                        lastTouchMs = System.currentTimeMillis()
                        isIdleAsleep = false
                        isPetted = true
                        scope.launch {
                            heartProgress.snapTo(0f)
                            heartProgress.animateTo(1f, animationSpec = tween(1300))
                            delay(350L)
                            isPetted = false
                            heartProgress.snapTo(0f)
                        }
                    }
                )
            }
            .pointerInput(sizePx, maxDragPx) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        lastTouchMs = System.currentTimeMillis()
                        isIdleAsleep = false
                        isDragging = true
                        if (sizePx > 0f) {
                            lookTarget = Offset(
                                x = ((startOffset.x / sizePx) - 0.5f) * 2f,
                                y = ((startOffset.y / sizePx) - 0.5f) * 2f
                            ).let { Offset(it.x.coerceIn(-1f, 1f), it.y.coerceIn(-1f, 1f)) }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        lastTouchMs = System.currentTimeMillis()
                        val next = dragTarget + dragAmount
                        dragTarget = Offset(
                            x = next.x.coerceIn(-maxDragPx, maxDragPx),
                            y = next.y.coerceIn(-maxDragPx, maxDragPx)
                        )
                        if (sizePx > 0f) {
                            lookTarget = Offset(
                                x = ((change.position.x / sizePx) - 0.5f) * 2f,
                                y = ((change.position.y / sizePx) - 0.5f) * 2f
                            ).let { Offset(it.x.coerceIn(-1f, 1f), it.y.coerceIn(-1f, 1f)) }
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        dragTarget = Offset.Zero
                        lookTarget = Offset.Zero
                    },
                    onDragCancel = {
                        isDragging = false
                        dragTarget = Offset.Zero
                        lookTarget = Offset.Zero
                    }
                )
            }
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        AnimatedVisibility(
            visible = speechLineIndex != null,
            enter = fadeIn(tween(150)) + scaleIn(tween(180)),
            exit = fadeOut(tween(200)) + scaleOut(tween(160))
        ) {
            val line = speechLineIndex?.let { cooLines.getOrNull(it) }.orEmpty()
            if (line.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, WarmBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EspressoInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = gestureMod
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val s = minOf(this.size.width, this.size.height) / 100f
                if (s <= 0f) return@Canvas
                val rad = (lifePhase * 2f * PI).toFloat()
                val breath = if (animateNow) sin(rad) else 0f
                val bounceAmp = when (effectiveMood) {
                    DakbhaiMood.EXCITED, DakbhaiMood.PARTY -> 4.2f
                    DakbhaiMood.SLEEPY -> 1.2f
                    DakbhaiMood.WORRIED -> 1.0f
                    DakbhaiMood.HAPPY -> 2.4f
                }
                val hopY = -hopAnim.value * 10f * s
                val idleFloatY = if (animateNow) sin(rad * 2f) * bounceAmp * s else 0f
                val totalJumpOffset = hopY + idleFloatY + animatedDrag.y * 0.45f

                // Ground contact shadow scaling with hop height
                val heightFactor = ((-totalJumpOffset / (18f * s)).coerceIn(0f, 0.45f))
                val shadowScale = (1f - heightFactor).coerceIn(0.55f, 1.05f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3D2B2118), Color.Transparent),
                        center = Offset(50f * s + animatedDrag.x * 0.3f, 92f * s),
                        radius = 29f * s * shadowScale
                    ),
                    topLeft = Offset(
                        50f * s + animatedDrag.x * 0.3f - 28f * s * shadowScale,
                        87.5f * s
                    ),
                    size = Size(56f * s * shadowScale, 9f * s * shadowScale)
                )

                // Squash & stretch when hopping or breathing
                val squashX = 1f + breath * 0.015f - hopAnim.value * 0.06f
                val squashY = 1f - breath * 0.015f + hopAnim.value * 0.08f
                val wingAngle = when {
                    hopAnim.value > 0.05f -> sin(hopAnim.value * PI.toFloat() * 3f) * 24f
                    !animateNow -> 0f
                    effectiveMood == DakbhaiMood.EXCITED || effectiveMood == DakbhaiMood.PARTY ->
                        sin(rad * 4f) * 18f
                    else -> sin(rad * 2f) * 6f
                }
                val headTilt = if (animateNow) sin(rad) * 3.2f else 0f

                withTransform({
                    translate(left = animatedDrag.x * 0.45f, top = totalJumpOffset)
                    if (spinAnim.value != 0f) {
                        rotate(degrees = spinAnim.value, pivot = Offset(50f * s, 54f * s))
                    }
                    scale(scaleX = squashX, scaleY = squashY, pivot = Offset(50f * s, 86f * s))
                }) {
                    drawDakbhai3D(
                        s = s,
                        cache = drawCache,
                        mood = effectiveMood,
                        wingAngle = wingAngle,
                        headTilt = headTilt,
                        breath = breath,
                        sleepyZPhase = sleepyZPhase,
                        parallax = combinedParallax,
                        isBlinking = isBlinking,
                        isTalking = speechLineIndex != null,
                        isPetted = isPetted,
                        heartProgress = heartProgress.value,
                        holdingParcel = holdingParcel,
                        showPlaneProp = showPlaneProp || reaction == DakbhaiReaction.FLYING,
                        reaction = reaction
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDakbhai3D(
    s: Float,
    cache: DakbhaiDrawCache,
    mood: DakbhaiMood,
    wingAngle: Float,
    headTilt: Float,
    breath: Float,
    sleepyZPhase: Float,
    parallax: Offset,
    isBlinking: Boolean,
    isTalking: Boolean,
    isPetted: Boolean,
    heartProgress: Float,
    holdingParcel: Boolean,
    showPlaneProp: Boolean,
    reaction: DakbhaiReaction?
) {
    val inkDark = Color(0xFF261D15)
    val px = parallax.x * 3.8f * s
    val py = parallax.y * 2.6f * s

    // Optional miniature paper/cargo plane gliding behind when in transit
    if (showPlaneProp) {
        withTransform({
            translate(left = 8f * s + px * 0.25f, top = 10f * s + py * 0.25f)
            rotate(degrees = -12f, pivot = Offset(12f * s, 12f * s))
        }) {
            cache.planePath.apply {
                reset()
                moveTo(22f * s, 11f * s)
                lineTo(2f * s, 4f * s)
                lineTo(7f * s, 12f * s)
                lineTo(2f * s, 19f * s)
                close()
            }
            drawPath(
                path = cache.planePath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFF7A66), Color(0xFFD63B25)),
                    start = Offset(2f * s, 4f * s),
                    end = Offset(22f * s, 19f * s)
                )
            )
            drawLine(
                color = Color(0xFFFFD54F),
                start = Offset(6f * s, 11.5f * s),
                end = Offset(18f * s, 11.5f * s),
                strokeWidth = 1.6f * s,
                cap = StrokeCap.Round
            )
        }
    }

    // 1. Tail feathers behind body (depth 0.25x)
    withTransform({
        translate(left = -px * 0.25f, top = py * 0.25f)
    }) {
        cache.tailPath.apply {
            reset()
            moveTo(24f * s, 72f * s)
            cubicTo(14f * s, 74f * s, 11f * s, 82f * s, 19f * s, 84f * s)
            lineTo(31f * s, 79f * s)
            close()
        }
        drawPath(
            path = cache.tailPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF3E6F9E), Color(0xFF284D73)),
                start = Offset(14f * s, 72f * s),
                end = Offset(28f * s, 84f * s)
            )
        )
    }

    // 2. 3D orange webbed feet (depth 0.5x)
    withTransform({
        translate(left = px * 0.5f, top = py * 0.35f)
    }) {
        if (reaction == DakbhaiReaction.RUNNING_BAG) {
            drawFoot3D(cx = 36f * s, y = 84f * s + wingAngle * 0.12f * s, s = s)
            drawFoot3D(cx = 64f * s, y = 86.5f * s - wingAngle * 0.12f * s, s = s)
        } else {
            drawFoot3D(cx = 40f * s, y = 85.8f * s, s = s)
            drawFoot3D(cx = 60f * s, y = 85.8f * s, s = s)
        }
    }

    // 3. Feathered wings with layered primaries + rim lights (depth 0.75x)
    withTransform({
        translate(left = px * 0.75f, top = py * 0.6f)
    }) {
        rotate(degrees = wingAngle, pivot = Offset(27f * s, 56f * s)) {
            drawLayeredWing(isLeft = true, s = s)
        }
        val rightWingAngle = when (reaction) {
            DakbhaiReaction.THUMBS_UP -> -42f
            DakbhaiReaction.CURIOUS_STAMP -> -28f
            else -> -wingAngle
        }
        rotate(degrees = rightWingAngle, pivot = Offset(73f * s, 56f * s)) {
            drawLayeredWing(isLeft = false, s = s)
        }
    }

    // 4. Plump 3D body + ambient occlusion + cream belly + rim highlight (depth 0.75x -> 0.9x)
    withTransform({
        translate(left = px * 0.75f, top = py * 0.65f)
        scale(scaleX = 1f + breath * 0.018f, scaleY = 1f, pivot = Offset(50f * s, 66f * s))
    }) {
        // Volumetric body sphere with top-left light source
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFA2D2FF), Color(0xFF639AD1), Color(0xFF34628F)),
                center = Offset(40f * s, 52f * s),
                radius = 38f * s
            ),
            topLeft = Offset(23f * s, 44f * s),
            size = Size(54f * s, 43f * s)
        )
        // Top-left rim highlight on body
        drawArc(
            color = Color(0x66FFFFFF),
            startAngle = 165f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = Offset(24.5f * s, 45.5f * s),
            size = Size(50f * s, 39f * s),
            style = Stroke(width = 1.6f * s, cap = StrokeCap.Round)
        )
        // Belly patch slightly closer in depth
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFF5E4), Color(0xFFEBD7B5)),
                center = Offset(45f * s + px * 0.15f, 58f * s),
                radius = 25f * s
            ),
            topLeft = Offset(32f * s + px * 0.15f, 52f * s),
            size = Size(36f * s, 31f * s)
        )
    }

    // 5. Diagonal strap + ambient occlusion + stitched red mailbag with golden stamp (depth 0.9x)
    withTransform({
        translate(left = px * 0.9f, top = py * 0.8f)
    }) {
        // Strap shadow
        drawLine(
            color = Color(0x28261D15),
            start = Offset(33f * s, 50.5f * s),
            end = Offset(67f * s, 73.5f * s),
            strokeWidth = 5.2f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFC43421),
            start = Offset(33f * s, 49f * s),
            end = Offset(67f * s, 72f * s),
            strokeWidth = 4.6f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFF7A66),
            start = Offset(34f * s, 48.1f * s),
            end = Offset(66f * s, 70.4f * s),
            strokeWidth = 1.3f * s,
            cap = StrokeCap.Round
        )

        if (!holdingParcel) {
            // Peeking airmail letter
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(58f * s, 60.5f * s),
                size = Size(14f * s, 10f * s),
                cornerRadius = CornerRadius(2f * s, 2f * s)
            )
            drawLine(Color(0xFFE64A33), Offset(59f * s, 61.5f * s), Offset(65f * s, 65.5f * s), 1.2f * s)
            drawLine(Color(0xFFE64A33), Offset(71f * s, 61.5f * s), Offset(65f * s, 65.5f * s), 1.2f * s)

            // Bag AO shadow
            drawRoundRect(
                color = Color(0x2D261D15),
                topLeft = Offset(57f * s, 66.5f * s),
                size = Size(19f * s, 15f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s)
            )
            // Bag body
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFEF5942), Color(0xFFC2301C))),
                topLeft = Offset(56f * s, 65f * s),
                size = Size(19f * s, 15f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s)
            )
            // Stitched top flap
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFF725C), Color(0xFFE0422B))),
                topLeft = Offset(55f * s, 65f * s),
                size = Size(21f * s, 7.2f * s),
                cornerRadius = CornerRadius(3.5f * s, 3.5f * s)
            )
            drawRoundRect(
                color = Color(0x77FFF4D2),
                topLeft = Offset(56.5f * s, 66f * s),
                size = Size(18f * s, 5.2f * s),
                cornerRadius = CornerRadius(2.6f * s, 2.6f * s),
                style = Stroke(width = 0.9f * s, pathEffect = cache.dashEffect)
            )
            // Small golden stamp badge on bag corner
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF4B8), Color(0xFFFFB800)),
                    center = Offset(65f * s, 71.5f * s),
                    radius = 3.2f * s
                ),
                topLeft = Offset(63.2f * s, 70f * s),
                size = Size(4.6f * s, 4f * s),
                cornerRadius = CornerRadius(1f * s, 1f * s)
            )
        }
    }

    // 6. Head + ambient occlusion + glossy moving eyes + 2-part beak + stitched postman cap (depth 1.2x..1.55x)
    withTransform({
        translate(left = px * 1.15f, top = py * 1.0f)
        rotate(degrees = headTilt, pivot = Offset(50f * s, 48f * s))
    }) {
        // Neck ambient occlusion
        drawOval(
            color = Color(0x2E1D3A5C),
            topLeft = Offset(33.5f * s, 48f * s),
            size = Size(33f * s, 8.5f * s)
        )
        // Spherical 3D head
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFABD6FF), Color(0xFF6DA6DF), Color(0xFF3E71A5)),
                center = Offset(42f * s, 27f * s),
                radius = 27f * s
            ),
            radius = 20.5f * s,
            center = Offset(50f * s, 35.5f * s)
        )
        // Head top-left specular rim highlight
        drawArc(
            color = Color(0x70FFFFFF),
            startAngle = 195f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(31f * s, 16.5f * s),
            size = Size(38f * s, 38f * s),
            style = Stroke(width = 1.6f * s, cap = StrokeCap.Round)
        )
        // Lower face cream glow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xCCFFF8EE), Color(0x00FFF8EE)),
                center = Offset(50f * s, 42f * s),
                radius = 15f * s
            ),
            topLeft = Offset(36f * s, 34f * s),
            size = Size(28f * s, 18f * s)
        )

        // Rosy cheeks (extra bright when petted)
        val cheekAlpha = if (isPetted) 0xDDFF6E6A.toInt() else 0xBBFF7D78.toInt()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(cheekAlpha), Color(0x00FF7D78)),
                center = Offset(36.5f * s, 39.5f * s),
                radius = 5.2f * s
            ),
            radius = 4.8f * s,
            center = Offset(36.5f * s, 39.5f * s)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(cheekAlpha), Color(0x00FF7D78)),
                center = Offset(63.5f * s, 39.5f * s),
                radius = 5.2f * s
            ),
            radius = 4.8f * s,
            center = Offset(63.5f * s, 39.5f * s)
        )

        // Eyes & brows (depth 1.45x relative to head)
        val eyeParallaxX = parallax.x * 1.4f * s
        val eyeParallaxY = parallax.y * 1.0f * s
        when {
            mood == DakbhaiMood.SLEEPY -> {
                drawArc(
                    color = inkDark,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(37.5f * s + eyeParallaxX * 0.3f, 31.5f * s),
                    size = Size(8f * s, 5f * s),
                    style = Stroke(width = 2.2f * s, cap = StrokeCap.Round)
                )
                drawArc(
                    color = inkDark,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(54.5f * s + eyeParallaxX * 0.3f, 31.5f * s),
                    size = Size(8f * s, 5f * s),
                    style = Stroke(width = 2.2f * s, cap = StrokeCap.Round)
                )
                val zAlpha = (1f - sleepyZPhase).coerceIn(0.15f, 1f)
                val zY = sleepyZPhase * 11f * s
                cache.zPath.apply {
                    reset()
                    moveTo(73f * s, 18f * s - zY)
                    lineTo(80f * s, 18f * s - zY)
                    lineTo(73f * s, 24.5f * s - zY)
                    lineTo(80f * s, 24.5f * s - zY)
                }
                drawPath(
                    path = cache.zPath,
                    color = Color(0xFF22579A).copy(alpha = zAlpha),
                    style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            mood == DakbhaiMood.PARTY || isPetted -> {
                drawArc(
                    color = inkDark,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(37.5f * s, 31f * s),
                    size = Size(8f * s, 5.5f * s),
                    style = Stroke(width = 2.4f * s, cap = StrokeCap.Round)
                )
                drawArc(
                    color = inkDark,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(54.5f * s, 31f * s),
                    size = Size(8f * s, 5.5f * s),
                    style = Stroke(width = 2.4f * s, cap = StrokeCap.Round)
                )
                if (!isPetted) {
                    drawCircle(Color(0xFFFFB800), 2f * s, Offset(21f * s, 20f * s))
                    drawCircle(Color(0xFF2EAD7B), 2.2f * s, Offset(79f * s, 18f * s))
                    drawCircle(Color(0xFFE64A33), 1.9f * s, Offset(82f * s, 32f * s))
                }
            }

            isBlinking -> {
                drawLine(inkDark, Offset(37.5f * s, 33.5f * s), Offset(45.5f * s, 33.5f * s), 2.2f * s, StrokeCap.Round)
                drawLine(inkDark, Offset(54.5f * s, 33.5f * s), Offset(62.5f * s, 33.5f * s), 2.2f * s, StrokeCap.Round)
            }

            else -> {
                val eyeRadius = if (mood == DakbhaiMood.EXCITED) 3.9f * s else 3.4f * s
                drawGlossyTrackingEye(
                    cx = 41.5f * s,
                    cy = 33.5f * s,
                    r = eyeRadius,
                    pupilOffsetX = eyeParallaxX,
                    pupilOffsetY = eyeParallaxY,
                    s = s,
                    inkDark = inkDark
                )
                drawGlossyTrackingEye(
                    cx = 58.5f * s,
                    cy = 33.5f * s,
                    r = eyeRadius,
                    pupilOffsetX = eyeParallaxX,
                    pupilOffsetY = eyeParallaxY,
                    s = s,
                    inkDark = inkDark
                )

                if (mood == DakbhaiMood.WORRIED) {
                    drawLine(inkDark, Offset(36.5f * s, 29f * s), Offset(44f * s, 27.5f * s), 1.9f * s, StrokeCap.Round)
                    drawLine(inkDark, Offset(63.5f * s, 29f * s), Offset(56f * s, 27.5f * s), 1.9f * s, StrokeCap.Round)
                    cache.dropPath.apply {
                        reset()
                        moveTo(68f * s, 27f * s)
                        lineTo(66f * s, 31.5f * s)
                        cubicTo(66f * s, 33.8f * s, 70f * s, 33.8f * s, 70f * s, 31.5f * s)
                        close()
                    }
                    drawPath(cache.dropPath, color = Color(0xFF4FC3F7))
                } else if (reaction == DakbhaiReaction.CURIOUS_STAMP) {
                    drawArc(
                        color = inkDark,
                        startAngle = 195f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(54f * s, 25f * s),
                        size = Size(9f * s, 4f * s),
                        style = Stroke(width = 1.8f * s, cap = StrokeCap.Round)
                    )
                } else if (mood == DakbhaiMood.EXCITED) {
                    drawLine(Color(0xFFFFB800), Offset(22f * s, 22f * s), Offset(27f * s, 25f * s), 2f * s, StrokeCap.Round)
                    drawLine(Color(0xFFE64A33), Offset(78f * s, 22f * s), Offset(73f * s, 25f * s), 2f * s, StrokeCap.Round)
                }
            }
        }

        // Two-part 3D beak (upper beak + opening lower beak when talking/excited)
        val beakOpen = if (isTalking || mood == DakbhaiMood.EXCITED) 1.5f * s else 0f
        withTransform({
            translate(left = eyeParallaxX * 0.65f, top = eyeParallaxY * 0.4f)
        }) {
            // Lower mandible
            cache.lowerBeakPath.apply {
                reset()
                moveTo(46f * s, 39.2f * s)
                lineTo(50f * s, 45.6f * s + beakOpen)
                lineTo(54f * s, 39.2f * s)
                close()
            }
            drawPath(cache.lowerBeakPath, color = Color(0xFFD66A00))

            if (beakOpen > 0f) {
                drawOval(
                    color = Color(0xFF7A2218),
                    topLeft = Offset(47.2f * s, 39.2f * s),
                    size = Size(5.6f * s, 2.8f * s)
                )
            }

            // Upper curved beak with top-left highlight
            cache.upperBeakPath.apply {
                reset()
                moveTo(44.8f * s, 38.2f * s)
                quadraticTo(50f * s, 34.4f * s, 55.2f * s, 38.2f * s)
                lineTo(50f * s, 42.8f * s)
                close()
            }
            drawPath(
                path = cache.upperBeakPath,
                brush = Brush.verticalGradient(listOf(Color(0xFFFFC752), Color(0xFFFF8C00)))
            )
            drawCircle(
                color = Color(0xAAFFFFFF),
                radius = 1.15f * s,
                center = Offset(49f * s, 37.6f * s)
            )
        }

        // Postman cap with stitched brim & AO (depth 1.55x)
        val capTilt = when {
            mood == DakbhaiMood.WORRIED -> -8f
            reaction == DakbhaiReaction.CURIOUS_STAMP -> 6f
            else -> 0f
        }
        withTransform({
            translate(left = px * 0.4f, top = py * 0.35f)
            rotate(degrees = capTilt, pivot = Offset(50f * s, 20f * s))
        }) {
            // Cap brim ambient occlusion on forehead
            drawOval(
                color = Color(0x2E102A52),
                topLeft = Offset(33f * s, 22.5f * s),
                size = Size(34f * s, 5.2f * s)
            )
            cache.crownPath.apply {
                reset()
                moveTo(31f * s, 23f * s)
                cubicTo(31f * s, 10f * s, 42f * s, 8f * s, 50f * s, 8f * s)
                cubicTo(58f * s, 8f * s, 69f * s, 10f * s, 69f * s, 23f * s)
                close()
            }
            drawPath(
                path = cache.crownPath,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF448AFF), Color(0xFF22579A), Color(0xFF133363)),
                    center = Offset(43f * s, 12f * s),
                    radius = 24f * s
                )
            )
            // Stitched brim
            drawOval(
                brush = Brush.verticalGradient(listOf(Color(0xFF2D64B0), Color(0xFF102A52))),
                topLeft = Offset(32f * s, 19.5f * s),
                size = Size(36f * s, 6.4f * s)
            )
            drawArc(
                color = Color(0x99FFF4B8),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(33.5f * s, 20.5f * s),
                size = Size(33f * s, 4.4f * s),
                style = Stroke(width = 0.85f * s, pathEffect = cache.dashEffect)
            )
            drawArc(
                color = Color(0x66FFFFFF),
                startAngle = 195f,
                sweepAngle = 145f,
                useCenter = false,
                topLeft = Offset(34f * s, 20f * s),
                size = Size(32f * s, 4f * s),
                style = Stroke(width = 1.2f * s, cap = StrokeCap.Round)
            )
            // Golden crest badge
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF4B8), Color(0xFFFFB800), Color(0xFFD98200)),
                    center = Offset(49f * s, 14f * s),
                    radius = 4f * s
                ),
                radius = 3.4f * s,
                center = Offset(50f * s, 14.8f * s)
            )
        }

        if (mood == DakbhaiMood.PARTY && !isPetted) {
            cache.crownPath.apply {
                reset()
                moveTo(43f * s, 10f * s)
                lineTo(50f * s, 0f * s)
                lineTo(57f * s, 10f * s)
                close()
            }
            drawPath(
                path = cache.crownPath,
                brush = Brush.linearGradient(listOf(Color(0xFFFFD54F), Color(0xFFE64A33)))
            )
            drawCircle(color = Color(0xFF2EAD7B), radius = 2.4f * s, center = Offset(50f * s, 1f * s))
        }
    }

    // 7. Floating hearts when petted via long press!
    if (isPetted && heartProgress > 0f) {
        val alpha = (1f - heartProgress).coerceIn(0f, 1f)
        val rise = heartProgress * 20f * s
        drawMiniHeart(cx = 26f * s, cy = 22f * s - rise, size = 5f * s, color = Color(0xFFE64A33).copy(alpha = alpha), cache = cache)
        drawMiniHeart(cx = 74f * s, cy = 18f * s - rise * 1.2f, size = 6f * s, color = Color(0xFFFF6D8A).copy(alpha = alpha), cache = cache)
    }

    // 8. Data reaction props
    when (reaction) {
        DakbhaiReaction.CURIOUS_STAMP -> {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFC98A4B), Color(0xFF8C5322))),
                topLeft = Offset(79f * s, 38f * s),
                size = Size(5f * s, 11f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
            )
            drawCircle(color = Color(0xFFB57238), radius = 3.5f * s, center = Offset(81.5f * s, 37f * s))
            drawRoundRect(
                color = Color(0xFFE64A33),
                topLeft = Offset(75f * s, 48f * s),
                size = Size(13f * s, 4.5f * s),
                cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
            )
        }

        DakbhaiReaction.THUMBS_UP -> {
            drawCircle(color = Color(0xFF2EAD7B), radius = 7.5f * s, center = Offset(84f * s, 42f * s))
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(81f * s, 41f * s),
                size = Size(6f * s, 5f * s),
                cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(83f * s, 37f * s),
                size = Size(2.6f * s, 5f * s),
                cornerRadius = CornerRadius(1.3f * s, 1.3f * s)
            )
        }

        DakbhaiReaction.RUNNING_BAG -> {
            drawLine(Color(0xFFFFB800), Offset(6f * s, 60f * s), Offset(15f * s, 60f * s), 2f * s, StrokeCap.Round)
            drawLine(Color(0xFFE64A33), Offset(4f * s, 68f * s), Offset(14f * s, 68f * s), 2f * s, StrokeCap.Round)
        }

        else -> Unit
    }

    // 9. Optional 3D wrapped parcel held in front by both wings
    if (holdingParcel) {
        withTransform({
            translate(left = px * 0.95f, top = py * 0.85f)
        }) {
            draw3DParcelBox(left = 34f * s, top = 56f * s, width = 32f * s, height = 22f * s, s = s)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF83B9ED), Color(0xFF4A7EB5)),
                    center = Offset(34f * s, 66f * s),
                    radius = 7f * s
                ),
                topLeft = Offset(29f * s, 62f * s),
                size = Size(9.5f * s, 8.5f * s)
            )
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF83B9ED), Color(0xFF4A7EB5)),
                    center = Offset(66f * s, 66f * s),
                    radius = 7f * s
                ),
                topLeft = Offset(61.5f * s, 62f * s),
                size = Size(9.5f * s, 8.5f * s)
            )
        }
    }
}

private fun DrawScope.drawLayeredWing(isLeft: Boolean, s: Float) {
    val baseLeft = if (isLeft) 12f * s else 69f * s
    val center = if (isLeft) Offset(19f * s, 56f * s) else Offset(77f * s, 56f * s)

    // Primary outer wing silhouette
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF86BDF2), Color(0xFF4A7EB5), Color(0xFF2D5682)),
            center = center,
            radius = 19f * s
        ),
        topLeft = Offset(baseLeft, 49f * s),
        size = Size(19f * s, 26f * s)
    )
    // Secondary upper feather layer
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF9CD0FF), Color(0xFF568BC2)),
            start = Offset(baseLeft, 49f * s),
            end = Offset(baseLeft + 16f * s, 65f * s)
        ),
        topLeft = Offset(baseLeft + 2f * s, 50f * s),
        size = Size(14f * s, 16f * s)
    )
    // Rim highlight arc
    drawArc(
        color = Color(0x66FFFFFF),
        startAngle = if (isLeft) 125f else -50f,
        sweepAngle = 95f,
        useCenter = false,
        topLeft = Offset(baseLeft + 2f * s, 51f * s),
        size = Size(14f * s, 21f * s),
        style = Stroke(width = 1.5f * s, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawGlossyTrackingEye(
    cx: Float,
    cy: Float,
    r: Float,
    pupilOffsetX: Float,
    pupilOffsetY: Float,
    s: Float,
    inkDark: Color
) {
    drawCircle(color = Color(0xFFFDFDFD), radius = r + 1.2f * s, center = Offset(cx, cy))
    val px = (cx + pupilOffsetX).coerceIn(cx - 1.1f * s, cx + 1.1f * s)
    val py = (cy + pupilOffsetY).coerceIn(cy - 1.0f * s, cy + 1.0f * s)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF473729), inkDark),
            center = Offset(px - 0.5f * s, py - 0.5f * s),
            radius = r
        ),
        radius = r * 0.94f,
        center = Offset(px, py)
    )
    drawCircle(color = Color.White, radius = r * 0.40f, center = Offset(px - r * 0.26f, py - r * 0.30f))
    drawCircle(color = Color(0xCCFFFFFF), radius = r * 0.17f, center = Offset(px + r * 0.28f, py + r * 0.26f))
}

private fun DrawScope.drawFoot3D(cx: Float, y: Float, s: Float) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFB74D), Color(0xFFE67E00))),
        topLeft = Offset(cx - 1.5f * s, y - 4f * s),
        size = Size(3f * s, 5f * s),
        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
    )
    drawOval(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFC15E), Color(0xFFE67E00))),
        topLeft = Offset(cx - 5f * s, y),
        size = Size(10f * s, 4f * s)
    )
}

private fun DrawScope.drawMiniHeart(
    cx: Float,
    cy: Float,
    size: Float,
    color: Color,
    cache: DakbhaiDrawCache
) {
    cache.heartPath.apply {
        reset()
        moveTo(cx, cy + size * 0.6f)
        cubicTo(cx - size, cy - size * 0.1f, cx - size * 0.5f, cy - size * 0.9f, cx, cy - size * 0.25f)
        cubicTo(cx + size * 0.5f, cy - size * 0.9f, cx + size, cy - size * 0.1f, cx, cy + size * 0.6f)
        close()
    }
    drawPath(cache.heartPath, color = color)
}

private fun DrawScope.draw3DParcelBox(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    s: Float
) {
    drawRoundRect(
        color = Color(0x332B2118),
        topLeft = Offset(left + 1f * s, top + 2f * s),
        size = Size(width, height),
        cornerRadius = CornerRadius(4f * s, 4f * s)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFF3C68F), Color(0xFFD99B58))),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(4f * s, 4f * s)
    )
    drawRoundRect(
        color = Color(0xFFFFDDA9),
        topLeft = Offset(left + 1f * s, top + 1f * s),
        size = Size(width - 2f * s, height * 0.28f),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawRect(
        color = Color(0xFFE64A33),
        topLeft = Offset(left + width * 0.43f, top),
        size = Size(width * 0.14f, height)
    )
    drawRect(
        color = Color(0xFFFFD54F),
        topLeft = Offset(left, top + height * 0.44f),
        size = Size(width, height * 0.14f)
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(left + width * 0.12f, top + height * 0.62f),
        size = Size(width * 0.25f, height * 0.24f),
        cornerRadius = CornerRadius(1.2f * s, 1.2f * s)
    )
}
