package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StoreRepository
import com.example.licensing.LicenseRecord
import com.example.licensing.LicenseRepository
import com.example.ui.AndroidActions
import com.example.ui.theme.themeHeaderBrush

private data class LicenseVisualMeta(
    val statusTitle: String,
    val badgeText: String,
    val summaryLine: String,
    val modalTitle: String,
    val modalPill: String,
    val accent: Color,
    val containerBg: Color,
    val borderColor: Color,
    val icon: ImageVector
)

private fun resolveLicenseVisualMeta(
    status: String,
    endDateIso: String,
    maxCount: Int,
    usedCount: Int
): LicenseVisualMeta {
    val cleanStatus = status.trim().lowercase()
    val formattedEnd = LicenseRepository.formatDateDisplay(endDateIso)
    val trialLimit = if (maxCount > 0) maxCount else StoreRepository.DEFAULT_TRIAL_VOUCHER_LIMIT
    val remaining = maxOf(0, trialLimit - usedCount)
    val countText = if (maxCount <= 0 && cleanStatus == "active") {
        "عدد السندات مفتوح"
    } else {
        "السندات: $usedCount / $trialLimit (المتبقي: $remaining)"
    }
    val trialExhausted = (cleanStatus == "trial" || cleanStatus.isBlank()) && usedCount >= trialLimit

    return when {
        cleanStatus == "active" && (maxCount <= 0 || usedCount < maxCount) -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: مفعّل ✓",
            badgeText = "اشتراك سنوي",
            summaryLine = if (endDateIso.isNotBlank()) "صالح حتى تاريخ: $formattedEnd — $countText" else "الترخيص فعّال — $countText",
            modalTitle = "التطبيق مفعّل",
            modalPill = if (endDateIso.isNotBlank()) "صالح حتى $formattedEnd" else "مفعّل",
            accent = Color(0xFF168A49),
            containerBg = Color(0xFFEFFBF3),
            borderColor = Color(0xFF7CD49B),
            icon = Icons.Default.VerifiedUser
        )
        cleanStatus == "stopped" -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: موقوف",
            badgeText = "موقوف مؤقتاً",
            summaryLine = "تم إيقاف الترخيص من لوحة التحكم. تواصل مع الدعم لإعادة التفعيل.",
            modalTitle = "الحساب موقوف",
            modalPill = "موقوف",
            accent = Color(0xFFB33939),
            containerBg = Color(0xFFFFF2F2),
            borderColor = Color(0xFFEBA0A0),
            icon = Icons.Default.PauseCircle
        )
        cleanStatus == "blocked" -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: محظور",
            badgeText = "محظور",
            summaryLine = "تم حظر هذا الجهاز من لوحة التحكم. يرجى التواصل مع المطور.",
            modalTitle = "الجهاز محظور",
            modalPill = "محظور",
            accent = Color(0xFFB3261E),
            containerBg = Color(0xFFFFEEEE),
            borderColor = Color(0xFFE58C8C),
            icon = Icons.Default.Block
        )
        cleanStatus == "expired" || (cleanStatus == "active" && maxCount > 0 && usedCount >= maxCount) -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: منتهي الصلاحية",
            badgeText = "يتطلب تجديد",
            summaryLine = if (endDateIso.isNotBlank()) "انتهت الصلاحية بتاريخ: $formattedEnd — أرسل الكود للتجديد." else "تم استنفاد الحد المتاح من السندات ($trialLimit سند) — يرجى التجديد.",
            modalTitle = "انتهت صلاحية الاشتراك",
            modalPill = if (endDateIso.isNotBlank()) "انتهى $formattedEnd" else "منتهي",
            accent = Color(0xFFC2410C),
            containerBg = Color(0xFFFFF5EE),
            borderColor = Color(0xFFF2B694),
            icon = Icons.Default.Schedule
        )
        trialExhausted -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: انتهت الفترة التجريبية",
            badgeText = "وصلت للحد الأقصى",
            summaryLine = "استنفدت $trialLimit سند تجريبي ($usedCount / $trialLimit) — يرجى تفعيل التطبيق للمتابعة.",
            modalTitle = "انتهت الفترة التجريبية",
            modalPill = "$usedCount / $trialLimit سند",
            accent = Color(0xFFC2410C),
            containerBg = Color(0xFFFFF5EE),
            borderColor = Color(0xFFF2B694),
            icon = Icons.Default.Schedule
        )
        else -> LicenseVisualMeta(
            statusTitle = "حالة الحساب: تجريبي",
            badgeText = "فترة $trialLimit سند",
            summaryLine = if (endDateIso.isNotBlank()) "الفترة التجريبية حتى: $formattedEnd — $countText" else "الوضع التجريبي — $countText",
            modalTitle = "تفعيل التطبيق",
            modalPill = "$usedCount / $trialLimit سند",
            accent = Color(0xFFB45309),
            containerBg = Color(0xFFFFFBEB),
            borderColor = Color(0xFFF5C97B),
            icon = Icons.Default.Key
        )
    }
}

@Composable
fun ActivationSettingsScreen(
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val store by StoreRepository.store.collectAsState()
    val s = store.settings

    val deviceCode = remember(s.deviceId) {
        LicenseRepository.resolveDeviceCode(context, s.deviceId)
    }
    var signedInEmail by remember { mutableStateOf(LicenseRepository.currentUser()?.email.orEmpty()) }
    val usedCount = remember(s.trialVoucherCount, store.sales.size, store.operatingExpenses.size) {
        StoreRepository.currentVoucherCount(store)
    }
    var liveRecord by remember { mutableStateOf<LicenseRecord?>(null) }

    // Silent background check only — no Google Sign-In UI shown on this screen
    LaunchedEffect(Unit) {
        if (signedInEmail.isBlank()) {
            val user = LicenseRepository.trySilentGoogleSignIn(context)
            if (user != null) {
                signedInEmail = user.email.orEmpty()
            }
        }
    }

    LaunchedEffect(signedInEmail, deviceCode) {
        if (signedInEmail.isNotBlank()) {
            LicenseRepository.observeLicense(context, deviceCode).collect { rec ->
                liveRecord = rec
            }
        } else {
            liveRecord = null
        }
    }

    val effectiveStatus = liveRecord?.effectiveStatus() ?: s.licenseStatus.ifBlank {
        if (s.activated) "active" else "trial"
    }
    val effectiveEndDate = liveRecord?.endDate ?: s.licenseEndDate
    val effectiveMaxCount = liveRecord?.maxCount ?: s.licenseMaxCount
    val effectiveUsedCount = maxOf(liveRecord?.usedCount ?: 0, usedCount)
    val meta = resolveLicenseVisualMeta(
        status = effectiveStatus,
        endDateIso = effectiveEndDate,
        maxCount = effectiveMaxCount,
        usedCount = effectiveUsedCount
    )

    val displayLimit = if (effectiveMaxCount > 0) effectiveMaxCount else StoreRepository.DEFAULT_TRIAL_VOUCHER_LIMIT
    val remaining = maxOf(0, displayLimit - effectiveUsedCount)
    val storeDisplayName = s.store.trim().ifBlank { s.docDesign.nameAr.trim().ifBlank { "المتجر" } }
    val modelName = remember { LicenseRepository.deviceModelName() }
    val supportPhone = s.supportPhone.ifBlank { "967773544574" }
    val whatsappGreen = Color(0xFF0E7A4B)

    fun sendDeviceCodeViaWhatsApp() {
        val msg = buildString {
            append("السلام عليكم، أرجو تفعيل تطبيق الإداري الشامل للقات.\n")
            append("اسم المتجر: $storeDisplayName\n")
            append("طراز الجهاز: $modelName\n")
            append("كود التفعيل الخاص بجهازي:\n")
            append(deviceCode)
        }
        AndroidActions.openWhatsApp(context, supportPhone, msg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header matching the screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeHeaderBrush())
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .testTag("activation_back_button")
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع إلى الإعدادات",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "التفعيل والترخيص",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                )
                Text(
                    text = "الإعدادات",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: License & Trial Status matching screenshot
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "حالة الترخيص والتفعيل",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = meta.accent.copy(alpha = 0.14f)
                        ) {
                            val pillLabel = if (effectiveStatus == "trial" || effectiveStatus.isBlank()) {
                                if (remaining > 0) "فترة تجريبية ($remaining متبقية)" else "انتهت الفترة التجريبية"
                            } else {
                                meta.badgeText
                            }
                            Text(
                                text = pillLabel,
                                color = meta.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = "اسم المتجر: $storeDisplayName",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "طراز الجهاز: $modelName",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )

                    if (effectiveStatus != "active" || effectiveMaxCount > 0) {
                        val progress = (effectiveUsedCount.toFloat() / displayLimit.toFloat()).coerceIn(0f, 1f)
                        Text(
                            text = "عدد السندات التجريبية: $effectiveUsedCount مستخدمة من $displayLimit (المتبقي: $remaining)",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (remaining > 0) Color(0xFF0A4D8C) else meta.accent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = "تُحتسب جميع السندات: الجديدة، المنسوخة أو المنقولة بين الحسابات، والمحذوفة.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    } else {
                        Text(
                            text = meta.summaryLine,
                            color = meta.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }

            // Card 2: Device Code & WhatsApp Send only (no Google cloud sign-in card)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "كود الجهاز والتفعيل",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = deviceCode,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("activation_device_code")
                            )
                            IconButton(
                                onClick = { AndroidActions.copyText(context, "كود الجهاز", deviceCode) },
                                modifier = Modifier.testTag("activation_copy_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "نسخ كود الجهاز",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { sendDeviceCodeViaWhatsApp() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("activation_whatsapp_send_button"),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = whatsappGreen)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "إرسال كود الجهاز عبر واتساب",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActivationModalDialog(
    deviceCode: String,
    status: String,
    endDateIso: String,
    maxCount: Int,
    usedCount: Int,
    supportPhone: String,
    initialManualKey: String = "",
    isBusy: Boolean = false,
    statusMessage: String = "",
    statusIsError: Boolean = false,
    onVerifyClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var manualKey by remember(initialManualKey) { mutableStateOf(initialManualKey) }
    val meta = resolveLicenseVisualMeta(status, endDateIso, maxCount, usedCount)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 14.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Colored status header matching screenshot 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(meta.accent)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.modalTitle,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = meta.modalPill,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .testTag("activation_modal_close_button")
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق نافذة التفعيل", tint = Color.White)
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Inner status summary card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = meta.containerBg,
                        border = BorderStroke(1.dp, meta.borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(meta.icon, contentDescription = null, tint = meta.accent, modifier = Modifier.size(22.dp))
                                Text(
                                    text = meta.statusTitle,
                                    color = meta.accent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                            Text(
                                text = meta.summaryLine,
                                color = Color(0xFF2D3748),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 19.sp
                            )
                            if (status.trim().lowercase() != "active" || maxCount > 0) {
                                val displayLimit = if (maxCount > 0) maxCount else StoreRepository.DEFAULT_TRIAL_VOUCHER_LIMIT
                                val progress = (usedCount.toFloat() / displayLimit.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = meta.accent,
                                    trackColor = meta.accent.copy(alpha = 0.16f)
                                )
                                Text(
                                    text = "تُحتسب السندات الجديدة، المنسوخة أو المنقولة بين الحسابات، والمحذوفة.",
                                    color = Color(0xFF475569),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = "لتفعيل النسخة، انسخ كود التفعيل أدناه وأرسله للمطور عبر واتساب، ثم اضغط «تحقق الآن» أو أدخل رمز التفعيل اليدوي.",
                        color = Color(0xFF475569),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    // Device code box
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF3F6FA),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "كود التفعيل الخاص بجهازك",
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = deviceCode,
                                color = Color(0xFF0F172A),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Manual activation key input
                    OutlinedTextField(
                        value = manualKey,
                        onValueChange = { manualKey = it.trim() },
                        label = { Text("رمز التفعيل اليدوي (اختياري — اتركه فارغاً للتحقق السحابي)") },
                        placeholder = { Text("مثال: RYH-ABCD-1234") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activation_manual_key_input")
                    )

                    if (statusMessage.isNotBlank()) {
                        Text(
                            text = statusMessage,
                            color = if (statusIsError) Color(0xFFB3261E) else meta.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Copy + Verify row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { AndroidActions.copyText(context, "كود التفعيل", deviceCode) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("activation_modal_copy_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ الكود", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onVerifyClick(manualKey) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("activation_modal_verify_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = meta.accent)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("تحقق الآن", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Continue button
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("activation_modal_continue_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                    ) {
                        Text("متابعة والدخول للتطبيق", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }

                    // Features checklist matching screenshot 2
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "مميزات التفعيل",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color(0xFF1E293B)
                            )
                            FeatureCheckRow("عدد العمليات مفتوح طوال السنة")
                            FeatureCheckRow("بإمكانك تغيير الجوال بأي وقت تريد")
                            FeatureCheckRow("رسوم التفعيل 10 دولار سنوياً")
                        }
                    }

                    // WhatsApp activation button matching screenshot 2
                    Button(
                        onClick = {
                            val msg = buildString {
                                append("السلام عليكم، أرجو تفعيل تطبيق الإداري الشامل للقات.\n")
                                append("كود التفعيل الخاص بجهازي:\n")
                                append(deviceCode)
                                append("\nنوع الجهاز: ")
                                append(LicenseRepository.deviceModelName())
                            }
                            AndroidActions.openWhatsApp(context, supportPhone, msg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("activation_modal_whatsapp_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إرسال الكود عبر واتساب للتفعيل", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureCheckRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0xFFDCFCE7)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color(0xFF15803D),
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            color = Color(0xFF334155),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
