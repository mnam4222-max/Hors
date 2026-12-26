package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.CarId
import com.example.game.CarPreviewCanvas
import com.example.game.GameUiState
import com.example.game.TrackId
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardBg
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.ShieldGreen
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageScreen(
    state: GameUiState,
    onSelectOrBuyCar: (CarId) -> Unit,
    onSelectTrack: (TrackId) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 Cars, 1 Tracks
    var previewCar by remember { mutableStateOf(state.selectedCar) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF131A29), ObsidianBg),
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("garage_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.garage),
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                }

                // Coin balance pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CharcoalSurface,
                    modifier = Modifier.border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(50)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = stringResource(R.string.coins),
                            tint = GoldCoin,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.totalCoins.toString(),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented tabs: Cars / Tracks
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CharcoalSurface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GarageTabButton(
                    label = stringResource(R.string.cars_tab),
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("garage_tab_cars"),
                )
                GarageTabButton(
                    label = stringResource(R.string.tracks_tab),
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("garage_tab_tracks"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedTab == 0) {
                // Live Car Showcase Card
                val isUnlocked = previewCar in state.unlockedCars
                val isSelected = previewCar == state.selectedCar
                val canAfford = state.totalCoins >= previewCar.price

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ElevatedCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, previewCar.glowColor.copy(alpha = 0.4f), RoundedCornerShape(24.dp)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CarPreviewCanvas(
                                car = previewCar,
                                modifier = Modifier.size(132.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = previewCar.titleAr,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = previewCar.subtitleAr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                StatBar(stringResource(R.string.stat_speed), previewCar.speedStat, RacingOrange)
                                Spacer(modifier = Modifier.height(6.dp))
                                StatBar(stringResource(R.string.stat_handling), previewCar.handlingStat, NitroCyan)
                                Spacer(modifier = Modifier.height(6.dp))
                                StatBar(stringResource(R.string.stat_nitro), previewCar.nitroStat, GoldCoin)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { onSelectOrBuyCar(previewCar) },
                            enabled = isUnlocked || canAfford,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("garage_car_action_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    isSelected -> ShieldGreen
                                    isUnlocked -> NitroCyan
                                    else -> RacingOrange
                                },
                                disabledContainerColor = SlateSurfaceVariant,
                            ),
                        ) {
                            if (isSelected) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = ObsidianBg, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.selected), style = MaterialTheme.typography.titleMedium, color = ObsidianBg)
                            } else if (isUnlocked) {
                                Text(stringResource(R.string.select), style = MaterialTheme.typography.titleMedium, color = ObsidianBg)
                            } else {
                                Icon(
                                    imageVector = if (canAfford) Icons.Rounded.MonetizationOn else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (canAfford) TextPrimary else TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${stringResource(R.string.buy)} • ${previewCar.price}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (canAfford) TextPrimary else TextSecondary,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Car list
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(CarId.entries) { car ->
                        val unlocked = car in state.unlockedCars
                        val active = car == state.selectedCar
                        val focused = car == previewCar
                        CarRowCard(
                            car = car,
                            unlocked = unlocked,
                            active = active,
                            focused = focused,
                            onClick = { previewCar = car },
                        )
                    }
                }
            } else {
                // Tracks list
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(TrackId.entries) { track ->
                        val selected = track == state.selectedTrack
                        TrackCard(
                            track = track,
                            selected = selected,
                            onClick = { onSelectTrack(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GarageTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) RacingOrange else Color.Transparent,
        label = "tab_bg",
    )
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) TextPrimary else TextSecondary,
        )
    }
}

@Composable
private fun StatBar(label: String, value: Float, color: Color) {
    val animValue by animateFloatAsState(
        targetValue = value,
        animationSpec = tween(400),
        label = "stat_bar",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            modifier = Modifier.width(54.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animValue.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun CarRowCard(
    car: CarId,
    unlocked: Boolean,
    active: Boolean,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        focused -> car.glowColor
        active -> ShieldGreen.copy(alpha = 0.6f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CharcoalSurface)
            .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("garage_car_${car.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(car.primaryColor, car.secondaryColor))
                )
                .border(2.dp, car.stripeColor.copy(alpha = 0.6f), CircleShape),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = car.titleAr,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = car.subtitleAr,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        when {
            active -> {
                Icon(Icons.Rounded.CheckCircle, stringResource(R.string.selected), tint = ShieldGreen, modifier = Modifier.size(24.dp))
            }
            unlocked -> {
                Text(stringResource(R.string.select), style = MaterialTheme.typography.labelLarge, color = NitroCyan)
            }
            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.MonetizationOn, null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                    Text(
                        text = car.price.toString(),
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = GoldCoin,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackCard(
    track: TrackId,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(track.shoulderLeftColor.copy(alpha = 0.45f), CharcoalSurface),
                )
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) track.previewAccent else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(18.dp)
            .testTag("garage_track_${track.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(track.asphaltColor)
                .border(2.dp, track.previewAccent, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Route,
                contentDescription = null,
                tint = track.previewAccent,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.titleAr,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Text(
                text = track.subtitleAr,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.selected),
                tint = track.previewAccent,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}
