package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class TrashSectionSpec(
    val key: String,
    val label: String,
    val icon: String
)

val TRASH_SECTIONS: List<TrashSectionSpec> = listOf(
    TrashSectionSpec("customers", "حسابات التفصيل للبياعين", "👥"),
    TrashSectionSpec("suppliers", "حسابات الرعية", "🚚"),
    TrashSectionSpec("rentOwners", "حسابات الإجارات جديد", "🧾"),
    TrashSectionSpec("expenseOwners", "حسابات المخروجات والمصروفات", "💸"),
    TrashSectionSpec("profitPartners", "حسابات الأرباح", "📈"),
    TrashSectionSpec("generalAccounts", "الحسابات الخصوصية", "🗂️"),
    TrashSectionSpec("cashboxes", "الصناديق والصرافين", "🏦"),
    TrashSectionSpec("weeks", "الأسابيع والأيام", "📅"),
    TrashSectionSpec("qatTypes", "الشروات وأنواع القات", "🌿"),
    TrashSectionSpec("purchases", "الشراء من الرعية", "🌾"),
    TrashSectionSpec("sales", "موزع القات (المبيعات)", "🛒"),
    TrashSectionSpec("expenseInvoices", "تقسيم الخرج", "🧮"),
    TrashSectionSpec("dailySellers", "تفصيل البياع اليومي", "📋"),
    TrashSectionSpec("currencies", "العملات", "🪙"),
    TrashSectionSpec("other", "محذوفات أخرى", "♻️")
)

object TrashManager {
    private const val MAX_TRASH_ENTRIES = 500
    private var idSeq = 0L

    private fun nextId(st: YafaceStore): Long {
        idSeq = (idSeq + 1L) % 1000L
        val base = System.currentTimeMillis() * 1000L + idSeq
        val maxExisting = st.trashItems.maxOfOrNull { it.id } ?: 0L
        return if (base > maxExisting) base else maxExisting + 1L
    }

    private fun pushEntry(
        st: YafaceStore,
        section: String,
        kind: String,
        title: String,
        details: String,
        payloadObj: JSONObject
    ) {
        st.trashItems.add(
            0,
            TrashEntry(
                id = nextId(st),
                date = nowLabel(),
                kind = kind,
                title = title.ifBlank { "عنصر محذوف" },
                section = section,
                details = details,
                payload = payloadObj.toString()
            )
        )
        if (st.trashItems.size > MAX_TRASH_ENTRIES) {
            st.trashItems = st.trashItems.take(MAX_TRASH_ENTRIES).toMutableList()
        }
    }

    fun accountSection(kind: String): String = when (kind) {
        "customer" -> "customers"
        "supplier" -> "suppliers"
        "rentOwner" -> "rentOwners"
        "expenseOwner" -> "expenseOwners"
        "profitPartner" -> "profitPartners"
        "generalAccount" -> "generalAccounts"
        else -> "customers"
    }

    fun effectiveSection(entry: TrashEntry): String {
        if (entry.section.isNotBlank() && TRASH_SECTIONS.any { it.key == entry.section }) {
            return entry.section
        }
        return when {
            entry.kind.contains("customer") -> "customers"
            entry.kind.contains("supplier") -> "suppliers"
            entry.kind.contains("rent") -> "rentOwners"
            entry.kind.contains("expenseOwner") || entry.kind == "expenseAccount" -> "expenseOwners"
            entry.kind.contains("profitPartner") -> "profitPartners"
            entry.kind.contains("generalAccount") -> "generalAccounts"
            entry.kind == "cashbox" -> "cashboxes"
            entry.kind == "day" || entry.kind == "dayGroup" -> "weeks"
            entry.kind == "item" || entry.kind == "itemGroup" -> "qatTypes"
            entry.kind == "purchase" -> "purchases"
            entry.kind == "saleLine" -> "sales"
            entry.kind == "expenseLine" -> "expenseInvoices"
            entry.kind.startsWith("daily") -> "dailySellers"
            entry.kind == "currency" -> "currencies"
            else -> "other"
        }
    }

    fun kindLabel(kind: String): String = when (kind) {
        "account" -> "حساب"
        "folder" -> "مكان"
        "accountTxn" -> "سند / حركة"
        "saudiInvoice" -> "فاتورة سعودي"
        "expenseAccount" -> "حساب مصروف"
        "cashbox" -> "صندوق"
        "dayGroup" -> "أسبوع"
        "day" -> "يوم"
        "item" -> "نوع قات"
        "itemGroup" -> "شروة كاملة"
        "purchase" -> "شراء"
        "saleLine" -> "بند توزيع"
        "expenseLine" -> "بند خرج"
        "dailyWeek" -> "أسبوع يومي"
        "dailyAccount" -> "بياع يومي"
        "dailyWeekAccount" -> "بياع من أسبوع"
        "dailyEntry" -> "سطر يومي"
        "dailyType" -> "نوع بياع يومي"
        "currency" -> "عملة"
        else -> kind.ifBlank { "عنصر" }
    }

    // ===== Record Helpers =====

    fun recordAccount(st: YafaceStore, kind: String, acc: Account) {
        val encoded = YafaceJsonCodec.encodeAccounts(listOf(acc)).optJSONObject(0) ?: return
        val folderName = StoreRepository.folderList(st, kind).find { it.id == acc.folderId }?.name.orEmpty()
        val detailParts = listOfNotNull(
            folderName.takeIf { it.isNotBlank() }?.let { "مكان: $it" },
            "الرصيد: ${StoreRepository.fmt(acc.balance)}",
            if (acc.transactions.isNotEmpty()) "${acc.transactions.size} حركة" else null
        )
        pushEntry(
            st = st,
            section = accountSection(kind),
            kind = "account",
            title = acc.name,
            details = detailParts.joinToString(" • "),
            payloadObj = JSONObject().put("accountKind", kind).put("account", encoded)
        )
    }

    fun recordFolder(st: YafaceStore, kind: String, folder: Folder) {
        pushEntry(
            st = st,
            section = accountSection(kind),
            kind = "folder",
            title = folder.name,
            details = "مكان حسابات",
            payloadObj = JSONObject()
                .put("accountKind", kind)
                .put("folder", JSONObject().put("id", folder.id).put("name", folder.name))
        )
    }

    fun recordAccountTxn(st: YafaceStore, kind: String, acc: Account, txn: AccountTxn) {
        val dummyAcc = Account(id = acc.id, name = acc.name, transactions = mutableListOf(txn))
        val encodedTxn = YafaceJsonCodec.encodeAccounts(listOf(dummyAcc))
            .optJSONObject(0)?.optJSONArray("transactions")?.optJSONObject(0) ?: return
        val amt = if (txn.debit > 0) txn.debit else txn.credit
        val side = when {
            txn.debit > 0 -> "مدين / عليكم"
            txn.credit > 0 -> "دائن / لكم"
            else -> ""
        }
        val title = listOf(txn.type.ifBlank { "سند" }, acc.name).filter { it.isNotBlank() }.joinToString(" — ")
        val details = listOfNotNull(
            txn.date.takeIf { it.isNotBlank() },
            if (amt > 0) "${StoreRepository.fmt(amt)} $side".trim() else null,
            txn.note.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        pushEntry(
            st = st,
            section = accountSection(kind),
            kind = "accountTxn",
            title = title,
            details = details,
            payloadObj = JSONObject()
                .put("accountKind", kind)
                .put("accountId", acc.id)
                .put("accountName", acc.name)
                .put("txn", encodedTxn)
        )
    }

    fun recordSellerSaudiInvoice(st: YafaceStore, inv: SellerSaudiPurchaseInvoice) {
        val obj = JSONObject()
            .put("id", inv.id)
            .put("date", inv.date)
            .put("groupId", inv.groupId)
            .put("groupName", inv.groupName)
            .put("groupStart", inv.groupStart)
            .put("groupEnd", inv.groupEnd)
            .put("sellerId", inv.sellerId)
            .put("sellerName", inv.sellerName)
            .put("oldTotal", inv.oldTotal)
            .put("oldRate", inv.oldRate)
            .put("totalSar", inv.totalSar)
            .put("suppliedSar", inv.suppliedSar)
            .put("sellerBuyRate", inv.sellerBuyRate)
            .put("suppliedBoxId", inv.suppliedBoxId)
            .put("suppliedBoxName", inv.suppliedBoxName)
            .put("remainingSar", inv.remainingSar)
            .put("exchangeBuyRate", inv.exchangeBuyRate)
            .put("exchangeBoxId", inv.exchangeBoxId)
            .put("exchangeBoxName", inv.exchangeBoxName)
            .put("totalNewCost", inv.totalNewCost)
            .put("effectiveNewRate", inv.effectiveNewRate)
        pushEntry(
            st = st,
            section = "customers",
            kind = "saudiInvoice",
            title = "فاتورة سعودي — ${inv.sellerName}",
            details = "${inv.groupName} • ${inv.date} • ${StoreRepository.fmt(inv.totalSar)} ر.س",
            payloadObj = JSONObject().put("invoice", obj)
        )
    }

    fun recordCashbox(st: YafaceStore, box: Cashbox) {
        val scopeLabel = if (box.scope == "south") "صرافين الجنوب" else "صرافين الشمال"
        pushEntry(
            st = st,
            section = "cashboxes",
            kind = "cashbox",
            title = box.name,
            details = "$scopeLabel • افتتاحي: ${StoreRepository.fmt(box.opening)}",
            payloadObj = JSONObject().put(
                "cashbox",
                JSONObject()
                    .put("id", box.id)
                    .put("name", box.name)
                    .put("opening", box.opening)
                    .put("scope", box.scope)
            )
        )
    }

    fun recordDayGroup(st: YafaceStore, grp: DayGroup) {
        pushEntry(
            st = st,
            section = "weeks",
            kind = "dayGroup",
            title = grp.name,
            details = listOf(grp.start, grp.end).filter { it.isNotBlank() }.joinToString(" ← "),
            payloadObj = JSONObject().put(
                "dayGroup",
                JSONObject()
                    .put("id", grp.id)
                    .put("name", grp.name)
                    .put("start", grp.start)
                    .put("end", grp.end)
                    .put("accountIds", JSONArray().apply { grp.accountIds.forEach { put(it) } })
            )
        )
    }

    fun recordDay(st: YafaceStore, day: WarehouseDay) {
        val grpName = st.dayGroups.find { it.id == day.groupId }?.name.orEmpty()
        pushEntry(
            st = st,
            section = "weeks",
            kind = "day",
            title = day.name.ifBlank { "يوم ${day.date}" },
            details = listOfNotNull(day.date.takeIf { it.isNotBlank() }, grpName.takeIf { it.isNotBlank() }).joinToString(" • "),
            payloadObj = JSONObject().put(
                "day",
                JSONObject()
                    .put("id", day.id)
                    .put("name", day.name)
                    .put("date", day.date)
                    .put("location", day.location)
                    .put("groupId", day.groupId)
            )
        )
    }

    fun recordExpenseAccount(st: YafaceStore, acc: ExpenseAccount) {
        pushEntry(
            st = st,
            section = "expenseOwners",
            kind = "expenseAccount",
            title = acc.name,
            details = "حساب مصروف",
            payloadObj = JSONObject().put(
                "expenseAccount",
                JSONObject().put("id", acc.id).put("name", acc.name).put("fixed", acc.fixed)
            )
        )
    }

    private fun encodeItem(itm: StoreItem): JSONObject = JSONObject().apply {
        put("id", itm.id)
        put("name", itm.name)
        put("barcode", itm.barcode)
        put("category", itm.category)
        put("unit", itm.unit)
        put("cost", itm.cost)
        put("margin", itm.margin)
        put("price", itm.price)
        put("min", itm.min)
        put("expenseUnitsPerPiece", itm.expenseUnitsPerPiece)
        put("stock", JSONObject().apply { itm.stock.forEach { (k, v) -> put(k.toString(), v) } })
    }

    private fun decodeItem(o: JSONObject): StoreItem {
        val stockMap = mutableMapOf<Long, Double>()
        o.optJSONObject("stock")?.let { s ->
            val keys = s.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toLongOrNull()?.let { stockMap[it] = s.optDouble(k, 0.0) }
            }
        }
        return StoreItem(
            id = o.optLong("id"),
            name = o.optString("name"),
            barcode = o.optString("barcode"),
            category = o.optString("category"),
            unit = o.optString("unit", "حبة"),
            cost = o.optDouble("cost", 0.0),
            margin = o.optDouble("margin", 0.0),
            price = o.optDouble("price", 0.0),
            min = o.optDouble("min", 0.0),
            stock = stockMap,
            expenseUnitsPerPiece = o.optDouble("expenseUnitsPerPiece", 1.0)
        )
    }

    fun recordItem(st: YafaceStore, itm: StoreItem) {
        val qty = StoreRepository.totalQty(itm)
        pushEntry(
            st = st,
            section = "qatTypes",
            kind = "item",
            title = itm.name,
            details = listOfNotNull(
                itm.category.takeIf { it.isNotBlank() }?.let { "شروة: $it" },
                "الوحدة: ${itm.unit}",
                if (qty != 0.0) "الرصيد: ${StoreRepository.fmt(qty)}" else null
            ).joinToString(" • "),
            payloadObj = JSONObject().put("item", encodeItem(itm))
        )
    }

    fun recordItemGroup(st: YafaceStore, grp: ItemGroup, childItems: List<StoreItem>) {
        pushEntry(
            st = st,
            section = "qatTypes",
            kind = "itemGroup",
            title = grp.name,
            details = "شروة كاملة • ${childItems.size} نوع مرتبط • الوحدة: ${grp.unit}",
            payloadObj = JSONObject()
                .put("group", JSONObject().put("id", grp.id).put("name", grp.name).put("unit", grp.unit))
                .put("items", JSONArray().apply { childItems.forEach { put(encodeItem(it)) } })
        )
    }

    fun recordPurchase(
        st: YafaceStore,
        p: PurchaseItem,
        itemName: String,
        supplierName: String,
        hadCashAdjustment: Boolean,
        cashDelta: Double
    ) {
        val pObj = JSONObject()
            .put("id", p.id)
            .put("date", p.date)
            .put("ref", p.ref)
            .put("itemId", p.itemId)
            .put("wh", p.wh)
            .put("qty", p.qty)
            .put("cost", p.cost)
            .put("total", p.total)
            .put("supplierId", p.supplierId ?: -1L)
            .put("boxId", p.boxId ?: -1L)
            .put("invoiceTotal", p.invoiceTotal)
            .put("paidAmount", p.paidAmount)
            .put("dueAmount", p.dueAmount)
            .put("expiryDate", p.expiryDate)
            .put("remainingQty", p.remainingQty)
        val details = listOfNotNull(
            p.date.takeIf { it.isNotBlank() },
            "الكمية: ${StoreRepository.fmt(p.qty)}",
            "الإجمالي: ${StoreRepository.fmt(p.total)}",
            supplierName.takeIf { it.isNotBlank() }?.let { "المورد: $it" }
        ).joinToString(" • ")
        pushEntry(
            st = st,
            section = "purchases",
            kind = "purchase",
            title = "شراء ${itemName.ifBlank { p.ref }}",
            details = details,
            payloadObj = JSONObject()
                .put("purchase", pObj)
                .put("hadCashAdjustment", hadCashAdjustment)
                .put("cashDelta", cashDelta)
        )
    }

    fun recordExpenseLine(st: YafaceStore, inv: ExpenseInvoice, line: ExpenseInvoiceLine) {
        val lineObj = JSONObject()
            .put("accountId", line.accountId)
            .put("category", line.category)
            .put("ownerId", line.ownerId)
            .put("ownerName", line.ownerName)
            .put("note", line.note)
            .put("amount", line.amount)
        val invObj = JSONObject()
            .put("id", inv.id)
            .put("ref", inv.ref)
            .put("date", inv.date)
            .put("dayId", inv.dayId)
        pushEntry(
            st = st,
            section = "expenseInvoices",
            kind = "expenseLine",
            title = line.category.ifBlank { "بند مصروف" } + (if (line.ownerName.isNotBlank()) " — ${line.ownerName}" else ""),
            details = listOfNotNull(
                inv.date.takeIf { it.isNotBlank() },
                "المبلغ: ${StoreRepository.fmt(line.amount)}",
                line.note.takeIf { it.isNotBlank() }
            ).joinToString(" • "),
            payloadObj = JSONObject().put("inv", invObj).put("line", lineObj)
        )
    }

    fun recordSaleLine(st: YafaceStore, sale: SaleInvoice, line: SaleLine, refund: Double) {
        val lineObj = JSONObject()
            .put("itemId", line.itemId)
            .put("name", line.name)
            .put("qty", line.qty)
            .put("price", line.price)
            .put("cost", line.cost)
            .put("total", line.total)
            .put("lotAllocations", JSONArray().apply {
                line.lotAllocations.forEach { put(JSONObject().put("purchaseId", it.purchaseId).put("qty", it.qty)) }
            })
        val saleObj = JSONObject()
            .put("id", sale.id)
            .put("date", sale.date)
            .put("key", sale.key)
            .put("customerId", sale.customerId)
            .put("customer", sale.customer)
            .put("warehouse", sale.warehouse)
            .put("discount", sale.discount)
            .put("paidCurrency", sale.paidCurrency)
            .put("paidUnits", sale.paidUnits)
            .put("paidRate", sale.paidRate)
            .put("status", sale.status)
        pushEntry(
            st = st,
            section = "sales",
            kind = "saleLine",
            title = "توزيع ${line.name} — ${sale.customer}",
            details = listOfNotNull(
                sale.date.takeIf { it.isNotBlank() },
                "الكمية: ${StoreRepository.fmt(line.qty)}",
                "الإجمالي: ${StoreRepository.fmt(line.total)}"
            ).joinToString(" • "),
            payloadObj = JSONObject().put("sale", saleObj).put("line", lineObj).put("refund", refund)
        )
    }

    private fun encodeDailyEntry(e: DailySellerEntry): JSONObject = JSONObject()
        .put("id", e.id)
        .put("date", e.date)
        .put("items", JSONArray().apply {
            e.items.forEach { l ->
                put(JSONObject().put("type", l.type).put("qty", l.qty).put("amount", l.amount))
            }
        })

    private fun decodeDailyEntry(o: JSONObject): DailySellerEntry {
        val items = mutableListOf<DailySellerItemLine>()
        o.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val x = arr.optJSONObject(i) ?: continue
                items.add(DailySellerItemLine(x.optString("type"), x.optDouble("qty", 0.0), x.optDouble("amount", 0.0)))
            }
        }
        return DailySellerEntry(o.optString("id"), o.optString("date"), items)
    }

    fun recordDailyWeek(st: YafaceStore, w: DailySellerWeek) {
        val obj = JSONObject()
            .put("id", w.id)
            .put("name", w.name)
            .put("startDate", w.startDate)
            .put("endDate", w.endDate)
            .put("accountIds", JSONArray().apply { w.accountIds.forEach { put(it) } })
            .put("entries", JSONObject().apply {
                w.entries.forEach { (accId, list) ->
                    put(accId, JSONArray().apply { list.forEach { put(encodeDailyEntry(it)) } })
                }
            })
        val entriesCount = w.entries.values.sumOf { it.size }
        pushEntry(
            st = st,
            section = "dailySellers",
            kind = "dailyWeek",
            title = w.name,
            details = "${w.accountIds.size} بياع • $entriesCount سطر يومي",
            payloadObj = JSONObject().put("week", obj)
        )
    }

    fun recordDailyAccount(st: YafaceStore, acc: DailySellerAccount) {
        val links = JSONArray()
        var totalEntries = 0
        st.dailySellerWeeks.forEach { w ->
            val hasLink = acc.id in w.accountIds
            val list = w.entries[acc.id].orEmpty()
            if (hasLink || list.isNotEmpty()) {
                totalEntries += list.size
                links.put(
                    JSONObject()
                        .put("weekId", w.id)
                        .put("entries", JSONArray().apply { list.forEach { put(encodeDailyEntry(it)) } })
                )
            }
        }
        pushEntry(
            st = st,
            section = "dailySellers",
            kind = "dailyAccount",
            title = acc.name,
            details = if (totalEntries > 0) "بياع يومي • $totalEntries سطر مرتبط" else "حساب بياع يومي",
            payloadObj = JSONObject()
                .put("account", JSONObject().put("id", acc.id).put("name", acc.name))
                .put("links", links)
        )
    }

    fun recordDailyWeekAccount(st: YafaceStore, week: DailySellerWeek, accId: String, accName: String, entries: List<DailySellerEntry>) {
        pushEntry(
            st = st,
            section = "dailySellers",
            kind = "dailyWeekAccount",
            title = "$accName (${week.name})",
            details = "${entries.size} سطر يومي",
            payloadObj = JSONObject()
                .put("weekId", week.id)
                .put("accountId", accId)
                .put("entries", JSONArray().apply { entries.forEach { put(encodeDailyEntry(it)) } })
        )
    }

    fun recordDailyEntry(st: YafaceStore, week: DailySellerWeek, accId: String, accName: String, entry: DailySellerEntry) {
        val sum = entry.items.sumOf { it.amount }
        pushEntry(
            st = st,
            section = "dailySellers",
            kind = "dailyEntry",
            title = "$accName — ${entry.date}",
            details = "${week.name} • ${entry.items.size} صنف • ${StoreRepository.fmt(sum)}",
            payloadObj = JSONObject()
                .put("weekId", week.id)
                .put("accountId", accId)
                .put("entry", encodeDailyEntry(entry))
        )
    }

    fun recordDailyType(st: YafaceStore, t: DailySellerType) {
        pushEntry(
            st = st,
            section = "dailySellers",
            kind = "dailyType",
            title = t.name,
            details = "نوع قات في البياع اليومي",
            payloadObj = JSONObject().put("type", JSONObject().put("id", t.id).put("name", t.name))
        )
    }

    fun recordCurrency(st: YafaceStore, c: CurrencyItem) {
        pushEntry(
            st = st,
            section = "currencies",
            kind = "currency",
            title = c.name,
            details = "السعر: ${c.rate}" + (if (c.symbol.isNotBlank()) " • الرمز: ${c.symbol}" else ""),
            payloadObj = JSONObject().put(
                "currency",
                JSONObject().put("name", c.name).put("rate", c.rate).put("symbol", c.symbol)
            )
        )
    }

    // ===== Restore Engine =====

    fun restoreEntry(st: YafaceStore, entry: TrashEntry): String? {
        if (entry.payload.isBlank()) {
            return "هذا العنصر قديم ولا يحتوي على بيانات قابلة للاستعادة"
        }
        return runCatching {
            val p = JSONObject(entry.payload)
            when (entry.kind) {
                "account" -> {
                    val kind = p.optString("accountKind", "customer")
                    val accJson = p.optJSONObject("account") ?: return "بيانات الحساب غير مكتملة"
                    val list = StoreRepository.accountList(st, kind)
                    val folders = StoreRepository.folderList(st, kind)
                    val decoded = YafaceJsonCodec.decodeAccounts(JSONArray().put(accJson), folders.firstOrNull()?.id.orEmpty())
                        .firstOrNull() ?: return "تعذر قراءة بيانات الحساب"
                    if (list.any { it.id == decoded.id }) return "هذا الحساب موجود مسبقاً"
                    if (folders.isNotEmpty() && folders.none { it.id == decoded.folderId }) {
                        decoded.folderId = folders.first().id
                    }
                    list.add(decoded)
                    null
                }
                "folder" -> {
                    val kind = p.optString("accountKind", "customer")
                    val f = p.optJSONObject("folder") ?: return "بيانات المكان غير مكتملة"
                    val folders = StoreRepository.folderList(st, kind)
                    val id = f.optString("id")
                    if (folders.any { it.id == id }) return "هذا المكان موجود مسبقاً"
                    folders.add(Folder(id, f.optString("name")))
                    null
                }
                "accountTxn" -> {
                    val kind = p.optString("accountKind", "customer")
                    val accId = p.optLong("accountId")
                    val txnObj = p.optJSONObject("txn") ?: return "بيانات السند غير مكتملة"
                    val acc = StoreRepository.accountList(st, kind).find { it.id == accId }
                        ?: return "أعد استعادة الحساب (${p.optString("accountName")}) أولاً قبل استعادة السند"
                    val dummy = YafaceJsonCodec.decodeAccounts(
                        JSONArray().put(JSONObject().put("id", accId).put("transactions", JSONArray().put(txnObj))),
                        ""
                    ).firstOrNull()?.transactions?.firstOrNull() ?: return "تعذر قراءة بيانات السند"
                    acc.transactions.add(dummy)
                    if (kind == "customer") {
                        StoreRepository.recomputeSellerSalesBalance(acc)
                    } else {
                        acc.balance = round2(acc.balance + (dummy.debit - dummy.credit))
                        StoreRepository.recomputeLedger(acc)
                    }
                    null
                }
                "saudiInvoice" -> {
                    val o = p.optJSONObject("invoice") ?: return "بيانات الفاتورة غير مكتملة"
                    val invId = o.optString("id")
                    if (st.sellerSaudiInvoices.any { it.id == invId }) return "الفاتورة موجودة مسبقاً"
                    st.sellerSaudiInvoices.add(
                        0,
                        SellerSaudiPurchaseInvoice(
                            id = invId,
                            date = o.optString("date"),
                            groupId = o.optString("groupId"),
                            groupName = o.optString("groupName"),
                            groupStart = o.optString("groupStart"),
                            groupEnd = o.optString("groupEnd"),
                            sellerId = o.optLong("sellerId"),
                            sellerName = o.optString("sellerName"),
                            oldTotal = o.optDouble("oldTotal"),
                            oldRate = o.optDouble("oldRate"),
                            totalSar = o.optDouble("totalSar"),
                            suppliedSar = o.optDouble("suppliedSar"),
                            sellerBuyRate = o.optDouble("sellerBuyRate"),
                            suppliedBoxId = o.optLong("suppliedBoxId"),
                            suppliedBoxName = o.optString("suppliedBoxName"),
                            remainingSar = o.optDouble("remainingSar"),
                            exchangeBuyRate = o.optDouble("exchangeBuyRate"),
                            exchangeBoxId = o.optLong("exchangeBoxId"),
                            exchangeBoxName = o.optString("exchangeBoxName"),
                            totalNewCost = o.optDouble("totalNewCost"),
                            effectiveNewRate = o.optDouble("effectiveNewRate")
                        )
                    )
                    null
                }
                "cashbox" -> {
                    val o = p.optJSONObject("cashbox") ?: return "بيانات الصندوق غير مكتملة"
                    val id = o.optLong("id")
                    if (st.cashboxes.any { it.id == id }) return "هذا الصندوق موجود مسبقاً"
                    st.cashboxes.add(Cashbox(id, o.optString("name"), o.optDouble("opening", 0.0), o.optString("scope", "main")))
                    null
                }
                "dayGroup" -> {
                    val o = p.optJSONObject("dayGroup") ?: return "بيانات الأسبوع غير مكتملة"
                    val id = o.optString("id")
                    if (st.dayGroups.any { it.id == id }) return "هذا الأسبوع موجود مسبقاً"
                    val accIds = mutableListOf<String>()
                    o.optJSONArray("accountIds")?.let { arr ->
                        for (i in 0 until arr.length()) accIds.add(arr.optString(i))
                    }
                    st.dayGroups.add(DayGroup(id, o.optString("name"), o.optString("start"), o.optString("end"), accIds))
                    null
                }
                "day" -> {
                    val o = p.optJSONObject("day") ?: return "بيانات اليوم غير مكتملة"
                    val id = o.optLong("id")
                    val date = o.optString("date")
                    if (st.warehouses.any { it.id == id || (date.isNotBlank() && it.date == date) }) {
                        return "يوجد يوم مسجل بنفس التاريخ مسبقاً"
                    }
                    var groupId = o.optString("groupId")
                    if (st.dayGroups.none { it.id == groupId }) {
                        groupId = st.dayGroups.firstOrNull()?.id ?: groupId
                    }
                    st.warehouses.add(WarehouseDay(id, o.optString("name"), date, o.optString("location"), groupId))
                    null
                }
                "expenseAccount" -> {
                    val o = p.optJSONObject("expenseAccount") ?: return "بيانات حساب المصروف غير مكتملة"
                    val id = o.optLong("id")
                    if (st.expenseAccounts.any { it.id == id }) return "حساب المصروف موجود مسبقاً"
                    st.expenseAccounts.add(ExpenseAccount(id, o.optString("name"), o.optString("fixed")))
                    null
                }
                "item" -> {
                    val o = p.optJSONObject("item") ?: return "بيانات النوع غير مكتملة"
                    val itm = decodeItem(o)
                    if (st.items.any { it.id == itm.id }) return "هذا النوع موجود مسبقاً"
                    st.items.add(itm)
                    null
                }
                "itemGroup" -> {
                    val g = p.optJSONObject("group") ?: return "بيانات الشروة غير مكتملة"
                    val grpId = g.optLong("id")
                    if (st.itemGroups.none { it.id == grpId }) {
                        st.itemGroups.add(ItemGroup(grpId, g.optString("name"), g.optString("unit", "حبة")))
                    }
                    p.optJSONArray("items")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val itmObj = arr.optJSONObject(i) ?: continue
                            val itm = decodeItem(itmObj)
                            if (st.items.none { it.id == itm.id }) st.items.add(itm)
                        }
                    }
                    null
                }
                "purchase" -> {
                    val o = p.optJSONObject("purchase") ?: return "بيانات الشراء غير مكتملة"
                    val pid = o.optLong("id")
                    if (st.purchases.any { it.id == pid }) return "عملية الشراء موجودة مسبقاً"
                    val pur = PurchaseItem(
                        id = pid,
                        date = o.optString("date"),
                        ref = o.optString("ref"),
                        itemId = o.optLong("itemId"),
                        wh = o.optLong("wh"),
                        qty = o.optDouble("qty"),
                        cost = o.optDouble("cost"),
                        total = o.optDouble("total"),
                        supplierId = o.optLong("supplierId", -1L).takeIf { it > 0L },
                        boxId = o.optLong("boxId", -1L).takeIf { it > 0L },
                        invoiceTotal = o.optDouble("invoiceTotal"),
                        paidAmount = o.optDouble("paidAmount"),
                        dueAmount = o.optDouble("dueAmount"),
                        expiryDate = o.optString("expiryDate"),
                        remainingQty = o.optDouble("remainingQty", o.optDouble("qty"))
                    )
                    st.purchases.add(pur)
                    st.items.find { it.id == pur.itemId }?.let { itm ->
                        itm.stock[pur.wh] = round2((itm.stock[pur.wh] ?: 0.0) + pur.qty)
                    }
                    val sp = pur.supplierId?.let { sid -> st.suppliers.find { it.id == sid } }
                    if (sp != null && pur.total > 0.0) {
                        sp.balance = round2(sp.balance + pur.total)
                        sp.transactions.add(
                            AccountTxn(
                                id = "RST-${System.currentTimeMillis().toString().takeLast(6)}",
                                date = pur.date,
                                type = "استعادة شراء",
                                note = StoreRepository.formatPurchaseQtyCostLines(listOf(pur.qty to pur.cost)),
                                debit = pur.total,
                                credit = 0.0,
                                balance = sp.balance,
                                ref = pur.ref
                            )
                        )
                    } else if (p.optBoolean("hadCashAdjustment", false)) {
                        val boxId = pur.boxId ?: st.cashboxes.firstOrNull()?.id ?: 1L
                        val delta = p.optDouble("cashDelta", -pur.total)
                        st.cash.add(
                            CashTransaction(
                                date = pur.date,
                                type = "استعادة شراء",
                                ref = pur.ref,
                                amount = delta,
                                boxId = boxId,
                                currency = st.settings.currency
                            )
                        )
                    }
                    null
                }
                "expenseLine" -> {
                    val invO = p.optJSONObject("inv") ?: return "بيانات فاتورة الخرج غير مكتملة"
                    val lO = p.optJSONObject("line") ?: return "بيانات بند الخرج غير مكتمل"
                    val invId = invO.optString("id")
                    val line = ExpenseInvoiceLine(
                        accountId = lO.optLong("accountId"),
                        category = lO.optString("category"),
                        ownerId = lO.optLong("ownerId"),
                        ownerName = lO.optString("ownerName"),
                        note = lO.optString("note"),
                        amount = lO.optDouble("amount")
                    )
                    val inv = st.expenseInvoices.find { it.id == invId } ?: ExpenseInvoice(
                        id = invId,
                        ref = invO.optString("ref"),
                        date = invO.optString("date"),
                        dayId = invO.optLong("dayId"),
                        total = 0.0,
                        lines = mutableListOf()
                    ).also { st.expenseInvoices.add(it) }
                    inv.lines.add(line)
                    inv.total = round2(inv.lines.sumOf { it.amount })
                    st.expenseOwners.find { it.id == line.ownerId }?.let { owner ->
                        owner.balance = round2(owner.balance + line.amount)
                        owner.transactions.add(
                            AccountTxn(
                                id = "ERST-${System.currentTimeMillis().toString().takeLast(6)}",
                                date = inv.date,
                                type = "استعادة مصروف",
                                note = line.note.ifBlank { line.category },
                                debit = line.amount,
                                credit = 0.0,
                                balance = owner.balance,
                                ref = inv.ref
                            )
                        )
                    }
                    null
                }
                "saleLine" -> {
                    val sO = p.optJSONObject("sale") ?: return "بيانات فاتورة التوزيع غير مكتملة"
                    val lO = p.optJSONObject("line") ?: return "بيانات بند التوزيع غير مكتمل"
                    val saleId = sO.optString("id")
                    val lots = mutableListOf<LotAllocation>()
                    lO.optJSONArray("lotAllocations")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val a = arr.optJSONObject(i) ?: continue
                            lots.add(LotAllocation(a.optLong("purchaseId"), a.optDouble("qty")))
                        }
                    }
                    val line = SaleLine(
                        itemId = lO.optLong("itemId"),
                        name = lO.optString("name"),
                        qty = lO.optDouble("qty"),
                        price = lO.optDouble("price"),
                        cost = lO.optDouble("cost"),
                        total = lO.optDouble("total"),
                        lotAllocations = lots
                    )
                    val w = sO.optLong("warehouse")
                    val sale = st.sales.find { it.id == saleId } ?: SaleInvoice(
                        id = saleId,
                        date = sO.optString("date"),
                        key = sO.optString("key"),
                        customerId = sO.optLong("customerId"),
                        customer = sO.optString("customer"),
                        warehouse = w,
                        subtotal = 0.0,
                        discount = sO.optDouble("discount"),
                        total = 0.0,
                        paid = 0.0,
                        due = 0.0,
                        cost = 0.0,
                        profit = 0.0,
                        paidCurrency = sO.optString("paidCurrency"),
                        paidUnits = sO.optDouble("paidUnits"),
                        paidRate = sO.optDouble("paidRate"),
                        status = sO.optString("status"),
                        items = mutableListOf()
                    ).also { st.sales.add(it) }
                    sale.items.add(line)
                    st.items.find { it.id == line.itemId }?.let { itm ->
                        itm.stock[w] = round2((itm.stock[w] ?: 0.0) - line.qty)
                    }
                    val refund = p.optDouble("refund", 0.0)
                    if (refund > 0.0) {
                        val boxId = st.cashboxes.firstOrNull()?.id ?: 1L
                        st.cash.add(
                            CashTransaction(
                                date = sale.date,
                                type = "استعادة توزيع",
                                ref = sale.id,
                                amount = refund,
                                boxId = boxId,
                                currency = st.settings.currency,
                                invoiceId = sale.id
                            )
                        )
                        sale.paid = round2(sale.paid + refund)
                    }
                    sale.subtotal = round2(sale.items.sumOf { it.total })
                    sale.total = round2((sale.subtotal - sale.discount).coerceAtLeast(0.0))
                    sale.due = round2(sale.total - sale.paid)
                    sale.cost = round2(sale.items.sumOf { it.cost * it.qty })
                    sale.profit = round2(sale.total - sale.cost)
                    null
                }
                "dailyWeek" -> {
                    val o = p.optJSONObject("week") ?: return "بيانات الأسبوع غير مكتملة"
                    val id = o.optString("id")
                    if (st.dailySellerWeeks.any { it.id == id }) return "هذا الأسبوع موجود مسبقاً"
                    val accIds = mutableListOf<String>()
                    o.optJSONArray("accountIds")?.let { arr ->
                        for (i in 0 until arr.length()) accIds.add(arr.optString(i))
                    }
                    val entriesMap = mutableMapOf<String, MutableList<DailySellerEntry>>()
                    o.optJSONObject("entries")?.let { em ->
                        val keys = em.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val list = mutableListOf<DailySellerEntry>()
                            em.optJSONArray(k)?.let { arr ->
                                for (i in 0 until arr.length()) {
                                    arr.optJSONObject(i)?.let { list.add(decodeDailyEntry(it)) }
                                }
                            }
                            entriesMap[k] = list
                        }
                    }
                    st.dailySellerWeeks.add(
                        DailySellerWeek(id, o.optString("name"), o.optString("startDate"), o.optString("endDate"), accIds, entriesMap)
                    )
                    null
                }
                "dailyAccount" -> {
                    val ao = p.optJSONObject("account") ?: return "بيانات الحساب غير مكتملة"
                    val accId = ao.optString("id")
                    if (st.dailySellerAccounts.none { it.id == accId }) {
                        st.dailySellerAccounts.add(DailySellerAccount(accId, ao.optString("name")))
                    }
                    p.optJSONArray("links")?.let { links ->
                        for (i in 0 until links.length()) {
                            val lk = links.optJSONObject(i) ?: continue
                            val w = st.dailySellerWeeks.find { it.id == lk.optString("weekId") } ?: continue
                            if (accId !in w.accountIds) w.accountIds.add(accId)
                            val targetList = w.entries.getOrPut(accId) { mutableListOf() }
                            lk.optJSONArray("entries")?.let { arr ->
                                for (j in 0 until arr.length()) {
                                    val decoded = arr.optJSONObject(j)?.let { decodeDailyEntry(it) } ?: continue
                                    if (targetList.none { it.id == decoded.id }) targetList.add(decoded)
                                }
                            }
                        }
                    }
                    null
                }
                "dailyWeekAccount" -> {
                    val wId = p.optString("weekId")
                    val accId = p.optString("accountId")
                    val w = st.dailySellerWeeks.find { it.id == wId } ?: return "أعد استعادة الأسبوع أولاً"
                    if (accId !in w.accountIds) w.accountIds.add(accId)
                    val targetList = w.entries.getOrPut(accId) { mutableListOf() }
                    p.optJSONArray("entries")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val decoded = arr.optJSONObject(i)?.let { decodeDailyEntry(it) } ?: continue
                            if (targetList.none { it.id == decoded.id }) targetList.add(decoded)
                        }
                    }
                    null
                }
                "dailyEntry" -> {
                    val wId = p.optString("weekId")
                    val accId = p.optString("accountId")
                    val eObj = p.optJSONObject("entry") ?: return "بيانات السطر غير مكتملة"
                    val w = st.dailySellerWeeks.find { it.id == wId } ?: return "أعد استعادة الأسبوع أولاً"
                    if (accId !in w.accountIds) w.accountIds.add(accId)
                    val targetList = w.entries.getOrPut(accId) { mutableListOf() }
                    val decoded = decodeDailyEntry(eObj)
                    if (targetList.none { it.id == decoded.id }) targetList.add(decoded)
                    null
                }
                "dailyType" -> {
                    val o = p.optJSONObject("type") ?: return "بيانات النوع غير مكتملة"
                    val id = o.optString("id")
                    if (st.dailySellerTypes.any { it.id == id }) return "هذا النوع موجود مسبقاً"
                    st.dailySellerTypes.add(DailySellerType(id, o.optString("name")))
                    null
                }
                "currency" -> {
                    val o = p.optJSONObject("currency") ?: return "بيانات العملة غير مكتملة"
                    val name = o.optString("name")
                    if (st.currencies.any { it.name == name }) return "هذه العملة موجودة مسبقاً"
                    st.currencies.add(CurrencyItem(name, o.optDouble("rate", 1.0), o.optString("symbol")))
                    null
                }
                else -> "لا يمكن استعادة هذا النوع تلقائياً"
            }
        }.getOrElse { "تعذر استعادة العنصر: ${it.message}" }
    }
}
