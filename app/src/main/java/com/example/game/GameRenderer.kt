package com.example.game

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-DPI, low-allocation Canvas renderer engineered for crisp 90/120/144 FPS gameplay.
 *
 * Optimizations:
 * - Pre-allocated reusable Path & Paint objects to avoid per-frame GC pauses.
 * - Cached procedural asphalt micro-grain ImageBitmap for ultra-sharp road texture.
 * - Detailed multi-layer metallic car shading, LED DRL headlights, hood vents, and wheel rims.
 */
object GameRenderer {

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val strokeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeWidth = 9f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // Reusable path buffers to eliminate allocation jitter at 120Hz+
    private val reusablePath = Path()
    private val reusableFlamePath = Path()
    private val reusableBoltPath = Path()
    private val reusableShieldPath = Path()
    private val ringStroke = Stroke(width = 4f)
    private val thinStroke = Stroke(width = 3f)
    private val thickArcStroke = Stroke(width = 6f)

    // Pre-allocated color pairs for zero-alloc per-frame gradients
    private val headlightColors = listOf(Color(0xFFFFF8DC), Color.Transparent)
    private val taillightGlowColors = listOf(Color(0x73FF1E38), Color.Transparent)
    private val coinGlowColors = listOf(Color(0x6BFFD54F), Color.Transparent)
    private val shieldGradColors = listOf(Color(0x001DE9B6), Color(0x551DE9B6))
    private val windshieldColors = listOf(Color(0xFF09172B), Color(0xFF235B8C))
    private val flameColors = listOf(Color.White, Color(0xFF00E5FF), Color(0x00FF5A1F))

    // Cached high-frequency procedural asphalt grain tile (seamless vertically)
    private var asphaltGrainTile: ImageBitmap? = null

    private fun getAsphaltGrainTile(): ImageBitmap {
        asphaltGrainTile?.let { return it }
        val tileSize = 256
        val bmp = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
        val rng = Random(42069)
        val pixels = IntArray(tileSize * tileSize)
        for (i in pixels.indices) {
            val v = rng.nextInt(100)
            pixels[i] = when {
                v < 16 -> 0x16FFFFFF // crisp fine quartz speck
                v < 34 -> 0x1A000000 // micro pit
                v < 42 -> 0x0BFFFFFF // subtle aggregate sheen
                else -> 0x00000000
            }
        }
        bmp.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
        val img = bmp.asImageBitmap()
        asphaltGrainTile = img
        return img
    }

    data class RoadMetrics(
        val roadLeft: Float,
        val roadWidth: Float,
        val roadRight: Float,
        val curbWidth: Float,
    )

    fun computeRoadMetrics(canvasWidth: Float): RoadMetrics {
        val maxRoadWidth = min(canvasWidth * 0.78f, canvasWidth.coerceAtMost(980f) * 0.80f)
        val roadWidth = maxRoadWidth.coerceAtLeast(canvasWidth * 0.62f)
        val roadLeft = (canvasWidth - roadWidth) * 0.5f
        val curbWidth = (roadWidth * 0.036f).coerceIn(10f, 22f)
        return RoadMetrics(roadLeft, roadWidth, roadLeft + roadWidth, curbWidth)
    }

    fun DrawScope.render(
        engine: GameEngine,
        arabicTypeface: Typeface?,
        quality: GraphicsQuality = GraphicsQuality.ULTRA_HD,
    ) {
        val w = size.width
        val h = size.height
        val track = engine.selectedTrack
        val metrics = computeRoadMetrics(w)
        val isUltra = quality == GraphicsQuality.ULTRA_HD
        val isHighDetail = quality != GraphicsQuality.BALANCED

        val shakeMag = engine.screenShake * min(w, h)
        val shakeX = if (shakeMag > 0.5f) sin(engine.worldTime * 80f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.5f) cos(engine.worldTime * 95f) * shakeMag else 0f

        withTransform({ translate(shakeX, shakeY) }) {
            // 1. Shoulders & scenery ground
            drawShoulders(track, metrics, w, h, engine.roadScroll, engine.worldTime)

            // 2. Asphalt road bed + high-res procedural grain
            drawAsphaltRoad(track, metrics, h, engine.roadScroll, isUltra)

            // 3. Curbs with subtle edge ambient occlusion shadow
            drawCurbs(track, metrics, h, engine.roadScroll, isHighDetail)

            // 4. Tire skid marks
            val skidCount = engine.skidMarks.size
            for (i in 0 until skidCount) {
                val skid = engine.skidMarks[i]
                val sx = metrics.roadLeft + skid.x * metrics.roadWidth
                val sy = skid.y * h
                drawRoundRect(
                    color = Color.Black.copy(alpha = skid.alpha),
                    topLeft = Offset(sx - 5f, sy - 10f),
                    size = Size(10f, 24f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }

            // 4.5 Road obstacles (potholes, barriers, cones)
            val obsCount = engine.obstacles.size
            for (i in 0 until obsCount) {
                drawRoadObstacle(engine.obstacles[i], metrics, h, isHighDetail)
            }

            // 5. Pickups (coins, nitro, shield, magnet)
            val pickCount = engine.pickups.size
            for (i in 0 until pickCount) {
                drawPickup(engine.pickups[i], metrics, h, isHighDetail)
            }

            // 6. Traffic vehicles
            val trafficCount = engine.trafficCars.size
            for (i in 0 until trafficCount) {
                drawTrafficCar(engine.trafficCars[i], metrics, h, track.headlightIntensity, isHighDetail)
            }

            // 7. Player vehicle
            if (engine.phase != GamePhase.GAME_OVER) {
                drawPlayerCar(engine, metrics, h, track.headlightIntensity, isHighDetail)
            }

            // 8. Side scenery props (palms, street lamps, dunes/buildings)
            drawSceneryProps(engine.sceneryProps, track, metrics, h, isHighDetail)

            // 9. Particles & shockwave rings
            val partCount = engine.particles.size
            for (i in 0 until partCount) {
                val p = engine.particles[i]
                val px = metrics.roadLeft + p.x * metrics.roadWidth
                val py = p.y * h
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val radius = p.size * metrics.roadWidth
                if (p.isRing) {
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.85f),
                        radius = radius,
                        center = Offset(px, py),
                        style = Stroke(width = 6f * alpha + 2f),
                    )
                } else {
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = radius * (0.4f + alpha * 0.6f),
                        center = Offset(px, py),
                    )
                }
            }

            // 10. Speed lines during Nitro or high speed
            if (engine.phase == GamePhase.RUNNING && (engine.isNitroActive || engine.speedKmh > 250)) {
                val intensity = if (engine.isNitroActive) 0.55f else ((engine.speedKmh - 250) / 180f) * 0.28f
                val lineCount = if (isUltra) 14 else 10
                drawSpeedLines(w, h, engine.worldTime, intensity, engine.isNitroActive, lineCount)
            }

            // 11. Subtle ambient track lighting tint
            drawRect(color = track.ambientOverlay, size = Size(w, h))

            // 12. Floating Arabic callouts
            if (arabicTypeface != null) {
                textPaint.typeface = arabicTypeface
                strokeTextPaint.typeface = arabicTypeface
            }
            val calloutCount = engine.callouts.size
            for (i in 0 until calloutCount) {
                val c = engine.callouts[i]
                val cx = metrics.roadLeft + c.x * metrics.roadWidth
                val cy = c.y * h
                val alpha = (c.life / c.maxLife).coerceIn(0f, 1f)
                val scale = 1f + (1f - alpha) * 0.16f
                val tSize = (metrics.roadWidth * 0.088f * scale).coerceIn(30f, 54f)
                strokeTextPaint.textSize = tSize
                strokeTextPaint.color = Color.Black.copy(alpha = alpha * 0.8f).toArgb()
                drawContext.canvas.nativeCanvas.drawText(c.text, cx, cy, strokeTextPaint)

                textPaint.textSize = tSize
                textPaint.color = c.color.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(c.text, cx, cy, textPaint)
            }

            // 13. Impact / Nitro screen flash
            if (engine.flashAlpha > 0.01f) {
                drawRect(
                    color = engine.flashColor.copy(alpha = engine.flashAlpha),
                    size = Size(w, h),
                )
            }
        }
    }

    private fun DrawScope.drawShoulders(
        track: TrackId,
        m: RoadMetrics,
        w: Float,
        h: Float,
        scroll: Float,
        time: Float,
    ) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(track.shoulderLeftColor.copy(alpha = 0.88f), track.shoulderLeftColor),
                startX = 0f,
                endX = m.roadLeft,
            ),
            topLeft = Offset.Zero,
            size = Size(m.roadLeft, h),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(track.shoulderRightColor, track.shoulderRightColor.copy(alpha = 0.85f)),
                startX = m.roadRight,
                endX = w,
            ),
            topLeft = Offset(m.roadRight, 0f),
            size = Size(w - m.roadRight, h),
        )

        when (track) {
            TrackId.COASTAL -> {
                drawRect(
                    color = Color(0xFFE7CFA4),
                    topLeft = Offset(m.roadLeft - m.curbWidth * 2.2f, 0f),
                    size = Size(m.curbWidth * 2.2f, h),
                )
                val stripeSpacing = h * 0.14f
                val offset = (scroll * h * 0.85f) % stripeSpacing
                var y = -stripeSpacing + offset
                while (y < h + stripeSpacing) {
                    val waveX = sin(time * 2f + y * 0.01f) * 14f
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.2f),
                        topLeft = Offset(m.roadLeft * 0.25f + waveX, y),
                        size = Size(m.roadLeft * 0.5f, 8f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    y += stripeSpacing
                }
            }
            TrackId.NEON_CITY -> {
                val gridStep = h * 0.11f
                val offset = (scroll * h) % gridStep
                var y = -gridStep + offset
                while (y < h + gridStep) {
                    drawLine(
                        color = Color(0xFF00D4FF).copy(alpha = 0.2f),
                        start = Offset(0f, y),
                        end = Offset(m.roadLeft, y),
                        strokeWidth = 2f,
                    )
                    drawLine(
                        color = Color(0xFFFF2A85).copy(alpha = 0.18f),
                        start = Offset(m.roadRight, y),
                        end = Offset(w, y),
                        strokeWidth = 2f,
                    )
                    y += gridStep
                }
            }
            TrackId.DESERT -> {
                val rippleStep = h * 0.16f
                val offset = (scroll * h * 0.7f) % rippleStep
                var y = -rippleStep + offset
                while (y < h + rippleStep) {
                    drawLine(
                        color = Color(0xFFFFDFB0).copy(alpha = 0.15f),
                        start = Offset(0f, y),
                        end = Offset(m.roadLeft - m.curbWidth, y + 18f),
                        strokeWidth = 6f,
                    )
                    drawLine(
                        color = Color(0xFF6B3E16).copy(alpha = 0.12f),
                        start = Offset(m.roadRight + m.curbWidth, y + 12f),
                        end = Offset(w, y - 10f),
                        strokeWidth = 7f,
                    )
                    y += rippleStep
                }
            }
        }
    }

    private fun DrawScope.drawAsphaltRoad(
        track: TrackId,
        m: RoadMetrics,
        h: Float,
        scroll: Float,
        isUltra: Boolean,
    ) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    track.asphaltEdgeColor,
                    track.asphaltColor,
                    track.asphaltColor,
                    track.asphaltEdgeColor,
                ),
                startX = m.roadLeft,
                endX = m.roadRight,
            ),
            topLeft = Offset(m.roadLeft, 0f),
            size = Size(m.roadWidth, h),
        )

        // Crisp scrolling procedural asphalt micro-grain for elevated visual resolution
        if (isUltra) {
            val tile = getAsphaltGrainTile()
            val drawSize = m.roadWidth.toInt().coerceAtLeast(1)
            val scrollPx = ((scroll * h) % drawSize).toInt()
            var y = -drawSize + scrollPx
            while (y < h.toInt() + drawSize) {
                drawImage(
                    image = tile,
                    dstOffset = IntOffset(m.roadLeft.toInt(), y),
                    dstSize = IntSize(drawSize, drawSize),
                    alpha = 0.72f,
                    filterQuality = FilterQuality.Low,
                )
                y += drawSize
            }
        }

        // Subtle longitudinal tire wear bands in each lane
        val laneW = m.roadWidth / 4f
        for (lane in 0 until 4) {
            val lx = m.roadLeft + lane * laneW
            drawRect(
                color = Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(lx + laneW * 0.2f, 0f),
                size = Size(laneW * 0.15f, h),
            )
            drawRect(
                color = Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(lx + laneW * 0.65f, 0f),
                size = Size(laneW * 0.15f, h),
            )
        }

        // Crisp outer boundary lines
        val edgeInset = m.roadWidth * 0.015f
        drawLine(
            color = track.laneLineColor.copy(alpha = 0.80f),
            start = Offset(m.roadLeft + edgeInset, 0f),
            end = Offset(m.roadLeft + edgeInset, h),
            strokeWidth = 4.5f,
        )
        drawLine(
            color = track.laneLineColor.copy(alpha = 0.80f),
            start = Offset(m.roadRight - edgeInset, 0f),
            end = Offset(m.roadRight - edgeInset, h),
            strokeWidth = 4.5f,
        )

        // Dashed lane dividers scrolling smoothly
        val dashLen = h * 0.068f
        val gapLen = h * 0.056f
        val period = dashLen + gapLen
        val phase = (scroll * h) % period

        for (i in 1..3) {
            val x = m.roadLeft + i * laneW
            val isCenter = i == 2
            val strokeW = if (isCenter) 6f else 4f
            val color = if (isCenter) {
                track.laneLineColor.copy(alpha = 0.9f)
            } else {
                track.laneLineColor.copy(alpha = 0.56f)
            }
            var y = -period + phase
            while (y < h + period) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x - strokeW * 0.5f, y),
                    size = Size(strokeW, dashLen),
                    cornerRadius = CornerRadius(strokeW * 0.5f, strokeW * 0.5f),
                )
                y += period
            }
        }
    }

    private fun DrawScope.drawCurbs(
        track: TrackId,
        m: RoadMetrics,
        h: Float,
        scroll: Float,
        isHighDetail: Boolean,
    ) {
        val segH = h * 0.055f
        val period = segH * 2f
        val offset = (scroll * h) % period
        var y = -period + offset
        var index = 0
        while (y < h + period) {
            val color = if (index % 2 == 0) track.curbColorA else track.curbColorB
            drawRect(
                color = color,
                topLeft = Offset(m.roadLeft - m.curbWidth, y),
                size = Size(m.curbWidth, segH + 1f),
            )
            drawRect(
                color = color,
                topLeft = Offset(m.roadRight, y),
                size = Size(m.curbWidth, segH + 1f),
            )
            y += segH
            index++
        }

        // Subtle inner edge ambient occlusion shadow along curbs for depth
        if (isHighDetail) {
            drawRect(
                color = Color.Black.copy(alpha = 0.22f),
                topLeft = Offset(m.roadLeft, 0f),
                size = Size(6f, h),
            )
            drawRect(
                color = Color.Black.copy(alpha = 0.22f),
                topLeft = Offset(m.roadRight - 6f, 0f),
                size = Size(6f, h),
            )
        }
    }

    private fun DrawScope.drawSceneryProps(
        props: List<SceneryProp>,
        track: TrackId,
        m: RoadMetrics,
        h: Float,
        isHighDetail: Boolean,
    ) {
        val count = props.size
        for (i in 0 until count) {
            val prop = props[i]
            val baseX = if (prop.side < 0) {
                m.roadLeft - m.curbWidth - prop.offsetFrac * m.roadWidth
            } else {
                m.roadRight + m.curbWidth + prop.offsetFrac * m.roadWidth
            }
            val py = prop.y * h
            val r = (m.roadWidth * 0.06f * prop.scale).coerceIn(14f, 44f)

            when (prop.kind) {
                1 -> {
                    val lampColor = if (track == TrackId.NEON_CITY) Color(0xFF00E5FF) else Color(0xFFFFD180)
                    if (isHighDetail) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(lampColor.copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(baseX, py),
                                radius = r * 2.2f,
                            ),
                            radius = r * 2.2f,
                            center = Offset(baseX, py),
                        )
                    }
                    drawCircle(color = Color(0xFF333C4D), radius = r * 0.25f, center = Offset(baseX, py))
                    drawCircle(color = lampColor, radius = r * 0.14f, center = Offset(baseX, py))
                }
                0 -> {
                    if (track == TrackId.NEON_CITY) {
                        drawRoundRect(
                            color = Color(0xFF1A2238),
                            topLeft = Offset(baseX - r, py - r * 1.1f),
                            size = Size(r * 2f, r * 2.2f),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                        drawRoundRect(
                            color = if (prop.side < 0) Color(0xAA00D4FF) else Color(0xAAFF2A85),
                            topLeft = Offset(baseX - r, py - r * 1.1f),
                            size = Size(r * 2f, r * 2.2f),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = thinStroke,
                        )
                    } else {
                        drawCircle(
                            color = Color(0x2E000000),
                            radius = r * 0.95f,
                            center = Offset(baseX + 8f, py + 10f),
                        )
                        val frondColor = if (track == TrackId.DESERT) Color(0xFF3F7D3B) else Color(0xFF1FA672)
                        val frondHighlight = if (track == TrackId.DESERT) Color(0xFF5DA64F) else Color(0xFF42C78E)
                        for (j in 0 until 6) {
                            val ang = j * (PI.toFloat() / 3f)
                            val fx = baseX + cos(ang) * r * 0.9f
                            val fy = py + sin(ang) * r * 0.9f
                            drawLine(
                                color = if (j % 2 == 0) frondColor else frondHighlight,
                                start = Offset(baseX, py),
                                end = Offset(fx, fy),
                                strokeWidth = r * 0.42f,
                            )
                        }
                        drawCircle(color = Color(0xFF6B4226), radius = r * 0.2f, center = Offset(baseX, py))
                    }
                }
                else -> {
                    when (track) {
                        TrackId.DESERT -> {
                            drawCircle(Color(0xB39C5E2A), r * 0.75f, Offset(baseX, py))
                            drawCircle(Color(0x8CD99B58), r * 0.45f, Offset(baseX - r * 0.18f, py - r * 0.18f))
                        }
                        TrackId.NEON_CITY -> {
                            drawRoundRect(
                                color = Color(0xFF141A2C),
                                topLeft = Offset(baseX - r * 0.8f, py - r * 0.8f),
                                size = Size(r * 1.6f, r * 1.6f),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                        TrackId.COASTAL -> {
                            if (prop.side > 0) {
                                drawCircle(Color(0xFFFF6B4A), r * 0.75f, Offset(baseX, py))
                                drawArc(
                                    color = Color.White,
                                    startAngle = 0f,
                                    sweepAngle = 60f,
                                    useCenter = true,
                                    topLeft = Offset(baseX - r * 0.75f, py - r * 0.75f),
                                    size = Size(r * 1.5f, r * 1.5f),
                                )
                                drawArc(
                                    color = Color.White,
                                    startAngle = 180f,
                                    sweepAngle = 60f,
                                    useCenter = true,
                                    topLeft = Offset(baseX - r * 0.75f, py - r * 0.75f),
                                    size = Size(r * 1.5f, r * 1.5f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun DrawScope.drawPlayerCar(
        engine: GameEngine,
        m: RoadMetrics,
        h: Float,
        headlightAlpha: Float,
        isHighDetail: Boolean,
    ) {
        val cx = m.roadLeft + engine.playerX * m.roadWidth
        val cy = (GameEngine.PLAYER_Y + engine.suspensionBounceY) * h
        val carW = GameEngine.PLAYER_WIDTH * m.roadWidth
        val carH = GameEngine.PLAYER_HEIGHT * h
        val car = engine.selectedCar

        if (engine.magnetTimer > 0f) {
            val pulse = 1f + sin(engine.worldTime * 8f) * 0.12f
            drawCircle(
                color = Color(0x38C77DFF),
                radius = carW * 1.35f * pulse,
                center = Offset(cx, cy),
                style = ringStroke,
            )
        }

        if (isHighDetail && (engine.isNitroActive || car.hasUnderglow)) {
            val glowColor = if (engine.isNitroActive) Color(0xFF00E5FF) else car.glowColor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = if (engine.isNitroActive) 0.58f else 0.32f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = carW * 1.3f,
                ),
                radius = carW * 1.3f,
                center = Offset(cx, cy),
            )
        }

        rotate(degrees = engine.playerTiltDeg, pivot = Offset(cx, cy)) {
            drawHeadlightBeams(cx, cy - carH * 0.45f, carW, carH * 1.95f, headlightAlpha + if (engine.isNitroActive) 0.18f else 0f)

            if (engine.isNitroActive) {
                val flicker = 0.85f + sin(engine.worldTime * 60f) * 0.25f
                drawNitroFlame(cx - carW * 0.22f, cy + carH * 0.48f, carW, carH, flicker)
                drawNitroFlame(cx + carW * 0.22f, cy + carH * 0.48f, carW, carH, flicker)
            }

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
                brakeGlow = false,
                wheelTurnDeg = engine.wheelTurnDeg,
                shadowOffsetX = engine.bodyShadowShiftX,
                highDetail = isHighDetail,
            )
        }

        if (engine.shieldActive) {
            val pulse = 1f + sin(engine.worldTime * 6f) * 0.06f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = shieldGradColors,
                    center = Offset(cx, cy),
                    radius = carH * 0.68f * pulse,
                ),
                radius = carH * 0.68f * pulse,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color(0xFF1DE9B6),
                radius = carH * 0.68f * pulse,
                center = Offset(cx, cy),
                style = ringStroke,
            )
        }
    }

    private fun DrawScope.drawNitroFlame(fx: Float, fy: Float, carW: Float, carH: Float, flicker: Float) {
        reusableFlamePath.reset()
        reusableFlamePath.moveTo(fx - carW * 0.10f, fy)
        reusableFlamePath.lineTo(fx + carW * 0.10f, fy)
        reusableFlamePath.lineTo(fx, fy + carH * 0.64f * flicker)
        reusableFlamePath.close()
        drawPath(
            path = reusableFlamePath,
            brush = Brush.verticalGradient(
                colors = flameColors,
                startY = fy,
                endY = fy + carH * 0.64f * flicker,
            ),
        )
    }

    private fun DrawScope.drawTrafficCar(
        car: TrafficCar,
        m: RoadMetrics,
        h: Float,
        headlightAlpha: Float,
        isHighDetail: Boolean,
    ) {
        val cx = m.roadLeft + car.x * m.roadWidth
        val cy = car.y * h
        val carW = car.type.widthFrac * m.roadWidth
        val carH = car.type.heightFrac * h

        rotate(degrees = car.rotDeg, pivot = Offset(cx, cy)) {
            if (headlightAlpha > 0.25f && !car.hitByNitro) {
                drawHeadlightBeams(cx, cy - carH * 0.45f, carW * 0.85f, carH * 0.9f, headlightAlpha * 0.38f)
            }

            if (car.type == TrafficType.TRUCK) {
                drawTruckBody(cx, cy, carW, carH, car.bodyColor, car.roofColor)
            } else {
                drawDetailedCarBody(
                    cx = cx,
                    cy = cy,
                    w = carW,
                    h = carH,
                    primary = car.bodyColor,
                    secondary = car.roofColor,
                    stripe = if (car.type == TrafficType.SPORT) Color(0xC0FFFFFF) else null,
                    hasWing = car.type == TrafficType.SPORT,
                    isPlayer = false,
                    brakeGlow = car.y in 0.1f..0.75f,
                    highDetail = isHighDetail,
                )

                if (car.type == TrafficType.TAXI) {
                    drawRoundRect(
                        color = Color(0xFF111111),
                        topLeft = Offset(cx - carW * 0.18f, cy - carH * 0.04f),
                        size = Size(carW * 0.36f, carH * 0.10f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                    drawRoundRect(
                        color = Color(0xFFFFF176),
                        topLeft = Offset(cx - carW * 0.14f, cy - carH * 0.025f),
                        size = Size(carW * 0.28f, carH * 0.07f),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }

                if (car.type == TrafficType.POLICE) {
                    val leftOn = sin(car.sirenPhase) > 0f
                    val barY = cy - carH * 0.02f
                    val redColor = if (leftOn) Color(0xFFFF1744) else Color(0xFF690018)
                    val blueColor = if (!leftOn) Color(0xFF00B0FF) else Color(0xFF003B66)
                    drawRoundRect(redColor, Offset(cx - carW * 0.28f, barY), Size(carW * 0.26f, carH * 0.09f), CornerRadius(3f, 3f))
                    drawRoundRect(blueColor, Offset(cx + carW * 0.02f, barY), Size(carW * 0.26f, carH * 0.09f), CornerRadius(3f, 3f))
                    if (isHighDetail) {
                        val glowColor = if (leftOn) Color(0x73FF1744) else Color(0x7300B0FF)
                        val glowX = if (leftOn) cx - carW * 0.15f else cx + carW * 0.15f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor, Color.Transparent),
                                center = Offset(glowX, barY + carH * 0.045f),
                                radius = carW * 0.85f,
                            ),
                            radius = carW * 0.85f,
                            center = Offset(glowX, barY + carH * 0.045f),
                        )
                    }
                }
            }
        }
    }

    private fun DrawScope.drawHeadlightBeams(
        cx: Float,
        frontY: Float,
        carW: Float,
        beamLen: Float,
        alpha: Float,
    ) {
        val beamStart = headlightColors[0].copy(alpha = alpha)
        val brush = Brush.verticalGradient(
            colors = listOf(beamStart, Color.Transparent),
            startY = frontY,
            endY = frontY - beamLen,
        )
        for (side in -1..1 step 2) {
            val lx = cx + side * carW * 0.30f
            reusablePath.reset()
            reusablePath.moveTo(lx - carW * 0.09f, frontY)
            reusablePath.lineTo(lx + carW * 0.09f, frontY)
            reusablePath.lineTo(lx + carW * 0.48f, frontY - beamLen)
            reusablePath.lineTo(lx - carW * 0.48f, frontY - beamLen)
            reusablePath.close()
            drawPath(path = reusablePath, brush = brush)
        }
    }

    fun DrawScope.drawDetailedCarBody(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        primary: Color,
        secondary: Color,
        stripe: Color?,
        hasWing: Boolean,
        isPlayer: Boolean,
        brakeGlow: Boolean,
        wheelTurnDeg: Float = 0f,
        shadowOffsetX: Float = 0f,
        highDetail: Boolean = true,
    ) {
        val left = cx - w * 0.5f
        val top = cy - h * 0.5f

        // Layered ground shadow for elevated sharpness & depth
        drawRoundRect(
            color = Color(0x70000000),
            topLeft = Offset(left + 6f + shadowOffsetX, top + 10f),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
        )

        // Four wheels (front wheels turn with steering angle!)
        val wheelW = w * 0.15f
        val wheelH = h * 0.20f
        val wheelColor = Color(0xFF0E1015)

        val frontLeftCenter = Offset(left + wheelW * 0.2f, top + h * 0.23f)
        rotate(degrees = wheelTurnDeg, pivot = frontLeftCenter) {
            drawRoundRect(wheelColor, Offset(frontLeftCenter.x - wheelW * 0.5f, frontLeftCenter.y - wheelH * 0.5f), Size(wheelW, wheelH), CornerRadius(4f, 4f))
        }
        val frontRightCenter = Offset(left + w - wheelW * 0.2f, top + h * 0.23f)
        rotate(degrees = wheelTurnDeg, pivot = frontRightCenter) {
            drawRoundRect(wheelColor, Offset(frontRightCenter.x - wheelW * 0.5f, frontRightCenter.y - wheelH * 0.5f), Size(wheelW, wheelH), CornerRadius(4f, 4f))
        }
        drawRoundRect(wheelColor, Offset(left - wheelW * 0.3f, top + h * 0.67f), Size(wheelW, wheelH), CornerRadius(4f, 4f))
        drawRoundRect(wheelColor, Offset(left + w - wheelW * 0.7f, top + h * 0.67f), Size(wheelW, wheelH), CornerRadius(4f, 4f))

        // Main aerodynamic metallic chassis
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(secondary, primary, primary, secondary),
                startX = left,
                endX = left + w,
            ),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
        )

        // Crisp subtle rim specular highlight along body contour
        if (highDetail) {
            drawRoundRect(
                color = Color(0x36FFFFFF),
                topLeft = Offset(left + 1.5f, top + 1.5f),
                size = Size(w - 3f, h - 3f),
                cornerRadius = CornerRadius(w * 0.27f, w * 0.27f),
                style = Stroke(width = 1.6f),
            )
            // Aerodynamic hood intake vents
            drawRoundRect(Color(0x55000000), Offset(left + w * 0.20f, top + h * 0.12f), Size(w * 0.16f, h * 0.05f), CornerRadius(3f, 3f))
            drawRoundRect(Color(0x55000000), Offset(left + w * 0.64f, top + h * 0.12f), Size(w * 0.16f, h * 0.05f), CornerRadius(3f, 3f))
        }

        // Side mirrors
        drawRoundRect(primary, Offset(left - w * 0.10f, top + h * 0.32f), Size(w * 0.14f, h * 0.06f), CornerRadius(3f, 3f))
        drawRoundRect(primary, Offset(left + w - w * 0.04f, top + h * 0.32f), Size(w * 0.14f, h * 0.06f), CornerRadius(3f, 3f))

        // Twin racing stripe
        if (stripe != null) {
            drawRect(stripe.copy(alpha = 0.88f), Offset(cx - w * 0.085f, top + h * 0.03f), Size(w * 0.065f, h * 0.94f))
            drawRect(stripe.copy(alpha = 0.88f), Offset(cx + w * 0.02f, top + h * 0.03f), Size(w * 0.065f, h * 0.94f))
        }

        // Front windshield with crisp diagonal reflection glint
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = windshieldColors,
                startY = top + h * 0.22f,
                endY = top + h * 0.44f,
            ),
            topLeft = Offset(left + w * 0.13f, top + h * 0.23f),
            size = Size(w * 0.74f, h * 0.19f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
        )
        drawLine(
            color = Color(0x66FFFFFF),
            start = Offset(left + w * 0.20f, top + h * 0.26f),
            end = Offset(left + w * 0.42f, top + h * 0.38f),
            strokeWidth = 3f,
        )
        if (highDetail) {
            drawLine(
                color = Color(0x2EFFFFFF),
                start = Offset(left + w * 0.32f, top + h * 0.25f),
                end = Offset(left + w * 0.48f, top + h * 0.34f),
                strokeWidth = 1.6f,
            )
        }

        // Cabin roof with center specular ridge
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primary, secondary),
                startY = top + h * 0.38f,
                endY = top + h * 0.68f,
            ),
            topLeft = Offset(left + w * 0.16f, top + h * 0.39f),
            size = Size(w * 0.68f, h * 0.27f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
        )

        // Rear windshield
        drawRoundRect(
            color = Color(0xFF0A1322),
            topLeft = Offset(left + w * 0.18f, top + h * 0.65f),
            size = Size(w * 0.64f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        )

        // Rear spoiler wing
        if (hasWing) {
            drawRoundRect(
                color = Color(0xFF11151E),
                topLeft = Offset(left - w * 0.04f, top + h * 0.85f),
                size = Size(w * 1.08f, h * 0.085f),
                cornerRadius = CornerRadius(4f, 4f),
            )
            drawRect(
                color = primary.copy(alpha = 0.92f),
                topLeft = Offset(left + w * 0.05f, top + h * 0.86f),
                size = Size(w * 0.90f, h * 0.028f),
            )
        }

        // Crisp LED headlights + white DRL core
        val headColor = if (isPlayer) Color(0xFFCCF7FF) else Color(0xFFFFF3C4)
        drawRoundRect(headColor, Offset(left + w * 0.11f, top + h * 0.025f), Size(w * 0.22f, h * 0.055f), CornerRadius(4f, 4f))
        drawRoundRect(headColor, Offset(left + w * 0.67f, top + h * 0.025f), Size(w * 0.22f, h * 0.055f), CornerRadius(4f, 4f))
        if (highDetail && isPlayer) {
            drawRoundRect(Color.White, Offset(left + w * 0.14f, top + h * 0.032f), Size(w * 0.14f, h * 0.022f), CornerRadius(2f, 2f))
            drawRoundRect(Color.White, Offset(left + w * 0.72f, top + h * 0.032f), Size(w * 0.14f, h * 0.022f), CornerRadius(2f, 2f))
        }

        // Taillights & brake bloom
        val tailColor = Color(0xFFFF1E38)
        drawRoundRect(tailColor, Offset(left + w * 0.12f, top + h * 0.93f), Size(w * 0.24f, h * 0.05f), CornerRadius(3f, 3f))
        drawRoundRect(tailColor, Offset(left + w * 0.64f, top + h * 0.93f), Size(w * 0.24f, h * 0.05f), CornerRadius(3f, 3f))
        if (highDetail && (brakeGlow || isPlayer)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = taillightGlowColors,
                    center = Offset(left + w * 0.24f, top + h * 0.96f),
                    radius = w * 0.26f,
                ),
                radius = w * 0.26f,
                center = Offset(left + w * 0.24f, top + h * 0.96f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = taillightGlowColors,
                    center = Offset(left + w * 0.76f, top + h * 0.96f),
                    radius = w * 0.26f,
                ),
                radius = w * 0.26f,
                center = Offset(left + w * 0.76f, top + h * 0.96f),
            )
        }
    }

    private fun DrawScope.drawTruckBody(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        cargoColor: Color,
        roofColor: Color,
    ) {
        val left = cx - w * 0.5f
        val top = cy - h * 0.5f

        drawRoundRect(Color(0x70000000), Offset(left + 7f, top + 12f), Size(w, h), CornerRadius(12f, 12f))

        val cabH = h * 0.28f
        drawRoundRect(roofColor, Offset(left + w * 0.06f, top), Size(w * 0.88f, cabH), CornerRadius(w * 0.18f, w * 0.18f))
        drawRoundRect(Color(0xFF0E1D33), Offset(left + w * 0.14f, top + cabH * 0.25f), Size(w * 0.72f, cabH * 0.36f), CornerRadius(6f, 6f))

        val boxTop = top + cabH * 0.82f
        val boxH = h - cabH * 0.82f
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(roofColor, cargoColor, cargoColor, roofColor),
                startX = left,
                endX = left + w,
            ),
            topLeft = Offset(left, boxTop),
            size = Size(w, boxH),
            cornerRadius = CornerRadius(8f, 8f),
        )
        for (i in 1..4) {
            val ry = boxTop + (boxH / 5f) * i
            drawLine(Color(0x1F000000), Offset(left + 8f, ry), Offset(left + w - 8f, ry), strokeWidth = 3f)
        }
        drawRoundRect(Color(0xFFFF1E38), Offset(left + w * 0.1f, top + h - 9f), Size(w * 0.22f, 7f), CornerRadius(2f, 2f))
        drawRoundRect(Color(0xFFFF1E38), Offset(left + w * 0.68f, top + h - 9f), Size(w * 0.22f, 7f), CornerRadius(2f, 2f))
    }

    private fun DrawScope.drawPickup(
        item: PickupItem,
        m: RoadMetrics,
        h: Float,
        isHighDetail: Boolean,
    ) {
        val cx = m.roadLeft + item.x * m.roadWidth
        val cy = item.y * h
        val baseR = (m.roadWidth * 0.056f).coerceIn(18f, 34f)
        val bob = sin(item.phase) * 0.12f + 1f

        when (item.type) {
            PickupType.COIN -> {
                val spinW = (abs(cos(item.phase * 0.9f)) * 0.65f + 0.35f) * baseR
                if (isHighDetail) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = coinGlowColors,
                            center = Offset(cx, cy),
                            radius = baseR * 1.45f,
                        ),
                        radius = baseR * 1.45f,
                        center = Offset(cx, cy),
                    )
                }
                drawOval(Color(0xFFFFA000), Offset(cx - spinW, cy - baseR), Size(spinW * 2f, baseR * 2f))
                drawOval(Color(0xFFFFE066), Offset(cx - spinW * 0.72f, cy - baseR * 0.72f), Size(spinW * 1.44f, baseR * 1.44f))
            }
            PickupType.NITRO -> {
                val r = baseR * 1.15f * bob
                drawCircle(Color(0x4400E5FF), r * 1.45f, Offset(cx, cy))
                drawCircle(Color(0xFF00B8D4), r, Offset(cx, cy))
                drawCircle(Color(0xFF0D111A), r * 0.76f, Offset(cx, cy))
                reusableBoltPath.reset()
                reusableBoltPath.moveTo(cx + r * 0.12f, cy - r * 0.56f)
                reusableBoltPath.lineTo(cx - r * 0.32f, cy + r * 0.08f)
                reusableBoltPath.lineTo(cx + r * 0.04f, cy + r * 0.08f)
                reusableBoltPath.lineTo(cx - r * 0.14f, cy + r * 0.58f)
                reusableBoltPath.lineTo(cx + r * 0.34f, cy - r * 0.08f)
                reusableBoltPath.lineTo(cx - r * 0.02f, cy - r * 0.08f)
                reusableBoltPath.close()
                drawPath(reusableBoltPath, Color(0xFF00F0FF))
            }
            PickupType.SHIELD -> {
                val r = baseR * 1.15f * bob
                drawCircle(Color(0x441DE9B6), r * 1.45f, Offset(cx, cy))
                drawCircle(Color(0xFF00BFA5), r, Offset(cx, cy))
                drawCircle(Color(0xFF0D111A), r * 0.76f, Offset(cx, cy))
                reusableShieldPath.reset()
                reusableShieldPath.moveTo(cx, cy - r * 0.52f)
                reusableShieldPath.lineTo(cx + r * 0.42f, cy - r * 0.32f)
                reusableShieldPath.lineTo(cx + r * 0.36f, cy + r * 0.16f)
                reusableShieldPath.lineTo(cx, cy + r * 0.54f)
                reusableShieldPath.lineTo(cx - r * 0.36f, cy + r * 0.16f)
                reusableShieldPath.lineTo(cx - r * 0.42f, cy - r * 0.32f)
                reusableShieldPath.close()
                drawPath(reusableShieldPath, Color(0xFF1DE9B6))
            }
            PickupType.MAGNET -> {
                val r = baseR * 1.15f * bob
                drawCircle(Color(0x44C77DFF), r * 1.45f, Offset(cx, cy))
                drawCircle(Color(0xFF9D4EDD), r, Offset(cx, cy))
                drawCircle(Color(0xFF0D111A), r * 0.76f, Offset(cx, cy))
                drawArc(
                    color = Color(0xFFE0AAFF),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.36f, cy - r * 0.36f),
                    size = Size(r * 0.72f, r * 0.72f),
                    style = thickArcStroke,
                )
                drawLine(Color(0xFFFF4D6D), Offset(cx - r * 0.36f, cy), Offset(cx - r * 0.36f, cy + r * 0.32f), strokeWidth = 6f)
                drawLine(Color(0xFF00E5FF), Offset(cx + r * 0.36f, cy), Offset(cx + r * 0.36f, cy + r * 0.32f), strokeWidth = 6f)
            }
        }
    }

    private fun DrawScope.drawRoadObstacle(
        obs: RoadObstacle,
        m: RoadMetrics,
        h: Float,
        isHighDetail: Boolean,
    ) {
        val cx = m.roadLeft + obs.x * m.roadWidth
        val cy = obs.y * h
        val ow = obs.type.widthFrac * m.roadWidth
        val oh = obs.type.heightFrac * h

        rotate(degrees = obs.rotDeg, pivot = Offset(cx, cy)) {
            when (obs.type) {
                ObstacleType.POTHOLE -> {
                    if (isHighDetail) {
                        drawOval(
                            color = Color(0x38FFB74D),
                            topLeft = Offset(cx - ow * 0.56f, cy - oh * 0.58f),
                            size = Size(ow * 1.12f, oh * 1.16f),
                            style = thinStroke,
                        )
                    }
                    drawOval(Color(0xFF3E424F), Offset(cx - ow * 0.52f, cy - oh * 0.52f), Size(ow * 1.04f, oh * 1.04f))
                    drawOval(Color(0xFF181B22), Offset(cx - ow * 0.44f, cy - oh * 0.42f), Size(ow * 0.88f, oh * 0.86f))
                    drawOval(Color(0xFF05070B), Offset(cx - ow * 0.34f, cy - oh * 0.28f), Size(ow * 0.68f, oh * 0.62f))
                    drawLine(Color(0xFF0B0E14), Offset(cx - ow * 0.48f, cy - oh * 0.25f), Offset(cx - ow * 0.62f, cy - oh * 0.42f), strokeWidth = 3f)
                    drawLine(Color(0xFF0B0E14), Offset(cx + ow * 0.45f, cy - oh * 0.18f), Offset(cx + ow * 0.60f, cy - oh * 0.35f), strokeWidth = 3f)
                    drawLine(Color(0xFF0B0E14), Offset(cx + ow * 0.32f, cy + oh * 0.42f), Offset(cx + ow * 0.48f, cy + oh * 0.58f), strokeWidth = 3f)
                    drawLine(Color(0xFF0B0E14), Offset(cx - ow * 0.36f, cy + oh * 0.38f), Offset(cx - ow * 0.54f, cy + oh * 0.56f), strokeWidth = 3f)
                    drawCircle(Color(0xFF6B7280), 4f, Offset(cx - ow * 0.46f, cy + oh * 0.14f))
                    drawCircle(Color(0xFF9CA3AF), 3f, Offset(cx + ow * 0.42f, cy + oh * 0.22f))
                    drawCircle(Color(0xFF4B5563), 3.5f, Offset(cx + ow * 0.08f, cy - oh * 0.50f))
                }
                ObstacleType.BARRIER -> {
                    val left = cx - ow * 0.5f
                    val top = cy - oh * 0.5f
                    drawRoundRect(Color(0x73000000), Offset(left + 4f, top + 8f), Size(ow, oh), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF1F2937), Offset(left + ow * 0.12f, top + oh * 0.72f), Size(ow * 0.12f, oh * 0.42f), CornerRadius(3f, 3f))
                    drawRoundRect(Color(0xFF1F2937), Offset(left + ow * 0.76f, top + oh * 0.72f), Size(ow * 0.12f, oh * 0.42f), CornerRadius(3f, 3f))
                    drawRoundRect(Color(0xFFFF5722), Offset(left, top), Size(ow, oh * 0.80f), CornerRadius(6f, 6f))
                    val stripeW = ow / 8f
                    for (i in 0 until 4) {
                        val sx = left + stripeW + i * stripeW * 2f
                        drawRect(Color(0xFFF8FAFC), Offset(sx, top + 2f), Size(stripeW * 0.9f, oh * 0.80f - 4f))
                    }
                    drawCircle(Color(0xFFFFD54F), 6f, Offset(left + 8f, top + oh * 0.4f))
                    drawCircle(Color(0xFFFFD54F), 6f, Offset(left + ow - 8f, top + oh * 0.4f))
                }
                ObstacleType.CONES -> {
                    val coneR = (ow * 0.22f).coerceIn(10f, 22f)
                    for (side in -1..1 step 2) {
                        val px = cx + side * ow * 0.28f
                        val py = cy + side * oh * 0.10f
                        drawRoundRect(Color(0xFF111827), Offset(px - coneR * 1.15f, py - coneR * 1.15f), Size(coneR * 2.3f, coneR * 2.3f), CornerRadius(4f, 4f))
                        drawCircle(Color(0xFFFF5A1F), coneR, Offset(px, py))
                        drawCircle(Color.White, coneR * 0.62f, Offset(px, py))
                        drawCircle(Color(0xFFFF8A50), coneR * 0.34f, Offset(px, py))
                    }
                }
            }
        }
    }

    private fun DrawScope.drawSpeedLines(
        w: Float,
        h: Float,
        time: Float,
        alpha: Float,
        isNitro: Boolean,
        count: Int,
    ) {
        val color = if (isNitro) Color(0xFF00E5FF).copy(alpha = alpha) else Color.White.copy(alpha = alpha)
        val rng = Random((time * 28f).toInt())
        for (i in 0 until count) {
            val onLeft = i % 2 == 0
            val x = if (onLeft) rng.nextFloat() * w * 0.16f else w - rng.nextFloat() * w * 0.16f
            val y = rng.nextFloat() * h
            val len = h * (0.08f + rng.nextFloat() * 0.14f)
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x, y + len),
                strokeWidth = if (isNitro) 4f else 2.5f,
            )
        }
    }
}
