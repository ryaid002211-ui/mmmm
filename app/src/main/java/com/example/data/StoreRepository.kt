package com.example.data

import android.content.Context
import com.example.security.SecurityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class RemitLineInput(
    val currency: String,
    val amount: Double,
    val rate: Double
)

data class FxPurchaseLine(
    val currency: String,
    val units: Double,
    val saleRate: Double,
    val baseValue: Double,
    val costValue: Double,
    val diff: Double
)

data class CurrencyLotInfo(
    val units: Double,
    val cost: Double,
    val rate: Double
)

object StoreRepository {
    private const val FILE_NAME = "yaface_store_v2.json"
    private const val LICENSE_PREFS_NAME = "yaface_license_prefs"
    private const val KEY_TRIAL_VOUCHER_COUNT = "trial_voucher_count"
    const val DEFAULT_TRIAL_VOUCHER_LIMIT = 250

    private var appContext: Context? = null

    private val _store = MutableStateFlow(createSeedStore())
    val store: StateFlow<YafaceStore> = _store.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    private val _toastSeq = MutableStateFlow(0L)
    val toastSeq: StateFlow<Long> = _toastSeq.asStateFlow()

    private val _showActivationPrompt = MutableStateFlow(false)
    val showActivationPrompt: StateFlow<Boolean> = _showActivationPrompt.asStateFlow()

    @Volatile
    private var lastLicenseBlockMsg: String? = null

    fun triggerActivationPrompt() {
        _showActivationPrompt.value = true
    }

    fun dismissActivationPrompt() {
        _showActivationPrompt.value = false
    }

    private fun readPrefsVoucherCount(): Int {
        val ctx = appContext ?: return 0
        return runCatching {
            ctx.getSharedPreferences(LICENSE_PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_TRIAL_VOUCHER_COUNT, 0)
                .coerceAtLeast(0)
        }.getOrDefault(0)
    }

    private fun writePrefsVoucherCount(value: Int) {
        val ctx = appContext ?: return
        val safe = value.coerceIn(0, 100_000_000)
        runCatching {
            val prefs = ctx.getSharedPreferences(LICENSE_PREFS_NAME, Context.MODE_PRIVATE)
            if (safe > prefs.getInt(KEY_TRIAL_VOUCHER_COUNT, 0)) {
                prefs.edit().putInt(KEY_TRIAL_VOUCHER_COUNT, safe).apply()
            }
        }
    }

    private fun countAllAccountTxns(s: YafaceStore): Int =
        s.customers.sumOf { it.transactions.size } +
            s.suppliers.sumOf { it.transactions.size } +
            s.expenseOwners.sumOf { it.transactions.size } +
            s.rentOwners.sumOf { it.transactions.size } +
            s.profitPartners.sumOf { it.transactions.size } +
            s.generalAccounts.sumOf { it.transactions.size }

    private fun countExistingVouchersFloor(s: YafaceStore): Int =
        countAllAccountTxns(s) + s.sales.size + s.operatingExpenses.size

    fun currentVoucherCount(s: YafaceStore = _store.value): Int =
        maxOf(s.settings.trialVoucherCount, readPrefsVoucherCount(), 0)

    fun trialVoucherLimit(settings: StoreSettings = _store.value.settings): Int {
        return when (settings.licenseStatus.trim().lowercase(Locale.US)) {
            "active" -> settings.licenseMaxCount.coerceAtLeast(0)
            else -> if (settings.licenseMaxCount > 0) settings.licenseMaxCount else DEFAULT_TRIAL_VOUCHER_LIMIT
        }
    }

    fun isActivelyLicensed(settings: StoreSettings = _store.value.settings): Boolean {
        val status = settings.licenseStatus.trim().lowercase(Locale.US)
        if (status != "active") return false
        val end = settings.licenseEndDate.trim()
        if (end.isNotBlank() && end < todayIso()) return false
        return true
    }

    fun syncRemoteVoucherFloor(remoteUsed: Int) {
        val current = currentVoucherCount()
        if (remoteUsed > current) {
            val safe = remoteUsed.coerceIn(0, 100_000_000)
            writePrefsVoucherCount(safe)
            updateInternal(bypassLicenseGuard = true) { st ->
                st.settings.trialVoucherCount = maxOf(st.settings.trialVoucherCount, safe)
            }
        }
    }

    private fun checkCanConsumeVouchers(settings: StoreSettings, currentUsed: Int, addCount: Int): String? {
        if (addCount <= 0) return null
        val status = settings.licenseStatus.trim().lowercase(Locale.US)
        val end = settings.licenseEndDate.trim()
        val expired = end.isNotBlank() && end < todayIso()

        return when {
            status == "blocked" ->
                "هذا الجهاز محظور من لوحة التحكم. يرجى التواصل مع المطور."
            status == "stopped" ->
                "هذا الحساب موقوف حالياً. يرجى تفعيل التطبيق للمتابعة."
            status == "active" && expired ->
                "انتهت صلاحية الاشتراك السنوي. يرجى التجديد للمتابعة."
            status == "active" && settings.licenseMaxCount <= 0 ->
                null
            status == "active" && currentUsed + addCount > settings.licenseMaxCount ->
                "تم الوصول للحد الأقصى للسندات (${settings.licenseMaxCount}). يرجى الترقية للمتابعة."
            status != "active" && expired ->
                "انتهت الفترة التجريبية. يرجى تفعيل التطبيق للمتابعة."
            status != "active" -> {
                val limit = if (settings.licenseMaxCount > 0) settings.licenseMaxCount else DEFAULT_TRIAL_VOUCHER_LIMIT
                when {
                    currentUsed >= limit ->
                        "انتهت الفترة التجريبية ($limit سند — تُحتسب المنسوخة والمنقولة والمحذوفة). يرجى تفعيل التطبيق للمتابعة."
                    currentUsed + addCount > limit ->
                        "المتبقي في الفترة التجريبية ${maxOf(0, limit - currentUsed)} سند من أصل $limit. يرجى تفعيل التطبيق لإتمام العملية."
                    else -> null
                }
            }
            else -> null
        }
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (file.exists()) {
            try {
                val raw = file.readText(Charsets.UTF_8)
                val payload = SecurityManager.decryptFromStorage(raw)
                val loaded = YafaceJsonCodec.decode(payload.content)
                val migratedPin = migratePlaintextPin(loaded)
                val cleanedCashCustomer = removeDefaultCashCustomer(loaded)
                val migratedCurrencies = migrateCashboxCurrencies(loaded)
                val migratedDefaultCurrencies = migrateDefaultCurrencies(loaded)
                val migratedExpenses = migrateExpenseAccounts(loaded)
                val migratedQatTypes = migrateDefaultQatTypes(loaded)
                val migratedDefaultQatItems = migrateDefaultQatItemNames(loaded)
                val removedMainAccounts = removeAutoSeededMainAccounts(loaded)
                val migratedFolders = migrateDefaultFolders(loaded)
                val migratedRoleFolders = migrateRoleSpecificFolders(loaded)
                val revertedSalesInversion = migrateRevertSellerSalesInversion(loaded)
                val migratedSellers = migrateSellerLedgers(loaded)
                val migratedSellerCash = migrateSellerCashReceiptsToPositive(loaded)
                val migratedDrive = migrateDriveNamingToRyh(loaded)
                val syncedDaily = syncDailySellerAccountsFromCustomers(loaded)
                val syncedProfits = syncAutoProfitAccountsAndTxns(loaded, forceCreateMissing = true)
                recomputeAllLedgers(loaded)
                val floorCount = maxOf(
                    loaded.settings.trialVoucherCount,
                    readPrefsVoucherCount(),
                    countExistingVouchersFloor(loaded)
                )
                val migratedCounter = floorCount != loaded.settings.trialVoucherCount
                loaded.settings.trialVoucherCount = floorCount
                writePrefsVoucherCount(floorCount)
                val cleaned = payload.wasLegacyPlaintext || migratedPin || cleanedCashCustomer || migratedCurrencies || migratedDefaultCurrencies || migratedExpenses || migratedQatTypes || migratedDefaultQatItems || removedMainAccounts || migratedFolders || migratedRoleFolders || revertedSalesInversion || migratedSellers || migratedSellerCash || migratedDrive || syncedDaily || syncedProfits || migratedCounter
                _store.value = loaded
                if (cleaned) saveToDisk(loaded)
            } catch (_: Exception) {
                val seed = createSeedStore()
                val kept = readPrefsVoucherCount()
                seed.settings.trialVoucherCount = kept
                _store.value = seed
            }
        } else {
            val seed = createSeedStore()
            val kept = readPrefsVoucherCount()
            seed.settings.trialVoucherCount = kept
            _store.value = seed
            saveToDisk(seed)
        }
    }

    private fun migrateDriveNamingToRyh(s: YafaceStore): Boolean {
        if (s.settings.gdriveRyhMigrationDone) return false
        var changed = false
        if (s.settings.gdriveFolderName.isBlank() || s.settings.gdriveFolderName == "RYD1") {
            s.settings.gdriveFolderName = "RYH"
            changed = true
        }
        if (s.settings.gdriveBackupPrefix.isBlank() || s.settings.gdriveBackupPrefix == "SmartAdmin") {
            s.settings.gdriveBackupPrefix = "RYH"
            changed = true
        }
        s.settings.gdriveRyhMigrationDone = true
        return changed || true
    }

    private fun removeDefaultCashCustomer(s: YafaceStore): Boolean {
        val before = s.customers.size
        s.customers.removeAll { c ->
            c.name.trim() == "عميل نقدي" && c.balance == 0.0 && c.transactions.isEmpty()
        }
        return s.customers.size != before
    }

    private fun migrateCashboxCurrencies(s: YafaceStore): Boolean {
        var changed = false
        if (s.settings.currency.isBlank() || s.settings.currency == "ريال يمني") {
            s.settings.currency = "يمني قديم"
            changed = true
        }
        if (s.settings.southCurrency.isBlank() || s.settings.southCurrency == "ريال سعودي") {
            s.settings.southCurrency = "يمني جديد"
            changed = true
        }
        if (s.settings.rentCurrency.isBlank()) {
            s.settings.rentCurrency = "يمني جديد"
            changed = true
        }
        if (s.settings.supplierCurrency.isBlank()) {
            s.settings.supplierCurrency = "يمني قديم"
            changed = true
        }
        if (s.settings.expenseOwnerCurrency.isBlank()) {
            s.settings.expenseOwnerCurrency = "يمني قديم"
            changed = true
        }
        if (s.settings.profitCurrency.isBlank()) {
            s.settings.profitCurrency = "يمني جديد"
            changed = true
        }
        if (s.settings.customerCurrency.isBlank()) {
            s.settings.customerCurrency = "يمني جديد"
            changed = true
        }
        if (!s.settings.defaultCustomerCurrencyNewMigrated) {
            if (s.settings.customerCurrency.isBlank() || s.settings.customerCurrency == "يمني قديم") {
                s.settings.customerCurrency = "يمني جديد"
            }
            s.settings.defaultCustomerCurrencyNewMigrated = true
            changed = true
        }
        if (!s.settings.readexDefaultMigrated) {
            if (s.settings.fontFamily.isBlank() || s.settings.fontFamily.equals("cairo", ignoreCase = true)) {
                s.settings.fontFamily = "readex"
            }
            s.settings.readexDefaultMigrated = true
            changed = true
        }
        s.currencies.forEach { c ->
            if (c.name == "ريال يمني") {
                c.name = "يمني قديم"
                changed = true
            }
            if (c.name == "يمني قديم" && c.symbol.isBlank()) {
                c.symbol = "ي.ق"
                changed = true
            }
            if (c.name == "يمني جديد" && c.symbol.isBlank()) {
                c.symbol = "ي.ج"
                changed = true
            }
        }
        val southIds = s.cashboxes.filter { it.scope == "south" }.map { it.id }.toSet()
        s.cashboxes.forEach { b ->
            if (b.id == 1L && b.scope == "main" && b.name == "الصندوق الرئيسي") {
                b.name = "صندوق الشمال (يمني قديم)"
                changed = true
            }
            if (b.id == 2L && b.scope == "south" && b.name == "صندوق الجنوب الرئيسي") {
                b.name = "صندوق الجنوب (يمني جديد)"
                changed = true
            }
        }
        s.cash.forEach { t ->
            if (t.currency == "ريال يمني") {
                t.currency = "يمني قديم"
                changed = true
            } else if (t.boxId in southIds && t.currency == "ريال سعودي" && t.units == null) {
                t.currency = "يمني جديد"
                changed = true
            }
        }
        return changed
    }

    private fun migrateExpenseAccounts(s: YafaceStore): Boolean {
        var changed = false
        val seenIds = mutableSetOf<Long>()
        s.expenseAccounts.forEachIndexed { idx, acc ->
            if (acc.fixed.trim().equals("null", ignoreCase = true)) {
                acc.fixed = ""
                changed = true
            }
            if (acc.id == 0L || !seenIds.add(acc.id)) {
                var newId = System.currentTimeMillis() + idx + 1L
                while (!seenIds.add(newId)) newId++
                acc.id = newId
                changed = true
            }
        }
        defaultExpenseAccounts().forEach { def ->
            val exists = s.expenseAccounts.any {
                it.fixed.isBlank() && it.name.trim() == def.name.trim()
            }
            if (!exists) {
                var newId = def.id
                if (newId == 0L || !seenIds.add(newId)) {
                    newId = (s.expenseAccounts.maxOfOrNull { it.id } ?: 0L) + 1L
                    while (!seenIds.add(newId)) newId++
                }
                s.expenseAccounts.add(ExpenseAccount(id = newId, name = def.name, fixed = ""))
                changed = true
            }
        }
        return changed
    }

    private fun migrateDefaultQatTypes(s: YafaceStore): Boolean {
        var changed = false
        val seenTypeIds = s.dailySellerTypes.map { it.id }.toMutableSet()
        defaultDailySellerTypes().forEach { def ->
            val exists = s.dailySellerTypes.any { it.name.trim() == def.name.trim() }
            if (!exists) {
                var newId = def.id
                var suffix = 1
                while (!seenTypeIds.add(newId)) {
                    newId = "${def.id}-$suffix"
                    suffix++
                }
                s.dailySellerTypes.add(DailySellerType(id = newId, name = def.name))
                changed = true
            }
        }
        if (!s.settings.defaultQatTypesSeeded) {
            val seenGroupIds = s.itemGroups.map { it.id }.toMutableSet()
            val defaultUnit = s.measureUnits.firstOrNull()?.takeIf { it.isNotBlank() } ?: "حبة"
            defaultQatItemGroups().forEach { def ->
                val exists = s.itemGroups.any { it.name.trim() == def.name.trim() }
                if (!exists) {
                    var newId = def.id
                    if (newId == 0L || !seenGroupIds.add(newId)) {
                        newId = (s.itemGroups.maxOfOrNull { it.id } ?: 0L) + 1L
                        while (!seenGroupIds.add(newId)) newId++
                    }
                    s.itemGroups.add(ItemGroup(id = newId, name = def.name, unit = defaultUnit))
                    changed = true
                }
            }
            s.settings.defaultQatTypesSeeded = true
            changed = true
        }
        return changed
    }

    internal fun migrateDefaultQatItemNames(s: YafaceStore): Boolean {
        if (s.settings.defaultQatItemNamesSeeded) return false
        val firstWh = s.warehouses.firstOrNull()?.id ?: 1L
        var nextId = (s.items.maxOfOrNull { it.id } ?: 0L) + 1L
        if (nextId < 1001L) nextId = 1001L
        s.itemGroups.forEach { g ->
            val groupName = g.name.trim()
            if (groupName.isEmpty()) return@forEach
            val unit = g.unit.trim().ifBlank {
                s.measureUnits.firstOrNull()?.takeIf { it.isNotBlank() } ?: "حبة"
            }
            listOf(1, 2).forEach { num ->
                val itemName = "$groupName رقم $num"
                val exists = s.items.any {
                    it.category.trim() == groupName && it.name.trim() == itemName
                }
                if (!exists) {
                    s.items.add(
                        StoreItem(
                            id = nextId++,
                            name = itemName,
                            barcode = "",
                            category = g.name,
                            unit = unit,
                            cost = 0.0,
                            margin = 0.0,
                            price = 0.0,
                            min = 5.0,
                            stock = mutableMapOf(firstWh to 0.0),
                            expenseUnitsPerPiece = 1.0
                        )
                    )
                }
            }
        }
        s.settings.defaultQatItemNamesSeeded = true
        return true
    }

    fun normalizeQatTypeName(name: String): String = name
        .trim()
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')

    fun isQatTypeVisible(settings: StoreSettings, name: String): Boolean {
        val norm = normalizeQatTypeName(name)
        if (norm.isEmpty()) return true
        return settings.hiddenQatTypes.none { normalizeQatTypeName(it) == norm }
    }

    fun visibleItemGroups(s: YafaceStore): List<ItemGroup> =
        s.itemGroups.filter { isQatTypeVisible(s.settings, it.name) }

    fun visibleItems(s: YafaceStore): List<StoreItem> =
        s.items.filter { isQatTypeVisible(s.settings, it.category) }

    fun visibleDailySellerTypes(s: YafaceStore): List<DailySellerType> =
        s.dailySellerTypes.filter { isQatTypeVisible(s.settings, it.name) }

    fun allQatTypeNamesForSettings(s: YafaceStore): List<String> {
        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        fun addIfNew(raw: String) {
            val clean = raw.trim()
            val norm = normalizeQatTypeName(clean)
            if (clean.isNotEmpty() && seen.add(norm)) result.add(clean)
        }
        defaultQatItemGroups().forEach { addIfNew(it.name) }
        s.itemGroups.forEach { addIfNew(it.name) }
        s.dailySellerTypes.forEach { addIfNew(it.name) }
        return result
    }

    fun setQatTypeVisible(name: String, visible: Boolean) {
        val clean = name.trim()
        val norm = normalizeQatTypeName(clean)
        if (norm.isEmpty()) return
        update { st ->
            st.settings.hiddenQatTypes.removeAll { normalizeQatTypeName(it) == norm }
            if (!visible) {
                st.settings.hiddenQatTypes.add(clean)
            }
        }
    }

    fun setAllQatTypesVisible(visible: Boolean) {
        update { st ->
            st.settings.hiddenQatTypes.clear()
            if (!visible) {
                st.settings.hiddenQatTypes.addAll(allQatTypeNamesForSettings(st))
            }
        }
    }

    internal fun renameItemGroupInStore(
        st: YafaceStore,
        groupId: Long,
        newName: String,
        newUnit: String
    ): Boolean {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return false
        val target = st.itemGroups.find { it.id == groupId } ?: return false
        val duplicate = st.itemGroups.any {
            it.id != groupId && it.name.trim().equals(cleanName, ignoreCase = true)
        }
        if (duplicate) return false
        val oldName = target.name
        target.name = cleanName
        target.unit = newUnit
        if (oldName != cleanName) {
            st.items.forEach { item ->
                if (item.category == oldName) {
                    item.category = cleanName
                }
            }
        }
        return true
    }

    internal fun deleteItemGroupFromStore(st: YafaceStore, groupId: Long): Boolean {
        val target = st.itemGroups.find { it.id == groupId } ?: return false
        val oldName = target.name
        val children = st.items.filter { it.category == oldName }
        TrashManager.recordItemGroup(st, target, children)
        st.itemGroups.removeAll { it.id == groupId }
        st.items.removeAll { it.category == oldName }
        return true
    }

    private fun removeAutoSeededMainAccounts(s: YafaceStore): Boolean {
        var changed = false
        val mainName = "الحساب الرئيسي"
        val specs = listOf(
            Triple("customer", 1001L, "البياعين"),
            Triple("supplier", 2001L, "الموردين"),
            Triple("expenseOwner", 3001L, "العمال والمواد"),
            Triple("rentOwner", 4001L, "اجارات خرج")
        )
        for ((kind, seededId, defaultFolderName) in specs) {
            val list = accountList(s, kind)
            val removed = list.removeAll { acc ->
                acc.id == seededId &&
                    acc.name.trim() == mainName &&
                    acc.balance == 0.0 &&
                    acc.transactions.isEmpty() &&
                    acc.dayInvoices.isEmpty() &&
                    acc.transfers.isEmpty()
            }
            if (removed) {
                val defaultFolderId = "$kind-general"
                if (list.none { it.folderId == defaultFolderId }) {
                    folderList(s, kind).removeAll { it.id == defaultFolderId && it.name == defaultFolderName }
                }
                changed = true
            }
        }
        return changed
    }

    private fun migrateDefaultFolders(s: YafaceStore): Boolean {
        if (s.settings.defaultFoldersSeeded) return false
        val prefixes = listOf(
            "customer" to s.customerFolders,
            "supplier" to s.supplierFolders,
            "expenseOwner" to s.expenseOwnerFolders,
            "rentOwner" to s.rentOwnerFolders,
            "profitPartner" to s.profitPartnerFolders,
            "gen" to s.generalAccountFolders
        )
        for ((prefix, folders) in prefixes) {
            val defaultNames = defaultRegionFolderNamesForKind(prefix)
            val existingIds = folders.map { it.id }.toMutableSet()
            defaultNames.forEachIndexed { idx, name ->
                val normTarget = normalizeQatTypeName(name)
                val exists = folders.any {
                    if (isMainFolderName(name)) isMainFolderName(it.name)
                    else normalizeQatTypeName(it.name) == normTarget
                }
                if (!exists) {
                    var newId = if (isMainFolderName(name)) "$prefix-main" else "$prefix-reg-${idx + 1}"
                    var suffix = 1
                    while (!existingIds.add(newId)) {
                        newId = "$prefix-reg-${idx + 1}-$suffix"
                        suffix++
                    }
                    folders.add(Folder(id = newId, name = name))
                }
            }
            val nonMain = folders.filterNot { isMainFolderName(it.name) }
            val main = folders.filter { isMainFolderName(it.name) }
            folders.clear()
            folders.addAll(nonMain)
            folders.addAll(main)
        }
        s.settings.defaultFoldersSeeded = true
        return true
    }

    private fun migrateRoleSpecificFolders(s: YafaceStore): Boolean {
        if (s.settings.roleSpecificFoldersMigrated) return false
        val legacyDefaultNorms = (defaultRegionFolderNames() + listOf(
            "العملاء", "الموردون", "العمال والمواد", "اجارات الخرج", "إجارات الخرج", "الرئيسي", "الرئسي"
        )).map { normalizeQatTypeName(it) }.toSet()

        val targets = listOf(
            Triple("customer", s.customerFolders, s.customers),
            Triple("supplier", s.supplierFolders, s.suppliers),
            Triple("expenseOwner", s.expenseOwnerFolders, s.expenseOwners),
            Triple("rentOwner", s.rentOwnerFolders, s.rentOwners)
        )
        for ((prefix, folders, accounts) in targets) {
            val desiredNames = defaultRegionFolderNamesForKind(prefix)
            val desiredNorms = desiredNames.map { normalizeQatTypeName(it) }.toSet()
            val usedFolderIds = accounts.map { it.folderId }.toSet()

            // Remove only empty legacy default folders that aren't in the new list for this role.
            folders.removeAll { f ->
                val norm = normalizeQatTypeName(f.name)
                f.id !in usedFolderIds && norm !in desiredNorms && norm in legacyDefaultNorms
            }

            // Ensure all desired locations exist (preserving existing IDs when already present).
            val existingIds = folders.map { it.id }.toMutableSet()
            val orderedDesired = mutableListOf<Folder>()
            val matchedIds = mutableSetOf<String>()
            desiredNames.forEachIndexed { idx, name ->
                val normTarget = normalizeQatTypeName(name)
                val existing = folders.firstOrNull { normalizeQatTypeName(it.name) == normTarget }
                if (existing != null) {
                    orderedDesired.add(existing)
                    matchedIds.add(existing.id)
                } else {
                    var newId = "$prefix-reg-${idx + 1}"
                    var suffix = 1
                    while (!existingIds.add(newId)) {
                        newId = "$prefix-reg-${idx + 1}-$suffix"
                        suffix++
                    }
                    val created = Folder(id = newId, name = name)
                    orderedDesired.add(created)
                    matchedIds.add(created.id)
                }
            }
            val extras = folders.filter { it.id !in matchedIds }
            folders.clear()
            folders.addAll(orderedDesired)
            folders.addAll(extras)
        }
        s.settings.roleSpecificFoldersMigrated = true
        return true
    }

    internal fun migrateDefaultCurrencies(s: YafaceStore): Boolean {
        if (s.settings.defaultCurrenciesSeeded) return false
        defaultCurrencies().forEach { def ->
            val exists = s.currencies.any {
                it.name.trim() == def.name || (def.symbol.isNotBlank() && it.symbol.trim() == def.symbol)
            }
            if (!exists) {
                s.currencies.add(def)
            }
        }
        s.settings.defaultCurrenciesSeeded = true
        return true
    }

    internal fun renameCurrencyInStore(
        st: YafaceStore,
        oldName: String,
        newName: String,
        newSymbol: String,
        newRate: Double
    ): Boolean {
        val cleanNew = newName.trim()
        val cleanSym = newSymbol.trim()
        if (cleanNew.isEmpty() || newRate <= 0.0) return false
        if (cleanNew != oldName && st.currencies.any { it.name.trim() == cleanNew }) return false
        val target = st.currencies.find { it.name == oldName } ?: return false
        target.name = cleanNew
        target.symbol = cleanSym
        target.rate = newRate
        if (oldName != cleanNew) {
            val s = st.settings
            if (s.currency == oldName) s.currency = cleanNew
            if (s.southCurrency == oldName) s.southCurrency = cleanNew
            if (s.rentCurrency == oldName) s.rentCurrency = cleanNew
            if (s.supplierCurrency == oldName) s.supplierCurrency = cleanNew
            if (s.expenseOwnerCurrency == oldName) s.expenseOwnerCurrency = cleanNew
            if (s.profitCurrency == oldName) s.profitCurrency = cleanNew
            if (s.customerCurrency == oldName) s.customerCurrency = cleanNew
            if (s.purchaseCurrency == oldName) s.purchaseCurrency = cleanNew
            st.cash.forEach { if (it.currency == oldName) it.currency = cleanNew }
            st.sales.forEach { if (it.paidCurrency == oldName) it.paidCurrency = cleanNew }
            st.exchangeOps.forEach {
                if (it.fromCurrency == oldName) it.fromCurrency = cleanNew
                if (it.toCurrency == oldName) it.toCurrency = cleanNew
            }
        }
        return true
    }

    internal fun deleteCurrencyFromStore(st: YafaceStore, targetName: String): Boolean {
        if (st.currencies.size <= 1) return false
        val targetObj = st.currencies.find { it.name == targetName } ?: return false
        val removed = st.currencies.removeAll { it.name == targetName }
        if (!removed) return false
        TrashManager.recordCurrency(st, targetObj)
        val fallback = st.currencies.firstOrNull()?.name.orEmpty()
        val s = st.settings
        if (s.currency == targetName) s.currency = fallback
        if (s.southCurrency == targetName) s.southCurrency = fallback
        if (s.rentCurrency == targetName) s.rentCurrency = fallback
        if (s.supplierCurrency == targetName) s.supplierCurrency = fallback
        if (s.expenseOwnerCurrency == targetName) s.expenseOwnerCurrency = fallback
        if (s.profitCurrency == targetName) s.profitCurrency = fallback
        if (s.customerCurrency == targetName) s.customerCurrency = fallback
        if (s.purchaseCurrency == targetName) s.purchaseCurrency = ""
        return true
    }

    fun showToast(message: String) {
        _toastSeq.value = _toastSeq.value + 1L
        _toast.value = message
    }

    fun clearToast() {
        _toast.value = null
    }

    fun update(action: (YafaceStore) -> Unit) {
        updateInternal(explicitVoucherDelta = 0, bypassLicenseGuard = false, action = action)
    }

    internal fun updateInternal(
        explicitVoucherDelta: Int = 0,
        bypassLicenseGuard: Boolean = false,
        action: (YafaceStore) -> Unit
    ): Boolean {
        val before = _store.value
        val decoded = YafaceJsonCodec.decode(YafaceJsonCodec.encode(before))
        action(decoded)

        val voucherDelta = if (bypassLicenseGuard) {
            0
        } else {
            val deltaAcc = maxOf(0, countAllAccountTxns(decoded) - countAllAccountTxns(before))
            val deltaSales = maxOf(0, decoded.sales.size - before.sales.size)
            val deltaPurchases = maxOf(0, decoded.purchases.size - before.purchases.size)
            val deltaExpInv = maxOf(0, decoded.expenseInvoices.size - before.expenseInvoices.size)
            val deltaOpExp = maxOf(0, decoded.operatingExpenses.size - before.operatingExpenses.size)
            val deltaCash = maxOf(0, decoded.cash.size - before.cash.size)
            val naturalDelta = when {
                deltaAcc > 0 -> deltaAcc
                deltaSales > 0 || deltaPurchases > 0 || deltaExpInv > 0 || deltaOpExp > 0 ->
                    maxOf(deltaSales, deltaPurchases, deltaExpInv, deltaOpExp)
                deltaCash > 0 -> 1
                else -> 0
            }
            maxOf(explicitVoucherDelta, naturalDelta)
        }

        val currentUsed = maxOf(before.settings.trialVoucherCount, readPrefsVoucherCount())
        if (!bypassLicenseGuard && voucherDelta > 0) {
            val blockMsg = checkCanConsumeVouchers(before.settings, currentUsed, voucherDelta)
            if (blockMsg != null) {
                lastLicenseBlockMsg = blockMsg
                showToast(blockMsg)
                _showActivationPrompt.value = true
                return false
            }
        }
        lastLicenseBlockMsg = null

        val newUsed = if (voucherDelta > 0) {
            (currentUsed + voucherDelta).coerceIn(0, 100_000_000)
        } else {
            maxOf(currentUsed, decoded.settings.trialVoucherCount)
        }
        decoded.settings.trialVoucherCount = newUsed
        writePrefsVoucherCount(newUsed)

        val beforeCustomersById = before.customers.associateBy { it.id }
        val addedOrRenamedCustomerIds = decoded.customers
            .filter { c ->
                val prev = beforeCustomersById[c.id]
                prev == null || prev.name.trim() != c.name.trim()
            }
            .map { it.id }
            .toSet()

        applyDayExpenseShares(decoded)
        syncAllSavedSellerTransfers(decoded)
        if (addedOrRenamedCustomerIds.isNotEmpty()) {
            syncDailySellerAccountsFromCustomers(decoded, addedOrRenamedCustomerIds)
        }
        syncAutoProfitAccountsAndTxns(
            decoded,
            forceCreateMissing = false,
            customerIdsForCreate = addedOrRenamedCustomerIds
        )
        recomputeAllLedgers(decoded)
        _store.value = decoded
        saveToDisk(decoded)
        return true
    }

    fun exportJson(): String = YafaceJsonCodec.encode(_store.value)

    fun importJson(raw: String): Result<Unit> = runCatching {
        val prevUsed = currentVoucherCount()
        val decoded = YafaceJsonCodec.decode(raw)
        migratePlaintextPin(decoded)
        removeDefaultCashCustomer(decoded)
        migrateCashboxCurrencies(decoded)
        migrateDefaultCurrencies(decoded)
        migrateExpenseAccounts(decoded)
        migrateDefaultQatTypes(decoded)
        migrateDefaultQatItemNames(decoded)
        removeAutoSeededMainAccounts(decoded)
        migrateDefaultFolders(decoded)
        migrateRoleSpecificFolders(decoded)
        applyDayExpenseShares(decoded)
        migrateRevertSellerSalesInversion(decoded)
        migrateSellerLedgers(decoded)
        migrateSellerCashReceiptsToPositive(decoded)
        syncDailySellerAccountsFromCustomers(decoded)
        syncAutoProfitAccountsAndTxns(decoded, forceCreateMissing = true)
        recomputeAllLedgers(decoded)
        val mergedCount = maxOf(prevUsed, decoded.settings.trialVoucherCount, countExistingVouchersFloor(decoded))
        decoded.settings.trialVoucherCount = mergedCount
        writePrefsVoucherCount(mergedCount)
        _store.value = decoded
        saveToDisk(decoded)
    }

    fun resetAll() {
        val keptCount = currentVoucherCount()
        val prevSettings = _store.value.settings
        val seed = createSeedStore()
        seed.settings.trialVoucherCount = keptCount
        seed.settings.deviceId = prevSettings.deviceId
        seed.settings.activated = prevSettings.activated
        seed.settings.activationCode = prevSettings.activationCode
        seed.settings.licenseStatus = prevSettings.licenseStatus
        seed.settings.licenseStartDate = prevSettings.licenseStartDate
        seed.settings.licenseEndDate = prevSettings.licenseEndDate
        seed.settings.licenseMaxCount = prevSettings.licenseMaxCount
        seed.settings.licenseLastCheckedAt = prevSettings.licenseLastCheckedAt
        seed.settings.licenseOwnerName = prevSettings.licenseOwnerName
        writePrefsVoucherCount(keptCount)
        _store.value = seed
        saveToDisk(seed)
    }

    private fun migratePlaintextPin(s: YafaceStore): Boolean {
        val rawPin = s.settings.appPin
        if (rawPin.isBlank() || SecurityManager.isHashedPin(rawPin)) return false
        s.settings.appPin = SecurityManager.hashPin(rawPin)
        return true
    }

    private fun saveToDisk(s: YafaceStore) {
        val ctx = appContext ?: return
        try {
            val encoded = YafaceJsonCodec.encode(s)
            val encrypted = SecurityManager.encryptForStorage(encoded)
            val target = File(ctx.filesDir, FILE_NAME)
            val tmp = File(ctx.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(encrypted, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(encrypted, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    // ===== Formatting & Scope Currency Helpers =====
    fun fmt(value: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US)
        nf.maximumFractionDigits = 2
        return nf.format(value)
    }

    fun fmt3(value: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US)
        nf.maximumFractionDigits = 3
        return nf.format(round3(value))
    }

    /** Formats each purchase lot as "qty × cost" on its own line. */
    fun formatPurchaseQtyCostLines(lines: List<Pair<Double, Double>>): String =
        lines.joinToString("\n") { (qty, cost) ->
            "${fmt(qty)} × ${fmt(cost)}"
        }

    fun formatPurchaseDetailLines(lines: List<PurchaseItem>): String =
        formatPurchaseQtyCostLines(lines.map { it.qty to it.cost })

    /** Formats rent account transaction details on 3 lines: route name, from date, to date. */
    fun formatRentTxnDetail(field: String, startIso: String, endIso: String): String {
        val label = if (field == "rada") "رداع القهوه" else "القهوه مكان البياع"
        val fromStr = if (startIso.isNotBlank()) "من ${dmySlash(startIso)}" else "من —"
        val toStr = if (endIso.isNotBlank()) "إلى ${dmySlash(endIso)}" else "إلى —"
        return "$label\n$fromStr\n$toStr"
    }

    /**
     * Resolves the display/print note for an account transaction.
     * - For supplier purchase invoices with legacy auto-generated/blank notes,
     *   derives separate "qty × cost" lines from matching purchases.
     * - For rent owner transactions with legacy auto-generated/blank notes,
     *   formats 3 lines: route name, from date, to date.
     */
    fun resolveAccountTxnNote(
        store: YafaceStore,
        kind: String,
        accountId: Long,
        txn: AccountTxn
    ): String {
        val isLegacyAutoNote = txn.note.isBlank() ||
            txn.note.startsWith("مرجع ") ||
            txn.note == "تغيير حساب المورد" ||
            txn.note == "استعادة من سلة المحذوفات"
        if (kind == "supplier" &&
            isLegacyAutoNote &&
            (txn.type == "فاتورة شراء" || txn.type == "استعادة شراء")
        ) {
            val refKey = txn.ref.ifBlank { txn.id }
            if (refKey.isNotBlank()) {
                val matched = store.purchases.filter {
                    it.supplierId == accountId && it.ref == refKey
                }
                if (matched.isNotEmpty()) return formatPurchaseDetailLines(matched)
            }
        }
        if (kind == "rentOwner" && (txn.field == "rada" || txn.field == "ship" || txn.groupId.isNotBlank())) {
            val isLegacyRentNote = txn.note.isBlank() ||
                txn.note.contains(" — ") ||
                txn.note.contains("عند ")
            if (isLegacyRentNote) {
                val grp = store.dayGroups.find { it.id == txn.groupId }
                if (grp != null) {
                    val inferredField = when {
                        txn.field == "rada" -> "rada"
                        txn.field == "ship" -> "ship"
                        txn.type.contains("رداع") -> "rada"
                        else -> "ship"
                    }
                    return formatRentTxnDetail(inferredField, grp.start, grp.end)
                }
            }
        }
        return txn.note.ifBlank { txn.ref.ifBlank { "—" } }
    }

    fun scopeBase(s: YafaceStore, scope: String): String {
        return if (scope == "south") {
            "يمني جديد"
        } else {
            "يمني قديم"
        }
    }

    fun effectiveCurrency(s: YafaceStore, configured: String): String =
        configured.trim().ifBlank { s.settings.currency.ifBlank { "يمني قديم" } }

    const val CURRENCY_FILTER_EXCHANGE = "__FX_ALL__"

    data class LedgerCurrencyOption(
        val value: String,
        val label: String
    )

    fun accountExchangeBaseCurrency(kind: String): String = when (kind) {
        "customer", "rentOwner", "profitPartner" -> "يمني جديد"
        "supplier", "expenseOwner", "expense" -> "يمني قديم"
        else -> "يمني قديم"
    }

    fun accountKindCurrency(s: YafaceStore, kind: String): String = when (kind) {
        "rentOwner" -> s.settings.rentCurrency.trim().ifBlank { "يمني جديد" }
        "supplier" -> s.settings.supplierCurrency.trim().ifBlank { "يمني قديم" }
        "expenseOwner", "expense" -> s.settings.expenseOwnerCurrency.trim().ifBlank { "يمني قديم" }
        "profitPartner" -> s.settings.profitCurrency.trim().ifBlank { "يمني جديد" }
        "customer" -> s.settings.customerCurrency.trim().ifBlank { "يمني جديد" }
        "generalAccount" -> effectiveCurrency(s, s.settings.currency)
        else -> effectiveCurrency(s, s.settings.currency)
    }

    fun formatCurrencyDisplayWithSymbol(name: String, currencies: List<CurrencyItem>): String {
        val clean = name.trim()
        val sym = currencies.find { canonicalCurrencyKey(it.name) == canonicalCurrencyKey(clean) }
            ?.symbol?.trim().orEmpty()
            .ifBlank {
                when (canonicalCurrencyKey(clean)) {
                    "yer_new" -> "ي.ج"
                    "yer_old" -> "ي.ق"
                    "sar" -> "س"
                    "omr" -> "ع"
                    else -> ""
                }
            }
        return if (sym.isNotBlank() && sym != clean) "$clean ($sym)" else clean
    }

    fun buildLedgerCurrencyOptions(
        currencies: List<CurrencyItem>,
        exchangeBaseLabel: String = ""
    ): List<LedgerCurrencyOption> {
        val fxLabel = if (exchangeBaseLabel.isNotBlank()) "صرف العملات ($exchangeBaseLabel)" else "صرف العملات"
        val opts = mutableListOf(
            LedgerCurrencyOption(CURRENCY_FILTER_EXCHANGE, fxLabel),
            LedgerCurrencyOption("يمني جديد", "يمني جديد (ي.ج)"),
            LedgerCurrencyOption("يمني قديم", "يمني قديم (ي.ق)"),
            LedgerCurrencyOption("سعودي", "سعودي (س)"),
            LedgerCurrencyOption("عماني", "عماني (ع)")
        )
        val builtInKeys = setOf("yer_new", "yer_old", "sar", "omr")
        currencies.forEach { c ->
            val key = canonicalCurrencyKey(c.name)
            if (key !in builtInKeys && opts.none { canonicalCurrencyKey(it.value) == key }) {
                opts.add(LedgerCurrencyOption(c.name, formatCurrencyDisplayWithSymbol(c.name, currencies)))
            }
        }
        return opts
    }

    fun matchesAccountCurrencyFilter(
        txn: AccountTxn,
        selectedFilter: String,
        accountBaseCurrency: String,
        currencies: List<CurrencyItem>
    ): Boolean {
        if (selectedFilter == CURRENCY_FILTER_EXCHANGE) return true
        val effCur = txn.currency.ifBlank { accountBaseCurrency }
        if (!matchesCashCurrency(effCur, selectedFilter, currencies)) return false
        val key = canonicalCurrencyKey(selectedFilter)
        return if (key == "yer_new" || key == "yer_old") {
            txn.units == null
        } else {
            true
        }
    }

    fun accountTxnDisplayDebit(txn: AccountTxn, selectedFilter: String): Double {
        if (selectedFilter == CURRENCY_FILTER_EXCHANGE) return txn.debit
        val u = txn.units ?: return txn.debit
        return if (txn.debit >= txn.credit) kotlin.math.abs(u) else 0.0
    }

    fun accountTxnDisplayCredit(txn: AccountTxn, selectedFilter: String): Double {
        if (selectedFilter == CURRENCY_FILTER_EXCHANGE) return txn.credit
        val u = txn.units ?: return txn.credit
        return if (txn.credit > txn.debit) kotlin.math.abs(u) else 0.0
    }

    fun formatAccountTxnDualNote(
        txn: AccountTxn,
        resolvedNote: String,
        currencies: List<CurrencyItem>
    ): String {
        val u = txn.units
        val r = txn.rate
        if (u != null && r != null && r > 0.0 && txn.currency.isNotBlank()) {
            val clean = resolvedNote.trim()
            if (clean.contains("مبلغ ") && clean.contains("×")) return clean
            val fxLine = "مبلغ ${fmtPlainNum(kotlin.math.abs(u))} ${txn.currency} × ${fmtPlainNum(r)}"
            return if (clean.isNotBlank() && clean != "—") "$clean\n$fxLine" else fxLine
        }
        return resolvedNote
    }

    fun purchaseCurrency(s: YafaceStore): String =
        effectiveCurrency(s, s.settings.purchaseCurrency)

    fun purchaseMoney(s: YafaceStore, value: Double): String =
        fmtAmount(value, purchaseCurrency(s))

    fun boxBase(s: YafaceStore, boxId: Long): String {
        val box = s.cashboxes.find { it.id == boxId }
        return scopeBase(s, box?.scope ?: "main")
    }

    fun currencyLabel(name: String, currencies: List<CurrencyItem> = _store.value.currencies): String {
        val clean = name.trim()
        if (clean.isEmpty()) return clean
        val sym = currencies.find { it.name == clean }?.symbol?.trim().orEmpty()
        if (sym.isNotEmpty()) return sym
        return when (clean) {
            "يمني قديم" -> "ي.ق"
            "يمني جديد" -> "ي.ج"
            "سعودي" -> "س"
            "عماني" -> "ع"
            "دولار" -> "د"
            else -> clean
        }
    }

    /**
     * Never append "ريال يمني" after amounts — prefer configured currency abbreviation (symbol) when set.
     */
    fun currencySuffix(name: String): String {
        val clean = name.trim()
        if (clean.isEmpty() || clean == "ريال يمني") return ""
        val label = currencyLabel(clean)
        return if (label.isNotEmpty()) " $label" else ""
    }

    fun fmtAmount(value: Double, currency: String = ""): String =
        fmt(value) + currencySuffix(currency)

    fun fmtAmount3(value: Double, currency: String = ""): String =
        fmt3(value) + currencySuffix(currency)

    fun money(s: YafaceStore, value: Double, scope: String = "main"): String {
        return fmtAmount(value, scopeBase(s, scope))
    }

    fun fmtPlainNum(value: Double): String {
        val r = round2(value)
        return if (kotlin.math.abs(r - r.toLong().toDouble()) < 1e-6) {
            r.toLong().toString()
        } else {
            val s = String.format(java.util.Locale.US, "%.2f", r)
            s.trimEnd('0').trimEnd('.')
        }
    }

    fun canonicalCurrencyKey(nameOrSymbol: String): String {
        val t = nameOrSymbol.trim()
        return when {
            t == "يمني جديد" || t == "ي.ج" -> "yer_new"
            t == "يمني قديم" || t == "ي.ق" -> "yer_old"
            t == "سعودي" || t == "ريال سعودي" || t == "س" || t == "ر.س" -> "sar"
            t == "عماني" || t == "ريال عماني" || t == "ع" || t == "ر.ع" -> "omr"
            else -> t.lowercase(java.util.Locale.ROOT)
        }
    }

    fun matchesCashCurrency(txnCurrency: String, filterCurrency: String, currencies: List<CurrencyItem> = emptyList()): Boolean {
        val a = txnCurrency.trim()
        val b = filterCurrency.trim()
        if (a == b) return true
        if (a.isBlank() || b.isBlank()) return false
        if (canonicalCurrencyKey(a) == canonicalCurrencyKey(b)) return true
        val aSym = currencies.find { it.name.trim() == a }?.symbol?.trim().orEmpty()
        val bSym = currencies.find { it.name.trim() == b }?.symbol?.trim().orEmpty()
        if (aSym.isNotEmpty() && (aSym == b || aSym == bSym)) return true
        if (bSym.isNotEmpty() && bSym == a) return true
        return false
    }

    fun formatCashVoucherRef(
        isReceipt: Boolean,
        partyName: String,
        amount: Double,
        currency: String,
        rate: Double?,
        extraNote: String = ""
    ): String {
        val cleanParty = partyName.trim().ifBlank { if (isReceipt) "غير محدد" else "غير محدد" }
        val header = if (isReceipt) "حوالة من $cleanParty" else "حوالة إلى $cleanParty"
        val cleanExtra = extraNote.trim()
        val topLine = if (cleanExtra.isNotBlank() && !cleanExtra.contains(cleanParty)) {
            "$header — $cleanExtra"
        } else {
            header
        }
        return if (rate != null && rate > 0.0 && currency.isNotBlank()) {
            "$topLine\nمبلغ ${fmtPlainNum(kotlin.math.abs(amount))} $currency × ${fmtPlainNum(rate)}"
        } else {
            topLine
        }
    }

    fun boxCurrencyBalance(s: YafaceStore, boxId: Long, currency: String): Double {
        val box = s.cashboxes.find { it.id == boxId } ?: return 0.0
        val base = scopeBase(s, box.scope)
        return if (matchesCashCurrency(currency, base, s.currencies)) {
            baseCashOf(s, boxId)
        } else {
            round2(
                s.cash.filter { it.boxId == boxId && matchesCashCurrency(it.currency, currency, s.currencies) }
                    .sumOf { it.units ?: it.amount }
            )
        }
    }

    fun baseCashOf(s: YafaceStore, boxId: Long): Double {
        val box = s.cashboxes.find { it.id == boxId } ?: return 0.0
        val base = scopeBase(s, box.scope)
        val delta = s.cash.filter {
            it.boxId == boxId && (it.currency.isBlank() || it.currency == base) && it.units == null
        }.sumOf { it.amount }
        return round2(box.opening + delta)
    }

    fun cashboxBalance(s: YafaceStore, boxId: Long): Double {
        val box = s.cashboxes.find { it.id == boxId } ?: return 0.0
        val delta = s.cash.filter { it.boxId == boxId }.sumOf { it.amount }
        return round2(box.opening + delta)
    }

    fun currencyLotsFor(s: YafaceStore, boxId: Long, currency: String): CurrencyLotInfo {
        val txns = s.cash.filter { it.boxId == boxId && it.currency == currency && (it.units ?: 0.0) != 0.0 }
        var totalUnits = 0.0
        var totalCost = 0.0
        txns.forEach { t ->
            val u = t.units ?: 0.0
            val c = t.cost ?: kotlin.math.abs(t.amount)
            if (u > 0) {
                totalUnits += u
                totalCost += c
            } else {
                totalUnits += u
                totalCost -= c
            }
        }
        val safeUnits = totalUnits.coerceAtLeast(0.0)
        val safeCost = totalCost.coerceAtLeast(0.0)
        val avgRate = if (safeUnits > 0.0) {
            safeCost / safeUnits
        } else {
            s.currencies.find { it.name == currency }?.rate ?: 1.0
        }
        return CurrencyLotInfo(round2(safeUnits), round2(safeCost), round2(avgRate))
    }

    fun totalQty(item: StoreItem): Double = round2(item.stock.values.sum())

    fun qtyInDay(item: StoreItem, whId: Long): Double = round2(item.stock[whId] ?: 0.0)

    fun dayName(s: YafaceStore, whId: Long): String =
        s.warehouses.find { it.id == whId }?.name ?: "غير محدد"

    fun calcSalePrice(cost: Double, marginPercent: Double): Double =
        round2(cost * (1.0 + marginPercent / 100.0))

    // Distribute day expense invoices over effective purchased units (qty / expenseUnitsPerPiece) for that day
    private fun applyDayExpenseShares(s: YafaceStore) {
        val dayExp = mutableMapOf<Long, Double>()
        val dayEffQty = mutableMapOf<Long, Double>()
        s.expenseInvoices.forEach { inv ->
            dayExp[inv.dayId] = (dayExp[inv.dayId] ?: 0.0) + inv.total
        }
        s.purchases.forEach { p ->
            dayEffQty[p.wh] = (dayEffQty[p.wh] ?: 0.0) + effectiveExpenseQty(s, p.itemId, p.qty)
        }
        val share = mutableMapOf<Long, Double>()
        dayExp.forEach { (dId, exp) ->
            val q = dayEffQty[dId] ?: 0.0
            if (q > 0.0) share[dId] = exp / q
        }
        val latest = mutableMapOf<Long, PurchaseItem>()
        s.purchases.forEach { p ->
            if (!share.containsKey(p.wh)) return@forEach
            val cur = latest[p.itemId]
            if (cur == null || p.date >= cur.date) latest[p.itemId] = p
        }
        latest.forEach { (itemId, p) ->
            val item = s.items.find { it.id == itemId } ?: return@forEach
            val sh = share[p.wh] ?: return@forEach
            val perPieceShare = sh / itemExpenseUnitsPerPiece(s, itemId)
            item.price = round3(p.cost + perPieceShare)
        }
    }

    fun addMovement(s: YafaceStore, type: String, itemId: Long, whId: Long, inQty: Double, outQty: Double, note: String) {
        s.movements.add(
            StockMovement(
                date = nowLabel(),
                type = type,
                itemId = itemId,
                wh = whId,
                inQty = inQty,
                outQty = outQty,
                note = note
            )
        )
    }

    fun consumePurchaseLots(s: YafaceStore, itemId: Long, whId: Long, qtyNeeded: Double): List<LotAllocation> {
        var left = qtyNeeded
        val allocations = mutableListOf<LotAllocation>()
        val lots = s.purchases
            .filter { it.itemId == itemId && it.wh == whId && it.remainingQty > 0.0 }
            .sortedBy { it.date }
        for (p in lots) {
            if (left <= 1e-9) break
            val take = minOf(left, p.remainingQty)
            p.remainingQty = round2(p.remainingQty - take)
            left = round2(left - take)
            allocations.add(LotAllocation(p.id, take))
        }
        return allocations
    }

    fun restorePurchaseLots(s: YafaceStore, allocations: List<LotAllocation>) {
        allocations.forEach { a ->
            val p = s.purchases.find { it.id == a.purchaseId } ?: return@forEach
            p.remainingQty = round2(p.remainingQty + a.qty)
        }
    }

    fun accountList(s: YafaceStore, kind: String): MutableList<Account> = when (kind) {
        "customer" -> s.customers
        "supplier" -> s.suppliers
        "expenseOwner" -> s.expenseOwners
        "rentOwner" -> s.rentOwners
        "profitPartner" -> s.profitPartners
        "generalAccount" -> s.generalAccounts
        else -> s.customers
    }

    fun folderList(s: YafaceStore, kind: String): MutableList<Folder> = when (kind) {
        "customer" -> s.customerFolders
        "supplier" -> s.supplierFolders
        "expenseOwner" -> s.expenseOwnerFolders
        "rentOwner" -> s.rentOwnerFolders
        "profitPartner" -> s.profitPartnerFolders
        "generalAccount" -> s.generalAccountFolders
        else -> s.customerFolders
    }

    // ===== Complete Remittance (توريد من بياع / سداد مورد / مصروفات / اجارات) =====
    fun saveRemit(
        kind: String,
        scope: String,
        accountId: Long,
        boxId: Long,
        date: String,
        sender: String,
        receiver: String,
        ref: String,
        dest: String,
        lines: List<RemitLineInput>,
        receipt: String? = null,
        note: String = "",
        fee: Double = 0.0,
        feeCurrency: String = "",
        accountRate: Double? = null
    ): String? {
        val current = _store.value
        val base = scopeBase(current, scope)
        val isPay = kind != "customer"
        val validLines = lines.filter { it.amount > 0.0 }
        if (validLines.isEmpty()) return "أدخل مبلغاً في عملة واحدة على الأقل"
        if (validLines.any { it.currency != base && it.rate <= 0.0 }) return "أدخل سعر العملة يدوياً"
        if (accountRate != null && accountRate <= 0.0) return "أدخل سعر الاحتساب على الحساب يدوياً"
        // Allow paying/remitting from a cashbox even with zero or insufficient balance (tracked as owed/negative).
        val total = round2(validLines.sumOf { l ->
            val r = when {
                accountRate != null && accountRate > 0.0 -> accountRate
                l.currency == base -> 1.0
                else -> l.rate
            }
            l.amount * r
        })
        if (total <= 0.0) return "تحقق من المبلغ"

        val cleanNote = note.trim()
        val cleanSender = sender.trim()
        val cleanReceiver = receiver.trim()
        val cleanRef = ref.trim()
        val cleanDest = dest.trim()
        val cleanFee = if (fee > 0.0) round2(fee) else 0.0

        val ok = updateInternal { st ->
            val acc = accountList(st, if (kind == "expense") "expenseOwner" else kind)
                .find { it.id == accountId } ?: return@updateInternal
            val fCur = feeCurrency.ifBlank { base }
            val feeNote = if (cleanFee > 0.0) "عمولة: ${fmt(cleanFee)} ${currencyLabel(fCur, st.currencies)}" else ""
            val metaParts = listOfNotNull(
                cleanNote.takeIf { it.isNotBlank() },
                cleanRef.takeIf { it.isNotBlank() }?.let { "حوالة $it" },
                cleanSender.takeIf { it.isNotBlank() }?.let { "من $it" },
                cleanReceiver.takeIf { it.isNotBlank() }?.let { "إلى $it" },
                cleanDest.takeIf { it.isNotBlank() },
                feeNote.takeIf { it.isNotBlank() }
            )
            val linesSummary = validLines.joinToString("، ") {
                "${currencyLabel(it.currency, st.currencies)} ${it.amount} × ${if (it.currency == base) 1.0 else it.rate}"
            }
            val detail = if (metaParts.isNotEmpty()) {
                metaParts.joinToString(" — ") + "\n" + linesSummary
            } else {
                linesSummary
            }
            val type = if (isPay) "صرف" else "حوالة من بياع"
            val cashRef = (if (isPay) "سداد لـ " else "حوالة من بياع ") + acc.name + " - " + detail
            val accKindNorm = if (kind == "expense") "expenseOwner" else kind
            val accBaseCur = accountKindCurrency(st, accKindNorm)
            val partyName = if (!isPay) cleanSender.ifBlank { acc.name } else cleanReceiver.ifBlank { acc.name }
            val extraMeta = listOfNotNull(
                cleanNote.takeIf { it.isNotBlank() },
                cleanRef.takeIf { it.isNotBlank() }?.let { "حوالة $it" },
                feeNote.takeIf { it.isNotBlank() }
            ).joinToString(" — ")
            val firstLine = validLines.first()
            val singleIsFx = validLines.size == 1 && !matchesCashCurrency(firstLine.currency, accBaseCur, st.currencies) &&
                (kotlin.math.abs(firstLine.rate - 1.0) > 1e-6 || canonicalCurrencyKey(firstLine.currency) !in setOf("yer_old", "yer_new"))
            val vid = "V${System.currentTimeMillis()}"
            if (validLines.size == 1) {
                val l = firstLine
                val lRate = if (accountRate != null && accountRate > 0.0) accountRate else if (l.currency == base) 1.0 else l.rate
                val lineNote = formatCashVoucherRef(
                    isReceipt = !isPay,
                    partyName = partyName,
                    amount = l.amount,
                    currency = l.currency,
                    rate = if (singleIsFx || l.currency != base || accountRate != null) lRate else null,
                    extraNote = extraMeta
                )
                val isFxStored = l.currency != base || singleIsFx || accountRate != null
                if (isPay) {
                    acc.balance = round2(acc.balance - total)
                    acc.transactions.add(
                        AccountTxn(
                            id = vid,
                            date = date,
                            type = "تسديد",
                            ref = lineNote,
                            note = lineNote,
                            debit = 0.0,
                            credit = total,
                            balance = acc.balance,
                            kind = "",
                            receipt = receipt,
                            currency = l.currency,
                            units = if (isFxStored) l.amount else null,
                            rate = if (isFxStored) lRate else null
                        )
                    )
                } else {
                    acc.transactions.add(
                        AccountTxn(
                            id = vid,
                            date = date,
                            type = "حوالة من الصندوق",
                            ref = lineNote,
                            note = lineNote,
                            debit = total,
                            credit = 0.0,
                            balance = 0.0,
                            kind = "sales",
                            receipt = receipt,
                            currency = l.currency,
                            units = if (isFxStored) l.amount else null,
                            rate = if (isFxStored) lRate else null
                        )
                    )
                    recomputeSellerSalesBalance(acc)
                }
            } else {
                validLines.forEachIndexed { idx, l ->
                    val lRate = if (l.currency == base) 1.0 else l.rate
                    val lTotal = round2(l.amount * lRate)
                    val isFxStored = !matchesCashCurrency(l.currency, accBaseCur, st.currencies) &&
                        (kotlin.math.abs(lRate - 1.0) > 1e-6 || canonicalCurrencyKey(l.currency) !in setOf("yer_old", "yer_new"))
                    val lineNote = formatCashVoucherRef(
                        isReceipt = !isPay,
                        partyName = partyName,
                        amount = l.amount,
                        currency = l.currency,
                        rate = if (isFxStored || l.currency != base) lRate else null,
                        extraNote = extraMeta
                    )
                    val lineId = if (idx == 0) vid else "$vid-${idx + 1}"
                    if (isPay) {
                        acc.balance = round2(acc.balance - lTotal)
                        acc.transactions.add(
                            AccountTxn(
                                id = lineId,
                                date = date,
                                type = "تسديد",
                                ref = lineNote,
                                note = lineNote,
                                debit = 0.0,
                                credit = lTotal,
                                balance = acc.balance,
                                kind = "",
                                receipt = receipt,
                                currency = l.currency,
                                units = if (isFxStored || l.currency != base) l.amount else null,
                                rate = if (isFxStored || l.currency != base) lRate else null
                            )
                        )
                    } else {
                        acc.transactions.add(
                            AccountTxn(
                                id = lineId,
                                date = date,
                                type = "حوالة من الصندوق",
                                ref = lineNote,
                                note = lineNote,
                                debit = lTotal,
                                credit = 0.0,
                                balance = 0.0,
                                kind = "sales",
                                receipt = receipt,
                                currency = l.currency,
                                units = if (isFxStored || l.currency != base) l.amount else null,
                                rate = if (isFxStored || l.currency != base) lRate else null
                            )
                        )
                    }
                }
                if (!isPay) recomputeSellerSalesBalance(acc)
            }
            validLines.forEach { l ->
                val partyName = if (!isPay) cleanSender.ifBlank { acc.name } else cleanReceiver.ifBlank { acc.name }
                val extra = listOfNotNull(
                    cleanNote.takeIf { it.isNotBlank() },
                    cleanRef.takeIf { it.isNotBlank() }?.let { "حوالة $it" }
                ).joinToString(" — ")
                if (l.currency == base) {
                    val lineRef = formatCashVoucherRef(
                        isReceipt = !isPay,
                        partyName = partyName,
                        amount = l.amount,
                        currency = l.currency,
                        rate = null,
                        extraNote = extra
                    )
                    st.cash.add(
                        CashTransaction(
                            date = date, type = type, ref = lineRef,
                            amount = if (isPay) -l.amount else l.amount,
                            boxId = boxId, currency = l.currency, vid = vid, receipt = receipt
                        )
                    )
                } else {
                    val lot = currencyLotsFor(st, boxId, l.currency)
                    val useRate = if (accountRate != null && accountRate > 0.0) l.rate else if (lot.units > 0.0) lot.rate else l.rate
                    val cost = round2(useRate * l.amount)
                    val lineRef = formatCashVoucherRef(
                        isReceipt = !isPay,
                        partyName = partyName,
                        amount = l.amount,
                        currency = l.currency,
                        rate = l.rate,
                        extraNote = extra
                    )
                    st.cash.add(
                        CashTransaction(
                            date = date, type = type, ref = lineRef,
                            amount = if (isPay) -cost else cost,
                            boxId = boxId, currency = l.currency,
                            units = if (isPay) -l.amount else l.amount,
                            rate = l.rate, cost = cost, vid = vid, receipt = receipt
                        )
                    )
                }
            }
            if (cleanFee > 0.0) {
                if (fCur == base) {
                    st.cash.add(
                        CashTransaction(
                            date = date, type = "عمولة حوالة", ref = cashRef,
                            amount = -cleanFee, boxId = boxId, currency = fCur, vid = vid
                        )
                    )
                } else {
                    val lot = currencyLotsFor(st, boxId, fCur)
                    val useRate = if (lot.units > 0.0) lot.rate else (validLines.firstOrNull { it.currency == fCur }?.rate ?: 1.0)
                    val cost = round2(useRate * cleanFee)
                    st.cash.add(
                        CashTransaction(
                            date = date, type = "عمولة حوالة", ref = cashRef,
                            amount = -cost, boxId = boxId, currency = fCur,
                            units = -cleanFee, rate = useRate, cost = cost, vid = vid
                        )
                    )
                }
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    // ===== North ↔ South Transfer =====
    fun saveXfer(
        dir: String,
        fromId: Long,
        toId: Long,
        date: String,
        sender: String,
        receiver: String,
        ref: String,
        dest: String,
        fee: Double,
        lines: List<RemitLineInput>,
        receipt: String? = null
    ): String? {
        val current = _store.value
        val fromScope = if (dir == "ns") "main" else "south"
        val toScope = if (dir == "ns") "south" else "main"
        val bf = scopeBase(current, fromScope)
        val bt = scopeBase(current, toScope)
        val valid = lines.filter { it.amount > 0.0 }
        if (valid.isEmpty()) return "أدخل مبلغاً في عملة واحدة على الأقل"
        if (valid.any { it.currency != bt && it.rate <= 0.0 }) return "أدخل سعر الاستلام يدوياً"
        // Allow North↔South transfers even with zero or insufficient balance (tracked as owed/negative).

        val ok = updateInternal { st ->
            val from = st.cashboxes.find { it.id == fromId } ?: return@updateInternal
            val to = st.cashboxes.find { it.id == toId } ?: return@updateInternal
            val fromLbl = if (dir == "ns") "شمال" else "جنوب"
            val toLbl = if (dir == "ns") "جنوب" else "شمال"
            val detail = listOfNotNull(
                ref.takeIf { it.isNotBlank() }?.let { "حوالة $it" },
                sender.takeIf { it.isNotBlank() }?.let { "من: $it" },
                receiver.takeIf { it.isNotBlank() }?.let { "إلى: $it" },
                dest.takeIf { it.isNotBlank() }?.let { "عبر: $it" }
            ).joinToString(" - ")
            val outRef = "إلى ${to.name} ($toLbl)" + if (detail.isNotBlank()) " - $detail" else ""
            val inRef = "من ${from.name} ($fromLbl)" + if (detail.isNotBlank()) " - $detail" else ""
            val xvid = "X${System.currentTimeMillis()}"
            valid.forEach { l ->
                val curLbl = currencyLabel(l.currency, st.currencies)
                if (l.currency == bf) {
                    st.cash.add(CashTransaction(date, "تحويل بين الصرافين صادر", outRef, -l.amount, from.id, l.currency, vid = xvid, receipt = receipt))
                } else {
                    val lot = currencyLotsFor(st, from.id, l.currency)
                    val useRate = if (lot.units > 0.0) lot.rate else if (l.rate > 0.0) l.rate else lot.rate
                    val cost = round2(useRate * l.amount)
                    st.cash.add(CashTransaction(date, "تحويل بين الصرافين صادر", "$outRef — $curLbl ×${round2(useRate)}", -cost, from.id, l.currency, units = -l.amount, cost = cost, vid = xvid, receipt = receipt))
                }
                if (l.currency == bt) {
                    st.cash.add(CashTransaction(date, "تحويل بين الصرافين وارد", inRef, l.amount, to.id, l.currency, vid = xvid, receipt = receipt))
                } else {
                    val v = round2(l.amount * l.rate)
                    st.cash.add(CashTransaction(date, "تحويل بين الصرافين وارد", "$inRef — $curLbl ×${l.rate}", v, to.id, l.currency, units = l.amount, rate = l.rate, cost = v, vid = xvid, receipt = receipt))
                }
            }
            if (fee > 0.0) {
                st.cash.add(CashTransaction(date, "عمولة تحويل بين الصرافين", outRef, -fee, from.id, bf, vid = xvid))
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    // ===== Same-Scope Multi-Currency Cashbox Transfer (data.js saveTransfer lines 405-416) =====
    fun saveBoxTransfer(
        srcBoxId: Long,
        dstBoxId: Long,
        date: String,
        moves: List<Pair<String, Double>>
    ): String? {
        val current = _store.value
        val src = current.cashboxes.find { it.id == srcBoxId } ?: return "اختر الصندوق المصدر"
        val dst = current.cashboxes.find { it.id == dstBoxId } ?: return "اختر صندوقاً مختلفاً"
        if (src.id == dst.id) return "اختر صندوقاً مختلفاً"
        val valid = moves.filter { it.second > 0.0 }
        if (valid.isEmpty()) return "أدخل مبلغاً واحداً على الأقل"
        val base = boxBase(current, srcBoxId)
        // Allow same-scope cashbox transfers even with zero or insufficient balance (tracked as owed/negative).
        val ok = updateInternal { st ->
            val vid = "TR${System.currentTimeMillis()}"
            val srcName = st.cashboxes.find { it.id == srcBoxId }?.name.orEmpty()
            val dstName = st.cashboxes.find { it.id == dstBoxId }?.name.orEmpty()
            valid.forEach { (cur, amt) ->
                if (cur == base) {
                    st.cash.add(CashTransaction(date, "ترحيل صادر", "إلى $dstName", -amt, srcBoxId, cur, vid = vid))
                    st.cash.add(CashTransaction(date, "ترحيل وارد", "من $srcName", amt, dstBoxId, cur, vid = vid))
                } else {
                    val lot = currencyLotsFor(st, srcBoxId, cur)
                    val cost = round2(lot.rate * amt)
                    st.cash.add(CashTransaction(date, "ترحيل صادر", "إلى $dstName", -cost, srcBoxId, cur, units = -amt, cost = cost, vid = vid))
                    st.cash.add(CashTransaction(date, "ترحيل وارد", "من $srcName", cost, dstBoxId, cur, units = amt, cost = cost, vid = vid))
                }
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    // ===== Currency Buy / Sell (data.js saveExchange lines 436-451) =====
    fun saveExchange(
        mode: String, // "buy" or "sell"
        boxId: Long,
        date: String,
        currency: String,
        amount: Double,
        rate: Double,
        amountIsBaseWhenBuying: Boolean = false
    ): String? {
        val current = _store.value
        val base = boxBase(current, boxId)
        if (currency == base) return "اختر عملة أخرى غير العملة الأساسية للصندوق"
        if (amount <= 0.0 || rate <= 0.0) return "أدخل المبلغ وسعر الصرف"
        val paidBase = if (mode == "buy" && amountIsBaseWhenBuying) round2(amount) else round2(amount * rate)
        val boughtUnits = if (mode == "buy" && amountIsBaseWhenBuying) amount / rate else amount
        // Allow currency exchanges from a cashbox even with zero or insufficient balance (tracked as owed/negative).
        val ok = updateInternal { st ->
            val vid = "EX${System.currentTimeMillis()}"
            val curLbl = currencyLabel(currency, st.currencies)
            if (mode == "buy") {
                st.cash.add(CashTransaction(date, "شراء عملة – مدفوع", "$curLbl × $rate", -paidBase, boxId, base, vid = vid))
                st.cash.add(CashTransaction(date, "شراء عملة – مستلم", "$curLbl × $rate", paidBase, boxId, currency, units = boughtUnits, rate = rate, cost = paidBase, vid = vid))
            } else {
                val lot = currencyLotsFor(st, boxId, currency)
                val cost = round2(lot.rate * amount)
                val received = round2(amount * rate)
                val gain = round2(received - cost)
                st.cash.add(CashTransaction(date, "بيع عملة", "$curLbl × $rate", -received, boxId, currency, units = -amount, rate = rate, cost = cost, vid = vid))
                st.cash.add(CashTransaction(date, "بيع عملة – مستلم", "$curLbl × $rate", received, boxId, base, vid = vid))
                if (kotlin.math.abs(gain) >= 0.01) {
                    st.cash.add(CashTransaction(date, if (gain > 0) "فارق صرف لكم" else "فارق صرف عليكم", curLbl, gain, boxId, base, vid = vid))
                }
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    // ===== Purchase Edit / Delete / Change Supplier (ui.js lines 13-95) =====
    fun changePurchase(purchaseId: Long, qtyNew: Double?, costNew: Double?): String? {
        val cur = _store.value
        val p = cur.purchases.find { it.id == purchaseId } ?: return "الشراء غير موجود"
        val del = qtyNew == null
        val q = if (del) 0.0 else qtyNew!!
        val c = if (del) p.cost else (costNew ?: p.cost)
        if (!del && (q <= 0.0 || c <= 0.0)) return "أدخل كمية وتكلفة أكبر من صفر"
        if (cur.purchaseReturns.any { it.ref == p.ref }) return "لا يمكن: على هذه الفاتورة مرتجع مشتريات"
        val dq = round2(q - p.qty)
        val left = round2(p.remainingQty + dq)
        val item = cur.items.find { it.id == p.itemId }
        if (left < -1e-6 || (item != null && dq < 0.0 && qtyInDay(item, p.wh) + dq < -1e-6)) {
            return "لا يمكن: جزء من هذه الكمية تم بيعه أو صرفه"
        }

        val ok = updateInternal { st ->
            val target = st.purchases.find { it.id == purchaseId } ?: return@updateInternal
            val itm = st.items.find { it.id == target.itemId }
            val total = round2(q * c)
            val delta = round2(total - target.total)
            val newLeft = round2((target.remainingQty + dq).coerceAtLeast(0.0))
            if (itm != null) {
                itm.stock[target.wh] = round2((itm.stock[target.wh] ?: 0.0) + dq)
                if (!del) {
                    itm.cost = c
                    itm.price = calcSalePrice(c, itm.margin)
                }
                if (dq != 0.0) {
                    addMovement(st, if (del) "مسح شراء" else "تعديل شراء", itm.id, target.wh, if (dq > 0) dq else 0.0, if (dq < 0) -dq else 0.0, target.ref)
                }
            }
            val group = st.purchases.filter { it.ref == target.ref && it.supplierId == target.supplierId }
            val baseInvTotal = if (target.invoiceTotal > 0.0) target.invoiceTotal else group.sumOf { it.total }
            val invTotal = round2((baseInvTotal + delta).coerceAtLeast(0.0))
            var paid = target.paidAmount
            val sp = target.supplierId?.let { sid -> st.suppliers.find { it.id == sid } }
            if (sp != null && kotlin.math.abs(delta) >= 0.01) {
                if (del) {
                    val remainingGroupSize = group.count { it.id != target.id }
                    val matchingIdx = sp.transactions.indexOfLast {
                        it.type == "فاتورة شراء" && (it.ref == target.ref || it.id == target.ref)
                    }
                    if (matchingIdx >= 0) {
                        val origTxn = sp.transactions[matchingIdx]
                        if (remainingGroupSize == 0 || origTxn.debit + delta <= 0.01) {
                            sp.transactions.removeAt(matchingIdx)
                        } else {
                            origTxn.debit = round2((origTxn.debit + delta).coerceAtLeast(0.0))
                            val remainingLines = group.filter { it.id != target.id }
                            origTxn.note = formatPurchaseDetailLines(remainingLines)
                        }
                        recomputeLedger(sp)
                    } else {
                        val rstIdx = sp.transactions.indexOfLast {
                            it.type == "استعادة شراء" && it.ref == target.ref
                        }
                        if (rstIdx >= 0) {
                            sp.transactions.removeAt(rstIdx)
                            recomputeLedger(sp)
                        } else {
                            sp.balance = round2(sp.balance + delta)
                        }
                    }
                } else {
                    sp.balance = round2(sp.balance + delta)
                    sp.transactions.add(
                        AccountTxn(
                            id = "PUR-${System.currentTimeMillis().toString().takeLast(6)}",
                            date = target.date,
                            type = "تعديل شراء",
                            note = formatPurchaseQtyCostLines(listOf(q to c)),
                            debit = if (delta > 0) delta else 0.0,
                            credit = if (delta < 0) -delta else 0.0,
                            balance = sp.balance,
                            ref = target.ref
                        )
                    )
                }
            } else if (sp == null && kotlin.math.abs(delta) >= 0.01) {
                val boxId = target.boxId ?: st.cashboxes.firstOrNull()?.id ?: 1L
                st.cash.add(
                    CashTransaction(
                        date = target.date,
                        type = "تسوية تعديل مشتريات",
                        ref = target.ref,
                        amount = -delta,
                        boxId = boxId,
                        currency = boxBase(st, boxId)
                    )
                )
                paid = round2((paid + delta).coerceAtLeast(0.0))
            }
            group.forEach { x ->
                x.invoiceTotal = invTotal
                x.paidAmount = paid
                x.dueAmount = round2((invTotal - paid).coerceAtLeast(0.0))
            }
            if (del) {
                val hadCashAdj = sp == null && kotlin.math.abs(delta) >= 0.01
                TrashManager.recordPurchase(
                    st = st,
                    p = target,
                    itemName = itm?.name.orEmpty(),
                    supplierName = sp?.name.orEmpty(),
                    hadCashAdjustment = hadCashAdj,
                    cashDelta = -delta
                )
                st.purchases.removeAll { it.id == purchaseId }
            } else {
                target.qty = q
                target.cost = c
                target.total = total
                target.remainingQty = newLeft
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    fun changePurchaseSupplier(purchaseId: Long, newSupplierId: Long): String? {
        val cur = _store.value
        val p = cur.purchases.find { it.id == purchaseId } ?: return "الشراء غير موجود"
        if (p.supplierId == newSupplierId) return null
        if (cur.purchaseReturns.any { it.ref == p.ref }) return "لا يمكن: على هذه الفاتورة مرتجع مشتريات"
        if (cur.suppliers.none { it.id == newSupplierId }) return "المورد غير موجود"

        update { st ->
            val targetP = st.purchases.find { it.id == purchaseId } ?: return@update
            val from = targetP.supplierId?.let { sid -> st.suppliers.find { it.id == sid } }
            val to = st.suppliers.find { it.id == newSupplierId } ?: return@update
            val group = st.purchases.filter { it.ref == targetP.ref && it.supplierId == targetP.supplierId }
            val paid = targetP.paidAmount
            val moved = if (paid > 0.0) group else listOf(targetP)
            val rest = group.filter { it !in moved }
            val targetExisting = st.purchases.filter { it.ref == targetP.ref && it.supplierId == to.id }
            val movedTotal = round2(moved.sumOf { it.total })
            val debt = round2(movedTotal - paid)
            val targetPaid = round2((targetExisting.firstOrNull()?.paidAmount ?: 0.0) + paid)

            fun post(sp: Account?, v: Double, type: String, note: String = "تغيير حساب المورد") {
                if (sp == null || kotlin.math.abs(v) < 0.01) return
                sp.balance = round2(sp.balance + v)
                sp.transactions.add(
                    AccountTxn(
                        id = "PS-${System.currentTimeMillis().toString().takeLast(6)}",
                        date = targetP.date,
                        type = type,
                        note = note,
                        debit = if (v > 0) v else 0.0,
                        credit = if (v < 0) -v else 0.0,
                        balance = sp.balance,
                        ref = targetP.ref
                    )
                )
            }
            post(from, -debt, "نقل شراء", "تغيير حساب المورد")
            post(to, debt, "فاتورة شراء", formatPurchaseDetailLines(moved))
            moved.forEach { it.supplierId = to.id }
            val restTotal = round2(rest.sumOf { it.total })
            rest.forEach { it.invoiceTotal = restTotal; it.paidAmount = 0.0; it.dueAmount = restTotal }
            val combined = targetExisting + moved
            val combinedTotal = round2(combined.sumOf { it.total })
            combined.forEach {
                it.invoiceTotal = combinedTotal
                it.paidAmount = targetPaid
                it.dueAmount = round2((combinedTotal - targetPaid).coerceAtLeast(0.0))
            }
        }
        return null
    }

    // ===== Expense Line Edit / Delete / Change Owner (ui.js lines 47-109) =====
    fun changeExpenseLine(invId: String, lineIdx: Int, newAmount: Double?): String? {
        val cur = _store.value
        val inv = cur.expenseInvoices.find { it.id == invId } ?: return "الفاتورة غير موجودة"
        if (lineIdx !in inv.lines.indices) return "البند غير موجود"
        if (newAmount != null && newAmount <= 0.0) return "أدخل مبلغاً أكبر من صفر"

        update { st ->
            val targetInv = st.expenseInvoices.find { it.id == invId } ?: return@update
            val line = targetInv.lines.getOrNull(lineIdx) ?: return@update
            val del = newAmount == null
            val delta = round2((if (del) 0.0 else newAmount!!) - line.amount)
            val owner = st.expenseOwners.find { it.id == line.ownerId }
            if (owner != null && kotlin.math.abs(delta) >= 0.01) {
                if (del) {
                    val lineNote = line.note.ifBlank { line.category }.trim()
                    val matchingIdx = owner.transactions.indexOfLast { t ->
                        (t.type == "فاتورة مصروفات" || t.type == "استعادة مصروف") &&
                            (
                                (t.id == targetInv.id && kotlin.math.abs(t.debit - line.amount) < 0.01 && t.note.trim() == lineNote) ||
                                (targetInv.ref.isNotBlank() && t.ref == targetInv.ref && kotlin.math.abs(t.debit - line.amount) < 0.01) ||
                                (t.id == targetInv.id && kotlin.math.abs(t.debit - line.amount) < 0.01) ||
                                (t.date == targetInv.date && kotlin.math.abs(t.debit - line.amount) < 0.01 && t.note.trim() == lineNote)
                            )
                    }
                    if (matchingIdx >= 0) {
                        owner.transactions.removeAt(matchingIdx)
                        recomputeLedger(owner)
                    } else {
                        val sameInvIdx = owner.transactions.indexOfLast { it.id == targetInv.id && it.type == "فاتورة مصروفات" }
                        if (sameInvIdx >= 0) {
                            val orig = owner.transactions[sameInvIdx]
                            if (orig.debit - line.amount <= 0.01) {
                                owner.transactions.removeAt(sameInvIdx)
                            } else {
                                orig.debit = round2(orig.debit - line.amount)
                            }
                            recomputeLedger(owner)
                        } else {
                            owner.balance = round2(owner.balance + delta)
                        }
                    }
                } else {
                    owner.balance = round2(owner.balance + delta)
                    owner.transactions.add(
                        AccountTxn(
                            id = "EXL-${System.currentTimeMillis().toString().takeLast(6)}",
                            date = targetInv.date,
                            type = "تعديل مصروف",
                            note = line.note.ifBlank { line.category },
                            debit = if (delta > 0) delta else 0.0,
                            credit = if (delta < 0) -delta else 0.0,
                            balance = owner.balance,
                            ref = targetInv.ref
                        )
                    )
                }
            }
            if (del) {
                TrashManager.recordExpenseLine(st, targetInv, line)
                targetInv.lines.removeAt(lineIdx)
            } else {
                line.amount = round2(newAmount!!)
            }
            targetInv.total = round2(targetInv.lines.sumOf { it.amount })
            if (targetInv.lines.isEmpty()) {
                st.expenseInvoices.removeAll { it.id == invId }
            }
        }
        return null
    }

    fun changeExpenseOwner(invId: String, lineIdx: Int, newOwnerId: Long, newAccountId: Long): String? {
        update { st ->
            val inv = st.expenseInvoices.find { it.id == invId } ?: return@update
            val line = inv.lines.getOrNull(lineIdx) ?: return@update
            val newOwner = st.expenseOwners.find { it.id == newOwnerId }
            val newType = st.expenseAccounts.find { it.id == newAccountId && it.fixed.isBlank() }
            if (newOwner != null && newOwner.id != line.ownerId) {
                val amt = line.amount
                val oldOwner = st.expenseOwners.find { it.id == line.ownerId }
                if (oldOwner != null && amt > 0.0) {
                    oldOwner.balance = round2(oldOwner.balance - amt)
                    oldOwner.transactions.add(
                        AccountTxn("EXO-${System.currentTimeMillis().toString().takeLast(5)}", inv.date, "نقل مصروف", line.note.ifBlank { line.category }, 0.0, amt, oldOwner.balance, inv.ref)
                    )
                }
                if (amt > 0.0) {
                    newOwner.balance = round2(newOwner.balance + amt)
                    newOwner.transactions.add(
                        AccountTxn("EXN-${System.currentTimeMillis().toString().takeLast(5)}", inv.date, "فاتورة مصروفات", line.note.ifBlank { line.category }, amt, 0.0, newOwner.balance, inv.ref)
                    )
                }
                line.ownerId = newOwner.id
                line.ownerName = newOwner.name
            }
            if (newType != null) {
                line.accountId = newType.id
                line.category = newType.name
            }
        }
        return null
    }

    // ===== Sale Distribution Line Edit / Remove (ui.js lines 116-146) =====
    fun changeSaleLine(saleId: String, lineIdx: Int, newQty: Double?): String? {
        val cur = _store.value
        val sale = cur.sales.find { it.id == saleId } ?: return "الفاتورة غير موجودة"
        val line = sale.items.getOrNull(lineIdx) ?: return "البند غير موجود"
        if (cur.salesReturns.any { it.invoiceId == sale.id }) return "لا يمكن: على هذه الفاتورة مرتجع مبيعات"
        val del = newQty == null
        if (!del && newQty!! <= 0.0) return "أدخل كمية أكبر من صفر، أو اختر إزالة التوزيع"
        val item = cur.items.find { it.id == line.itemId }
        if (!del && item != null && !cur.settings.negative && (newQty!! - line.qty) > qtyInDay(item, sale.warehouse) + 1e-6) {
            return "المخزون لا يكفي"
        }
        val newLineTotal = if (del) 0.0 else round2(newQty!! * line.price)
        val newSubtotal = round2(sale.items.sumOf { it.total } - line.total + newLineTotal)
        val newTotal = round2((newSubtotal - sale.discount).coerceAtLeast(0.0))
        val refund = round2((sale.paid - newTotal).coerceAtLeast(0.0))
        if (refund > 0.0 && sale.paidCurrency.isNotBlank() && sale.paidCurrency != cur.settings.currency) {
            return "لا يمكن: الفاتورة مدفوعة بعملة أجنبية، استخدم فاتورة مرتجعة"
        }

        update { st ->
            val targetSale = st.sales.find { it.id == saleId } ?: return@update
            val mutableLines = targetSale.items.toMutableList()
            val targetLine = mutableLines.getOrNull(lineIdx) ?: return@update
            val w = targetSale.warehouse
            val itm = st.items.find { it.id == targetLine.itemId }
            val oldQty = targetLine.qty
            restorePurchaseLots(st, targetLine.lotAllocations)
            if (itm != null) {
                itm.stock[w] = round2((itm.stock[w] ?: 0.0) + oldQty - (if (del) 0.0 else newQty!!))
                addMovement(st, "تعديل توزيع", itm.id, w, oldQty, if (del) 0.0 else newQty!!, targetSale.id)
            }
            if (del) {
                TrashManager.recordSaleLine(st, targetSale, targetLine, refund)
                mutableLines.removeAt(lineIdx)
            } else {
                targetLine.qty = newQty!!
                targetLine.total = newLineTotal
                targetLine.lotAllocations = consumePurchaseLots(st, targetLine.itemId, w, newQty).toMutableList()
            }
            val newDue = round2(newTotal - (targetSale.paid - refund))
            // Daily distribution invoices stop at تحويل الشراء; they do not directly alter the seller's main balance.
            if (refund > 0.0) {
                val entry = st.cash.find { it.invoiceId == targetSale.id || it.ref == targetSale.id }
                val boxId = entry?.boxId ?: st.cashboxes.firstOrNull()?.id ?: 1L
                st.cash.add(
                    CashTransaction(
                        date = targetSale.date,
                        type = "رد مبلغ تعديل توزيع",
                        ref = targetSale.id,
                        amount = -refund,
                        boxId = boxId,
                        currency = boxBase(st, boxId),
                        invoiceId = targetSale.id
                    )
                )
            }
            targetSale.items = mutableLines
            targetSale.subtotal = newSubtotal
            targetSale.total = newTotal
            targetSale.due = newDue
            targetSale.paid = round2(targetSale.paid - refund)
            targetSale.cost = round2(mutableLines.sumOf { it.cost * it.qty })
            targetSale.profit = round2(targetSale.total - targetSale.cost)
            if (mutableLines.isEmpty()) {
                st.sales.removeAll { it.id == saleId }
            }
        }
        return null
    }

    // ===== Ledger Recompute, Verification, Bulk Operations (data.js lines 1390-1427) =====
    fun computeRunningBalances(acc: Account): Map<Int, Double> {
        val net = round2(acc.transactions.sumOf { it.debit - it.credit })
        var run = round2(acc.balance - net)
        val map = mutableMapOf<Int, Double>()
        acc.transactions
            .withIndex()
            .sortedWith(compareBy({ it.value.date }, { it.index }))
            .forEach { (idx, t) ->
                run = round2(run + t.debit - t.credit)
                map[idx] = run
            }
        return map
    }

    fun recomputeLedger(acc: Account) {
        val balances = computeRunningBalances(acc)
        acc.transactions.forEachIndexed { idx, t ->
            balances[idx]?.let { t.balance = it }
        }
    }

    fun recomputeAllLedgers(s: YafaceStore) {
        s.customers.forEach { recomputeSellerSalesBalance(it) }
        s.suppliers.forEach { recomputeLedger(it) }
        s.expenseOwners.forEach { recomputeLedger(it) }
        s.rentOwners.forEach { recomputeLedger(it) }
        s.profitPartners.forEach { recomputeLedger(it) }
        s.generalAccounts.forEach { recomputeLedger(it) }
    }

    fun toggleAccountVerified(kind: String, accountId: Long): Boolean {
        var isNowVerified = false
        update { st ->
            val acc = accountList(st, kind).find { it.id == accountId } ?: return@update
            if (acc.verifiedAt.isNotBlank()) {
                acc.verifiedAt = ""
                isNowVerified = false
            } else {
                acc.verifiedAt = todayIso()
                isNowVerified = true
            }
        }
        return isNowVerified
    }

    fun editAccountTxn(kind: String, accountId: Long, index: Int, newDate: String, newNote: String): String? {
        if (newDate.isBlank()) return "أدخل التاريخ"
        update { st ->
            val acc = accountList(st, kind).find { it.id == accountId } ?: return@update
            val txn = acc.transactions.getOrNull(index) ?: return@update
            txn.date = newDate.trim()
            txn.note = newNote.trim().ifBlank { "معاملة حساب" }
            if (kind == "customer") recomputeSellerSalesBalance(acc) else recomputeLedger(acc)
        }
        return null
    }

    fun deleteAccountTxns(kind: String, accountId: Long, indices: Set<Int>) {
        if (indices.isEmpty()) return
        update { st ->
            val acc = accountList(st, kind).find { it.id == accountId } ?: return@update
            val remaining = mutableListOf<AccountTxn>()
            acc.transactions.forEachIndexed { idx, txn ->
                if (idx in indices) {
                    TrashManager.recordAccountTxn(st, kind, acc, txn)
                    if (kind != "customer") {
                        acc.balance = round2(acc.balance - (txn.debit - txn.credit))
                    }
                } else {
                    remaining.add(txn)
                }
            }
            acc.transactions = remaining
            if (kind == "customer") recomputeSellerSalesBalance(acc) else recomputeLedger(acc)
        }
    }

    fun transferAccountTxns(kind: String, srcId: Long, dstId: Long, indices: Set<Int>, isCopy: Boolean): Boolean {
        if (indices.isEmpty() || srcId == dstId) return false
        val currentList = accountList(_store.value, kind)
        val srcPreview = currentList.find { it.id == srcId } ?: return false
        val pickedCount = indices.count { srcPreview.transactions.getOrNull(it) != null }
        if (pickedCount <= 0) return false
        return updateInternal(explicitVoucherDelta = pickedCount) { st ->
            val list = accountList(st, kind)
            val src = list.find { it.id == srcId } ?: return@updateInternal
            val dst = list.find { it.id == dstId } ?: return@updateInternal
            val picked = indices.sorted().mapNotNull { src.transactions.getOrNull(it) }
            if (picked.isEmpty()) return@updateInternal
            val delta = round2(picked.sumOf { it.debit - it.credit })
            val copies = picked.map { it.copy() }
            if (!isCopy) {
                val remaining = mutableListOf<AccountTxn>()
                src.transactions.forEachIndexed { idx, txn ->
                    if (idx in indices) {
                        if (kind != "customer") {
                            src.balance = round2(src.balance - (txn.debit - txn.credit))
                        }
                    } else {
                        remaining.add(txn)
                    }
                }
                src.transactions = remaining
                if (kind == "customer") recomputeSellerSalesBalance(src) else recomputeLedger(src)
            }
            dst.transactions.addAll(copies)
            if (kind == "customer") {
                recomputeSellerSalesBalance(dst)
            } else {
                dst.balance = round2(dst.balance + delta)
                recomputeLedger(dst)
            }
        }
    }

    // ===== Account & Folder Edit / Delete / Move / Copy =====
    fun editAccount(
        kind: String,
        accountId: Long,
        name: String,
        phone: String,
        creditLimit: Double,
        folderId: String? = null,
        partnerRole: String? = null
    ) {
        update { st ->
            accountList(st, kind).find { it.id == accountId }?.let {
                it.name = name.trim()
                it.phone = phone.trim()
                it.creditLimit = creditLimit
                if (!folderId.isNullOrBlank()) {
                    it.folderId = folderId
                }
                if (partnerRole != null) {
                    it.partnerRole = partnerRole
                }
            }
        }
    }

    fun deleteAccount(kind: String, accountId: Long) {
        update { st ->
            val list = accountList(st, kind)
            list.find { it.id == accountId }?.let { TrashManager.recordAccount(st, kind, it) }
            list.removeAll { it.id == accountId }
        }
    }

    fun moveOrCopyAccountToFolder(kind: String, accountId: Long, targetFolderId: String, isCopy: Boolean): Boolean {
        val accPreview = accountList(_store.value, kind).find { it.id == accountId } ?: return false
        val copiedTxnCount = if (isCopy) accPreview.transactions.size else 0
        return updateInternal(explicitVoucherDelta = copiedTxnCount) { st ->
            val list = accountList(st, kind)
            val acc = list.find { it.id == accountId } ?: return@updateInternal
            if (!isCopy) {
                acc.folderId = targetFolderId
            } else {
                val copy = acc.copy(
                    id = System.currentTimeMillis(),
                    folderId = targetFolderId,
                    transactions = acc.transactions.map { txn ->
                        txn.copy(allocations = txn.allocations.map { it.copy() }.toMutableList())
                    }.toMutableList(),
                    transfers = acc.transfers.mapValues { it.value.copy() }.toMutableMap()
                )
                list.add(copy)
            }
        }
    }

    fun addFolder(kind: String, name: String): Folder? {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return null
        var created: Folder? = null
        update { st ->
            val list = folderList(st, kind)
            val newFolder = Folder("f-${System.currentTimeMillis()}-${(100..999).random()}", cleanName)
            val mainIdx = list.indexOfFirst { isMainFolderName(it.name) }
            if (mainIdx >= 0 && !isMainFolderName(cleanName)) {
                list.add(mainIdx, newFolder)
            } else {
                list.add(newFolder)
            }
            created = newFolder
        }
        return created
    }

    fun renameFolder(kind: String, folderId: String, newName: String) {
        update { st ->
            folderList(st, kind).find { it.id == folderId }?.name = newName.trim()
        }
    }

    fun deleteFolder(kind: String, folderId: String, reassignToFolderId: String? = null): String? {
        val cur = _store.value
        val list = folderList(cur, kind)
        if (list.size <= 1) {
            return "يجب الإبقاء على مكان واحد على الأقل"
        }
        val targetAccounts = accountList(cur, kind).filter { it.folderId == folderId }
        val targetReassign = reassignToFolderId ?: if (targetAccounts.isNotEmpty()) {
            list.firstOrNull { it.id != folderId }?.id
        } else null

        if (targetAccounts.isNotEmpty() && targetReassign == null) {
            return "انقل حسابات المكان أو احذفها أولاً"
        }
        update { st ->
            if (targetAccounts.isNotEmpty() && targetReassign != null) {
                accountList(st, kind).filter { it.folderId == folderId }.forEach { acc ->
                    acc.folderId = targetReassign
                }
            }
            val fList = folderList(st, kind)
            fList.find { it.id == folderId }?.let { TrashManager.recordFolder(st, kind, it) }
            fList.removeAll { it.id == folderId }
        }
        return null
    }

    // ===== Day Groups & Days Create / Edit / Delete =====
    private const val MAX_AUTO_GROUP_DAYS = 366

    fun expandDateRange(startIso: String, endIso: String): Result<List<String>> {
        val start = startIso.trim()
        val end = endIso.trim()
        if (start.isBlank() || end.isBlank()) return Result.success(emptyList())
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val startDate = sdf.parse(start)
                ?: return Result.failure(IllegalArgumentException("تاريخ البداية غير صالح"))
            val endDate = sdf.parse(end)
                ?: return Result.failure(IllegalArgumentException("تاريخ النهاية غير صالح"))
            if (endDate.before(startDate)) {
                return Result.failure(IllegalArgumentException("تاريخ النهاية يجب أن يكون بعد أو يساوي تاريخ البداية"))
            }
            val cal = Calendar.getInstance().apply { time = startDate }
            val endCal = Calendar.getInstance().apply { time = endDate }
            val dates = mutableListOf<String>()
            while (!cal.after(endCal)) {
                if (dates.size >= MAX_AUTO_GROUP_DAYS) {
                    return Result.failure(IllegalArgumentException("النطاق كبير جداً (الحد الأقصى $MAX_AUTO_GROUP_DAYS يوماً)"))
                }
                dates.add(sdf.format(cal.time))
                cal.add(Calendar.DAY_OF_MONTH, 1)
            }
            Result.success(dates)
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("صيغة التاريخ غير صالحة (YYYY-MM-DD)"))
        }
    }

    private fun formatArabicDayName(iso: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = sdf.parse(iso) ?: return "يوم $iso"
            val out = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "YE"))
            "يوم ${out.format(date)}".toEnglishDigits()
        } catch (_: Exception) {
            "يوم $iso"
        }
    }

    private fun appendMissingDaysInRange(
        st: YafaceStore,
        groupId: String,
        dates: List<String>,
        defaultLocation: String = "الرئيسي"
    ): Pair<Int, Int> {
        val existingDates = st.warehouses.map { it.date }.toMutableSet()
        var nextId = maxOf(
            System.currentTimeMillis(),
            (st.warehouses.maxOfOrNull { it.id } ?: 0L) + 1L
        )
        var created = 0
        var skipped = 0
        dates.forEach { d ->
            if (d in existingDates) {
                skipped++
            } else {
                st.warehouses.add(
                    WarehouseDay(
                        id = nextId++,
                        name = formatArabicDayName(d),
                        date = d,
                        location = defaultLocation,
                        groupId = groupId
                    )
                )
                existingDates.add(d)
                created++
            }
        }
        return created to skipped
    }

    fun createDayGroupWithDays(
        name: String,
        start: String,
        end: String,
        accountIds: List<String> = emptyList()
    ): Result<Pair<Int, Int>> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("أدخل اسم المجموعة"))
        }
        val datesResult = expandDateRange(start, end)
        val dates = datesResult.getOrElse { return Result.failure(it) }
        var created = 0
        var skipped = 0
        val newGroupId = "dg-${System.currentTimeMillis()}"
        update { st ->
            st.dayGroups.add(
                DayGroup(
                    id = newGroupId,
                    name = cleanName,
                    start = start.trim(),
                    end = end.trim(),
                    accountIds = accountIds.toMutableList()
                )
            )
            if (dates.isNotEmpty()) {
                val res = appendMissingDaysInRange(st, newGroupId, dates)
                created = res.first
                skipped = res.second
            }
        }
        return Result.success(created to skipped)
    }

    fun editDayGroup(
        groupId: String,
        name: String,
        start: String,
        end: String,
        accountIds: List<String>? = null
    ): Result<Pair<Int, Int>> {
        val dates = expandDateRange(start, end).getOrElse { return Result.failure(it) }
        var created = 0
        var skipped = 0
        update { st ->
            st.dayGroups.find { it.id == groupId }?.let {
                it.name = name.trim()
                it.start = start.trim()
                it.end = end.trim()
                if (accountIds != null) {
                    it.accountIds = accountIds.toMutableList()
                }
                if (dates.isNotEmpty()) {
                    val res = appendMissingDaysInRange(st, groupId, dates)
                    created = res.first
                    skipped = res.second
                }
            }
        }
        return Result.success(created to skipped)
    }

    fun deleteDayGroup(groupId: String): String? {
        val cur = _store.value
        if (cur.warehouses.any { it.groupId == groupId }) {
            return "احذف أو انقل الأيام داخل المجموعة أولاً"
        }
        if (cur.dayGroups.size <= 1) {
            return "يجب الإبقاء على مجموعة واحدة على الأقل"
        }
        update { st ->
            st.dayGroups.find { it.id == groupId }?.let { TrashManager.recordDayGroup(st, it) }
            st.dayGroups.removeAll { it.id == groupId }
        }
        return null
    }

    fun editDay(dayId: Long, date: String, name: String, location: String, groupId: String): String? {
        val cur = _store.value
        val grp = cur.dayGroups.find { it.id == groupId } ?: return "المجموعة غير موجودة"
        if ((grp.start.isNotBlank() && date < grp.start) || (grp.end.isNotBlank() && date > grp.end)) {
            return "التاريخ خارج نطاق المجموعة المختارة"
        }
        if (cur.warehouses.any { it.date == date && it.id != dayId }) {
            return "يوجد يوم مسجل بهذا التاريخ مسبقاً"
        }
        update { st ->
            st.warehouses.find { it.id == dayId }?.let {
                it.date = date
                it.name = name
                it.location = location.trim()
                it.groupId = groupId
            }
        }
        return null
    }

    fun deleteDay(dayId: Long): String? {
        val cur = _store.value
        val hasActivity = cur.purchases.any { it.wh == dayId } ||
            cur.sales.any { it.warehouse == dayId } ||
            cur.expenseInvoices.any { it.dayId == dayId }
        if (hasActivity) {
            return "لا يمكن مسح يوم يحتوي على مشتريات أو توزيع أو مخروجات"
        }
        update { st ->
            st.warehouses.find { it.id == dayId }?.let { TrashManager.recordDay(st, it) }
            st.warehouses.removeAll { it.id == dayId }
        }
        return null
    }

    // ===== Expense Accounts Add / Rename / Delete (ui.js lines 214-229) =====
    fun addExpenseAccount(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return "أدخل اسم الحساب"
        val cur = _store.value
        if (cur.expenseAccounts.any { it.name.trim() == trimmed && it.fixed.isBlank() }) {
            return "يوجد حساب بهذا الاسم"
        }
        update { st ->
            val maxId = st.expenseAccounts.maxOfOrNull { it.id } ?: 0L
            val newId = maxOf(System.currentTimeMillis(), maxId + 1L)
            st.expenseAccounts.add(ExpenseAccount(id = newId, name = trimmed, fixed = ""))
        }
        return null
    }

    fun renameExpenseAccount(accountId: Long, newName: String): String? {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return "أدخل اسم الحساب"
        val cur = _store.value
        if (cur.expenseAccounts.any { it.id != accountId && it.name == trimmed }) {
            return "يوجد حساب بهذا الاسم"
        }
        update { st ->
            val acc = st.expenseAccounts.find { it.id == accountId } ?: return@update
            if (acc.fixed.isNotBlank()) return@update
            acc.name = trimmed
            st.expenseInvoices.forEach { inv ->
                inv.lines.filter { it.accountId == accountId }.forEach { it.category = trimmed }
            }
            st.operatingExpenses.filter { it.accountId == accountId }.forEach { it.category = trimmed }
        }
        return null
    }

    fun deleteExpenseAccount(accountId: Long): String? {
        val cur = _store.value
        val acc = cur.expenseAccounts.find { it.id == accountId } ?: return "الحساب غير موجود"
        if (acc.fixed.isNotBlank()) return "لا يمكن مسح حساب ثابت"
        val used = cur.expenseInvoices.any { i -> i.lines.any { it.accountId == accountId } } ||
            cur.operatingExpenses.any { it.accountId == accountId }
        if (used) return "لا يمكن مسح الحساب لأنه يحمل سندات"
        update { st ->
            st.expenseAccounts.find { it.id == accountId }?.let { TrashManager.recordExpenseAccount(st, it) }
            st.expenseAccounts.removeAll { it.id == accountId }
        }
        return null
    }

    // ===== Cashbox Delete =====
    fun deleteCashbox(boxId: Long): String? {
        val cur = _store.value
        if (cur.cash.any { it.boxId == boxId }) return "لا يمكن مسح صندوق يحتوي على حركات"
        update { st ->
            st.cashboxes.find { it.id == boxId }?.let { TrashManager.recordCashbox(st, it) }
            st.cashboxes.removeAll { it.id == boxId }
        }
        return null
    }

    fun updateCashTxn(
        target: CashTransaction,
        newDate: String,
        newRef: String,
        newAmountAbs: Double,
        newRate: Double? = null
    ): String? {
        if (newAmountAbs <= 0.0) return "أدخل مبلغاً صحيحاً"
        val ok = updateInternal { st ->
            val idx = st.cash.indexOfFirst { it === target }
                .takeIf { it >= 0 }
                ?: st.cash.indexOfFirst {
                    it.boxId == target.boxId &&
                        it.date == target.date &&
                        it.type == target.type &&
                        it.ref == target.ref &&
                        it.amount == target.amount &&
                        it.currency == target.currency &&
                        it.vid == target.vid &&
                        it.invoiceId == target.invoiceId
                }
            if (idx < 0) return@updateInternal
            val item = st.cash[idx]
            val sign = if (item.amount < 0.0) -1.0 else 1.0
            item.date = newDate.trim().ifBlank { item.date }
            item.ref = newRef.trim()
            if (item.units != null) {
                val effRate = (newRate ?: item.rate ?: 1.0).takeIf { it > 0.0 } ?: 1.0
                val unitSign = if ((item.units ?: 0.0) < 0.0) -1.0 else 1.0
                val newUnits = round2(newAmountAbs) * unitSign
                val newBase = round2(newAmountAbs * effRate)
                item.units = newUnits
                item.rate = effRate
                item.cost = newBase
                item.amount = newBase * sign
            } else {
                item.amount = round2(newAmountAbs) * sign
            }
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    fun deleteCashTxn(target: CashTransaction): String? {
        val ok = updateInternal { st ->
            val idx = st.cash.indexOfFirst { it === target }
                .takeIf { it >= 0 }
                ?: st.cash.indexOfFirst {
                    it.boxId == target.boxId &&
                        it.date == target.date &&
                        it.type == target.type &&
                        it.ref == target.ref &&
                        it.amount == target.amount &&
                        it.currency == target.currency &&
                        it.vid == target.vid &&
                        it.invoiceId == target.invoiceId
                }
            if (idx >= 0) st.cash.removeAt(idx)
        }
        return if (ok) null else lastLicenseBlockMsg
    }

    // ===== Seller Branch System (#accountBranches & #controlPage, data.js lines 1068-1611 + ui.js 282-298) =====
    data class SellerDayRow(
        val date: String,
        val qty: Double,
        val buy: Double,
        val exp: Double
    )

    data class SellerTransferResult(
        val transfer: BranchTransfer,
        val dayRows: List<SellerDayRow>,
        val oldTotal: Double,
        val oldPrice: Double,
        val newPrice: Double,
        val rentRada: Double,
        val rentShip: Double,
        val weeklySale: Double,
        val exchange: Double,
        val newTotal: Double,
        val totalExpenses: Double,
        val diff: Double,
        val label: String,
        val qty: Double,
        val gap: Double
    )

    data class SellerControlAmount(
        val amount: Double,
        val isDebit: Boolean,
        val title: String,
        val note: String
    )

    fun copiedGroupsFor(s: YafaceStore, customer: Account): List<DayGroup> {
        val cid = customer.id.toString()
        return s.dayGroups.filter { cid in it.accountIds }
    }

    fun itemExpenseUnitsPerPiece(s: YafaceStore, itemId: Long): Double =
        (s.items.find { it.id == itemId }?.expenseUnitsPerPiece ?: 1.0).let { if (it > 0.0) it else 1.0 }

    fun effectiveExpenseQty(s: YafaceStore, itemId: Long, qty: Double): Double =
        qty / itemExpenseUnitsPerPiece(s, itemId)

    fun dayEffectiveBoughtQty(s: YafaceStore, dayId: Long): Double =
        s.purchases.filter { it.wh == dayId }.sumOf { effectiveExpenseQty(s, it.itemId, it.qty) }

    fun dayExpensePerEffectiveUnit(s: YafaceStore, dayId: Long): Double {
        val effBought = dayEffectiveBoughtQty(s, dayId)
        val spent = s.expenseInvoices.filter { it.dayId == dayId }.sumOf { it.total }
        return if (effBought > 0.0) spent / effBought else 0.0
    }

    data class DayExpenseItemBreakdown(
        val itemId: Long,
        val itemName: String,
        val physicalQty: Double,
        val unitsPerPiece: Double,
        val effectiveQty: Double,
        val expensePerPhysicalUnit: Double,
        val totalExpenseShare: Double
    )

    data class DayExpenseBreakdown(
        val physicalQty: Double,
        val effectiveQty: Double,
        val existingExpense: Double,
        val extraExpense: Double,
        val totalExpense: Double,
        val expensePerEffectiveUnit: Double,
        val items: List<DayExpenseItemBreakdown>
    )

    fun dayExpenseBreakdown(
        s: YafaceStore,
        dayId: Long,
        extraExpense: Double = 0.0
    ): DayExpenseBreakdown {
        val dayPurchases = s.purchases.filter { it.wh == dayId }
        val grouped = linkedMapOf<Long, Double>()
        dayPurchases.forEach { p ->
            grouped[p.itemId] = (grouped[p.itemId] ?: 0.0) + p.qty
        }
        val existingExpense = round2(s.expenseInvoices.filter { it.dayId == dayId }.sumOf { it.total })
        val totalExpense = round2(existingExpense + extraExpense)
        val physicalQty = round2(grouped.values.sum())
        val effectiveQtyRaw = grouped.entries.sumOf { (itemId, qty) ->
            effectiveExpenseQty(s, itemId, qty)
        }
        val expensePerEffectiveUnit = if (effectiveQtyRaw > 0.0) totalExpense / effectiveQtyRaw else 0.0
        val items = grouped.entries.map { (itemId, qty) ->
            val ratio = itemExpenseUnitsPerPiece(s, itemId)
            val eff = effectiveExpenseQty(s, itemId, qty)
            val itemName = s.items.find { it.id == itemId }?.name ?: "—"
            val perPhysical = if (ratio > 0.0) expensePerEffectiveUnit / ratio else 0.0
            DayExpenseItemBreakdown(
                itemId = itemId,
                itemName = itemName,
                physicalQty = round2(qty),
                unitsPerPiece = ratio,
                effectiveQty = round2(eff),
                expensePerPhysicalUnit = perPhysical,
                totalExpenseShare = round2(eff * expensePerEffectiveUnit)
            )
        }
        return DayExpenseBreakdown(
            physicalQty = physicalQty,
            effectiveQty = round2(effectiveQtyRaw),
            existingExpense = existingExpense,
            extraExpense = round2(extraExpense),
            totalExpense = totalExpense,
            expensePerEffectiveUnit = expensePerEffectiveUnit,
            items = items
        )
    }

    fun effectiveExpenseQtyForSellerInGroup(s: YafaceStore, customer: Account, group: DayGroup): Double {
        val manualQty = customer.dayInvoices
            .filter { (group.start.isBlank() || it.date >= group.start) && (group.end.isBlank() || it.date <= group.end) }
            .sumOf { it.qty }
        val distEffQty = s.warehouses
            .filter { it.groupId == group.id }
            .sumOf { w ->
                s.sales
                    .filter { it.warehouse == w.id && it.customerId == customer.id }
                    .sumOf { sale -> sale.items.sumOf { line -> effectiveExpenseQty(s, line.itemId, line.qty) } }
            }
        return round2(manualQty + distEffQty)
    }

    fun sellerDayInvoicesIn(s: YafaceStore, customer: Account, group: DayGroup): List<SellerDayRow> {
        val manual = customer.dayInvoices
            .filter { (group.start.isBlank() || it.date >= group.start) && (group.end.isBlank() || it.date <= group.end) }
            .map { SellerDayRow(it.date, it.qty, it.buy, it.exp) }

        val dist = s.warehouses
            .filter { it.groupId == group.id }
            .mapNotNull { w ->
                val expPerEffUnit = dayExpensePerEffectiveUnit(s, w.id)
                var qtySum = 0.0
                var effQtySum = 0.0
                var buySum = 0.0
                s.sales.filter { it.warehouse == w.id && it.customerId == customer.id }.forEach { sale ->
                    sale.items.forEach { x ->
                        var q = 0.0
                        var v = 0.0
                        x.lotAllocations.forEach { a ->
                            val p = s.purchases.find { it.id == a.purchaseId }
                            if (p != null) {
                                q += a.qty
                                v += a.qty * p.cost
                            }
                        }
                        qtySum += x.qty
                        effQtySum += effectiveExpenseQty(s, x.itemId, x.qty)
                        buySum += v + kotlin.math.max(0.0, x.qty - q) * x.cost
                    }
                }
                if (qtySum > 0.0) {
                    val expShare = effQtySum * expPerEffUnit
                    SellerDayRow(w.date, round2(qtySum), round2(buySum), round2(expShare))
                } else null
            }

        return (manual + dist).sortedBy { it.date }
    }

    fun calcSellerTransfer(s: YafaceStore, customer: Account, group: DayGroup): SellerTransferResult {
        val t = customer.transfers[group.id] ?: BranchTransfer()
        val rows = sellerDayInvoicesIn(s, customer, group)
        val byDate = linkedMapOf<String, SellerDayRow>()
        rows.forEach { r ->
            val cur = byDate[r.date]
            byDate[r.date] = if (cur == null) r else SellerDayRow(
                r.date,
                round2(cur.qty + r.qty),
                round2(cur.buy + r.buy),
                round2(cur.exp + r.exp)
            )
        }
        if (group.start.isNotBlank() && group.end.isNotBlank()) {
            try {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                val startD = sdf.parse(group.start)
                val endD = sdf.parse(group.end)
                if (startD != null && endD != null && !startD.after(endD)) {
                    val cal = java.util.Calendar.getInstance()
                    cal.time = startD
                    var guard = 0
                    while (!cal.time.after(endD) && guard < 400) {
                        val key = sdf.format(cal.time)
                        if (!byDate.containsKey(key)) byDate[key] = SellerDayRow(key, 0.0, 0.0, 0.0)
                        cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
                        guard++
                    }
                }
            } catch (_: Exception) {
            }
        }
        val dayRows = byDate.values.sortedBy { it.date }
        val oldTotal = round2(dayRows.sumOf { it.buy + it.exp })
        val exchange = if (t.oldPrice > 0.0) kotlin.math.round((oldTotal / t.oldPrice) * 1_000_000.0) / 1_000_000.0 else 0.0
        val newTotal = round2(exchange * t.newPrice)
        val totalExpenses = round2(newTotal + t.rentRada + t.rentShip)
        val diff = round2(t.weeklySale - totalExpenses)
        val label = when {
            diff > 1e-6 -> "ربح"
            diff < -1e-6 -> "خسارة"
            else -> "متوازن"
        }
        val qty = round2(rows.sumOf { it.qty })
        val gap = round2(t.weeklySale - newTotal)
        return SellerTransferResult(
            transfer = t,
            dayRows = dayRows,
            oldTotal = oldTotal,
            oldPrice = t.oldPrice,
            newPrice = t.newPrice,
            rentRada = t.rentRada,
            rentShip = t.rentShip,
            weeklySale = t.weeklySale,
            exchange = exchange,
            newTotal = newTotal,
            totalExpenses = totalExpenses,
            diff = diff,
            label = label,
            qty = qty,
            gap = gap
        )
    }

    fun isSellerSalesTxn(t: AccountTxn): Boolean =
        t.kind == "sales" || t.type == "حوالات المبيعات" || t.type == "حوالة من الصندوق"

    fun isSellerControlTxn(t: AccountTxn, kind: String): Boolean = when (kind) {
        "sales" -> isSellerSalesTxn(t)
        "p1" -> t.kind == "p1" || (t.kind.isBlank() && t.type == "أرباح وسحوبات 1")
        "p2" -> t.kind == "p2" || (t.kind.isBlank() && t.type == "أرباح وسحوبات 2")
        else -> t.kind == kind
    }

    fun sellerControlBalance(customer: Account, kind: String): Double =
        round2(customer.transactions.filter { isSellerControlTxn(it, kind) }.sumOf { it.debit - it.credit })

    fun recomputeSellerSalesBalance(customer: Account) {
        customer.balance = sellerControlBalance(customer, "sales")
        var runSales = 0.0
        var runP1 = 0.0
        var runP2 = 0.0
        customer.transactions
            .withIndex()
            .sortedWith(compareBy({ it.value.date }, { it.index }))
            .forEach { (_, t) ->
                when {
                    isSellerSalesTxn(t) -> {
                        runSales = round2(runSales + t.debit - t.credit)
                        t.balance = runSales
                    }
                    isSellerControlTxn(t, "p1") -> {
                        runP1 = round2(runP1 + t.debit - t.credit)
                        t.balance = runP1
                    }
                    isSellerControlTxn(t, "p2") -> {
                        runP2 = round2(runP2 + t.debit - t.credit)
                        t.balance = runP2
                    }
                }
            }
    }

    private fun syncSellerTransferTransactions(st: YafaceStore, customer: Account, group: DayGroup) {
        val result = calcSellerTransfer(st, customer, group)
        val date = group.end.ifBlank { todayIso() }
        val salesId = "TR-SALES-${group.id}"
        val p1Id = "TR-P1-${group.id}"
        val p2Id = "TR-P2-${group.id}"

        // Clean up any legacy BR- entries for this group
        customer.transactions.removeAll { t ->
            t.groupId == group.id && t.id.startsWith("BR-") && t.kind in setOf("sales", "p1", "p2")
        }

        fun upsert(id: String, kind: String, type: String, note: String, debit: Double, credit: Double) {
            val existing = customer.transactions.find { it.id == id }
            if (debit <= 0.0 && credit <= 0.0) {
                customer.transactions.removeAll { it.id == id }
                customer.postedBranch.remove("${kind}_${group.id}")
                return
            }
            if (existing != null) {
                existing.date = date
                existing.type = type
                existing.note = note
                existing.debit = debit
                existing.credit = credit
                existing.ref = group.name
                existing.groupId = group.id
                existing.kind = kind
            } else {
                customer.transactions.add(
                    AccountTxn(
                        id = id,
                        date = date,
                        type = type,
                        note = note,
                        debit = debit,
                        credit = credit,
                        balance = 0.0,
                        ref = group.name,
                        groupId = group.id,
                        kind = kind
                    )
                )
            }
            customer.postedBranch["${kind}_${group.id}"] = true
        }

        val weeklySale = round2(result.weeklySale)
        if (weeklySale > 0.0) {
            upsert(salesId, "sales", "حوالات المبيعات", group.name, debit = 0.0, credit = weeklySale)
        } else {
            upsert(salesId, "sales", "حوالات المبيعات", group.name, debit = 0.0, credit = 0.0)
        }

        val half = round2(kotlin.math.abs(result.diff) / 2.0)
        // Profit is ONLY calculated and sent to p1 and p2 after recording the sale (weeklySale > 0.0)
        if (weeklySale > 0.0 && half > 0.0 && kotlin.math.abs(result.diff) > 1e-6) {
            val isProfit = result.diff > 0.0
            val d = if (isProfit) half else 0.0
            val cr = if (isProfit) 0.0 else half
            val note = "${group.name} (${if (isProfit) "ربح" else "خسارة"})"
            upsert(p1Id, "p1", "أرباح وسحوبات 1", note, debit = d, credit = cr)
            upsert(p2Id, "p2", "أرباح وسحوبات 2", note, debit = d, credit = cr)
        } else {
            upsert(p1Id, "p1", "أرباح وسحوبات 1", "", debit = 0.0, credit = 0.0)
            upsert(p2Id, "p2", "أرباح وسحوبات 2", "", debit = 0.0, credit = 0.0)
        }

        recomputeSellerSalesBalance(customer)
    }

    private fun removeSellerTransferTransactions(customer: Account, groupId: String) {
        val salesId = "TR-SALES-$groupId"
        val p1Id = "TR-P1-$groupId"
        val p2Id = "TR-P2-$groupId"
        customer.transactions.removeAll { t ->
            t.id == salesId || t.id == p1Id || t.id == p2Id ||
                (t.groupId == groupId && t.id.startsWith("BR-") && t.kind in setOf("sales", "p1", "p2"))
        }
        customer.postedBranch.remove("sales_$groupId")
        customer.postedBranch.remove("p1_$groupId")
        customer.postedBranch.remove("p2_$groupId")
        recomputeSellerSalesBalance(customer)
    }

    private fun syncAllSavedSellerTransfers(st: YafaceStore) {
        if (st.customers.isEmpty()) return
        val groupById = st.dayGroups.associateBy { it.id }
        st.customers.forEach { customer ->
            customer.transfers.keys.toList().forEach { gid ->
                val grp = groupById[gid] ?: return@forEach
                syncSellerTransferTransactions(st, customer, grp)
            }
        }
    }

    /**
     * Automatically copies account names from Seller Detail Accounts (st.customers)
     * into Daily Sellers (st.dailySellerAccounts) while keeping all Daily Sellers
     * weeks, entries, edits, and deletions completely separate.
     */
    private fun syncDailySellerAccountsFromCustomers(
        s: YafaceStore,
        onlyIds: Set<Long>? = null
    ): Boolean {
        var changed = false
        for (customer in s.customers) {
            if (onlyIds != null && customer.id !in onlyIds) continue
            val cleanName = customer.name.trim()
            if (cleanName.isBlank()) continue
            val dailyId = "dsa-cus-${customer.id}"
            val existingById = s.dailySellerAccounts.find { it.id == dailyId }
            if (existingById != null) {
                if (existingById.name != cleanName) {
                    existingById.name = cleanName
                    changed = true
                }
            } else if (s.dailySellerAccounts.none { it.name.trim() == cleanName }) {
                s.dailySellerAccounts.add(DailySellerAccount(id = dailyId, name = cleanName))
                changed = true
            }
        }
        return changed
    }

    /**
     * Automatically creates/updates two Profit Partner accounts per customer:
     *  - "ربح البياع لحساب: <name>" (partnerRole = "seller", mirrors p2)
     *  - "ربح المورد: لحساب <name>" (partnerRole = "supplier", mirrors p1)
     * Mirrors profit transactions (p1 / p2) deterministically using "SYNC-" IDs
     * without duplicating manual PP-C / PP-P transfers or touching manual entries.
     */
    private fun syncAutoProfitAccountsAndTxns(
        s: YafaceStore,
        forceCreateMissing: Boolean = false,
        customerIdsForCreate: Set<Long> = emptySet()
    ): Boolean {
        if (s.customers.isEmpty()) return false
        var changed = false

        fun ensureProfitSectionFolder(preferredId: String, targetName: String): String {
            val normTarget = normalizeQatTypeName(targetName)
            val existing = s.profitPartnerFolders.find {
                it.id == preferredId || normalizeQatTypeName(it.name) == normTarget
            }
            if (existing != null) return existing.id
            s.profitPartnerFolders.add(Folder(id = preferredId, name = targetName))
            changed = true
            return preferredId
        }

        var nextId = maxOf(
            System.currentTimeMillis(),
            (s.profitPartners.maxOfOrNull { it.id } ?: 0L) + 1L
        )

        data class AutoProfitSpec(
            val controlKind: String,
            val role: String,
            val targetName: String,
            val folderId: String,
            val folderName: String
        )

        for (customer in s.customers) {
            val cleanName = customer.name.trim()
            if (cleanName.isBlank()) continue

            val specs = listOf(
                AutoProfitSpec(
                    controlKind = "p2",
                    role = "seller",
                    targetName = "ربح البياع لحساب: $cleanName",
                    folderId = "pp-auto-seller",
                    folderName = "قسم البياع"
                ),
                AutoProfitSpec(
                    controlKind = "p1",
                    role = "supplier",
                    targetName = "ربح المورد: لحساب $cleanName",
                    folderId = "pp-auto-supplier",
                    folderName = "قسم المورد"
                )
            )

            for (spec in specs) {
                val sourceTxns = customer.transactions.filter { isSellerControlTxn(it, spec.controlKind) }
                var partner = s.profitPartners.find {
                    it.sourceCustomerId == customer.id && it.sourceControlKind == spec.controlKind
                }
                if (partner == null) {
                    val matchedExisting = s.profitPartners.find {
                        it.sourceCustomerId == 0L &&
                            it.partnerRole == spec.role &&
                            it.name.trim() == spec.targetName
                    }
                    if (matchedExisting != null) {
                        matchedExisting.sourceCustomerId = customer.id
                        matchedExisting.sourceControlKind = spec.controlKind
                        partner = matchedExisting
                        changed = true
                    }
                }
                if (partner == null) {
                    if (!forceCreateMissing && customer.id !in customerIdsForCreate && sourceTxns.isEmpty()) {
                        continue
                    }
                    val folderId = ensureProfitSectionFolder(spec.folderId, spec.folderName)
                    val created = Account(
                        id = nextId++,
                        name = spec.targetName,
                        phone = customer.phone,
                        folderId = folderId,
                        partnerRole = spec.role,
                        sourceCustomerId = customer.id,
                        sourceControlKind = spec.controlKind
                    )
                    s.profitPartners.add(created)
                    partner = created
                    changed = true
                } else {
                    if (partner.name != spec.targetName) {
                        partner.name = spec.targetName
                        changed = true
                    }
                    if (partner.partnerRole != spec.role) {
                        partner.partnerRole = spec.role
                        changed = true
                    }
                    if (partner.phone.isBlank() && customer.phone.isNotBlank()) {
                        partner.phone = customer.phone
                        changed = true
                    }
                    if (partner.folderId.isBlank() || s.profitPartnerFolders.none { it.id == partner.folderId }) {
                        partner.folderId = ensureProfitSectionFolder(spec.folderId, spec.folderName)
                        changed = true
                    }
                }

                val prefix = "SYNC-${spec.controlKind.uppercase()}-${customer.id}-"
                val prevSyncNet = round2(
                    partner.transactions.filter { it.id.startsWith(prefix) }.sumOf { it.debit - it.credit }
                )
                val activeSyncIds = mutableSetOf<String>()

                for (t in sourceTxns) {
                    if (t.groupId.isNotBlank()) {
                        val transfer = customer.transfers[t.groupId]
                        val sale = transfer?.weeklySale ?: 0.0
                        if (sale <= 0.0) {
                            // Do not mirror profit transactions to profit partners until sale is recorded
                            continue
                        }
                    }
                    if (t.id.startsWith("PP-C-")) {
                        val tsSuffix = t.id.removePrefix("PP-C-")
                        if (partner.transactions.any { it.id == "PP-P-$tsSuffix" }) {
                            continue
                        }
                    }
                    val syncId = "$prefix${t.id}"
                    activeSyncIds.add(syncId)
                    val targetType = if (spec.controlKind == "p1") {
                        "أرباح المورد (${t.type})"
                    } else {
                        "أرباح البياع (${t.type})"
                    }
                    val targetRef = "من تفصيل البياعين — $cleanName" +
                        if (t.ref.isNotBlank()) " (${t.ref})" else ""

                    val existing = partner.transactions.find { it.id == syncId }
                    if (existing != null) {
                        if (existing.date != t.date ||
                            existing.type != targetType ||
                            existing.note != t.note ||
                            kotlin.math.abs(existing.debit - t.debit) > 1e-6 ||
                            kotlin.math.abs(existing.credit - t.credit) > 1e-6 ||
                            existing.ref != targetRef ||
                            existing.receipt != t.receipt ||
                            existing.currency != t.currency ||
                            existing.units != t.units ||
                            existing.rate != t.rate ||
                            existing.groupId != t.groupId ||
                            existing.kind != spec.controlKind
                        ) {
                            existing.date = t.date
                            existing.type = targetType
                            existing.note = t.note
                            existing.debit = t.debit
                            existing.credit = t.credit
                            existing.ref = targetRef
                            existing.receipt = t.receipt
                            existing.currency = t.currency
                            existing.units = t.units
                            existing.rate = t.rate
                            existing.groupId = t.groupId
                            existing.kind = spec.controlKind
                            changed = true
                        }
                    } else {
                        partner.transactions.add(
                            AccountTxn(
                                id = syncId,
                                date = t.date,
                                type = targetType,
                                note = t.note,
                                debit = t.debit,
                                credit = t.credit,
                                balance = 0.0,
                                ref = targetRef,
                                groupId = t.groupId,
                                kind = spec.controlKind,
                                receipt = t.receipt,
                                currency = t.currency,
                                units = t.units,
                                rate = t.rate
                            )
                        )
                        changed = true
                    }
                }

                val removedStale = partner.transactions.removeAll {
                    it.id.startsWith(prefix) && it.id !in activeSyncIds
                }
                if (removedStale) changed = true

                val newSyncNet = round2(
                    partner.transactions.filter { it.id.startsWith(prefix) }.sumOf { it.debit - it.credit }
                )
                val deltaSync = round2(newSyncNet - prevSyncNet)
                if (kotlin.math.abs(deltaSync) > 1e-6) {
                    partner.balance = round2(partner.balance + deltaSync)
                    changed = true
                }
                recomputeLedger(partner)
            }
        }
        return changed
    }

    private fun migrateSellerLedgers(st: YafaceStore): Boolean {
        var changed = false
        val groupById = st.dayGroups.associateBy { it.id }
        st.customers.forEach { customer ->
            val oldBalance = customer.balance
            val oldTxnCount = customer.transactions.size
            // Tag opening balance transaction as sales so it stays included in main seller balance
            customer.transactions.forEach { t ->
                if (t.id == "OP" && t.kind.isBlank()) {
                    t.kind = "sales"
                    changed = true
                }
            }
            customer.transfers.keys.toList().forEach { gid ->
                val grp = groupById[gid] ?: return@forEach
                syncSellerTransferTransactions(st, customer, grp)
            }
            recomputeSellerSalesBalance(customer)
            if (kotlin.math.abs(customer.balance - oldBalance) > 1e-6 || customer.transactions.size != oldTxnCount) {
                changed = true
            }
        }
        return changed
    }

    /**
     * Reverts the erroneous one-shot inversion of seller sales transactions
     * if a store was previously saved with sellerSalesInverted = true.
     */
    private fun migrateRevertSellerSalesInversion(st: YafaceStore): Boolean {
        if (!st.settings.sellerSalesInverted) return false
        st.customers.forEach { customer ->
            customer.transactions.forEach { t ->
                if (isSellerSalesTxn(t)) {
                    val d = t.debit
                    t.debit = t.credit
                    t.credit = d
                }
            }
            recomputeSellerSalesBalance(customer)
        }
        st.settings.sellerSalesInverted = false
        return true
    }

    /**
     * Idempotent migration: updates legacy seller-to-cashbox receipt entries
     * ("استلام من البياع إلى الصرافة") from negative ("عليه") to positive ("له")
     * inside cashboxes, and updates their type/ref wording cleanly.
     */
    internal fun migrateSellerCashReceiptsToPositive(st: YafaceStore): Boolean {
        var changed = false
        st.cash.forEach { t ->
            val isLegacyRemit = t.type == "حوالة إلى بياع"
            val isNewRemit = t.type == "حوالة من بياع"
            val isCustomerToBoxTransfer = t.type.startsWith("تحويل من عميل:")
            if (!isLegacyRemit && !isNewRemit && !isCustomerToBoxTransfer) return@forEach

            if (isLegacyRemit) {
                t.type = "حوالة من بياع"
                changed = true
            }
            if (t.amount < 0.0) {
                t.amount = kotlin.math.abs(t.amount)
                changed = true
            }
            val u = t.units
            if (u != null && u < 0.0) {
                t.units = kotlin.math.abs(u)
                changed = true
            }
            if (t.ref.startsWith("حوالة إلى بياع ")) {
                t.ref = "حوالة من بياع " + t.ref.removePrefix("حوالة إلى بياع ")
                changed = true
            } else if (isCustomerToBoxTransfer && t.ref.startsWith("حوالة إلى ")) {
                t.ref = "حوالة من " + t.ref.removePrefix("حوالة إلى ")
                changed = true
            }
        }
        return changed
    }

    fun sellerControlAmount(kind: String, r: SellerTransferResult): SellerControlAmount {
        if (kind == "sales") {
            // Transfer from inside seller account ("تحويل الشراء") decreases balance ("عليكم").
            return SellerControlAmount(round2(r.weeklySale), isDebit = false, title = "حوالات المبيعات", note = "عليكم")
        }
        val half = round2(kotlin.math.abs(r.diff) / 2.0)
        val title = if (kind == "p1") "أرباح وسحوبات 1" else "أرباح وسحوبات 2"
        return when {
            r.diff > 0.0 -> SellerControlAmount(half, isDebit = true, title = title, note = "لكم")
            r.diff < 0.0 -> SellerControlAmount(half, isDebit = false, title = title, note = "عليكم")
            else -> SellerControlAmount(0.0, isDebit = false, title = "", note = "")
        }
    }

    fun saveSellerTransferInputs(
        customerId: Long,
        groupId: String,
        oldPrice: Double,
        newPrice: Double,
        rentRada: Double,
        rentShip: Double,
        weeklySale: Double
    ) {
        update { st ->
            val c = st.customers.find { it.id == customerId } ?: return@update
            c.transfers[groupId] = BranchTransfer(
                oldPrice = oldPrice,
                newPrice = newPrice,
                rentRada = rentRada,
                rentShip = rentShip,
                weeklySale = weeklySale
            )
            val grp = st.dayGroups.find { it.id == groupId } ?: return@update
            syncSellerTransferTransactions(st, c, grp)
        }
    }

    /**
     * Applies [oldPrice] and [newPrice] to all [customerIds] for the given [groupId]
     * while preserving each seller's existing rentRada, rentShip, and weeklySale values.
     * Re-syncs seller transfer ledger transactions atomically.
     */
    fun applyExchangeRateToSellers(
        groupId: String,
        customerIds: Set<Long>,
        oldPrice: Double,
        newPrice: Double
    ): Int {
        if (groupId.isBlank() || customerIds.isEmpty() || oldPrice <= 0.0 || newPrice <= 0.0) return 0
        var updatedCount = 0
        update { st ->
            val grp = st.dayGroups.find { it.id == groupId } ?: return@update
            st.customers.forEach { c ->
                if (c.id !in customerIds) return@forEach
                val existing = c.transfers[groupId] ?: BranchTransfer()
                c.transfers[groupId] = BranchTransfer(
                    oldPrice = oldPrice,
                    newPrice = newPrice,
                    rentRada = existing.rentRada,
                    rentShip = existing.rentShip,
                    weeklySale = existing.weeklySale
                )
                syncSellerTransferTransactions(st, c, grp)
                updatedCount++
            }
        }
        return updatedCount
    }

    data class SellerSaudiCalcResult(
        val oldTotal: Double,
        val oldRate: Double,
        val totalSar: Double,
        val suppliedSar: Double,
        val sellerBuyRate: Double,
        val remainingSar: Double,
        val exchangeBuyRate: Double,
        val suppliedNewCost: Double,
        val remainingNewCost: Double,
        val totalNewCost: Double,
        val effectiveNewRate: Double
    )

    fun calcSellerSaudiSplit(
        oldTotal: Double,
        oldRate: Double,
        suppliedSar: Double,
        sellerBuyRate: Double,
        exchangeBuyRate: Double
    ): SellerSaudiCalcResult {
        val cleanOldTotal = oldTotal.coerceAtLeast(0.0)
        val cleanSupplied = suppliedSar.coerceAtLeast(0.0)
        val totalSar = if (oldRate > 0.0) cleanOldTotal / oldRate else 0.0
        val remainingSar = (totalSar - cleanSupplied).coerceAtLeast(0.0)
        val suppliedNewCost = cleanSupplied * sellerBuyRate.coerceAtLeast(0.0)
        val remainingNewCost = remainingSar * exchangeBuyRate.coerceAtLeast(0.0)
        val totalNewCost = suppliedNewCost + remainingNewCost
        val weightTotal = cleanSupplied + remainingSar
        val effectiveNewRate = if (totalSar > 0.0 && weightTotal > 0.0) totalNewCost / weightTotal else 0.0
        return SellerSaudiCalcResult(
            oldTotal = cleanOldTotal,
            oldRate = oldRate,
            totalSar = totalSar,
            suppliedSar = cleanSupplied,
            sellerBuyRate = sellerBuyRate,
            remainingSar = remainingSar,
            exchangeBuyRate = exchangeBuyRate,
            suppliedNewCost = suppliedNewCost,
            remainingNewCost = remainingNewCost,
            totalNewCost = totalNewCost,
            effectiveNewRate = effectiveNewRate
        )
    }

    /**
     * Saves separate per-seller Saudi purchase invoices and sends each seller's
     * oldPrice & weighted effectiveNewRate to that seller's week transfer ledger.
     */
    fun saveAndSendSellerSaudiInvoices(invoices: List<SellerSaudiPurchaseInvoice>): Int {
        if (invoices.isEmpty()) return 0
        var count = 0
        update { st ->
            invoices.forEach { inv ->
                val grp = st.dayGroups.find { it.id == inv.groupId } ?: return@forEach
                val seller = st.customers.find { it.id == inv.sellerId } ?: return@forEach
                st.sellerSaudiInvoices.removeAll { it.groupId == inv.groupId && it.sellerId == inv.sellerId }
                st.sellerSaudiInvoices.add(0, inv)
                val existing = seller.transfers[grp.id] ?: BranchTransfer()
                val roundedNewRate = kotlin.math.round(inv.effectiveNewRate * 1000.0) / 1000.0
                seller.transfers[grp.id] = BranchTransfer(
                    oldPrice = inv.oldRate,
                    newPrice = roundedNewRate,
                    rentRada = existing.rentRada,
                    rentShip = existing.rentShip,
                    weeklySale = existing.weeklySale
                )
                syncSellerTransferTransactions(st, seller, grp)
                count++
            }
        }
        return count
    }

    fun deleteSellerSaudiInvoice(invoiceId: String) {
        update { st ->
            st.sellerSaudiInvoices.find { it.id == invoiceId }?.let { TrashManager.recordSellerSaudiInvoice(st, it) }
            st.sellerSaudiInvoices.removeAll { it.id == invoiceId }
        }
    }

    fun postSellerControl(customerId: Long, kind: String, groupId: String): String? {
        val cur = _store.value
        val c = cur.customers.find { it.id == customerId } ?: return "الحساب غير موجود"
        val g = cur.dayGroups.find { it.id == groupId } ?: return "المجموعة غير موجودة"
        val key = "${kind}_$groupId"
        if (c.postedBranch[key] == true) return "تم الترحيل مسبقاً"
        val amt = sellerControlAmount(kind, calcSellerTransfer(cur, c, g))
        if (amt.amount <= 0.0) return "لا يوجد مبلغ للترحيل"
        update { st ->
            val target = st.customers.find { it.id == customerId } ?: return@update
            val grp = st.dayGroups.find { it.id == groupId } ?: return@update
            syncSellerTransferTransactions(st, target, grp)
        }
        return null
    }

    fun postAllPendingSellerControl(customerId: Long, kind: String): Int {
        val cur = _store.value
        val c = cur.customers.find { it.id == customerId } ?: return 0
        val pendingGroups = copiedGroupsFor(cur, c).filter { g ->
            c.postedBranch["${kind}_${g.id}"] != true &&
                sellerControlAmount(kind, calcSellerTransfer(cur, c, g)).amount > 0.0
        }
        var count = 0
        pendingGroups.forEach { g ->
            if (postSellerControl(customerId, kind, g.id) == null) count++
        }
        return count
    }

    fun addManualSellerDayInvoice(customerId: Long, groupId: String, date: String, qty: Double, buy: Double, exp: Double): String? {
        val cur = _store.value
        val g = cur.dayGroups.find { it.id == groupId } ?: return "المجموعة غير موجودة"
        if (date.isBlank()) return "اختر التاريخ"
        if ((g.start.isNotBlank() && date < g.start) || (g.end.isNotBlank() && date > g.end)) return "التاريخ خارج نطاق المجموعة"
        if (qty <= 0.0) return "أدخل عدد الحبة"
        if (buy < 0.0) return "أدخل سعر الشراء"
        update { st ->
            val c = st.customers.find { it.id == customerId } ?: return@update
            c.dayInvoices.add(DayInvoice("BI-${System.currentTimeMillis()}", date, qty, buy, exp.coerceAtLeast(0.0)))
        }
        return null
    }

    /**
     * Internal transfer between sales remittances ("حوالات المبيعات") and seller profit/withdrawals ("قسم البياع").
     * Records +amount ("لكم") in sales (updates main seller balance) and -amount ("عليكم") in p2 (honorary).
     */
    fun paySellerProfitToSales(
        customerId: Long,
        amount: Double,
        note: String,
        date: String = todayIso()
    ): String? {
        val cleanAmt = round2(amount)
        if (cleanAmt <= 0.0) return "أدخل مبلغاً صحيحاً أكبر من صفر"
        val cleanDate = date.ifBlank { todayIso() }
        val desc = note.trim().ifBlank { "تسديد من الأرباح للبياع" }
        var err: String? = null
        update { st ->
            val c = st.customers.find { it.id == customerId }
            if (c == null) {
                err = "الحساب غير موجود"
                return@update
            }
            val ts = System.currentTimeMillis().toString().takeLast(6)
            val newYemeni = accountKindCurrency(st, "customer")
            // 1. حوالات المبيعات -> لكم (debit +) — updates main seller balance
            c.transactions.add(
                AccountTxn(
                    id = "PTS-S-$ts",
                    date = cleanDate,
                    type = "تسديد من الأرباح للبياع",
                    note = desc,
                    debit = cleanAmt,
                    credit = 0.0,
                    balance = 0.0,
                    ref = "تحويل من قسم الأرباح (لكم)",
                    kind = "sales",
                    currency = newYemeni
                )
            )
            // 2. الأرباح والسحوبات قسم البياع -> عليكم (credit -) — honorary on p2
            c.transactions.add(
                AccountTxn(
                    id = "PTS-P-$ts",
                    date = cleanDate,
                    type = "تسديد من الأرباح للبياع",
                    note = desc,
                    debit = 0.0,
                    credit = cleanAmt,
                    balance = 0.0,
                    ref = "تحويل إلى حوالات المبيعات (عليكم)",
                    kind = "p2",
                    currency = newYemeni
                )
            )
            recomputeSellerSalesBalance(c)
        }
        return err
    }

    /**
     * Records a payment from an account in "حسابات الأرباح والسحوبات للمورد والبياع" (`profitPartners`)
     * into a seller's "حوالات المبيعات" (`sales`) ledger.
     *
     * - Selected partner account (`profitPartners`): credit ("عليكم / عليه", -amount)
     * - Seller's `sales` ledger: debit ("لكم", +amount) and recomputes main seller balance
     */
    fun paySellerFromProfitPartnerAccount(
        customerId: Long,
        partnerAccountId: Long,
        amount: Double,
        note: String,
        date: String = todayIso()
    ): String? {
        val cleanAmt = round2(amount)
        if (cleanAmt <= 0.0) return "أدخل مبلغاً صحيحاً أكبر من صفر"
        val cleanDate = date.ifBlank { todayIso() }
        val desc = note.trim().ifBlank { "تسديد من حسابات الأرباح والسحوبات" }
        var err: String? = null
        update { st ->
            val customer = st.customers.find { it.id == customerId }
            if (customer == null) {
                err = "حساب البياع غير موجود"
                return@update
            }
            val partner = st.profitPartners.find { it.id == partnerAccountId }
            if (partner == null) {
                err = "اختر الحساب المطلوب أولاً"
                return@update
            }
            val ts = System.currentTimeMillis()
            val newYemeni = accountKindCurrency(st, "customer")
            // 1. حسابات الأرباح والسحوبات للمورد والبياع -> عليكم (credit -)
            partner.balance = round2(partner.balance - cleanAmt)
            partner.transactions.add(
                AccountTxn(
                    id = "SFP-P-$ts",
                    date = cleanDate,
                    type = "تسديد لحوالات المبيعات",
                    note = desc,
                    debit = 0.0,
                    credit = cleanAmt,
                    balance = partner.balance,
                    ref = "حوالات المبيعات — ${customer.name}",
                    currency = accountKindCurrency(st, "profitPartner")
                )
            )
            // 2. حوالات المبيعات -> لكم (debit +) — updates main seller balance
            customer.transactions.add(
                AccountTxn(
                    id = "SFP-S-$ts",
                    date = cleanDate,
                    type = "تسديد من حسابات الأرباح",
                    note = desc,
                    debit = cleanAmt,
                    credit = 0.0,
                    balance = 0.0,
                    ref = "من ${partner.name} (لكم)",
                    kind = "sales",
                    currency = newYemeni
                )
            )
            recomputeSellerSalesBalance(customer)
        }
        return err
    }

    /**
     * Records a settlement/payment from a seller's "حوالات المبيعات" (`sales`) ledger
     * to a rent owner account (`rentOwners`).
     *
     * - Selected rent owner account (`rentOwners`): credit ("عليكم / عليه", -amount)
     * - Seller's `sales` ledger: debit ("لكم", +amount) and recomputes main seller balance
     */
    fun paySellerSalesToRentAccount(
        customerId: Long,
        rentOwnerId: Long,
        amount: Double,
        note: String,
        date: String = todayIso()
    ): String? {
        val cleanAmt = round2(amount)
        if (cleanAmt <= 0.0) return "أدخل مبلغاً صحيحاً أكبر من صفر"
        val cleanDate = date.ifBlank { todayIso() }
        val desc = note.trim().ifBlank { "تسديد إلى حساب إجارات" }
        var err: String? = null
        update { st ->
            val customer = st.customers.find { it.id == customerId }
            if (customer == null) {
                err = "حساب البياع غير موجود"
                return@update
            }
            val rentOwner = st.rentOwners.find { it.id == rentOwnerId }
            if (rentOwner == null) {
                err = "اختر حساب الإيجار أولاً"
                return@update
            }
            val ts = System.currentTimeMillis()
            val newYemeni = accountKindCurrency(st, "customer")
            // 1. حساب الإجارات -> عليكم (credit -)
            rentOwner.balance = round2(rentOwner.balance - cleanAmt)
            rentOwner.transactions.add(
                AccountTxn(
                    id = "STR-R-$ts",
                    date = cleanDate,
                    type = "تسديد لحوالات المبيعات",
                    note = desc,
                    debit = 0.0,
                    credit = cleanAmt,
                    balance = rentOwner.balance,
                    ref = "حوالات المبيعات — ${customer.name}",
                    currency = accountKindCurrency(st, "rentOwner")
                )
            )
            recomputeLedger(rentOwner)

            // 2. حوالات المبيعات -> لكم (debit +) — updates main seller balance
            customer.transactions.add(
                AccountTxn(
                    id = "STR-S-$ts",
                    date = cleanDate,
                    type = "تسديد إلى حساب إجارات",
                    note = desc,
                    debit = cleanAmt,
                    credit = 0.0,
                    balance = 0.0,
                    ref = "إلى ${rentOwner.name} (لكم)",
                    kind = "sales",
                    currency = newYemeni
                )
            )
            recomputeSellerSalesBalance(customer)
        }
        return err
    }

    fun clearSellerTransferInputs(customerId: Long, groupId: String) {
        update { st ->
            st.customers.find { it.id == customerId }?.let { c ->
                c.transfers.remove(groupId)
                removeSellerTransferTransactions(c, groupId)
            }
        }
    }

    // ===== Rent Distribution ("معاملة خرج للحسابات") =====
    data class RentCandidate(
        val customer: Account,
        val qty: Double
    )

    data class RentDistributionRow(
        val customerId: Long,
        val name: String,
        val qty: Double,
        val amount: Double
    )

    private fun dmySlash(iso: String): String {
        val parts = iso.split("-")
        return if (parts.size == 3 && parts[0].length == 4) "${parts[2]}/${parts[1]}/${parts[0]}" else iso.ifBlank { "—" }
    }

    fun dayGroupRangeLabel(g: DayGroup): String {
        val start = if (g.start.isNotBlank()) dmySlash(g.start) else "بداية مفتوحة"
        val end = if (g.end.isNotBlank()) dmySlash(g.end) else "نهاية مفتوحة"
        return "$start ← $end"
    }

    fun rentCustomersFor(s: YafaceStore, group: DayGroup): List<RentCandidate> {
        return s.customers
            .filter { c -> copiedGroupsFor(s, c).any { it.id == group.id } }
            .map { c -> RentCandidate(c, effectiveExpenseQtyForSellerInGroup(s, c, group)) }
    }

    fun calcRentAllocations(
        s: YafaceStore,
        group: DayGroup,
        total: Double,
        selectedCustomerIds: Set<Long>
    ): List<RentDistributionRow> {
        val cleanTotal = round2(total)
        if (cleanTotal <= 0.0) return emptyList()
        val eligible = rentCustomersFor(s, group)
            .filter { it.customer.id in selectedCustomerIds && it.qty > 0.0 }
        val totalQty = eligible.sumOf { it.qty }
        if (totalQty <= 0.0) return emptyList()

        var used = 0.0
        val rows = eligible.map { cand ->
            val share = round2(cleanTotal * cand.qty / totalQty)
            used += share
            RentDistributionRow(
                customerId = cand.customer.id,
                name = cand.customer.name,
                qty = cand.qty,
                amount = share
            )
        }.toMutableList()

        val diff = round2(cleanTotal - used)
        if (diff != 0.0 && rows.isNotEmpty()) {
            val maxIdx = rows.indices.maxByOrNull { rows[it].amount } ?: 0
            val big = rows[maxIdx]
            rows[maxIdx] = big.copy(amount = round2(big.amount + diff))
        }
        return rows
    }

    fun saveRentDistribution(
        rentOwnerId: Long,
        groupId: String,
        rentType: String,
        total: Double,
        selectedCustomerIds: Set<Long>
    ): String? {
        val cur = _store.value
        val g = cur.dayGroups.find { it.id == groupId } ?: return "اختر المجموعة"
        if (cur.rentOwners.none { it.id == rentOwnerId }) return "افتح حساب الإيجار أولاً"
        val cleanTotal = round2(total)
        if (cleanTotal <= 0.0) return "أدخل المبلغ الكلي"
        val previewRows = calcRentAllocations(cur, g, cleanTotal, selectedCustomerIds)
        if (previewRows.isEmpty()) return "حدد حساباً واحداً على الأقل بكمية حبات"

        val field = if (rentType == "rada") "rada" else "ship"
        val txnType = if (field == "rada") "رداع ← القهوه" else "القهوه ← مكان بيع"
        val txnDate = g.end.ifBlank { todayIso() }
        val detailNote = formatRentTxnDetail(field, g.start, g.end)

        update { st ->
            val grp = st.dayGroups.find { it.id == groupId } ?: return@update
            val acc = st.rentOwners.find { it.id == rentOwnerId } ?: return@update
            val rows = calcRentAllocations(st, grp, cleanTotal, selectedCustomerIds)
            if (rows.isEmpty()) return@update

            rows.forEach { r ->
                val cu = st.customers.find { it.id == r.customerId } ?: return@forEach
                val tr = cu.transfers.getOrPut(grp.id) { BranchTransfer() }
                if (field == "rada") {
                    tr.rentRada = round2(tr.rentRada + r.amount)
                } else {
                    tr.rentShip = round2(tr.rentShip + r.amount)
                }
            }

            acc.balance = round2(acc.balance + cleanTotal)
            acc.transactions.add(
                AccountTxn(
                    id = "RE-${System.currentTimeMillis()}",
                    date = txnDate,
                    type = txnType,
                    note = detailNote,
                    debit = cleanTotal,
                    credit = 0.0,
                    balance = acc.balance,
                    groupId = grp.id,
                    field = field,
                    currency = accountKindCurrency(st, "rentOwner").ifBlank { "يمني جديد" },
                    allocations = rows.map {
                        RentAllocation(
                            customerId = it.customerId,
                            qty = it.qty,
                            amount = it.amount
                        )
                    }.toMutableList()
                )
            )
        }
        return null
    }

    // ===== Profit Partner Accounts Transfer ("ارسال الارباح الى حسابات المورد والبياع") =====
    fun quickAddProfitPartner(
        name: String,
        phone: String = "",
        folderId: String? = null,
        partnerRole: String = ""
    ): Long? {
        val cleanName = name.trim()
        val cleanFolderId = folderId?.trim().orEmpty()
        if (cleanName.isBlank() || cleanFolderId.isBlank()) return null
        var createdId: Long? = null
        update { st ->
            if (st.profitPartnerFolders.none { it.id == cleanFolderId }) return@update
            val nextId = maxOf(
                System.currentTimeMillis(),
                (st.profitPartners.maxOfOrNull { it.id } ?: 0L) + 1L
            )
            st.profitPartners.add(
                Account(
                    id = nextId,
                    name = cleanName,
                    phone = phone.trim(),
                    balance = 0.0,
                    folderId = cleanFolderId,
                    partnerRole = partnerRole
                )
            )
            createdId = nextId
        }
        return createdId
    }

    fun quickAddCashbox(name: String, scope: String): Long? {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return null
        var createdId: Long? = null
        update { st ->
            val nextId = maxOf(
                System.currentTimeMillis(),
                (st.cashboxes.maxOfOrNull { it.id } ?: 0L) + 1L
            )
            st.cashboxes.add(Cashbox(id = nextId, name = cleanName, opening = 0.0, scope = scope))
            createdId = nextId
        }
        return createdId
    }

    fun quickAddAccount(
        kind: String,
        name: String,
        phone: String = "",
        folderId: String? = null,
        partnerRole: String = ""
    ): Long? {
        val cleanName = name.trim()
        val cleanFolderId = folderId?.trim().orEmpty()
        if (cleanName.isBlank() || cleanFolderId.isBlank()) return null
        val accKind = if (kind == "expense") "expenseOwner" else kind
        if (accKind == "profitPartner") return quickAddProfitPartner(cleanName, phone, cleanFolderId, partnerRole)
        var createdId: Long? = null
        update { st ->
            val folders = folderList(st, accKind)
            if (folders.none { it.id == cleanFolderId }) return@update
            val list = accountList(st, accKind)
            val nextId = maxOf(
                System.currentTimeMillis(),
                (list.maxOfOrNull { it.id } ?: 0L) + 1L
            )
            list.add(
                Account(
                    id = nextId,
                    name = cleanName,
                    phone = phone.trim(),
                    balance = 0.0,
                    folderId = cleanFolderId
                )
            )
            createdId = nextId
        }
        return createdId
    }

    /**
     * Posts a two-sided transfer between a seller's profit/withdrawals ledger ("p1" or "p2")
     * and a selected account in "حسابات الارباح للمورد والبياع" (`profitPartners`).
     *
     * When [isFor] == true ("له"):
     *  - Profit section (`p1`/`p2`) gets debit ("له / لكم", +baseAmount)
     *  - Partner account (`profitPartners`) gets credit ("عليه / عليكم", -baseAmount)
     *
     * When [isFor] == false ("عليه"):
     *  - Profit section (`p1`/`p2`) gets credit ("عليه / عليكم", -baseAmount)
     *  - Partner account (`profitPartners`) gets debit ("له / لكم", +baseAmount)
     */
    fun sendProfitToPartnerAccount(
        customerId: Long,
        controlKind: String,
        partnerAccountId: Long,
        amount: Double,
        currencyName: String,
        rate: Double,
        note: String,
        isFor: Boolean,
        date: String = todayIso(),
        receipt: String? = null
    ): String? {
        if (controlKind != "p1" && controlKind != "p2") return "قسم الأرباح غير صالح"
        val cur = _store.value
        val baseCur = accountKindCurrency(cur, "profitPartner")
        val effectiveCur = currencyName.ifBlank { baseCur }
        val cleanRate = if (effectiveCur == baseCur) 1.0 else rate
        if (amount <= 0.0) return "أدخل مبلغاً صحيحاً أكبر من صفر"
        if (effectiveCur != baseCur && cleanRate <= 0.0) return "أدخل سعر الصرف"
        val baseAmount = round2(amount * cleanRate)
        if (baseAmount <= 0.0) return "تحقق من المبلغ"
        if (cur.customers.none { it.id == customerId }) return "حساب البياع غير موجود"
        if (cur.profitPartners.none { it.id == partnerAccountId }) return "اختر حساب الأرباح أولاً"

        val cleanDate = date.ifBlank { todayIso() }
        val sectionTitle = if (controlKind == "p1") "قسم المورد" else "قسم البياع"
        val baseDesc = note.trim().ifBlank { "تحويل أرباح $sectionTitle" }
        val fxSuffix = if (effectiveCur != baseCur) " (${fmt(amount)} $effectiveCur × ${fmt(cleanRate)})" else ""
        val fullNote = baseDesc + fxSuffix
        val txnType = if (isFor) "تحويل أرباح (له)" else "تحويل أرباح (عليه)"

        update { st ->
            val customer = st.customers.find { it.id == customerId } ?: return@update
            val partner = st.profitPartners.find { it.id == partnerAccountId } ?: return@update
            val ts = System.currentTimeMillis()

            val profitDebit = if (isFor) baseAmount else 0.0
            val profitCredit = if (isFor) 0.0 else baseAmount
            val partnerDebit = if (isFor) 0.0 else baseAmount
            val partnerCredit = if (isFor) baseAmount else 0.0

            val isFx = !matchesCashCurrency(effectiveCur, baseCur, st.currencies) &&
                (kotlin.math.abs(cleanRate - 1.0) > 1e-6 || canonicalCurrencyKey(effectiveCur) !in setOf("yer_old", "yer_new"))
            val customerRefNote = formatCashVoucherRef(
                isReceipt = isFor,
                partyName = partner.name,
                amount = amount,
                currency = effectiveCur,
                rate = if (isFx) cleanRate else null,
                extraNote = baseDesc
            )
            val partnerRefNote = formatCashVoucherRef(
                isReceipt = !isFor,
                partyName = customer.name,
                amount = amount,
                currency = effectiveCur,
                rate = if (isFx) cleanRate else null,
                extraNote = baseDesc
            )
            // Profit/withdrawals sections (p1/p2) stay honorary on the seller's main balance (which reflects only sales remittances).
            customer.transactions.add(
                AccountTxn(
                    id = "PP-C-$ts",
                    date = cleanDate,
                    type = txnType,
                    note = customerRefNote,
                    debit = profitDebit,
                    credit = profitCredit,
                    balance = 0.0,
                    ref = "مع ${partner.name}",
                    kind = controlKind,
                    receipt = receipt,
                    currency = effectiveCur,
                    units = if (isFx) amount else null,
                    rate = if (isFx) cleanRate else null
                )
            )
            recomputeSellerSalesBalance(customer)

            partner.balance = round2(partner.balance + partnerDebit - partnerCredit)
            partner.transactions.add(
                AccountTxn(
                    id = "PP-P-$ts",
                    date = cleanDate,
                    type = txnType,
                    note = partnerRefNote,
                    debit = partnerDebit,
                    credit = partnerCredit,
                    balance = partner.balance,
                    ref = "$sectionTitle — ${customer.name}",
                    receipt = receipt,
                    currency = effectiveCur,
                    units = if (isFx) amount else null,
                    rate = if (isFx) cleanRate else null
                )
            )
        }
        return null
    }

    // ===== Recycle Bin (سلة المحذوفات) Actions =====
    fun restoreTrashItem(trashId: Long): String? {
        var errorMsg: String? = null
        update { st ->
            val entry = st.trashItems.find { it.id == trashId } ?: run {
                errorMsg = "العنصر غير موجود في سلة المحذوفات"
                return@update
            }
            val err = TrashManager.restoreEntry(st, entry)
            if (err != null) {
                errorMsg = err
            } else {
                st.trashItems.removeAll { it.id == trashId }
            }
        }
        return errorMsg
    }

    fun deleteTrashItemForever(trashId: Long) {
        update { st ->
            st.trashItems.removeAll { it.id == trashId }
        }
    }

    fun emptyTrashSection(sectionKey: String) {
        update { st ->
            st.trashItems.removeAll { TrashManager.effectiveSection(it) == sectionKey }
        }
    }

    fun emptyAllTrash() {
        update { st ->
            st.trashItems.clear()
        }
    }
}
