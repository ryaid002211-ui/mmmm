package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreRepository
import com.example.data.toEnglishDigits
import com.example.ui.screens.docdesigner.decodeBase64Image
import com.example.ui.screens.docdesigner.formatOneDec
import com.example.ui.screens.docdesigner.uriToBase64Png
import com.example.ui.theme.themeHeaderBrush
import kotlin.math.roundToInt

private val HEADER_FONT_OPTIONS = listOf(
    "Tajawal" to "خط رقم 1 (Tajawal)",
    "Arial" to "خط رقم 2 (Arial)",
    "Cairo" to "خط رقم 3 (Cairo)",
    "Tahoma" to "خط رقم 4 (Tahoma)",
    "Amiri" to "خط رقم 5 (Amiri)"
)

private val StepperMinusColor = Color(0xFFF5A623)

@Composable
fun PersonalProfileScreen(
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val store by StoreRepository.store.collectAsState()
    val s = store.settings
    val d = s.docDesign

    val nameAr = d.nameAr.ifBlank { s.store }
    val nameEn = d.nameEn
    val addressAr = d.addressAr.ifBlank { s.address }
    val addressEn = d.addressEn
    val contactsText = d.contactsText.ifBlank { s.phone }

    val useFullHeaderImage = d.useFullHeaderImage
    val logoBase64 = d.logoBase64
    val stampBase64 = d.stampBase64
    val signatureBase64 = d.signatureBase64

    val logoPrintSize = d.logoPrintSize
    val signaturePrintSize = d.signaturePrintSize
    val stampPrintSize = d.stampPrintSize

    val headerFont = d.headerFont.ifBlank { "Cairo" }
    val headerFontSizeDelta = d.headerFontSizeDelta
    val headerLineHeight = if (d.headerLineHeight > 0.0) d.headerLineHeight else 1.3

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uriToBase64Png(context, uri, 640)?.let { encoded ->
                StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(logoBase64 = encoded) }
            } ?: StoreRepository.showToast("تعذر قراءة صورة الشعار")
        }
    }
    val stampPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uriToBase64Png(context, uri, 480)?.let { encoded ->
                StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(stampBase64 = encoded) }
            } ?: StoreRepository.showToast("تعذر قراءة صورة الختم")
        }
    }
    val signPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uriToBase64Png(context, uri, 480)?.let { encoded ->
                StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(signatureBase64 = encoded) }
            } ?: StoreRepository.showToast("تعذر قراءة صورة التوقيع")
        }
    }

    val logoBmp = remember(logoBase64) { decodeBase64Image(logoBase64) }
    val stampBmp = remember(stampBase64) { decodeBase64Image(stampBase64) }
    val signBmp = remember(signatureBase64) { decodeBase64Image(signatureBase64) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor = primaryColor.copy(alpha = 0.55f)
    val cardBg = MaterialTheme.colorScheme.surface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header bar matching the reference "البيانات الشخصية" layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeHeaderBrush())
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("profile_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White
                )
            }
            Text(
                text = "البيانات الشخصية",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier.testTag("profile_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "خيارات",
                        tint = Color.White
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("إعادة ضبط الأحجام والمسافة") },
                        onClick = {
                            showOverflowMenu = false
                            StoreRepository.update { st ->
                                st.settings.docDesign = st.settings.docDesign.copy(
                                    logoPrintSize = 0.0,
                                    signaturePrintSize = 0.0,
                                    stampPrintSize = 0.0,
                                    headerFont = "Cairo",
                                    headerFontSizeDelta = 0.0,
                                    headerLineHeight = 1.3
                                )
                            }
                            StoreRepository.showToast("تمت إعادة ضبط الأحجام وحفظها تلقائياً")
                        }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "يُطبَّق أي تغيير مباشرة ويُحفظ تلقائياً",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                ProfileLabeledField(
                    label = "الإسم باللغة العربية",
                    value = nameAr,
                    onValueChange = { raw ->
                        val v = raw.toEnglishDigits()
                        StoreRepository.update { st ->
                            if (v.trim().isNotBlank()) st.settings.store = v.trim()
                            st.settings.docDesign = st.settings.docDesign.copy(nameAr = v)
                        }
                    },
                    borderColor = borderColor,
                    testTag = "profile_name_ar_input"
                )
                ProfileLabeledField(
                    label = "الإسم باللغة الإنجليزية",
                    value = nameEn,
                    onValueChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(nameEn = v) }
                    },
                    borderColor = borderColor,
                    textAlign = TextAlign.End,
                    testTag = "profile_name_en_input"
                )
                ProfileLabeledField(
                    label = "العنوان باللغة العربية",
                    value = addressAr,
                    onValueChange = { raw ->
                        val v = raw.toEnglishDigits()
                        StoreRepository.update { st ->
                            st.settings.address = v
                            st.settings.docDesign = st.settings.docDesign.copy(addressAr = v)
                        }
                    },
                    borderColor = borderColor,
                    testTag = "profile_address_ar_input"
                )
                ProfileLabeledField(
                    label = "العنوان باللغة الإنجليزية",
                    value = addressEn,
                    onValueChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(addressEn = v) }
                    },
                    borderColor = borderColor,
                    textAlign = TextAlign.End,
                    testTag = "profile_address_en_input"
                )
                ProfileLabeledField(
                    label = "أرقام التواصل",
                    value = contactsText,
                    onValueChange = { raw ->
                        val v = raw.toEnglishDigits()
                        StoreRepository.update { st ->
                            st.settings.phone = v
                            st.settings.docDesign = st.settings.docDesign.copy(contactsText = v)
                        }
                    },
                    borderColor = borderColor,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    testTag = "profile_contacts_input"
                )

                // Full header image switch card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            StoreRepository.update { st ->
                                st.settings.docDesign = st.settings.docDesign.copy(
                                    useFullHeaderImage = !st.settings.docDesign.useFullHeaderImage
                                )
                            }
                        }
                        .testTag("profile_full_header_toggle"),
                    shape = RoundedCornerShape(10.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "استخدام ترويسة جاهزة (صورة كاملة)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "عند التفعيل، يتم عرض الشعار المرفوع كترويسة كاملة بعرض الورقة وإخفاء البيانات النصية",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = primaryColor
                            )
                        }
                        Switch(
                            checked = useFullHeaderImage,
                            onCheckedChange = { checked ->
                                StoreRepository.update { st ->
                                    st.settings.docDesign = st.settings.docDesign.copy(useFullHeaderImage = checked)
                                }
                            }
                        )
                    }
                }

                // Image picker rows: Logo, Stamp, Signature
                ProfileImagePickerRow(
                    title = "اختر الشعار الخاص بك",
                    bitmap = logoBmp,
                    hasImage = logoBase64.isNotBlank(),
                    borderColor = borderColor,
                    onPick = {
                        logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onDelete = {
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(logoBase64 = "") }
                    },
                    testTag = "profile_logo_row"
                )
                ProfileImagePickerRow(
                    title = "اختر الختم الخاص بك",
                    bitmap = stampBmp,
                    hasImage = stampBase64.isNotBlank(),
                    borderColor = borderColor,
                    onPick = {
                        stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onDelete = {
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(stampBase64 = "") }
                    },
                    testTag = "profile_stamp_row"
                )
                ProfileImagePickerRow(
                    title = "اضافة التوقيع الخاص بك",
                    bitmap = signBmp,
                    hasImage = signatureBase64.isNotBlank(),
                    borderColor = borderColor,
                    onPick = {
                        signPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onDelete = {
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(signatureBase64 = "") }
                    },
                    testTag = "profile_signature_row"
                )

                // Print size steppers
                ProfileStepperCard(
                    label = "حجم الشعار عند الطباعة",
                    value = logoPrintSize,
                    step = 2.0,
                    min = -10.0,
                    max = 40.0,
                    borderColor = borderColor,
                    plusColor = primaryColor,
                    onChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(logoPrintSize = v) }
                    },
                    testTag = "profile_logo_size_stepper"
                )
                ProfileStepperCard(
                    label = "حجم التوقيع عند الطباعة",
                    value = signaturePrintSize,
                    step = 2.0,
                    min = -10.0,
                    max = 50.0,
                    borderColor = borderColor,
                    plusColor = primaryColor,
                    onChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(signaturePrintSize = v) }
                    },
                    testTag = "profile_signature_size_stepper"
                )
                ProfileStepperCard(
                    label = "حجم الختم عند الطباعة",
                    value = stampPrintSize,
                    step = 2.0,
                    min = -10.0,
                    max = 50.0,
                    borderColor = borderColor,
                    plusColor = primaryColor,
                    onChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(stampPrintSize = v) }
                    },
                    testTag = "profile_stamp_size_stepper"
                )

                // Header font selector card
                val fontDisplayLabel = HEADER_FONT_OPTIONS.firstOrNull { it.first == headerFont }?.second ?: headerFont
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showFontDialog = true }
                        .testTag("profile_header_font_selector"),
                    shape = RoundedCornerShape(10.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "نوع خط رأس الصفحة (الترويسة)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = fontDisplayLabel,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "اختيار الخط",
                            tint = primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Header font size & line height steppers
                ProfileStepperCard(
                    label = "حجم خط رأس الصفحة (الترويسة)",
                    value = headerFontSizeDelta,
                    step = 1.0,
                    min = -4.0,
                    max = 10.0,
                    borderColor = borderColor,
                    plusColor = primaryColor,
                    onChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(headerFontSizeDelta = v) }
                    },
                    testTag = "profile_header_font_size_stepper"
                )
                ProfileStepperCard(
                    label = "المسافة بين السطور في الترويسة",
                    value = headerLineHeight,
                    step = 0.1,
                    min = 0.9,
                    max = 2.2,
                    borderColor = borderColor,
                    plusColor = primaryColor,
                    onChange = { v ->
                        StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(headerLineHeight = v) }
                    },
                    testTag = "profile_header_line_height_stepper"
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = {
                Text(
                    text = "نوع خط رأس الصفحة (الترويسة)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HEADER_FONT_OPTIONS.forEach { (fontKey, fontLabel) ->
                        val selected = headerFont == fontKey
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    StoreRepository.update { st -> st.settings.docDesign = st.settings.docDesign.copy(headerFont = fontKey) }
                                    showFontDialog = false
                                }
                                .testTag("profile_font_option_$fontKey"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) primaryColor.copy(alpha = 0.12f) else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = fontLabel,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (selected) primaryColor else MaterialTheme.colorScheme.onSurface
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "محدد",
                                        tint = primaryColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
private fun ProfileLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    borderColor: Color,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Start,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = LocalTextStyle.current.copy(
                textAlign = textAlign,
                fontSize = 14.sp
            ),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = borderColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun ProfileImagePickerRow(
    title: String,
    bitmap: ImageBitmap?,
    hasImage: Boolean,
    borderColor: Color,
    onPick: () -> Unit,
    onDelete: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onPick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (hasImage) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("${testTag}_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "حذف الصورة",
                            tint = StepperMinusColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStepperCard(
    label: String,
    value: Double,
    step: Double,
    min: Double,
    max: Double,
    borderColor: Color,
    plusColor: Color,
    onChange: (Double) -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clickable {
                            val next = (value + step).coerceIn(min, max)
                            onChange((next * 10.0).roundToInt() / 10.0)
                        }
                        .testTag("${testTag}_plus"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(plusColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "زيادة $label",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = formatOneDec(value),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clickable {
                            val next = (value - step).coerceIn(min, max)
                            onChange((next * 10.0).roundToInt() / 10.0)
                        }
                        .testTag("${testTag}_minus"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(StepperMinusColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "إنقاص $label",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
