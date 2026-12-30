package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.AndroidActions
import com.example.ui.LongPressSheetDialog
import com.example.ui.LpSheetItem
import com.example.ui.PrintHtmlTemplates
import com.example.ui.formatDmySlash
import com.example.ui.theme.CashboxGreenText
import com.example.ui.theme.CashboxRedText
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.TextMutedLight
import com.example.ui.theme.themeHeaderBrush
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

internal const val CASHBOX_CURRENCY_ALL_FX = "__FX_ALL__"

private enum class CashPeriodFilter(val label: String) {
    ALL("الكل"),
    DAILY("يومي"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري"),
    YEARLY("سنوي")
}

private enum class CashSortField(val label: String, val shortLabel: String) {
    DATE("ترتيب حسب التاريخ", "التاريخ"),
    AMOUNT("ترتيب حسب المبلغ", "المبلغ")
}

private data class CashCurrencyOption(
    val value: String,
    val label: String
)

private data class CashLedgerDisplayRow(
    val originalIndex: Int,
    val txn: CashTransaction,
    val displayAmount: Double,
    val runningBalance: Double,
    val displayCurrency: String,
    val detailText: String,
    val refCode: String
)

private data class CashCurrencySummary(
    val title: String,
    val totalIn: Double,
    val totalOut: Double,
    val net: Double
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CashboxDetailView(
    store: YafaceStore,
    box: Cashbox,
    onBack: () -> Unit,
    onOpenXfer: () -> Unit,
    onOpenRemit: () -> Unit,
    onOpenHawalaChoice: () -> Unit,
    onOpenExchange: () -> Unit,
    onOpenBoxTransfer: () -> Unit,
    onOpenPrint: () -> Unit
) {
    val context = LocalContext.current
    val base = StoreRepository.scopeBase(store, box.scope)

    val currencyOptions = remember(store.currencies) {
        buildCashCurrencyOptions(store.currencies)
    }

    var selectedCurrency by remember(box.id) { mutableStateOf(CASHBOX_CURRENCY_ALL_FX) }
    var periodFilter by remember(box.id) { mutableStateOf(CashPeriodFilter.ALL) }
    var sortField by remember(box.id) { mutableStateOf(CashSortField.DATE) }
    var sortAsc by remember(box.id) { mutableStateOf(false) }

    var currencyMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var quickActionsMenuOpen by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<CashTransaction?>(null) }
    var lpTarget by remember { mutableStateOf<CashLedgerDisplayRow?>(null) }

    val allBoxTxns = remember(store.cash, box.id) {
        store.cash.mapIndexedNotNull { idx, t -> if (t.boxId == box.id) idx to t else null }
    }

    val isAllFx = selectedCurrency == CASHBOX_CURRENCY_ALL_FX
    val today = remember { todayIso() }

    val periodFilteredTxns = remember(allBoxTxns, periodFilter, today) {
        allBoxTxns.filter { (_, t) -> matchesCashPeriod(t.date, periodFilter, today) }
    }

    val currencyMatchedTxns = remember(periodFilteredTxns, selectedCurrency, store.currencies) {
        if (isAllFx) {
            periodFilteredTxns
        } else {
            val selectedKey = StoreRepository.canonicalCurrencyKey(selectedCurrency)
            periodFilteredTxns.filter { (_, t) ->
                val curMatch = StoreRepository.matchesCashCurrency(t.currency.ifBlank { base }, selectedCurrency, store.currencies)
                if (!curMatch) return@filter false
                if (selectedKey == "yer_new" || selectedKey == "yer_old") {
                    t.units == null
                } else {
                    true
                }
            }
        }
    }

    val ledgerRows = remember(currencyMatchedTxns, isAllFx, selectedCurrency, box.opening, base, sortField, sortAsc, store.currencies) {
        val includeOpening = isAllFx || StoreRepository.matchesCashCurrency(selectedCurrency, base, store.currencies)
        val chronological = currencyMatchedTxns.sortedWith(
            compareBy<Pair<Int, CashTransaction>> { normalizeCashDateIso(it.second.date) }
                .thenBy { it.first }
        )
        var running = if (includeOpening) box.opening else 0.0
        val computed = chronological.map { (origIdx, t) ->
            val dispAmt = if (isAllFx) t.amount else (t.units ?: t.amount)
            running = round2(running + dispAmt)
            val dispCur = if (isAllFx) base else selectedCurrency
            CashLedgerDisplayRow(
                originalIndex = origIdx,
                txn = t,
                displayAmount = dispAmt,
                runningBalance = running,
                displayCurrency = dispCur,
                detailText = buildCashRowDetails(t, store.currencies),
                refCode = extractCashRefCode(t, origIdx)
            )
        }
        val sorted = when (sortField) {
            CashSortField.DATE -> computed.sortedWith(
                compareBy<CashLedgerDisplayRow> { normalizeCashDateIso(it.txn.date) }
                    .thenBy { it.originalIndex }
            )
            CashSortField.AMOUNT -> computed.sortedWith(
                compareBy<CashLedgerDisplayRow> { abs(it.displayAmount) }
                    .thenBy { normalizeCashDateIso(it.txn.date) }
                    .thenBy { it.originalIndex }
            )
        }
        if (sortAsc) sorted else sorted.reversed()
    }

    val activeNetBalance = remember(currencyMatchedTxns, isAllFx, selectedCurrency, box.opening, base, store.currencies) {
        val includeOpening = isAllFx || StoreRepository.matchesCashCurrency(selectedCurrency, base, store.currencies)
        val delta = currencyMatchedTxns.sumOf { (_, t) ->
            if (isAllFx) t.amount else (t.units ?: t.amount)
        }
        round2((if (includeOpening) box.opening else 0.0) + delta)
    }

    val summaryColumns = remember(periodFilteredTxns, selectedCurrency, isAllFx, base, store.currencies) {
        if (isAllFx) {
            val activeCurrencies = mutableListOf<String>()
            periodFilteredTxns.forEach { (_, t) ->
                val c = t.currency.ifBlank { base }
                if (activeCurrencies.none { StoreRepository.matchesCashCurrency(it, c, store.currencies) }) {
                    activeCurrencies.add(c)
                }
            }
            if (activeCurrencies.isEmpty()) {
                activeCurrencies.add(base)
            }
            activeCurrencies.map { curName ->
                val matching = periodFilteredTxns.filter { (_, t) ->
                    StoreRepository.matchesCashCurrency(t.currency.ifBlank { base }, curName, store.currencies)
                }
                val sumIn = round2(matching.map { it.second.units ?: it.second.amount }.filter { it > 0.0 }.sum())
                val sumOut = round2(matching.map { it.second.units ?: it.second.amount }.filter { it < 0.0 }.sumOf { abs(it) })
                CashCurrencySummary(
                    title = formatCurrencyWithSymbol(curName, store.currencies),
                    totalIn = sumIn,
                    totalOut = sumOut,
                    net = round2(sumIn - sumOut)
                )
            }
        } else {
            val sumIn = round2(currencyMatchedTxns.map { it.second.units ?: it.second.amount }.filter { it > 0.0 }.sum())
            val sumOut = round2(currencyMatchedTxns.map { it.second.units ?: it.second.amount }.filter { it < 0.0 }.sumOf { abs(it) })
            listOf(
                CashCurrencySummary(
                    title = formatCurrencyWithSymbol(selectedCurrency, store.currencies),
                    totalIn = sumIn,
                    totalOut = sumOut,
                    net = round2(sumIn - sumOut)
                )
            )
        }
    }

    val selectedCurLabel = remember(selectedCurrency, currencyOptions) {
        currencyOptions.find { it.value == selectedCurrency }?.label ?: "صرف العملات"
    }

    val resultHeading = remember(isAllFx, selectedCurrency, store.currencies) {
        if (isAllFx) "الناتج لكل العملات"
        else {
            when (StoreRepository.canonicalCurrencyKey(selectedCurrency)) {
                "sar" -> "الناتج لعملة السعودي"
                "omr" -> "الناتج لعملة العماني"
                "yer_new" -> "الناتج يمني جديد (ي.ج)"
                "yer_old" -> "الناتج يمني قديم (ي.ق)"
                else -> "الناتج لعملة ${formatCurrencyWithSymbol(selectedCurrency, store.currencies)}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // ===== Top Action Bar =====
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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("cashbox_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }
                Text(
                    text = box.name,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { quickActionsMenuOpen = true }
                            .testTag("cashbox_quick_actions_btn"),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "عمليات سريعة",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "عمليات سريعة",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = quickActionsMenuOpen,
                        onDismissRequest = { quickActionsMenuOpen = false }
                    ) {
                        val quickItems = listOf(
                            Triple(Icons.Default.SyncAlt, "ترحيل", "cashbox_act_transfer" to onOpenBoxTransfer),
                            Triple(Icons.Default.Work, "حوالة", "cashbox_act_hawala" to onOpenHawalaChoice),
                            Triple(Icons.Default.SwapHoriz, "خارجي", "cashbox_act_xfer" to onOpenXfer),
                            Triple(Icons.Default.MoveToInbox, "توريد", "cashbox_act_remit" to onOpenRemit),
                            Triple(Icons.Default.CurrencyExchange, "صرف", "cashbox_act_exchange" to onOpenExchange)
                        )
                        quickItems.forEachIndexed { idx, (icon, label, tagAndAction) ->
                            val (tag, action) = tagAndAction
                            DropdownMenuItem(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(tag),
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                },
                                onClick = {
                                    quickActionsMenuOpen = false
                                    action()
                                }
                            )
                            if (idx < quickItems.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onOpenPrint,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("cashbox_act_print")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "طباعة",
                        tint = Color.White
                    )
                }
            }
        }

        // ===== Summary Card =====
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("cashbox_detail_summary_card"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, Color(0xFF1E3A5F))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Right pane (Start in RTL): currency breakdown column(s)
                    Box(
                        modifier = Modifier.weight(0.50f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (summaryColumns.size == 1) {
                            SummaryCurrencyPane(summaryColumns.first())
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                summaryColumns.forEachIndexed { idx, col ->
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(82.dp)
                                                .background(MaterialTheme.colorScheme.outlineVariant)
                                        )
                                    }
                                    SummaryCurrencyPane(col)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )

                    // Left pane (End in RTL): grand net result
                    val netColor = if (activeNetBalance >= 0.0) CashboxGreenText else CashboxRedText
                    val netStatus = if (activeNetBalance >= 0.0) "لكم" else "عليكم"
                    Column(
                        modifier = Modifier
                            .weight(0.50f)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                    ) {
                        Text(
                            text = box.name,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextMutedLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resultHeading,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                        Text(
                            text = StoreRepository.fmt(abs(activeNetBalance)),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = netColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = netStatus,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = netColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ===== Filter & Sort Bar =====
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val isVeryWide = maxWidth >= 720.dp

            val currencySelector: @Composable (Modifier) -> Unit = { mod ->
                Box(modifier = mod) {
                    Box(modifier = Modifier.padding(top = 6.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { currencyMenuOpen = true }
                                .testTag("cashbox_currency_dropdown"),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, Color(0xFF1E3A5F))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 7.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedCurLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "اختر العملة",
                                    tint = Color(0xFF1E3A5F),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = " العملة ",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A5F),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 8.dp)
                            .background(MaterialTheme.colorScheme.surface)
                    )
                    DropdownMenu(
                        expanded = currencyMenuOpen,
                        onDismissRequest = { currencyMenuOpen = false }
                    ) {
                        currencyOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = opt.label,
                                        fontWeight = if (opt.value == selectedCurrency) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (opt.value == selectedCurrency) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    selectedCurrency = opt.value
                                    currencyMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            val sortFieldSelector: @Composable (Modifier) -> Unit = { mod ->
                Box(modifier = mod) {
                    Box(modifier = Modifier.padding(top = 6.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortMenuOpen = true }
                                .testTag("cashbox_sort_dropdown"),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, Color(0xFF1E3A5F))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 7.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = sortField.shortLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "تغيير الترتيب",
                                    tint = Color(0xFF1E3A5F),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = " ترتيب حسب ",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A5F),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 8.dp)
                            .background(MaterialTheme.colorScheme.surface)
                    )
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false }
                    ) {
                        CashSortField.entries.forEach { sf ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sf.label,
                                        fontWeight = if (sf == sortField) FontWeight.ExtraBold else FontWeight.Normal,
                                        color = if (sf == sortField) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortField = sf
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            val sortDirToggle: @Composable (Modifier) -> Unit = { mod ->
                Box(modifier = mod.padding(top = 6.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("cashbox_sort_box"),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CompactCashRadioOption(
                                label = "تصاعدي",
                                selected = sortAsc,
                                onClick = { sortAsc = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cashbox_sort_asc")
                            )
                            CompactCashRadioOption(
                                label = "تنازلي",
                                selected = !sortAsc,
                                onClick = { sortAsc = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cashbox_sort_desc")
                            )
                        }
                    }
                }
            }

            val periodSelector: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    modifier = mod.testTag("cashbox_period_filter_bar"),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CashPeriodFilter.entries.forEach { pf ->
                            AccountAmberRadioOption(
                                label = pf.label,
                                selected = periodFilter == pf,
                                onClick = { periodFilter = pf },
                                modifier = Modifier.testTag("cashbox_period_${pf.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }
                }
            }

            if (isVeryWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencySelector(Modifier.width(138.dp))
                    sortFieldSelector(Modifier.width(116.dp))
                    sortDirToggle(Modifier.width(156.dp))
                    periodSelector(Modifier.weight(1f).padding(top = 6.dp))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        currencySelector(Modifier.weight(0.34f))
                        sortFieldSelector(Modifier.weight(0.24f))
                        sortDirToggle(Modifier.weight(0.42f))
                    }
                    periodSelector(Modifier.fillMaxWidth())
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // ===== Blue 4-Column Table Header =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeHeaderBrush())
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "النوع",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.14f)
            )
            Text(
                text = "المبلغ",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.22f)
            )
            Text(
                text = "التفاصيل",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.42f)
            )
            Text(
                text = "الرصيد",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.22f)
            )
        }

        // ===== Ledger Rows =====
        if (ledgerRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "لا توجد عمليات مسجلة في هذه العملة خلال الفترة المحددة",
                    fontSize = 13.5.sp,
                    color = TextMutedLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("cashbox_detail_ledger_list"),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(
                    items = ledgerRows,
                    key = { _, row -> "${row.originalIndex}_${row.txn.vid.orEmpty()}_${row.txn.date}_${row.txn.amount}" }
                ) { _, row ->
                    val t = row.txn
                    val isForYou = row.displayAmount >= 0.0
                    val amtColor = if (isForYou) CashboxGreenText else CashboxRedText
                    val typeLabel = if (isForYou) "له" else "عليه"
                    val balColor = if (row.runningBalance >= 0.0) CashboxGreenText else CashboxRedText

                    val onShareRow: () -> Unit = {
                        val shareBody = buildString {
                            appendLine(box.name)
                            appendLine("النوع: $typeLabel")
                            appendLine("المبلغ: ${StoreRepository.fmtAmount(abs(row.displayAmount), row.displayCurrency)}")
                            appendLine("التفاصيل: ${row.detailText}")
                            appendLine("التاريخ: ${formatDmySlash(t.date)}")
                            appendLine("رقم السند: ${row.refCode}")
                            append("الرصيد: ${StoreRepository.fmtAmount(row.runningBalance, row.displayCurrency)}")
                        }
                        AndroidActions.shareText(context, "سند ${box.name}", shareBody)
                    }

                    val onPrintRow: () -> Unit = {
                        val html = PrintHtmlTemplates.buildTxnVoucherHtml(
                            store = store,
                            accountName = box.name,
                            typeLabel = if (isForYou) "لكم" else "عليكم",
                            amountText = StoreRepository.fmtAmount(abs(row.displayAmount), row.displayCurrency),
                            noteText = row.detailText,
                            dateText = formatDmySlash(t.date),
                            balanceAfterText = StoreRepository.fmtAmount(abs(row.runningBalance), row.displayCurrency) +
                                if (row.runningBalance >= 0.0) " لكم" else " عليكم",
                            isForYou = isForYou,
                            balanceAfterValue = row.runningBalance
                        )
                        AndroidActions.printHtml(context, "سند_${row.refCode}", html, store.settings)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { editTarget = t },
                                onLongClick = { lpTarget = row }
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        // Line 1: values
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = typeLabel,
                                color = amtColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.14f)
                            )
                            Text(
                                text = StoreRepository.fmt(abs(row.displayAmount)),
                                color = amtColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.22f)
                            )
                            Text(
                                text = row.detailText,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(0.42f)
                                    .padding(horizontal = 4.dp)
                            )
                            Text(
                                text = StoreRepository.fmt(abs(row.runningBalance)),
                                color = balColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.22f)
                            )
                        }

                        // Line 2: Date, Ref Code, Share / PDF / Edit actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDmySlash(t.date),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            Text(
                                text = row.refCode,
                                color = CashboxRedText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = onShareRow,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "مشاركة السند",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onPrintRow,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "تصدير PDF",
                                        tint = CashboxRedText,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editTarget = t },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = "تعديل السند",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                item {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }

    // Long-press action menu
    lpTarget?.let { row ->
        val t = row.txn
        val isForYou = row.displayAmount >= 0.0
        LongPressSheetDialog(
            title = "سند #${row.refCode}",
            items = listOf(
                LpSheetItem("✏️", "تعديل السند") { editTarget = t },
                LpSheetItem("🖨️", "طباعة / PDF") {
                    val html = PrintHtmlTemplates.buildTxnVoucherHtml(
                        store = store,
                        accountName = box.name,
                        typeLabel = if (isForYou) "لكم" else "عليكم",
                        amountText = StoreRepository.fmtAmount(abs(row.displayAmount), row.displayCurrency),
                        noteText = row.detailText,
                        dateText = formatDmySlash(t.date),
                        balanceAfterText = StoreRepository.fmtAmount(abs(row.runningBalance), row.displayCurrency) +
                            if (row.runningBalance >= 0.0) " لكم" else " عليكم",
                        isForYou = isForYou,
                        balanceAfterValue = row.runningBalance
                    )
                    AndroidActions.printHtml(context, "سند_${row.refCode}", html, store.settings)
                },
                LpSheetItem("🗑️", "حذف السند", danger = true) {
                    val err = StoreRepository.deleteCashTxn(t)
                    if (err != null) StoreRepository.showToast(err)
                    else StoreRepository.showToast("تم حذف السند")
                }
            ),
            onDismiss = { lpTarget = null }
        )
    }

    // Edit dialog
    editTarget?.let { target ->
        var dateStr by remember(target) { mutableStateOf(target.date) }
        var refStr by remember(target) { mutableStateOf(target.ref) }
        var amtStr by remember(target) {
            val baseVal = abs(target.units ?: target.amount)
            mutableStateOf(StoreRepository.fmtPlainNum(baseVal))
        }
        var rateStr by remember(target) {
            mutableStateOf(target.rate?.let { StoreRepository.fmtPlainNum(it) } ?: "")
        }
        val isFx = target.units != null
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("تعديل سند الصندوق", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoucherDatePickerField(
                        label = "التاريخ",
                        dateIso = dateStr,
                        onDateSelected = { dateStr = it },
                        useCreamStyle = false,
                        testTag = "cash_edit_date"
                    )
                    OutlinedTextField(
                        value = amtStr,
                        onValueChange = { amtStr = it.toEnglishDigits() },
                        label = { Text(if (isFx) "المبلغ (${target.currency})" else "المبلغ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isFx) {
                        OutlinedTextField(
                            value = rateStr,
                            onValueChange = { rateStr = it.toEnglishDigits() },
                            label = { Text("سعر الصرف") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = refStr,
                        onValueChange = { refStr = it },
                        label = { Text("التفاصيل") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amtVal = amtStr.toDoubleOrNull() ?: 0.0
                        val rateVal = if (isFx) rateStr.toDoubleOrNull() else null
                        val err = StoreRepository.updateCashTxn(target, dateStr, refStr, amtVal, rateVal)
                        if (err != null) StoreRepository.showToast(err)
                        else {
                            editTarget = null
                            StoreRepository.showToast("تم تحديث السند")
                        }
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            val err = StoreRepository.deleteCashTxn(target)
                            if (err != null) StoreRepository.showToast(err)
                            else {
                                editTarget = null
                                StoreRepository.showToast("تم حذف السند")
                            }
                        }
                    ) { Text("حذف", color = RedDanger) }
                    TextButton(onClick = { editTarget = null }) { Text("إلغاء") }
                }
            }
        )
    }
}

@Composable
private fun CompactCashRadioOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(3.dp))
        Box(
            modifier = Modifier
                .size(15.dp)
                .border(
                    width = 1.8.dp,
                    color = if (selected) GoldAccent else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(GoldAccent)
                )
            }
        }
    }
}

@Composable
private fun SummaryCurrencyPane(summary: CashCurrencySummary) {
    val balLabel = when {
        summary.net > 0.0 -> "الباقي: لكم ${StoreRepository.fmt(summary.net)}"
        summary.net < 0.0 -> "الباقي: عليكم ${StoreRepository.fmt(abs(summary.net))}"
        else -> "الباقي: 0"
    }
    Column(
        modifier = Modifier
            .widthIn(min = 128.dp)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = summary.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "لكم: ${StoreRepository.fmt(summary.totalIn)}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CashboxGreenText,
            maxLines = 1
        )
        Text(
            text = "عليكم: ${StoreRepository.fmt(summary.totalOut)}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CashboxRedText,
            maxLines = 1
        )
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Text(
            text = balLabel,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = when {
                summary.net > 0.0 -> MaterialTheme.colorScheme.onSurface
                summary.net < 0.0 -> CashboxRedText
                else -> MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1
        )
    }
}

private fun buildCashCurrencyOptions(currencies: List<CurrencyItem>): List<CashCurrencyOption> {
    val opts = mutableListOf(
        CashCurrencyOption(CASHBOX_CURRENCY_ALL_FX, "صرف العملات"),
        CashCurrencyOption("يمني جديد", "يمني جديد (ي.ج)"),
        CashCurrencyOption("يمني قديم", "يمني قديم (ي.ق)"),
        CashCurrencyOption("سعودي", "سعودي (س)"),
        CashCurrencyOption("عماني", "عماني (ع)")
    )
    val builtInKeys = setOf("yer_new", "yer_old", "sar", "omr")
    currencies.forEach { c ->
        val key = StoreRepository.canonicalCurrencyKey(c.name)
        if (key !in builtInKeys && opts.none { StoreRepository.canonicalCurrencyKey(it.value) == key }) {
            opts.add(CashCurrencyOption(c.name, formatCurrencyWithSymbol(c.name, currencies)))
        }
    }
    return opts
}

private fun formatCurrencyWithSymbol(name: String, currencies: List<CurrencyItem>): String {
    val clean = name.trim()
    val sym = currencies.find { StoreRepository.canonicalCurrencyKey(it.name) == StoreRepository.canonicalCurrencyKey(clean) }
        ?.symbol?.trim().orEmpty()
        .ifBlank {
            when (StoreRepository.canonicalCurrencyKey(clean)) {
                "yer_new" -> "ي.ج"
                "yer_old" -> "ي.ق"
                "sar" -> "س"
                "omr" -> "ع"
                else -> ""
            }
        }
    return if (sym.isNotBlank() && sym != clean) "$clean ($sym)" else clean
}

private fun buildCashRowDetails(t: CashTransaction, currencies: List<CurrencyItem>): String {
    val rawRef = t.ref.trim()
    val units = t.units
    val rate = t.rate
    if (units != null && rate != null && rate > 0.0) {
        val fxLine = "مبلغ ${StoreRepository.fmtPlainNum(abs(units))} ${t.currency} × ${StoreRepository.fmtPlainNum(rate)}"
        if (rawRef.contains("مبلغ ") && rawRef.contains("×")) {
            return rawRef
        }
        val firstLine = rawRef
            .replace(Regex("\\s*\\(تكلفة[^)]*\\)"), "")
            .replace(Regex("\\s*—\\s*.*×.*"), "")
            .trim()
        val header = when {
            firstLine.startsWith("حوالة من ") || firstLine.startsWith("حوالة إلى ") -> firstLine
            firstLine.startsWith("حوالة إلى بياع ") -> "حوالة من " + firstLine.removePrefix("حوالة إلى بياع ").substringBefore(" - ").trim()
            firstLine.startsWith("سداد لـ ") -> "حوالة إلى " + firstLine.removePrefix("سداد لـ ").substringBefore(" - ").trim()
            firstLine.isNotBlank() -> firstLine
            else -> t.type
        }
        return "$header\n$fxLine"
    }
    return rawRef.ifBlank { t.type }
}

private fun extractCashRefCode(t: CashTransaction, index: Int): String {
    val src = t.vid.orEmpty().ifBlank { t.invoiceId.orEmpty() }
    val digits = src.filter { it.isDigit() }
    return if (digits.length >= 4) digits.takeLast(4)
    else if (digits.isNotEmpty()) digits.padStart(4, '0')
    else (1000 + (index * 137 + abs(t.amount.toInt())) % 9000).toString()
}

private fun normalizeCashDateIso(raw: String): String {
    val s = raw.trim().take(10)
    if (Regex("""\d{4}-\d{2}-\d{2}""").matches(s)) return s
    val parts = raw.trim().split('/', '-')
    if (parts.size == 3 && parts[2].length == 4) {
        val d = parts[0].padStart(2, '0')
        val m = parts[1].padStart(2, '0')
        return "${parts[2]}-$m-$d"
    }
    return s
}

private fun matchesCashPeriod(rawDate: String, period: CashPeriodFilter, todayIso: String): Boolean {
    if (period == CashPeriodFilter.ALL) return true
    val iso = normalizeCashDateIso(rawDate)
    if (iso.length < 10 || todayIso.length < 10) return true
    return when (period) {
        CashPeriodFilter.ALL -> true
        CashPeriodFilter.DAILY -> iso == todayIso
        CashPeriodFilter.MONTHLY -> iso.take(7) == todayIso.take(7)
        CashPeriodFilter.YEARLY -> iso.take(4) == todayIso.take(4)
        CashPeriodFilter.WEEKLY -> {
            runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val d = fmt.parse(iso) ?: return@runCatching true
                val t = fmt.parse(todayIso) ?: return@runCatching true
                val diffDays = ((t.time - d.time) / (1000L * 60 * 60 * 24))
                val calStart = Calendar.getInstance().apply {
                    time = t
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                diffDays in 0..6 || !d.before(calStart.time) && !d.after(t)
            }.getOrDefault(true)
        }
    }
}
