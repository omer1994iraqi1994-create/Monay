package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.RedemptionRequestEntity
import com.example.data.local.RewardEntity
import com.example.data.local.TaskEntity
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.viewmodel.AdminDashboardData
import java.util.UUID

internal fun LazyListScope.adminSecondarySectionItems(
    section: AdminSection,
    data: AdminDashboardData,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    onEditTask: (TaskEntity) -> Unit,
    onEditReward: (RewardEntity) -> Unit,
    onSaveReward: (RewardEntity, () -> Unit) -> Unit,
    onDeleteReward: (String) -> Unit,
    onModerateReferral: (String, Boolean) -> Unit,
    onSendNotification: (String, String, String, () -> Unit) -> Unit,
    onUpdateSetting: (String, String) -> Unit
) {
    when (section) {
        AdminSection.ADS -> {
            item {
                var ssvUrl by remember(settings.adSsvEndpoint) { mutableStateOf(settings.adSsvEndpoint) }
                var dailyCap by remember(settings.adDailyCap) { mutableStateOf(settings.adDailyCap.toString()) }
                var adPoints by remember(settings.adRewardPoints) { mutableStateOf(settings.adRewardPoints.toString()) }
                var ecpm by remember(settings.adEcpmIqd) { mutableStateOf(settings.adEcpmIqd.toString()) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("4. إدارة الإعلانات المدفوعة (SSV)", "تحقق صارم من الخادم — لا مكافآت لنقرات محلية")
                    LuxuryCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("تفعيل التحقق الخادمي (SSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Switch(
                                    checked = settings.adSsvEnabled,
                                    onCheckedChange = { onUpdateSetting("ad_ssv_enabled", it.toString()) }
                                )
                            }
                            OutlinedTextField(
                                value = ssvUrl,
                                onValueChange = { ssvUrl = it },
                                label = { Text("رابط خادم SSV (HTTPS)") },
                                placeholder = { Text("https://api.yourdomain.iq/") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dailyCap,
                                    onValueChange = { dailyCap = it },
                                    label = { Text("الحد اليومي") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = adPoints,
                                    onValueChange = { adPoints = it },
                                    label = { Text("نقاط الإعلان") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = ecpm,
                                    onValueChange = { ecpm = it },
                                    label = { Text("eCPM (د.ع)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            GoldPrimaryButton(
                                text = "حفظ إعدادات الإعلانات",
                                enabled = !isBusy,
                                onClick = {
                                    onUpdateSetting("ad_ssv_endpoint", ssvUrl)
                                    dailyCap.toIntOrNull()?.let { onUpdateSetting("ad_daily_cap", it.toString()) }
                                    adPoints.toLongOrNull()?.let { onUpdateSetting("ad_reward_points", it.toString()) }
                                    ecpm.toLongOrNull()?.let { onUpdateSetting("ad_ecpm_iqd", it.toString()) }
                                }
                            )
                        }
                    }
                }
            }
            val adTasks = data.tasks.filter { it.category == TaskCategory.REWARDED_AD.raw }
            items(adTasks, key = { it.id }) { ad ->
                LuxuryCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ad.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${ad.sourceProvider} • ${ad.pointsReward} نقطة", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onEditTask(ad) }) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
                    }
                }
            }
        }

        AdminSection.REWARDS -> {
            item {
                var dailyPts by remember(settings.dailyBonusPoints) { mutableStateOf(settings.dailyBonusPoints.toString()) }
                var streakStep by remember(settings.streakBonusStep) { mutableStateOf(settings.streakBonusStep.toString()) }
                var refPts by remember(settings.referralBonusPoints) { mutableStateOf(settings.referralBonusPoints.toString()) }
                var refTasks by remember(settings.referralRequiredTasks) { mutableStateOf(settings.referralRequiredTasks.toString()) }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("5. إدارة المكافآت الدورية")
                    LuxuryCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = dailyPts, onValueChange = { dailyPts = it }, label = { Text("مكافأة اليوم الأول") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = streakStep, onValueChange = { streakStep = it }, label = { Text("زيادة كل يوم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = refPts, onValueChange = { refPts = it }, label = { Text("مكافأة الإحالة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = refTasks, onValueChange = { refTasks = it }, label = { Text("مهام التأهيل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                            Button(
                                onClick = {
                                    dailyPts.toLongOrNull()?.let { onUpdateSetting("daily_bonus_points", it.toString()) }
                                    streakStep.toLongOrNull()?.let { onUpdateSetting("streak_bonus_step", it.toString()) }
                                    refPts.toLongOrNull()?.let { onUpdateSetting("referral_bonus_points", it.toString()) }
                                    refTasks.toIntOrNull()?.let { onUpdateSetting("referral_required_tasks", it.toString()) }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("حفظ قيم المكافآت") }
                        }
                    }
                    SectionHeader(
                        title = "6. إدارة شركات الاتصالات والباقات",
                        subtitle = "آسياسيل، زين العراق، كورك",
                        actionLabel = "+ باقة جديدة",
                        onAction = {
                            onEditReward(
                                RewardEntity(
                                    id = "rew_${UUID.randomUUID().toString().take(8)}",
                                    carrier = CarrierType.ASIACELL.raw,
                                    carrierNameAr = "آسياسيل",
                                    packageTitleAr = "",
                                    amountIqd = 5000,
                                    pointsCost = 5000,
                                    providerCostIqd = 4850,
                                    providerSku = "IQ-CUSTOM"
                                )
                            )
                        }
                    )
                }
            }
            items(data.rewards, key = { it.id }) { r ->
                val ext = EarnIraqTheme.extended
                LuxuryCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.packageTitleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${r.carrierNameAr} • ${Formatters.formatNumber(r.pointsCost)} نقطة • تكلفة ${Formatters.formatIqd(r.providerCostIqd)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = r.active, onCheckedChange = { onSaveReward(r.copy(active = it)) {} })
                        IconButton(onClick = { onEditReward(r) }) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
                        IconButton(onClick = { onDeleteReward(r.id) }) { Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = ext.danger) }
                    }
                }
            }
        }

        AdminSection.TRANSACTIONS -> {
            item { SectionHeader("9. سجل جميع المعاملات (${data.transactions.size})") }
            if (data.transactions.isEmpty()) {
                item { EmptyStateCard(Icons.Filled.ReceiptLong, "لا توجد معاملات مسجّلة", "كل حركة نقاط في النظام ستظهر هنا.") }
            } else {
                items(data.transactions, key = { it.id }) { tx -> TransactionRowCard(tx) }
            }
        }

        AdminSection.REFERRALS -> {
            item { SectionHeader("11. إدارة الإحالات ومكافحة التكرار (${data.referrals.size})") }
            if (data.referrals.isEmpty()) {
                item { EmptyStateCard(Icons.Filled.GroupAdd, "لا توجد إحالات بعد", "ستظهر هنا الإحالات المعلقة والمشتبه بتكرار أجهزتها.") }
            } else {
                items(data.referrals, key = { it.id }) { ref ->
                    val ext = EarnIraqTheme.extended
                    val st = ReferralStatus.fromRaw(ref.status)
                    LuxuryCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("@${ref.referredUsername} (${ref.referralCodeUsed})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(st.labelAr, if (ref.deviceHashMatched) ext.danger else ext.info, if (ref.deviceHashMatched) ext.dangerContainer else ext.infoContainer)
                            }
                            Text("المهام: ${ref.qualifiedTasksCompleted}/${ref.requiredTasksToQualify} • نفس الجهاز: ${if (ref.deviceHashMatched) "نعم (خطر)" else "لا"}", style = MaterialTheme.typography.bodySmall)
                            if (st == ReferralStatus.PENDING_ACTIVITY || st == ReferralStatus.FLAGGED_DUPLICATE) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onModerateReferral(ref.id, true) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text("اعتماد وصرف") }
                                    OutlinedButton(onClick = { onModerateReferral(ref.id, false) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text("رفض") }
                                }
                            }
                        }
                    }
                }
            }
        }

        AdminSection.NOTIFICATIONS -> {
            item {
                var targetId by remember { mutableStateOf("ALL") }
                var title by remember { mutableStateOf("") }
                var body by remember { mutableStateOf("") }
                var expanded by remember { mutableStateOf(false) }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("12. إدارة وإرسال الإشعارات", "إشعار عام لجميع المستخدمين أو إشعار مخصص لحساب واحد")
                    LuxuryCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box {
                                val label = if (targetId == "ALL") "جميع المستخدمين (ALL)" else {
                                    data.users.firstOrNull { it.userId == targetId }?.let { "${it.fullName} (@${it.username})" } ?: targetId
                                }
                                OutlinedTextField(
                                    value = label,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("المستلم") },
                                    trailingIcon = {
                                        IconButton(onClick = { expanded = true }) { Icon(Icons.Filled.ArrowDropDown, null) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    DropdownMenuItem(text = { Text("جميع المستخدمين (ALL)") }, onClick = { targetId = "ALL"; expanded = false })
                                    data.users.forEach { u ->
                                        DropdownMenuItem(
                                            text = { Text("${u.fullName} (@${u.username})") },
                                            onClick = { targetId = u.userId; expanded = false }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الإشعار") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("نص الإشعار") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            GoldPrimaryButton(
                                text = "إرسال الإشعار الآن",
                                icon = Icons.Filled.Send,
                                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                                onClick = {
                                    onSendNotification(targetId, title, body) {
                                        title = ""
                                        body = ""
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        AdminSection.FINANCE -> {
            item {
                val ext = EarnIraqTheme.extended
                val r = data.report
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("13. تقارير الإيرادات والتكاليف", "أرقام محسوبة فعلياً من سجلات المهام المعتمدة وطلبات الشحن")
                    if (r == null) {
                        CircularProgressIndicator()
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpi("الإيراد التقديري", Formatters.formatIqd(r.estimatedTaskRevenueIqd), ext.success, Modifier.weight(1f))
                            AdminKpi("تكلفة الرصيد المكتمل", Formatters.formatIqd(r.completedPayoutCostIqd), ext.danger, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpi("التزامات قيد المراجعة", Formatters.formatIqd(r.pendingPayoutLiabilityIqd), ext.warning, Modifier.weight(1f))
                            AdminKpi("صافي الهامش التقديري", Formatters.formatIqd(r.netEstimatedMarginIqd), if (r.netEstimatedMarginIqd >= 0) ext.goldBright else ext.danger, Modifier.weight(1f))
                        }
                        LuxuryCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("مقارنة مالية (د.ع)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FinanceComparisonChart(
                                    revenue = r.estimatedTaskRevenueIqd,
                                    completedCost = r.completedPayoutCostIqd,
                                    pendingCost = r.pendingPayoutLiabilityIqd,
                                    modifier = Modifier.fillMaxWidth().height(120.dp)
                                )
                                Text("إجمالي النقاط المصدرة: ${Formatters.formatNumber(r.totalPointsIssued)} | المستبدلة: ${Formatters.formatNumber(r.totalPointsRedeemed)}", style = MaterialTheme.typography.bodySmall)
                                Text("مهام موثّقة: ${r.verifiedCompletionsCount} | معلّقة: ${r.pendingCompletionsCount} | طلبات مكتملة: ${r.completedRedemptionsCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        AdminSection.SETTINGS -> {
            item {
                var minRedeem by remember(settings.minRedemptionPoints) { mutableStateOf(settings.minRedemptionPoints.toString()) }
                var iqdPerPt by remember(settings.iqdPerPoint) { mutableStateOf(settings.iqdPerPoint.toString()) }
                var maxDay by remember(settings.maxRedemptionsPerDay) { mutableStateOf(settings.maxRedemptionsPerDay.toString()) }
                var apiUrl by remember(settings.backendApiUrl) { mutableStateOf(settings.backendApiUrl) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("14. إعدادات التطبيق والربط الخارجي")
                    LuxuryCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("وضع الصيانة (إيقاف المهام والاستبدال مؤقتاً)", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = settings.maintenanceMode, onCheckedChange = { onUpdateSetting("maintenance_mode", it.toString()) })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("حالة ربط FCM السحابي", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = settings.fcmConfigured, onCheckedChange = { onUpdateSetting("fcm_configured", it.toString()) })
                            }
                            OutlinedTextField(value = minRedeem, onValueChange = { minRedeem = it }, label = { Text("الحد الأدنى للاستبدال (نقطة)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = iqdPerPt, onValueChange = { iqdPerPt = it }, label = { Text("قيمة النقطة الواحدة (د.ع)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = maxDay, onValueChange = { maxDay = it }, label = { Text("أقصى عدد طلبات استبدال يومياً") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = apiUrl, onValueChange = { apiUrl = it }, label = { Text("رابط الخادم الرسمي للشحن (HTTPS — بدون مفاتيح سرية)") }, placeholder = { Text("https://api.yourdomain.iq/") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            GoldPrimaryButton(
                                text = "حفظ إعدادات التطبيق",
                                enabled = !isBusy,
                                onClick = {
                                    minRedeem.toLongOrNull()?.let { onUpdateSetting("min_redemption_points", it.toString()) }
                                    iqdPerPt.toDoubleOrNull()?.let { onUpdateSetting("iqd_per_point", it.toString()) }
                                    maxDay.toIntOrNull()?.let { onUpdateSetting("max_redemptions_per_day", it.toString()) }
                                    onUpdateSetting("backend_api_url", apiUrl)
                                }
                            )
                        }
                    }
                }
            }
        }

        AdminSection.AUDIT -> {
            item { SectionHeader("15. سجل نشاط المديرين (${data.auditLogs.size})", "سجل تدقيق غير قابل للتعديل أو الحذف") }
            items(data.auditLogs, key = { it.id }) { log ->
                LuxuryCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = EarnIraqTheme.extended.goldBright)
                            Text(Formatters.formatShortDate(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.detailsAr, style = MaterialTheme.typography.bodySmall)
                        Text("المدير: ${log.adminName} • الهدف: ${log.targetType}/${log.targetId.take(12)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun FinanceComparisonChart(
    revenue: Long,
    completedCost: Long,
    pendingCost: Long,
    modifier: Modifier = Modifier
) {
    val ext = EarnIraqTheme.extended
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val maxVal = maxOf(revenue, completedCost, pendingCost, 1L).toFloat()

    Canvas(modifier = modifier) {
        val barHeight = size.height / 4.5f
        val gap = barHeight * 0.6f
        val items = listOf(
            revenue to ext.success,
            completedCost to ext.danger,
            pendingCost to ext.warning
        )
        items.forEachIndexed { idx, (value, color) ->
            val y = idx * (barHeight + gap) + 8f
            drawRoundRect(
                color = track,
                topLeft = Offset(0f, y),
                size = Size(size.width, barHeight),
                cornerRadius = CornerRadius(12f, 12f)
            )
            val width = ((value / maxVal) * size.width).coerceAtLeast(if (value > 0) 14f else 0f)
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, y),
                size = Size(width, barHeight),
                cornerRadius = CornerRadius(12f, 12f)
            )
        }
    }
}

@Composable
internal fun AdjustPointsDialog(
    user: AdminUserRow,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    var deltaStr by remember { mutableStateOf("") }
    var isDebit by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل نقاط ${user.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الرصيد المتاح الحالي: ${Formatters.formatNumber(user.availablePoints)} نقطة", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isDebit, onClick = { isDebit = false }, label = { Text("إضافة (+)") })
                    FilterChip(selected = isDebit, onClick = { isDebit = true }, label = { Text("خصم (-)") })
                }
                OutlinedTextField(
                    value = deltaStr,
                    onValueChange = { deltaStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("عدد النقاط") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("السبب الإلزامي (يُسجّل في AuditLogs)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val amount = deltaStr.toLongOrNull() ?: 0L
            Button(
                enabled = !isBusy && amount > 0 && reason.trim().length >= 3,
                onClick = { onConfirm(if (isDebit) -amount else amount, reason) }
            ) { Text("تنفيذ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun PromoteAdminDialog(
    user: AdminUserRow,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (AdminRole, String) -> Unit
) {
    var role by remember { mutableStateOf(AdminRole.REVIEWER) }
    var passcode by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("منح صلاحية إدارة لـ ${user.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminRole.entries.forEach { r ->
                    FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.labelAr) })
                }
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("رمز عبور إداري قوي (8+ أحرف)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(enabled = !isBusy && passcode.length >= 8, onClick = { onConfirm(role, passcode) }) { Text("منح") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun ReviewRedemptionDialog(
    request: RedemptionRequestEntity,
    targetStatus: RedemptionStatus,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (providerTxId: String, note: String) -> Unit
) {
    var txId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديث الطلب ${request.referenceNumber} → ${targetStatus.raw}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${request.packageTitleAr} — ${request.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                if (targetStatus == RedemptionStatus.COMPLETED) {
                    OutlinedTextField(value = txId, onValueChange = { txId = it }, label = { Text("رقم مرجع الموزّع / الإيصال (اختياري)") }, singleLine = true)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (targetStatus == RedemptionStatus.REJECTED) "سبب الرفض (تُسترجع النقاط)" else "ملاحظة للمستخدم") }
                )
            }
        },
        confirmButton = {
            Button(enabled = !isBusy, onClick = { onConfirm(txId, note) }) { Text("تأكيد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun EditTaskDialog(
    initial: TaskEntity,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial.titleAr) }
    var desc by remember { mutableStateOf(initial.descriptionAr) }
    var inst by remember { mutableStateOf(initial.instructionsAr) }
    var pts by remember { mutableStateOf(initial.pointsReward.toString()) }
    var rev by remember { mutableStateOf(initial.estimatedRevenueIqd.toString()) }
    var source by remember { mutableStateOf(initial.sourceProvider) }
    var url by remember { mutableStateOf(initial.externalActionUrl.orEmpty()) }
    var category by remember { mutableStateOf(TaskCategory.fromRaw(initial.category)) }
    var daily by remember { mutableStateOf(initial.isDailyRepeatable) }
    var catMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.titleAr.isBlank()) "إضافة مهمة جديدة" else "تعديل المهمة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المهمة") }, singleLine = true)
                Box {
                    OutlinedTextField(
                        value = category.labelAr,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("القسم") },
                        trailingIcon = { IconButton(onClick = { catMenu = true }) { Icon(Icons.Filled.ArrowDropDown, null) } }
                    )
                    DropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                        TaskCategory.entries.forEach { c ->
                            DropdownMenuItem(text = { Text(c.labelAr) }, onClick = { category = c; catMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف") })
                OutlinedTextField(value = inst, onValueChange = { inst = it }, label = { Text("تعليمات التحقق") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pts, onValueChange = { pts = it.filter(Char::isDigit) }, label = { Text("النقاط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rev, onValueChange = { rev = it.filter(Char::isDigit) }, label = { Text("الإيراد د.ع") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("مصدر المكافأة") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("رابط HTTPS (اختياري)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = daily, onCheckedChange = { daily = it })
                    Text("مهمة يومية متكررة (مرة واحدة يومياً)")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && title.trim().length >= 3 && (pts.toLongOrNull() ?: 0L) > 0L,
                onClick = {
                    val mode = when (category) {
                        TaskCategory.REWARDED_AD -> VerificationMode.AD_SSV_REQUIRED.raw
                        TaskCategory.SURVEY -> VerificationMode.SURVEY_WEBHOOK_OR_REVIEW.raw
                        TaskCategory.REFERRAL -> VerificationMode.REFERRAL_RULE.raw
                        TaskCategory.DAILY, TaskCategory.LOGIN_BONUS -> if (initial.quizPayload.isNotBlank()) VerificationMode.QUIZ_VERIFIED.raw else VerificationMode.DAILY_CHECKIN.raw
                        else -> initial.verificationMode
                    }
                    onSave(
                        initial.copy(
                            category = category.raw,
                            titleAr = title.trim(),
                            descriptionAr = desc.trim(),
                            instructionsAr = inst.trim().ifEmpty { "أكمل المهمة وأرسل مرجع التحقق." },
                            pointsReward = pts.toLongOrNull() ?: 10L,
                            estimatedRevenueIqd = rev.toLongOrNull() ?: 0L,
                            sourceProvider = source.trim().ifEmpty { "شريك معتمد" },
                            externalActionUrl = url.trim().ifBlank { null },
                            isDailyRepeatable = daily,
                            verificationMode = mode
                        )
                    )
                }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun EditRewardDialog(
    initial: RewardEntity,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (RewardEntity) -> Unit
) {
    var carrier by remember { mutableStateOf(CarrierType.fromRaw(initial.carrier)) }
    var title by remember { mutableStateOf(initial.packageTitleAr) }
    var amount by remember { mutableStateOf(initial.amountIqd.toString()) }
    var points by remember { mutableStateOf(initial.pointsCost.toString()) }
    var cost by remember { mutableStateOf(initial.providerCostIqd.toString()) }
    var sku by remember { mutableStateOf(initial.providerSku) }
    var manual by remember { mutableStateOf(initial.requiresManualReview) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.packageTitleAr.isBlank()) "إضافة باقة رصيد" else "تعديل الباقة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CarrierType.entries.forEach { c ->
                        FilterChip(selected = carrier == c, onClick = { carrier = c }, label = { Text(c.titleAr) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم الباقة") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("قيمة الرصيد (د.ع)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = points, onValueChange = { points = it.filter(Char::isDigit) }, label = { Text("النقاط المطلوبة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = cost, onValueChange = { cost = it.filter(Char::isDigit) }, label = { Text("التكلفة الفعلية (د.ع)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("رمز SKU للمزود") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = manual, onCheckedChange = { manual = it })
                    Text("إلزام المراجعة اليدوية قبل الشحن")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && title.trim().length >= 3 && (amount.toLongOrNull() ?: 0L) > 0L,
                onClick = {
                    onSave(
                        initial.copy(
                            carrier = carrier.raw,
                            carrierNameAr = carrier.titleAr,
                            packageTitleAr = title.trim(),
                            amountIqd = amount.toLongOrNull() ?: 5000L,
                            pointsCost = points.toLongOrNull() ?: 5000L,
                            providerCostIqd = cost.toLongOrNull() ?: 4850L,
                            providerSku = sku.trim().ifEmpty { "IQ-SKU" },
                            requiresManualReview = manual
                        )
                    )
                }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
