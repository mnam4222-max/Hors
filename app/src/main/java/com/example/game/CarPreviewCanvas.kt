package com.example.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.game.GameRenderer.drawDetailedCarBody
import kotlin.math.sin

/**
 * Live top-down showroom canvas preview for cars inside the Garage screen.
 */
@Composable
fun CarPreviewCanvas(
    car: CarId,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "car_preview")
    val sway by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sway",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse",
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val carH = size.height * 0.68f
        val carW = carH * 0.52f

        // Showroom floor glow
        val glowAlpha = 0.28f + sin(pulse) * 0.08f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(car.glowColor.copy(alpha = glowAlpha), Color.Transparent),
                center = Offset(cx, cy),
                radius = carH * 0.72f,
            ),
            radius = carH * 0.72f,
            center = Offset(cx, cy),
        )

        // Concentric showroom ring
        drawCircle(
            color = car.glowColor.copy(alpha = 0.24f),
            radius = carH * 0.52f,
            center = Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f),
        )

        rotate(degrees = sway, pivot = Offset(cx, cy)) {
            drawDetailedCarBody(
                cx = cx,
                cy = cy,
                w = carW,
                h = carH,
                primary = car.primaryColor,
                secondary = car.secondaryColor,
                stripe = car.stripeColor,
                hasWing = car.hasRearWing,
                isPlayer = true,
                brakeGlow = true,
            )
        }
    }
}
