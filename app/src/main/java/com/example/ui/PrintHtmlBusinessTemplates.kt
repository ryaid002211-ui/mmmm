package com.example.ui

import com.example.data.*
import kotlin.math.abs

/**
 * Exact HTML/CSS print templates for Expenses & Seller Branches/Control Page,
 * cloned from the attached Yaface HTML app:
 * - Expenses day invoice modal, accounts summary, printExpenseAccount (data.js line 992), printExpense (data.js line 889)
 * - printBranchView / trfBlock / renderBranchAnnual (data.js lines 1117, 1506-1562)
 * - printControlPage / renderControlPage (data.js lines 1121, 1591-1611)
 */
object PrintHtmlBusinessTemplates {

    private fun esc(s: String) = PrintHtmlTemplates.escapeHtml(s)
    private fun dmy(s: String) = PrintHtmlTemplates.dateValSlash(s)
    private fun qty(v: Double) = PrintHtmlTemplates.fmtQty(v)
    private fun money(store: YafaceStore, v: Double) = PrintHtmlTemplates.fmtMoney(store, v)
    private fun money3(store: YafaceStore, v: Double) = PrintHtmlTemplates.fmtMoney3(store, v)

    /**
     * Print for a single day's expense invoices modal (كشف مصروفات: <day>).
     */
    fun buildExpenseDayHtml(
        store: YafaceStore,
        dayId: Long,
        invoices: List<ExpenseInvoice>
    ): String {
        val dayName = StoreRepository.dayName(store, dayId)
        val rows = invoices.flatMap { inv -> inv.lines.map { inv to it } }
        val total = round2(invoices.sumOf { it.total })

        val rowsHtml = if (rows.isEmpty()) {
            """<tr><td colspan="5">لا توجد فواتير مصروفات لهذا اليوم</td></tr>"""
        } else {
            rows.joinToString("") { (inv, l) ->
                """<tr><td>${esc(dmy(inv.date))}</td><td>${esc(l.category)}</td><td>${esc(l.ownerName.ifBlank { "—" })}</td><td style="text-align:right">${esc(l.note.ifBlank { "—" })}</td><td class="amt">${esc(money(store, l.amount))}</td></tr>"""
            }
        }

        val breakdown = StoreRepository.dayExpenseBreakdown(store, dayId)
        val breakdownHtml = if (breakdown.effectiveQty > 0.0) {
            val itemLines = breakdown.items.joinToString("") { row ->
                val ratioTxt = if (row.unitsPerPiece != 1.0) " (كل ${qty(row.unitsPerPiece)} = 1)" else ""
                """<tr><td style="text-align:right">${esc(row.itemName)}$ratioTxt</td><td>${qty(row.physicalQty)}</td><td>${qty(row.effectiveQty)}</td><td class="amt">${esc(money3(store, row.expensePerPhysicalUnit))}</td><td class="amt">${esc(money(store, row.totalExpenseShare))}</td></tr>"""
            }
            """
<div class="summary" style="margin-top:10px">
<span>الحبات الفعلية: ${qty(breakdown.physicalQty)}</span>
<span>الحبات المحتسبة في الخرج: ${qty(breakdown.effectiveQty)}</span>
<span>خرج الحبة المحتسبة (1): ${esc(money3(store, breakdown.expensePerEffectiveUnit))}</span>
</div>
<table class="print-table exp-t" style="margin-top:6px">
<thead><tr><th>الصنف</th><th>الكمية الفعلية</th><th>المحتسبة في الخرج</th><th>خرج الحبة</th><th>إجمالي الخرج</th></tr></thead>
<tbody>$itemLines</tbody>
</table>
""".trimIndent()
        } else ""

        val body = """
<table class="print-table exp-t">
<thead><tr><th>التاريخ</th><th>نوع المصروف</th><th>اسم الحساب</th><th>البيان</th><th>المبلغ</th></tr></thead>
<tbody>$rowsHtml</tbody>
<tfoot><tr><th colspan="4">الإجمالي لفواتير اليوم</th><th class="amt">${esc(money(store, total))}</th></tr></tfoot>
</table>
$breakdownHtml
""".trimIndent()
        val css = """
.exp-t th{background:#e8edf5;color:#111}
.exp-t .amt{color:#c73535;font-weight:800}
.exp-t tfoot th{background:#f1f3f6}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("كشف مصروفات: $dayName", body, store.settings, css)
    }

    /**
     * Print full Expense Accounts summary + Expense Invoices Ledger (matching ExpensesScreen).
     */
    fun buildExpenseAccountsSummaryHtml(store: YafaceStore): String {
        val accs = store.expenseAccounts.filter { it.fixed.isBlank() }
        val allLines = store.expenseInvoices.flatMap { inv -> inv.lines.map { inv to it } }
        val totalExp = round2(store.expenseInvoices.sumOf { it.total })

        val accRowsHtml = if (accs.isEmpty()) {
            """<tr><td colspan="3">لا توجد حسابات مصروفات</td></tr>"""
        } else {
            accs.joinToString("") { acc ->
                val accLines = allLines.filter { it.second.accountId == acc.id }
                val invCount = accLines.map { it.first.id }.toSet().size
                val bal = round2(accLines.sumOf { it.second.amount })
                """<tr><td style="text-align:right">${esc(acc.name)}</td><td>$invCount</td><td class="amt">${esc(money(store, bal))}</td></tr>"""
            }
        }

        val ledgerRowsHtml = if (allLines.isEmpty()) {
            """<tr><td colspan="5">لا توجد فواتير مصروفات</td></tr>"""
        } else {
            allLines.joinToString("") { (inv, l) ->
                """<tr><td>${esc(dmy(inv.date))}</td><td>${esc(l.category)}</td><td>${esc(StoreRepository.dayName(store, inv.dayId))}</td><td style="text-align:right">${esc(l.note.ifBlank { "—" })}</td><td class="amt">${esc(money(store, l.amount))}</td></tr>"""
            }
        }

        val body = """
<div class="summary"><span>إجمالي الأرصدة: ${esc(money(store, totalExp))}</span><span>عدد الفواتير: ${store.expenseInvoices.size}</span></div>
<h3 class="sec-h">الأرصدة حسب الحساب</h3>
<table class="print-table exp-t">
<thead><tr><th>الحساب</th><th>عدد الفواتير</th><th>الرصيد</th></tr></thead>
<tbody>$accRowsHtml</tbody>
<tfoot><tr><th>الإجمالي</th><th>${store.expenseInvoices.size}</th><th class="amt">${esc(money(store, totalExp))}</th></tr></tfoot>
</table>
<h3 class="sec-h">سجل فواتير المصروفات</h3>
<table class="print-table exp-t">
<thead><tr><th>التاريخ</th><th>الحساب</th><th>اليوم</th><th>البيان</th><th>المبلغ</th></tr></thead>
<tbody>$ledgerRowsHtml</tbody>
</table>
""".trimIndent()
        val css = """
.sec-h{margin:14px 0 4px;font-size:14px;color:#172536;border-right:3px solid #1d3f91;padding-right:8px}
.exp-t th{background:#e8edf5;color:#111;font-size:11px}
.exp-t td{font-size:11px}
.exp-t .amt{color:#c73535;font-weight:800}
.exp-t tfoot th{background:#f1f3f6}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("كشف حسابات وفواتير المصروفات", body, store.settings, css)
    }

    /**
     * Exact clone of printExpenseAccount (data.js line 992).
     */
    fun buildExpenseAccountDetailHtml(store: YafaceStore, account: ExpenseAccount): String {
        data class ExpRow(val label: String, val amount: Double, val detail: String, val date: String)

        val rows = buildList {
            store.expenseInvoices.forEach { inv ->
                inv.lines.filter { it.accountId == account.id }.forEach { l ->
                    add(
                        ExpRow(
                            label = l.category.ifBlank { "مصروف تشغيلي" },
                            amount = l.amount,
                            detail = l.note.ifBlank { l.ownerName.ifBlank { inv.ref.ifBlank { "—" } } },
                            date = dmy(inv.date)
                        )
                    )
                }
            }
            store.operatingExpenses.filter { it.accountId == account.id }.forEach { e ->
                add(
                    ExpRow(
                        label = e.category.ifBlank { "مصروف تشغيلي" },
                        amount = e.amount,
                        detail = e.note.ifBlank { e.ref.ifBlank { "—" } },
                        date = dmy(e.date)
                    )
                )
            }
        }
        val total = round2(rows.sumOf { it.amount })
        val rowsHtml = if (rows.isEmpty()) {
            """<tr><td colspan="4">لا توجد حركات مسجلة لهذا الحساب</td></tr>"""
        } else {
            rows.joinToString("") { r ->
                """<tr><td>${esc(r.label)}</td><td class="amt">${esc(money(store, r.amount))}</td><td style="text-align:right">${esc(r.detail)}</td><td>${esc(r.date)}</td></tr>"""
            }
        }

        val body = """
<h3 style="text-align:center;margin:6px 0 10px">كشف حساب المصروفات: ${esc(account.name)}</h3>
<table class="print-table exp-t">
<thead><tr><th>النوع</th><th>المبلغ</th><th>التفصيل</th><th>التاريخ</th></tr></thead>
<tbody>$rowsHtml</tbody>
</table>
<div class="summary"><span>الإجمالي</span><span class="amt">${esc(money(store, total))}</span></div>
""".trimIndent()
        val css = """
.exp-t th{background:#eee;color:#111}
.amt{color:#c73535;font-weight:800}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("كشف حساب المصروفات — ${account.name}", body, store.settings, css)
    }

    /**
     * Exact clone of Seller Branches — المتحكم (ctl).
     */
    fun buildSellerControllerHtml(
        store: YafaceStore,
        customer: Account,
        groups: List<DayGroup>
    ): String {
        val cards = listOf(
            "حوالات المبيعات" to StoreRepository.sellerControlBalance(customer, "sales"),
            "الأرباح والسحوبات قسم المورد" to StoreRepository.sellerControlBalance(customer, "p1"),
            "الأرباح والسحوبات قسم البائع" to StoreRepository.sellerControlBalance(customer, "p2")
        ).joinToString("") { (lbl, valAmt) ->
            val sign = when {
                valAmt > 0.0 -> "لكم: "
                valAmt < 0.0 -> "عليكم: "
                else -> ""
            }
            val valClass = when {
                valAmt > 0.0 -> "green"
                valAmt < 0.0 -> "red"
                else -> ""
            }
            """<div class="ctl-card"><div class="ctl-lbl">${esc(lbl)}</div><div class="ctl-val $valClass">${esc(sign + money(store, abs(valAmt)))}</div></div>"""
        }
        val body = """<div class="ctl-grid">$cards</div>"""
        val css = """
.ctl-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px;margin:12px 0}
.ctl-card{border:2px solid #d9c99b;border-radius:14px;padding:14px 10px;text-align:center;background:#faf7f0}
.ctl-lbl{font-size:12px;color:#5a3b1c;font-weight:700;margin-bottom:6px}
.ctl-val{font-size:16px;font-weight:900;color:#2b1505}
.ctl-val.green{color:#2e7d32!important}
.ctl-val.red{color:#c0392b!important}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("${customer.name} — المتحكم", body, store.settings, css)
    }

    /**
     * Exact clone of Seller Branches — فرع الفواتير (inv, data.js line 1511).
     */
    fun buildSellerInvoicesHtml(
        store: YafaceStore,
        customer: Account,
        group: DayGroup,
        rows: List<StoreRepository.SellerDayRow>
    ): String {
        val range = if (group.start.isNotBlank() && group.end.isNotBlank()) "${dmy(group.start)} ← ${dmy(group.end)}" else group.start.ifBlank { group.end }
        val rowsHtml = if (rows.isEmpty()) {
            """<tr><td colspan="5">لا توجد فواتير في هذه المجموعة</td></tr>"""
        } else {
            rows.joinToString("") { i ->
                """<tr><td>${esc(dmy(i.date))}</td><td>${qty(i.qty)}</td><td>${esc(money(store, i.buy))}</td><td>${esc(money(store, i.exp))}</td><td>${esc(money(store, i.buy + i.exp))}</td></tr>"""
            }
        }
        val body = """
<div class="meta-line"><strong>${esc(group.name)}</strong> — ${esc(range)}</div>
<table class="print-table">
<thead><tr><th>التاريخ</th><th>عدد الحبة</th><th>سعر الشراء</th><th>الخرج</th><th>الإجمالي</th></tr></thead>
<tbody>$rowsHtml</tbody>
</table>
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("${customer.name} — فرع الفواتير", body, store.settings)
    }

    /**
     * Exact clone of Seller Branches — فرع تحويل الشراء (trfBlock, data.js lines 1532-1544),
     * including the daily rows table, manual inputs, and final breakdown.
     */
    fun buildSellerTransferHtml(
        store: YafaceStore,
        customer: Account,
        group: DayGroup,
        r: StoreRepository.SellerTransferResult
    ): String {
        val range = if (group.start.isNotBlank() && group.end.isNotBlank()) "${dmy(group.start)} ← ${dmy(group.end)}" else group.start.ifBlank { group.end }
        val dayRowsHtml = if (r.dayRows.isEmpty()) {
            """<tr><td colspan="5">لا توجد فواتير لهذه المجموعة</td></tr>"""
        } else {
            r.dayRows.joinToString("") { d ->
                """<tr><td>${esc(dmy(d.date))}</td><td>${qty(d.qty)}</td><td>${esc(money(store, d.buy))}</td><td>${esc(money(store, d.exp))}</td><td>${esc(money(store, d.buy + d.exp))}</td></tr>"""
            }
        }
        val diffCls = when {
            r.diff > 0.0 -> "amt-green"
            r.diff < 0.0 -> "amt-red"
            else -> ""
        }
        val body = """
<div class="meta-line"><strong>${esc(group.name)}</strong> — ${esc(range)}</div>
<table class="print-table">
<thead><tr><th>اليوم / التاريخ</th><th>عدد الحبة</th><th>سعر الشراء</th><th>خرج</th><th>إجمالي الشراء</th></tr></thead>
<tbody>$dayRowsHtml</tbody>
<tfoot><tr><th>الجملة</th><th>${qty(r.qty)}</th><th></th><th></th><th>${esc(money(store, r.oldTotal))}</th></tr></tfoot>
</table>

<h3 class="sec-h">المدخلات اليدوية</h3>
<table class="print-table trf-kv">
<tbody>
<tr><td class="lbl">سعر السعودي القديم</td><td>${qty(r.transfer.oldPrice)}</td><td class="lbl">سعر شراء السعودي جديد</td><td>${qty(r.transfer.newPrice)}</td></tr>
<tr><td class="lbl">رداع ← القهوه</td><td>${qty(r.transfer.rentRada)}</td><td class="lbl">القهوه ← مكان بيع</td><td>${qty(r.transfer.rentShip)}</td></tr>
<tr><td class="lbl">بيع الأسبوع المفصل</td><td colspan="3"><strong>${esc(money(store, r.transfer.weeklySale))}</strong></td></tr>
</tbody>
</table>

<h3 class="sec-h">التفصيل النهائي</h3>
<table class="print-table trf-kv">
<tbody>
<tr><td class="lbl">مبلغ الشراء القديم</td><td><strong>${esc(money(store, r.oldTotal))}</strong></td></tr>
<tr><td class="lbl">معامل الصرف</td><td><strong>${qty(r.exchange)}</strong></td></tr>
<tr><td class="lbl">إجمالي الشراء الجديد</td><td><strong>${esc(money(store, r.newTotal))}</strong></td></tr>
<tr><td class="lbl">إجمالي المصروفات (الشراء الجديد + القهوه + مكان البيع)</td><td><strong>${esc(money(store, r.totalExpenses))}</strong></td></tr>
<tr><td class="lbl">الفارق (البيع الأسبوعي − المصروفات)</td><td class="$diffCls"><strong>${esc(money(store, r.diff))}</strong></td></tr>
<tr><td class="lbl">النتيجة</td><td class="$diffCls"><strong>${esc(r.label)}</strong></td></tr>
</tbody>
</table>
""".trimIndent()
        val css = """
.sec-h{margin:14px 0 4px;font-size:14px;color:#172536;border-right:3px solid #7a3f17;padding-right:8px}
.trf-kv td{text-align:right;padding:7px 9px}
.trf-kv td.lbl{background:#f7f5ef;font-weight:800;width:45%}
.print-table tfoot th{background:#f1f3f6}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("${customer.name} — فرع تحويل الشراء", body, store.settings, css)
    }

    /**
     * Exact clone of Seller Branches — الكشف السنوي (renderBranchAnnual, data.js lines 1555-1562),
     * including the <tfoot> الجملة row.
     */
    fun buildSellerAnnualHtml(
        store: YafaceStore,
        customer: Account,
        pairs: List<Pair<DayGroup, StoreRepository.SellerTransferResult>>
    ): String {
        val totQty = pairs.sumOf { it.second.qty }
        val totBuy = pairs.sumOf { it.second.totalExpenses }
        val totSale = pairs.sumOf { it.second.weeklySale }
        val totDiff = pairs.sumOf { it.second.diff }
        val totGap = pairs.sumOf { it.second.gap }

        val rowsHtml = if (pairs.isEmpty()) {
            """<tr><td colspan="7">لا توجد بيانات</td></tr>"""
        } else {
            pairs.joinToString("") { (g, r) ->
                val dCls = when {
                    r.diff > 0.0 -> "amt-green"
                    r.diff < 0.0 -> "amt-red"
                    else -> ""
                }
                val gapCls = when {
                    r.gap > 0.0 -> "amt-green"
                    r.gap < 0.0 -> "amt-red"
                    else -> ""
                }
                """<tr><td>${esc(dmy(g.start))}</td><td>${esc(dmy(g.end))}</td><td>${qty(r.qty)}</td><td>${esc(money(store, r.totalExpenses))}</td><td>${esc(money(store, r.weeklySale))}</td><td class="$dCls" style="font-weight:800">${esc(r.label)} ${esc(money(store, abs(r.diff)))}</td><td class="$gapCls" style="font-weight:800">${esc(money(store, r.gap))}</td></tr>"""
            }
        }
        val totDiffCls = when {
            totDiff > 0.0 -> "amt-green"
            totDiff < 0.0 -> "amt-red"
            else -> ""
        }
        val totGapCls = when {
            totGap > 0.0 -> "amt-green"
            totGap < 0.0 -> "amt-red"
            else -> ""
        }

        val body = """
<table class="print-table ann-t">
<thead><tr><th>من</th><th>إلى</th><th>عدد الحبة</th><th>الشراء الجديد</th><th>البيع الجديد</th><th>ربح/خسارة</th><th>الفارق</th></tr></thead>
<tbody>$rowsHtml</tbody>
<tfoot><tr><th colspan="2">الجملة</th><th>${qty(totQty)}</th><th>${esc(money(store, totBuy))}</th><th>${esc(money(store, totSale))}</th><th class="$totDiffCls">${esc(money(store, totDiff))}</th><th class="$totGapCls">${esc(money(store, totGap))}</th></tr></tfoot>
</table>
""".trimIndent()
        val css = """
.ann-t th,.ann-t td{font-size:10px;padding:6px 3px}
.ann-t tfoot th{background:#f1f3f6}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("${customer.name} — الكشف السنوي", body, store.settings, css)
    }

    /**
     * Exact clone of SellerControlPage (renderControlPage + printControlPage, data.js lines 1591-1611).
     */
    data class CtlPrintRow(
        val date: String,
        val type: String,
        val amount: Double,
        val note: String,
        val pending: Boolean,
        val balance: Double,
        val debit: Double = 0.0,
        val credit: Double = 0.0
    )

    fun buildSellerControlPageHtml(
        store: YafaceStore,
        customer: Account,
        kind: String,
        titleLabel: String,
        sumD: Double,
        sumC: Double,
        rows: List<CtlPrintRow>
    ): String {
        val owedByUs = sumC
        val owedToUs = sumD
        val net = sumD - sumC
        val bal = abs(net)
        val balLabel = when {
            net > 0.0 -> "الرصيد لكم"
            net < 0.0 -> "الرصيد عليكم"
            else -> "لا يوجد رصيد"
        }
        val balCardClass = when {
            net > 0.0 -> "green"
            net < 0.0 -> "red"
            else -> "blue"
        }

        val rowsHtml = if (rows.isEmpty()) {
            """<tr><td colspan="4">لا توجد حركات ضمن الفترة المحددة</td></tr>"""
        } else {
            rows.joinToString("") { r ->
                val style = if (r.pending) """ style="opacity:.6"""" else ""
                val amtClass = when {
                    r.debit > r.credit -> "green"
                    r.credit > r.debit -> "red"
                    r.type.contains("لكم") -> "green"
                    r.type.contains("عليكم") -> "red"
                    else -> ""
                }
                val balText = if (r.pending) "—" else money(store, r.balance)
                val balClass = when {
                    r.pending -> ""
                    r.balance > 0.0 -> "green"
                    r.balance < 0.0 -> "red"
                    else -> ""
                }
                """<tr$style><td class="$amtClass"><b>${esc(r.type)}</b><small style="display:block;color:#718096;font-size:10px;margin-top:3px">${esc(dmy(r.date))}</small></td><td class="$amtClass">${esc(money(store, abs(r.amount)))}</td><td style="white-space:pre-line;text-align:right">${esc(r.note.ifBlank { "—" })}</td><td class="bal $balClass">${esc(balText)}</td></tr>"""
            }
        }

        val body = """
<div class="ctl-cards">
<div class="ctl-card"><div class="lbl">الإجمالي عليكم</div><div class="val red">${esc(money(store, owedByUs))}</div></div>
<div class="ctl-card"><div class="lbl">الإجمالي لكم</div><div class="val green">${esc(money(store, owedToUs))}</div></div>
<div class="ctl-card"><div class="lbl">$balLabel</div><div class="val $balCardClass">${esc(money(store, bal))}</div></div>
</div>
<table class="print-table">
<thead><tr><th>النوع</th><th>المبلغ</th><th>البيان</th><th>الرصيد التراكمي</th></tr></thead>
<tbody>$rowsHtml</tbody>
</table>
""".trimIndent()
        val css = """
.ctl-cards{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px;margin:10px 0 12px}
.ctl-card{background:#fff;border:2px solid #334155;border-radius:14px;padding:10px;text-align:center}
.ctl-card .lbl{font-size:12px;color:#475569}
.ctl-card .val{font-size:16px;font-weight:800;direction:ltr;margin-top:3px}
.ctl-card .red,.print-table .red{color:#c0392b!important;font-weight:800}
.ctl-card .green,.print-table .green{color:#2e7d32!important;font-weight:800}
.ctl-card .blue{color:#1e3a8a}
.print-table .bal{font-weight:800}
""".trimIndent()
        return PrintHtmlTemplates.yafacePrintShell("${customer.name} — $titleLabel", body, store.settings, css)
    }
}
