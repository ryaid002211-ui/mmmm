package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountLedgerView(
    kind: String,
    account: Account,
    pageTitle: String,
    onBack: () -> Unit,
    onOpenRemit: (String) -> Unit,
    onOpenTransferBetween: (String) -> Unit,
    onOpenEditAccount: (Account) -> Unit,
    onOpenAddTxn: (String) -> Unit, // "debit" or "credit"
    onOpenRentDistribute: () -> Unit
) {
    val store by StoreRepository.store.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val currencies = store.currencies.ifEmpty { listOf(CurrencyItem(store.settings.currency.ifBlank { "يمني قديم" }, 1.0)) }
    val defaultCurName = StoreRepository.accountKindCurrency(store, kind)
    val exchangeBaseLabel = StoreRepository.accountExchangeBaseCurrency(kind)
    val currencyOptions = remember(currencies, exchangeBaseLabel) {
        StoreRepository.buildLedgerCurrencyOptions(currencies, exchangeBaseLabel)
    }
    var selectedCurFilter by remember(kind, account.id) { mutableStateOf(StoreRepository.CURRENCY_FILTER_EXCHANGE) }
    val selectedCurOpt = currencyOptions.find { it.value == selectedCurFilter } ?: currencyOptions.first()
    val isAllFx = selectedCurFilter == StoreRepository.CURRENCY_FILTER_EXCHANGE
    val displayCurName = if (isAllFx) defaultCurName else selectedCurFilter
    val selectedCurIdx = remember(displayCurName, currencies) {
        currencies.indexOfFirst { StoreRepository.matchesCashCurrency(it.name, displayCurName, currencies) }.coerceAtLeast(0)
    }
    val fmtAmt: (Double) -> String = { v -> StoreRepository.fmtAmount(v, displayCurName) }
    val fmtNum: (Double) -> String = { v -> StoreRepository.fmt(v) }

    var sortField by remember { mutableStateOf("date") } // "date", "amount", "type"
    var sortDir by remember { mutableStateOf("desc") } // "desc", "asc"
    var period by remember { mutableStateOf("all") } // "all", "month", "year"
    var dateFrom by remember { mutableStateOf("") }
    var dateTo by remember { mutableStateOf("") }
    var showCarryPrior by remember { mutableStateOf(false) }
    var showFilterPanel by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showBottomMenu by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    var showManageCurrencies by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showGeneralVoucherDialog by remember { mutableStateOf(false) }
    var selectedIndices by remember { mutableStateOf(setOf<Int>()) }
    var longPressedTxnIdx by remember { mutableStateOf<Int?>(null) }
    var editTxnIdx by remember { mutableStateOf<Int?>(null) }
    var deleteConfirmIndices by remember { mutableStateOf<Set<Int>?>(null) }
    var transferTargetRequest by remember { mutableStateOf<Pair<String, Set<Int>>?>(null) } // "move"/"copy" to indices

    val applyPeriod: (String) -> Unit = { mode ->
        period = mode
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        when (mode) {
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

    val shiftPeriod: (Int) -> Unit = { step ->
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching {
            if (dateFrom.isNotBlank()) cal.time = sdf.parse(dateFrom) ?: cal.time
        }
        when (period) {
            "month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, step)
                val start = sdf.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = sdf.format(cal.time)
                dateFrom = start
                dateTo = end
            }
            "year" -> {
                val y = cal.get(Calendar.YEAR) + step
                dateFrom = "$y-01-01"
                dateTo = "$y-12-31"
            }
            else -> {
                cal.add(Calendar.DAY_OF_MONTH, step)
                val d = sdf.format(cal.time)
                dateFrom = d
                dateTo = d
            }
        }
    }

    val typeLabelOf: (AccountTxn) -> String = { t ->
        val raw = t.type.ifBlank { if (t.credit > 0.0) "عليكم" else "لكم" }
        when {
            t.debit > 0.0 && t.credit == 0.0 -> "له"
            t.credit > 0.0 && t.debit == 0.0 -> "عليه"
            raw == "فاتورة شراء" || raw == "مديونية" || raw == "إضافة مبلغ" || raw == "فاتورة مصروفات" || raw == "خرج شحن" || raw == "خرج القهوه جديد" || raw == "خرج القهوه" || raw == "خرج مكان البيع جديد" || raw == "رداع ← القهوه" || raw == "القهوه ← مكان بيع" || raw == "خرج رداع" || raw == "حوالة من الصندوق" -> "له"
            raw == "تسديد" -> "عليه"
            else -> raw
        }
    }
    val isTxnForYou: (AccountTxn) -> Boolean? = { t ->
        when {
            t.debit > 0.0 && t.credit == 0.0 -> true
            t.credit > 0.0 && t.debit == 0.0 -> false
            t.debit > t.credit -> true
            t.credit > t.debit -> false
            else -> null
        }
    }
    val dispDebitOf: (AccountTxn) -> Double = { t -> StoreRepository.accountTxnDisplayDebit(t, selectedCurFilter) }
    val dispCreditOf: (AccountTxn) -> Double = { t -> StoreRepository.accountTxnDisplayCredit(t, selectedCurFilter) }
    val amtOf: (AccountTxn) -> Double = { t ->
        val d = dispDebitOf(t)
        val c = dispCreditOf(t)
        if (t.type == "فاتورة شراء" || t.type == "فاتورة بيع") d else abs(d - c)
    }

    val allTxns = account.transactions
    val currencyTxns = remember(allTxns, selectedCurFilter, defaultCurName, currencies) {
        allTxns.mapIndexedNotNull { idx, t ->
            if (StoreRepository.matchesAccountCurrencyFilter(t, selectedCurFilter, defaultCurName, currencies)) idx to t else null
        }
    }
    val totalNetAll = remember(allTxns) { round2(allTxns.sumOf { it.debit - it.credit }) }
    val opening = remember(account.balance, totalNetAll, isAllFx) {
        if (isAllFx) round2(account.balance - totalNetAll) else 0.0
    }
    val runningBalanceByIdx = remember(currencyTxns, opening, selectedCurFilter) {
        val map = mutableMapOf<Int, Double>()
        var run = opening
        currencyTxns
            .sortedWith(compareBy({ it.second.date }, { it.first }))
            .forEach { (idx, t) ->
                run = round2(run + dispDebitOf(t) - dispCreditOf(t))
                map[idx] = run
            }
        map
    }

    val filteredRows = remember(currencyTxns, dateFrom, dateTo, sortField, sortDir, searchQuery, store, kind, account.id, selectedCurFilter) {
        val q = searchQuery.trim().lowercase()
        val base = currencyTxns.filter { (_, t) ->
            val inRange = (dateFrom.isBlank() || t.date >= dateFrom) && (dateTo.isBlank() || t.date <= dateTo)
            val matchesQuery = q.isBlank() ||
                t.note.lowercase().contains(q) ||
                t.type.lowercase().contains(q) ||
                t.date.contains(q) ||
                t.id.lowercase().contains(q) ||
                StoreRepository.resolveAccountTxnNote(store, kind, account.id, t).lowercase().contains(q)
            inRange && matchesQuery
        }
        val sign = if (sortDir == "asc") 1 else -1
        base.sortedWith { a, b ->
            val cmp = when (sortField) {
                "amount" -> amtOf(a.second).compareTo(amtOf(b.second))
                "type" -> typeLabelOf(a.second).compareTo(typeLabelOf(b.second))
                else -> a.second.date.compareTo(b.second.date)
            }
            (if (cmp != 0) cmp else a.first.compareTo(b.first)) * sign
        }
    }

    val priorBalance = remember(currencyTxns, opening, dateFrom, showCarryPrior, selectedCurFilter) {
        if (dateFrom.isNotBlank() && showCarryPrior) {
            round2(opening + currencyTxns.filter { it.second.date < dateFrom }.sumOf { dispDebitOf(it.second) - dispCreditOf(it.second) })
        } else null
    }

    val sumDebit = remember(filteredRows, selectedCurFilter) { round2(filteredRows.sumOf { dispDebitOf(it.second) }) }
    val sumCredit = remember(filteredRows, selectedCurFilter) { round2(filteredRows.sumOf { dispCreditOf(it.second) }) }
    val displayedNetBalance = remember(currencyTxns, opening, isAllFx, account.balance, selectedCurFilter) {
        if (isAllFx) account.balance
        else round2(opening + currencyTxns.sumOf { dispDebitOf(it.second) - dispCreditOf(it.second) })
    }
    val isVerified = account.verifiedAt.isNotBlank()

    val openTransferBetween: () -> Unit = {
        val prefix = when (kind) {
            "customer" -> "cus"
            "supplier" -> "sup"
            "expenseOwner" -> "eo"
            "profitPartner" -> "pp"
            else -> "ro"
        }
        onOpenTransferBetween("$prefix:${account.id}")
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ===== Top Header matching reference screenshot (Back + Account Name | Search, Print, Filter) =====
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
                        onClick = onBack,
                        modifier = Modifier.testTag("ledger_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                        Text(
                            text = account.name,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isVerified) {
                            Text(
                                text = "✓ مصادق ${formatDmyDash(account.verifiedAt)}",
                                color = LedgerBottomGreen,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.testTag("ledger_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "بحث في المعاملات",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            val html = PrintHtmlTemplates.buildAccountLedgerHtml(
                                store = store,
                                account = account,
                                transactions = filteredRows.map { (_, t) ->
                                    if (isAllFx) t else t.copy(
                                        debit = dispDebitOf(t),
                                        credit = dispCreditOf(t)
                                    )
                                },
                                currencyName = displayCurName,
                                currencyRate = 1.0,
                                title = if (isAllFx) "كشف حساب — صرف العملات" else "كشف حساب — $displayCurName",
                                isSupplierAccount = (kind == "supplier"),
                                accountKind = kind
                            )
                            AndroidActions.printHtml(context, "كشف حساب ${account.name}", html, store.settings)
                        },
                        modifier = Modifier.testTag("ledger_print_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "طباعة الكشف",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showFilterPanel = !showFilterPanel },
                        modifier = Modifier.testTag("ledger_filter_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = "إظهار أو إخفاء الفلاتر",
                            tint = if (showFilterPanel) GoldAccent else Color.White
                        )
                    }
                }
            }

            if (showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.toEnglishDigits() },
                    placeholder = { Text("ابحث في البيان أو التاريخ أو النوع...") },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("ledger_search_input")
                )
            }

            if (showFilterPanel) {
                // Compact Filter Card matching Screenshot 2
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Row 1: Outlined Currency Dropdown with floating label
                        AccountCurrencyOutlinedDropdown(
                            label = "العملة",
                            selectedLabel = selectedCurOpt.label,
                            items = currencyOptions.map { it.value to it.label },
                            onSelect = { selectedCurFilter = it.first }
                        )
                        // Row 2: شهري | الكل | رصيد سابق | سنوي | funnel sort icon
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AccountAmberRadioOption("شهري", period == "month", { applyPeriod("month") })
                            AccountAmberRadioOption("الكل", period == "all", { applyPeriod("all") })
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { showCarryPrior = !showCarryPrior }
                                    .padding(horizontal = 2.dp)
                            ) {
                                Checkbox(
                                    checked = showCarryPrior,
                                    onCheckedChange = { showCarryPrior = it },
                                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "رصيد سابق",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            AccountAmberRadioOption("سنوي", period == "year", { applyPeriod("year") })
                            IconButton(
                                onClick = { showSortSheet = true },
                                modifier = Modifier.testTag("ledger_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterAlt,
                                    contentDescription = "الترتيب والخيارات",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Date Range Pill Bar matching Screenshot 2
                AccountDateRangePillBar(
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    onDateFromChange = { dateFrom = it },
                    onDateToChange = { dateTo = it },
                    onPrevPeriod = { shiftPeriod(-1) },
                    onNextPeriod = { shiftPeriod(1) },
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            // Bulk selection bar when rows are selected
            if (selectedIndices.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = LedgerPriorBg,
                    border = BorderStroke(1.dp, Color(0xFFD9A441))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("محدد: ${selectedIndices.size}", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Color(0xFF5A3500))
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { selectedIndices = filteredRows.map { it.first }.toSet() }) { Text("الكل", fontSize = 11.sp) }
                        TextButton(onClick = { transferTargetRequest = "move" to selectedIndices }) { Text("نقل", fontSize = 11.sp) }
                        TextButton(onClick = { transferTargetRequest = "copy" to selectedIndices }) { Text("نسخ", fontSize = 11.sp) }
                        TextButton(onClick = { deleteConfirmIndices = selectedIndices }) { Text("حذف", fontSize = 11.sp, color = RedDanger) }
                        TextButton(onClick = { selectedIndices = emptySet() }) { Text("إلغاء", fontSize = 11.sp) }
                    }
                }
            }

            // Full-width Blue 4-Column Table Header matching Screenshot 2
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary.darken(0.88f))
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LedgerHeaderCell("النوع", Modifier.weight(0.21f), align = TextAlign.Start)
                LedgerHeaderCell("المبلغ", Modifier.weight(0.20f))
                LedgerHeaderCell("التفاصيل", Modifier.weight(0.37f))
                LedgerHeaderCell("الرصيد", Modifier.weight(0.22f), align = TextAlign.End)
            }

            // Compact 2-line Transaction Rows matching Screenshot 2
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                if (priorBalance != null) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LedgerPriorBg)
                                .padding(vertical = 10.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("رصيد سابق", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, modifier = Modifier.weight(0.41f))
                            Spacer(Modifier.weight(0.37f))
                            Text(
                                text = fmtNum(priorBalance),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = when {
                                    priorBalance > 0.0 -> CashboxGreenText
                                    priorBalance < 0.0 -> CashboxRedText
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.22f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }

                if (filteredRows.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("لا توجد معاملات مسجلة في هذه الفترة", color = TextMutedLight, fontSize = 13.5.sp)
                        }
                    }
                } else {
                    itemsIndexed(filteredRows, key = { _, pair -> pair.first }) { visualIdx, (origIdx, t) ->
                        val isSelected = origIdx in selectedIndices
                        val rowBg = when {
                            isSelected -> LpRowSelectedBg
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val lbl = typeLabelOf(t)
                        val forYou = isTxnForYou(t)
                        val rowAmountColor = when (forYou) {
                            true -> CashboxGreenText
                            false -> CashboxRedText
                            null -> MaterialTheme.colorScheme.onSurface
                        }
                        val rowBal = runningBalanceByIdx[origIdx] ?: t.balance
                        val rowBalColor = when {
                            rowBal > 0.0 -> CashboxGreenText
                            rowBal < 0.0 -> CashboxRedText
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val resolvedNote = StoreRepository.formatAccountTxnDualNote(
                            t,
                            StoreRepository.resolveAccountTxnNote(store, kind, account.id, t),
                            currencies
                        )
                        val refCode = t.id.takeIf { it.isNotBlank() }?.takeLast(4) ?: "${origIdx + 1}"

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .combinedClickable(
                                    onClick = {
                                        if (selectedIndices.isNotEmpty()) {
                                            selectedIndices = if (isSelected) selectedIndices - origIdx else selectedIndices + origIdx
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        longPressedTxnIdx = origIdx
                                    }
                                )
                                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)
                                .testTag("ledger_row_$origIdx")
                        ) {
                            // Top Line: Type | Amount | Details | Running Balance
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = rowAmountColor,
                                    textAlign = TextAlign.Start,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.21f)
                                )
                                Text(
                                    text = fmtNum(amtOf(t)),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = rowAmountColor,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.20f)
                                )
                                Text(
                                    text = resolvedNote.ifBlank { "—" },
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(0.37f).padding(horizontal = 4.dp)
                                )
                                Text(
                                    text = fmtNum(rowBal),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = rowBalColor,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.22f)
                                )
                            }

                            // Bottom Line: Date (right/start) | Ref Code (red) | Share, PDF, Edit icons (left/end)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatDmySlash(t.date),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = refCode,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CashboxRedText,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                IconButton(
                                    onClick = {
                                        val shareTxt = buildString {
                                            appendLine("سند معاملة — ${account.name}")
                                            appendLine("النوع: $lbl")
                                            appendLine("المبلغ: ${fmtAmt(amtOf(t))}")
                                            if (resolvedNote.isNotBlank()) appendLine("التفاصيل: $resolvedNote")
                                            appendLine("التاريخ: ${formatDmySlash(t.date)}")
                                            appendLine("الرصيد بعد المعاملة: ${fmtAmt(rowBal)}")
                                        }
                                        AndroidActions.shareText(context, "معاملة — ${account.name}", shareTxt)
                                    },
                                    modifier = Modifier.testTag("ledger_share_$origIdx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "مشاركة المعاملة",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val html = PrintHtmlTemplates.buildTxnVoucherHtml(
                                            store = store,
                                            accountName = account.name,
                                            typeLabel = if (forYou == true) "لكم" else if (forYou == false) "عليكم" else lbl,
                                            amountText = fmtAmt(amtOf(t)),
                                            noteText = resolvedNote,
                                            dateText = formatDmySlash(t.date),
                                            balanceAfterText = fmtAmt(rowBal),
                                            isForYou = forYou,
                                            balanceAfterValue = rowBal
                                        )
                                        AndroidActions.printHtml(context, "سند معاملة — ${account.name}", html, store.settings)
                                    },
                                    modifier = Modifier.testTag("ledger_pdf_$origIdx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "طباعة سند PDF",
                                        tint = CashboxRedText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editTxnIdx = origIdx },
                                    modifier = Modifier.testTag("ledger_edit_$origIdx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = "تعديل المعاملة",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                        if (visualIdx < filteredRows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }

            // ===== Sticky Bottom Summary Bar matching Screenshot 2 =====
            AccountBottomSummaryBar(
                sumOnYouText = fmtNum(sumCredit),
                sumForYouText = fmtNum(sumDebit),
                balanceText = fmtNum(abs(displayedNetBalance)),
                isBalanceForYou = displayedNetBalance >= 0.0,
                trailingIcon = if (kind == "generalAccount") Icons.Default.Add else Icons.Default.SwapHoriz,
                trailingDesc = if (kind == "generalAccount") "سند جديد" else "تحويل بين الحسابات",
                onMenuClick = { showBottomMenu = true },
                onTrailingClick = {
                    if (kind == "generalAccount") showGeneralVoucherDialog = true
                    else openTransferBetween()
                }
            )
        }

        // ===== Circular Golden-Amber FAB matching Screenshot 2 =====
        if (kind != "profitPartner") {
            AccountAmberFab(
                onClick = {
                    when (kind) {
                        "rentOwner" -> onOpenRentDistribute()
                        "generalAccount" -> showGeneralVoucherDialog = true
                        else -> showAddSheet = true
                    }
                },
                contentDescription = when (kind) {
                    "rentOwner" -> "معاملة خرج"
                    "generalAccount" -> "سند جديد"
                    else -> "معاملة جديدة"
                },
                testTag = if (kind == "generalAccount") "general_new_voucher_fab" else "ledger_add_fab",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 68.dp)
                    .navigationBarsPadding()
            )
        }
    }

    // Bottom Menu Sheet (preserves all account header actions cleanly)
    if (showBottomMenu) {
        val items = buildList {
            add(LpSheetItem("✏️", "تعديل الحساب") { onOpenEditAccount(account) })
            add(LpSheetItem(if (isVerified) "☑️" else "✓", if (isVerified) "إلغاء مصادقة الحساب" else "مصادقة الحساب") {
                val v = StoreRepository.toggleAccountVerified(kind, account.id)
                StoreRepository.showToast(if (v) "تمت مصادقة الحساب" else "تم إلغاء المصادقة")
            })
            add(LpSheetItem("💱", "إدارة العملات") { showManageCurrencies = true })
            if (kind != "generalAccount") {
                add(LpSheetItem("⇄", "تحويل بين الحسابات") { openTransferBetween() })
                add(LpSheetItem("💸", "حوالة / صرف") { onOpenRemit(if (kind == "expenseOwner") "expense" else kind) })
            }
            add(LpSheetItem("↕️", "ترتيب المعاملات") { showSortSheet = true })
        }
        ModalActionDialog(
            title = account.name,
            items = items,
            onDismiss = { showBottomMenu = false }
        )
    }

    if (showSortSheet) {
        ModalActionDialog(
            title = "ترتيب المعاملات",
            items = listOf(
                LpSheetItem("📅", if (sortField == "date") "✓ حسب التاريخ" else "حسب التاريخ") { sortField = "date" },
                LpSheetItem("💰", if (sortField == "amount") "✓ حسب المبلغ" else "حسب المبلغ") { sortField = "amount" },
                LpSheetItem("🏷️", if (sortField == "type") "✓ حسب النوع" else "حسب النوع") { sortField = "type" },
                LpSheetItem("⬇️", if (sortDir == "desc") "✓ تنازلي (الأحدث أولاً)" else "تنازلي (الأحدث أولاً)") { sortDir = "desc" },
                LpSheetItem("⬆️", if (sortDir == "asc") "✓ تصاعدي (الأقدم أولاً)" else "تصاعدي (الأقدم أولاً)") { sortDir = "asc" }
            ),
            onDismiss = { showSortSheet = false }
        )
    }

    // ===== Long-Press Action Sheet for Ledger Transaction Row =====
    longPressedTxnIdx?.let { idx ->
        val txn = account.transactions.getOrNull(idx)
        if (txn != null) {
            val title = "${typeLabelOf(txn)} — ${fmtAmt(amtOf(txn))}"
            LongPressSheetDialog(
                title = title,
                items = listOf(
                    LpSheetItem("🖨️", "طباعة سند المعاملة") {
                        val lbl = typeLabelOf(txn)
                        val balAfter = runningBalanceByIdx[idx] ?: txn.balance
                        val isForYou = when {
                            lbl == "لكم" -> true
                            lbl == "عليكم" -> false
                            txn.debit > txn.credit -> true
                            txn.credit > txn.debit -> false
                            else -> null
                        }
                        val html = PrintHtmlTemplates.buildTxnVoucherHtml(
                            store = store,
                            accountName = account.name,
                            typeLabel = lbl,
                            amountText = fmtAmt(amtOf(txn)),
                            noteText = StoreRepository.resolveAccountTxnNote(store, kind, account.id, txn),
                            dateText = formatDmyDash(txn.date),
                            balanceAfterText = fmtAmt(balAfter),
                            isForYou = isForYou,
                            balanceAfterValue = balAfter
                        )
                        AndroidActions.printHtml(context, "سند معاملة — ${account.name}", html, store.settings)
                    },
                    LpSheetItem("✏️", "تعديل المعاملة") { editTxnIdx = idx },
                    LpSheetItem("☑️", "تحديد المعاملة") { selectedIndices = selectedIndices + idx },
                    LpSheetItem("▣", "تحديد الكل في الحساب الحالي") { selectedIndices = filteredRows.map { it.first }.toSet() },
                    LpSheetItem("📂", "نقل المعاملة إلى حساب آخر") { transferTargetRequest = "move" to setOf(idx) },
                    LpSheetItem("⎘", "نسخ المعاملة إلى حساب آخر") { transferTargetRequest = "copy" to setOf(idx) },
                    LpSheetItem("🗑️", "حذف المعاملة", danger = true) { deleteConfirmIndices = setOf(idx) }
                ),
                onDismiss = { longPressedTxnIdx = null }
            )
        }
    }

    if (showGeneralVoucherDialog && kind == "generalAccount") {
        GeneralAccountVoucherDialog(
            account = account,
            store = store,
            initialCurrencyIndex = selectedCurIdx,
            onDismiss = { showGeneralVoucherDialog = false }
        )
    }

    if (showAddSheet) {
        val sheetItems = when (kind) {
            "supplier" -> listOf(
                LpSheetItem("＋", "لكم (إضافة +)") { StoreRepository.showToast("قريباً") },
                LpSheetItem("💵", "تسديد مورد") { onOpenRemit("supplier") }
            )
            "expenseOwner" -> listOf(
                LpSheetItem("＋", "لكم (إضافة +)") { StoreRepository.showToast("قريباً") },
                LpSheetItem("💵", "تسديد مصروف") { onOpenRemit("expense") }
            )
            else -> listOf(
                LpSheetItem("＋", "لكم (إضافة +)") { onOpenAddTxn("debit") },
                LpSheetItem("💵", "عليكم (تسديد −)") { onOpenAddTxn("credit") }
            )
        }
        ModalActionDialog(
            title = "معاملة جديدة",
            items = sheetItems,
            onDismiss = { showAddSheet = false }
        )
    }

    editTxnIdx?.let { idx ->
        val txn = account.transactions.getOrNull(idx)
        if (txn != null) {
            var dateStr by remember(idx) { mutableStateOf(txn.date) }
            var noteStr by remember(idx) { mutableStateOf(txn.note) }
            AlertDialog(
                onDismissRequest = { editTxnIdx = null },
                title = { Text("تعديل المعاملة (التاريخ والبيان)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoucherDatePickerField(
                            label = "التاريخ",
                            dateIso = dateStr,
                            onDateSelected = { dateStr = it },
                            useCreamStyle = false,
                            testTag = "edit_txn_date"
                        )
                        OutlinedTextField(value = noteStr, onValueChange = { noteStr = it.toEnglishDigits() }, label = { Text("البيان") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val err = StoreRepository.editAccountTxn(kind, account.id, idx, dateStr, noteStr)
                        if (err != null) StoreRepository.showToast(err)
                        else {
                            editTxnIdx = null
                            StoreRepository.showToast("تم تعديل المعاملة")
                        }
                    }) { Text("حفظ التعديل") }
                },
                dismissButton = { TextButton(onClick = { editTxnIdx = null }) { Text("إلغاء") } }
            )
        }
    }

    deleteConfirmIndices?.let { indices ->
        AlertDialog(
            onDismissRequest = { deleteConfirmIndices = null },
            title = { Text("تأكيد الحذف") },
            text = { Text(if (indices.size == 1) "حذف هذه المعاملة؟" else "حذف ${indices.size} معاملة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        StoreRepository.deleteAccountTxns(kind, account.id, indices)
                        selectedIndices = emptySet()
                        deleteConfirmIndices = null
                        StoreRepository.showToast("تم حذف المعاملة")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmIndices = null }) { Text("إلغاء") } }
        )
    }

    transferTargetRequest?.let { (op, indices) ->
        val others = StoreRepository.accountList(store, kind).filter { it.id != account.id }
        if (others.isEmpty()) {
            StoreRepository.showToast("لا توجد حسابات أخرى")
            transferTargetRequest = null
        } else {
            ModalActionDialog(
                title = if (op == "copy") "نسخ إلى حساب" else "نقل إلى حساب",
                items = others.map { target ->
                    LpSheetItem("👤", target.name) {
                        val ok = StoreRepository.transferAccountTxns(kind, account.id, target.id, indices, isCopy = op == "copy")
                        if (ok) {
                            selectedIndices = emptySet()
                            StoreRepository.showToast(if (op == "copy") "تم نسخ المعاملة" else "تم نقل المعاملة")
                        }
                    }
                },
                onDismiss = { transferTargetRequest = null }
            )
        }
    }

    if (showManageCurrencies) {
        var newName by remember { mutableStateOf("") }
        var newSymbol by remember { mutableStateOf("") }
        var newRate by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showManageCurrencies = false },
            title = { Text("إدارة العملات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    store.currencies.forEach { c ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(c.displayLabel(), fontWeight = FontWeight.Bold)
                                if (c.symbol.isNotBlank() && c.symbol.trim() != c.name) {
                                    Text("الاسم: ${c.name}", color = TextMutedLight, fontSize = 11.sp)
                                }
                            }
                            Text("السعر: ${StoreRepository.fmt(c.rate)}", color = TextMutedLight, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(value = newName, onValueChange = { newName = it.toEnglishDigits() }, label = { Text("اسم العملة") }, singleLine = true)
                    OutlinedTextField(value = newSymbol, onValueChange = { newSymbol = it.toEnglishDigits() }, label = { Text("رمز اختصار العملة") }, placeholder = { Text("مثال: ر.ي، ي، س، $") }, singleLine = true)
                    OutlinedTextField(value = newRate, onValueChange = { newRate = it.toEnglishDigits() }, label = { Text("سعر الصرف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val r = newRate.toDoubleOrNull() ?: 0.0
                    if (newName.isNotBlank() && r > 0.0) {
                        val cleanName = newName.trim()
                        val cleanSymbol = newSymbol.trim()
                        StoreRepository.update { st ->
                            val existing = st.currencies.find { it.name == cleanName }
                            if (existing != null) {
                                existing.rate = r
                                if (cleanSymbol.isNotBlank()) existing.symbol = cleanSymbol
                            } else {
                                st.currencies.add(CurrencyItem(cleanName, r, cleanSymbol))
                            }
                        }
                        newName = ""; newSymbol = ""; newRate = "1"
                        StoreRepository.showToast("تم حفظ العملة")
                    }
                }) { Text("إضافة / تحديث") }
            },
            dismissButton = { TextButton(onClick = { showManageCurrencies = false }) { Text("إغلاق") } }
        )
    }
}

@Composable
private fun LedgerHeaderCell(text: String, modifier: Modifier, align: TextAlign = TextAlign.Center) {
    Text(
        text = text,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 12.5.sp,
        textAlign = align,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
fun <T> CompactDropdownBox(
    selectedLabel: String,
    items: List<T>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    labelOf: (T) -> String = { if (it is Pair<*, *>) it.second.toString() else it.toString() },
    borderColor: Color = Color(0xFFCBD5E1)
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .clickable(enabled = items.isNotEmpty()) { expanded = true },
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1E293B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(labelOf(item)) },
                    onClick = { onSelect(item); expanded = false }
                )
            }
        }
    }
}
