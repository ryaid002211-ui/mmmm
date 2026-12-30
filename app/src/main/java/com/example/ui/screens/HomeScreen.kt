package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreRepository
import com.example.ui.theme.LocalDesignStyleSpec
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.contrastingBorderColor

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    onOpenRemit: (String) -> Unit,
    onOpenXfer: () -> Unit,
    onOpenRentDistribute: () -> Unit,
    onOpenReceiveFromProfit: () -> Unit = {},
    onOpenSendProfit: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Quick Actions Grid (2 rows × 3 columns, strictly equal height per row regardless of font)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var payMenuExpanded by remember { mutableStateOf(false) }
            var sendMenuExpanded by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton("اسم الشروات", Modifier.weight(1f).fillMaxHeight().testTag("quick_items")) {
                    onNavigate("items")
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    QuickActionButton(
                        text = "ارسال",
                        modifier = Modifier.fillMaxSize().testTag("quick_send_menu"),
                        showDropdownArrow = true
                    ) {
                        sendMenuExpanded = true
                    }
                    DropdownMenu(
                        expanded = sendMenuExpanded,
                        onDismissRequest = { sendMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_send_supplier_profit"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "ارسال الارباح قسم المورد من تفصيل البياعين الي حسابات الارباح",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                sendMenuExpanded = false
                                onOpenSendProfit("p1")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_send_seller_profit"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "ارسال الارباح قسم البياع من تفاصيل البياعين الي حساب الارباح للبياع",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                sendMenuExpanded = false
                                onOpenSendProfit("p2")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_send_profit_withdraw_seller"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "ارسال سحب ارباح علئ البياع من الصرافه",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                sendMenuExpanded = false
                                onOpenRemit("profitPartnerSeller")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_send_profit_withdraw_supplier"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "ارسال سحب ارباح علئ المورد من الصرافه",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                sendMenuExpanded = false
                                onOpenRemit("profitPartnerSupplier")
                            }
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    QuickActionButton(
                        text = "تسديد",
                        modifier = Modifier.fillMaxSize().testTag("quick_pay_menu"),
                        showDropdownArrow = true
                    ) {
                        payMenuExpanded = true
                    }
                    DropdownMenu(
                        expanded = payMenuExpanded,
                        onDismissRequest = { payMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_pay_rent_from_customer"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "تسديد الاجارات الجديدة من حساب بياع الئ صاحب النقل",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                payMenuExpanded = false
                                onNavigate("rentDistribute")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_pay_supplier_from_cashbox"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "تسديد الرعوي من البرقه",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                payMenuExpanded = false
                                onOpenRemit("supplier")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_pay_rent_from_cashbox"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "تسديد السرعات من سرعه الئ صاحب الانقاذ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                payMenuExpanded = false
                                onOpenRemit("rentOwner")
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_pay_expense_from_cashbox"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "تسديد المخارجات من تسديده الئ حسابات العمال تضامن",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                payMenuExpanded = false
                                onOpenRemit("expense")
                            }
                        )
                    }
                }
            }
            var receiveMenuExpanded by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton("الاسابيع", Modifier.weight(1f).fillMaxHeight().testTag("quick_days")) {
                    onNavigate("warehouses")
                }
                QuickActionButton("تفصيل البياع اليومي", Modifier.weight(1f).fillMaxHeight().testTag("quick_daily_sellers")) {
                    onNavigate("dailySellers")
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    QuickActionButton(
                        text = "استلام",
                        modifier = Modifier.fillMaxSize().testTag("quick_receive_menu"),
                        showDropdownArrow = true
                    ) {
                        receiveMenuExpanded = true
                    }
                    DropdownMenu(
                        expanded = receiveMenuExpanded,
                        onDismissRequest = { receiveMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_receive_customer"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "استلام بيع اسبوعي من البياع الي الصرافه",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                receiveMenuExpanded = false
                                onOpenRemit("customer")
                            }
                        )
                        DropdownMenuItem(
                            modifier = Modifier.heightIn(min = 52.dp).testTag("quick_receive_from_profit"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = {
                                Text(
                                    text = "تسجيل بيع اسبوعي سحب علئ البياع",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            },
                            onClick = {
                                receiveMenuExpanded = false
                                onOpenReceiveFromProfit()
                            }
                        )
                    }
                }
            }
        }

        // Row 1: الشرائ من الرعيه | تقسيم الخرج قديم
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeLauncherCard(
                title = "الشرائ من الرعيه",
                icon = Icons.Rounded.Agriculture,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("launcher_purchases"),
                onClick = { onNavigate("purchases") }
            )
            HomeLauncherCard(
                title = "تقسيم الخرج قديم",
                icon = Icons.Rounded.Calculate,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("launcher_expenseInvoice"),
                onClick = { onNavigate("expenseInvoice") }
            )
        }

        // Row 2: موزع القات | تقسيم خرج الاجارات جديد
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeLauncherCard(
                title = "موزع القات",
                icon = Icons.Rounded.Eco,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("launcher_pos"),
                onClick = { onNavigate("pos") }
            )
            HomeLauncherCard(
                title = "تقسيم خرج الاجارات جديد",
                icon = Icons.Rounded.ReceiptLong,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("quick_rent_distribute"),
                onClick = onOpenRentDistribute
            )
        }

        // Row 3: Full-width Accounts Hub card
        HomeLauncherCard(
            title = "الحسابات",
            subtitle = "حسابات البياعين والرعية والمصروفات والإجارات",
            icon = Icons.Rounded.Groups,
            modifier = Modifier.fillMaxWidth().testTag("launcher_accountsHub"),
            minHeight = 112.dp,
            onClick = { onNavigate("accountsHub") }
        )

        // Row 4: Unified الصرافات للتوريد والسحب card
        HomeLauncherCard(
            title = "الصرافات للتوريد والسحب",
            subtitle = "الاستلام والتسديد",
            icon = Icons.Rounded.ArrowDownward,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("launcher_cashboxes_unified"),
            minHeight = 112.dp,
            onClick = { onNavigate("cashboxesSouth") }
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun QuickActionButton(
    text: String,
    modifier: Modifier = Modifier,
    showDropdownArrow: Boolean = false,
    onClick: () -> Unit
) {
    val style = LocalDesignStyleSpec.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimaryText = if (primary.luminance() > 0.65f) TextPrimaryLight else Color.White
    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.cornerRadius.coerceAtMost(18.dp)),
        color = primary,
        border = BorderStroke(
            width = style.borderWidth.coerceAtLeast(1.dp),
            color = contrastingBorderColor(MaterialTheme.colorScheme.background, alpha = 0.78f)
        ),
        shadowElevation = style.elevation
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                color = onPrimaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = LocalTextStyle.current.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
            if (showDropdownArrow) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = onPrimaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeLauncherCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    minHeight: Dp = 124.dp,
    onClick: () -> Unit
) {
    val style = LocalDesignStyleSpec.current
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier
            .heightIn(min = minHeight)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.cornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(style.borderWidth.coerceAtLeast(1.2.dp), borderColor),
        shadowElevation = style.elevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // Vector icon inside fixed 50.dp badge — keeps fixed shape & color regardless of designStyle
            Surface(
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = LocalTextStyle.current.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                    }
                }
            }
        }
    }
}
