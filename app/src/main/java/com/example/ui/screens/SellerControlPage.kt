package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.AndroidActions
import com.example.ui.LongPressSheetDialog
import com.example.ui.LpSheetItem
import com.example.ui.ModalActionDialog
import com.example.ui.PrintHtmlBusinessTemplates
import com.example.ui.PrintHtmlTemplates
import com.example.ui.formatDmyDash
import com.example.ui.formatDmySlash
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

private val CtlNavyBar = Color(0xFF0B3B73)
private val CtlNavyDark = Color(0xFF072A55)
private val CtlPageBg = Color(0xFFEBF0F6)
private val CtlPillBlue = Color(0xFF0E4F94)
private val CtlBorder = Color(0xFFB8C7DB)
private val BranchGreen = Color(0xFF2E7D32)
private val BranchRed = Color(0xFFC0392B)

internal val CTL_TYPES = mapOf(
    "sales" to "عليكم",
    "p1" to "أرباح وسحوبات 1",
    "p2" to "أرباح وسحوبات 2"
)

internal val CTL_TITLES = mapOf(
    "sales" to "حوالات المبيعات الأسبوعية",
    "p1" to "الأرباح والسحوبات - قسم المورد",
    "p2" to "الأرباح والسحوبات - قسم البياع"
)

internal data class ControlRow(
    val date: String,
    val type: String,
    val amount: Double,
    val debit: Double,
    val credit: Double,
    val note: String,
    val pending: Boolean,
    val groupId: String? = null,
    val balance: Double = 0.0,
    val txnIndex: Int = -1
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SellerControlPage(
    customer: Account,
    store: YafaceStore,
    kind: String,
    onBack: () -> Unit,
    onOpenRemit: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val baseCur = StoreRepository.accountKindCurrency(store, "customer")
    val currencies = store.currencies.ifEmpty { listOf(CurrencyItem(baseCur.ifBlank { "يمني جديد" }, 1.0)) }
    val salesCurOptions = remember(currencies) {
        StoreRepository.buildLedgerCurrencyOptions(currencies, StoreRepository.accountExchangeBaseCurrency("customer"))
    }
    var selectedCurFilter by remember(kind, customer.id) { mutableStateOf(StoreRepository.CURRENCY_FILTER_EXCHANGE) }
    val selectedCurOpt = salesCurOptions.find { it.value == selectedCurFilter } ?: salesCurOptions.first()
    val displayCurName = if (selectedCurFilter == StoreRepository.CURRENCY_FILTER_EXCHANGE) baseCur else selectedCurFilter
    val money: (Double) -> String = { v -> StoreRepository.fmtAmount(v, baseCur) }

    var sortField by remember(kind, customer.id) { mutableStateOf("التاريخ") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var ctlSort by remember(kind, customer.id) { mutableStateOf("desc") }
    var periodFilter by remember(kind, customer.id) { mutableStateOf("all") } // "all", "monthly", "yearly"
    var dateFrom by remember(kind, customer.id) { mutableStateOf("") }
    var dateTo by remember(kind, customer.id) { mutableStateOf("") }
    var searchQuery by remember(kind, customer.id) { mutableStateOf("") }
    var showPrevBalance by remember(kind, customer.id) { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var pendingPostTarget by remember { mutableStateOf<ControlRow?>(null) }
    var showPayProfitDialog by remember { mutableStateOf(false) }
    var showPayFromProfitPartnerDialog by remember { mutableStateOf(false) }
    var showPayToRentAccountDialog by remember { mutableStateOf(false) }
    var showSalesActionsSheet by remember { mutableStateOf(false) }
    var showSendProfitDialog by remember { mutableStateOf(false) }

    var longPressedRow by remember(kind, customer.id) { mutableStateOf<ControlRow?>(null) }
    var editTargetRow by remember(kind, customer.id) { mutableStateOf<ControlRow?>(null) }
    var deleteConfirmIndices by remember(kind, customer.id) { mutableStateOf<Set<Int>?>(null) }
    var selectedIndices by remember(kind, customer.id) { mutableStateOf(setOf<Int>()) }
    val inSelectionMode = selectedIndices.isNotEmpty()

    BackHandler {
        if (inSelectionMode) selectedIndices = emptySet() else onBack()
    }

    val typeLabel = CTL_TYPES[kind] ?: ""
    val titleLabel = CTL_TITLES[kind] ?: ""
    val gs = remember(store.dayGroups, customer.id, refreshTick) { StoreRepository.copiedGroupsFor(store, customer) }

    val today = remember { todayIso() }
    val currentMonthPrefix = today.take(7)
    val currentYearPrefix = today.take(4)

    val applySalesPeriod: (String) -> Unit = { mode ->
        periodFilter = mode
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        when (mode) {
            "monthly" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = sdf.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = sdf.format(cal.time)
                dateFrom = start
                dateTo = end
            }
            "yearly" -> {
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

    val shiftSalesPeriod: (Int) -> Unit = { step ->
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching {
            if (dateFrom.isNotBlank()) cal.time = sdf.parse(dateFrom) ?: cal.time
        }
        when (periodFilter) {
            "monthly" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, step)
                val start = sdf.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = sdf.format(cal.time)
                dateFrom = start
                dateTo = end
            }
            "yearly" -> {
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

    val inPeriod: (String) -> Boolean = { d ->
        if (kind == "sales") {
            val fromOk = dateFrom.isBlank() || d >= dateFrom
            val toOk = dateTo.isBlank() || d <= dateTo
            fromOk && toOk
        } else {
            when (periodFilter) {
                "monthly" -> d.startsWith(currentMonthPrefix)
                "yearly" -> d.startsWith(currentYearPrefix)
                else -> true
            }
        }
    }

    val allPosted = remember(customer.transactions, store.dayGroups, kind, refreshTick, selectedCurFilter, baseCur, currencies) {
        customer.transactions.mapIndexedNotNull { idx, t ->
            if (!StoreRepository.isSellerControlTxn(t, kind)) return@mapIndexedNotNull null
            if (kind == "sales" && !StoreRepository.matchesAccountCurrencyFilter(t, selectedCurFilter, baseCur, currencies)) {
                return@mapIndexedNotNull null
            }
            val dispDebit = if (kind == "sales") StoreRepository.accountTxnDisplayDebit(t, selectedCurFilter) else t.debit
            val dispCredit = if (kind == "sales") StoreRepository.accountTxnDisplayCredit(t, selectedCurFilter) else t.credit
            val v = abs(dispDebit - dispCredit)
            val rowType = if (dispDebit >= dispCredit) "لكم" else "عليكم"
            val grp = when {
                t.groupId.isNotBlank() -> store.dayGroups.find { it.id == t.groupId }
                t.id.startsWith("TR-SALES-") -> store.dayGroups.find { it.id == t.id.removePrefix("TR-SALES-") }
                t.id.startsWith("TR-P1-") -> store.dayGroups.find { it.id == t.id.removePrefix("TR-P1-") }
                t.id.startsWith("TR-P2-") -> store.dayGroups.find { it.id == t.id.removePrefix("TR-P2-") }
                else -> null
            }
            val baseDetailNote = if (grp != null && (grp.start.isNotBlank() || grp.end.isNotBlank())) {
                val startTxt = formatDmySlash(grp.start.ifBlank { t.date })
                val endTxt = formatDmySlash(grp.end.ifBlank { t.date })
                "من تاريخ $startTxt\nإلى تاريخ $endTxt"
            } else {
                listOf(t.note, t.ref).filter { it.isNotBlank() }.distinct().joinToString(" — ")
            }
            val detailNote = if (kind == "sales") {
                StoreRepository.formatAccountTxnDualNote(t, baseDetailNote, currencies)
            } else {
                baseDetailNote
            }
            ControlRow(
                date = t.date,
                type = rowType,
                amount = if (dispDebit >= dispCredit) v else -v,
                debit = dispDebit,
                credit = dispCredit,
                note = detailNote,
                pending = false,
                txnIndex = idx
            )
        }
    }

    val prevBalance = remember(allPosted, kind, periodFilter, dateFrom, currentMonthPrefix, currentYearPrefix) {
        if (kind == "sales") {
            if (dateFrom.isNotBlank()) {
                round2(allPosted.filter { it.date < dateFrom }.sumOf { it.debit - it.credit })
            } else 0.0
        } else {
            when (periodFilter) {
                "monthly" -> round2(allPosted.filter { it.date < "$currentMonthPrefix-01" }.sumOf { it.debit - it.credit })
                "yearly" -> round2(allPosted.filter { it.date < "$currentYearPrefix-01-01" }.sumOf { it.debit - it.credit })
                else -> 0.0
            }
        }
    }

    val posted = remember(allPosted, kind, periodFilter, dateFrom, dateTo, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allPosted.filter { r ->
            if (!inPeriod(r.date)) return@filter false
            if (kind == "sales" && q.isNotBlank()) {
                val hay = "${r.type} ${r.note} ${r.date} ${formatDmySlash(r.date)} ${abs(r.amount)}".lowercase()
                hay.contains(q)
            } else true
        }
    }

    val pending = remember { emptyList<ControlRow>() }

    val sumD = remember(posted) { round2(posted.sumOf { it.debit }) }
    val sumC = remember(posted) { round2(posted.sumOf { it.credit }) }
    val netBalance = round2((if (showPrevBalance) prevBalance else 0.0) + sumD - sumC)

    val shownRows = remember(posted, pending, ctlSort, sortField, showPrevBalance, prevBalance) {
        var run = if (showPrevBalance) prevBalance else 0.0
        val computed = (posted + pending)
            .sortedWith(compareBy<ControlRow> { it.date }.thenBy { if (it.pending) 1 else 0 })
            .map { r ->
                if (!r.pending) {
                    run = round2(run + r.debit - r.credit)
                    r.copy(balance = run)
                } else r
            }
        val sorted = when (sortField) {
            "المبلغ" -> computed.sortedBy { abs(it.amount) }
            "النوع" -> computed.sortedBy { it.type }
            else -> computed.sortedBy { it.date }
        }
        if (ctlSort == "asc") sorted else sorted.reversed()
    }

    val printNow: () -> Unit = {
        val html = PrintHtmlBusinessTemplates.buildSellerControlPageHtml(
            store = store,
            customer = customer,
            kind = kind,
            titleLabel = titleLabel,
            sumD = sumD,
            sumC = sumC,
            rows = shownRows.map { r ->
                PrintHtmlBusinessTemplates.CtlPrintRow(
                    date = r.date,
                    type = r.type,
                    amount = r.amount,
                    note = r.note,
                    pending = r.pending,
                    balance = r.balance,
                    debit = r.debit,
                    credit = r.credit
                )
            }
        )
        AndroidActions.printHtml(context, "${customer.name} — $titleLabel", html, store.settings)
    }

    val postAllPending: () -> Unit = {
        val count = StoreRepository.postAllPendingSellerControl(customer.id, kind)
        if (count > 0) StoreRepository.showToast("تم ترحيل $count مجموعة إلى حساب البياع")
        else StoreRepository.showToast("لا توجد مبالغ معلّقة للترحيل")
        refreshTick++
    }

    if (kind == "sales") {
        SalesWeeklyLedgerContent(
            customer = customer,
            store = store,
            titleLabel = titleLabel,
            rows = shownRows,
            prevBalance = prevBalance,
            sumDebit = sumD,
            sumCredit = sumC,
            netBalance = netBalance,
            currencyOptions = salesCurOptions,
            selectedCurFilter = selectedCurFilter,
            onSelectCurFilter = { selectedCurFilter = it },
            curName = displayCurName,
            periodFilter = periodFilter,
            onSelectPeriod = applySalesPeriod,
            dateFrom = dateFrom,
            dateTo = dateTo,
            onDateFromChange = { dateFrom = it },
            onDateToChange = { dateTo = it },
            onPrevPeriod = { shiftSalesPeriod(-1) },
            onNextPeriod = { shiftSalesPeriod(1) },
            showPrevBalance = showPrevBalance,
            onTogglePrevBalance = { showPrevBalance = it },
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            sortField = sortField,
            onSortFieldChange = { sortField = it },
            ctlSort = ctlSort,
            onCtlSortChange = { ctlSort = it },
            selectedIndices = selectedIndices,
            onSelectedIndicesChange = { selectedIndices = it },
            onDeleteSelected = { deleteConfirmIndices = it },
            onLongPressRow = { longPressedRow = it },
            onEditRow = { editTargetRow = it },
            onPrint = printNow,
            onOpenActionsSheet = { showSalesActionsSheet = true },
            onOpenTransferDialog = { showPayProfitDialog = true },
            onOpenRemit = { onOpenRemit("customer") },
            onOpenPayFromProfit = { showPayFromProfitPartnerDialog = true },
            onOpenPayToRent = { showPayToRentAccountDialog = true },
            onBack = onBack
        )
    } else {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CtlPageBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navy Bar matching Screenshots 3, 4, 5
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(CtlNavyBar, CtlNavyDark)))
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CtlHeaderIconBtn(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", "control_page_back_button", onBack)
                Text(
                    text = titleLabel,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                )
                CtlHeaderIconBtn(Icons.Default.Print, "طباعة", "control_page_print_button", printNow)
            }

            // Scrollable main content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .padding(bottom = 86.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Sort Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CtlBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ترتيب حسب:", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .clickable { sortMenuOpen = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFF94A3B8))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(sortField, fontSize = 12.5.sp, color = Color(0xFF0F172A), fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color(0xFF475569))
                                }
                            }
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                listOf("التاريخ", "المبلغ", "النوع").forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            sortField = option
                                            sortMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        CtlTogglePill("تنازلي", ctlSort == "desc") { ctlSort = "desc" }
                        CtlTogglePill("تصاعدي", ctlSort == "asc") { ctlSort = "asc" }
                    }
                }

                // Filter Card: رصيد سابق + سنوي / شهري / الكل
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CtlBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { showPrevBalance = !showPrevBalance }
                        ) {
                            Checkbox(
                                checked = showPrevBalance,
                                onCheckedChange = { showPrevBalance = it },
                                colors = CheckboxDefaults.colors(checkedColor = CtlNavyBar)
                            )
                            Text("رصيد سابق", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CtlTogglePill("سنوي", periodFilter == "yearly") { periodFilter = "yearly" }
                            CtlTogglePill("شهري", periodFilter == "monthly") { periodFilter = "monthly" }
                            CtlTogglePill("الكل", periodFilter == "all") { periodFilter = "all" }
                        }
                    }
                }

                // Multi-select toolbar when one or more rows are selected
                if (inSelectionMode) {
                    val selectableIndices = shownRows.filter { !it.pending && it.txnIndex >= 0 }.map { it.txnIndex }.toSet()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = CtlNavyBar,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { selectedIndices = emptySet() },
                                modifier = Modifier.testTag("ctl_selection_clear_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "إلغاء التحديد", tint = Color.White)
                            }
                            Text(
                                text = "المحدد: ${selectedIndices.size}",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { selectedIndices = selectableIndices },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ctl_selection_all_btn")
                            ) {
                                Icon(
                                    Icons.Default.SelectAll,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("الكل", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            TextButton(
                                onClick = { deleteConfirmIndices = selectedIndices },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ctl_selection_delete_btn")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("مسح", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // 4-Column Navy-Header Card Table
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CtlBorder),
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CtlNavyBar)
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("النوع", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                            Text("المبلغ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                            Text("التفصيل", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.4f), textAlign = TextAlign.Center)
                            Text("الرصيد التراكمي", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.1f), textAlign = TextAlign.Center)
                        }

                        if (shownRows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لا توجد معاملات مسجلة في هذه الفترة",
                                    color = Color(0xFF64748B),
                                    fontSize = 13.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            if (showPrevBalance && prevBalance != 0.0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF1F5F9))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("رصيد سابق", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                    Text("—", fontSize = 11.5.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                    Text("ما قبل الفترة", fontSize = 11.5.sp, color = Color(0xFF475569), modifier = Modifier.weight(1.4f), textAlign = TextAlign.Center)
                                    Text(
                                        text = money(prevBalance),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            prevBalance > 0.0 -> BranchGreen
                                            prevBalance < 0.0 -> BranchRed
                                            else -> Color(0xFF1E293B)
                                        },
                                        modifier = Modifier.weight(1.1f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                            }

                            shownRows.forEachIndexed { idx, r ->
                                val isSelected = !r.pending && r.txnIndex >= 0 && r.txnIndex in selectedIndices
                                val rowBg = when {
                                    isSelected -> CtlNavyBar.copy(alpha = 0.12f)
                                    idx % 2 == 1 -> Color(0xFFF8FAFC)
                                    else -> Color.White
                                }
                                val valueColor = when {
                                    r.debit > r.credit -> BranchGreen
                                    r.credit > r.debit -> BranchRed
                                    else -> Color(0xFF1E293B)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(rowBg)
                                        .alpha(if (r.pending) 0.72f else 1f)
                                        .combinedClickable(
                                            onClick = {
                                                if (inSelectionMode && !r.pending && r.txnIndex >= 0) {
                                                    selectedIndices = if (isSelected) {
                                                        selectedIndices - r.txnIndex
                                                    } else {
                                                        selectedIndices + r.txnIndex
                                                    }
                                                } else if (r.pending && r.groupId != null) {
                                                    pendingPostTarget = r
                                                }
                                            },
                                            onLongClick = {
                                                if (!r.pending && r.txnIndex >= 0) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    longPressedRow = r
                                                }
                                            }
                                        )
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag("ctl_txn_row_$idx"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "محدد",
                                                    tint = CtlNavyBar,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(r.type, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = valueColor, textAlign = TextAlign.Center)
                                        }
                                        Text(formatDmySlash(r.date), fontSize = 9.5.sp, color = Color(0xFF64748B), textAlign = TextAlign.Center)
                                    }
                                    Text(
                                        text = money(abs(r.amount)),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = valueColor,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = r.note.ifBlank { "—" },
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = Color(0xFF334155),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.4f),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (r.pending) "—" else money(r.balance),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            r.pending -> Color(0xFF64748B)
                                            r.balance > 0.0 -> BranchGreen
                                            r.balance < 0.0 -> BranchRed
                                            else -> Color(0xFF1E293B)
                                        },
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                }
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                            }
                        }
                    }
                }
            }

            // Bottom Floating Action Pills + Navy Totals Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                if (kind != "sales") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (kind) {
                            "p1" -> {
                                CtlFloatingPill(
                                    text = "إرسال ربح المورد",
                                    testTag = "p1_send_supplier_profit_btn"
                                ) { showSendProfitDialog = true }
                            }

                            "p2" -> {
                                CtlFloatingPill(
                                    text = "إرسال إلى ربح البياع",
                                    testTag = "p2_send_seller_profit_btn"
                                ) { showSendProfitDialog = true }
                            }
                        }
                    }
                }

                // Bottom Navy Totals Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CtlNavyBar)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            text = money(sumD),
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = money(sumC),
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = money(abs(netBalance)),
                            color = if (netBalance >= 0.0) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (kind == "sales") {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            FloatingActionButton(
                onClick = { showSalesActionsSheet = true },
                shape = CircleShape,
                containerColor = CtlNavyBar,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp, pressedElevation = 10.dp),
                modifier = Modifier
                    .align(if (isRtl) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(
                        start = if (isRtl) 16.dp else 0.dp,
                        end = if (isRtl) 0.dp else 16.dp,
                        bottom = 60.dp
                    )
                    .navigationBarsPadding()
                    .size(56.dp)
                    .testTag("sales_actions_circular_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "عمليات وحوالات المبيعات",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
    }

    // Internal Transfer Dialog: تسديد من الأرباح للبياع (sales = لكم +, p2 = عليكم -)
    if (showPayProfitDialog) {
        var amtStr by remember { mutableStateOf("") }
        var noteStr by remember { mutableStateOf("") }
        var dateStr by remember { mutableStateOf(todayIso()) }

        AlertDialog(
            onDismissRequest = { showPayProfitDialog = false },
            title = { Text("تسديد من الأرباح للبياع", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "تحويل بين «حوالات المبيعات» و«الأرباح والسحوبات - قسم البياع»:\n• يسجّل في حوالات المبيعات: لكم (+)\n• يسجّل في الأرباح والسحوبات قسم البياع: عليكم (−)",
                        fontSize = 12.sp,
                        color = Color(0xFF475569),
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = amtStr,
                        onValueChange = { amtStr = it.toEnglishDigits() },
                        label = { Text("المبلغ *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pay_profit_amount_input")
                    )
                    OutlinedTextField(
                        value = noteStr,
                        onValueChange = { noteStr = it.toEnglishDigits() },
                        label = { Text("البيان / ملاحظة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VoucherDatePickerField(
                        label = "التاريخ",
                        dateIso = dateStr,
                        onDateSelected = { dateStr = it },
                        useCreamStyle = false,
                        testTag = "pay_profit_date"
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CtlNavyBar),
                    modifier = Modifier.testTag("pay_profit_confirm_btn"),
                    onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        val err = StoreRepository.paySellerProfitToSales(
                            customerId = customer.id,
                            amount = amt,
                            note = noteStr,
                            date = dateStr
                        )
                        if (err != null) {
                            StoreRepository.showToast(err)
                        } else {
                            refreshTick++
                            showPayProfitDialog = false
                            StoreRepository.showToast("تم التحويل: لكم في حوالات المبيعات وعليكم في أرباح البياع")
                        }
                    }
                ) { Text("تنفيذ التحويل") }
            },
            dismissButton = {
                TextButton(onClick = { showPayProfitDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showSalesActionsSheet && kind == "sales") {
        ModalActionDialog(
            title = "حوالات المبيعات — ${customer.name}",
            items = listOf(
                LpSheetItem("💵", "استلام من بياع") {
                    showSalesActionsSheet = false
                    onOpenRemit("customer")
                },
                LpSheetItem("🔄", "تسديد من حساب الأرباح") {
                    showSalesActionsSheet = false
                    showPayFromProfitPartnerDialog = true
                },
                LpSheetItem("🏠", "تسديد إلى حساب إجارات") {
                    showSalesActionsSheet = false
                    showPayToRentAccountDialog = true
                }
            ),
            onDismiss = { showSalesActionsSheet = false }
        )
    }

    if (showPayToRentAccountDialog && kind == "sales") {
        PaySellerToRentAccountDialog(
            customer = customer,
            store = store,
            onSaved = { refreshTick++ },
            onDismiss = { showPayToRentAccountDialog = false }
        )
    }

    if (showPayFromProfitPartnerDialog && kind == "sales") {
        PaySellerFromProfitPartnerDialog(
            customer = customer,
            store = store,
            onSaved = { refreshTick++ },
            onDismiss = { showPayFromProfitPartnerDialog = false }
        )
    }

    if (showSendProfitDialog && (kind == "p1" || kind == "p2")) {
        SendProfitToPartnerDialog(
            customer = customer,
            controlKind = kind,
            store = store,
            onSaved = { refreshTick++ },
            onDismiss = { showSendProfitDialog = false }
        )
    }

    // Single pending group post confirmation
    pendingPostTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingPostTarget = null },
            title = { Text("ترحيل مجموعة معلّقة") },
            text = {
                Text("هل تريد ترحيل \"${target.note}\" بمبلغ ${money(abs(target.amount))} إلى حساب ${customer.name}؟")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CtlNavyBar),
                    onClick = {
                        val gid = target.groupId
                        if (gid != null) {
                            val err = StoreRepository.postSellerControl(customer.id, kind, gid)
                            if (err != null) StoreRepository.showToast(err)
                            else {
                                refreshTick++
                                StoreRepository.showToast("تم الترحيل إلى حساب البياع")
                            }
                        }
                        pendingPostTarget = null
                    }
                ) { Text("ترحيل") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPostTarget = null }) { Text("إلغاء") }
            }
        )
    }

    // Long-press action sheet for transaction rows
    longPressedRow?.let { row ->
        val txn = customer.transactions.getOrNull(row.txnIndex)
        if (txn != null) {
            val allSelectable = shownRows.filter { !it.pending && it.txnIndex >= 0 }.map { it.txnIndex }.toSet()
            LongPressSheetDialog(
                title = "${row.type} — ${money(abs(row.amount))}",
                items = listOf(
                    LpSheetItem("✏️", "تعديل") {
                        editTargetRow = row
                    },
                    LpSheetItem("🗑️", "مسح", danger = true) {
                        deleteConfirmIndices = setOf(row.txnIndex)
                    },
                    LpSheetItem("☑️", "تحديد") {
                        selectedIndices = selectedIndices + row.txnIndex
                    },
                    LpSheetItem("▣", "تحديد الكل") {
                        selectedIndices = allSelectable
                    },
                    LpSheetItem("🖨️", "طباعة سند معاملة") {
                        val html = PrintHtmlTemplates.buildTxnVoucherHtml(
                            store = store,
                            accountName = "${customer.name} ($titleLabel)",
                            typeLabel = row.type,
                            amountText = money(abs(row.amount)),
                            noteText = row.note.ifBlank { txn.ref },
                            dateText = formatDmyDash(row.date),
                            balanceAfterText = money(row.balance),
                            isForYou = when {
                                row.debit > row.credit -> true
                                row.credit > row.debit -> false
                                else -> null
                            },
                            balanceAfterValue = row.balance
                        )
                        AndroidActions.printHtml(context, "سند معاملة — ${customer.name}", html, store.settings)
                    }
                ),
                onDismiss = { longPressedRow = null }
            )
        }
    }

    // Edit transaction dialog
    editTargetRow?.let { row ->
        val txn = customer.transactions.getOrNull(row.txnIndex)
        if (txn != null) {
            var dateStr by remember(row.txnIndex) { mutableStateOf(txn.date) }
            var noteStr by remember(row.txnIndex) { mutableStateOf(txn.note) }
            AlertDialog(
                onDismissRequest = { editTargetRow = null },
                title = { Text("تعديل المعاملة", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoucherDatePickerField(
                            label = "التاريخ",
                            dateIso = dateStr,
                            onDateSelected = { dateStr = it },
                            useCreamStyle = false,
                            testTag = "ctl_edit_txn_date"
                        )
                        OutlinedTextField(
                            value = noteStr,
                            onValueChange = { noteStr = it.toEnglishDigits() },
                            label = { Text("البيان / ملاحظة") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ctl_edit_txn_note")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CtlNavyBar),
                        onClick = {
                            val err = StoreRepository.editAccountTxn("customer", customer.id, row.txnIndex, dateStr, noteStr)
                            if (err != null) {
                                StoreRepository.showToast(err)
                            } else {
                                editTargetRow = null
                                refreshTick++
                                StoreRepository.showToast("تم تعديل المعاملة")
                            }
                        },
                        modifier = Modifier.testTag("ctl_edit_txn_save_btn")
                    ) { Text("حفظ التعديل") }
                },
                dismissButton = {
                    TextButton(onClick = { editTargetRow = null }) { Text("إلغاء") }
                }
            )
        }
    }

    // Delete confirmation dialog
    deleteConfirmIndices?.let { indices ->
        AlertDialog(
            onDismissRequest = { deleteConfirmIndices = null },
            title = { Text("تأكيد المسح", fontWeight = FontWeight.Bold) },
            text = {
                Text(if (indices.size == 1) "هل تريد مسح هذه المعاملة؟" else "هل تريد مسح ${indices.size} معاملات؟")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = BranchRed),
                    onClick = {
                        StoreRepository.deleteAccountTxns("customer", customer.id, indices)
                        selectedIndices = emptySet()
                        deleteConfirmIndices = null
                        refreshTick++
                        StoreRepository.showToast(if (indices.size == 1) "تم مسح المعاملة" else "تم مسح ${indices.size} معاملات")
                    },
                    modifier = Modifier.testTag("ctl_delete_txn_confirm_btn")
                ) { Text("مسح") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmIndices = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun CtlHeaderIconBtn(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun CtlTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) CtlNavyBar else Color.White,
        border = BorderStroke(1.dp, if (active) CtlNavyBar else Color(0xFF94A3B8))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (active) Color.White else Color(0xFF1E293B),
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CtlFloatingPill(
    text: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(26.dp),
        color = CtlPillBlue,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun TableCellHeader(text: String, width: androidx.compose.ui.unit.Dp, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        modifier = Modifier.width(width)
    )
}
