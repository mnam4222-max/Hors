package com.example.game

import androidx.compose.ui.graphics.Color

enum class AppScreen {
    HOME,
    PLAYING,
    GARAGE,
}

enum class GamePhase {
    IDLE,
    RUNNING,
    PAUSED,
    CRASHING,
    GAME_OVER,
}

enum class ControlMode {
    BOTH,
    DRAG,
    BUTTONS,
}

enum class ObstacleType(
    val widthFrac: Float,
    val heightFrac: Float,
    val crashLabelAr: String,
) {
    POTHOLE(widthFrac = 0.145f, heightFrac = 0.068f, crashLabelAr = "اصطدمت بحفرة عميقة!"),
    BARRIER(widthFrac = 0.185f, heightFrac = 0.048f, crashLabelAr = "اصطدمت بحاجز الطريق!"),
    CONES(widthFrac = 0.125f, heightFrac = 0.056f, crashLabelAr = "اصطدمت بأقماع التحذير!"),
}

data class RoadObstacle(
    val id: Int,
    val type: ObstacleType,
    val lane: Int,
    var x: Float,
    var y: Float,
    val seed: Float = 0f,
    var broken: Boolean = false,
    var vx: Float = 0f,
    var rotDeg: Float = 0f,
)

enum class CarId(
    val titleAr: String,
    val subtitleAr: String,
    val price: Int,
    val primaryColor: Color,
    val secondaryColor: Color,
    val stripeColor: Color,
    val glowColor: Color,
    val speedStat: Float,      // 0..1
    val handlingStat: Float,   // 0..1
    val nitroStat: Float,      // 0..1
    val hasRearWing: Boolean,
    val hasUnderglow: Boolean,
) {
    RED_FALCON(
        titleAr = "الصقر الأحمر",
        subtitleAr = "سيارة رياضية متوازنة",
        price = 0,
        primaryColor = Color(0xFFFF4A22),
        secondaryColor = Color(0xFF8C1D0C),
        stripeColor = Color(0xFFFFE5B8),
        glowColor = Color(0xFFFF5A1F),
        speedStat = 0.65f,
        handlingStat = 0.72f,
        nitroStat = 0.60f,
        hasRearWing = false,
        hasUnderglow = false,
    ),
    BLUE_ARROW(
        titleAr = "السهم الأزرق",
        subtitleAr = "تحكم فائق واستجابة سريعة",
        price = 100,
        primaryColor = Color(0xFF00B4FF),
        secondaryColor = Color(0xFF004B8D),
        stripeColor = Color(0xFFE6FAFF),
        glowColor = Color(0xFF00D4FF),
        speedStat = 0.76f,
        handlingStat = 0.88f,
        nitroStat = 0.72f,
        hasRearWing = true,
        hasUnderglow = false,
    ),
    GOLDEN_TIGER(
        titleAr = "النمر الذهبي",
        subtitleAr = "قوة نيترو وتسارع مذهل",
        price = 250,
        primaryColor = Color(0xFFFFB800),
        secondaryColor = Color(0xFF945600),
        stripeColor = Color(0xFF1A1D24),
        glowColor = Color(0xFFFFC933),
        speedStat = 0.88f,
        handlingStat = 0.82f,
        nitroStat = 0.90f,
        hasRearWing = true,
        hasUnderglow = true,
    ),
    BLACK_PHANTOM(
        titleAr = "الشبح الأسود",
        subtitleAr = "خارقة بسرعة قصوى أسطورية",
        price = 500,
        primaryColor = Color(0xFF283044),
        secondaryColor = Color(0xFF0E121B),
        stripeColor = Color(0xFF00F0FF),
        glowColor = Color(0xFF00F0FF),
        speedStat = 0.98f,
        handlingStat = 0.95f,
        nitroStat = 0.98f,
        hasRearWing = true,
        hasUnderglow = true,
    ),
}

enum class TrackId(
    val titleAr: String,
    val subtitleAr: String,
    val asphaltColor: Color,
    val asphaltEdgeColor: Color,
    val shoulderLeftColor: Color,
    val shoulderRightColor: Color,
    val curbColorA: Color,
    val curbColorB: Color,
    val laneLineColor: Color,
    val headlightIntensity: Float,
    val ambientOverlay: Color,
    val previewAccent: Color,
) {
    DESERT(
        titleAr = "طريق الصحراء",
        subtitleAr = "غروب ذهبي ونخيل",
        asphaltColor = Color(0xFF242731),
        asphaltEdgeColor = Color(0xFF191C24),
        shoulderLeftColor = Color(0xFFC98B4C),
        shoulderRightColor = Color(0xFFAE7038),
        curbColorA = Color(0xFFE03E2D),
        curbColorB = Color(0xFFF6E7CE),
        laneLineColor = Color(0xFFF7E9C8),
        headlightIntensity = 0.24f,
        ambientOverlay = Color(0x18FF8C32),
        previewAccent = Color(0xFFFF9838),
    ),
    NEON_CITY(
        titleAr = "سريع المدينة",
        subtitleAr = "أضواء ليلية ونيون",
        asphaltColor = Color(0xFF131726),
        asphaltEdgeColor = Color(0xFF0C101B),
        shoulderLeftColor = Color(0xFF0A1020),
        shoulderRightColor = Color(0xFF0F1326),
        curbColorA = Color(0xFF00D4FF),
        curbColorB = Color(0xFFFF2A85),
        laneLineColor = Color(0xFFA3E8FF),
        headlightIntensity = 0.45f,
        ambientOverlay = Color(0x20001133),
        previewAccent = Color(0xFF00D4FF),
    ),
    COASTAL(
        titleAr = "طريق الساحل",
        subtitleAr = "بحر فيروزي ونسيم",
        asphaltColor = Color(0xFF2B313C),
        asphaltEdgeColor = Color(0xFF1F242E),
        shoulderLeftColor = Color(0xFF0F7F9E),
        shoulderRightColor = Color(0xFFE6CEA1),
        curbColorA = Color(0xFF00C2A8),
        curbColorB = Color(0xFFFFFFFF),
        laneLineColor = Color(0xFFF5FAFF),
        headlightIntensity = 0.16f,
        ambientOverlay = Color(0x1000D4FF),
        previewAccent = Color(0xFF1DE9B6),
    ),
}

enum class TrafficType(
    val widthFrac: Float,
    val heightFrac: Float,
    val baseSpeedFactor: Float,
) {
    SEDAN(widthFrac = 0.135f, heightFrac = 0.115f, baseSpeedFactor = 0.44f),
    SPORT(widthFrac = 0.132f, heightFrac = 0.112f, baseSpeedFactor = 0.54f),
    TAXI(widthFrac = 0.138f, heightFrac = 0.118f, baseSpeedFactor = 0.42f),
    TRUCK(widthFrac = 0.158f, heightFrac = 0.195f, baseSpeedFactor = 0.30f),
    POLICE(widthFrac = 0.138f, heightFrac = 0.118f, baseSpeedFactor = 0.50f),
}

enum class PickupType {
    COIN,
    NITRO,
    SHIELD,
    MAGNET,
}

data class TrafficCar(
    val id: Int,
    val type: TrafficType,
    val lane: Int,
    var x: Float,          // Normalized road X (0..1)
    var y: Float,          // Normalized viewport Y (-0.3..1.3)
    var speedRatio: Float, // Fraction of player base cruise speed
    val bodyColor: Color,
    val roofColor: Color,
    var nearMissed: Boolean = false,
    var sirenPhase: Float = 0f,
    var hitByNitro: Boolean = false,
    var vx: Float = 0f,
    var rotDeg: Float = 0f,
)

data class PickupItem(
    val id: Int,
    val type: PickupType,
    var x: Float,
    var y: Float,
    var phase: Float = 0f,
    var collected: Boolean = false,
)

data class Particle(
    var x: Float,          // Normalized X across road (can spill slightly outside <0 or >1)
    var y: Float,          // Normalized Y across screen
    var vx: Float,
    var vy: Float,
    var size: Float,       // Relative fraction of road width
    var life: Float,
    var maxLife: Float,
    val color: Color,
    val isRing: Boolean = false,
)

data class FloatingCallout(
    val id: Int,
    val text: String,
    var x: Float,
    var y: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float,
)

data class SkidMark(
    var x: Float,
    var y: Float,
    var alpha: Float,
)

data class SceneryProp(
    var side: Int,         // -1 left, +1 right
    var offsetFrac: Float, // Distance away from curb in road-width units
    var y: Float,          // Normalized viewport Y
    var kind: Int,         // 0 palm/tree, 1 lamp, 2 rock/building/umbrella
    var scale: Float,
)

enum class GameEvent {
    COIN,
    POWERUP,
    NEAR_MISS,
    NITRO_START,
    SHIELD_BREAK,
    CRASH,
}

enum class GraphicsQuality(
    val titleAr: String,
    val preferredFps: Float,
) {
    ULTRA_HD(titleAr = "فائقة الدقة", preferredFps = 120f),
    HIGH_FPS(titleAr = "فريمات عالية", preferredFps = 144f),
    BALANCED(titleAr = "متوازنة 60", preferredFps = 60f),
}

data class GameHudSnapshot(
    val phase: GamePhase = GamePhase.IDLE,
    val score: Int = 0,
    val distanceMeters: Int = 0,
    val speedKmh: Int = 0,
    val coinsThisRun: Int = 0,
    val nearMissCount: Int = 0,
    val comboCount: Int = 0,
    val comboTimer: Float = 0f,
    val nitroFuel: Float = 0.5f, // 0..1
    val isNitroActive: Boolean = false,
    val shieldActive: Boolean = false,
    val magnetTimer: Float = 0f,
    val isNewRecord: Boolean = false,
    val crashReasonAr: String = "",
    val fps: Int = 0,
)

data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val hud: GameHudSnapshot = GameHudSnapshot(),
    val bestScore: Int = 0,
    val bestDistance: Int = 0,
    val totalCoins: Int = 0,
    val selectedCar: CarId = CarId.RED_FALCON,
    val unlockedCars: Set<CarId> = setOf(CarId.RED_FALCON),
    val selectedTrack: TrackId = TrackId.DESERT,
    val controlMode: ControlMode = ControlMode.BOTH,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.ULTRA_HD,
    val showFps: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showSettings: Boolean = false,
)
