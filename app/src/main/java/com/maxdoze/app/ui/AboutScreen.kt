package com.maxdoze.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WifiPassword
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maxdoze.app.BuildConfig
import com.maxdoze.app.R
import com.maxdoze.app.ui.theme.MaxDozeError
import com.maxdoze.app.update.ReleaseInfo
import com.maxdoze.app.update.UpdateChecker
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/amsi72/MaxDoze"
private const val PRIVACY_URL = "https://github.com/amsi72/MaxDoze/blob/main/PRIVACY.md"
private const val CONTACT_EMAIL = "amsi72@111072.xyz"

private data class OtherAppItem(
    val name: String,
    val version: String,
    val description: String,
    val releaseUrl: String,
    @DrawableRes val iconRes: Int? = null,
    val fallbackIcon: ImageVector? = null,
    val iconTint: Color = Color(0xFF4FC3F7)
)

private val OTHER_APPS = listOf(
    OtherAppItem(
        name = "WiFiDB",
        version = "v1.4.1",
        description = "Cofre offline seguro de redes e senhas Wi-Fi com AES-256-GCM, biometria, QR Code e backup criptografado.",
        releaseUrl = "https://github.com/amsi72/WiFiDB/releases/latest",
        fallbackIcon = Icons.Rounded.WifiPassword,
        iconTint = Color(0xFF4FC3F7)
    ),
    OtherAppItem(
        name = "CalcFloat",
        version = "v1.3",
        description = "Calculadora flutuante redimensionável com controle de transparência, temas e fita estilo bobina.",
        releaseUrl = "https://github.com/amsi72/CalcFloat/releases/latest",
        fallbackIcon = Icons.Rounded.Calculate,
        iconTint = Color(0xFFFFB74D)
    ),
    OtherAppItem(
        name = "ClipFloat",
        version = "v1.2",
        description = "Gerenciador flutuante de área de transferência acionado por Quick Settings Tile, com pin e edição.",
        releaseUrl = "https://github.com/amsi72/ClipFloat/releases/latest",
        fallbackIcon = Icons.Rounded.ContentPaste,
        iconTint = Color(0xFFE0C097)
    ),
    OtherAppItem(
        name = "Corte Rápido",
        version = "v1.1",
        description = "Editor rápido de vídeos offline e sem anúncios: corte preciso, junção, crop, silêncios e split.",
        releaseUrl = "https://github.com/amsi72/CorteRapido/releases/latest",
        iconRes = R.drawable.ic_app_corterapido
    ),
    OtherAppItem(
        name = "NotchKey",
        version = "v1.0",
        description = "Atalhos por gestos no recorte da câmera ou barra de status com lanterna, automações e QR offline.",
        releaseUrl = "https://github.com/amsi72/NotchKey/releases/latest",
        iconRes = R.drawable.ic_app_notchkey
    )
)

@Composable
fun AboutScreen(
    autoUpdateEnabled: Boolean,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateChecker = remember { UpdateChecker(context) }

    var historyExpanded by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.access_close),
                        tint = MaxDozeError
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Image(
                painter = painterResource(R.drawable.ic_about_logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.about_version_format,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(22.dp))

            AboutActionRow(
                icon = Icons.Outlined.Code,
                title = stringResource(R.string.about_github),
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                    }
                }
            )
            AboutActionRow(
                icon = Icons.Outlined.Email,
                title = stringResource(R.string.about_feedback),
                onClick = {
                    val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "MaxDoze v${BuildConfig.VERSION_NAME}")
                    }
                    runCatching { context.startActivity(mailIntent) }
                }
            )
            AboutActionRow(
                icon = Icons.Outlined.PrivacyTip,
                title = stringResource(R.string.about_privacy),
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
                    }
                }
            )

            // Verificacao automatica
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.about_auto_update),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoUpdateEnabled,
                    onCheckedChange = onToggleAutoUpdate,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            AboutActionRow(
                icon = Icons.Outlined.SystemUpdate,
                title = if (isChecking) {
                    stringResource(R.string.update_checking)
                } else {
                    stringResource(R.string.about_check_update)
                },
                onClick = {
                    if (isChecking) return@AboutActionRow
                    isChecking = true
                    scope.launch {
                        val release = updateChecker.checkLatestRelease()
                        isChecking = false
                        if (release != null) {
                            availableRelease = release
                        } else {
                            Toast.makeText(
                                context,
                                context.getString(R.string.update_up_to_date),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )

            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { historyExpanded = !historyExpanded }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.about_version_history),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (historyExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = historyExpanded) {
                Text(
                    text = stringResource(R.string.about_changelog),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )

            Text(
                text = stringResource(R.string.about_other_apps_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OTHER_APPS.forEach { app ->
                    OtherAppCard(
                        app = app,
                        onDownload = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.releaseUrl)))
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            Image(
                painter = painterResource(R.drawable.amsi72),
                contentDescription = stringResource(R.string.about_developer),
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.about_made_with),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.about_developer),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
            Text(
                text = stringResource(R.string.about_copyright),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_rights),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    val release = availableRelease
    if (release != null) {
        UpdateAvailableDialog(
            release = release,
            updateChecker = updateChecker,
            onDismiss = { availableRelease = null }
        )
    }
}

@Composable
fun UpdateAvailableDialog(
    release: ReleaseInfo,
    updateChecker: UpdateChecker,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.update_available_title, release.versionName),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = release.changelog.ifBlank { stringResource(R.string.update_download_install) },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                onClick = {
                    val apkUrl = release.downloadUrl
                    onDismiss()
                    if (apkUrl.isNullOrBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.releasePageUrl)))
                        }
                        return@Button
                    }
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.update_install_permission),
                            Toast.LENGTH_LONG
                        ).show()
                        val permIntent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        )
                        runCatching { context.startActivity(permIntent) }
                        return@Button
                    }
                    Toast.makeText(
                        context,
                        context.getString(R.string.update_downloading),
                        Toast.LENGTH_SHORT
                    ).show()
                    scope.launch {
                        val ok = updateChecker.downloadAndInstallApk(apkUrl)
                        if (ok) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.update_install_started),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.releasePageUrl)))
                            }
                        }
                    }
                }
            ) {
                Text(stringResource(R.string.update_download_install), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                val url = release.releasePageUrl
                onDismiss()
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }) {
                Text(stringResource(R.string.update_open_release), color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}

@Composable
private fun OtherAppCard(
    app: OtherAppItem,
    onDownload: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (app.iconRes != null) {
                Image(
                    painter = painterResource(app.iconRes),
                    contentDescription = app.name,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = app.fallbackIcon ?: Icons.Outlined.Code,
                        contentDescription = app.name,
                        tint = app.iconTint,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = app.version,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = app.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onDownload,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4FC3F7),
                    contentColor = Color(0xFF061B26)
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.about_other_apps_download),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
