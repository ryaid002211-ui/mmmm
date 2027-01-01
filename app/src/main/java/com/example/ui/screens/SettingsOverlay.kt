package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.security.SecurityManager
import com.example.ui.AndroidActions
import com.example.ui.YafaceDropdown
import com.example.ui.theme.*
import com.example.ui.screens.docdesigner.DocumentDesignerScreen

data class SettingsMenuItem(
    val key: String,
    val icon: String,
    val label: String,
    val subtitle: String = ""
)

val ALL_SETTINGS_ITEMS = listOf(
    SettingsMenuItem("activation", "🔑", "تفعيل التطبيق والترخيص"),
    SettingsMenuItem("profile", "👤", "الملف الشخصي"),
    SettingsMenuItem("baseCurrency", "💱", "عملة التطبيق"),
    SettingsMenuItem("messages", "💬", "الرسائل والواتس"),
    SettingsMenuItem("printing", "🖨️", "إعدادات الطباعة"),
    SettingsMenuItem("privateAccounts", "👥", "الحسابات الخصوصية", "إعدادات الصفحة والإرسال والطباعة"),
    SettingsMenuItem("accountFolders", "📁", "فلترة الحسابات في أماكن", "تفعيل أو إلغاء عرض الأماكن"),
    SettingsMenuItem("qatTypes", "🌿", "تفعيل أو إلغاء الشروات", "إظهار أو إخفاء أنواع الشروات"),
    SettingsMenuItem("appLock", "🔒", "قفل التطبيق", "رمز سري / بصمة الإصبع"),
    SettingsMenuItem("gdriveBackup", "☁️", "إعدادات النسخ الاحتياطي", "جوجل درايف والمزامنة والاستعادة"),
    SettingsMenuItem("permissions", "🛡️", "الأذونات", "إدارة صلاحيات التطبيق"),
    SettingsMenuItem("ai", "🔔", "الذكاء الاصطناعي والتنبيهات"),
    SettingsMenuItem("askAi", "🤖", "اسأل الذكاء الاصطناعي"),
    SettingsMenuItem("support", "🎧", "واتساب الدعم")
)

@Composable
fun SettingsDrawerList(
    onSelectPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ALL_SETTINGS_ITEMS) { item ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectPage(item.key) }
                    .testTag("settings_item_${item.key}"),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item.icon, fontSize = 19.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.label,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                item.subtitle,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsDrawerSheet(
    onSelectPage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x6B0A0F1E))
            .clickable(onClick = onClose)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 400.dp)
                .fillMaxHeight()
                .align(Alignment.CenterStart)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 16.dp
        ) {
            SettingsDrawerList(
                onSelectPage = onSelectPage,
                modifier = Modifier.statusBarsPadding()
            )
        }
    }
}

@Composable
fun SettingsSubPageScreen(
    pageKey: String,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val store by StoreRepository.store.collectAsState()
    val s = store.settings
    val title = ALL_SETTINGS_ITEMS.find { it.key == pageKey }?.label ?: "الإعدادات"

    // Backup / Restore file launchers
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = StoreRepository.exportJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                StoreRepository.update { st ->
                    st.backupHistory.add(0, BackupEntry(nowLabel(), json.length.toLong(), "نسخة احتياطية JSON"))
                }
                StoreRepository.showToast("تم حفظ النسخة الاحتياطية بنجاح")
            }.onFailure {
                StoreRepository.showToast("تعذر حفظ النسخة: ${it.message}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("ملف فارغ")
                StoreRepository.importJson(raw).getOrThrow()
                StoreRepository.showToast("تمت استعادة النسخة الاحتياطية بنجاح")
            }.onFailure {
                StoreRepository.showToast("تعذر الاستعادة: ${it.message}")
            }
        }
    }

    var confirmWipe by remember { mutableStateOf(false) }
    var showDocDesigner by remember { mutableStateOf(false) }

    if (showDocDesigner) {
        DocumentDesignerScreen(onClose = { showDocDesigner = false })
        return
    }

    if (pageKey == "profile") {
        PersonalProfileScreen(onClose = onClose)
        return
    }

    if (pageKey == "activation") {
        ActivationSettingsScreen(onClose = onClose)
        return
    }

    if (pageKey == "gdriveBackup") {
        GoogleDriveBackupScreen(
            onExportLocal = { exportLauncher.launch("yaface_backup_${todayIso()}.json") },
            onImportLocal = { importLauncher.launch(arrayOf("application/json", "*/*")) },
            onClose = onClose
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Page header unified with active app theme
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeHeaderBrush())
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text("تخصيص التطبيق", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCard {
                when (pageKey) {
                    "baseCurrency" -> {
                        val currencyList = store.currencies.ifEmpty {
                            listOf(CurrencyItem("يمني قديم", 1.0), CurrencyItem("يمني جديد", 1.0))
                        }
                        val baseCur = s.currency.ifBlank { "يمني قديم" }
                        val rentCur = s.rentCurrency.ifBlank { "يمني جديد" }
                        val supplierCur = s.supplierCurrency.ifBlank { "يمني قديم" }
                        val expenseOwnerCur = s.expenseOwnerCurrency.ifBlank { "يمني قديم" }
                        val profitCur = s.profitCurrency.ifBlank { "يمني جديد" }
                        val customerCur = s.customerCurrency.ifBlank { "يمني جديد" }
                        val purchaseCur = s.purchaseCurrency
                        var showPurchaseMenu by remember { mutableStateOf(false) }

                        val effectiveLabel: (String) -> String = { raw ->
                            val target = raw.ifBlank { baseCur }
                            currencyList.find { it.name == target }?.displayLabel() ?: target
                        }

                        Text("💱 عملة التطبيق الأساسية", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُطبَّق أي تغيير مباشرة ويُحفظ تلقائياً.")
                        YafaceDropdown(
                            label = "العملة الأساسية للتطبيق",
                            items = currencyList,
                            selected = currencyList.find { it.name == baseCur },
                            itemLabel = { it.displayLabel() },
                            onSelect = { picked ->
                                StoreRepository.update { st ->
                                    val factor = st.currencies.find { it.name == picked.name }?.rate ?: 1.0
                                    if (factor > 0) {
                                        st.currencies.forEach { it.rate = round2(it.rate / factor).coerceAtLeast(0.0001) }
                                    }
                                    st.currencies.find { it.name == picked.name }?.rate = 1.0
                                    st.settings.currency = picked.name
                                    st.settings.southCurrency = "يمني جديد"
                                }
                            }
                        )

                        Spacer(Modifier.height(4.dp))
                        Text("🏦 تحديد عملة الحسابات", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                YafaceDropdown(
                                    label = "حسابات الاجارات جديد",
                                    items = currencyList,
                                    selected = currencyList.find { it.name == rentCur },
                                    itemLabel = { it.displayLabel() },
                                    onSelect = { picked -> StoreRepository.update { it.settings.rentCurrency = picked.name } },
                                    modifier = Modifier.testTag("cur_pick_rent")
                                )
                                YafaceDropdown(
                                    label = "حسابات الرعية",
                                    items = currencyList,
                                    selected = currencyList.find { it.name == supplierCur },
                                    itemLabel = { it.displayLabel() },
                                    onSelect = { picked -> StoreRepository.update { it.settings.supplierCurrency = picked.name } },
                                    modifier = Modifier.testTag("cur_pick_supplier")
                                )
                                YafaceDropdown(
                                    label = "حسابات المصروفات للعمال والمواد",
                                    items = currencyList,
                                    selected = currencyList.find { it.name == expenseOwnerCur },
                                    itemLabel = { it.displayLabel() },
                                    onSelect = { picked -> StoreRepository.update { it.settings.expenseOwnerCurrency = picked.name } },
                                    modifier = Modifier.testTag("cur_pick_expense_owner")
                                )
                                YafaceDropdown(
                                    label = "حسابات الارباح للمورد والبياعين",
                                    items = currencyList,
                                    selected = currencyList.find { it.name == profitCur },
                                    itemLabel = { it.displayLabel() },
                                    onSelect = { picked -> StoreRepository.update { it.settings.profitCurrency = picked.name } },
                                    modifier = Modifier.testTag("cur_pick_profit")
                                )
                                YafaceDropdown(
                                    label = "حسابات التفصيل للبياعين",
                                    items = currencyList,
                                    selected = currencyList.find { it.name == customerCur },
                                    itemLabel = { it.displayLabel() },
                                    onSelect = { picked -> StoreRepository.update { it.settings.customerCurrency = picked.name } },
                                    modifier = Modifier.testTag("cur_pick_customer")
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "🛒 عملة الشراء والعمليات المرتبطة",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp
                                )
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { showPurchaseMenu = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("purchase_currency_choice_btn"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "الشراء اختيار: ${effectiveLabel(purchaseCur)}",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showPurchaseMenu,
                                        onDismissRequest = { showPurchaseMenu = false }
                                    ) {
                                        currencyList.forEach { c ->
                                            DropdownMenuItem(
                                                text = { Text(c.displayLabel()) },
                                                onClick = {
                                                    StoreRepository.update { it.settings.purchaseCurrency = c.name }
                                                    showPurchaseMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "تُفعَّل تلقائياً لكل من:\n• الشرائ من الرعيه\n• تقسيم الخرج قديم\n• موزع القات\n• الاسابيع\n• فواتير المصروفات",
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "🔒 حسابات تلقائية",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("الصرافين جنوب", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        text = "يمني جديد (تلقائي)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("الصرافين شمال", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        text = "يمني قديم (تلقائي)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("تقسيم الخرج الاجارات جديد", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        text = "يمني جديد (تلقائي)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        SettingsNote("أضف أي عملة أخرى من قسم «العملات» لتظهر في قوائم الاختيار أعلاه.")
                    }

                    "currencies" -> {
                        var showAdd by remember { mutableStateOf(false) }
                        var editTarget by remember { mutableStateOf<CurrencyItem?>(null) }
                        var deleteTarget by remember { mutableStateOf<CurrencyItem?>(null) }
                        Text("🪙 العملات وأسعار الصرف", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        store.currencies.forEachIndexed { idx, cur ->
                            val isDefault = cur.name == s.currency
                            val symText = cur.symbol.trim()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = symText.ifBlank { "$" }.take(3),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = if (symText.length > 1) 13.sp else 17.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${cur.displayLabel()}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isDefault) {
                                                Text(
                                                    text = "(الافتراضية)",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        if (symText.isNotEmpty() && symText != cur.name) {
                                            Text(
                                                text = "الاسم: ${cur.name}",
                                                fontSize = 11.sp,
                                                color = TextMutedLight
                                            )
                                        }
                                        Text(
                                            text = "سعر الصرف: ${cur.rate}",
                                            fontSize = 12.sp,
                                            color = TextMutedLight
                                        )
                                        Text(
                                            text = "رمز اختصار العملة: ${symText.ifBlank { "غير محدد" }}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editTarget = cur },
                                            modifier = Modifier.testTag("edit_currency_${idx}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "تعديل العملة ${cur.displayLabel()}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (store.currencies.size <= 1) {
                                                    StoreRepository.showToast("يجب الإبقاء على عملة واحدة على الأقل")
                                                } else {
                                                    deleteTarget = cur
                                                }
                                            },
                                            modifier = Modifier.testTag("delete_currency_${idx}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "حذف العملة ${cur.displayLabel()}",
                                                tint = RedDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { showAdd = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("add_currency_button")
                        ) {
                            Text("＋ إضافة عملة")
                        }
                        if (showAdd || editTarget != null) {
                            var name by remember(editTarget) { mutableStateOf(editTarget?.name ?: "") }
                            var symbol by remember(editTarget) { mutableStateOf(editTarget?.symbol ?: "") }
                            var rate by remember(editTarget) { mutableStateOf(editTarget?.rate?.toString() ?: "1") }
                            AlertDialog(
                                onDismissRequest = { showAdd = false; editTarget = null },
                                title = { Text(if (editTarget == null) "إضافة عملة" else "تعديل بيانات العملة") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = name,
                                            onValueChange = { name = it.toEnglishDigits() },
                                            label = { Text("اسم العملة") },
                                            enabled = true,
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("currency_name_input")
                                        )
                                        OutlinedTextField(
                                            value = symbol,
                                            onValueChange = { symbol = it.toEnglishDigits() },
                                            label = { Text("رمز اختصار العملة") },
                                            placeholder = { Text("مثال: ي.ج، ي.ق، س، ع، د") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("currency_symbol_input")
                                        )
                                        OutlinedTextField(
                                            value = rate,
                                            onValueChange = { rate = it.toEnglishDigits() },
                                            label = { Text("كم تساوي بالعملة الأساسية؟") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("currency_rate_input")
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val r = rate.toDoubleOrNull() ?: 0.0
                                            if (name.isBlank() || r <= 0.0) {
                                                StoreRepository.showToast("أدخل اسماً وسعراً صحيحاً")
                                                return@Button
                                            }
                                            val cleanName = name.trim()
                                            val cleanSymbol = symbol.trim()
                                            val currentEdit = editTarget
                                            if (currentEdit != null && cleanName != currentEdit.name && store.currencies.any { it.name.trim() == cleanName }) {
                                                StoreRepository.showToast("يوجد عملة بهذا الاسم مسبقاً")
                                                return@Button
                                            }
                                            StoreRepository.update { st ->
                                                if (currentEdit == null) {
                                                    val existing = st.currencies.find { it.name == cleanName }
                                                    if (existing == null) {
                                                        st.currencies.add(CurrencyItem(cleanName, r, cleanSymbol))
                                                    } else {
                                                        existing.rate = r
                                                        existing.symbol = cleanSymbol
                                                    }
                                                } else {
                                                    StoreRepository.renameCurrencyInStore(
                                                        st = st,
                                                        oldName = currentEdit.name,
                                                        newName = cleanName,
                                                        newSymbol = cleanSymbol,
                                                        newRate = r
                                                    )
                                                }
                                            }
                                            showAdd = false; editTarget = null
                                            StoreRepository.showToast("تم الحفظ")
                                        },
                                        modifier = Modifier.testTag("save_currency_button")
                                    ) { Text("حفظ") }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { showAdd = false; editTarget = null },
                                        modifier = Modifier.testTag("cancel_currency_button")
                                    ) { Text("إلغاء") }
                                }
                            )
                        }
                        deleteTarget?.let { target ->
                            AlertDialog(
                                onDismissRequest = { deleteTarget = null },
                                title = { Text("حذف العملة") },
                                text = {
                                    Text("هل تريد حذف العملة \"${target.displayLabel()}\" (${target.name})؟")
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            StoreRepository.update { st ->
                                                StoreRepository.deleteCurrencyFromStore(st, target.name)
                                            }
                                            deleteTarget = null
                                            StoreRepository.showToast("تم حذف العملة")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                                        modifier = Modifier.testTag("confirm_delete_currency_button")
                                    ) { Text("حذف") }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { deleteTarget = null },
                                        modifier = Modifier.testTag("cancel_delete_currency_button")
                                    ) { Text("إلغاء") }
                                }
                            )
                        }
                    }

                    "appearance" -> {
                        val themeHex = s.themeColor
                        val bgHex = s.backgroundColor
                        val designStyle = s.designStyle
                        val lang = s.language
                        val shape = s.frameShape
                        val fontFam = s.fontFamily
                        val fontWt = s.fontWeight
                        val darkMode = s.darkMode
                        val compact = s.compactUi
                        val shadows = s.shadows

                        val activePrimaryName = remember(themeHex) {
                            APP_PRIMARY_SWATCHES.find { it.hex.equals(themeHex, ignoreCase = true) }?.name ?: themeHex
                        }
                        val activeBgName = remember(bgHex) {
                            APP_BACKGROUND_SWATCHES.find { it.hex.equals(bgHex, ignoreCase = true) }?.name ?: bgHex
                        }
                        val activeStyleSpec = remember(designStyle) { designStyleByKey(designStyle) }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("🌐 اللغة ومظهر التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                            Text("يُطبَّق أي تغيير مباشرة ويُحفظ تلقائياً", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ar" to "العربية", "en" to "English").forEach { (code, lbl) ->
                                FilterChip(
                                    selected = lang == code,
                                    onClick = { StoreRepository.update { st -> st.settings.language = code } },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        // Design Style Picker (15 styles — matching user screenshot)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "نوع التصميم (${APP_DESIGN_STYLES.size} نمط)",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = activeStyleSpec.arabicHint,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    APP_DESIGN_STYLES.forEach { stOption ->
                                        val isSel = designStyle.equals(stOption.key, ignoreCase = true)
                                        val pillColor = if (isSel) parseHexColor(themeHex) else MaterialTheme.colorScheme.surface
                                        val pillTextColor = if (isSel) {
                                            if (pillColor.luminance() > 0.65f) TextPrimaryLight else Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    StoreRepository.update { st -> st.settings.designStyle = stOption.key }
                                                }
                                                .testTag("design_style_${stOption.key}"),
                                            shape = RoundedCornerShape(999.dp),
                                            color = pillColor,
                                            border = BorderStroke(
                                                if (isSel) 1.8.dp else 1.2.dp,
                                                if (isSel) parseHexColor(themeHex) else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            shadowElevation = if (isSel) 3.dp else 0.dp
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stOption.label,
                                                    color = pillTextColor,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Official App Primary Color (24 rich swatches)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "لون التطبيق الرسمي (${APP_PRIMARY_SWATCHES.size} لون):",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activePrimaryName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                APP_PRIMARY_SWATCHES.chunked(6).forEach { rowSwatches ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowSwatches.forEach { sw ->
                                            val c = parseHexColor(sw.hex)
                                            val selected = themeHex.equals(sw.hex, ignoreCase = true)
                                            val checkTint = if (c.luminance() > 0.6f) TextPrimaryLight else Color.White
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Black.copy(alpha = 0.14f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        StoreRepository.update { st -> st.settings.themeColor = sw.hex }
                                                    }
                                                    .testTag("primary_swatch_${sw.hex.removePrefix("#")}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Text("✓", color = checkTint, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                                }
                                            }
                                        }
                                        repeat(6 - rowSwatches.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // Main App Background Color (25 swatches incl. Pure Bright White)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "خلفية التطبيق الأم (${APP_BACKGROUND_SWATCHES.size} لون):",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activeBgName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                APP_BACKGROUND_SWATCHES.chunked(5).forEach { rowBgs ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowBgs.forEach { sw ->
                                            val isAuto = sw.hex.isEmpty()
                                            val bgCol = if (isAuto) {
                                                Color(0xFFEEF3F8)
                                            } else {
                                                parseHexColor(sw.hex)
                                            }
                                            val selected = bgHex.equals(sw.hex, ignoreCase = true)
                                            val isDarkSwatch = !isAuto && bgCol.luminance() < 0.35f
                                            val textTint = if (isDarkSwatch) Color.White else TextPrimaryLight
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 50.dp)
                                                    .clickable {
                                                        StoreRepository.update { st -> st.settings.backgroundColor = sw.hex }
                                                    }
                                                    .testTag(if (isAuto) "bg_swatch_auto" else "bg_swatch_${sw.hex.removePrefix("#")}"),
                                                shape = RoundedCornerShape(12.dp),
                                                color = bgCol,
                                                border = BorderStroke(
                                                    width = if (selected) 2.5.dp else 1.2.dp,
                                                    color = if (selected) parseHexColor(themeHex) else if (isDarkSwatch) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.18f)
                                                ),
                                                shadowElevation = if (selected) 3.dp else 0.dp
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 3.dp, vertical = 5.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    if (selected) {
                                                        Text("✓", color = if (isDarkSwatch) Color.White else parseHexColor(themeHex), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, lineHeight = 11.sp)
                                                    }
                                                    Text(
                                                        text = sw.name,
                                                        color = textTint,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = if (selected || sw.hex.equals("#FFFFFF", true)) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        lineHeight = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                        repeat(5 - rowBgs.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // Live visual preview of Primary + Background + Design Style
                        run {
                            val pCol = parseHexColor(themeHex)
                            val bCol = if (bgHex.isBlank()) {
                                if (darkMode) AppBgDark else Color(0xFFEEF3F8)
                            } else {
                                parseHexColor(bgHex)
                            }
                            val bDark = bCol.luminance() < 0.35f
                            val cardBg = if (bDark) SurfaceDark else SurfaceLight
                            val cardBorder = when (activeStyleSpec.key) {
                                "luxury", "royal" -> contrastingBorderColor(bCol, Color(0xFFD6A844), alpha = 0.88f)
                                "brutal" -> contrastingBorderColor(bCol, alpha = 0.96f)
                                else -> contrastingBorderColor(bCol, pCol, alpha = (activeStyleSpec.borderAlpha + 0.35f).coerceIn(0.55f, 0.94f))
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = bCol,
                                border = BorderStroke(1.4.dp, contrastingBorderColor(bCol, alpha = 0.72f))
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Brush.verticalGradient(listOf(pCol, pCol.darken(0.70f))))
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "معاينة: ${activeStyleSpec.label} — $activeBgName",
                                            color = if (pCol.luminance() > 0.65f) TextPrimaryLight else Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(activeStyleSpec.cornerRadius),
                                            color = cardBg,
                                            border = BorderStroke(activeStyleSpec.borderWidth, cardBorder),
                                            shadowElevation = activeStyleSpec.elevation
                                        ) {
                                            Text(
                                                text = "بطاقة تجريبية",
                                                color = if (bDark) Color.White else TextPrimaryLight,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                            )
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(activeStyleSpec.cornerRadius.coerceAtMost(18.dp)),
                                            color = pCol,
                                            shadowElevation = activeStyleSpec.elevation
                                        ) {
                                            Text(
                                                text = "زر رسمي",
                                                color = if (pCol.luminance() > 0.65f) TextPrimaryLight else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text("شكل الإطارات:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("square" to "مربع", "soft" to "ناعم", "rounded" to "مستدير", "round" to "دائري").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = shape == k,
                                    onClick = { StoreRepository.update { st -> st.settings.frameShape = k } },
                                    label = { Text(lbl, fontSize = 11.sp) }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Text("نوع الخط:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            APP_FONT_OPTIONS.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { option ->
                                        val selected = fontFam == option.key
                                        val previewFamily = remember(option.key) {
                                            buildSingleWeightPreviewFont(option.key, 500)
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 56.dp)
                                                .clickable {
                                                    StoreRepository.update { st -> st.settings.fontFamily = option.key }
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                if (selected) 1.8.dp else 1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = option.label,
                                                        fontFamily = previewFamily,
                                                        fontSize = 13.sp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = option.sample,
                                                        fontFamily = previewFamily,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                                if (selected) {
                                                    Text(
                                                        "✓",
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Text("وزن الخط:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            APP_FONT_WEIGHT_OPTIONS.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { wOpt ->
                                        val selected = fontWt == wOpt.key
                                        val chipFont = remember(fontFam, wOpt.numeric) {
                                            buildSingleWeightPreviewFont(fontFam, wOpt.numeric)
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    StoreRepository.update { st -> st.settings.fontWeight = wOpt.key }
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                if (selected) 1.5.dp else 1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = wOpt.label,
                                                    fontFamily = chipFont,
                                                    fontSize = 13.sp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "${wOpt.numeric}",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        val livePreviewFamily = remember(fontFam, fontWt) {
                            buildFontFamily(fontFam, fontWt)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "معاينة مباشرة للخط:",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = livePreviewFamily,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "الإداري الشامل — إدارة التحويلات للقات",
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = livePreviewFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "الرصيد الحالي: 125,400.50 | 2026-12-21",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = livePreviewFamily,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        SettingsSwitchRow("إظهار الظلال", shadows) { v ->
                            StoreRepository.update { st -> st.settings.shadows = v }
                        }
                        SettingsSwitchRow("الوضع الداكن", darkMode) { v ->
                            StoreRepository.update { st -> st.settings.darkMode = v }
                        }
                        SettingsSwitchRow("تقليل المسافات", compact) { v ->
                            StoreRepository.update { st -> st.settings.compactUi = v }
                        }
                        OutlinedButton(onClick = {
                            StoreRepository.update { st ->
                                st.settings.themeColor = "#07549B"
                                st.settings.backgroundColor = ""
                                st.settings.designStyle = "material"
                                st.settings.language = "ar"
                                st.settings.frameShape = "rounded"
                                st.settings.fontFamily = "readex"
                                st.settings.fontWeight = "normal"
                                st.settings.darkMode = false
                                st.settings.compactUi = false
                                st.settings.shadows = true
                            }
                            StoreRepository.showToast("تمت استعادة المظهر الافتراضي")
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("استعادة المظهر الافتراضي") }
                    }

                    "trash" -> {
                        TrashBinContent()
                    }

                    "messages" -> {
                        Text("💬 إعدادات الرسائل والواتساب", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُطبَّق أي تغيير مباشرة ويُحفظ تلقائياً.")
                        OutlinedTextField(
                            value = s.waPhone,
                            onValueChange = { v -> StoreRepository.update { it.settings.waPhone = v.toEnglishDigits() } },
                            label = { Text("رقم واتساب الإرسال مع رمز الدولة") },
                            placeholder = { Text("967xxxxxxxxx") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        SettingsSwitchRow("إتاحة إرسال الفواتير عبر واتساب", s.sendInvoiceWhatsApp) { v ->
                            StoreRepository.update { it.settings.sendInvoiceWhatsApp = v }
                        }
                        SettingsSwitchRow("إتاحة إشعارات السداد عبر واتساب", s.sendPaymentWhatsApp) { v ->
                            StoreRepository.update { it.settings.sendPaymentWhatsApp = v }
                        }
                    }

                    "printing" -> {
                        Text("🖨️ إعدادات الطباعة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُطبَّق أي تغيير مباشرة ويُحفظ تلقائياً.")
                        YafaceDropdown("حجم الورق", listOf("A4", "A5", "80mm", "58mm"), s.printPaper, { it }, { v ->
                            StoreRepository.update { it.settings.printPaper = v }
                        })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("portrait" to "عمودي", "landscape" to "أفقي").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = s.printOrientation == k,
                                    onClick = { StoreRepository.update { it.settings.printOrientation = k } },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        SettingsSwitchRow("طباعة اسم المنشأة في الترويسة", s.printStoreHeader) { v ->
                            StoreRepository.update { it.settings.printStoreHeader = v }
                        }
                        SettingsSwitchRow("طباعة التاريخ", s.printDate) { v ->
                            StoreRepository.update {
                                it.settings.printDate = v
                                it.settings.docDesign.showPrintDate = v
                            }
                        }
                        SettingsSwitchRow("طباعة الوقت", s.printTime) { v ->
                            StoreRepository.update {
                                it.settings.printTime = v
                                it.settings.docDesign.showPrintTime = v
                            }
                        }
                        SettingsSwitchRow("طباعة ملاحظة الحساب", s.printAccountNote) { v ->
                            StoreRepository.update { it.settings.printAccountNote = v }
                        }
                        Button(
                            onClick = { showDocDesigner = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("open_doc_designer_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("📐 إعداد المستندات (تصميم المستندات والمعاينة)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        SettingsNote("تحكم كامل في القوالب، الترويسة والشعار، الخطوط والألوان، التواقيع والختم، التذييل، الإطار والعلامة المائية.")
                    }

                    "privateAccounts" -> {
                        Text("👥 إعدادات الحسابات الخصوصية", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsSwitchRow("تفعيل الحسابات الخصوصية", s.privateAccountsEnabled) { v ->
                            StoreRepository.update { it.settings.privateAccountsEnabled = v }
                        }
                        SettingsSwitchRow("إتاحة طباعة كشوف الحسابات الخصوصية", s.privateAccountsPrint) { v ->
                            StoreRepository.update { it.settings.privateAccountsPrint = v }
                        }
                        SettingsSwitchRow("إتاحة إرسال كشوف الحسابات عبر واتساب", s.privateAccountsWhatsApp) { v ->
                            StoreRepository.update { it.settings.privateAccountsWhatsApp = v }
                        }
                        SettingsNote("تتحكم هذه الخيارات في ظهور الصفحة ووسائل الإرسال والطباعة فقط.")
                    }

                    "accountFolders" -> {
                        val enabled = s.accountFoldersEnabled
                        Text("📁 فلترة الحسابات في أماكن", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(60.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (enabled) GreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, if (enabled) GreenSuccess.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("📁", fontSize = 30.sp)
                                    }
                                }
                                Text(
                                    text = if (enabled) "ميزة الأماكن مفعّلة" else "ميزة الأماكن غير مفعّلة",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = if (enabled) GreenSuccess else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (enabled) {
                                        "تبدأ صفحات الحسابات الآن بصفحة الأماكن مع إمكانية إنشاء أماكن وتوزيع الحسابات بينها."
                                    } else {
                                        "تبدأ صفحات الحسابات مباشرة بقائمة جميع الحسابات دون المرور بصفحة الأماكن. قم بتفعيل الميزة للعودة إلى عرض الأماكن."
                                    },
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                                Button(
                                    onClick = {
                                        val next = !enabled
                                        StoreRepository.update { it.settings.accountFoldersEnabled = next }
                                        StoreRepository.showToast(
                                            if (next) "تم تفعيل فلترة الحسابات في أماكن"
                                            else "تم إلغاء فلترة الحسابات في أماكن"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (enabled) RedDanger else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("toggle_account_folders_button")
                                ) {
                                    Text(
                                        text = if (enabled) "إلغاء التفعيل" else "تفعيل فلترة الحسابات في أماكن",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        SettingsSwitchRow("تفعيل فلترة الحسابات في أماكن", enabled) { v ->
                            StoreRepository.update { it.settings.accountFoldersEnabled = v }
                            StoreRepository.showToast(
                                if (v) "تم تفعيل فلترة الحسابات في أماكن"
                                else "تم إلغاء فلترة الحسابات في أماكن"
                            )
                        }
                        SettingsNote("عند التفعيل تظهر صفحة الأماكن أولاً داخل الحسابات، وعند الإلغاء تُعرض جميع الحسابات مباشرة دون فقدان أي بيانات أو أماكن محفوظة.")

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        // Locations Management by Account Kind
                        val folderCategories = remember {
                            listOf(
                                "customer" to "البياعين",
                                "supplier" to "الرعية",
                                "expenseOwner" to "المصروفات",
                                "rentOwner" to "الاجارات",
                                "profitPartner" to "الأرباح",
                                "generalAccount" to "الخصوصية"
                            )
                        }
                        var activeCategory by rememberSaveable { mutableStateOf("customer") }
                        var showAddDialog by remember { mutableStateOf(false) }
                        var folderToRename by remember { mutableStateOf<Folder?>(null) }
                        var folderToDelete by remember { mutableStateOf<Folder?>(null) }

                        val categoryName = folderCategories.find { it.first == activeCategory }?.second ?: ""
                        val currentFolders = remember(store, activeCategory) {
                            StoreRepository.folderList(store, activeCategory).toList()
                        }
                        val categoryAccounts = remember(store, activeCategory) {
                            StoreRepository.accountList(store, activeCategory)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📍 إدارة الأماكن ($categoryName)",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 15.sp
                            )
                            Button(
                                onClick = { showAddDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("add_location_settings_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة مكان", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }

                        // Category Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            folderCategories.forEach { (catKey, catLabel) ->
                                val isSelected = catKey == activeCategory
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { activeCategory = catKey },
                                    label = {
                                        Text(
                                            catLabel,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.5.sp
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }

                        if (currentFolders.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("لا توجد أماكن مسجلة في هذا القسم", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                currentFolders.forEach { fldr ->
                                    val count = categoryAccounts.count { it.folderId == fldr.id }
                                    val isMain = isMainFolderName(fldr.name)
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (isMain) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                                        shadowElevation = 1.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (isMain) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(if (isMain) "🗂️" else "📁", fontSize = 20.sp)
                                                    }
                                                }
                                                Column {
                                                    Text(
                                                        text = fldr.name,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (count > 0) "$count حسابات" else "بدون حسابات",
                                                        fontSize = 11.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(
                                                    onClick = { folderToRename = fldr },
                                                    modifier = Modifier.size(36.dp).testTag("edit_folder_${fldr.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "تعديل اسم ${fldr.name}",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { folderToDelete = fldr },
                                                    modifier = Modifier.size(36.dp).testTag("delete_folder_${fldr.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "حذف ${fldr.name}",
                                                        tint = RedDanger,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Dialogs for Add, Edit, Delete
                        if (showAddDialog) {
                            var newName by remember { mutableStateOf("") }
                            AlertDialog(
                                onDismissRequest = { showAddDialog = false },
                                title = { Text("إضافة مكان جديد — $categoryName") },
                                text = {
                                    OutlinedTextField(
                                        value = newName,
                                        onValueChange = { newName = it.toEnglishDigits() },
                                        label = { Text("اسم المكان") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("new_folder_name_input")
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val created = StoreRepository.addFolder(activeCategory, newName)
                                            if (created != null) {
                                                StoreRepository.showToast("تمت إضافة المكان: ${created.name}")
                                                showAddDialog = false
                                            } else {
                                                StoreRepository.showToast("يرجى إدخال اسم المكان أولاً")
                                            }
                                        }
                                    ) { Text("حفظ") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
                                }
                            )
                        }

                        folderToRename?.let { fldr ->
                            var renName by remember(fldr.id) { mutableStateOf(fldr.name) }
                            AlertDialog(
                                onDismissRequest = { folderToRename = null },
                                title = { Text("تعديل اسم المكان") },
                                text = {
                                    OutlinedTextField(
                                        value = renName,
                                        onValueChange = { renName = it.toEnglishDigits() },
                                        label = { Text("اسم المكان") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("rename_folder_input")
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            if (renName.isBlank()) {
                                                StoreRepository.showToast("يرجى إدخال اسم المكان أولاً")
                                                return@Button
                                            }
                                            StoreRepository.renameFolder(activeCategory, fldr.id, renName)
                                            StoreRepository.showToast("تم تعديل اسم المكان")
                                            folderToRename = null
                                        }
                                    ) { Text("حفظ") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { folderToRename = null }) { Text("إلغاء") }
                                }
                            )
                        }

                        folderToDelete?.let { fldr ->
                            val accCount = categoryAccounts.count { it.folderId == fldr.id }
                            val otherFolder = currentFolders.firstOrNull { it.id != fldr.id }
                            AlertDialog(
                                onDismissRequest = { folderToDelete = null },
                                title = { Text("تأكيد حذف المكان") },
                                text = {
                                    Text(
                                        if (accCount > 0 && otherFolder != null)
                                            "هل تريد حذف المكان \"${fldr.name}\"؟ يحتوي المكان على $accCount حسابات وسيتم نقلها تلقائياً إلى مكان \"${otherFolder.name}\"."
                                        else
                                            "هل تريد حذف المكان \"${fldr.name}\" نهائياً؟"
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val err = StoreRepository.deleteFolder(activeCategory, fldr.id, otherFolder?.id)
                                            if (err != null) {
                                                StoreRepository.showToast(err)
                                            } else {
                                                StoreRepository.showToast("تم حذف المكان")
                                            }
                                            folderToDelete = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                                    ) { Text("حذف") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { folderToDelete = null }) { Text("إلغاء") }
                                }
                            )
                        }
                    }

                    "qatTypes" -> {
                        val allTypes = remember(store.itemGroups, store.dailySellerTypes) {
                            StoreRepository.allQatTypeNamesForSettings(store)
                        }
                        val activeCount = allTypes.count { StoreRepository.isQatTypeVisible(s, it) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🌿 تفعيل أو إلغاء الشروات",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 15.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$activeCount من ${allTypes.size} مفعّل",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        SettingsNote("اختر أنواع الشروات التي تتعامل بها لتظهر في المشتريات والمبيعات والتحويلات والبياعين اليوميين. إلغاء التفعيل يخفي الشروة فقط دون حذف أي بيانات سابقة.")

                        if (allTypes.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Eco,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "لا توجد أنواع شروات مسجلة حالياً",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        StoreRepository.setAllQatTypesVisible(true)
                                        StoreRepository.showToast("تم تفعيل جميع الشروات")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_qat_enable_all"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("تفعيل الكل", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        StoreRepository.setAllQatTypesVisible(false)
                                        StoreRepository.showToast("تم إلغاء تفعيل جميع الشروات")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_qat_disable_all"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("إلغاء الكل", fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                allTypes.forEachIndexed { idx, typeName ->
                                    val isEnabled = StoreRepository.isQatTypeVisible(s, typeName)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                val next = !isEnabled
                                                StoreRepository.setQatTypeVisible(typeName, next)
                                                StoreRepository.showToast(
                                                    if (next) "تم تفعيل: $typeName" else "تم إلغاء تفعيل: $typeName"
                                                )
                                            }
                                            .testTag("settings_qat_type_row_$idx"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isEnabled) GreenSuccess.copy(alpha = 0.5f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        shadowElevation = 1.dp
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (isEnabled) GreenSuccess.copy(alpha = 0.14f)
                                                            else MaterialTheme.colorScheme.surfaceVariant
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Eco,
                                                        contentDescription = typeName,
                                                        tint = if (isEnabled) GreenSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = typeName,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = if (isEnabled) "مفعّل" else "مخفي",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isEnabled) GreenSuccess else RedDanger
                                                    )
                                                }
                                            }
                                            Switch(
                                                checked = isEnabled,
                                                onCheckedChange = { checked ->
                                                    StoreRepository.setQatTypeVisible(typeName, checked)
                                                    StoreRepository.showToast(
                                                        if (checked) "تم تفعيل: $typeName" else "تم إلغاء تفعيل: $typeName"
                                                    )
                                                },
                                                modifier = Modifier.testTag("settings_toggle_qat_type_$idx")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "appLock" -> {
                        var pin by remember { mutableStateOf("") }
                        var pinConfirm by remember { mutableStateOf("") }
                        val pinMatches = pin.length >= 4 && pin == pinConfirm
                        Text("🔒 قفل التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يتم حفظ إعدادات القفل تلقائياً؛ وعند تطابق الرمز (4 أرقام أو أكثر) يُحفظ فوراً.")
                        SettingsSwitchRow("تفعيل قفل التطبيق", s.appLockEnabled) { v ->
                            if (v && !SecurityManager.isValidStoredPin(s.appPin) && !pinMatches) {
                                StoreRepository.showToast("أدخل رمز قفل (4 أرقام على الأقل) وطابقه أولاً")
                            } else {
                                StoreRepository.update { it.settings.appLockEnabled = v }
                            }
                        }
                        SettingsSwitchRow("السماح بفتح القفل بالبصمة", s.fingerprintEnabled) { v ->
                            StoreRepository.update { it.settings.fingerprintEnabled = v }
                        }
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { raw ->
                                val clean = raw.toEnglishDigits()
                                pin = clean
                                if (clean.length >= 4 && clean == pinConfirm) {
                                    val hashed = SecurityManager.hashPin(clean)
                                    StoreRepository.update { it.settings.appPin = hashed }
                                    StoreRepository.showToast("تم حفظ رمز القفل مشفّراً تلقائياً")
                                }
                            },
                            label = { Text("رمز القفل (4 أرقام أو أكثر)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pinConfirm,
                            onValueChange = { raw ->
                                val clean = raw.toEnglishDigits()
                                pinConfirm = clean
                                if (pin.length >= 4 && pin == clean) {
                                    val hashed = SecurityManager.hashPin(pin)
                                    StoreRepository.update { it.settings.appPin = hashed }
                                    StoreRepository.showToast("تم حفظ رمز القفل مشفّراً تلقائياً")
                                }
                            },
                            label = { Text("تأكيد الرمز") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pin.isNotEmpty() || pinConfirm.isNotEmpty()) {
                            Text(
                                text = when {
                                    pin.length < 4 -> "أدخل 4 أرقام على الأقل"
                                    pin != pinConfirm -> "الرمزان غير متطابقين"
                                    else -> "✓ تم تحديث رمز القفل تلقائياً"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (pinMatches) GreenSuccess else RedDanger
                            )
                        }
                    }

                    "permissions" -> {
                        Text("🛡️ أذونات التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsSwitchRow("السماح بالكاميرا (لإرفاق صور الفواتير)", s.cameraPermission) { v ->
                            StoreRepository.update { it.settings.cameraPermission = v }
                        }
                        SettingsSwitchRow("السماح بالإشعارات", s.notificationsPermission) { v ->
                            StoreRepository.update { it.settings.notificationsPermission = v }
                        }
                        SettingsSwitchRow("السماح بالملفات (للنسخ الاحتياطي)", s.storagePermission) { v ->
                            StoreRepository.update { it.settings.storagePermission = v }
                        }
                        SettingsNote("تُحفظ تفضيلات الأذونات داخل هذا الجهاز. قد يطلب نظام الهاتف الإذن الفعلي عند الاستخدام.")
                    }

                    "ai" -> {
                        Text("🔔 الذكاء الاصطناعي والتنبيهات", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsSwitchRow("تفعيل ميزات الذكاء الاصطناعي", s.aiEnabled) { v ->
                            StoreRepository.update { it.settings.aiEnabled = v }
                        }
                        SettingsSwitchRow("تنبيهات انخفاض المخزون", s.lowStockAlerts) { v ->
                            StoreRepository.update { it.settings.lowStockAlerts = v }
                        }
                        SettingsSwitchRow("تنبيهات تواريخ الانتهاء", s.expiryAlerts) { v ->
                            StoreRepository.update { it.settings.expiryAlerts = v }
                        }
                        SettingsSwitchRow("تنبيهات الأرباح والمصروفات", s.profitAlerts) { v ->
                            StoreRepository.update { it.settings.profitAlerts = v }
                        }
                        SettingsNote("تفعيل خدمة الذكاء الاصطناعي يحتاج ربط API صالحاً.")
                    }

                    "askAi" -> {
                        var question by remember { mutableStateOf("") }
                        var reply by remember { mutableStateOf("لم يتم ربط مزود ذكاء اصطناعي بهذه النسخة بعد.") }
                        Text("💡 اسأل الذكاء الاصطناعي", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        OutlinedTextField(
                            value = question, onValueChange = { question = it.toEnglishDigits() },
                            label = { Text("اكتب سؤالك عن المبيعات أو المخزون أو الأرباح") },
                            minLines = 3, modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = {
                            if (question.isBlank()) {
                                StoreRepository.showToast("اكتب سؤالك أولاً")
                            } else {
                                reply = "ميزة الذكاء الاصطناعي غير مرتبطة بخادم حالياً في هذه النسخة المحلية."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("إرسال السؤال") }
                        SettingsNote(reply)
                    }

                    "gdriveBackup" -> Unit

                    "backup" -> {
                        Text("🗃️ النسخ الاحتياطي والاستعادة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        Text("احفظ نسخة من بيانات المتجر أو استعد نسخة سابقة.", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { exportLauncher.launch("yaface_backup_${todayIso()}.json") }, modifier = Modifier.weight(1f)) {
                                Text("⬇️ تنزيل نسخة")
                            }
                            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                                Text("♻️ استعادة نسخة")
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text("⚠️ حذف جميع البيانات", fontWeight = FontWeight.Bold, color = RedDanger)
                        SettingsNote("تحذير: سيؤدي هذا الإجراء إلى حذف بيانات المتجر المحلية، ولا يمكن التراجع عنه.")
                        Button(
                            onClick = { confirmWipe = true },
                            colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("🗑️ حذف جميع البيانات نهائياً") }
                    }

                    "tutorial" -> {
                        Text("▶️ شرح التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُحفظ الرابط تلقائياً عند التعديل.")
                        OutlinedTextField(
                            value = s.youtubeUrl,
                            onValueChange = { v -> StoreRepository.update { it.settings.youtubeUrl = v.toEnglishDigits() } },
                            label = { Text("رابط شرح التطبيق على YouTube") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val u = s.youtubeUrl.trim()
                                if (u.isNotBlank()) AndroidActions.openUrl(context, u)
                                else StoreRepository.showToast("أدخل رابطاً أولاً")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("فتح الشرح") }
                    }

                    "terms" -> {
                        Text("📄 شروط الخدمة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُحفظ النص تلقائياً عند التعديل.")
                        OutlinedTextField(
                            value = s.termsText,
                            onValueChange = { v -> StoreRepository.update { it.settings.termsText = v.toEnglishDigits() } },
                            minLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    "privacy" -> {
                        Text("🔐 سياسة الخصوصية", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُحفظ النص تلقائياً عند التعديل.")
                        OutlinedTextField(
                            value = s.privacyText,
                            onValueChange = { v -> StoreRepository.update { it.settings.privacyText = v.toEnglishDigits() } },
                            minLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    "contact" -> {
                        Text("📞 تواصل معنا عبر واتساب", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("انقر الزر أدناه للتواصل المباشر مع الدعم والإدارة عبر واتساب.")
                        Button(
                            onClick = {
                                AndroidActions.openWhatsApp(context, "967773544574", "مرحباً، أحتاج تواصل بخصوص تطبيق الإداري الشامل للقات")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("💬 مراسلة عبر واتساب (00967773544574)", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    "support" -> {
                        Text("🟢 واتساب الدعم", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsNote("يُحفظ الرقم تلقائياً عند التعديل.")
                        OutlinedTextField(
                            value = s.supportPhone,
                            onValueChange = { v -> StoreRepository.update { it.settings.supportPhone = v.toEnglishDigits() } },
                            label = { Text("رقم واتساب الدعم مع رمز الدولة") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                AndroidActions.openWhatsApp(context, s.supportPhone, "مرحباً، أحتاج دعماً لتطبيق الإداري الشامل برو")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("فتح واتساب الدعم") }
                    }

                    "share" -> {
                        Text("↗️ مشاركة التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        Text("شارك بيانات التطبيق أو ملخصه مع الآخرين.", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                AndroidActions.shareText(context, "الإداري الشامل برو", "الإداري الشامل برو — إدارة التحويلات للقات شمال وجنوب")
                            }, modifier = Modifier.weight(1f)) { Text("مشاركة التطبيق") }
                            OutlinedButton(onClick = {
                                AndroidActions.copyText(context, "app", "الإداري الشامل برو — ${s.store}")
                            }, modifier = Modifier.weight(1f)) { Text("نسخ الوصف") }
                        }
                    }

                    "about" -> {
                        Text("ℹ️ عن التطبيق", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                        SettingsRowText("الاسم", "الإداري الشامل برو")
                        SettingsRowText("الوصف", "إدارة التحويلات للقات شمال وجنوب")
                        SettingsRowText("نوع التطبيق", "تطبيق أندرويد أصلي (Jetpack Compose)")
                        SettingsRowText("الإصدار", "15.0.3")
                        SettingsNote("تُحفظ جميع البيانات محلياً على الجهاز.")
                    }
                }
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("تأكيد حذف جميع البيانات") },
            text = { Text("لا يمكن التراجع عن هذه العملية. هل أنت متأكد من حذف جميع البيانات وإعادة التهيئة؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                    onClick = {
                        StoreRepository.resetAll()
                        confirmWipe = false
                        StoreRepository.showToast("تم حذف جميع البيانات وإعادة التهيئة")
                        onClose()
                    }
                ) { Text("نعم، احذف") }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsNote(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(10.dp))
    }
}

@Composable
private fun SettingsRowText(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
