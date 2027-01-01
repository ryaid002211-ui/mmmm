package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@Composable
fun AccountsHubScreen(
    onOpenCustomers: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenRentAccounts: () -> Unit,
    onOpenExpenseOwners: () -> Unit,
    onOpenProfitAccounts: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: Full-width hero card (حسابات التفصيل للبياعين)
        AccountHubIconCard(
            icon = Icons.Rounded.Groups,
            iconTint = MaterialTheme.colorScheme.primary,
            badgeBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            title = "حسابات التفصيل للبياعين",
            subtitle = "أرصدة، مستحقات وحركات البياعين",
            isHero = true,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 148.dp)
                .testTag("accounts_hub_customers"),
            onClick = onOpenCustomers
        )

        // Row 2: الرعية | الاجارات جديد
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccountHubIconCard(
                icon = Icons.Rounded.Inventory2,
                iconTint = WarnAmber,
                badgeBg = WarnContainer,
                title = "حسابات الرعية",
                subtitle = "الأرصدة والسداد وفواتير المشتريات",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 152.dp)
                    .testTag("accounts_hub_suppliers"),
                onClick = onOpenSuppliers
            )
            AccountHubIconCard(
                icon = Icons.Rounded.Apartment,
                iconTint = NavNavy,
                badgeBg = NavNavy.copy(alpha = 0.10f),
                title = "حسابات الاجارات جديد",
                subtitle = "إدارة ومتابعة حسابات الإجارات",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 152.dp)
                    .testTag("accounts_hub_rent"),
                onClick = onOpenRentAccounts
            )
        }

        // Row 3: الارباح للمورد والبياعين | المصروفات للعمال والمواد
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccountHubIconCard(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                iconTint = GreenSuccess,
                badgeBg = GreenContainer,
                title = "حسابات الارباح للمورد والبياعين",
                subtitle = "إدارة ومتابعة حسابات الأرباح",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 152.dp)
                    .testTag("accounts_hub_profits"),
                onClick = onOpenProfitAccounts
            )
            AccountHubIconCard(
                icon = Icons.Rounded.Engineering,
                iconTint = GoldAccent,
                badgeBg = GoldAccent.copy(alpha = 0.14f),
                title = "حسابات المصروفات للعمال والمواد",
                subtitle = "تسجيل ومتابعة مصروفات العمال والمواد",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 152.dp)
                    .testTag("accounts_hub_expenses"),
                onClick = onOpenExpenseOwners
            )
        }
    }
}

@Composable
private fun AccountHubIconCard(
    icon: ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isHero: Boolean = false
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isHero) 20.dp else 12.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (isHero) 64.dp else 54.dp)
                    .clip(RoundedCornerShape(if (isHero) 20.dp else 16.dp))
                    .background(badgeBg)
                    .border(
                        width = 1.dp,
                        color = iconTint.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(if (isHero) 20.dp else 16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(if (isHero) 36.dp else 30.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isHero) 16.5.sp else 13.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                lineHeight = if (isHero) 22.sp else 19.sp
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = subtitle,
                fontSize = if (isHero) 12.5.sp else 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
fun DistributionHubScreen(
    onOpenRentDistribute: () -> Unit,
    onOpenSellerSaudi: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GoldBorderCard(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 156.dp)
                    .testTag("hub_rent_distribute"),
                onClick = onOpenRentDistribute
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🧾", fontSize = 36.sp)
                    Text(
                        text = "تقسيم خرج الاجارات جديد",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "تقسيم وتوزيع إيجارات الأسبوع على البياعين",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            GoldBorderCard(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 156.dp)
                    .testTag("hub_seller_saudi"),
                onClick = onOpenSellerSaudi
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("💱", fontSize = 36.sp)
                    Text(
                        text = "تقسيم السعودي على البياعين",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "شراء السعودي وحساب سعره وإرساله للبياعين",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountsScreen(
    kind: String, // "customer", "supplier", "expenseOwner", "rentOwner", "profitPartner"
    onOpenRemit: (String) -> Unit,
    onOpenTransferBetween: (String) -> Unit,
    onBack: () -> Unit
) {
    val store by StoreRepository.store.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currencies = store.currencies.ifEmpty { listOf(CurrencyItem(store.settings.currency.ifBlank { "ريال يمني" }, 1.0)) }
    val folderFilteringEnabled = store.settings.accountFoldersEnabled
    val folders = StoreRepository.folderList(store, kind)
    val accounts = StoreRepository.accountList(store, kind)

    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(folderFilteringEnabled) {
        if (!folderFilteringEnabled) selectedFolderId = null
    }

    // Filters for Folder Account List matching screenshot 7c038df1
    val defaultCurName = StoreRepository.accountKindCurrency(store, kind)
    var curIdx by remember(kind, defaultCurName, currencies.size) {
        mutableIntStateOf(currencies.indexOfFirst { it.name == defaultCurName }.coerceAtLeast(0))
    }
    val cur = currencies.getOrElse(curIdx) { currencies.first() }
    val curRate = if (cur.rate > 0.0) cur.rate else 1.0
    val fmtAmt: (Double) -> String = { v -> StoreRepository.fmtAmount(v / curRate, cur.name) }
    val fmtNum: (Double) -> String = { v -> StoreRepository.fmt(v / curRate) }
    val curShort = cur.symbol.trim().ifBlank { cur.name }
    var periodMode by remember { mutableStateOf("all") } // "day", "month", "all", "year"
    var sortField by remember { mutableStateOf("date") } // "date", "name", "balance"
    var sortAsc by remember { mutableStateOf(false) } // false = تنازلي, true = تصاعدي
    var filterByCurrency by remember { mutableStateOf(false) }
    var showFilterPanel by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showBottomMenu by remember { mutableStateOf(false) }
    var dateFrom by remember { mutableStateOf("") }
    var dateTo by remember { mutableStateOf("") }

    // Dialog states
    var showAddFolder by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var addTxnMode by remember { mutableStateOf<String?>(null) }
    var showRentDistribute by remember { mutableStateOf(false) }

    val applyPeriodRange: (String) -> Unit = { mode ->
        periodMode = mode
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        when (mode) {
            "day" -> {
                val t = sdf.format(cal.time)
                dateFrom = t
                dateTo = t
            }
            "month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = sdf.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = sdf.format(cal.time)
                dateFrom = start
                dateTo = end
            }
            "year" -> {
                val y = cal.get(Calendar.YEAR)
                dateFrom = "$y-01-01"
                dateTo = "$y-12-31"
            }
            else -> {
                dateFrom = ""
                dateTo = ""
            }
        }
    }

    val shiftPeriodRange: (Int) -> Unit = { step ->
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val baseCal = Calendar.getInstance()
        runCatching {
            if (dateFrom.isNotBlank()) baseCal.time = sdf.parse(dateFrom) ?: baseCal.time
        }
        when (periodMode) {
            "day" -> {
                baseCal.add(Calendar.DAY_OF_MONTH, step)
                val t = sdf.format(baseCal.time)
                dateFrom = t
                dateTo = t
            }
            "month" -> {
                baseCal.set(Calendar.DAY_OF_MONTH, 1)
                baseCal.add(Calendar.MONTH, step)
                val start = sdf.format(baseCal.time)
                baseCal.set(Calendar.DAY_OF_MONTH, baseCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = sdf.format(baseCal.time)
                dateFrom = start
                dateTo = end
            }
            else -> {
                periodMode = "year"
                val y = baseCal.get(Calendar.YEAR) + step
                dateFrom = "$y-01-01"
                dateTo = "$y-12-31"
            }
        }
    }

    // Long-press menus
    var lpFolder by remember { mutableStateOf<Folder?>(null) }
    var renameFolderTarget by remember { mutableStateOf<Folder?>(null) }
    var deleteFolderConfirm by remember { mutableStateOf<Folder?>(null) }
    var lpAccount by remember { mutableStateOf<Account?>(null) }
    var folderPickRequest by remember { mutableStateOf<Pair<String, Account>?>(null) } // "copy"/"move" to account
    var deleteAccountConfirm by remember { mutableStateOf<Account?>(null) }

    val pageTitle = when (kind) {
        "customer" -> "حسابات التفصيل للبياعين"
        "supplier" -> "حسابات الرعية"
        "expenseOwner" -> "حسابات المصروفات للعمال والمواد"
        "rentOwner" -> "حسابات الاجارات جديد"
        "profitPartner" -> "حسابات الارباح للمورد والبياعين"
        "generalAccount" -> "الحسابات الخصوصية"
        else -> "الحسابات"
    }
    val selectedFolder = if (folderFilteringEnabled) folders.find { it.id == selectedFolderId } else null
    val selectedAccount = accounts.find { it.id == selectedAccountId }
    val showAccountList = !folderFilteringEnabled || selectedFolder != null

    BackHandler {
        when {
            showRentDistribute -> showRentDistribute = false
            selectedAccount != null -> selectedAccountId = null
            folderFilteringEnabled && selectedFolder != null -> selectedFolderId = null
            else -> onBack()
        }
    }

    // LEVEL 3: Seller Branches System (#accountBranches & #controlPage) for customers, or Ledger View for others
    if (selectedAccount != null) {
        if (showRentDistribute) {
            RentDistributeScreen(
                store = store,
                rentOwnerId = selectedAccount.id,
                onBack = { showRentDistribute = false }
            )
        } else if (kind == "customer") {
            SellerBranchesScreen(
                customer = selectedAccount,
                onBack = { selectedAccountId = null },
                onOpenRemit = onOpenRemit
            )
        } else {
            AccountLedgerView(
                kind = kind,
                account = selectedAccount,
                pageTitle = pageTitle,
                onBack = { selectedAccountId = null },
                onOpenRemit = onOpenRemit,
                onOpenTransferBetween = onOpenTransferBetween,
                onOpenEditAccount = { editingAccount = it },
                onOpenAddTxn = { mode -> addTxnMode = mode },
                onOpenRentDistribute = { showRentDistribute = true }
            )
        }
    } else {
        // Compute displayed accounts & totals for top bar print + bottom summary bar
        val folderAccounts = if (folderFilteringEnabled && selectedFolder != null) {
            accounts.filter { it.folderId == selectedFolder.id }
        } else {
            accounts
        }
        val effectiveAccounts = remember(folderAccounts, dateFrom, dateTo, sortField, sortAsc, searchQuery, kind) {
            val q = searchQuery.trim().lowercase()
            val list = folderAccounts
                .filter { acc ->
                    q.isBlank() ||
                        acc.name.lowercase().contains(q) ||
                        acc.phone.lowercase().contains(q) ||
                        acc.id.toString().contains(q)
                }
                .map { acc ->
                    val bal = if (kind == "customer") {
                        if (dateFrom.isBlank() && dateTo.isBlank()) {
                            StoreRepository.sellerControlBalance(acc, "sales")
                        } else {
                            round2(
                                acc.transactions
                                    .filter {
                                        StoreRepository.isSellerSalesTxn(it) &&
                                            (dateFrom.isBlank() || it.date >= dateFrom) &&
                                            (dateTo.isBlank() || it.date <= dateTo)
                                    }
                                    .sumOf { it.debit - it.credit }
                            )
                        }
                    } else {
                        if (dateFrom.isBlank() && dateTo.isBlank()) acc.balance
                        else round2(
                            acc.transactions
                                .filter { (dateFrom.isBlank() || it.date >= dateFrom) && (dateTo.isBlank() || it.date <= dateTo) }
                                .sumOf { it.debit - it.credit }
                        )
                    }
                    acc to bal
                }
            val sorted = when (sortField) {
                "balance" -> list.sortedBy { it.second }
                "date" -> list.sortedWith(compareBy({ it.first.transactions.maxOfOrNull { t -> t.date }.orEmpty() }, { it.first.id }))
                else -> list.sortedBy { it.first.name }
            }
            if (sortAsc) sorted else sorted.reversed()
        }
        val sumForYou = round2(effectiveAccounts.sumOf { if (it.second > 0) it.second else 0.0 })
        val sumOnYou = round2(effectiveAccounts.sumOf { if (it.second < 0) -it.second else 0.0 })
        val remaining = round2(sumForYou - sumOnYou)
        val headerTitle = if (folderFilteringEnabled && selectedFolder != null) selectedFolder.name else pageTitle

        // LEVEL 1 (Folders) & LEVEL 2 (Main Accounts List matching reference screenshot)
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: Title on start (right in RTL), Search / Print / Filter icons on end (left in RTL)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeHeaderBrush())
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (folderFilteringEnabled && selectedFolder != null) selectedFolderId = null else onBack()
                            },
                            modifier = Modifier.testTag("accounts_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = headerTitle,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                        )
                        if (showAccountList) {
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) searchQuery = ""
                                },
                                modifier = Modifier.testTag("accounts_search_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "بحث في الحسابات",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val dateLbl = when {
                                        dateFrom.isNotBlank() && dateTo.isNotBlank() -> "${formatDmySlash(dateFrom)} إلى ${formatDmySlash(dateTo)}"
                                        dateFrom.isNotBlank() -> "من ${formatDmySlash(dateFrom)}"
                                        dateTo.isNotBlank() -> "إلى ${formatDmySlash(dateTo)}"
                                        else -> "الكل"
                                    }
                                    val html = PrintHtmlTemplates.buildAccountsSummaryHtml(
                                        store = store,
                                        title = headerTitle,
                                        rows = effectiveAccounts,
                                        currencyName = cur.name,
                                        currencyRate = curRate,
                                        dateLabel = dateLbl
                                    )
                                    AndroidActions.printHtml(context, headerTitle, html, store.settings)
                                },
                                modifier = Modifier.testTag("accounts_print_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = "طباعة قائمة الحسابات",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = { showFilterPanel = !showFilterPanel },
                                modifier = Modifier.testTag("accounts_filter_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterAlt,
                                    contentDescription = "إظهار أو إخفاء الفلاتر",
                                    tint = if (showFilterPanel) GoldAccent else Color.White
                                )
                            }
                        }
                    }
                }

                if (showAccountList) {
                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.toEnglishDigits() },
                            placeholder = { Text("ابحث باسم الحساب أو رقم الهاتف...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("accounts_search_input")
                        )
                    }

                    if (showFilterPanel) {
                        // Compact Filter Card matching Screenshot 1
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Row 1: Period radio buttons + funnel reset icon
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AccountAmberRadioOption("يومي", periodMode == "day", { applyPeriodRange("day") })
                                    AccountAmberRadioOption("شهري", periodMode == "month", { applyPeriodRange("month") })
                                    AccountAmberRadioOption("الكل", periodMode == "all", { applyPeriodRange("all") })
                                    AccountAmberRadioOption("سنوي", periodMode == "year", { applyPeriodRange("year") })
                                    IconButton(
                                        onClick = {
                                            applyPeriodRange("all")
                                            sortField = "date"
                                            sortAsc = false
                                            filterByCurrency = false
                                            searchQuery = ""
                                        },
                                        modifier = Modifier.testTag("accounts_reset_filters_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterAlt,
                                            contentDescription = "إعادة ضبط الفلاتر",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                // Row 2: Sort dropdown + Ascending/Descending toggle pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val sorts = listOf(
                                        "date" to "ترتيب حسب التاريخ",
                                        "name" to "ترتيب حسب الاسم",
                                        "balance" to "ترتيب حسب الرصيد"
                                    )
                                    CompactDropdownBox(
                                        selectedLabel = sorts.find { it.first == sortField }?.second ?: "ترتيب حسب التاريخ",
                                        items = sorts,
                                        onSelect = { sortField = it.first },
                                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        ) {
                                            AccountAmberRadioOption("تصاعدي", sortAsc, { sortAsc = true })
                                            AccountAmberRadioOption("تنازلي", !sortAsc, { sortAsc = false })
                                        }
                                    }
                                }

                                // Row 3: Currency outlined dropdown + "حسب العملة" checkbox
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AccountCurrencyOutlinedDropdown(
                                        label = "العملة",
                                        selectedLabel = cur.displayLabel(),
                                        items = currencies.mapIndexed { i, c -> i to c.displayLabel() },
                                        onSelect = { curIdx = it.first },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { filterByCurrency = !filterByCurrency }
                                            .padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = filterByCurrency,
                                            onCheckedChange = { filterByCurrency = it },
                                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "حسب العملة",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Date Range Pill Bar matching Screenshot 1
                        AccountDateRangePillBar(
                            dateFrom = dateFrom,
                            dateTo = dateTo,
                            onDateFromChange = { dateFrom = it },
                            onDateToChange = { dateTo = it },
                            onPrevPeriod = { shiftPeriodRange(-1) },
                            onNextPeriod = { shiftPeriodRange(1) },
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    // Accounts Card List
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 90.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (effectiveAccounts.isEmpty()) {
                            item {
                                EmptyPlaceholder(
                                    "👥",
                                    if (searchQuery.isNotBlank()) "لا توجد حسابات مطابقة للبحث"
                                    else if (folderFilteringEnabled && selectedFolder != null) "لا توجد حسابات في هذا المكان"
                                    else "لا توجد حسابات بعد",
                                    "اضغط زر ＋ لإضافة حساب جديد"
                                )
                            }
                        } else {
                            items(effectiveAccounts, key = { it.first.id }) { (acc, displayBal) ->
                                val isBalPositive = displayBal > 0.0
                                val txnCount = acc.transactions.size
                                val shortCode = acc.id.toString().takeLast(3)

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { selectedAccountId = acc.id },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                lpAccount = acc
                                            }
                                        )
                                        .testTag("account_card_${acc.id}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                    shadowElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Right side in RTL: Circular blue-ringed phone call button
                                        IconButton(
                                            onClick = { AndroidActions.dialPhone(context, acc.phone) },
                                            modifier = Modifier.testTag("account_call_${acc.id}")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .border(1.8.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                    .padding(3.dp)
                                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Phone,
                                                    contentDescription = "اتصال بـ ${acc.name}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }

                                        // Main content column: Name/Limit + Balance + Action Row
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = acc.name,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 15.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (kind == "profitPartner" && (acc.partnerRole == "seller" || acc.partnerRole == "supplier")) {
                                                        val isSellerRole = acc.partnerRole == "seller"
                                                        val isAutoSynced = acc.sourceCustomerId != 0L
                                                        val badgeLabel = buildString {
                                                            append(if (isSellerRole) "ربح البياع" else "ربح المورد")
                                                            if (isAutoSynced) append(" • تلقائي")
                                                        }
                                                        val badgeColor = if (isSellerRole) MaterialTheme.colorScheme.primary else Color(0xFFB45309)
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = badgeColor.copy(alpha = 0.12f),
                                                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = badgeLabel,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = badgeColor,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "سقف المديونية: ${StoreRepository.fmt(acc.creditLimit)}" +
                                                            if (acc.phone.isNotBlank()) "  •  ${acc.phone}" else "",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = fmtNum(abs(displayBal)),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp,
                                                    color = when {
                                                        isBalPositive -> CashboxGreenText
                                                        displayBal < 0.0 -> CashboxRedText
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }

                                            // Bottom action icons row (RTL end/left: red code, count badge, +, message, edit)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                Text(
                                                    text = shortCode,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CashboxRedText
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(MaterialTheme.colorScheme.primary.darken(0.88f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "$txnCount",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.5.sp
                                                    )
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                IconButton(
                                                    onClick = {
                                                        selectedAccountId = acc.id
                                                        when (kind) {
                                                            "rentOwner" -> showRentDistribute = true
                                                            "customer" -> Unit
                                                            else -> addTxnMode = "debit"
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("account_quick_add_${acc.id}")
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = "إضافة معاملة",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val statusTxt = if (displayBal > 0.0) "لكم" else if (displayBal < 0.0) "عليكم" else "متزن"
                                                        val msg = "مرحباً ${acc.name}\nالرصيد الحالي ($statusTxt): ${fmtAmt(abs(displayBal))}"
                                                        AndroidActions.openWhatsApp(context, acc.phone, msg)
                                                    },
                                                    modifier = Modifier.testTag("account_msg_${acc.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Chat,
                                                        contentDescription = "إرسال رسالة رصيد",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { editingAccount = acc },
                                                    modifier = Modifier.testTag("account_edit_${acc.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.EditNote,
                                                        contentDescription = "تعديل الحساب",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ===== LEVEL 1: Folders Home with Long-Press =====
                    val folderBalances = accounts.map { acc ->
                        if (kind == "customer") StoreRepository.sellerControlBalance(acc, "sales") else acc.balance
                    }
                    val totalBalance = round2(folderBalances.sum())
                    val totalDebit = round2(folderBalances.sumOf { if (it > 0) it else 0.0 })
                    val totalCredit = round2(folderBalances.sumOf { if (it < 0) -it else 0.0 })
                    Column(
                        modifier = Modifier.weight(1f).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SummaryStatCard("", StoreRepository.fmt(totalDebit), GreenSuccess, Modifier.weight(1f))
                            SummaryStatCard("", StoreRepository.fmt(totalCredit), RedDanger, Modifier.weight(1f))
                            SummaryStatCard("", StoreRepository.fmt(abs(totalBalance)), if (totalBalance >= 0) GreenSuccess else RedDanger, Modifier.weight(1f))
                        }
                        val orderedFolders = remember(folders) {
                            folders.filterNot { isMainFolderName(it.name) } + folders.filter { isMainFolderName(it.name) }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 120.dp)
                        ) {
                            items(orderedFolders, key = { it.id }) { folder ->
                                val cnt = accounts.count { it.folderId == folder.id }
                                val isMain = isMainFolderName(folder.name)
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 124.dp)
                                        .combinedClickable(
                                            onClick = { selectedFolderId = folder.id },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                lpFolder = folder
                                            }
                                        )
                                        .testTag("folder_card_${folder.id}"),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isMain) 1.5.dp else 1.dp,
                                        color = if (isMain) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    shadowElevation = 2.dp
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        IconButton(
                                            onClick = { lpFolder = folder },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .testTag("folder_menu_${folder.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "خيارات مكان ${folder.name}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        if (isMain) MaterialTheme.colorScheme.secondaryContainer
                                                        else MaterialTheme.colorScheme.primaryContainer
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(if (isMain) "🗂️" else "📁", fontSize = 24.sp)
                                            }
                                            Text(
                                                folder.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text("$cnt حساب", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky Bottom Summary Bar matching Screenshot 1
                AccountBottomSummaryBar(
                    sumOnYouText = fmtNum(sumOnYou),
                    sumForYouText = fmtNum(sumForYou),
                    balanceText = fmtNum(abs(remaining)),
                    isBalanceForYou = remaining >= 0.0,
                    balanceSuffix = curShort,
                    trailingIcon = Icons.Default.AddCircleOutline,
                    trailingDesc = if (folderFilteringEnabled && selectedFolder == null) "إضافة مكان جديد" else "إضافة حساب جديد",
                    onMenuClick = { showBottomMenu = true },
                    onTrailingClick = {
                        if (folderFilteringEnabled && selectedFolder == null) showAddFolder = true
                        else showAddAccount = true
                    }
                )
            }

            // Circular Golden-Amber FAB floating above the bottom bar
            AccountAmberFab(
                onClick = {
                    if (folderFilteringEnabled && selectedFolder == null) showAddFolder = true
                    else showAddAccount = true
                },
                contentDescription = if (folderFilteringEnabled && selectedFolder == null) "إضافة مكان جديد" else "إضافة حساب جديد",
                testTag = if (folderFilteringEnabled && selectedFolder == null) "add_folder_fab" else "add_account_fab",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 68.dp)
                    .navigationBarsPadding()
            )
        }
    }

    if (showBottomMenu) {
        val menuItems = buildList {
            if (folderFilteringEnabled && selectedFolder == null) {
                add(LpSheetItem("📁", "إضافة مكان جديد") { showAddFolder = true })
            } else {
                add(LpSheetItem("➕", "إضافة حساب جديد") { showAddAccount = true })
                add(LpSheetItem("🔍", if (showSearchBar) "إخفاء البحث" else "بحث في الحسابات") { showSearchBar = !showSearchBar })
                add(LpSheetItem("🎛️", if (showFilterPanel) "إخفاء الفلاتر" else "إظهار الفلاتر") { showFilterPanel = !showFilterPanel })
                add(LpSheetItem("🔄", "إعادة ضبط الفلاتر") {
                    applyPeriodRange("all")
                    sortField = "date"
                    sortAsc = false
                    filterByCurrency = false
                    searchQuery = ""
                })
            }
        }
        ModalActionDialog(
            title = pageTitle,
            items = menuItems,
            onDismiss = { showBottomMenu = false }
        )
    }

    // ===== Long-Press / Menu Options for Folder =====
    lpFolder?.let { folder ->
        LongPressSheetDialog(
            title = folder.name,
            items = listOf(
                LpSheetItem("✏️", "تعديل اسم المكان") { renameFolderTarget = folder },
                LpSheetItem("🗑️", "حذف المكان", danger = true) { deleteFolderConfirm = folder }
            ),
            onDismiss = { lpFolder = null }
        )
    }

    deleteFolderConfirm?.let { folder ->
        val accCount = accounts.count { it.folderId == folder.id }
        val other = folders.firstOrNull { it.id != folder.id }
        AlertDialog(
            onDismissRequest = { deleteFolderConfirm = null },
            title = { Text("تأكيد حذف المكان") },
            text = {
                Text(
                    if (accCount > 0 && other != null)
                        "هل تريد حذف المكان \"${folder.name}\"؟ يحتوي المكان على $accCount حسابات وسيتم نقلها تلقائياً إلى مكان \"${other.name}\"."
                    else
                        "هل تريد حذف المكان \"${folder.name}\"؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val err = StoreRepository.deleteFolder(kind, folder.id, other?.id)
                        if (err != null) StoreRepository.showToast(err)
                        else {
                            if (selectedFolderId == folder.id) selectedFolderId = null
                            StoreRepository.showToast("تم حذف المكان")
                        }
                        deleteFolderConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteFolderConfirm = null }) { Text("إلغاء") } }
        )
    }

    renameFolderTarget?.let { folder ->
        var name by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { renameFolderTarget = null },
            title = { Text("تعديل اسم المكان") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.toEnglishDigits() }, label = { Text("اسم المكان") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) {
                        StoreRepository.showToast("يرجى إدخال اسم المكان أولاً")
                        return@Button
                    }
                    StoreRepository.renameFolder(kind, folder.id, name)
                    renameFolderTarget = null
                    StoreRepository.showToast("تم تعديل اسم المكان")
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { renameFolderTarget = null }) { Text("إلغاء") } }
        )
    }

    // ===== Long-Press Menu for Account Row (data.js line 1416) =====
    lpAccount?.let { acc ->
        val sheetItems = buildList {
            add(LpSheetItem("✎", "تعديل الحساب") { editingAccount = acc })
            add(LpSheetItem("🗑️", "حذف الحساب", danger = true) { deleteAccountConfirm = acc })
            add(LpSheetItem("🖨️", "طباعة كشف للفترة المحددة") {
                val html = PrintHtmlTemplates.buildAccountLedgerHtml(
                    store = store,
                    account = acc,
                    transactions = acc.transactions,
                    currencyName = defaultCurName,
                    currencyRate = currencies.find { it.name == defaultCurName }?.rate?.takeIf { it > 0 } ?: 1.0,
                    title = "كشف حساب",
                    isSupplierAccount = (kind == "supplier"),
                    accountKind = kind
                )
                AndroidActions.printHtml(context, "كشف حساب ${acc.name}", html, store.settings)
            })
            add(LpSheetItem("✔", "طباعة مصادقة حساب للفترة المحددة") {
                val html = PrintHtmlTemplates.buildAccountLedgerHtml(
                    store = store,
                    account = acc,
                    transactions = acc.transactions,
                    currencyName = defaultCurName,
                    currencyRate = currencies.find { it.name == defaultCurName }?.rate?.takeIf { it > 0 } ?: 1.0,
                    title = "مصادقة حساب",
                    isSupplierAccount = (kind == "supplier"),
                    accountKind = kind
                )
                AndroidActions.printHtml(context, "مصادقة حساب ${acc.name}", html, store.settings)
            })
            if (kind != "customer" && folderFilteringEnabled) {
                add(LpSheetItem("⎘", "نسخ الحساب إلى مكان آخر") { folderPickRequest = "copy" to acc })
                add(LpSheetItem("📁", "نقل الحساب إلى مكان آخر") { folderPickRequest = "move" to acc })
            }
        }
        LongPressSheetDialog(title = acc.name, items = sheetItems, onDismiss = { lpAccount = null })
    }

    folderPickRequest?.let { (mode, acc) ->
        val others = folders.filter { it.id != acc.folderId }
        if (others.isEmpty()) {
            StoreRepository.showToast("لا توجد أماكن أخرى")
            folderPickRequest = null
        } else {
            ModalActionDialog(
                title = if (mode == "copy") "نسخ الحساب إلى مكان" else "نقل الحساب إلى مكان",
                items = others.map { f ->
                    LpSheetItem("📁", f.name) {
                        val ok = StoreRepository.moveOrCopyAccountToFolder(kind, acc.id, f.id, isCopy = mode == "copy")
                        if (ok) {
                            StoreRepository.showToast(if (mode == "move") "تم نقل الحساب" else "تم نسخ الحساب")
                        }
                    }
                },
                onDismiss = { folderPickRequest = null }
            )
        }
    }

    deleteAccountConfirm?.let { acc ->
        AlertDialog(
            onDismissRequest = { deleteAccountConfirm = null },
            title = { Text("تأكيد حذف الحساب") },
            text = { Text("حذف الحساب \"${acc.name}\" وكل معاملاته؟") },
            confirmButton = {
                Button(
                    onClick = {
                        StoreRepository.deleteAccount(kind, acc.id)
                        if (selectedAccountId == acc.id) selectedAccountId = null
                        deleteAccountConfirm = null
                        StoreRepository.showToast("تم حذف الحساب")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteAccountConfirm = null }) { Text("إلغاء") } }
        )
    }

    // ===== Add Folder Dialog =====
    if (showAddFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFolder = false },
            title = { Text("إضافة مكان جديد") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.toEnglishDigits() }, label = { Text("اسم المكان") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) {
                        StoreRepository.showToast("يرجى إدخال اسم المكان أولاً")
                        return@Button
                    }
                    val created = StoreRepository.addFolder(kind, cleanName)
                    if (created != null) {
                        showAddFolder = false
                        StoreRepository.showToast("تمت إضافة المكان: $cleanName")
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddFolder = false }) { Text("إلغاء") } }
        )
    }

    // ===== Add / Edit Account Dialog =====
    if (showAddAccount || editingAccount != null) {
        val editing = editingAccount
        val orderedDialogFolders = remember(folders) {
            folders.filterNot { isMainFolderName(it.name) } + folders.filter { isMainFolderName(it.name) }
        }
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var phone by remember(editing) { mutableStateOf(editing?.phone ?: "") }
        var opening by remember(editing) { mutableStateOf("0") }
        var limit by remember(editing) { mutableStateOf(editing?.creditLimit?.toString() ?: "0") }
        var chosenFolderId by remember(editing, selectedFolderId) {
            mutableStateOf(
                editing?.folderId?.takeIf { id -> orderedDialogFolders.any { it.id == id } }
                    ?: selectedFolderId?.takeIf { id -> orderedDialogFolders.any { it.id == id } }
                    ?: ""
            )
        }
        var folderError by remember(editing, selectedFolderId) { mutableStateOf(false) }
        val isProfitPartner = kind == "profitPartner"
        var chosenPartnerRole by remember(editing, kind) {
            mutableStateOf(
                if (isProfitPartner) editing?.partnerRole?.takeIf { it == "supplier" || it == "seller" }.orEmpty()
                else ""
            )
        }
        var partnerRoleError by remember(editing, kind) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddAccount = false; editingAccount = null },
            title = {
                Text(
                    if (editing == null) "إضافة حساب جديد" else "تعديل الحساب",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.toEnglishDigits() },
                        label = { Text("الاسم *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.toEnglishDigits() },
                        label = { Text("رقم الهاتف") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_phone_input")
                    )
                    if (editing == null) {
                        OutlinedTextField(
                            value = opening,
                            onValueChange = { opening = it.toEnglishDigits() },
                            label = { Text("الرصيد الافتتاحي") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("account_opening_input")
                        )
                    }
                    OutlinedTextField(
                        value = limit,
                        onValueChange = { limit = it.toEnglishDigits() },
                        label = { Text("سقف المديونية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_limit_input")
                    )
                    if (isProfitPartner) {
                        ProfitPartnerRoleSelector(
                            selectedRole = chosenPartnerRole,
                            onRoleSelected = {
                                chosenPartnerRole = it
                                partnerRoleError = false
                            },
                            isError = partnerRoleError,
                            testTag = "profit_partner_role"
                        )
                    }
                    FolderSelectorField(
                        folders = orderedDialogFolders,
                        selectedFolderId = chosenFolderId,
                        onFolderSelected = {
                            chosenFolderId = it
                            folderError = false
                        },
                        isError = folderError,
                        testTag = "account_folder_picker"
                    )
                    if (folderError) {
                        Text(
                            text = "يجب اختيار المكان أولاً قبل إضافة الحساب.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isBlank()) { StoreRepository.showToast("أدخل الاسم"); return@Button }
                        if (isProfitPartner && chosenPartnerRole != "supplier" && chosenPartnerRole != "seller") {
                            partnerRoleError = true
                            StoreRepository.showToast("يجب تحديد الحساب (مورد أو بياع) أولاً")
                            return@Button
                        }
                        if (chosenFolderId.isBlank() || orderedDialogFolders.none { it.id == chosenFolderId }) {
                            folderError = true
                            StoreRepository.showToast("يجب اختيار المكان أولاً قبل إضافة الحساب")
                            return@Button
                        }
                        if (editing != null) {
                            StoreRepository.editAccount(
                                kind = kind,
                                accountId = editing.id,
                                name = name,
                                phone = phone,
                                creditLimit = limit.toDoubleOrNull() ?: 0.0,
                                folderId = chosenFolderId,
                                partnerRole = if (isProfitPartner) chosenPartnerRole else null
                            )
                            editingAccount = null
                            StoreRepository.showToast("تم تعديل الحساب")
                        } else {
                            val op = opening.toDoubleOrNull() ?: 0.0
                            StoreRepository.update { st ->
                                val targetFolders = StoreRepository.folderList(st, kind)
                                val targetFolder = chosenFolderId
                                    .takeIf { id -> id.isNotBlank() && targetFolders.any { it.id == id } }
                                    ?: return@update
                                val acc = Account(
                                    id = System.currentTimeMillis(),
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    balance = op,
                                    folderId = targetFolder,
                                    creditLimit = limit.toDoubleOrNull() ?: 0.0,
                                    partnerRole = if (isProfitPartner) chosenPartnerRole else ""
                                )
                                if (op != 0.0) {
                                    acc.transactions.add(
                                        AccountTxn(
                                            id = "OP",
                                            date = todayIso(),
                                            type = "رصيد افتتاحي",
                                            note = "رصيد بداية المدة",
                                            debit = if (op > 0) op else 0.0,
                                            credit = if (op < 0) -op else 0.0,
                                            balance = op,
                                            kind = if (kind == "customer") "sales" else ""
                                        )
                                    )
                                }
                                StoreRepository.accountList(st, kind).add(acc)
                            }
                            showAddAccount = false
                            StoreRepository.showToast("تم حفظ الحساب")
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("account_save_button")
                ) { Text("💾 حفظ") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddAccount = false; editingAccount = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("إلغاء") }
            }
        )
    }

    // ===== Add Transaction Dialog =====
    if (addTxnMode != null && selectedAccount != null) {
        var txnType by remember(addTxnMode) { mutableStateOf(addTxnMode!!) }
        var amount by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(todayIso()) }
        var note by remember { mutableStateOf("") }
        var selectedBox by remember { mutableStateOf(store.cashboxes.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { addTxnMode = null },
            title = { Text("إضافة معاملة — ${selectedAccount.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = txnType == "debit", onClick = { txnType = "debit" }, label = { Text("لكم (+)") })
                        FilterChip(selected = txnType == "credit", onClick = { txnType = "credit" }, label = { Text("عليكم (−)") })
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it.toEnglishDigits() }, label = { Text("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    VoucherDatePickerField(
                        label = "التاريخ",
                        dateIso = date,
                        onDateSelected = { date = it },
                        useCreamStyle = false,
                        testTag = "account_txn_date"
                    )
                    if (kind != "generalAccount") {
                        YafaceDropdown("الصندوق", store.cashboxes, selectedBox, { it.name }, { selectedBox = it })
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it.toEnglishDigits() }, label = { Text("البيان") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) { StoreRepository.showToast("أدخل مبلغاً صحيحاً"); return@Button }
                    StoreRepository.update { st ->
                        val acc = StoreRepository.accountList(st, kind).find { it.id == selectedAccount.id } ?: return@update
                        val isDebit = txnType == "debit"
                        acc.balance = round2(acc.balance + if (isDebit) amt else -amt)
                        val tid = "TX-${System.currentTimeMillis().toString().takeLast(6)}"
                        acc.transactions.add(
                            AccountTxn(
                                id = tid,
                                date = date,
                                type = if (isDebit) "مديونية" else "تسديد",
                                note = note,
                                debit = if (isDebit) amt else 0.0,
                                credit = if (isDebit) 0.0 else amt,
                                balance = acc.balance,
                                ref = tid,
                                kind = if (kind == "customer") "sales" else "",
                                currency = StoreRepository.accountKindCurrency(st, kind)
                            )
                        )
                        if (kind == "customer") StoreRepository.recomputeSellerSalesBalance(acc)
                        if (kind != "generalAccount" && !isDebit && selectedBox != null) {
                            st.cash.add(CashTransaction(date, "صرف", "${acc.name} — $note", -amt, selectedBox!!.id, StoreRepository.boxBase(st, selectedBox!!.id)))
                        }
                    }
                    addTxnMode = null
                    StoreRepository.showToast("تم حفظ المعاملة")
                }) { Text("حفظ المعاملة") }
            },
            dismissButton = { TextButton(onClick = { addTxnMode = null }) { Text("إلغاء") } }
        )
    }

}

@Composable
private fun FolderPillTotal(value: String, valueColor: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactDateField(value: String, placeholder: String, onValueChange: (String) -> Unit, modifier: Modifier) {
    var openDialog by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clickable { openDialog = true },
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = value.ifBlank { placeholder },
                fontSize = 11.sp,
                color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
    }
    if (openDialog) {
        EnglishDatePickerDialog(
            initialDateIso = value.ifBlank { todayIso() },
            onDateSelected = {
                onValueChange(it.toEnglishDigits())
                openDialog = false
            },
            onDismiss = { openDialog = false },
            onClear = {
                onValueChange("")
                openDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSelectorField(
    folders: List<Folder>,
    selectedFolderId: String,
    onFolderSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    testTag: String = "folder_selector"
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = remember(folders, selectedFolderId) {
        folders.find { it.id == selectedFolderId }?.name.orEmpty()
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            isError = isError,
            label = { Text("اختر المكان *") },
            placeholder = { Text("اختر مكان...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            folders.forEach { folder ->
                val isSelected = folder.id == selectedFolderId
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = folder.name,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    onClick = {
                        onFolderSelected(folder.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun ProfitPartnerRoleSelector(
    selectedRole: String,
    onRoleSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    testTag: String = "profit_partner_role"
) {
    val options = listOf("supplier" to "مورد", "seller" to "بياع")
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "تحديد الحساب *",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (roleKey, roleLabel) ->
                val isSelected = selectedRole == roleKey
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { onRoleSelected(roleKey) }
                        .testTag("${testTag}_$roleKey"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isError -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                            contentDescription = roleLabel,
                            tint = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isError -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = roleLabel,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        if (isError) {
            Text(
                text = "يجب تحديد الحساب (مورد أو بياع) أولاً قبل الحفظ.",
                color = MaterialTheme.colorScheme.error,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
