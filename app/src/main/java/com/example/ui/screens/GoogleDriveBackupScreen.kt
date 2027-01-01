package com.example.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreRepository
import com.example.data.toEnglishDigits
import com.example.data.todayIso
import com.example.drive.DriveAuthOutcome
import com.example.drive.DriveBackupFile
import com.example.drive.GoogleDriveManager
import com.example.drive.GoogleDriveScheduler
import com.example.drive.safeDeviceLabel
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.RedDanger
import kotlinx.coroutines.launch
import java.util.Locale

private val DrivePrimaryBlue = Color(0xFF0A4E91)
private val DriveDarkRed = Color(0xFF9E1F24)
private val DriveAmber = Color(0xFFE69100)
private val DriveSoftBlueBg = Color(0xFFEDF4FC)
private val DriveSoftBlueBorder = Color(0xFFC3DAEF)
private val DriveSoftGreenBg = Color(0xFFEAF7EE)

private enum class PendingDriveAction {
    CONNECT, SCAN, UPLOAD_DATA, UPLOAD_IMAGES, RESTORE_LATEST, RESTORE_FILE, OPEN_LIST, CLEANUP_OLD
}

@Composable
fun GoogleDriveBackupScreen(
    onExportLocal: () -> Unit,
    onImportLocal: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store by StoreRepository.store.collectAsState()
    val s = store.settings

    // Auto-saved directly to StoreRepository on every change
    val folderName = GoogleDriveManager.DEFAULT_FOLDER_NAME
    var backupPrefix by remember { mutableStateOf(s.gdriveBackupPrefix.ifBlank { GoogleDriveManager.DEFAULT_BACKUP_PREFIX }) }
    val backupOnExit = s.gdriveBackupOnExit
    val repeatExitPrompt = s.gdriveRepeatExitPrompt
    val dataEnabled = s.gdriveDataEnabled
    val dataSchedule = s.gdriveSchedule.ifBlank { "6h" }
    val dataHour = s.gdriveDataTimeHour
    val dataMinute = s.gdriveDataTimeMinute
    val imagesEnabled = s.gdriveImagesEnabled
    val imagesSchedule = s.gdriveImagesSchedule.ifBlank { "daily" }
    val imagesHour = s.gdriveImagesTimeHour
    val imagesMinute = s.gdriveImagesTimeMinute
    val wifiOnly = s.gdriveWifiOnly
    val chargingOnly = s.gdriveImagesChargingOnly

    fun applyDriveSetting(reschedule: Boolean = false, block: (com.example.data.StoreSettings) -> Unit) {
        StoreRepository.update { st ->
            block(st.settings)
            st.settings.gdriveRyhMigrationDone = true
            st.settings.gdriveNextScheduledAt = if (st.settings.gdriveDataEnabled && st.settings.gdriveConnected) {
                GoogleDriveScheduler.nextScheduledLabel(
                    st.settings.gdriveSchedule.ifBlank { "6h" },
                    st.settings.gdriveDataTimeHour,
                    st.settings.gdriveDataTimeMinute
                )
            } else ""
            st.settings.gdriveImagesNextScheduledAt = if (st.settings.gdriveImagesEnabled && st.settings.gdriveConnected) {
                GoogleDriveScheduler.nextScheduledLabel(
                    st.settings.gdriveImagesSchedule.ifBlank { "daily" },
                    st.settings.gdriveImagesTimeHour,
                    st.settings.gdriveImagesTimeMinute
                )
            } else ""
        }
        if (reschedule) {
            GoogleDriveScheduler.applySchedules(context, StoreRepository.store.value.settings)
        }
    }

    // Runtime Drive state
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var remoteFiles by remember { mutableStateOf<List<DriveBackupFile>>(emptyList()) }
    var showBackupListDialog by remember { mutableStateOf(false) }
    var confirmRestoreFile by remember { mutableStateOf<DriveBackupFile?>(null) }
    var pendingRestoreFile by remember { mutableStateOf<DriveBackupFile?>(null) }
    var confirmCleanupDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingDriveAction?>(null) }
    var pendingTargetEmail by remember { mutableStateOf<String?>(null) }
    var lastError by remember { mutableStateOf<String?>(null) }
    var useLegacyPicker by remember { mutableStateOf(false) }

    val ignoringBattery = remember {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    val executeWithToken: (PendingDriveAction, String) -> Unit = { action, token ->
        scope.launch {
            lastError = null
            val activeFolder = folderName.trim().ifBlank { GoogleDriveManager.DEFAULT_FOLDER_NAME }
            val activePrefix = backupPrefix.trim().ifBlank { GoogleDriveManager.DEFAULT_BACKUP_PREFIX }
            val devLabel = safeDeviceLabel(context, s.deviceId)
            when (action) {
                PendingDriveAction.CONNECT -> {
                    busyMessage = "جاري جلب بيانات الحساب والنسخ..."
                    val fallback = pendingTargetEmail?.takeIf { it.isNotBlank() } ?: s.gdriveEmail.takeIf { it.isNotBlank() }
                    GoogleDriveManager.fetchUserEmail(token, fallbackEmail = fallback).onSuccess { email ->
                        pendingTargetEmail = null
                        StoreRepository.update {
                            it.settings.gdriveConnected = true
                            it.settings.gdriveEmail = email
                            it.settings.gdriveFolderName = activeFolder
                            it.settings.gdriveBackupPrefix = activePrefix
                            it.settings.gdriveRyhMigrationDone = true
                        }
                        GoogleDriveManager.listBackups(token, activeFolder).onSuccess { files ->
                            remoteFiles = files
                        }.onFailure { listErr ->
                            lastError = listErr.message
                        }
                        GoogleDriveScheduler.applySchedules(context, StoreRepository.store.value.settings)
                        StoreRepository.showToast("تم ربط حساب Google Drive بنجاح")
                    }.onFailure {
                        lastError = it.message
                        StoreRepository.showToast(it.message ?: "تعذر قراءة بيانات الحساب")
                    }
                    busyMessage = null
                }
                PendingDriveAction.SCAN -> {
                    busyMessage = "جاري البحث عن النسخ الاحتياطية..."
                    GoogleDriveManager.listBackups(token, activeFolder).onSuccess { files ->
                        remoteFiles = files
                        val count = files.count { it.kind == "data" }
                        StoreRepository.showToast("تم تحديث القائمة ($count نسخة بيانات)")
                    }.onFailure {
                        lastError = it.message
                        StoreRepository.showToast(it.message ?: "تعذر جلب القائمة")
                    }
                    busyMessage = null
                }
                PendingDriveAction.UPLOAD_DATA -> {
                    busyMessage = "جاري رفع نسخة البيانات إلى Google Drive..."
                    GoogleDriveManager.uploadDataBackup(context, token, activeFolder, activePrefix, devLabel)
                        .onSuccess { uploaded ->
                            StoreRepository.update {
                                it.settings.gdriveNextScheduledAt = GoogleDriveScheduler.nextScheduledLabel(
                                    dataSchedule, dataHour, dataMinute
                                )
                            }
                            GoogleDriveManager.listBackups(token, activeFolder).onSuccess { remoteFiles = it }
                            StoreRepository.showToast("تم رفع النسخة: ${uploaded.name}")
                        }.onFailure {
                            lastError = it.message
                            StoreRepository.showToast(it.message ?: "فشل رفع النسخة")
                        }
                    busyMessage = null
                }
                PendingDriveAction.UPLOAD_IMAGES -> {
                    busyMessage = "جاري رفع نسخة الصور والشعارات..."
                    GoogleDriveManager.uploadImagesBackup(context, token, activeFolder, activePrefix, devLabel)
                        .onSuccess { uploaded ->
                            StoreRepository.update {
                                it.settings.gdriveImagesNextScheduledAt = GoogleDriveScheduler.nextScheduledLabel(
                                    imagesSchedule, imagesHour, imagesMinute
                                )
                            }
                            GoogleDriveManager.listBackups(token, activeFolder).onSuccess { remoteFiles = it }
                            StoreRepository.showToast("تم رفع الصور والشعارات: ${uploaded.name}")
                        }.onFailure {
                            lastError = it.message
                            StoreRepository.showToast(it.message ?: "فشل رفع الصور")
                        }
                    busyMessage = null
                }
                PendingDriveAction.RESTORE_LATEST -> {
                    busyMessage = "جاري فحص آخر نسخة على Google Drive..."
                    GoogleDriveManager.listBackups(token, activeFolder).onSuccess { files ->
                        remoteFiles = files
                        val newest = files.firstOrNull { it.kind == "data" }
                        if (newest == null) {
                            StoreRepository.showToast("لا توجد نسخ بيانات في مجلد $activeFolder بعد.")
                        } else {
                            confirmRestoreFile = newest
                        }
                    }.onFailure {
                        lastError = it.message
                        StoreRepository.showToast(it.message ?: "تعذر الاتصال بـ Google Drive")
                    }
                    busyMessage = null
                }
                PendingDriveAction.RESTORE_FILE -> {
                    val target = pendingRestoreFile
                    pendingRestoreFile = null
                    if (target == null) {
                        StoreRepository.showToast("اختر نسخة صالحة للاستعادة.")
                    } else {
                        busyMessage = "جاري تنزيل واستعادة ${target.name}..."
                        GoogleDriveManager.restoreFromDriveFile(token, target)
                            .onSuccess {
                                StoreRepository.showToast("تمت استعادة النسخة من Google Drive بنجاح")
                            }.onFailure {
                                lastError = it.message
                                StoreRepository.showToast(it.message ?: "تعذر الاستعادة")
                            }
                    }
                    busyMessage = null
                }
                PendingDriveAction.OPEN_LIST -> {
                    busyMessage = "جاري جلب جميع النسخ من Google Drive..."
                    GoogleDriveManager.listBackups(token, activeFolder).onSuccess { files ->
                        remoteFiles = files
                        showBackupListDialog = true
                    }.onFailure {
                        lastError = it.message
                        StoreRepository.showToast(it.message ?: "تعذر جلب النسخ")
                    }
                    busyMessage = null
                }
                PendingDriveAction.CLEANUP_OLD -> {
                    busyMessage = "جاري نقل النسخ الأقدم من 6 أشهر إلى سلة المهملات..."
                    GoogleDriveManager.trashBackupsOlderThanSixMonths(token, activeFolder)
                        .onSuccess { trashed ->
                            GoogleDriveManager.listBackups(token, activeFolder).onSuccess { remoteFiles = it }
                            StoreRepository.showToast(
                                if (trashed > 0) "تم نقل $trashed نسخة قديمة إلى سلة المهملات."
                                else "لا توجد نسخ أقدم من 6 أشهر لنقلها."
                            )
                        }.onFailure {
                            lastError = it.message
                            StoreRepository.showToast(it.message ?: "تعذر تنظيف النسخ القديمة")
                        }
                    busyMessage = null
                }
            }
        }
    }

    val legacyConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val action = pendingAction ?: PendingDriveAction.CONNECT
        val email = pendingTargetEmail?.trim().orEmpty()
        pendingAction = null
        if (result.resultCode == Activity.RESULT_OK && email.isNotBlank()) {
            scope.launch {
                busyMessage = "جاري إتمام الربط عبر الطريقة البديلة..."
                when (val outcome = GoogleDriveManager.requestLegacyToken(context, email)) {
                    is DriveAuthOutcome.Authorized -> {
                        busyMessage = null
                        executeWithToken(action, outcome.accessToken)
                    }
                    is DriveAuthOutcome.Error -> {
                        busyMessage = null
                        lastError = outcome.message
                        StoreRepository.showToast(outcome.message)
                    }
                    else -> {
                        busyMessage = null
                        val msg = "لم تكتمل الموافقة على صلاحية Google Drive."
                        lastError = msg
                        StoreRepository.showToast(msg)
                    }
                }
            }
        } else {
            val msg = GoogleDriveManager.inspectCancelledResult(context, result.data, result.resultCode)
            lastError = msg
            StoreRepository.showToast("لم يكتمل الربط بالطريقة البديلة.")
        }
    }

    fun runLegacyConnect(email: String, action: PendingDriveAction = PendingDriveAction.CONNECT) {
        scope.launch {
            lastError = null
            pendingTargetEmail = email
            busyMessage = "جاري التحقق من صلاحية Drive..."
            when (val outcome = GoogleDriveManager.requestLegacyToken(context, email)) {
                is DriveAuthOutcome.Authorized -> {
                    busyMessage = null
                    executeWithToken(action, outcome.accessToken)
                }
                is DriveAuthOutcome.NeedsLegacyConsent -> {
                    busyMessage = null
                    pendingAction = action
                    legacyConsentLauncher.launch(outcome.intent)
                }
                is DriveAuthOutcome.Error -> {
                    busyMessage = null
                    lastError = outcome.message
                    StoreRepository.showToast(outcome.message)
                }
                else -> {
                    busyMessage = null
                }
            }
        }
    }

    val consentLauncherHolder = remember { mutableStateOf<androidx.activity.result.ActivityResultLauncher<IntentSenderRequest>?>(null) }
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingAction ?: PendingDriveAction.CONNECT
        pendingAction = null
        if (result.resultCode == Activity.RESULT_OK) {
            when (val outcome = GoogleDriveManager.extractOutcomeFromResult(context, result.data)) {
                is DriveAuthOutcome.Authorized -> executeWithToken(action, outcome.accessToken)
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingAction = action
                    consentLauncherHolder.value?.launch(IntentSenderRequest.Builder(outcome.pendingIntent).build())
                }
                is DriveAuthOutcome.Error -> {
                    lastError = outcome.message
                    StoreRepository.showToast(outcome.message)
                }
                else -> Unit
            }
        } else {
            pendingRestoreFile = null
            val diag = GoogleDriveManager.inspectCancelledResult(context, result.data, result.resultCode)
            lastError = diag
            StoreRepository.showToast("تم إلغاء عملية الربط (${result.resultCode}).")
        }
    }
    SideEffect { consentLauncherHolder.value = consentLauncher }

    fun runAuthorized(
        action: PendingDriveAction,
        forceFreshConsent: Boolean = false,
        targetEmail: String? = null
    ) {
        scope.launch {
            if (forceFreshConsent) {
                GoogleDriveManager.clearCachedToken(context)
            } else {
                GoogleDriveManager.currentAccessToken()?.let { existing ->
                    executeWithToken(action, existing)
                    return@launch
                }
            }
            // Avoid pinning a stale saved email during a fresh connect flow
            val effectiveEmail = when {
                !targetEmail.isNullOrBlank() -> targetEmail
                forceFreshConsent && !pendingTargetEmail.isNullOrBlank() -> pendingTargetEmail
                forceFreshConsent -> null
                else -> pendingTargetEmail ?: s.gdriveEmail.takeIf { it.isNotBlank() }
            }
            lastError = null
            busyMessage = "جاري التواصل مع Google..."
            when (val auth = GoogleDriveManager.requestAuthorization(context, effectiveEmail)) {
                is DriveAuthOutcome.Authorized -> {
                    busyMessage = null
                    executeWithToken(action, auth.accessToken)
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    busyMessage = null
                    pendingAction = action
                    consentLauncher.launch(IntentSenderRequest.Builder(auth.pendingIntent).build())
                }
                is DriveAuthOutcome.NeedsLegacyConsent -> {
                    busyMessage = null
                    pendingAction = action
                    legacyConsentLauncher.launch(auth.intent)
                }
                is DriveAuthOutcome.Error -> {
                    busyMessage = null
                    pendingTargetEmail = null
                    pendingRestoreFile = null
                    lastError = auth.message
                    StoreRepository.showToast(auth.message)
                }
            }
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val legacy = useLegacyPicker
        useLegacyPicker = false
        if (result.resultCode == Activity.RESULT_OK) {
            val chosenEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!chosenEmail.isNullOrBlank()) {
                pendingTargetEmail = chosenEmail
                if (legacy) {
                    runLegacyConnect(chosenEmail)
                } else {
                    runAuthorized(PendingDriveAction.CONNECT, forceFreshConsent = true, targetEmail = chosenEmail)
                }
            } else {
                runAuthorized(PendingDriveAction.CONNECT, forceFreshConsent = true)
            }
        } else {
            StoreRepository.showToast("تم إلغاء اختيار الحساب.")
        }
    }

    fun launchAccountChooser(legacyFallback: Boolean = false) {
        useLegacyPicker = legacyFallback
        runCatching {
            val intent = GoogleDriveManager.createChooseAccountIntent(s.gdriveEmail.takeIf { it.isNotBlank() })
            accountPickerLauncher.launch(intent)
        }.onFailure {
            useLegacyPicker = false
            runAuthorized(PendingDriveAction.CONNECT, forceFreshConsent = true)
        }
    }

    // Automatically refresh remote backup count once connected and token is live
    LaunchedEffect(s.gdriveConnected) {
        if (s.gdriveConnected && GoogleDriveManager.currentAccessToken() != null && remoteFiles.isEmpty()) {
            GoogleDriveManager.listBackups(GoogleDriveManager.currentAccessToken()!!, folderName)
                .onSuccess { remoteFiles = it }
        }
    }

    val dataBackupsCount = remoteFiles.count { it.kind == "data" }.takeIf { remoteFiles.isNotEmpty() }
        ?: s.gdriveLastRemoteBackupCount
    val latestDataBackupName = remoteFiles.firstOrNull { it.kind == "data" }?.name
        ?: s.gdriveLastRemoteBackupName

    fun openTimePicker(hour: Int, minute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(h, m) }, hour, minute, false).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F6FA))
    ) {
        // Blue header matching screenshots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DrivePrimaryBlue)
                .statusBarsPadding()
                .heightIn(min = 58.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("gdrive_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            Text(
                text = "إعدادات النسخ الاحتياطي",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            if (s.gdriveConnected) {
                IconButton(
                    onClick = { runAuthorized(PendingDriveAction.SCAN) },
                    modifier = Modifier.testTag("gdrive_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث النسخ", tint = Color.White)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Busy progress banner
            if (busyMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DriveSoftBlueBg,
                    border = BorderStroke(1.dp, DriveSoftBlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = DrivePrimaryBlue)
                        Text(busyMessage.orEmpty(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DrivePrimaryBlue)
                    }
                }
            }

            lastError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RedDanger.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = RedDanger, modifier = Modifier.size(20.dp))
                            Text(err, fontSize = 12.sp, color = RedDanger, modifier = Modifier.weight(1f))
                        }
                        if (!s.gdriveConnected) {
                            OutlinedButton(
                                onClick = { launchAccountChooser(legacyFallback = true) },
                                enabled = busyMessage == null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("gdrive_legacy_connect_button"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DrivePrimaryBlue.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp), tint = DrivePrimaryBlue)
                                Spacer(Modifier.width(6.dp))
                                Text("الطريقة البديلة (اختيار الحساب يدوياً)", color = DrivePrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // ===== Card 1: Google Drive Account & Multi-Device Sync =====
            DriveSectionCard(title = "حساب جوجل درايف") {
                if (s.gdriveConnected && s.gdriveEmail.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DriveSoftGreenBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GreenSuccess, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "تم الربط بحساب Google Drive",
                                    color = Color(0xFF1B5E20),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = s.gdriveEmail,
                                color = Color(0xFF1B5E20),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "يدعم الربط المتزامن على أكثر من هاتف عبر مجلد $folderName",
                                color = Color(0xFF2E7D32),
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Multi-device Sync & Restore Banner (matching user screenshot)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DriveSoftBlueBg,
                        border = BorderStroke(1.2.dp, DriveSoftBlueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Devices,
                                    contentDescription = null,
                                    tint = DrivePrimaryBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (dataBackupsCount > 0) {
                                        "تم العثور على $dataBackupsCount نسخة احتياطية من أجهزتك المرتبطة في مجلد $folderName"
                                    } else {
                                        "المزامنة جاهزة عبر مجلد $folderName (اضغط تحديث للتحقق من نسخ الأجهزة)"
                                    },
                                    color = Color(0xFF12355B),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Button(
                                onClick = { runAuthorized(PendingDriveAction.RESTORE_LATEST) },
                                enabled = busyMessage == null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("gdrive_sync_restore_latest_button"),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = DrivePrimaryBlue)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (latestDataBackupName.isNotBlank()) {
                                        "مزامنة واستعادة آخر نسخة ($latestDataBackupName)"
                                    } else {
                                        "مزامنة واستعادة آخر نسخة من Drive"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            TextButton(
                                onClick = { runAuthorized(PendingDriveAction.OPEN_LIST) },
                                enabled = busyMessage == null,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .heightIn(min = 48.dp)
                                    .testTag("gdrive_view_all_backups_button")
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("عرض جميع النسخ للاستعادة بين الأجهزة", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { launchAccountChooser() },
                            enabled = busyMessage == null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gdrive_switch_account_button"),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DriveDarkRed)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تغيير الحساب", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    GoogleDriveManager.clearCachedToken(context)
                                    remoteFiles = emptyList()
                                    pendingTargetEmail = null
                                    StoreRepository.update {
                                        it.settings.gdriveConnected = false
                                        it.settings.gdriveEmail = ""
                                    }
                                    GoogleDriveScheduler.applySchedules(context, StoreRepository.store.value.settings)
                                    StoreRepository.showToast("تم تسجيل الخروج من Google Drive")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gdrive_sign_out_button"),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.2.dp, DriveDarkRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DriveDarkRed)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تسجيل الخروج", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                } else {
                    Text(
                        text = "اربط حساب Google Drive لرفع نسخك الاحتياطية تلقائياً إلى مجلد $folderName ومزامنتها واستعادتها بين أجهزتك.",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { runAuthorized(PendingDriveAction.CONNECT, forceFreshConsent = true) },
                        enabled = busyMessage == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gdrive_connect_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DrivePrimaryBlue)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ربط حساب Google Drive", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // ===== Card 2: Exit Backup & Naming =====
            DriveSectionCard(title = "النسخ عند الخروج والنسخ اليومي") {
                DriveSwitchRow("النسخ الاحتياطي عند الخروج (التنبيه ورفع $folderName)", backupOnExit) { v ->
                    applyDriveSetting { it.gdriveBackupOnExit = v }
                }
                DriveSwitchRow("تكرار تنبيه النسخ عند كل إغلاق", repeatExitPrompt) { v ->
                    applyDriveSetting { it.gdriveRepeatExitPrompt = v }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEDF4FC),
                    border = BorderStroke(1.dp, Color(0xFFC3DAEF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("مجلد النسخ الاحتياطي التلقائي (ثابت ولا يمكن تعديله)", fontSize = 11.sp, color = Color(0xFF0A4E91), fontWeight = FontWeight.SemiBold)
                        Text("RYH", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A4E91))
                    }
                }
                OutlinedTextField(
                    value = backupPrefix,
                    onValueChange = { v ->
                        val cleaned = v.toEnglishDigits()
                        backupPrefix = cleaned
                        if (cleaned.trim().isNotBlank()) {
                            applyDriveSetting { it.gdriveBackupPrefix = cleaned.trim() }
                        }
                    },
                    label = { Text("بداية اسم النسخة الاحتياطية") },
                    placeholder = { Text("مثال: RYH") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gdrive_prefix_input")
                )
            }

            // ===== Card 3: Battery / Background Status =====
            DriveSectionCard(title = "⚡ حالة العمل في الخلفية وتوفير البطارية") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (ignoringBattery) DriveSoftGreenBg else Color(0xFFFFF8E1),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ignoringBattery) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (ignoringBattery) GreenSuccess else DriveAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (ignoringBattery) {
                                "مسموح بالعمل في الخلفية دون قيود (حالة ممتازة للجدولة التلقائية)"
                            } else {
                                "قد يُقيّد توفير البطارية النسخ التلقائي. يمكنك السماح بالعمل دون قيود من الإعدادات."
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ignoringBattery) Color(0xFF1B5E20) else Color(0xFF795500),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!ignoringBattery) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("فتح إعدادات تحسين البطارية", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ===== Card 4: Data Backup Schedule =====
            DriveSectionCard(
                title = "📊 نسخ احتياطي للبيانات",
                trailing = {
                    Switch(
                        checked = dataEnabled,
                        onCheckedChange = { v -> applyDriveSetting(reschedule = true) { it.gdriveDataEnabled = v } },
                        colors = SwitchDefaults.colors(checkedTrackColor = DriveAmber)
                    )
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF6F8FB),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "الموعد التالي: ${if (dataEnabled && s.gdriveConnected) s.gdriveNextScheduledAt.ifBlank { GoogleDriveScheduler.nextScheduledLabel(dataSchedule, dataHour, dataMinute) } else "غير مجدول"}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "آخر نسخة ناجحة: ${s.gdriveLastSuccessAt.ifBlank { "لا يوجد بعد" }}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "آخر محاولة: ${s.gdriveLastAttemptStatus.ifBlank { "لم تُنفّذ بعد" }}",
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            color = if (s.gdriveLastAttemptStatus.startsWith("نجحت")) GreenSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("تكرار النسخ الاحتياطي للبيانات", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                DriveSegmentedOptions(
                    options = listOf("6h" to "كل 6 ساعات", "12h" to "كل 12 ساعة", "daily" to "يومي", "weekly" to "أسبوعي"),
                    selected = dataSchedule,
                    onSelect = { v -> applyDriveSetting(reschedule = true) { it.gdriveSchedule = v } }
                )

                DriveTimePickerBox(
                    label = "وقت نسخ قاعدة البيانات: ${GoogleDriveScheduler.formatTimeArabic(dataHour, dataMinute)}",
                    onClick = {
                        openTimePicker(dataHour, dataMinute) { h, m ->
                            applyDriveSetting(reschedule = true) {
                                it.gdriveDataTimeHour = h
                                it.gdriveDataTimeMinute = m
                            }
                        }
                    }
                )

                Button(
                    onClick = { runAuthorized(PendingDriveAction.UPLOAD_DATA) },
                    enabled = busyMessage == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gdrive_backup_data_now_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DriveDarkRed)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("نسخ احتياطي الآن (مجلد $folderName)", fontWeight = FontWeight.ExtraBold)
                }
            }

            // ===== Card 5: App Media / Images Backup =====
            DriveSectionCard(
                title = "📸 نسخ احتياطي للصور والشعارات",
                trailing = {
                    Switch(
                        checked = imagesEnabled,
                        onCheckedChange = { v -> applyDriveSetting(reschedule = true) { it.gdriveImagesEnabled = v } },
                        colors = SwitchDefaults.colors(checkedTrackColor = DriveAmber)
                    )
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF6F8FB),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "الموعد التالي: ${if (imagesEnabled && s.gdriveConnected) s.gdriveImagesNextScheduledAt.ifBlank { GoogleDriveScheduler.nextScheduledLabel(imagesSchedule, imagesHour, imagesMinute) } else "غير مجدول"}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "آخر نسخة ناجحة: ${s.gdriveImagesLastSuccessAt.ifBlank { "لا يوجد بعد" }}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text("تكرار النسخ الاحتياطي للصور", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                DriveSegmentedOptions(
                    options = listOf("daily" to "يومي", "weekly" to "أسبوعي", "monthly" to "شهري"),
                    selected = imagesSchedule,
                    onSelect = { v -> applyDriveSetting(reschedule = true) { it.gdriveImagesSchedule = v } }
                )
                DriveTimePickerBox(
                    label = "وقت نسخ الشعار والتوقيع والختم: ${GoogleDriveScheduler.formatTimeArabic(imagesHour, imagesMinute)}",
                    onClick = {
                        openTimePicker(imagesHour, imagesMinute) { h, m ->
                            applyDriveSetting(reschedule = true) {
                                it.gdriveImagesTimeHour = h
                                it.gdriveImagesTimeMinute = m
                            }
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        applyDriveSetting(reschedule = true) { it.gdriveWifiOnly = !wifiOnly }
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = wifiOnly, onCheckedChange = { v -> applyDriveSetting(reschedule = true) { it.gdriveWifiOnly = v } })
                    Text("WiFi فقط", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        applyDriveSetting(reschedule = true) { it.gdriveImagesChargingOnly = !chargingOnly }
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = chargingOnly, onCheckedChange = { v -> applyDriveSetting(reschedule = true) { it.gdriveImagesChargingOnly = v } })
                    Text("أثناء الشحن فقط", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { runAuthorized(PendingDriveAction.UPLOAD_IMAGES) },
                    enabled = busyMessage == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gdrive_backup_images_now_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DrivePrimaryBlue)
                ) {
                    Text("نسخ الصور الآن", fontWeight = FontWeight.ExtraBold)
                }
            }

            // ===== Card 6: Google Drive Storage Cleanup =====
            DriveSectionCard(title = "المساحة على Google Drive") {
                Text(
                    text = "ينقل نسخ القاعدة والصور الأقدم من 6 أشهر إلى سلة المهملات في Google Drive لتوفير المساحة. تبقى أحدث نسخة من كل نوع دائماً، ويُطلب تأكيدك قبل أي نقل.",
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { confirmCleanupDialog = true },
                    enabled = busyMessage == null && s.gdriveConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gdrive_cleanup_old_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حذف النسخ القديمة", fontWeight = FontWeight.ExtraBold)
                }
            }

            // ===== Card 7: Backup History =====
            if (store.backupHistory.isNotEmpty()) {
                DriveSectionCard(title = "سجل النسخ الاحتياطي (${store.backupHistory.size})") {
                    store.backupHistory.take(15).forEach { entry ->
                        val sizeKb = (entry.sizeBytes / 1024L).coerceAtLeast(1L)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFFBE6),
                            border = BorderStroke(1.dp, Color(0xFFEBD994)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.label.ifBlank { "نسخة احتياطية" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF3E3100),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$sizeKb KB • ${entry.date}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF6D5A18)
                                )
                            }
                        }
                    }
                }
            }

            // Local backup quick fallback
            DriveSectionCard(title = "💾 نسخة احتياطية محلية على الهاتف") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportLocal,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("⬇️ حفظ محلي", maxLines = 1) }
                    OutlinedButton(
                        onClick = onImportLocal,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("♻️ استعادة محلية", maxLines = 1) }
                }
            }

            Text(
                text = "يُطبَّق أي تغيير في إعدادات النسخ الاحتياطي والجدولة فوراً ويُحفظ تلقائياً.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )

            // Tips box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE9EEF4),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("💡 إرشادات النسخ الاحتياطي السحابي:", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text("• النسخ الاحتياطي للبيانات يعمل تلقائياً عبر Google Drive على أي شبكة إنترنت متاحة.", fontSize = 11.5.sp, color = Color(0xFF455A64))
                    Text("• يمكنك استعادة أحدث نسخة من أي جهاز مرتبط بنفس حساب Google ومجلد النسخ.", fontSize = 11.5.sp, color = Color(0xFF455A64))
                    Text("• النسخ الاحتياطي للصور يحفظ شعار وتوقيع وختم التطبيق مع خيار WiFi فقط.", fontSize = 11.5.sp, color = Color(0xFF455A64))
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    // Dialog: All Backups List Across Devices
    if (showBackupListDialog) {
        AlertDialog(
            onDismissRequest = { showBackupListDialog = false },
            title = { Text("النسخ المتوفرة في مجلد $folderName", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (remoteFiles.isEmpty()) {
                        Text("لا توجد نسخ احتياطية في هذا المجلد بعد.")
                    } else {
                        remoteFiles.forEach { file ->
                            val sizeKb = (file.sizeBytes / 1024L).coerceAtLeast(1L)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (file.kind == "data") DriveSoftBlueBg else Color(0xFFFFF8E1),
                                border = BorderStroke(1.dp, DriveSoftBlueBorder),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showBackupListDialog = false
                                    confirmRestoreFile = file
                                }
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(file.name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = DrivePrimaryBlue)
                                    Text(
                                        "${if (file.kind == "data") "بيانات" else "صور وشعارات"} • $sizeKb KB • ${file.createdTime.take(16).replace("T", " ")}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (file.deviceId.isNotBlank()) {
                                        Text("الجهاز: ${file.deviceId}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupListDialog = false }) { Text("إغلاق") }
            }
        )
    }

    // Dialog: Confirm Restore
    confirmRestoreFile?.let { file ->
        AlertDialog(
            onDismissRequest = { confirmRestoreFile = null },
            title = { Text("تأكيد الاستعادة من Google Drive", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    if (file.kind == "data") {
                        "سيتم تنزيل واستعادة النسخة:\n${file.name}\nواستبدال البيانات المحلية الحالية بها. هل تريد المتابعة؟"
                    } else {
                        "سيتم استعادة الشعار والتوقيع والختم من النسخة:\n${file.name}\nهل تريد المتابعة؟"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRestoreFile = null
                        pendingRestoreFile = file
                        runAuthorized(PendingDriveAction.RESTORE_FILE)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DrivePrimaryBlue)
                ) { Text("استعادة الآن") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestoreFile = null }) { Text("إلغاء") }
            }
        )
    }

    // Dialog: Confirm Cleanup Older Than 6 Months
    if (confirmCleanupDialog) {
        AlertDialog(
            onDismissRequest = { confirmCleanupDialog = false },
            title = { Text("نقل النسخ القديمة لسلة المهملات", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("سيتم نقل جميع نسخ القاعدة والصور الأقدم من 6 أشهر داخل مجلد $folderName إلى سلة المهملات في Google Drive مع الاحتفاظ بأحدث نسخة من كل نوع.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCleanupDialog = false
                        runAuthorized(PendingDriveAction.CLEANUP_OLD)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("نعم، نقل القديمة") }
            },
            dismissButton = {
                TextButton(onClick = { confirmCleanupDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun DriveSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE0E6EE)),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = Color(0xFF1A2332))
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun DriveSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = DriveAmber)
        )
    }
}

@Composable
private fun DriveSegmentedOptions(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (key, label) ->
            val isSelected = key == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(key) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) DriveSoftBlueBg else Color(0xFFF6F8FB),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) DrivePrimaryBlue else Color(0xFFDDE4EE)
                )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) DrivePrimaryBlue else Color(0xFF455A64),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DriveTimePickerBox(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF6F8FB),
        border = BorderStroke(1.dp, Color(0xFFDDE4EE))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = DrivePrimaryBlue, modifier = Modifier.size(18.dp))
                Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DrivePrimaryBlue)
            }
            Text("اختيار الوقت", fontSize = 11.5.sp, color = DrivePrimaryBlue, fontWeight = FontWeight.SemiBold)
        }
    }
}
