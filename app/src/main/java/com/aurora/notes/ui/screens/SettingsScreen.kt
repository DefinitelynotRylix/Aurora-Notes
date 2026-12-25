package com.aurora.notes.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.aurora.notes.ui.components.FrostedAuroraIconBadge
import com.aurora.notes.ui.components.FrostedAuroraSwitch
import com.aurora.notes.ui.components.FrostedGlassVariant
import com.aurora.notes.ui.components.LocalAuroraBackdropState
import com.aurora.notes.ui.components.frostedAuroraSurface
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.util.AppUpdateManager
import com.aurora.notes.util.BackupEncryptedHeader
import com.aurora.notes.util.BackupImportMode
import com.aurora.notes.util.BackupManager
import com.aurora.notes.util.BackupPayload
import com.aurora.notes.util.HapticHelper
import com.aurora.notes.util.InstallLaunchResult
import com.aurora.notes.util.ParsedBackupResult
import com.aurora.notes.util.PrivateStorageStats
import com.aurora.notes.util.StorageCleanupReport
import com.aurora.notes.util.UpdateScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    isFollowSystemColorsEnabled: Boolean = false,
    onSetFollowSystemColors: (Boolean) -> Unit = {},
    isHapticsEnabled: Boolean = true,
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    isPerformanceModeEnabled: Boolean = false,
    onSetPerformanceMode: (Boolean) -> Unit = {},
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
    totalNoteCount: Int = 0,
    onExportBackupJson: (suspend (String) -> Pair<String, Boolean>)? = null,
    onImportBackupPayload: ((BackupPayload, BackupImportMode, (String) -> Unit) -> Unit)? = null,
    onTriggerBiometricAuth: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    fun triggerSettingsHaptic(durationMs: Long = 22L) {
        HapticHelper.triggerHaptic(
            view = view,
            context = context,
            enabled = isHapticsEnabled,
            durationMs = durationMs
        )
    }

    var isDangerZoneExpanded by remember { mutableStateOf(false) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    // Backup & Restore dialog states
    var showExportBackupDialog by remember { mutableStateOf(false) }
    var encryptBackupExport by remember { mutableStateOf(true) }
    var recommendedExportPassphrase by remember { mutableStateOf("") }
    var exportedPassphraseValue by remember { mutableStateOf<String?>(null) }
    var pendingSavePassphraseText by remember { mutableStateOf<String?>(null) }
    var pendingSavePassphraseValue by remember { mutableStateOf<String?>(null) }
    var exportErrorMsg by remember { mutableStateOf<String?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingExportEncrypted by remember { mutableStateOf(false) }
    var isExportBusy by remember { mutableStateOf(false) }

    var showImportBackupDialog by remember { mutableStateOf(false) }
    var importEncryptedHeader by remember { mutableStateOf<BackupEncryptedHeader?>(null) }
    var importReadyPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    var showImportPassphrase by remember { mutableStateOf(false) }
    var importMode by remember { mutableStateOf(BackupImportMode.MERGE) }
    var importErrorMsg by remember { mutableStateOf<String?>(null) }
    var isDecryptBusy by remember { mutableStateOf(false) }
    var backupStatusMsg by remember { mutableStateOf<String?>(null) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        val wasEncrypted = pendingExportEncrypted
        pendingExportJson = null
        if (uri != null && json != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val ok = try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                    true
                } catch (_: Exception) {
                    false
                }
                withContext(Dispatchers.Main) {
                    if (ok) {
                        val msg = if (wasEncrypted) {
                            "Encrypted backup saved."
                        } else {
                            "Backup file saved."
                        }
                        backupStatusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Could not save backup file.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val exportPassphraseDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val txt = pendingSavePassphraseText
        val savedValue = pendingSavePassphraseValue
        pendingSavePassphraseText = null
        pendingSavePassphraseValue = null
        if (uri != null && txt != null && savedValue != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val ok = try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(txt.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                    true
                } catch (_: Exception) {
                    false
                }
                withContext(Dispatchers.Main) {
                    if (ok) {
                        exportedPassphraseValue = savedValue
                        exportErrorMsg = null
                        Toast.makeText(context, "Passphrase file saved.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Could not save passphrase file.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            val rawText = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }
            } catch (_: Exception) {
                null
            }
            withContext(Dispatchers.Main) {
                importEncryptedHeader = null
                importReadyPayload = null
                importPassphrase = ""
                importErrorMsg = null
                importMode = BackupImportMode.MERGE
                if (rawText == null) {
                    importErrorMsg = "Could not read selected file."
                    showImportBackupDialog = true
                    return@withContext
                }
                when (val parsed = BackupManager.parseBackupEnvelope(rawText)) {
                    is ParsedBackupResult.Plain -> {
                        importReadyPayload = parsed.payload
                        showImportBackupDialog = true
                    }
                    is ParsedBackupResult.Encrypted -> {
                        importEncryptedHeader = parsed.header
                        showImportBackupDialog = true
                    }
                    is ParsedBackupResult.Error -> {
                        importErrorMsg = parsed.message
                        showImportBackupDialog = true
                    }
                }
            }
        }
    }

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
    val isDynamicColors = LocalAuroraDynamicColors.current
    val primaryAccent = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val softAccent = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val chipSelectedBg = if (isDynamicColors) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (isDarkTheme) Color(0xFF3A2759) else Color(0xFFEFE4FF)
    val chipSelectedFg = if (isDynamicColors) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else if (isDarkTheme) Color(0xFFDFC5FF) else AuroraRoyalViolet
    val dividerColor = if (isDynamicColors) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (isDarkTheme) Color(0xFF2D233D) else Color(0xFFE4D9F4)
    val sectionLabelColor = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF6E677D)
    val unselectedControlBg = if (isDynamicColors) {
        MaterialTheme.colorScheme.surface
    } else if (isDarkTheme) Color(0xFF271F35) else Color(0xFFFFFFFF)
    val unselectedControlBorder = if (isDynamicColors) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (isDarkTheme) Color(0xFF4A3B63) else Color(0xFFD6C6EC)
    val unselectedControlText = if (isDarkTheme) Color(0xFFDCD4EB) else Color(0xFF3B3447)

    val hasExportableNotes = totalNoteCount > 0

    if (showExportBackupDialog) {
        val isPassphraseSaved =
            recommendedExportPassphrase.isNotEmpty() &&
                exportedPassphraseValue == recommendedExportPassphrase
        val canExport = hasExportableNotes && BackupManager.canExportEncryptedBackup(
            encrypted = encryptBackupExport,
            generatedPassphrase = recommendedExportPassphrase,
            exportedPassphrase = exportedPassphraseValue
        )
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = {
                if (!isExportBusy) {
                    showExportBackupDialog = false
                    exportErrorMsg = null
                    exportedPassphraseValue = null
                }
            },
            title = {
                Column {
                    Text(
                        text = "Export Backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "$totalNoteCount ${if (totalNoteCount == 1) "note" else "notes"} · ${userTags.size} ${if (userTags.size == 1) "tag" else "tags"}",
                        fontSize = 11.5.sp,
                        color = sectionLabelColor
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Format segmented toggle (mirrors Settings Appearance)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "FORMAT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = sectionLabelColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (encryptBackupExport) chipSelectedBg else unselectedControlBg,
                                border = BorderStroke(
                                    width = if (encryptBackupExport) 1.5.dp else 1.dp,
                                    color = if (encryptBackupExport) primaryAccent else unselectedControlBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        triggerSettingsHaptic()
                                        encryptBackupExport = true
                                        exportErrorMsg = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (encryptBackupExport) chipSelectedFg else unselectedControlText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Encrypted",
                                        fontSize = 12.sp,
                                        fontWeight = if (encryptBackupExport) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (encryptBackupExport) chipSelectedFg else unselectedControlText,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (!encryptBackupExport) chipSelectedBg else unselectedControlBg,
                                border = BorderStroke(
                                    width = if (!encryptBackupExport) 1.5.dp else 1.dp,
                                    color = if (!encryptBackupExport) primaryAccent else unselectedControlBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        triggerSettingsHaptic()
                                        encryptBackupExport = false
                                        exportErrorMsg = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (!encryptBackupExport) chipSelectedFg else unselectedControlText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Plain JSON",
                                        fontSize = 12.sp,
                                        fontWeight = if (!encryptBackupExport) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (!encryptBackupExport) chipSelectedFg else unselectedControlText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (encryptBackupExport) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "PASSPHRASE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = sectionLabelColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))

                            // Row 1: Generated passphrase value + New
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                ) {
                                    Text(
                                        text = recommendedExportPassphrase,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Generated passphrase",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        triggerSettingsHaptic()
                                        recommendedExportPassphrase = BackupManager.generateRecommendedPassphrase()
                                        exportedPassphraseValue = null
                                        exportErrorMsg = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = unselectedControlBg),
                                    border = BorderStroke(1.dp, unselectedControlBorder)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Generate new passphrase",
                                        tint = softAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "New",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = softAccent
                                    )
                                }
                            }

                            HorizontalDivider(color = dividerColor)

                            // Row 2: Passphrase File + Save / Saved
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                ) {
                                    Text(
                                        text = "Passphrase File",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            !hasExportableNotes -> "Create a note first to export"
                                            isPassphraseSaved -> "Saved · ready to export"
                                            else -> "Save .txt file before exporting"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = if (isPassphraseSaved && hasExportableNotes) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isPassphraseSaved && hasExportableNotes) {
                                            if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF059669)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    enabled = hasExportableNotes,
                                    onClick = {
                                        if (!hasExportableNotes) return@OutlinedButton
                                        triggerSettingsHaptic()
                                        val backupName = BackupManager.buildFilename(encrypted = true)
                                        val passFileName = BackupManager.buildPassphraseFilename()
                                        pendingSavePassphraseValue = recommendedExportPassphrase
                                        pendingSavePassphraseText = BackupManager.formatPassphraseExportContent(
                                            passphrase = recommendedExportPassphrase,
                                            backupFilename = backupName
                                        )
                                        exportPassphraseDocLauncher.launch(passFileName)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isPassphraseSaved) {
                                            if (isDarkTheme) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFFECFDF5)
                                        } else {
                                            unselectedControlBg
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPassphraseSaved) {
                                            if (isDarkTheme) Color(0xFF059669) else Color(0xFF6EE7B7)
                                        } else {
                                            unselectedControlBorder
                                        }
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isPassphraseSaved) Icons.Default.Check else Icons.Default.Download,
                                        contentDescription = null,
                                        tint = if (isPassphraseSaved) {
                                            if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                        } else {
                                            softAccent
                                        },
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isPassphraseSaved) "Saved" else "Save",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPassphraseSaved) {
                                            if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                        } else {
                                            softAccent
                                        }
                                    )
                                }
                            }

                            HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "DETAILS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = sectionLabelColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
                            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    text = "Unencrypted Backup",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasExportableNotes) {
                                        "Readable JSON including tags and handwriting · store privately"
                                    } else {
                                        "Create a note first to export a backup"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                            HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))
                        }
                    }

                    exportErrorMsg?.let { err ->
                        Text(text = err, fontSize = 11.5.sp, color = AuroraDangerRed)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isExportBusy && hasExportableNotes && onExportBackupJson != null && (!encryptBackupExport || canExport),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                    onClick = {
                        triggerSettingsHaptic()
                        if (!hasExportableNotes) {
                            exportErrorMsg = "No notes available to export."
                            return@Button
                        }
                        if (encryptBackupExport && !canExport) {
                            exportErrorMsg = "Save the generated passphrase file before exporting an encrypted backup."
                            return@Button
                        }
                        isExportBusy = true
                        exportErrorMsg = null
                        coroutineScope.launch {
                            try {
                                val exporter = onExportBackupJson ?: return@launch
                                val passToUse = if (encryptBackupExport) recommendedExportPassphrase else ""
                                val (json, isEncrypted) = exporter(passToUse)
                                pendingExportJson = json
                                pendingExportEncrypted = isEncrypted
                                showExportBackupDialog = false
                                exportedPassphraseValue = null
                                exportDocLauncher.launch(BackupManager.buildFilename(isEncrypted))
                            } catch (e: Exception) {
                                exportErrorMsg = e.message ?: "Could not create backup."
                            } finally {
                                isExportBusy = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = when {
                            isExportBusy -> "Preparing..."
                            encryptBackupExport -> "Export Encrypted"
                            else -> "Export Backup"
                        },
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isExportBusy,
                    onClick = {
                        triggerSettingsHaptic()
                        showExportBackupDialog = false
                        exportErrorMsg = null
                        exportedPassphraseValue = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showImportBackupDialog) {
        val encHeader = importEncryptedHeader
        val ready = importReadyPayload
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = {
                if (!isDecryptBusy) {
                    showImportBackupDialog = false
                    importErrorMsg = null
                }
            },
            icon = {
                Icon(
                    imageVector = if (encHeader != null && ready == null) Icons.Default.Lock else Icons.Default.Upload,
                    contentDescription = null,
                    tint = softAccent
                )
            },
            title = { Text("Import Backup", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (encHeader != null && ready == null) {
                        Text(
                            text = "This backup is encrypted. Enter its passphrase to unlock.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        )
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = {
                                importPassphrase = it
                                importErrorMsg = null
                            },
                            label = { Text("Passphrase", fontSize = 12.sp) },
                            singleLine = true,
                            visualTransformation = if (showImportPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = {
                                    triggerSettingsHaptic()
                                    showImportPassphrase = !showImportPassphrase
                                }) {
                                    Icon(
                                        imageVector = if (showImportPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showImportPassphrase) "Hide passphrase" else "Show passphrase"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (ready != null) {
                        Text(
                            text = "Ready to restore ${ready.notes.size} ${if (ready.notes.size == 1) "note" else "notes"} and ${ready.customCategories.size} ${if (ready.customCategories.size == 1) "tag" else "tags"}.",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    triggerSettingsHaptic()
                                    importMode = BackupImportMode.MERGE
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (importMode == BackupImportMode.MERGE) primaryAccent.copy(alpha = 0.14f) else Color.Transparent
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (importMode == BackupImportMode.MERGE) primaryAccent else dividerColor
                                )
                            ) {
                                Text("Merge", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    triggerSettingsHaptic()
                                    importMode = BackupImportMode.REPLACE
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (importMode == BackupImportMode.REPLACE) AuroraDangerRed.copy(alpha = 0.12f) else Color.Transparent
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (importMode == BackupImportMode.REPLACE) AuroraDangerRed else dividerColor
                                )
                            ) {
                                Text(
                                    "Replace all",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (importMode == BackupImportMode.REPLACE) AuroraDangerRed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = if (importMode == BackupImportMode.MERGE) {
                                "Merge keeps existing notes and chooses the newest version by ID."
                            } else {
                                "Replace all overwrites your current local notes and tags."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    importErrorMsg?.let { err ->
                        Text(text = err, fontSize = 11.5.sp, color = AuroraDangerRed)
                    }
                }
            },
            confirmButton = {
                when {
                    encHeader != null && ready == null -> {
                        Button(
                            enabled = !isDecryptBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                            onClick = {
                                triggerSettingsHaptic()
                                isDecryptBusy = true
                                importErrorMsg = null
                                coroutineScope.launch(Dispatchers.IO) {
                                    val res = BackupManager.decryptBackupEnvelope(encHeader, importPassphrase)
                                    withContext(Dispatchers.Main) {
                                        isDecryptBusy = false
                                        res.onSuccess { unlocked ->
                                            importReadyPayload = unlocked
                                        }.onFailure { err ->
                                            importErrorMsg = err.message ?: "Incorrect passphrase."
                                        }
                                    }
                                }
                            }
                        ) {
                            Text(if (isDecryptBusy) "Decrypting..." else "Unlock", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    ready != null -> {
                        Button(
                            enabled = onImportBackupPayload != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (importMode == BackupImportMode.REPLACE) AuroraDangerRed else primaryAccent
                            ),
                            onClick = {
                                triggerSettingsHaptic()
                                val importer = onImportBackupPayload ?: return@Button
                                showImportBackupDialog = false
                                importer(ready, importMode) { summary ->
                                    backupStatusMsg = summary
                                    Toast.makeText(context, summary, Toast.LENGTH_LONG).show()
                                }
                                importReadyPayload = null
                                importEncryptedHeader = null
                                importPassphrase = ""
                            }
                        ) {
                            Text(
                                text = if (importMode == BackupImportMode.REPLACE) "Replace All" else "Import & Merge",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    else -> {}
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDecryptBusy,
                    onClick = {
                        triggerSettingsHaptic()
                        showImportBackupDialog = false
                        importErrorMsg = null
                    }
                ) {
                    Text(if (ready == null && encHeader == null) "Close" else "Cancel")
                }
            }
        )
    }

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
                        triggerSettingsHaptic(28L)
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
                OutlinedButton(onClick = {
                    triggerSettingsHaptic()
                    showWipeConfirmDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val backdropState = LocalAuroraBackdropState.current
    LaunchedEffect(listState, backdropState) {
        if (backdropState == null) return@LaunchedEffect
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.layoutInfo.totalItemsCount
            )
        }.collect {
            backdropState.invalidate()
        }
    }
    LaunchedEffect(
        backdropState,
        backupStatusMsg,
        isScanningUpdate,
        isDownloadingUpdate,
        downloadProgress,
        scanResult,
        installErrorMessage,
        signatureMismatchDetected,
        lastCleanupSummary,
        totalNoteCount
    ) {
        backdropState?.invalidate()
    }
    LaunchedEffect(backdropState, isDangerZoneExpanded) {
        val state = backdropState ?: return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        state.invalidate()
        while (withFrameNanos { it } - startNanos < 280_000_000L) {
            state.invalidate()
        }
    }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = adaptive.settingsMaxWidth),
        contentPadding = PaddingValues(
            start = adaptive.horizontalPadding,
            end = adaptive.horizontalPadding,
            top = if (adaptive.isCompactHeightLandscape) 6.dp else if (adaptive.isTablet) 14.dp else 8.dp,
            bottom = navBarBottom + if (adaptive.isCompactHeightLandscape) 68.dp else 112.dp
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .frostedAuroraSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    variant = if (isSelected) FrostedGlassVariant.TINTED else FrostedGlassVariant.NEUTRAL,
                                    borderWidth = if (isSelected) 1.dp else 0.85.dp
                                )
                                .clickable {
                                    triggerSettingsHaptic()
                                    onSelectThemeMode(option.id)
                                },
                            contentAlignment = Alignment.Center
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
                                        if (LocalAuroraDynamicColors.current) MaterialTheme.colorScheme.primary
                                        else if (isDarkTheme) Color(0xFFDFC5FF) else AuroraRoyalViolet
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
                                        if (LocalAuroraDynamicColors.current) MaterialTheme.colorScheme.primary
                                        else if (isDarkTheme) Color(0xFFDFC5FF) else AuroraRoyalViolet
                                    } else {
                                        unselectedControlText
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val supportsDynamicColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                if (supportsDynamicColors) {
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = "Follow System Colors",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Uses Material You colors for background & buttons; keeps note colors",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FrostedAuroraSwitch(
                            checked = isFollowSystemColorsEnabled,
                            onCheckedChange = { enabled ->
                                triggerSettingsHaptic()
                                onSetFollowSystemColors(enabled)
                            },
                            enabled = true
                        )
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

                    FrostedAuroraSwitch(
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

                // Performance Mode (Battery Saver) row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Performance Mode",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Turns off frosted glass, blur, and glow effects to save battery",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }

                    FrostedAuroraSwitch(
                        checked = isPerformanceModeEnabled,
                        onCheckedChange = { enabled ->
                            onSetPerformanceMode(enabled)
                            if (isHapticsEnabled) {
                                HapticHelper.triggerHaptic(view = view, context = context, enabled = true, durationMs = 25L)
                            }
                            Toast.makeText(
                                context,
                                if (enabled) "Performance mode enabled" else "Performance mode disabled",
                                Toast.LENGTH_SHORT
                            ).show()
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

                    FrostedAuroraSwitch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { targetState ->
                            triggerSettingsHaptic()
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

                            val checkEnabled = !isScanningUpdate && !isDownloadingUpdate
                            Box(
                                modifier = Modifier
                                    .alpha(if (checkEnabled) 1f else 0.6f)
                                    .frostedAuroraSurface(
                                        shape = RoundedCornerShape(10.dp),
                                        variant = FrostedGlassVariant.NEUTRAL,
                                        borderWidth = 0.85.dp
                                    )
                                    .clickable(enabled = checkEnabled) {
                                        triggerSettingsHaptic()
                                        scanAndAutoPullUpdate()
                                    }
                                    .padding(horizontal = 13.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isScanningUpdate) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            color = primaryAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Checking...", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = primaryAccent)
                                    }
                                } else {
                                    Text(
                                        "Check",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = softAccent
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
                                color = primaryAccent.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Update available: v${res.latestVersion}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryAccent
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
                                                color = primaryAccent
                                            )
                                            Text(
                                                text = "$downloadProgress%",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryAccent
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { downloadProgress / 100f },
                                            modifier = Modifier.fillMaxWidth().height(5.dp),
                                            color = primaryAccent,
                                            trackColor = primaryAccent.copy(alpha = 0.2f)
                                        )
                                    } else {
                                        val readyApk = downloadedApkFile
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (readyApk != null && readyApk.exists()) {
                                            Button(
                                                onClick = {
                                                    triggerSettingsHaptic()
                                                    startApkInstall(readyApk)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Install & Update Now", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    triggerSettingsHaptic()
                                                    triggerPullAndSelfUpdate(res)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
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

        // 4. Backup & Restore (Flat rows, ALL rows have leading icons for strict parity)
        item(key = "settings_backup_restore") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "BACKUP",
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
                        .alpha(if (hasExportableNotes) 1f else 0.5f)
                        .clickable(enabled = hasExportableNotes) {
                            triggerSettingsHaptic()
                            backupStatusMsg = null
                            exportErrorMsg = null
                            encryptBackupExport = true
                            recommendedExportPassphrase = BackupManager.generateRecommendedPassphrase()
                            exportedPassphraseValue = null
                            showExportBackupDialog = true
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FrostedAuroraIconBadge(
                            icon = Icons.Default.Download,
                            tint = softAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Export Backup",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (hasExportableNotes) {
                                    "Save all notes as JSON or encrypted backup file"
                                } else {
                                    "Create a note first to export a backup"
                                },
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
                            triggerSettingsHaptic()
                            backupStatusMsg = null
                            importDocLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FrostedAuroraIconBadge(
                            icon = Icons.Default.Upload,
                            tint = softAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Import Backup",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Merge or restore from a saved backup file",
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

                HorizontalDivider(color = dividerColor.copy(alpha = 0.8f))

                backupStatusMsg?.let { status ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = softAccent,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // 5. Help (Flat rows, ALL rows have leading icons for strict parity)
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
                        .clickable {
                            triggerSettingsHaptic()
                            onOpenWelcomeTour()
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FrostedAuroraIconBadge(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            tint = softAccent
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
                        .clickable {
                            triggerSettingsHaptic()
                            onOpenWhatsNew()
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FrostedAuroraIconBadge(
                            icon = Icons.Default.History,
                            tint = softAccent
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
                            triggerSettingsHaptic()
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
                        FrostedAuroraIconBadge(
                            icon = Icons.AutoMirrored.Filled.Send,
                            tint = softAccent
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
                        FrostedAuroraIconBadge(
                            icon = Icons.Default.Warning,
                            tint = AuroraDangerRed,
                            isDanger = true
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
                                onClick = {
                                    triggerSettingsHaptic(28L)
                                    showWipeConfirmDialog = true
                                },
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
