package com.maxdoze.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxdoze.app.R
import com.maxdoze.app.data.MaxDozeUiState
import com.maxdoze.app.shizuku.ShizukuStatus
import com.maxdoze.app.ui.theme.MaxDozeAccent
import com.maxdoze.app.ui.theme.MaxDozeBg
import com.maxdoze.app.ui.theme.MaxDozeError
import com.maxdoze.app.ui.theme.MaxDozeSurface
import com.maxdoze.app.ui.theme.MaxDozeSurfaceBorder
import com.maxdoze.app.ui.theme.MaxDozeWarning
import kotlin.math.roundToInt

@Composable
fun MainScreen(
    uiState: MaxDozeUiState,
    shizukuStatus: ShizukuStatus,
    onShizukuChipClick: () -> Unit,
    onToggleDirectBypass: () -> Unit,
    onToggleThreshold: (Boolean) -> Unit,
    onTargetPercentChange: (Int) -> Unit,
    onOpenAbout: () -> Unit
) {
    Scaffold(
        containerColor = MaxDozeBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShizukuStatusPill(
                        status = shizukuStatus,
                        onClick = onShizukuChipClick
                    )
                    IconButton(onClick = onOpenAbout) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.about_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BatteryStatusCard(uiState = uiState)

            DirectBypassCard(
                uiState = uiState,
                onToggleDirectBypass = onToggleDirectBypass
            )

            ThresholdBypassCard(
                uiState = uiState,
                onToggleThreshold = onToggleThreshold,
                onTargetPercentChange = onTargetPercentChange
            )

            if (shizukuStatus != ShizukuStatus.READY) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaxDozeWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaxDozeWarning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.shizuku_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaxDozeWarning,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ShizukuStatusPill(
    status: ShizukuStatus,
    onClick: () -> Unit
) {
    val (label, color) = when (status) {
        ShizukuStatus.READY -> stringResource(R.string.shizuku_ok) to MaxDozeAccent
        ShizukuStatus.NEEDS_PERMISSION -> stringResource(R.string.shizuku_permission) to MaxDozeWarning
        ShizukuStatus.OFFLINE -> stringResource(R.string.shizuku_offline) to MaxDozeError
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

@Composable
private fun BatteryStatusCard(uiState: MaxDozeUiState) {
    val battery = uiState.battery
    val bypassActive = uiState.bypassApplied

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaxDozeSurface,
        border = BorderStroke(1.dp, MaxDozeSurfaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.battery_status_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (bypassActive) MaxDozeAccent.copy(alpha = 0.16f) else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (bypassActive) MaxDozeAccent else MaxDozeSurfaceBorder
                    )
                ) {
                    Text(
                        text = if (bypassActive) {
                            stringResource(R.string.bypass_active)
                        } else {
                            stringResource(R.string.bypass_inactive)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (bypassActive) MaxDozeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (battery.isPlugged) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = null,
                    tint = if (battery.isPlugged) MaxDozeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${battery.level}%",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Power,
                    contentDescription = null,
                    tint = if (battery.isPlugged) MaxDozeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (battery.isPlugged) {
                        stringResource(R.string.charger_pd_hint)
                    } else {
                        stringResource(R.string.charger_disconnected)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (battery.isPlugged) MaxDozeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (battery.temperatureC > 0f) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format("%.1f °C", battery.temperatureC),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DirectBypassCard(
    uiState: MaxDozeUiState,
    onToggleDirectBypass: () -> Unit
) {
    val active = uiState.directBypassActive

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaxDozeSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) MaxDozeAccent.copy(alpha = 0.65f) else MaxDozeSurfaceBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MaxDozeAccent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.direct_cut_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.direct_cut_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (active) {
                Button(
                    onClick = onToggleDirectBypass,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaxDozeAccent,
                        contentColor = Color(0xFF062016)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.direct_cut_disable),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onToggleDirectBypass,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaxDozeAccent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaxDozeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.direct_cut_enable, uiState.battery.level),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ThresholdBypassCard(
    uiState: MaxDozeUiState,
    onToggleThreshold: (Boolean) -> Unit,
    onTargetPercentChange: (Int) -> Unit
) {
    val presets = listOf(50, 60, 80)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaxDozeSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (uiState.thresholdEnabled) MaxDozeAccent.copy(alpha = 0.5f) else MaxDozeSurfaceBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrackChanges,
                        contentDescription = null,
                        tint = if (uiState.thresholdEnabled) MaxDozeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.threshold_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.threshold_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = uiState.thresholdEnabled,
                    onCheckedChange = onToggleThreshold,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF062016),
                        checkedTrackColor = MaxDozeAccent,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = Color(0xFF2B2F34)
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onTargetPercentChange(uiState.targetPercent - 1) },
                    enabled = uiState.targetPercent > 20
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "-1%",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = "${uiState.targetPercent}%",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaxDozeAccent
                    )
                    Text(
                        text = stringResource(R.string.threshold_target_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { onTargetPercentChange(uiState.targetPercent + 1) },
                    enabled = uiState.targetPercent < 95
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "+1%",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Slider(
                value = uiState.targetPercent.toFloat(),
                onValueChange = { onTargetPercentChange(it.roundToInt()) },
                valueRange = 20f..95f,
                colors = SliderDefaults.colors(
                    thumbColor = MaxDozeAccent,
                    activeTrackColor = MaxDozeAccent,
                    inactiveTrackColor = Color(0xFF34383E)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                presets.forEach { value ->
                    val selected = uiState.targetPercent == value
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaxDozeAccent else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaxDozeAccent else MaxDozeSurfaceBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTargetPercentChange(value) }
                    ) {
                        Text(
                            text = "$value%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color(0xFF062016) else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}
