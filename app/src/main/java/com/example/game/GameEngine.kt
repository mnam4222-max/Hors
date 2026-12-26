package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure simulation engine operating in normalized road coordinates:
 * - X in [0f, 1f] spans the 4 drivable asphalt lanes.
 * - Y in [0f, 1f] spans the full viewport height from top to bottom.
 *
 * Includes fair spawning of both traffic vehicles AND random road obstacles
 * (potholes, construction barriers, and warning cones), plus realistic steering
 * physics (body roll, front wheel turn angle, suspension bounce, drift smoke).
 */
class GameEngine {

    companion object {
        const val LANE_COUNT = 4
        const val PLAYER_Y = 0.78f
        const val PLAYER_WIDTH = 0.136f
        const val PLAYER_HEIGHT = 0.118f
        private const val LANE_WIDTH = 1f / LANE_COUNT
        private const val MIN_PLAYER_X = 0.085f
        private const val MAX_PLAYER_X = 0.915f
    }

    var phase: GamePhase = GamePhase.IDLE
        private set
    var selectedCar: CarId = CarId.RED_FALCON
        private set
    var selectedTrack: TrackId = TrackId.DESERT
        private set

    // Player physics & realistic motion state
    var playerX: Float = 0.5f
        private set
    private var targetPlayerX: Float = 0.5f
    private var steerVelocity: Float = 0f
    var playerTiltDeg: Float = 0f
        private set
    var wheelTurnDeg: Float = 0f
        private set
    var suspensionBounceY: Float = 0f
        private set
    var bodyShadowShiftX: Float = 0f
        private set

    // Scroll & speed
    var roadScroll: Float = 0f
        private set
    var worldTime: Float = 0f
        private set
    var currentSpeed: Float = 0.52f
        private set
    var speedKmh: Int = 115
        private set

    // Score & progression
    var distanceNorm: Float = 0f
        private set
    var score: Float = 0f
        private set
    var coinsThisRun: Int = 0
        private set
    var nearMissCount: Int = 0
        private set
    var comboCount: Int = 0
        private set
    var comboTimer: Float = 0f
        private set
    var nitroFuel: Float = 0.55f
        private set
    var isNitroActive: Boolean = false
        private set
    var shieldActive: Boolean = false
        private set
    var magnetTimer: Float = 0f
        private set
    var crashReasonAr: String = ""
        private set

    // Juice effects
    var screenShake: Float = 0f
        private set
    var flashAlpha: Float = 0f
        private set
    var flashColor: Color = Color.White
        private set
    private var hitStopTimer: Float = 0f
    private var crashTimer: Float = 0f
    private var invulnTimer: Float = 0f
    private var exhaustAccum: Float = 0f
    private var skidAccum: Float = 0f
    private var smokeAccum: Float = 0f

    // Input flags (simultaneous hardware arrow keys + on-screen arrow buttons + touch drag)
    private var steerLeftHeld: Boolean = false
    private var steerRightHeld: Boolean = false
    private var keyLeftHeld: Boolean = false
    private var keyRightHeld: Boolean = false

    // World entities
    val trafficCars = ArrayList<TrafficCar>()
    val obstacles = ArrayList<RoadObstacle>()
    val pickups = ArrayList<PickupItem>()
    val particles = ArrayList<Particle>()
    val callouts = ArrayList<FloatingCallout>()
    val skidMarks = ArrayList<SkidMark>()
    val sceneryProps = ArrayList<SceneryProp>()

    private var nextId = 1
    private var spawnTrafficTimer = 0.65f
    private var spawnObstacleTimer = 1.9f
    private var spawnPickupTimer = 1.4f
    private var lastSpawnedLanes = listOf<Int>()

    private val sedanColors = listOf(
        Color(0xFF42A5F5) to Color(0xFF1E6FB8),
        Color(0xFFE0E5EC) to Color(0xFF9EA9BA),
        Color(0xFF66BB6A) to Color(0xFF2E7D32),
        Color(0xFFAB47BC) to Color(0xFF6A1B9A),
        Color(0xFFEF5350) to Color(0xFFB71C1C),
        Color(0xFF26C6DA) to Color(0xFF00838F),
    )

    private val pendingEvents = ArrayList<GameEvent>()

    var frameTick: Long = 0L
        private set

    init {
        seedInitialScenery()
    }

    fun configure(car: CarId, track: TrackId) {
        selectedCar = car
        selectedTrack = track
    }

    fun startNewRun(car: CarId, track: TrackId) {
        selectedCar = car
        selectedTrack = track
        phase = GamePhase.RUNNING
        playerX = 0.5f
        targetPlayerX = 0.5f
        steerVelocity = 0f
        playerTiltDeg = 0f
        wheelTurnDeg = 0f
        suspensionBounceY = 0f
        bodyShadowShiftX = 0f
        currentSpeed = 0.52f + car.speedStat * 0.08f
        speedKmh = 115
        distanceNorm = 0f
        score = 0f
        coinsThisRun = 0
        nearMissCount = 0
        comboCount = 0
        comboTimer = 0f
        nitroFuel = 0.55f
        isNitroActive = false
        shieldActive = false
        magnetTimer = 0f
        crashReasonAr = ""
        screenShake = 0f
        flashAlpha = 0f
        hitStopTimer = 0f
        crashTimer = 0f
        invulnTimer = 0f
        spawnTrafficTimer = 0.6f
        spawnObstacleTimer = 1.6f
        spawnPickupTimer = 1.2f
        steerLeftHeld = false
        steerRightHeld = false
        keyLeftHeld = false
        keyRightHeld = false
        trafficCars.clear()
        obstacles.clear()
        pickups.clear()
        particles.clear()
        callouts.clear()
        skidMarks.clear()
        pendingEvents.clear()
        seedInitialScenery()
        frameTick++
    }

    fun pause() {
        if (phase == GamePhase.RUNNING) {
            phase = GamePhase.PAUSED
            steerLeftHeld = false
            steerRightHeld = false
            keyLeftHeld = false
            keyRightHeld = false
            frameTick++
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.RUNNING
            frameTick++
        }
    }

    fun returnToIdle() {
        phase = GamePhase.IDLE
        isNitroActive = false
        steerLeftHeld = false
        steerRightHeld = false
        keyLeftHeld = false
        keyRightHeld = false
        trafficCars.clear()
        obstacles.clear()
        pickups.clear()
        particles.clear()
        callouts.clear()
        skidMarks.clear()
        frameTick++
    }

    fun dragByNormalizedDelta(dx: Float) {
        if (phase != GamePhase.RUNNING) return
        targetPlayerX = (targetPlayerX + dx).coerceIn(MIN_PLAYER_X, MAX_PLAYER_X)
    }

    fun setSteerLeft(held: Boolean) {
        steerLeftHeld = held
    }

    fun setSteerRight(held: Boolean) {
        steerRightHeld = held
    }

    fun setKeySteerLeft(held: Boolean) {
        keyLeftHeld = held
    }

    fun setKeySteerRight(held: Boolean) {
        keyRightHeld = held
    }

    fun activateNitro(): Boolean {
        if (phase != GamePhase.RUNNING) return false
        if (isNitroActive || nitroFuel < 0.25f) return false
        isNitroActive = true
        screenShake = max(screenShake, 0.012f)
        flashColor = Color(0xFF00D4FF)
        flashAlpha = 0.22f
        pendingEvents.add(GameEvent.NITRO_START)
        addCallout("نيترو! ⚡", playerX, PLAYER_Y - 0.11f, Color(0xFF00E5FF))
        particles.add(
            Particle(
                x = playerX,
                y = PLAYER_Y + PLAYER_HEIGHT * 0.4f,
                vx = 0f,
                vy = 0.15f,
                size = 0.06f,
                life = 0.35f,
                maxLife = 0.35f,
                color = Color(0xFF00E5FF),
                isRing = true,
            )
        )
        return true
    }

    fun consumeEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = ArrayList(pendingEvents)
        pendingEvents.clear()
        return copy
    }

    fun snapshot(bestScore: Int): GameHudSnapshot {
        val intScore = score.toInt()
        return GameHudSnapshot(
            phase = phase,
            score = intScore,
            distanceMeters = (distanceNorm * 120f).toInt(),
            speedKmh = speedKmh,
            coinsThisRun = coinsThisRun,
            nearMissCount = nearMissCount,
            comboCount = comboCount,
            comboTimer = comboTimer,
            nitroFuel = nitroFuel,
            isNitroActive = isNitroActive,
            shieldActive = shieldActive,
            magnetTimer = magnetTimer,
            isNewRecord = intScore > bestScore && intScore > 0,
            crashReasonAr = crashReasonAr,
        )
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt
        frameTick++

        if (phase == GamePhase.IDLE) {
            roadScroll = (roadScroll + dt * 0.38f) % 100f
            updateScenery(dt, 0.38f)
            return
        }

        if (phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER) {
            return
        }

        flashAlpha = max(0f, flashAlpha - dt * 1.4f)
        screenShake = max(0f, screenShake - dt * 0.06f)

        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }

        if (phase == GamePhase.CRASHING) {
            crashTimer -= dt
            updateParticles(dt)
            updateCallouts(dt)
            updateObstacles(dt)
            if (crashTimer <= 0f) {
                phase = GamePhase.GAME_OVER
            }
            return
        }

        // --- RUNNING STATE ---
        invulnTimer = max(0f, invulnTimer - dt)
        magnetTimer = max(0f, magnetTimer - dt)

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                comboCount = 0
            }
        }

        // Difficulty ramp & Nitro boost
        val progression = (distanceNorm / 32f).coerceIn(0f, 1f)
        val baseCruise = 0.56f + progression * 0.52f + selectedCar.speedStat * 0.14f
        val drainRate = 0.34f - selectedCar.nitroStat * 0.10f
        if (isNitroActive) {
            nitroFuel -= drainRate * dt
            if (nitroFuel <= 0f) {
                nitroFuel = 0f
                isNitroActive = false
            }
        } else {
            nitroFuel = min(1f, nitroFuel + (0.018f + selectedCar.nitroStat * 0.012f) * dt)
        }

        val targetSpeed = if (isNitroActive) baseCruise * 1.56f else baseCruise
        currentSpeed += (targetSpeed - currentSpeed) * min(1f, dt * 6f)
        speedKmh = (currentSpeed * 225f).toInt().coerceIn(80, 440)

        roadScroll = (roadScroll + currentSpeed * dt) % 100f
        distanceNorm += currentSpeed * dt
        score += currentSpeed * dt * (if (isNitroActive) 28f else 18f)

        // Combined smooth steering from touch buttons, hardware arrow keys, or drag
        val leftActive = steerLeftHeld || keyLeftHeld
        val rightActive = steerRightHeld || keyRightHeld
        val buttonSpeed = 0.92f + selectedCar.handlingStat * 0.52f
        if (leftActive && !rightActive) {
            targetPlayerX = (targetPlayerX - buttonSpeed * dt).coerceIn(MIN_PLAYER_X, MAX_PLAYER_X)
        } else if (rightActive && !leftActive) {
            targetPlayerX = (targetPlayerX + buttonSpeed * dt).coerceIn(MIN_PLAYER_X, MAX_PLAYER_X)
        }

        // Realistic chassis response, body roll tilt, front wheel angle, shadow shift, and suspension vibration
        val response = 11.5f + selectedCar.handlingStat * 9f
        val prevX = playerX
        playerX += (targetPlayerX - playerX) * min(1f, dt * response)
        steerVelocity = (playerX - prevX) / max(dt, 0.001f)

        val targetTilt = (steerVelocity * 18f).coerceIn(-18f, 18f)
        playerTiltDeg += (targetTilt - playerTiltDeg) * min(1f, dt * 13f)

        val targetWheelTurn = ((targetPlayerX - playerX) * 140f + if (leftActive) -22f else if (rightActive) 22f else 0f)
            .coerceIn(-28f, 28f)
        wheelTurnDeg += (targetWheelTurn - wheelTurnDeg) * min(1f, dt * 18f)

        val targetShadowShift = (-steerVelocity * 6f).coerceIn(-10f, 10f)
        bodyShadowShiftX += (targetShadowShift - bodyShadowShiftX) * min(1f, dt * 12f)

        // Subtle high-speed suspension micro-bounce
        val vibAmp = (currentSpeed * 0.0022f) * if (isNitroActive) 1.8f else 1f
        suspensionBounceY = sin(worldTime * (26f + currentSpeed * 22f)) * vibAmp

        // Emit tire skid marks & realistic drift smoke on sharp turns
        skidAccum += dt
        smokeAccum += dt
        if (abs(steerVelocity) > 0.65f) {
            if (skidAccum >= 0.022f) {
                skidAccum = 0f
                val wheelOffset = 0.044f
                skidMarks.add(SkidMark(playerX - wheelOffset, PLAYER_Y + 0.044f, 0.42f))
                skidMarks.add(SkidMark(playerX + wheelOffset, PLAYER_Y + 0.044f, 0.42f))
            }
            if (smokeAccum >= 0.032f) {
                smokeAccum = 0f
                val wheelOffset = 0.044f
                for (side in listOf(-1f, 1f)) {
                    particles.add(
                        Particle(
                            x = playerX + side * wheelOffset + (Random.nextFloat() - 0.5f) * 0.01f,
                            y = PLAYER_Y + 0.048f,
                            vx = -steerVelocity * 0.14f + (Random.nextFloat() - 0.5f) * 0.08f,
                            vy = 0.24f + Random.nextFloat() * 0.12f,
                            size = 0.020f + Random.nextFloat() * 0.018f,
                            life = 0.34f,
                            maxLife = 0.34f,
                            color = Color(0x88E2E8F0),
                        )
                    )
                }
            }
        }

        // Exhaust flames
        exhaustAccum += dt
        val emitInterval = if (isNitroActive) 0.015f else 0.065f
        if (exhaustAccum >= emitInterval) {
            exhaustAccum = 0f
            val flameColor = if (isNitroActive) {
                if (Random.nextBoolean()) Color(0xFF00F0FF) else Color(0xFFFF8800)
            } else {
                Color(0x55FFD29B)
            }
            val exOffset = 0.028f
            for (side in listOf(-1f, 1f)) {
                particles.add(
                    Particle(
                        x = playerX + side * exOffset + Random.nextFloat() * 0.008f - 0.004f,
                        y = PLAYER_Y + PLAYER_HEIGHT * 0.48f,
                        vx = (Random.nextFloat() - 0.5f) * 0.08f,
                        vy = (if (isNitroActive) 0.58f else 0.25f) + Random.nextFloat() * 0.15f,
                        size = if (isNitroActive) 0.026f else 0.014f,
                        life = if (isNitroActive) 0.22f else 0.16f,
                        maxLife = if (isNitroActive) 0.22f else 0.16f,
                        color = flameColor,
                    )
                )
            }
        }

        updateScenery(dt, currentSpeed)
        updateSkidMarks(dt)
        updateSpawners(dt, progression)
        updateTraffic(dt)
        updateObstacles(dt)
        updatePickups(dt)
        updateParticles(dt)
        updateCallouts(dt)
    }

    private fun updateSpawners(dt: Float, progression: Float) {
        spawnTrafficTimer -= dt
        if (spawnTrafficTimer <= 0f) {
            spawnTrafficWave(progression)
            val minInterval = (0.62f - progression * 0.22f).coerceAtLeast(0.40f)
            val maxInterval = (1.18f - progression * 0.34f).coerceAtLeast(0.66f)
            val nitroFactor = if (isNitroActive) 0.72f else 1f
            spawnTrafficTimer = (minInterval + Random.nextFloat() * (maxInterval - minInterval)) * nitroFactor
        }

        spawnObstacleTimer -= dt
        if (spawnObstacleTimer <= 0f) {
            spawnRoadObstacle()
            val minObs = (2.1f - progression * 0.75f).coerceAtLeast(1.25f)
            val maxObs = (3.4f - progression * 0.9f).coerceAtLeast(2.0f)
            spawnObstacleTimer = minObs + Random.nextFloat() * (maxObs - minObs)
        }

        spawnPickupTimer -= dt
        if (spawnPickupTimer <= 0f) {
            spawnPickupPattern()
            spawnPickupTimer = 1.65f + Random.nextFloat() * 1.35f
        }
    }

    private fun spawnTrafficWave(progression: Float) {
        // Always leave at least 2 open/solvable lanes when spawning
        val maxCars = if (progression > 0.35f && Random.nextFloat() < 0.42f) 2 else 1
        val availableLanes = (0 until LANE_COUNT).filter { lane ->
            trafficCars.none { it.lane == lane && it.y < 0.18f } &&
                obstacles.none { it.lane == lane && it.y < 0.16f }
        }.shuffled()

        if (availableLanes.isEmpty()) return

        val chosen = availableLanes.take(maxCars).filterNot {
            availableLanes.size > 2 && lastSpawnedLanes.size == 1 && it == lastSpawnedLanes.first()
        }.ifEmpty { availableLanes.take(1) }

        lastSpawnedLanes = chosen

        for (lane in chosen) {
            val roll = Random.nextFloat()
            val type = when {
                roll < 0.13f -> TrafficType.TRUCK
                roll < 0.25f -> TrafficType.POLICE
                roll < 0.40f -> TrafficType.TAXI
                roll < 0.65f -> TrafficType.SPORT
                else -> TrafficType.SEDAN
            }
            val (body, roof) = when (type) {
                TrafficType.TAXI -> Color(0xFFFFCA28) to Color(0xFFD99B00)
                TrafficType.POLICE -> Color(0xFF1A2233) to Color(0xFFF2F5FA)
                TrafficType.TRUCK -> listOf(
                    Color(0xFFECEFF1) to Color(0xFFB0BEC5),
                    Color(0xFFFF7043) to Color(0xFFBF360C),
                    Color(0xFF5C6BC0) to Color(0xFF3949AB),
                ).random()
                else -> sedanColors.random()
            }
            trafficCars.add(
                TrafficCar(
                    id = nextId++,
                    type = type,
                    lane = lane,
                    x = laneCenter(lane),
                    y = -0.22f - Random.nextFloat() * 0.08f,
                    speedRatio = type.baseSpeedFactor + Random.nextFloat() * 0.08f,
                    bodyColor = body,
                    roofColor = roof,
                    sirenPhase = Random.nextFloat() * 6.28f,
                )
            )
        }
    }

    private fun spawnRoadObstacle() {
        // Never block a lane already occupied near the top or create a wall of 4 obstacles
        val openLanes = (0 until LANE_COUNT).filter { lane ->
            trafficCars.none { it.lane == lane && it.y < 0.22f } &&
                obstacles.none { it.lane == lane && it.y < 0.26f }
        }
        // Keep at least 2 lanes clear across the top zone
        if (openLanes.size < 2) return

        val lane = openLanes.random()
        val roll = Random.nextFloat()
        val type = when {
            roll < 0.52f -> ObstacleType.POTHOLE
            roll < 0.78f -> ObstacleType.BARRIER
            else -> ObstacleType.CONES
        }
        obstacles.add(
            RoadObstacle(
                id = nextId++,
                type = type,
                lane = lane,
                x = laneCenter(lane) + (Random.nextFloat() - 0.5f) * 0.04f,
                y = -0.10f,
                seed = Random.nextFloat() * 100f,
            )
        )
    }

    private fun spawnPickupPattern() {
        val safeLanes = (0 until LANE_COUNT).filter { lane ->
            obstacles.none { it.lane == lane && it.y < 0.14f }
        }
        val lane = (safeLanes.ifEmpty { (0 until LANE_COUNT).toList() }).random()
        val x = laneCenter(lane)
        val roll = Random.nextFloat()

        when {
            roll < 0.12f && !shieldActive -> {
                pickups.add(PickupItem(nextId++, PickupType.SHIELD, x, -0.08f))
            }
            roll < 0.24f && magnetTimer <= 0.5f -> {
                pickups.add(PickupItem(nextId++, PickupType.MAGNET, x, -0.08f))
            }
            roll < 0.36f -> {
                pickups.add(PickupItem(nextId++, PickupType.NITRO, x, -0.08f))
            }
            else -> {
                val count = Random.nextInt(3, 6)
                for (i in 0 until count) {
                    pickups.add(PickupItem(nextId++, PickupType.COIN, x, -0.08f - i * 0.075f, phase = i * 0.6f))
                }
            }
        }
    }

    private fun updateTraffic(dt: Float) {
        val iterator = trafficCars.iterator()
        while (iterator.hasNext()) {
            val car = iterator.next()
            car.sirenPhase += dt * 11f

            if (car.hitByNitro) {
                car.x += car.vx * dt
                car.y -= dt * 0.25f
                car.rotDeg += (if (car.vx >= 0f) 420f else -420f) * dt
                if (car.x < -0.5f || car.x > 1.5f || car.y < -0.4f || car.y > 1.4f) {
                    iterator.remove()
                }
                continue
            }

            val relSpeed = (currentSpeed - car.speedRatio * 0.62f).coerceAtLeast(0.18f)
            car.y += relSpeed * dt

            val hitW = (PLAYER_WIDTH + car.type.widthFrac) * 0.39f
            val hitH = (PLAYER_HEIGHT + car.type.heightFrac) * 0.39f
            val dx = abs(playerX - car.x)
            val dy = abs(PLAYER_Y - car.y)

            if (dx < hitW && dy < hitH) {
                if (isNitroActive) {
                    car.hitByNitro = true
                    car.vx = if (car.x >= playerX) 1.75f else -1.75f
                    score += 100f
                    screenShake = max(screenShake, 0.015f)
                    spawnBurst(car.x, car.y, Color(0xFF00E5FF), 14)
                    addCallout("تحطيم! +100", car.x, car.y, Color(0xFF00E5FF))
                    pendingEvents.add(GameEvent.NEAR_MISS)
                    continue
                } else if (shieldActive) {
                    shieldActive = false
                    invulnTimer = 1.0f
                    car.hitByNitro = true
                    car.vx = if (car.x >= playerX) 1.6f else -1.6f
                    screenShake = 0.022f
                    flashColor = Color(0xFF1DE9B6)
                    flashAlpha = 0.35f
                    spawnBurst(playerX, PLAYER_Y, Color(0xFF1DE9B6), 20)
                    addCallout("الدرع أنقذك!", playerX, PLAYER_Y - 0.1f, Color(0xFF1DE9B6))
                    pendingEvents.add(GameEvent.SHIELD_BREAK)
                    continue
                } else if (invulnTimer <= 0f) {
                    triggerCrash("اصطدمت بسيارة أخرى!")
                    return
                }
            }

            if (!car.nearMissed && car.y > PLAYER_Y + car.type.heightFrac * 0.3f && dy < PLAYER_HEIGHT * 1.45f) {
                val nearW = (PLAYER_WIDTH + car.type.widthFrac) * 0.88f
                if (dx < nearW && dx >= hitW * 0.9f) {
                    car.nearMissed = true
                    nearMissCount++
                    comboCount++
                    comboTimer = 3.2f
                    val bonus = 50 * comboCount
                    score += bonus
                    nitroFuel = min(1f, nitroFuel + 0.14f)
                    spawnBurst((playerX + car.x) * 0.5f, PLAYER_Y, Color(0xFFFFD54F), 8)
                    val label = if (comboCount >= 2) "قريب ×$comboCount! +$bonus" else "تجاوز قريب! +$bonus"
                    addCallout(label, playerX, PLAYER_Y - 0.10f, Color(0xFFFFD54F))
                    pendingEvents.add(GameEvent.NEAR_MISS)
                }
            }

            if (car.y > 1.28f) {
                iterator.remove()
            }
        }
    }

    private fun updateObstacles(dt: Float) {
        val iterator = obstacles.iterator()
        while (iterator.hasNext()) {
            val obs = iterator.next()

            if (obs.broken) {
                obs.x += obs.vx * dt
                obs.y += currentSpeed * 0.65f * dt
                obs.rotDeg += (if (obs.vx >= 0f) 460f else -460f) * dt
                if (obs.y > 1.25f || obs.x < -0.4f || obs.x > 1.4f) {
                    iterator.remove()
                }
                continue
            }

            // Static obstacles scroll downward at exact road speed!
            obs.y += currentSpeed * dt

            if (phase == GamePhase.RUNNING) {
                val hitW = (PLAYER_WIDTH + obs.type.widthFrac) * 0.37f
                val hitH = (PLAYER_HEIGHT + obs.type.heightFrac) * 0.38f
                val dx = abs(playerX - obs.x)
                val dy = abs(PLAYER_Y - obs.y)

                if (dx < hitW && dy < hitH) {
                    if (isNitroActive) {
                        if (obs.type != ObstacleType.POTHOLE) {
                            obs.broken = true
                            obs.vx = if (obs.x >= playerX) 1.5f else -1.5f
                        }
                        score += 60f
                        screenShake = max(screenShake, 0.014f)
                        spawnBurst(obs.x, obs.y, Color(0xFFFF9800), 10)
                        addCallout("عبور خارق! +60", obs.x, obs.y, Color(0xFF00E5FF))
                        pendingEvents.add(GameEvent.NEAR_MISS)
                    } else if (shieldActive) {
                        shieldActive = false
                        invulnTimer = 1.0f
                        if (obs.type != ObstacleType.POTHOLE) {
                            obs.broken = true
                            obs.vx = if (obs.x >= playerX) 1.4f else -1.4f
                        }
                        screenShake = 0.020f
                        flashColor = Color(0xFF1DE9B6)
                        flashAlpha = 0.32f
                        spawnBurst(playerX, PLAYER_Y, Color(0xFF1DE9B6), 16)
                        addCallout("الدرع أنقذك!", playerX, PLAYER_Y - 0.1f, Color(0xFF1DE9B6))
                        pendingEvents.add(GameEvent.SHIELD_BREAK)
                    } else if (invulnTimer <= 0f) {
                        if (obs.type == ObstacleType.POTHOLE) {
                            spawnBurst(obs.x, obs.y, Color(0xFF64748B), 20)
                        }
                        triggerCrash(obs.type.crashLabelAr)
                        return
                    }
                }
            }

            if (obs.y > 1.22f) {
                iterator.remove()
            }
        }
    }

    private fun updatePickups(dt: Float) {
        val iterator = pickups.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            item.phase += dt * 5f
            item.y += currentSpeed * 0.86f * dt

            if (item.type == PickupType.COIN && magnetTimer > 0f) {
                val dx = playerX - item.x
                val dy = PLAYER_Y - item.y
                val distSq = dx * dx + dy * dy
                if (distSq < 0.22f) {
                    val pull = min(1f, dt * 11f)
                    item.x += dx * pull
                    item.y += dy * pull
                }
            }

            val hitX = abs(playerX - item.x) < 0.105f
            val hitY = abs(PLAYER_Y - item.y) < 0.095f
            if (hitX && hitY && !item.collected) {
                item.collected = true
                when (item.type) {
                    PickupType.COIN -> {
                        coinsThisRun++
                        score += 15f
                        spawnBurst(item.x, item.y, Color(0xFFFFD54F), 6)
                        pendingEvents.add(GameEvent.COIN)
                    }
                    PickupType.NITRO -> {
                        nitroFuel = min(1f, nitroFuel + 0.42f)
                        score += 40f
                        spawnBurst(item.x, item.y, Color(0xFF00E5FF), 10)
                        addCallout("وقود نيترو!", item.x, item.y, Color(0xFF00E5FF))
                        pendingEvents.add(GameEvent.POWERUP)
                    }
                    PickupType.SHIELD -> {
                        shieldActive = true
                        score += 40f
                        spawnBurst(item.x, item.y, Color(0xFF1DE9B6), 12)
                        addCallout("درع الحماية!", item.x, item.y, Color(0xFF1DE9B6))
                        pendingEvents.add(GameEvent.POWERUP)
                    }
                    PickupType.MAGNET -> {
                        magnetTimer = 8.0f
                        score += 40f
                        spawnBurst(item.x, item.y, Color(0xFFC77DFF), 12)
                        addCallout("مغناطيس العملات!", item.x, item.y, Color(0xFFC77DFF))
                        pendingEvents.add(GameEvent.POWERUP)
                    }
                }
                iterator.remove()
                continue
            }

            if (item.y > 1.15f) {
                iterator.remove()
            }
        }
    }

    private fun triggerCrash(reasonAr: String) {
        phase = GamePhase.CRASHING
        crashReasonAr = reasonAr
        crashTimer = 0.85f
        hitStopTimer = 0.07f
        screenShake = 0.045f
        flashColor = Color(0xFFFF4A22)
        flashAlpha = 0.55f
        isNitroActive = false
        pendingEvents.add(GameEvent.CRASH)
        spawnBurst(playerX, PLAYER_Y, Color(0xFFFF6D00), 28)
        spawnBurst(playerX, PLAYER_Y, Color(0xFFFFE066), 16)
        particles.add(
            Particle(
                x = playerX,
                y = PLAYER_Y,
                vx = 0f,
                vy = 0f,
                size = 0.08f,
                life = 0.5f,
                maxLife = 0.5f,
                color = Color(0xFFFF5A1F),
                isRing = true,
            )
        )
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
        repeat(count) {
            val angle = Random.nextFloat() * 6.28318f
            val speed = 0.25f + Random.nextFloat() * 0.72f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed * 0.85f,
                    size = 0.015f + Random.nextFloat() * 0.022f,
                    life = 0.28f + Random.nextFloat() * 0.34f,
                    maxLife = 0.62f,
                    color = color,
                )
            )
        }
    }

    private fun addCallout(text: String, x: Float, y: Float, color: Color) {
        callouts.add(
            FloatingCallout(
                id = nextId++,
                text = text,
                x = x.coerceIn(0.18f, 0.82f),
                y = y,
                color = color,
                life = 0.95f,
                maxLife = 0.95f,
            )
        )
    }

    private fun updateParticles(dt: Float) {
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.life -= dt
            if (p.life <= 0f) {
                iterator.remove()
                continue
            }
            if (p.isRing) {
                p.size += dt * 0.75f
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= 0.96f
                p.vy *= 0.96f
            }
        }
    }

    private fun updateCallouts(dt: Float) {
        val iterator = callouts.iterator()
        while (iterator.hasNext()) {
            val c = iterator.next()
            c.life -= dt
            c.y -= dt * 0.14f
            if (c.life <= 0f) {
                iterator.remove()
            }
        }
    }

    private fun updateSkidMarks(dt: Float) {
        val iterator = skidMarks.iterator()
        while (iterator.hasNext()) {
            val s = iterator.next()
            s.y += currentSpeed * dt
            s.alpha -= dt * 0.45f
            if (s.y > 1.08f || s.alpha <= 0f) {
                iterator.remove()
            }
        }
    }

    private fun seedInitialScenery() {
        sceneryProps.clear()
        for (i in 0 until 14) {
            val y = i / 14f * 1.2f - 0.1f
            sceneryProps.add(randomSceneryProp(-1, y))
            sceneryProps.add(randomSceneryProp(1, y))
        }
    }

    private fun randomSceneryProp(side: Int, y: Float): SceneryProp {
        val kind = when (Random.nextFloat()) {
            in 0f..0.42f -> 0
            in 0.42f..0.68f -> 1
            else -> 2
        }
        val offset = when (kind) {
            1 -> 0.09f
            0 -> 0.16f + Random.nextFloat() * 0.24f
            else -> 0.20f + Random.nextFloat() * 0.34f
        }
        return SceneryProp(
            side = side,
            offsetFrac = offset,
            y = y,
            kind = kind,
            scale = 0.8f + Random.nextFloat() * 0.45f,
        )
    }

    private fun updateScenery(dt: Float, speed: Float) {
        for (i in sceneryProps.indices) {
            val prop = sceneryProps[i]
            prop.y += speed * dt
            if (prop.y > 1.15f) {
                sceneryProps[i] = randomSceneryProp(prop.side, -0.14f - Random.nextFloat() * 0.08f)
            }
        }
    }

    private fun laneCenter(lane: Int): Float = (lane + 0.5f) * LANE_WIDTH
}
