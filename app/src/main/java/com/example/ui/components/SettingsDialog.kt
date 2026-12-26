package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.ControlMode
import com.example.game.GraphicsQuality
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsDialog(
    controlMode: ControlMode,
    graphicsQuality: GraphicsQuality,
    showFps: Boolean,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onControlModeChange: (ControlMode) -> Unit,
    onGraphicsQualityChange: (GraphicsQuality) -> Unit,
    onShowFpsChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = CharcoalSurface,
            tonalElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.settings),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = TextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Control mode selector
                Text(
                    text = stringResource(R.string.controls_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlOptionCard(
                        label = stringResource(R.string.control_both),
                        icon = Icons.Rounded.Gamepad,
                        selected = controlMode == ControlMode.BOTH,
                        onClick = { onControlModeChange(ControlMode.BOTH) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_both_option"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ControlOptionCard(
                            label = stringResource(R.string.control_drag),
                            icon = Icons.Rounded.TouchApp,
                            selected = controlMode == ControlMode.DRAG,
                            onClick = { onControlModeChange(ControlMode.DRAG) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_drag_option"),
                        )
                        ControlOptionCard(
                            label = stringResource(R.string.control_buttons),
                            icon = Icons.Rounded.Gamepad,
                            selected = controlMode == ControlMode.BUTTONS,
                            onClick = { onControlModeChange(ControlMode.BUTTONS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_buttons_option"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Graphics Quality & Refresh Rate selector
                Text(
                    text = stringResource(R.string.graphics_quality),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GraphicsQuality.entries.forEach { quality ->
                        ControlOptionCard(
                            label = quality.titleAr,
                            icon = if (quality == GraphicsQuality.ULTRA_HD) Icons.Rounded.Hd else Icons.Rounded.Speed,
                            selected = graphicsQuality == quality,
                            onClick = { onGraphicsQualityChange(quality) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quality_${quality.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Show FPS badge toggle
                SettingToggleRow(
                    title = stringResource(R.string.show_fps),
                    icon = Icons.Rounded.Speed,
                    checked = showFps,
                    onCheckedChange = onShowFpsChange,
                    accent = GoldCoin,
                    testTag = "fps_toggle",
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Sound toggle
                SettingToggleRow(
                    title = stringResource(R.string.sound_effects),
                    icon = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    checked = soundEnabled,
                    onCheckedChange = onSoundChange,
                    accent = NitroCyan,
                    testTag = "sound_toggle",
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Haptics toggle
                SettingToggleRow(
                    title = stringResource(R.string.vibration),
                    icon = Icons.Rounded.Vibration,
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsChange,
                    accent = RacingOrange,
                    testTag = "haptics_toggle",
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_done_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                ) {
                    Text(
                        text = stringResource(R.string.close),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) RacingOrange.copy(alpha = 0.2f) else SlateSurfaceVariant
    val borderColor = if (selected) RacingOrange else Color.White.copy(alpha = 0.08f)
    val tint = if (selected) RacingOrange else TextSecondary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(26.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurfaceVariant.copy(alpha = 0.85f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ObsidianBg,
            ),
        )
    }
}
