package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.viewmodel.AdminDashboardData
import java.util.UUID

internal enum class AdminSection(val labelAr: String, val icon: ImageVector) {
    OVERVIEW("1. الإحصائيات", Icons.Filled.Dashboard),
    USERS("2. الحسابات والنقاط", Icons.Filled.People),
    REDEMPTIONS("7-8. طلبات الرصيد", Icons.Filled.SimCard),
    TASKS("3. المهام والمراجعات", Icons.Filled.Task),
    ADS("4. الإعلانات", Icons.Filled.PlayCircle),
    REWARDS("5-6. المكافآت والشركات", Icons.Filled.CellTower),
    TRANSACTIONS("9. كل المعاملات", Icons.Filled.ReceiptLong),
    REFERRALS("11. الإحالات", Icons.Filled.GroupAdd),
    NOTIFICATIONS("12. الإشعارات", Icons.Filled.Campaign),
    FINANCE("13. الإيرادات والتكاليف", Icons.Filled.Assessment),
    SETTINGS("14. الإعدادات", Icons.Filled.Settings),
    AUDIT("15. سجل المديرين", Icons.Filled.HistoryEdu)
}

@Composable
fun AdminScreen(
    currentAdminId: String,
    adminRole: AdminRole,
    data: AdminDashboardData,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    onRefreshReport: () -> Unit,
    onUpdateUserStatus: (String, AccountStatus) -> Unit,
    onToggleVerified: (String, Boolean) -> Unit,
    onGrantOrRevokeAdmin: (String, Boolean, AdminRole, String) -> Unit,
    onAdjustPoints: (String, Long, String) -> Unit,
    onSaveTask: (TaskEntity, () -> Unit) -> Unit,
    onDeleteTask: (String) -> Unit,
    onReviewCompletion: (String, Boolean, String) -> Unit,
    onSaveReward: (RewardEntity, () -> Unit) -> Unit,
    onDeleteReward: (String) -> Unit,
    onUpdateRedemption: (String, RedemptionStatus, String, String) -> Unit,
    onModerateReferral: (String, Boolean) -> Unit,
    onSendNotification: (String, String, String, () -> Unit) -> Unit,
    onUpdateSetting: (String, String) -> Unit,
    onLockAdmin: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var editingReward by remember { mutableStateOf<RewardEntity?>(null) }
    var pointsTargetUser by remember { mutableStateOf<AdminUserRow?>(null) }
    var promoteTargetUser by remember { mutableStateOf<AdminUserRow?>(null) }
    var reviewingRedemption by remember { mutableStateOf<Pair<RedemptionRequestEntity, RedemptionStatus>?>(null) }
    var redemptionFilter by remember { mutableStateOf<RedemptionStatus?>(null) }

    val ext = EarnIraqTheme.extended

    LaunchedEffect(activeSection) {
        if (activeSection == AdminSection.OVERVIEW || activeSection == AdminSection.FINANCE) {
            onRefreshReport()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "لوحة تحكم الإدارة",
            subtitle = "الدور: ${adminRole.labelAr} • محمية بسجل تدقيق",
            onBack = onBack,
            actions = {
                IconButton(onClick = onLockAdmin, modifier = Modifier.testTag("admin_lock_button")) {
                    Icon(Icons.Filled.Lock, contentDescription = "قفل لوحة الإدارة", tint = ext.warning)
                }
            }
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdminSection.entries) { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.labelAr) },
                    leadingIcon = { Icon(sec.icon, null, Modifier.size(16.dp)) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("admin_tab_${sec.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSection) {
                AdminSection.OVERVIEW -> {
                    val totalUsers = data.users.size
                    val verifiedUsers = data.users.count { it.emailVerified }
                    val flaggedUsers = data.users.count { it.status == AccountStatus.FLAGGED || it.duplicateDeviceCount > 1 }
                    val pendingRed = data.redemptions.count { it.status == "Pending" || it.status == "Processing" }
                    val pendingComp = data.completions.count { it.status == CompletionStatus.PENDING_REVIEW.raw }
                    val circulatingPts = data.users.sumOf { it.availablePoints }

                    item { SectionHeader("1. إحصائيات المنصة المباشرة", "أرقام فعلية من قاعدة البيانات دون بيانات وهمية") }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpi("إجمالي المستخدمين", "$totalUsers", ext.info, Modifier.weight(1f))
                                AdminKpi("الحسابات الموثّقة", "$verifiedUsers", ext.success, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpi("طلبات رصيد معلقة", "$pendingRed", ext.warning, Modifier.weight(1f))
                                AdminKpi("مهام بانتظار المراجعة", "$pendingComp", ext.purpleAccent, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpi("نقاط متاحة متداولة", Formatters.formatNumber(circulatingPts), ext.goldBright, Modifier.weight(1f))
                                AdminKpi("تنبيهات أجهزة مكررة", "$flaggedUsers", ext.danger, Modifier.weight(1f))
                            }
                        }
                    }
                    item {
                        NoticeCallout(
                            text = "جميع إجراءات الإدارة (تعديل النقاط، قبول/رفض الرصيد، تعديل المهام والإعدادات) تُحفظ في سجل AuditLogs غير قابل للتعديل.",
                            icon = Icons.Filled.Security
                        )
                    }
                }

                AdminSection.USERS -> {
                    item { SectionHeader("2 & 10. إدارة الحسابات والنقاط", "توثيق، تجميد، صلاحيات الإدارة، وتعديل الرصيد بسبب موثّق") }
                    items(data.users, key = { it.userId }) { u ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${u.fullName} (@${u.username})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        text = u.status.labelAr,
                                        textColor = if (u.status == AccountStatus.ACTIVE) ext.success else ext.danger,
                                        backgroundColor = if (u.status == AccountStatus.ACTIVE) ext.successContainer else ext.dangerContainer
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PointsChip(u.availablePoints, prefix = "")
                                    if (u.pendingPoints > 0) {
                                        StatusPill("معلّق: ${u.pendingPoints}", ext.warning, ext.warningContainer)
                                    }
                                    if (u.isAdmin) {
                                        StatusPill(u.adminRole?.labelAr ?: "مدير", ext.goldBright, ext.goldContainer)
                                    }
                                    if (u.duplicateDeviceCount > 1) {
                                        StatusPill("جهاز مكرر (${u.duplicateDeviceCount})", ext.danger, ext.dangerContainer)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { pointsTargetUser = u },
                                        modifier = Modifier.weight(1f).testTag("admin_adjust_points_${u.username}"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) { Text("تعديل النقاط", style = MaterialTheme.typography.labelSmall) }
                                    OutlinedButton(
                                        onClick = { onToggleVerified(u.userId, !u.emailVerified) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) { Text(if (u.emailVerified) "إلغاء توثيق" else "توثيق", style = MaterialTheme.typography.labelSmall) }
                                    if (u.userId != currentAdminId) {
                                        val isSusp = u.status == AccountStatus.SUSPENDED
                                        OutlinedButton(
                                            onClick = {
                                                onUpdateUserStatus(
                                                    u.userId,
                                                    if (isSusp) AccountStatus.ACTIVE else AccountStatus.SUSPENDED
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) { Text(if (isSusp) "تفعيل" else "تجميد", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                                if (adminRole == AdminRole.SUPER_ADMIN && u.userId != currentAdminId) {
                                    TextButton(
                                        onClick = {
                                            if (u.isAdmin) {
                                                onGrantOrRevokeAdmin(u.userId, false, AdminRole.REVIEWER, "")
                                            } else {
                                                promoteTargetUser = u
                                            }
                                        }
                                    ) {
                                        Text(if (u.isAdmin) "سحب صلاحية الإدارة" else "ترقية إلى مدير/مراجع")
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSection.REDEMPTIONS -> {
                    item { SectionHeader("7 & 8. مراجعة طلبات الرصيد العراقي", "الموافقة والتحويل إلى Processing / Completed أو الرفض مع استرجاع النقاط ذرياً") }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = redemptionFilter == null,
                                    onClick = { redemptionFilter = null },
                                    label = { Text("الكل (${data.redemptions.size})") }
                                )
                            }
                            items(RedemptionStatus.entries) { st ->
                                val cnt = data.redemptions.count { it.status.equals(st.raw, ignoreCase = true) }
                                FilterChip(
                                    selected = redemptionFilter == st,
                                    onClick = { redemptionFilter = st },
                                    label = { Text("${st.raw} ($cnt)") }
                                )
                            }
                        }
                    }
                    val list = if (redemptionFilter == null) data.redemptions else data.redemptions.filter {
                        it.status.equals(redemptionFilter!!.raw, ignoreCase = true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(Icons.Filled.SimCard, "لا توجد طلبات استبدال", "ستظهر هنا طلبات المستخدمين فور إرسالها.") }
                    } else {
                        items(list, key = { it.id }) { req ->
                            val st = RedemptionStatus.fromRaw(req.status)
                            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${req.packageTitleAr} • ${req.userDisplayName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        StatusPill(st.raw, ext.goldBright, ext.goldContainer)
                                    }
                                    Text("الهاتف: ${req.phoneNumber} • المرجع: ${req.referenceNumber}", style = MaterialTheme.typography.bodySmall)
                                    Text("النقاط المحجوزة: ${Formatters.formatNumber(req.pointsDeducted)} • التكلفة: ${Formatters.formatIqd(req.providerCostIqd)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (st == RedemptionStatus.PENDING || st == RedemptionStatus.PROCESSING) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (st == RedemptionStatus.PENDING) {
                                                OutlinedButton(
                                                    onClick = { reviewingRedemption = req to RedemptionStatus.PROCESSING },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Processing", style = MaterialTheme.typography.labelSmall) }
                                            }
                                            Button(
                                                onClick = { reviewingRedemption = req to RedemptionStatus.COMPLETED },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = ext.success)
                                            ) { Text("إكمال", style = MaterialTheme.typography.labelSmall) }
                                            OutlinedButton(
                                                onClick = { reviewingRedemption = req to RedemptionStatus.REJECTED },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.danger)
                                            ) { Text("رفض وإرجاع", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSection.TASKS -> {
                    val pendingComps = data.completions.filter { it.status == CompletionStatus.PENDING_REVIEW.raw }
                    item {
                        SectionHeader(
                            title = "3. إدارة المهام والمراجعات",
                            subtitle = "مراجعات معلّقة: ${pendingComps.size} • إجمالي المهام: ${data.tasks.size}",
                            actionLabel = "+ مهمة جديدة",
                            onAction = {
                                editingTask = TaskEntity(
                                    id = "task_${UUID.randomUUID().toString().take(8)}",
                                    category = TaskCategory.DAILY.raw,
                                    titleAr = "",
                                    descriptionAr = "",
                                    instructionsAr = "",
                                    pointsReward = 50,
                                    estimatedRevenueIqd = 75,
                                    sourceProvider = "شريك معتمد",
                                    verificationMode = VerificationMode.MANUAL_REVIEW.raw
                                )
                            }
                        )
                    }
                    if (pendingComps.isNotEmpty()) {
                        item {
                            Text("طلبات إكمال المهام بانتظار الاعتماد:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ext.warning)
                        }
                        items(pendingComps, key = { it.id }) { comp ->
                            LuxuryCard(modifier = Modifier.fillMaxWidth(), borderColor = ext.warning.copy(alpha = 0.6f)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(comp.taskTitleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("الإثبات: ${comp.proofPayload}", style = MaterialTheme.typography.bodySmall)
                                    Text("النقاط المعلّقة: ${comp.pointsAwarded} • الرمز: ${comp.verificationToken}", style = MaterialTheme.typography.labelSmall)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onReviewCompletion(comp.id, true, "تم التحقق من المرجع واعتماد النقاط.") },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("موافقة +${comp.pointsAwarded}") }
                                        OutlinedButton(
                                            onClick = { onReviewCompletion(comp.id, false, "مرجع الإثبات غير مطابق.") },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.danger),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("رفض") }
                                    }
                                }
                            }
                        }
                    }
                    items(data.tasks, key = { it.id }) { task ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(task.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${TaskCategory.fromRaw(task.category).shortLabelAr} • ${task.pointsReward} نقطة • إيراد تقديري ${task.estimatedRevenueIqd} د.ع",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = task.active,
                                    onCheckedChange = { onSaveTask(task.copy(active = it)) {} }
                                )
                                IconButton(onClick = { editingTask = task }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل المهمة")
                                }
                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف المهمة", tint = ext.danger)
                                }
                            }
                        }
                    }
                }

                else -> {
                    adminSecondarySectionItems(
                        section = activeSection,
                        data = data,
                        settings = settings,
                        isBusy = isBusy,
                        onEditTask = { editingTask = it },
                        onEditReward = { editingReward = it },
                        onSaveReward = onSaveReward,
                        onDeleteReward = onDeleteReward,
                        onModerateReferral = onModerateReferral,
                        onSendNotification = onSendNotification,
                        onUpdateSetting = onUpdateSetting
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // Admin Dialogs
    pointsTargetUser?.let { target ->
        AdjustPointsDialog(
            user = target,
            isBusy = isBusy,
            onDismiss = { pointsTargetUser = null },
            onConfirm = { delta, reason ->
                onAdjustPoints(target.userId, delta, reason)
                pointsTargetUser = null
            }
        )
    }

    promoteTargetUser?.let { target ->
        PromoteAdminDialog(
            user = target,
            isBusy = isBusy,
            onDismiss = { promoteTargetUser = null },
            onConfirm = { role, passcode ->
                onGrantOrRevokeAdmin(target.userId, true, role, passcode)
                promoteTargetUser = null
            }
        )
    }

    reviewingRedemption?.let { (req, newStatus) ->
        ReviewRedemptionDialog(
            request = req,
            targetStatus = newStatus,
            isBusy = isBusy,
            onDismiss = { reviewingRedemption = null },
            onConfirm = { txId, note ->
                onUpdateRedemption(req.id, newStatus, txId, note)
                reviewingRedemption = null
            }
        )
    }

    editingTask?.let { task ->
        EditTaskDialog(
            initial = task,
            isBusy = isBusy,
            onDismiss = { editingTask = null },
            onSave = { updated -> onSaveTask(updated) { editingTask = null } }
        )
    }

    editingReward?.let { reward ->
        EditRewardDialog(
            initial = reward,
            isBusy = isBusy,
            onDismiss = { editingReward = null },
            onSave = { updated -> onSaveReward(updated) { editingReward = null } }
        )
    }
}

@Composable
internal fun AdminKpi(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    LuxuryCard(modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = color)
        }
    }
}
