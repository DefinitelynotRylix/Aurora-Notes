package com.aurora.notes.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.util.AppUpdateManager
import com.aurora.notes.util.HapticHelper
import com.aurora.notes.util.InstallLaunchResult
import com.aurora.notes.util.PrivateStorageStats
import com.aurora.notes.util.StorageCleanupReport
import com.aurora.notes.util.UpdateScanResult
import kotlinx.coroutines.launch
import java.io.File

private data class ThemeOptionItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    themeMode: String = "system",
    onSelectThemeMode: (String) -> Unit = {},
    isHapticsEnabled: Boolean = true,
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    isDbEncryptionEnabled: Boolean = false,
    onSetDatabaseEncryption: (Boolean) -> Unit = {},
    storageStats: PrivateStorageStats = PrivateStorageStats(),
    lastCleanupSummary: String? = null,
    onCleanUpOrphanedFiles: ((StorageCleanupReport) -> Unit) -> Unit = {},
    userTags: List<String> = emptyList(),
    onAddTag: (String) -> Unit = {},
    onRemoveTag: (String) -> Unit = {},
    onWipeAllData: () -> Unit = {},
    isBiometricEnabled: Boolean = false,
    onSetBiometricLock: (Boolean) -> Unit = {},
    onOpenWelcomeTour: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    onTriggerBiometricAuth: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    var isDangerZoneExpanded by remember { mutableStateOf(false) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    // App Version & Self-Update states
    val currentVersionName = remember { AppUpdateManager.currentVersionName }
    val currentVersionCode = remember { AppUpdateManager.currentVersionCode }
    var isScanningUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0) }
    var scanResult by remember { mutableStateOf<UpdateScanResult?>(null) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var awaitingInstallPermission by remember { mutableStateOf(false) }
    var signatureMismatchDetected by remember { mutableStateOf(false) }
    var installErrorMessage by remember { mutableStateOf<String?>(null) }

    val themeOptions = remember {
        listOf(
            ThemeOptionItem("system", "System", Icons.Default.BrightnessAuto),
            ThemeOptionItem("light", "Light", Icons.Default.LightMode),
            ThemeOptionItem("dark", "Dark", Icons.Default.DarkMode)
        )
    }

    fun startApkInstall(apkFile: File) {
        installErrorMessage = null
        signatureMismatchDetected = AppUpdateManager.checkInstalledSignatureMatches(context, apkFile) == false
        when (val launchResult = AppUpdateManager.launchApkInstaller(context, apkFile)) {
            is InstallLaunchResult.Launched -> {
                awaitingInstallPermission = false
            }
            is InstallLaunchResult.NeedsInstallPermission -> {
                awaitingInstallPermission = true
                Toast.makeText(
                    context,
                    "Allow 'Install unknown apps' for Aurora Notes — the update will open automatically when you return.",
                    Toast.LENGTH_LONG
                ).show()
            }
            is InstallLaunchResult.Failed -> {
                awaitingInstallPermission = false
                installErrorMessage = launchResult.reason
                Toast.makeText(context, launchResult.reason, Toast.LENGTH_LONG).show()
            }
        }
    }

    val lifecycleOwner = remember(context) { AppUpdateManager.findActivity(context) as? LifecycleOwner }
    DisposableEffect(lifecycleOwner, downloadedApkFile, awaitingInstallPermission) {
        if (lifecycleOwner == null || !awaitingInstallPermission) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && awaitingInstallPermission) {
                    val apk = downloadedApkFile
                    if (apk != null && AppUpdateManager.canRequestPackageInstalls(context)) {
                        awaitingInstallPermission = false
                        startApkInstall(apk)
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    fun triggerPullAndSelfUpdate(update: UpdateScanResult.UpdateAvailable) {
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        downloadProgress = 0
        installErrorMessage = null
        signatureMismatchDetected = false
        coroutineScope.launch {
            val result = AppUpdateManager.downloadUpdateApk(
                context = context,
                downloadUrl = update.apkDownloadUrl,
                onProgress = { pct -> downloadProgress = pct }
            )
            isDownloadingUpdate = false
            result.onSuccess { apkFile ->
                downloadedApkFile = apkFile
                startApkInstall(apkFile)
            }.onFailure { err ->
                val msg = "Update download failed: ${err.localizedMessage ?: "Network error"}"
                installErrorMessage = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun scanAndAutoPullUpdate() {
        if (isScanningUpdate || isDownloadingUpdate) return
        isScanningUpdate = true
        scanResult = null
        coroutineScope.launch {
            val res = AppUpdateManager.scanForUpdate(context)
            isScanningUpdate = false
            scanResult = res
            when (res) {
                is UpdateScanResult.UpToDate -> {
                    Toast.makeText(
                        context,
                        "Aurora Notes is at the latest version (v${res.currentVersion})!",
                        Toast.LENGTH_LONG
                    ).show()
                }
                is UpdateScanResult.UpdateAvailable -> {
                    Toast.makeText(
                        context,
                        "New update v${res.latestVersion} found! Downloading update in app...",
                        Toast.LENGTH_SHORT
                    ).show()
                    triggerPullAndSelfUpdate(res)
                }
                is UpdateScanResult.Error -> {
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val adaptive = rememberAuroraAdaptiveLayout()
    val isDarkTheme = LocalAuroraDarkTheme.current
    val dividerColor = if (isDarkTheme) Color(0xFF2D233D) else Color(0xFFE4D9F4)
    val sectionLabelColor = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF6E677D)
    val unselectedControlBg = if (isDarkTheme) Color(0xFF271F35) else Color(0xFFFFFFFF)
    val unselectedControlBorder = if (isDarkTheme) Color(0xFF4A3B63) else Color(0xFFD6C6EC)
    val unselectedControlText = if (isDarkTheme) Color(0xFFDCD4EB) else Color(0xFF3B3447)

    if (showWipeConfirmDialog) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { showWipeConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = AuroraDangerRed
                )
            },
            title = {
                Text(
                    text = "Biometric Verification Required",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Wiping all application data will permanently delete all active notes, trashed notes, and custom category pins from your device.\n\nPlease verify with your fingerprint, face unlock, or device PIN to proceed.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirmDialog = false
                        onTriggerBiometricAuth(
                            {
                                isDangerZoneExpanded = false
                                onWipeAllData()
                                Toast.makeText(
                                    context,
                                    "Biometric verified. All notes and categories have been wiped.",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            { err ->
                                Toast.makeText(
                                    context,
                                    "Wipe aborted — Biometric verification failed: $err",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify & Wipe All", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showWipeConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = adaptive.settingsMaxWidth),
        contentPadding = PaddingValues(
            start = adaptive.horizontalPadding,
            end = adaptive.horizontalPadding,
            top = if (adaptive.isCompactHeightLandscape) 6.dp else if (adaptive.isTablet) 14.dp else 8.dp,
            bottom = if (adaptive.isCompactHeightLandscape) 64.dp else 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (adaptive.isTablet) 18.dp else 16.dp)
    ) {
        // Compact Header
        item(key = "settings_header") {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }

        // 1. Appearance (Flat labeled section, higher-contrast unselected buttons)
        item(key = "settings_appearance") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = "APPEARANCE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = sectionLabelColor,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themeOptions.forEach { option ->
                        val isSelected = themeMode.equals(option.id, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                if (isDarkTheme) Color(0xFF3A2759) else Color(0xFFEFE4FF)
                            } else {
                                unselectedControlBg
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) AuroraRoyalViolet else unselectedControlBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectThemeMode(option.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = if (isSelected) {
                                        if (isDarkTheme) Color(0xFFDFC5FF) else AuroraRoyalViolet
                                    } else {
                                        unselectedControlText
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = option.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) {
                                        if (isDarkTheme) Color(0xFFDFC5FF) else AuroraRoyalViolet
                                    } else {
                                        unselectedControlText
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. General (Flat rows, no icons)
        item(key = "settings_preferences") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "GENERAL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = sectionLabelColor,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))

                // Haptic Feedback row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Haptic Feedback",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Subtle vibration on navigation taps",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }

                    Switch(
                        checked = isHapticsEnabled,
                        onCheckedChange = { enabled ->
                            onSetHapticsEnabled(enabled)
                            if (enabled) {
                                HapticHelper.triggerHaptic(view = view, context = context, enabled = true, durationMs = 35L)
                                Toast.makeText(context, "Haptic feedback enabled", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Haptic feedback disabled", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                HorizontalDivider(color = dividerColor)

                // Biometric / PIN Lock row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Biometric / PIN Lock",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Require device unlock on launch",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }

                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { targetState ->
                            if (targetState) {
                                onTriggerBiometricAuth(
                                    {
                                        onSetBiometricLock(true)
                                        Toast.makeText(context, "Biometric Lock Activated!", Toast.LENGTH_SHORT).show()
                                    },
                                    { err ->
                                        onSetBiometricLock(false)
                                        Toast.makeText(context, "Authentication Failed: $err", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            } else {
                                onTriggerBiometricAuth(
                                    {
                                        onSetBiometricLock(false)
                                        Toast.makeText(context, "Biometric verified. App lock disabled.", Toast.LENGTH_SHORT).show()
                                    },
                                    { err ->
                                        Toast.makeText(context, "Authentication required to disable lock: $err", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    )
                }

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
            }
        }

        // 3. Updates (Flat row, no icon, inline green Up to date before Check button)
        item(key = "settings_self_update") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "UPDATES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = sectionLabelColor,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "App Updates",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "v$currentVersionName • Build $currentVersionCode",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (scanResult is UpdateScanResult.UpToDate && !isScanningUpdate) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Up to date",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF10B981),
                                        maxLines = 1
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { scanAndAutoPullUpdate() },
                                enabled = !isScanningUpdate && !isDownloadingUpdate,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = unselectedControlBg),
                                border = BorderStroke(1.dp, unselectedControlBorder)
                            ) {
                                if (isScanningUpdate) {
                                    CircularProgressIndicator(
                                        color = AuroraRoyalViolet,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Checking...", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AuroraRoyalViolet)
                                } else {
                                    Text(
                                        "Check",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
                                    )
                                }
                            }
                        }
                    }

                    when (val res = scanResult) {
                        is UpdateScanResult.UpToDate -> {
                            // Shown inline before the Check button
                        }

                        is UpdateScanResult.UpdateAvailable -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AuroraRoyalViolet.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Update available: v${res.latestVersion}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AuroraRoyalViolet
                                    )
                                    if (signatureMismatchDetected) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "This signed release uses a new release key. If Android blocks upgrading over an older debug build, uninstall the old app once before installing.",
                                            fontSize = 11.sp,
                                            color = AuroraDangerRed
                                        )
                                    }
                                    installErrorMessage?.let { errText ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = errText,
                                            fontSize = 11.sp,
                                            color = AuroraDangerRed
                                        )
                                    }
                                    if (isDownloadingUpdate) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Downloading update...",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AuroraRoyalViolet
                                            )
                                            Text(
                                                text = "$downloadProgress%",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AuroraRoyalViolet
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { downloadProgress / 100f },
                                            modifier = Modifier.fillMaxWidth().height(5.dp),
                                            color = AuroraRoyalViolet,
                                            trackColor = AuroraRoyalViolet.copy(alpha = 0.2f)
                                        )
                                    } else {
                                        val readyApk = downloadedApkFile
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (readyApk != null && readyApk.exists()) {
                                            Button(
                                                onClick = { startApkInstall(readyApk) },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Install & Update Now", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        } else {
                                            Button(
                                                onClick = { triggerPullAndSelfUpdate(res) },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Download Update", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is UpdateScanResult.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AuroraDangerRed.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, AuroraDangerRed.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = AuroraDangerRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = res.message, fontSize = 11.sp, color = AuroraDangerRed)
                                }
                            }
                        }

                        null -> {}
                    }
                }

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
            }
        }

        // 4. Help (Flat rows, ALL rows have leading icons for strict parity)
        item(key = "settings_guides_community") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "HELP",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = sectionLabelColor,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWelcomeTour)
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Welcome Tour",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Quick walkthrough of Aurora Notes",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                HorizontalDivider(color = dividerColor)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWhatsNew)
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "What's New",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Recent changes and release notes",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                HorizontalDivider(color = dividerColor)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/GithubAuroraNotes"))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not open browser for community link", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Telegram Community",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Release announcements and feedback",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
            }
        }

        // 5. Danger Zone (Flat expandable row matching section rhythm)
        item(key = "settings_danger_zone") {
            val chevronRotation by animateFloatAsState(
                targetValue = if (isDangerZoneExpanded) 180f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "dangerZoneChevronRotation"
            )
            val dangerDividerColor = AuroraDangerRed.copy(alpha = if (isDarkTheme) 0.38f else 0.28f)

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "DANGER ZONE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = AuroraDangerRed.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalDivider(color = dangerDividerColor)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            isDangerZoneExpanded = !isDangerZoneExpanded
                            HapticHelper.triggerHaptic(
                                view = view,
                                context = context,
                                enabled = isHapticsEnabled,
                                durationMs = 20L
                            )
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AuroraDangerRed,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Manage Data",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AuroraDangerRed
                            )
                            Text(
                                text = "Local storage and reset options",
                                fontSize = 11.sp,
                                color = AuroraDangerRed.copy(alpha = 0.78f)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isDangerZoneExpanded) "Collapse Danger Zone" else "Expand Danger Zone",
                        tint = AuroraDangerRed,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }

                AnimatedVisibility(
                    visible = isDangerZoneExpanded,
                    enter = expandVertically(animationSpec = tween(240)) + fadeIn(animationSpec = tween(200)),
                    exit = shrinkVertically(animationSpec = tween(240)) + fadeOut(animationSpec = tween(180))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = "Erase Everything",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AuroraDangerRed
                                )
                                Text(
                                    text = "Requires biometric or PIN verification",
                                    fontSize = 11.sp,
                                    color = AuroraDangerRed.copy(alpha = 0.78f)
                                )
                            }

                            Button(
                                onClick = { showWipeConfirmDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                            ) {
                                Text(
                                    text = "Wipe",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = dangerDividerColor)
            }
        }
    }
    }
}
