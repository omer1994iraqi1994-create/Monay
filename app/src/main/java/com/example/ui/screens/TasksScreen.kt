package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TaskCompletionEntity
import com.example.data.local.TaskEntity
import com.example.data.model.*
import com.example.security.SecurityValidators
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme

@Composable
fun TasksScreen(
    tasks: List<TaskEntity>,
    completions: List<TaskCompletionEntity>,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    initialSelectedTask: TaskEntity? = null,
    onConsumeInitialTask: () -> Unit = {},
    onSubmitTask: (
        taskId: String,
        quizAnswers: List<Int>,
        proof: String,
        ssvTxId: String,
        onDone: () -> Unit
    ) -> Unit,
    onOpenReferrals: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }
    var activeTask by remember { mutableStateOf<TaskEntity?>(null) }

    LaunchedEffect(initialSelectedTask) {
        if (initialSelectedTask != null) {
            activeTask = initialSelectedTask
            onConsumeInitialTask()
        }
    }

    val todayKey = Formatters.todayKey()
    val completionMap = remember(completions) {
        completions.associateBy { "${it.taskId}|${it.completionWindowKey}" }
    }
    val filteredTasks = remember(tasks, selectedCategory) {
        if (selectedCategory == null) tasks else tasks.filter { it.category == selectedCategory!!.raw }
    }

    val ext = EarnIraqTheme.extended

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "مركز المهام المعتمدة",
                subtitle = "8 أقسام مستقلة — لا نقرات وهمية ولا إضافة نقاط قبل التحقق"
            )
        }

        // Category Filter Row (All + 8 independent sections)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("الكل (${tasks.size})") },
                        leadingIcon = { Icon(Icons.Filled.Apps, null, Modifier.size(16.dp)) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("task_filter_all")
                    )
                }
                items(TaskCategory.entries) { cat ->
                    val count = tasks.count { it.category == cat.raw }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text("${cat.shortLabelAr} ($count)") },
                        leadingIcon = { Icon(categoryIcon(cat), null, Modifier.size(16.dp)) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("task_filter_${cat.raw.lowercase()}")
                    )
                }
            }
        }

        // Show section transparency hint when viewing Rewarded Ads
        if (selectedCategory == TaskCategory.REWARDED_AD) {
            item {
                NoticeCallout(
                    text = if (settings.adSsvEnabled && settings.adSsvEndpoint.isNotBlank()) {
                        "التحقق الخادمي (SSV) مفعّل عبر: ${settings.adSsvEndpoint} — الحد اليومي ${settings.adDailyCap} إعلانات."
                    } else {
                        stringResource(R.string.ssv_ad_notice)
                    },
                    icon = Icons.Filled.VerifiedUser,
                    tint = if (settings.adSsvEnabled) ext.success else ext.warning,
                    containerColor = if (settings.adSsvEnabled) ext.successContainer else ext.warningContainer
                )
            }
        }

        if (filteredTasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AssignmentTurnedIn,
                    title = "لا توجد مهام نشطة في هذا القسم حالياً",
                    subtitle = "يمكن للإدارة إضافة أو تفعيل مهام جديدة من لوحة التحكم."
                )
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                val windowKey = if (task.isDailyRepeatable) todayKey else "ONCE"
                val existing = completionMap["${task.id}|$windowKey"]
                val status = existing?.let { CompletionStatus.fromRaw(it.status) }
                TaskFullCard(
                    task = task,
                    status = status,
                    onClick = {
                        if (TaskCategory.fromRaw(task.category) == TaskCategory.REFERRAL) {
                            onOpenReferrals()
                        } else {
                            activeTask = task
                        }
                    }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    activeTask?.let { task ->
        val windowKey = if (task.isDailyRepeatable) todayKey else "ONCE"
        val existing = completionMap["${task.id}|$windowKey"]
        TaskExecutionDialog(
            task = task,
            existingCompletion = existing,
            settings = settings,
            isBusy = isBusy,
            onDismiss = { activeTask = null },
            onSubmit = { answers, proof, ssv ->
                onSubmitTask(task.id, answers, proof, ssv) {
                    activeTask = null
                }
            },
            onOpenReferrals = {
                activeTask = null
                onOpenReferrals()
            }
        )
    }
}

@Composable
private fun TaskFullCard(
    task: TaskEntity,
    status: CompletionStatus?,
    onClick: () -> Unit
) {
    val ext = EarnIraqTheme.extended
    val cat = TaskCategory.fromRaw(task.category)
    val mode = VerificationMode.fromRaw(task.verificationMode)

    LuxuryCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(categoryIcon(cat), contentDescription = null, tint = ext.purpleAccent, modifier = Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = task.titleAr,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = task.descriptionAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PointsChip(task.pointsReward)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        text = cat.shortLabelAr,
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    StatusPill(
                        text = if (task.isDailyRepeatable) "يومية" else "مرة واحدة",
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
                when (status) {
                    CompletionStatus.VERIFIED -> StatusPill("تم التحقق ✓", ext.success, ext.successContainer)
                    CompletionStatus.PENDING_REVIEW -> StatusPill("بانتظار المراجعة", ext.warning, ext.warningContainer)
                    CompletionStatus.REJECTED -> StatusPill("مرفوضة", ext.danger, ext.dangerContainer)
                    null -> Text(
                        text = "ابدأ المهمة ←",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.goldBright,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "المصدر: ${task.sourceProvider} • التحقق: ${mode.labelAr}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TaskExecutionDialog(
    task: TaskEntity,
    existingCompletion: TaskCompletionEntity?,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (quizAnswers: List<Int>, proof: String, ssvTxId: String) -> Unit,
    onOpenReferrals: () -> Unit
) {
    val context = LocalContext.current
    val ext = EarnIraqTheme.extended
    val mode = VerificationMode.fromRaw(task.verificationMode)
    val questions = remember(task.quizPayload) { QuizCodec.decode(task.quizPayload) }
    val selectedAnswers = remember(task.id) { mutableStateMapOf<Int, Int>() }
    var proofText by remember(task.id) { mutableStateOf("") }
    var ssvTxId by remember(task.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(task.titleAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                PointsChip(task.pointsReward)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(task.descriptionAr, style = MaterialTheme.typography.bodyMedium)
                NoticeCallout(
                    text = "التعليمات: ${task.instructionsAr}\nمصدر التمويل: ${task.sourceProvider}",
                    icon = Icons.Filled.Verified
                )

                if (existingCompletion != null) {
                    val st = CompletionStatus.fromRaw(existingCompletion.status)
                    NoticeCallout(
                        text = "حالة هذه المهمة: ${st.labelAr}\nالمرجع: ${existingCompletion.verificationToken}" +
                            (existingCompletion.reviewNote?.let { "\nملاحظة الإدارة: $it" } ?: ""),
                        icon = Icons.Filled.Lock,
                        tint = when (st) {
                            CompletionStatus.VERIFIED -> ext.success
                            CompletionStatus.PENDING_REVIEW -> ext.warning
                            CompletionStatus.REJECTED -> ext.danger
                        },
                        containerColor = when (st) {
                            CompletionStatus.VERIFIED -> ext.successContainer
                            CompletionStatus.PENDING_REVIEW -> ext.warningContainer
                            CompletionStatus.REJECTED -> ext.dangerContainer
                        }
                    )
                } else {
                    when (mode) {
                        VerificationMode.DAILY_CHECKIN -> {
                            Text(
                                text = "سيتم التحقق من نافذة اليوم بتوقيت بغداد وإضافة النقاط ذرياً مع منع التكرار.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        VerificationMode.QUIZ_VERIFIED -> {
                            Text(
                                text = "نسبة النجاح المطلوبة: ${task.minPassPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.goldBright,
                                fontWeight = FontWeight.Bold
                            )
                            questions.forEachIndexed { qIndex, question ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${qIndex + 1}. ${question.promptAr}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    question.optionsAr.forEachIndexed { optIndex, opt ->
                                        val selected = selectedAnswers[qIndex] == optIndex
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(
                                                    1.dp,
                                                    if (selected) ext.goldBright else MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedAnswers[qIndex] = optIndex }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = selected,
                                                onClick = { selectedAnswers[qIndex] = optIndex }
                                            )
                                            Text(opt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }

                        VerificationMode.AD_SSV_REQUIRED -> {
                            NoticeCallout(
                                text = stringResource(R.string.ssv_ad_notice),
                                icon = Icons.Filled.GppGood,
                                tint = ext.warning,
                                containerColor = ext.warningContainer
                            )
                            if (settings.adSsvEnabled && settings.adSsvEndpoint.isNotBlank()) {
                                OutlinedTextField(
                                    value = ssvTxId,
                                    onValueChange = { ssvTxId = it },
                                    label = { Text("معرّف معاملة SSV من شبكة الإعلانات") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            } else {
                                Text(
                                    text = "الحالة: غير مربوط بخادم SSV حالياً. يمكن للمدير تفعيل رابط خادم SSV من لوحة الإدارة ← الإعلانات.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        VerificationMode.SURVEY_WEBHOOK_OR_REVIEW,
                        VerificationMode.MANUAL_REVIEW -> {
                            val url = task.externalActionUrl.orEmpty()
                            if (url.isNotBlank() && SecurityValidators.isSafeExternalHttpsUrl(url)) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.OpenInNew, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("فتح رابط المزود المعتمد (HTTPS)")
                                }
                            }
                            OutlinedTextField(
                                value = proofText,
                                onValueChange = { proofText = it },
                                label = { Text("رمز الإتمام / رقم المرجع للتحقق") },
                                placeholder = { Text("مثال: SURV-98421 أو مرجع الطلب") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("task_proof_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Text(
                                text = "ستُضاف النقاط كـ (معلّقة) ولا تُتاح للاستبدال إلا بعد تحقق الإدارة أو Webhook المزود.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.warning
                            )
                        }

                        VerificationMode.REFERRAL_RULE -> {
                            Text("شارك رمز دعوتك من صفحة الإحالات لتتبّع أصدقائك المؤهّلين.")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (existingCompletion == null) {
                when (mode) {
                    VerificationMode.REFERRAL_RULE -> {
                        Button(onClick = onOpenReferrals) { Text("فتح الإحالات") }
                    }
                    VerificationMode.AD_SSV_REQUIRED -> {
                        if (settings.adSsvEnabled && settings.adSsvEndpoint.isNotBlank()) {
                            Button(
                                onClick = { onSubmit(emptyList(), "", ssvTxId) },
                                enabled = !isBusy && ssvTxId.trim().length >= 6
                            ) { Text("التحقق من الخادم") }
                        }
                    }
                    VerificationMode.QUIZ_VERIFIED -> {
                        val allAnswered = questions.isNotEmpty() && selectedAnswers.size == questions.size
                        Button(
                            onClick = {
                                val list = questions.indices.map { selectedAnswers[it] ?: -1 }
                                onSubmit(list, "", "")
                            },
                            enabled = !isBusy && allAnswered,
                            modifier = Modifier.testTag("task_submit_button")
                        ) { Text("تحقق وأرسل الإجابات") }
                    }
                    VerificationMode.SURVEY_WEBHOOK_OR_REVIEW,
                    VerificationMode.MANUAL_REVIEW -> {
                        Button(
                            onClick = { onSubmit(emptyList(), proofText, "") },
                            enabled = !isBusy && proofText.trim().length >= 4,
                            modifier = Modifier.testTag("task_submit_button")
                        ) { Text("إرسال للمراجعة") }
                    }
                    VerificationMode.DAILY_CHECKIN -> {
                        Button(
                            onClick = { onSubmit(emptyList(), "", "") },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("task_submit_button")
                        ) { Text("تأكيد وإضافة النقاط") }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
