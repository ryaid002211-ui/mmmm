package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.Account
import com.example.data.Folder
import com.example.data.ItemGroup
import com.example.data.StoreItem
import com.example.data.StoreRepository
import com.example.data.isMainFolderName
import com.example.data.toEnglishDigits
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.themeHeaderBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SetupStep(
    val number: Int,
    val ordinalLabel: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: ImageVector
) {
    SELLERS(
        number = 1,
        ordinalLabel = "أولاً",
        title = "أنشئ حسابات البياعين",
        shortTitle = "البياعين",
        subtitle = "أضف أسماء البياعين الذين تتعامل معهم لتسجيل الحوالات والتفاصيل اليومية.",
        icon = Icons.Rounded.Groups
    ),
    SUPPLIERS(
        number = 2,
        ordinalLabel = "ثانياً",
        title = "أنشئ حسابات الرعية",
        shortTitle = "الرعية",
        subtitle = "أضف حسابات الرعية لمتابعة الشراء والمدفوعات والأرصدة.",
        icon = Icons.Rounded.LocalShipping
    ),
    RENT_ACCOUNTS(
        number = 3,
        ordinalLabel = "ثالثاً",
        title = "أنشئ حسابات الإجارات جديد",
        shortTitle = "الإجارات",
        subtitle = "أضف حسابات الإجارات الجديدة لتنظيم التوزيع والمصروفات المرتبطة بها.",
        icon = Icons.Rounded.ReceiptLong
    ),
    EXPENSE_OWNERS(
        number = 4,
        ordinalLabel = "رابعاً",
        title = "أنشئ حسابات المخروجات",
        shortTitle = "المخروجات",
        subtitle = "أضف حسابات العمال والمواد والمخروجات اليومية لتسجيلها بسهولة.",
        icon = Icons.Rounded.Payments
    ),
    VISIBLE_QAT_TYPES(
        number = 5,
        ordinalLabel = "خامساً",
        title = "تفعيل الشروات التي تتعامل بها",
        shortTitle = "الشروات",
        subtitle = "جميع الشروات ظاهرة ومتوقفة افتراضياً — فعّل فقط الأنواع التي تتعامل بها لتظهر في المشتريات والمبيعات والتحويلات والبياعين اليوميين.",
        icon = Icons.Rounded.Eco
    )
}

@Composable
fun SetupWizardScreen(
    onFinish: () -> Unit,
    toastMsg: String? = null
) {
    val store by StoreRepository.store.collectAsState()
    val steps = SetupStep.entries
    val initialIncompleteIdx = remember {
        steps.indexOfFirst { step ->
            when (step) {
                SetupStep.SELLERS -> store.customers.isEmpty()
                SetupStep.SUPPLIERS -> store.suppliers.isEmpty()
                SetupStep.RENT_ACCOUNTS -> store.rentOwners.isEmpty()
                SetupStep.EXPENSE_OWNERS -> store.expenseOwners.isEmpty()
                SetupStep.VISIBLE_QAT_TYPES -> {
                    val types = StoreRepository.allQatTypeNamesForSettings(store)
                    types.isNotEmpty() && types.none { StoreRepository.isQatTypeVisible(store.settings, it) }
                }
            }
        }.takeIf { it >= 0 } ?: 0
    }
    var stepIndex by remember { mutableIntStateOf(initialIncompleteIdx) }
    var guidanceMessage by remember { mutableStateOf<String?>(null) }
    var qatDefaultHiddenApplied by rememberSaveable { mutableStateOf(false) }
    var autoAdvancing by remember { mutableStateOf(false) }

    var accountSubStage by remember(stepIndex) { mutableIntStateOf(0) }
    var accountNameInput by remember(stepIndex) { mutableStateOf("") }
    var accountPhoneInput by remember(stepIndex) { mutableStateOf("") }
    var accountFolderId by remember(stepIndex) { mutableStateOf("") }
    var showAccountPopup by remember(stepIndex) { mutableStateOf(true) }
    val accountScrollState = rememberScrollState()

    val coroutineScope = rememberCoroutineScope()
    val currentStep = steps[stepIndex]

    val allQatTypes = remember(store.itemGroups, store.dailySellerTypes) {
        StoreRepository.allQatTypeNamesForSettings(store)
    }

    LaunchedEffect(Unit) {
        if (!qatDefaultHiddenApplied && !store.settings.setupWizardCompleted) {
            qatDefaultHiddenApplied = true
            if (store.settings.hiddenQatTypes.isEmpty() ||
                (allQatTypes.isNotEmpty() && allQatTypes.all { StoreRepository.isQatTypeVisible(store.settings, it) })
            ) {
                StoreRepository.setAllQatTypesVisible(false)
            }
        }
    }

    fun stepMissingMessage(step: SetupStep): String? = when (step) {
        SetupStep.SELLERS ->
            if (store.customers.isEmpty()) "أضف حساب بياع واحد على الأقل للمتابعة" else null
        SetupStep.SUPPLIERS ->
            if (store.suppliers.isEmpty()) "أضف حساب رعية واحد على الأقل للمتابعة" else null
        SetupStep.RENT_ACCOUNTS ->
            if (store.rentOwners.isEmpty()) "أضف حساب إجارات واحد على الأقل للمتابعة" else null
        SetupStep.EXPENSE_OWNERS ->
            if (store.expenseOwners.isEmpty()) "أضف حساب مخروجات واحد على الأقل للمتابعة" else null
        SetupStep.VISIBLE_QAT_TYPES ->
            if (allQatTypes.isNotEmpty() && allQatTypes.none { StoreRepository.isQatTypeVisible(store.settings, it) }) {
                "فعّل نوع شروة واحد على الأقل للمتابعة"
            } else null
    }

    val progress by animateFloatAsState(
        targetValue = (stepIndex + 1).toFloat() / steps.size.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "setup_progress"
    )

    BackHandler {
        if (stepIndex > 0) stepIndex--
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .testTag("setup_wizard_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top themed header with step progress
                Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeHeaderBrush())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "الخطوة ${currentStep.number} من ${steps.size}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "إلزامي",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "الإعداد التعليمي السريع",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = when (currentStep) {
                                    SetupStep.VISIBLE_QAT_TYPES -> "اختر أسماء الشروات التي تتعامل بها وفعّلها من القائمة أدناه."
                                    else -> "أدخل اسم الحساب، ثم حدد المكان، ثم رقم الهاتف."
                                },
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )

                         Row(
                             modifier = Modifier.fillMaxWidth(),
                             verticalAlignment = Alignment.CenterVertically,
                             horizontalArrangement = Arrangement.spacedBy(8.dp)
                         ) {
                             Box(
                                 modifier = Modifier
                                     .size(36.dp)
                                     .clip(RoundedCornerShape(10.dp))
                                     .background(Color.White.copy(alpha = 0.22f)),
                                 contentAlignment = Alignment.Center
                             ) {
                                 Icon(
                                     imageVector = currentStep.icon,
                                     contentDescription = null,
                                     tint = Color.White,
                                     modifier = Modifier.size(20.dp)
                                 )
                             }
                             Text(
                                 text = currentStep.title,
                                 color = Color.White,
                                 fontSize = 16.sp,
                                 fontWeight = FontWeight.ExtraBold,
                                 maxLines = 1,
                                 overflow = TextOverflow.Ellipsis
                             )
                         }
                     }

                    // Step content area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        AnimatedContent(
                            targetState = stepIndex,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -it / 6 * dir })
                                    .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 6 * dir })
                            },
                            label = "setup_step_content"
                        ) { idx ->
                            val step = steps[idx]
                            when (step) {
                                SetupStep.SELLERS, SetupStep.SUPPLIERS, SetupStep.RENT_ACCOUNTS, SetupStep.EXPENSE_OWNERS -> {
                                    val kind = when (step) {
                                        SetupStep.SELLERS -> "customer"
                                        SetupStep.SUPPLIERS -> "supplier"
                                        SetupStep.RENT_ACCOUNTS -> "rentOwner"
                                        SetupStep.EXPENSE_OWNERS -> "expenseOwner"
                                        else -> "customer"
                                    }
                                    val accounts = when (step) {
                                        SetupStep.SELLERS -> store.customers
                                        SetupStep.SUPPLIERS -> store.suppliers
                                        SetupStep.RENT_ACCOUNTS -> store.rentOwners
                                        SetupStep.EXPENSE_OWNERS -> store.expenseOwners
                                        else -> store.customers
                                    }
                                    val folders = when (step) {
                                        SetupStep.SELLERS -> store.customerFolders
                                        SetupStep.SUPPLIERS -> store.supplierFolders
                                        SetupStep.RENT_ACCOUNTS -> store.rentOwnerFolders
                                        SetupStep.EXPENSE_OWNERS -> store.expenseOwnerFolders
                                        else -> store.customerFolders
                                    }
                                    val placeholder = when (step) {
                                        SetupStep.SELLERS -> "مثال: محمد علي / بياع صنعاء"
                                        SetupStep.SUPPLIERS -> "مثال: مورد همدان / رعية"
                                        SetupStep.RENT_ACCOUNTS -> "مثال: إجارات رداع / شحن"
                                        SetupStep.EXPENSE_OWNERS -> "مثال: عمال المحل / خرج مواد"
                                        else -> ""
                                    }
                                    val emptyH = when (step) {
                                        SetupStep.SELLERS -> "لم يتم إضافة أي حساب بياع بعد"
                                        SetupStep.SUPPLIERS -> "لم يتم إضافة أي حساب مورد بعد"
                                        SetupStep.RENT_ACCOUNTS -> "لم يتم إضافة أي حساب إجارات بعد"
                                        SetupStep.EXPENSE_OWNERS -> "لم يتم إضافة أي حساب مخروجات بعد"
                                        else -> ""
                                    }
                                    AccountSetupStepContent(
                                        step = step,
                                        kind = kind,
                                        accounts = accounts,
                                        folders = folders,
                                        namePlaceholder = placeholder,
                                        emptyHint = emptyH,
                                        accountName = accountNameInput,
                                        onNameChange = { accountNameInput = it },
                                        accountPhone = accountPhoneInput,
                                        onPhoneChange = { accountPhoneInput = it },
                                        selectedFolderId = accountFolderId,
                                        onFolderSelected = { accountFolderId = it },
                                        subStage = accountSubStage,
                                        onSubStageChange = { accountSubStage = it },
                                        showPopup = showAccountPopup && idx == stepIndex,
                                        onShowPopupChange = { showAccountPopup = it },
                                        scrollState = accountScrollState,
                                        onShowGuidance = { guidanceMessage = it }
                                    )
                                }
                                SetupStep.VISIBLE_QAT_TYPES -> VisibleQatTypesSetupStepContent(
                                    step = step,
                                    store = store
                                )
                            }
                        }
                    }

                    // Bottom navigation bar
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (stepIndex > 0) {
                                    OutlinedButton(
                                        onClick = { stepIndex-- },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("setup_prev_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("السابق", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }

                                val isAccountStep = currentStep in listOf(
                                    SetupStep.SELLERS, SetupStep.SUPPLIERS, SetupStep.RENT_ACCOUNTS, SetupStep.EXPENSE_OWNERS
                                )
                                val isLast = stepIndex == steps.lastIndex
                                val orderedFoldersForBottom = remember(currentStep, store) {
                                    val fList = when (currentStep) {
                                        SetupStep.SELLERS -> store.customerFolders
                                        SetupStep.SUPPLIERS -> store.supplierFolders
                                        SetupStep.RENT_ACCOUNTS -> store.rentOwnerFolders
                                        SetupStep.EXPENSE_OWNERS -> store.expenseOwnerFolders
                                        else -> emptyList()
                                    }
                                    fList.filterNot { isMainFolderName(it.name) } + fList.filter { isMainFolderName(it.name) }
                                }

                                val currentAccountsCount = when (currentStep) {
                                    SetupStep.SELLERS -> store.customers.size
                                    SetupStep.SUPPLIERS -> store.suppliers.size
                                    SetupStep.RENT_ACCOUNTS -> store.rentOwners.size
                                    SetupStep.EXPENSE_OWNERS -> store.expenseOwners.size
                                    else -> 0
                                }

                                if (isAccountStep && currentAccountsCount > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            accountNameInput = ""
                                            accountPhoneInput = ""
                                            accountFolderId = ""
                                            accountSubStage = 0
                                            showAccountPopup = true
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("setup_another_account_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("حساب آخر", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (isAccountStep) {
                                            if (currentAccountsCount > 0) {
                                                if (isLast) onFinish() else stepIndex++
                                            } else {
                                                accountSubStage = 0
                                                showAccountPopup = true
                                            }
                                        } else {
                                            if (isLast) {
                                                val firstMissingIdx = steps.indices.firstOrNull { stepMissingMessage(steps[it]) != null }
                                                if (firstMissingIdx != null) {
                                                    stepIndex = firstMissingIdx
                                                    guidanceMessage = stepMissingMessage(steps[firstMissingIdx])
                                                } else {
                                                    onFinish()
                                                }
                                            } else {
                                                val missingMsg = stepMissingMessage(currentStep)
                                                if (missingMsg != null) {
                                                    guidanceMessage = missingMsg
                                                } else {
                                                    stepIndex++
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(if (isAccountStep && currentAccountsCount > 0) 1.25f else 1.35f)
                                        .heightIn(min = 48.dp)
                                        .testTag("setup_next_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isAccountStep && currentAccountsCount == 0 -> "إضافة حساب"
                                            isLast -> "إنهاء وبدء الاستخدام"
                                            else -> "التالي"
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = when {
                                            isAccountStep && currentAccountsCount == 0 -> Icons.Rounded.Add
                                            isLast -> Icons.Rounded.Check
                                            else -> Icons.AutoMirrored.Rounded.ArrowForward
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

            // Toast overlay
            if (!toastMsg.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shadowElevation = 8.dp
                    ) {
                        Text(
                            text = toastMsg,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            guidanceMessage?.let { msg ->
                SetupGuidanceDialog(
                    message = msg,
                    onDismiss = { guidanceMessage = null }
                )
            }
        }
    }
}

@Composable
private fun SetupGuidanceDialog(
    message: String,
    onDismiss: () -> Unit
) {
    val accent = Color(0xFFD97706)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("setup_guidance_dialog"),
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "تنبيه إرشادي",
                    tint = accent,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Text(
                text = "تنبيه إرشادي",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = message,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("setup_guidance_ok_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("حسناً", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
            }
        }
    )
}

@Composable
private fun StepIntroCard(
    step: SetupStep,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = step.icon,
                        contentDescription = step.title,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = step.ordinalLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = step.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = step.subtitle,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupFolderDropdownField(
    folders: List<Folder>,
    selectedFolderId: String,
    onFolderSelected: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    testTag: String
) {
    val selectedName = remember(folders, selectedFolderId) {
        folders.find { it.id == selectedFolderId }?.name.orEmpty()
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedName.ifBlank { "حدد المكان" },
            onValueChange = {},
            readOnly = true,
            label = { Text("حدد المكان *") },
            trailingIcon = {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "إغلاق قائمة الأماكن" else "فتح قائمة الأماكن",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(6.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedTextColor = if (selectedName.isBlank()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = if (selectedName.isBlank()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            folders.forEach { folder ->
                val isSelected = folder.id == selectedFolderId
                DropdownMenuItem(
                    text = {
                        Text(
                            text = folder.name,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onFolderSelected(folder.id)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun TopPopupDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.let { win ->
                win.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                val lp = win.attributes
                lp.y = 0
                lp.width = WindowManager.LayoutParams.MATCH_PARENT
                @Suppress("DEPRECATION")
                lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                win.attributes = lp
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, start = 18.dp, end = 18.dp, bottom = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            content()
        }
    }
}

@Composable
private fun AccountSetupStepContent(
    step: SetupStep,
    kind: String,
    accounts: List<Account>,
    folders: List<Folder>,
    namePlaceholder: String,
    emptyHint: String,
    accountName: String,
    onNameChange: (String) -> Unit,
    accountPhone: String,
    onPhoneChange: (String) -> Unit,
    selectedFolderId: String,
    onFolderSelected: (String) -> Unit,
    subStage: Int,
    onSubStageChange: (Int) -> Unit,
    showPopup: Boolean,
    onShowPopupChange: (Boolean) -> Unit,
    scrollState: ScrollState,
    onShowGuidance: (String) -> Unit
) {
    val orderedFolders = remember(folders) {
        folders.filterNot { isMainFolderName(it.name) } + folders.filter { isMainFolderName(it.name) }
    }
    val cardTitle = remember(step) {
        when (step) {
            SetupStep.SELLERS -> "إضافة حساب بياعين"
            SetupStep.SUPPLIERS -> "إضافة حساب رعية"
            SetupStep.RENT_ACCOUNTS -> "إضافة حساب إجارات"
            SetupStep.EXPENSE_OWNERS -> "إضافة حساب مخروجات"
            else -> step.title
        }
    }
    var folderExpanded by remember(step) { mutableStateOf(false) }
    val nameFocusRequester = remember(step) { FocusRequester() }
    val phoneFocusRequester = remember(step) { FocusRequester() }

    LaunchedEffect(showPopup) {
        if (showPopup) {
            delay(140)
            try {
                nameFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        } else {
            folderExpanded = false
        }
    }

    LaunchedEffect(subStage, showPopup) {
        if (showPopup) {
            when (subStage) {
                1 -> {
                    if (orderedFolders.isNotEmpty()) {
                        folderExpanded = true
                    }
                }
                2 -> {
                    folderExpanded = false
                    try {
                        phoneFocusRequester.requestFocus()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StepIntroCard(step) {
            Button(
                onClick = {
                    onNameChange("")
                    onPhoneChange("")
                    onFolderSelected("")
                    onSubStageChange(0)
                    onShowPopupChange(true)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("setup_open_account_popup_button_$kind"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(cardTitle, fontWeight = FontWeight.ExtraBold)
            }
        }

        AddedItemsCard(
            title = "الحسابات الحالية (${accounts.size})",
            emptyHint = emptyHint,
            emptyIcon = step.icon
        ) {
            if (accounts.isEmpty()) {
                Text(
                    text = emptyHint,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                accounts.forEach { acc ->
                    val canDelete = acc.balance == 0.0 &&
                        acc.transactions.isEmpty() &&
                        acc.dayInvoices.isEmpty() &&
                        acc.transfers.isEmpty()
                    val folderName = orderedFolders.find { it.id == acc.folderId }?.name
                    val sub = listOfNotNull(
                        folderName?.takeIf { it.isNotBlank() },
                        acc.phone.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").takeIf { it.isNotBlank() }
                    SetupRowItem(
                        icon = step.icon,
                        title = acc.name,
                        subtitle = sub,
                        onDelete = if (canDelete) {
                            {
                                StoreRepository.deleteAccount(kind, acc.id)
                                StoreRepository.showToast("تم حذف الحساب")
                            }
                        } else null
                    )
                }
            }
        }
    }

    if (showPopup) {
        TopPopupDialog(
            onDismissRequest = {
                folderExpanded = false
                onShowPopupChange(false)
                onSubStageChange(if (accounts.isNotEmpty()) 3 else 0)
            }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .testTag("setup_account_input_card_$kind"),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = cardTitle,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp)
                    )

                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { onNameChange(it.toEnglishDigits()) },
                        label = { Text("اسم الحساب *") },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = {
                            if (orderedFolders.isNotEmpty()) {
                                onSubStageChange(1)
                                folderExpanded = true
                            } else {
                                try {
                                    phoneFocusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                            }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester)
                            .testTag("setup_account_name_input_$kind")
                    )

                    if (orderedFolders.isNotEmpty()) {
                        SetupFolderDropdownField(
                            folders = orderedFolders,
                            selectedFolderId = selectedFolderId,
                            onFolderSelected = { id ->
                                onFolderSelected(id)
                                if (accountName.isNotBlank() && subStage < 2) {
                                    onSubStageChange(2)
                                }
                            },
                            expanded = folderExpanded,
                            onExpandedChange = { folderExpanded = it },
                            testTag = "setup_account_folder_picker_$kind"
                        )
                    } else {
                        Text(
                            text = "لا توجد أماكن متاحة حالياً — أضف مكاناً أولاً.",
                            color = RedDanger,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = accountPhone,
                        onValueChange = { onPhoneChange(it.toEnglishDigits()) },
                        label = { Text("رقم الهاتف") },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            if (accountName.isNotBlank() && selectedFolderId.isNotBlank()) {
                                onSubStageChange(2)
                            }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(phoneFocusRequester)
                            .testTag("setup_account_phone_input_$kind")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onNameChange("")
                                onPhoneChange("")
                                onFolderSelected("")
                                folderExpanded = false
                                onShowPopupChange(false)
                                onSubStageChange(if (accounts.isNotEmpty()) 3 else 0)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_card_cancel_account_button_$kind"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "إلغاء",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Button(
                            onClick = {
                                val cleanName = accountName.trim()
                                when {
                                    cleanName.isBlank() -> onShowGuidance("يرجى إدخال اسم الحساب أولاً.")
                                    selectedFolderId.isBlank() -> {
                                        if (orderedFolders.isEmpty()) {
                                            onShowGuidance("لا توجد أماكن متاحة حالياً — أضف مكاناً أولاً.")
                                        } else {
                                            onShowGuidance("يرجى تحديد المكان أولاً.")
                                            folderExpanded = true
                                        }
                                    }
                                    else -> {
                                        val created = StoreRepository.quickAddAccount(
                                            kind = kind,
                                            name = cleanName,
                                            phone = accountPhone.trim(),
                                            folderId = selectedFolderId
                                        )
                                        if (created != null) {
                                            StoreRepository.showToast("تمت إضافة الحساب: $cleanName")
                                            onNameChange("")
                                            onPhoneChange("")
                                            onFolderSelected("")
                                            folderExpanded = false
                                            onSubStageChange(3)
                                            onShowPopupChange(false)
                                        } else {
                                            onShowGuidance("تعذر إضافة الحساب، تأكد من اختيار المكان.")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_card_add_account_button_$kind"),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "إضافة",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisibleQatTypesSetupStepContent(
    step: SetupStep,
    store: com.example.data.YafaceStore
) {
    val allTypes = remember(store.itemGroups, store.dailySellerTypes) {
        StoreRepository.allQatTypeNamesForSettings(store)
    }
    val activeCount = allTypes.count { StoreRepository.isQatTypeVisible(store.settings, it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StepIntroCard(step) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أنواع الشروات المتاحة",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$activeCount من ${allTypes.size} مفعّلة",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (allTypes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            StoreRepository.setAllQatTypesVisible(true)
                            StoreRepository.showToast("تم تفعيل جميع الشروات")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("setup_qat_enable_all"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("تفعيل الكل", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            StoreRepository.setAllQatTypesVisible(false)
                            StoreRepository.showToast("تم إيقاف جميع الشروات")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("setup_qat_disable_all"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("إيقاف الكل", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AddedItemsCard(
            title = "أسماء الشروات (${allTypes.size})",
            emptyHint = "لا توجد شروات مضافة حالياً",
            emptyIcon = step.icon
        ) {
            if (allTypes.isEmpty()) {
                Text(
                    text = "لا توجد أنواع شروات مسجلة حالياً.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            } else {
                allTypes.forEachIndexed { idx, typeName ->
                    val isEnabled = StoreRepository.isQatTypeVisible(store.settings, typeName)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val next = !isEnabled
                                StoreRepository.setQatTypeVisible(typeName, next)
                                StoreRepository.showToast(if (next) "تم تفعيل: $typeName" else "تم إيقاف: $typeName")
                            }
                            .testTag("setup_qat_type_row_$idx"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isEnabled) {
                            GreenSuccess.copy(alpha = 0.06f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isEnabled) GreenSuccess.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Eco,
                                    contentDescription = typeName,
                                    tint = if (isEnabled) GreenSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = typeName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isEnabled) "مفعّلة" else "متوقفة",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isEnabled) GreenSuccess else RedDanger
                                    )
                                }
                            }
                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { checked ->
                                    StoreRepository.setQatTypeVisible(typeName, checked)
                                    StoreRepository.showToast(if (checked) "تم تفعيل: $typeName" else "تم إيقاف: $typeName")
                                },
                                modifier = Modifier.testTag("setup_qat_type_switch_$idx")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddedItemsCard(
    title: String,
    emptyHint: String,
    emptyIcon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            content()
        }
    }
}

@Composable
private fun SetupRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onDelete: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف",
                        tint = RedDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

