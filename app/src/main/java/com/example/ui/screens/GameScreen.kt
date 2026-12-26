package com.example.ui.screens

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.game.ControlMode
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameRenderer
import com.example.game.GameRenderer.render
import com.example.game.GameUiState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.MagnetPurple
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.ShieldGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GameScreen(
    engine: GameEngine,
    frameTick: Long,
    state: GameUiState,
    onStepFrame: (Float) -> Unit,
    onDragSteer: (Float) -> Unit,
    onSteerLeft: (Boolean) -> Unit,
    onSteerRight: (Boolean) -> Unit,
    onKeySteerLeft: (Boolean) -> Unit,
    onKeySteerRight: (Boolean) -> Unit,
    onActivateNitro: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
) {
    val context = LocalContext.current
    val arabicTypeface: Typeface? = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
    }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Back button pauses while racing or goes home if paused/game over
    BackHandler {
        when (state.hud.phase) {
            GamePhase.RUNNING -> onPause()
            GamePhase.PAUSED -> onResume()
            else -> onHome()
        }
    }

    // 60fps frame-synced game loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    onStepFrame(dt)
                }
                lastNanos = now
            }
        }
    }

    val hud = state.hud
    val dragEnabled = state.controlMode == ControlMode.DRAG || state.controlMode == ControlMode.BOTH
    val buttonsEnabled = state.controlMode == ControlMode.BUTTONS || state.controlMode == ControlMode.BOTH

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val isDown = keyEvent.type == KeyEventType.KeyDown
                val isUp = keyEvent.type == KeyEventType.KeyUp
                when (keyEvent.key) {
                    Key.DirectionLeft, Key.A -> {
                        if (isDown) onKeySteerLeft(true) else if (isUp) onKeySteerLeft(false)
                        true
                    }
                    Key.DirectionRight, Key.D -> {
                        if (isDown) onKeySteerRight(true) else if (isUp) onKeySteerRight(false)
                        true
                    }
                    Key.DirectionUp, Key.W, Key.Spacebar -> {
                        if (isDown && hud.phase == GamePhase.RUNNING) onActivateNitro()
                        true
                    }
                    Key.P, Key.Escape -> {
                        if (isDown) {
                            when (hud.phase) {
                                GamePhase.RUNNING -> onPause()
                                GamePhase.PAUSED -> onResume()
                                else -> {}
                            }
                        }
                        true
                    }
                    Key.Enter, Key.R -> {
                        if (isDown && hud.phase == GamePhase.GAME_OVER) {
                            onRestart()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        // Full-bleed interactive game canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Dedicated GPU compositing layer for smoother high-Hz redraws
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                }
                .pointerInput(dragEnabled, hud.phase) {
                    if (dragEnabled && hud.phase == GamePhase.RUNNING) {
                        var verticalAccum = 0f
                        detectDragGestures(
                            onDragStart = { verticalAccum = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val roadWidth = GameRenderer.computeRoadMetrics(size.width.toFloat()).roadWidth
                                if (roadWidth > 1f) {
                                    onDragSteer((dragAmount.x / roadWidth) * 1.15f)
                                }
                                verticalAccum += dragAmount.y
                                if (verticalAccum < -95f) {
                                    verticalAccum = 0f
                                    onActivateNitro()
                                }
                            },
                        )
                    }
                },
        ) {
            // Read frameTick so Compose redraws on every engine frame
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            render(engine, arabicTypeface, state.graphicsQuality)
        }

        // Top HUD overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Score & distance card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianBg.copy(alpha = 0.72f),
                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Text(
                            text = hud.score.toString(),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = TextPrimary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${hud.distanceMeters} م",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Rounded.MonetizationOn, null, tint = GoldCoin, modifier = Modifier.size(14.dp))
                                Text(
                                    text = hud.coinsThisRun.toString(),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = GoldCoin,
                                )
                            }
                        }
                    }
                }

                // Speedometer badge
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianBg.copy(alpha = 0.72f),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = if (hud.isNitroActive) NitroCyan else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = hud.speedKmh.toString(),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = if (hud.isNitroActive) NitroCyan else RacingOrange,
                        )
                        Text(
                            text = stringResource(R.string.speed_unit),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                }

                // Pause button
                Surface(
                    shape = CircleShape,
                    color = ObsidianBg.copy(alpha = 0.74f),
                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                ) {
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier.testTag("pause_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.pause),
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Active status badges (FPS, Shield, Magnet, Combo)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.showFps && hud.fps > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ObsidianBg.copy(alpha = 0.72f),
                        modifier = Modifier
                            .border(1.dp, NitroCyan.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .testTag("fps_badge"),
                    ) {
                        Text(
                            text = "${hud.fps} FPS",
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (hud.fps >= 85) ShieldGreen else NitroCyan,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
                if (hud.shieldActive) {
                    ActiveBadge("درع", Icons.Rounded.Shield, ShieldGreen)
                }
                if (hud.magnetTimer > 0f) {
                    ActiveBadge("مغناطيس ${hud.magnetTimer.toInt()}ث", Icons.Rounded.Star, MagnetPurple)
                }
                if (hud.comboCount >= 2) {
                    ActiveBadge("سلسلة ×${hud.comboCount}", Icons.Rounded.Bolt, GoldCoin)
                }
            }
        }

        // Bottom Controls & Nitro Bar
        if (hud.phase == GamePhase.RUNNING) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = if (buttonsEnabled) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.End
                    },
                ) {
                    if (buttonsEnabled) {
                        // Left/Right hold buttons (in RTL Row, first item is on the right edge)
                        SteeringPadButton(
                            isRight = true,
                            contentDescription = stringResource(R.string.steer_right),
                            onHoldChanged = onSteerRight,
                            modifier = Modifier.testTag("steer_right_button"),
                        )
                    }

                    // Nitro button with fuel meter
                    NitroBoostButton(
                        fuel = hud.nitroFuel,
                        active = hud.isNitroActive,
                        onClick = onActivateNitro,
                        modifier = Modifier.testTag("nitro_button"),
                    )

                    if (buttonsEnabled) {
                        SteeringPadButton(
                            isRight = false,
                            contentDescription = stringResource(R.string.steer_left),
                            onHoldChanged = onSteerLeft,
                            modifier = Modifier.testTag("steer_left_button"),
                        )
                    }
                }
            }
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.PAUSED,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = CharcoalSurface,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.pause),
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Button(
                            onClick = onResume,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("resume_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = TextPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.resume), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pause_restart_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = NitroCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.restart), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onHome,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pause_home_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Home, null, tint = TextSecondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.home), style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Game Over Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.GAME_OVER,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = CharcoalSurface,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            if (hud.isNewRecord) GoldCoin else DangerRed.copy(alpha = 0.6f),
                            RoundedCornerShape(28.dp),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (hud.isNewRecord) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GoldCoin.copy(alpha = 0.22f),
                                modifier = Modifier.border(1.dp, GoldCoin, RoundedCornerShape(50)),
                            ) {
                                Text(
                                    text = stringResource(R.string.new_record),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldCoin,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Text(
                            text = stringResource(R.string.game_over),
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        if (hud.crashReasonAr.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = hud.crashReasonAr,
                                style = MaterialTheme.typography.bodyLarge,
                                color = DangerRed,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hud.score.toString(),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp,
                            color = if (hud.isNewRecord) GoldCoin else RacingOrange,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SummaryStatBox(
                                label = stringResource(R.string.distance),
                                value = "${hud.distanceMeters}م",
                                color = NitroCyan,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatBox(
                                label = stringResource(R.string.collected_coins),
                                value = "+${hud.coinsThisRun}",
                                color = GoldCoin,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatBox(
                                label = stringResource(R.string.near_misses),
                                value = hud.nearMissCount.toString(),
                                color = ShieldGreen,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Button(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("replay_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = TextPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.restart),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onHome,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("gameover_home_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Home, null, tint = TextSecondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.home),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveBadge(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.22f),
        modifier = Modifier.border(1.dp, color, RoundedCornerShape(50)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

@Composable
private fun NitroBoostButton(
    fuel: Float,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = fuel >= 0.25f || active
    val borderColor = when {
        active -> NitroCyan
        ready -> NitroCyan.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Surface(
            onClick = onClick,
            enabled = ready && !active,
            shape = RoundedCornerShape(20.dp),
            color = if (active) NitroCyan.copy(alpha = 0.35f) else ObsidianBg.copy(alpha = 0.78f),
            modifier = Modifier
                .border(2.dp, borderColor, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = stringResource(R.string.nitro),
                        tint = if (ready) NitroCyan else TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.nitro),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (ready) TextPrimary else TextSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fuel.coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = if (active) listOf(Color.White, NitroCyan)
                                    else listOf(RacingOrange, NitroCyan),
                                )
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SteeringPadButton(
    isRight: Boolean,
    contentDescription: String,
    onHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.62f))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHoldChanged(true)
                        try {
                            awaitRelease()
                        } finally {
                            onHoldChanged(false)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isRight) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowLeft,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBg.copy(alpha = 0.7f))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontFamily = ChakraPetchFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
        )
    }
}
