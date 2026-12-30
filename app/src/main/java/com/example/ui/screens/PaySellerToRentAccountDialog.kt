package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import kotlin.math.abs

private val RentDialogHeaderColor = Color(0xFF0F766E)
private val RentDialogRed = Color(0xFFB91C1C)
private val RentDialogGreen = Color(0xFF15803D)
private val RentDialogAmber = Color(0xFFB45309)

/**
 * Dialog to record a settlement from a seller's sales transfers to a rent owner account.
 *
 * 1. Select Location (المكان) from rentOwnerFolders
 * 2. Select Rent Account (حساب الإجارات) from rentOwners in that location
 * 3. Enter Amount (المبلغ)
 * 4. Enter Statement (البيان)
 * 5. Select Date (التاريخ)
 * 6. Save -> records عليكم (−) on the rent account and لكم (+) in seller's `sales` transfers.
 */
@Composable
fun PaySellerToRentAccountDialog(
    customer: Account? = null,
    store: YafaceStore,
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    val rentBaseCur = StoreRepository.accountKindCurrency(store, "rentOwner")
    val orderedFolders = remember(store.rentOwnerFolders) {
        val nonMain = store.rentOwnerFolders.filterNot { isMainFolderName(it.name) }
        val main = store.rentOwnerFolders.filter { isMainFolderName(it.name) }
        nonMain + main
    }

    var selectedSellerId by remember(customer?.id, store.customers) {
        mutableStateOf(customer?.id)
    }
    var sellerMenuOpen by remember { mutableStateOf(false) }

    var selectedFolderId by remember(store.rentOwnerFolders) { mutableStateOf<String?>(null) }
    var folderMenuOpen by remember { mutableStateOf(false) }

    var selectedRentOwnerId by remember(selectedFolderId, store.rentOwners) { mutableStateOf<Long?>(null) }
    var rentOwnerMenuOpen by remember { mutableStateOf(false) }

    var amountStr by remember { mutableStateOf("") }
    var noteStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(todayIso()) }
    var showCalculator by remember { mutableStateOf(false) }

    val effectiveCustomer = customer ?: store.customers.find { it.id == selectedSellerId }
    val selectedFolder = orderedFolders.find { it.id == selectedFolderId }
    val folderAccounts = remember(store.rentOwners, selectedFolderId) {
        if (selectedFolderId == null) emptyList()
        else store.rentOwners.filter { it.folderId == selectedFolderId }
    }
    val selectedRentOwner = folderAccounts.find { it.id == selectedRentOwnerId }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 500.dp)
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RentDialogHeaderColor)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "تسديد إلى حساب إجارات",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = effectiveCustomer?.let { "حوالات المبيعات — ${it.name}" } ?: "حوالات المبيعات",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Accounting effect hint
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF0FDFA),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "• يسجّل على حساب الإجارات (عليكم −)",
                                fontSize = 12.sp,
                                color = RentDialogRed,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = "• يسجّل لكم (+) في حوالات المبيعات للبياع",
                                fontSize = 12.sp,
                                color = RentDialogGreen,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp
                            )
                        }
                    }

                    // 0. Seller selector when opened without pre-selected customer
                    if (customer == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "تحديد البياع (حوالات المبيعات) *",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { sellerMenuOpen = true }
                                        .testTag("sales_rent_seller_picker"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.2.dp, Color(0xFF64748B))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = effectiveCustomer?.name ?: "اختر البياع",
                                            fontSize = 14.5.sp,
                                            fontWeight = if (effectiveCustomer != null) FontWeight.Bold else FontWeight.Medium,
                                            color = if (effectiveCustomer != null) Color(0xFF0F172A) else Color(0xFF64748B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "فتح قائمة البياعين",
                                            tint = Color(0xFF475569)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = sellerMenuOpen,
                                    onDismissRequest = { sellerMenuOpen = false }
                                ) {
                                    store.customers.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c.name, fontWeight = FontWeight.SemiBold) },
                                            onClick = {
                                                selectedSellerId = c.id
                                                sellerMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1. Folder selector (اختيار المكان)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "اختيار المكان *",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { folderMenuOpen = true }
                                    .testTag("sales_rent_folder_picker"),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.2.dp, if (selectedFolder != null) RentDialogHeaderColor else Color(0xFF64748B))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = selectedFolder?.name ?: "اختر المكان",
                                        fontSize = 14.5.sp,
                                        fontWeight = if (selectedFolder != null) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selectedFolder != null) Color(0xFF0F172A) else Color(0xFF64748B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "فتح قائمة الأماكن",
                                        tint = Color(0xFF475569)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = folderMenuOpen,
                                onDismissRequest = { folderMenuOpen = false }
                            ) {
                                if (orderedFolders.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("لا توجد أماكن") },
                                        onClick = { folderMenuOpen = false }
                                    )
                                } else {
                                    orderedFolders.forEach { folder ->
                                        val count = store.rentOwners.count { it.folderId == folder.id }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${folder.name} ($count)",
                                                    fontWeight = if (folder.id == selectedFolderId) FontWeight.ExtraBold else FontWeight.SemiBold
                                                )
                                            },
                                            onClick = {
                                                selectedFolderId = folder.id
                                                selectedRentOwnerId = null
                                                folderMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Account selector (تحديد الحساب)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "تحديد الحساب (حساب الإجارات) *",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            val enabled = selectedFolderId != null
                            val placeholderText = when {
                                selectedFolderId == null -> "حدد المكان أولاً"
                                folderAccounts.isEmpty() -> "لا توجد حسابات في هذا المكان"
                                else -> "اختر الحساب"
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = enabled) { rentOwnerMenuOpen = true }
                                    .testTag("sales_rent_account_picker"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (enabled) Color.White else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.2.dp,
                                    when {
                                        !enabled -> Color(0xFFCBD5E1)
                                        selectedRentOwner != null -> RentDialogHeaderColor
                                        else -> Color(0xFF64748B)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = selectedRentOwner?.name ?: placeholderText,
                                        fontSize = 14.5.sp,
                                        fontWeight = if (selectedRentOwner != null) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            selectedRentOwner != null -> Color(0xFF0F172A)
                                            !enabled -> Color(0xFF94A3B8)
                                            else -> Color(0xFF64748B)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "فتح قائمة الحسابات",
                                        tint = if (enabled) Color(0xFF475569) else Color(0xFF94A3B8)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = rentOwnerMenuOpen,
                                onDismissRequest = { rentOwnerMenuOpen = false }
                            ) {
                                if (folderAccounts.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("لا توجد حسابات في هذا المكان") },
                                        onClick = { rentOwnerMenuOpen = false }
                                    )
                                } else {
                                    folderAccounts.forEach { acc ->
                                        val balLabel = when {
                                            acc.balance > 0.0 -> "لكم: ${StoreRepository.fmtAmount(acc.balance, rentBaseCur)}"
                                            acc.balance < 0.0 -> "عليكم: ${StoreRepository.fmtAmount(abs(acc.balance), rentBaseCur)}"
                                            else -> "متزن"
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(acc.name, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        text = balLabel,
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF64748B)
                                                    )
                                                }
                                            },
                                            onClick = {
                                                selectedRentOwnerId = acc.id
                                                rentOwnerMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected rent account balance banner
                    if (selectedRentOwner != null) {
                        val balText = when {
                            selectedRentOwner.balance > 0.0 -> "الرصيد الحالي لكم: ${StoreRepository.fmtAmount(selectedRentOwner.balance, rentBaseCur)}"
                            selectedRentOwner.balance < 0.0 -> "الرصيد الحالي عليكم: ${StoreRepository.fmtAmount(abs(selectedRentOwner.balance), rentBaseCur)}"
                            else -> "الرصيد الحالي: ${StoreRepository.fmtAmount(0.0, rentBaseCur)}"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RentDialogAmber)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = balText,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 3. Amount + Calculator button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it.toEnglishDigits() },
                            label = { Text("المبلغ *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sales_rent_amount_input")
                        )
                        IconButton(
                            onClick = { showCalculator = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sales_rent_calc_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "آلة حاسبة",
                                tint = RentDialogHeaderColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // 4. Note / Description (ادخل البيان)
                    OutlinedTextField(
                        value = noteStr,
                        onValueChange = { noteStr = it.toEnglishDigits() },
                        label = { Text("ادخل البيان") },
                        placeholder = { Text("تسديد إلى حساب إجارات") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sales_rent_note_input")
                    )

                    // 5. Date (التاريخ)
                    VoucherDatePickerField(
                        label = "التاريخ",
                        dateIso = dateStr,
                        onDateSelected = { dateStr = it },
                        useCreamStyle = false,
                        testTag = "sales_rent_date"
                    )

                    Spacer(Modifier.height(4.dp))

                    // Action Buttons (حفظ / إلغاء)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val targetCustomer = effectiveCustomer
                                if (targetCustomer == null) {
                                    StoreRepository.showToast("حدد البياع أولاً")
                                    return@Button
                                }
                                if (selectedFolderId == null) {
                                    StoreRepository.showToast("حدد المكان أولاً")
                                    return@Button
                                }
                                val targetRentId = selectedRentOwnerId
                                if (targetRentId == null) {
                                    StoreRepository.showToast("حدد حساب الإجارات أولاً")
                                    return@Button
                                }
                                val amt = amountStr.toDoubleOrNull() ?: 0.0
                                val err = StoreRepository.paySellerSalesToRentAccount(
                                    customerId = targetCustomer.id,
                                    rentOwnerId = targetRentId,
                                    amount = amt,
                                    note = noteStr,
                                    date = dateStr
                                )
                                if (err != null) {
                                    StoreRepository.showToast(err)
                                } else {
                                    onSaved()
                                    onDismiss()
                                    StoreRepository.showToast("تم الحفظ: عليكم على حساب الإجارات ولكم في حوالات المبيعات")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RentDialogHeaderColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("sales_rent_save_btn")
                        ) {
                            Text(
                                text = "حفظ",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, RentDialogHeaderColor),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("sales_rent_cancel_btn")
                        ) {
                            Text(
                                text = "إلغاء",
                                color = RentDialogHeaderColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCalculator) {
        SimpleAmountCalculatorDialog(
            initial = amountStr,
            onApply = { computed ->
                amountStr = computed
                showCalculator = false
            },
            onDismiss = { showCalculator = false }
        )
    }
}
