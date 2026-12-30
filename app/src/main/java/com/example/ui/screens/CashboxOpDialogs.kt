package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.ui.LpSheetItem
import com.example.ui.ModalActionDialog

/**
 * Action sheet for choosing which remittance type to launch from a cashbox.
 * All full voucher operations now live in full-screen pages:
 * RemitScreen.kt and CashboxOpScreens.kt.
 */
@Composable
fun HawalaChoiceDialog(
    onSelectKind: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalActionDialog(
        title = "حوالة",
        items = listOf(
            LpSheetItem("🧾", "تسديد مصروف") { onSelectKind("expense") },
            LpSheetItem("🏠", "تسديد اجارات خرج") { onSelectKind("rentOwner") },
            LpSheetItem("🏭", "تسديد مورد") { onSelectKind("supplier") }
        ),
        onDismiss = onDismiss
    )
}
