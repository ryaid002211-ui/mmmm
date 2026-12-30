package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.AndroidActions
import com.example.ui.LpSheetItem
import com.example.ui.ModalActionDialog
import com.example.ui.PrintHtmlTemplates
import com.example.ui.formatDmyDash
import com.example.ui.formatDmySlash
import com.example.ui.theme.*
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SalesWeeklyLedgerContent(
    customer: Account,
    store: YafaceStore,
    titleLabel: String,
    rows: List<ControlRow>,
    prevBalance: Double,
    sumDebit: Double,
    sumCredit: Double,
    netBalance: Double,
    currencyOptions: List<StoreRepository.LedgerCurrencyOption>,
    selectedCurFilter: String,
    onSelectCurFilter: (String) -> Unit,
    curName: String,
    periodFilter: String,
    onSelectPeriod: (String) -> Unit,
    dateFrom: String,
    dateTo: String,
    onDateFromChange: (String) -> Unit,
    onDateToChange: (String) -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    showPrevBalance: Boolean,
    onTogglePrevBalance: (Boolean) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortField: String,
    onSortFieldChange: (String) -> Unit,
    ctlSort: String,
    onCtlSortChange: (String) -> Unit,
    selectedIndices: Set<Int>,
    onSelectedIndicesChange: (Set<Int>) -> Unit,
    onDeleteSelected: (Set<Int>) -> Unit,
    onLongPressRow: (ControlRow) -> Unit,
    onEditRow: (ControlRow) -> Unit,
    onPrint: () -> Unit,
    onOpenActionsSheet: () -> Unit,
    onOpenTransferDialog: () -> Unit,
    onOpenRemit: () -> Unit,
    onOpenPayFromProfit: () -> Unit,
    onOpenPayToRent: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val inSelectionMode = selectedIndices.isNotEmpty()

    var showFilterPanel by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showBottomMenu by remember { mutableStateOf(false) }

    val fmtNum: (Double) -> String = { v -> StoreRepository.fmt(v) }
    val fmtAmt: (Double) -> String = { v -> StoreRepository.fmtAmount(v, curName) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top blue bar matching the reference screenshot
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
                            if (inSelectionMode) onSelectedIndicesChange(emptySet()) else onBack()
                        },
                        modifier = Modifier.testTag("control_page_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = titleLabel,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    )
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) onSearchQueryChange("")
                        },
                        modifier = Modifier.testTag("sales_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "بحث في حوالات المبيعات",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onPrint,
                        modifier = Modifier.testTag("control_page_print_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "طباعة",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showFilterPanel = !showFilterPanel },
                        modifier = Modifier.testTag("sales_filter_toggle_button")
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
                    onValueChange = { onSearchQueryChange(it.toEnglishDigits()) },
                    placeholder = { Text("ابحث في التفاصيل أو التاريخ أو المبلغ...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("sales_search_input")
                )
            }

            if (showFilterPanel) {
                val curOpt = currencyOptions.find { it.value == selectedCurFilter } ?: currencyOptions.first()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Row 1: Outlined Currency Dropdown ("العملة")
                    AccountCurrencyOutlinedDropdown(
                        label = "العملة",
                        selectedLabel = curOpt.label,
                        items = currencyOptions.map { it.value to it.label },
                        onSelect = { onSelectCurFilter(it.first) },
                        modifier = Modifier.testTag("sales_currency_dropdown")
                    )

                    // Row 2: شهري | الكل | رصيد سابق | سنوي | Filter/Sort icon
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccountAmberRadioOption(
                            label = "شهري",
                            selected = periodFilter == "monthly",
                            onClick = { onSelectPeriod("monthly") },
                            modifier = Modifier.testTag("sales_period_monthly")
                        )
                        AccountAmberRadioOption(
                            label = "الكل",
                            selected = periodFilter == "all",
                            onClick = { onSelectPeriod("all") },
                            modifier = Modifier.testTag("sales_period_all")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onTogglePrevBalance(!showPrevBalance) }
                                .padding(horizontal = 2.dp)
                                .testTag("sales_prev_balance_toggle")
                        ) {
                            Checkbox(
                                checked = showPrevBalance,
                                onCheckedChange = onTogglePrevBalance,
                                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "رصيد سابق",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        AccountAmberRadioOption(
                            label = "سنوي",
                            selected = periodFilter == "yearly",
                            onClick = { onSelectPeriod("yearly") },
                            modifier = Modifier.testTag("sales_period_yearly")
                        )
                        IconButton(
                            onClick = { showSortSheet = true },
                            modifier = Modifier.testTag("sales_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterAlt,
                                contentDescription = "الترتيب والخيارات",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Row 3: Blue Date Range Capsule Bar (من / الى with circular arrows)
                    AccountDateRangePillBar(
                        dateFrom = dateFrom,
                        dateTo = dateTo,
                        onDateFromChange = onDateFromChange,
                        onDateToChange = onDateToChange,
                        onPrevPeriod = onPrevPeriod,
                        onNextPeriod = onNextPeriod,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            // Bulk selection toolbar when rows are selected
            if (inSelectionMode) {
                val selectableIndices = rows.filter { !it.pending && it.txnIndex >= 0 }.map { it.txnIndex }.toSet()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = LedgerPriorBg,
                    border = BorderStroke(1.dp, GoldAccent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { onSelectedIndicesChange(emptySet()) },
                            modifier = Modifier.testTag("ctl_selection_clear_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إلغاء التحديد", tint = TextPrimaryLight)
                        }
                        Text(
                            text = "المحدد: ${selectedIndices.size}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = TextPrimaryLight,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onSelectedIndicesChange(selectableIndices) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ctl_selection_all_btn")
                        ) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("الكل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = { onDeleteSelected(selectedIndices) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ctl_selection_delete_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = RedDanger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مسح", color = RedDanger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Full-width Blue 4-Column Table Header matching the screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary.darken(0.88f))
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SalesHeaderCell("النوع", Modifier.weight(0.21f), TextAlign.Start)
                SalesHeaderCell("المبلغ", Modifier.weight(0.20f), TextAlign.Center)
                SalesHeaderCell("التفاصيل", Modifier.weight(0.37f), TextAlign.Center)
                SalesHeaderCell("الرصيد", Modifier.weight(0.22f), TextAlign.End)
            }

            // Main Ledger Body
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
                contentPadding = PaddingValues(bottom = 92.dp)
            ) {
                if (showPrevBalance && prevBalance != 0.0) {
                    item(key = "prior_balance") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LedgerPriorBg)
                                .padding(vertical = 10.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "رصيد سابق",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(0.41f)
                            )
                            Spacer(Modifier.weight(0.37f))
                            Text(
                                text = fmtNum(prevBalance),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = when {
                                    prevBalance > 0.0 -> CashboxGreenText
                                    prevBalance < 0.0 -> CashboxRedText
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.22f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }

                if (rows.isEmpty()) {
                    item(key = "empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "لا توجد معاملات مطابقة للبحث"
                                else "لا توجد معاملات مسجلة في هذه الفترة",
                                color = TextMutedLight,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    itemsIndexed(rows, key = { idx, r -> "${r.txnIndex}_${r.date}_$idx" }) { idx, r ->
                        val isSelected = !r.pending && r.txnIndex >= 0 && r.txnIndex in selectedIndices
                        val rowBg = if (isSelected) LpRowSelectedBg else MaterialTheme.colorScheme.surface
                        val valueColor = when {
                            r.debit > r.credit -> CashboxGreenText
                            r.credit > r.debit -> CashboxRedText
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val balColor = when {
                            r.balance > 0.0 -> CashboxGreenText
                            r.balance < 0.0 -> CashboxRedText
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val forYou: Boolean? = when {
                            r.debit > r.credit -> true
                            r.credit > r.debit -> false
                            else -> null
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .combinedClickable(
                                    onClick = {
                                        if (inSelectionMode && !r.pending && r.txnIndex >= 0) {
                                            onSelectedIndicesChange(
                                                if (isSelected) selectedIndices - r.txnIndex
                                                else selectedIndices + r.txnIndex
                                            )
                                        }
                                    },
                                    onLongClick = {
                                        if (!r.pending && r.txnIndex >= 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onLongPressRow(r)
                                        }
                                    }
                                )
                                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)
                                .testTag("ctl_txn_row_$idx")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(
                                    modifier = Modifier.weight(0.21f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "محدد",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = r.type,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = valueColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = fmtNum(abs(r.amount)),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = valueColor,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.20f)
                                )
                                Text(
                                    text = r.note.ifBlank { "—" },
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(0.37f)
                                        .padding(horizontal = 4.dp)
                                )
                                Text(
                                    text = if (r.pending) "—" else fmtNum(r.balance),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = balColor,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.22f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatDmySlash(r.date),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val shareTxt = buildString {
                                            appendLine("$titleLabel — ${customer.name}")
                                            appendLine("النوع: ${r.type}")
                                            appendLine("المبلغ: ${fmtAmt(abs(r.amount))}")
                                            if (r.note.isNotBlank()) appendLine("التفاصيل: ${r.note}")
                                            appendLine("التاريخ: ${formatDmySlash(r.date)}")
                                            appendLine("الرصيد: ${fmtAmt(r.balance)}")
                                        }
                                        AndroidActions.shareText(context, "$titleLabel — ${customer.name}", shareTxt)
                                    },
                                    modifier = Modifier.testTag("sales_share_$idx")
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
                                            accountName = "${customer.name} ($titleLabel)",
                                            typeLabel = r.type,
                                            amountText = fmtAmt(abs(r.amount)),
                                            noteText = r.note,
                                            dateText = formatDmyDash(r.date),
                                            balanceAfterText = fmtAmt(r.balance),
                                            isForYou = forYou,
                                            balanceAfterValue = r.balance
                                        )
                                        AndroidActions.printHtml(context, "سند معاملة — ${customer.name}", html, store.settings)
                                    },
                                    modifier = Modifier.testTag("sales_pdf_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "طباعة سند PDF",
                                        tint = CashboxRedText,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditRow(r) },
                                    modifier = Modifier.testTag("sales_edit_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = "تعديل المعاملة",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }

            // Bottom blue summary bar matching the screenshot
            AccountBottomSummaryBar(
                sumOnYouText = fmtNum(sumCredit),
                sumForYouText = fmtNum(sumDebit),
                balanceText = fmtNum(abs(netBalance)),
                isBalanceForYou = netBalance >= 0.0,
                trailingIcon = Icons.Default.SwapHoriz,
                trailingDesc = "تسديد من الأرباح للبياع",
                onMenuClick = { showBottomMenu = true },
                onTrailingClick = onOpenTransferDialog
            )
        }

        // Circular golden-amber FAB matching the screenshot
        AccountAmberFab(
            onClick = onOpenActionsSheet,
            contentDescription = "عمليات وحوالات المبيعات",
            testTag = "sales_actions_circular_fab",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 68.dp)
                .navigationBarsPadding()
        )
    }

    if (showSortSheet) {
        ModalActionDialog(
            title = "ترتيب المعاملات",
            items = listOf(
                LpSheetItem("📅", if (sortField == "التاريخ") "✓ التاريخ" else "التاريخ") {
                    onSortFieldChange("التاريخ")
                },
                LpSheetItem("💰", if (sortField == "المبلغ") "✓ المبلغ" else "المبلغ") {
                    onSortFieldChange("المبلغ")
                },
                LpSheetItem("🏷️", if (sortField == "النوع") "✓ النوع" else "النوع") {
                    onSortFieldChange("النوع")
                },
                LpSheetItem("⬇️", if (ctlSort == "desc") "✓ تنازلي (الأحدث أولاً)" else "تنازلي (الأحدث أولاً)") {
                    onCtlSortChange("desc")
                },
                LpSheetItem("⬆️", if (ctlSort == "asc") "✓ تصاعدي (الأقدم أولاً)" else "تصاعدي (الأقدم أولاً)") {
                    onCtlSortChange("asc")
                }
            ),
            onDismiss = { showSortSheet = false }
        )
    }

    if (showBottomMenu) {
        ModalActionDialog(
            title = "$titleLabel — ${customer.name}",
            items = listOf(
                LpSheetItem("💵", "استلام من بياع") { onOpenRemit() },
                LpSheetItem("🔄", "تسديد من حساب الأرباح") { onOpenPayFromProfit() },
                LpSheetItem("🏠", "تسديد إلى حساب إجارات") { onOpenPayToRent() },
                LpSheetItem("⇄", "تسديد من الأرباح للبياع") { onOpenTransferDialog() },
                LpSheetItem("↕️", "ترتيب المعاملات") { showSortSheet = true },
                LpSheetItem("🖨️", "طباعة الكشف") { onPrint() }
            ),
            onDismiss = { showBottomMenu = false }
        )
    }
}

@Composable
private fun SalesHeaderCell(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Center
) {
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
