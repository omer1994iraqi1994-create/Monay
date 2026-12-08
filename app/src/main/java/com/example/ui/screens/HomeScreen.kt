package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.TaskEntity
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.theme.GoldBright
import com.example.ui.theme.NavyDeep
import com.example.ui.viewmodel.UserSessionData

@Composable
fun HomeScreen(
    data: UserSessionData,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    onClaimDailyBonus: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenRedeem: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenReferrals: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTask: (TaskEntity) -> Unit
) {
    val ext = EarnIraqTheme.extended
    val user = data.user
    val wallet = data.wallet
    val available = wallet?.availablePoints ?: 0L
    val pending = wallet?.pendingPoints ?: 0L
    val totalEarned = wallet?.totalEarnedPoints ?: 0L
    val availableIqd = Formatters.pointsToIqd(available, settings.iqdPerPoint)
    val todayKey = Formatters.todayKey()
    val claimedToday = user?.lastDailyBonusDay == todayKey
    val currentStreak = user?.dailyStreak ?: 0
    val nextDayNumber = if (claimedToday) currentStreak else ((currentStreak % 7) + 1)
    val nextBonusPts = settings.dailyBonusPoints + ((nextDayNumber - 1) * settings.streakBonusStep)

    val completedKeys = data.completions.associateBy { "${it.taskId}|${it.completionWindowKey}" }
    val featuredTasks = data.tasks.filter { it.featured || it.category == TaskCategory.DAILY.raw }.take(4)
    val recentTx = data.transactions.take(5)
    val verifiedCount = data.completions.count { it.status == CompletionStatus.VERIFIED.raw }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenProfile() }
                        .padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .border(1.5.dp, ext.goldBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!user?.avatarUri.isNullOrBlank()) {
                            AsyncImage(
                                model = user?.avatarUri,
                                contentDescription = stringResource(R.string.cd_profile_avatar),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = user?.fullName?.take(1)?.uppercase() ?: "ع",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.goldBright
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "مرحباً، ${user?.fullName ?: "عضو Earn Iraq"}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (user?.emailVerified == true) Icons.Filled.Verified else Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (user?.emailVerified == true) ext.success else ext.warning,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (user?.emailVerified == true) "حساب موثّق" else "غير موثّق • اضغط للتوثيق",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_theme_button")
                    ) {
                        Icon(Icons.Filled.Brightness6, contentDescription = stringResource(R.string.cd_toggle_theme))
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (data.unreadCount > 0) {
                                    Badge(containerColor = ext.danger, contentColor = Color.White) {
                                        Text(if (data.unreadCount > 9) "9+" else data.unreadCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.cd_notifications))
                        }
                    }
                }
            }
        }

        // Maintenance Banner if enabled
        if (settings.maintenanceMode) {
            item {
                NoticeCallout(
                    text = "التطبيق حالياً في وضع الصيانة من قبل الإدارة — بعض عمليات المهام والاستبدال متوقفة مؤقتاً.",
                    icon = Icons.Filled.Construction,
                    tint = ext.warning,
                    containerColor = ext.warningContainer
                )
            }
        }

        // Royal Points Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.2.dp, GoldBright.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_hero_banner_1796730654888),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    NavyDeep.copy(alpha = 0.84f),
                                    Color(0xFF28125D).copy(alpha = 0.72f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "رصيد النقاط المتاح",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFDCE3F8)
                        )
                        StatusPill(
                            text = "≈ ${Formatters.formatIqd(availableIqd)}",
                            textColor = GoldBright,
                            backgroundColor = Color.Black.copy(alpha = 0.35f),
                            icon = Icons.Filled.AccountBalanceWallet
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = Formatters.formatNumber(available),
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.testTag("home_available_points")
                        )
                        Text(
                            text = "نقطة",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldBright,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    // Progress toward minimum redemption
                    val minRedeem = settings.minRedemptionPoints.coerceAtLeast(1L)
                    val progress = (available.toFloat() / minRedeem.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "الحد الأدنى للاستبدال: ${Formatters.formatNumber(minRedeem)} نقطة",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50)),
                            color = GoldBright,
                            trackColor = Color.White.copy(alpha = 0.18f)
                        )
                    }

                    if (pending > 0L) {
                        Text(
                            text = "نقاط معلّقة قيد المراجعة/الحجز: ${Formatters.formatNumber(pending)} نقطة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A)
                        )
                    }

                    // Primary CTA Buttons: Wallet & Redeem
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GoldPrimaryButton(
                            text = "استبدال النقاط",
                            icon = Icons.Filled.SimCard,
                            onClick = onOpenRedeem,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_redeem_button")
                        )
                        OutlinedButton(
                            onClick = onOpenWallet,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("home_wallet_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("المحفظة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick KPI Row (Earned Today, Total Earned, Verified Tasks)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickStatCard(
                    label = "مكتسبة (24س)",
                    value = "+${Formatters.formatNumber(data.todayEarned)}",
                    icon = Icons.Filled.TrendingUp,
                    tint = ext.success,
                    modifier = Modifier.weight(1f)
                )
                QuickStatCard(
                    label = "إجمالي النقاط",
                    value = Formatters.formatNumber(totalEarned),
                    icon = Icons.Filled.EmojiEvents,
                    tint = ext.goldBright,
                    modifier = Modifier.weight(1f)
                )
                QuickStatCard(
                    label = "مهام موثّقة",
                    value = verifiedCount.toString(),
                    icon = Icons.Filled.TaskAlt,
                    tint = ext.purpleAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Daily Login Bonus 7-Day Streak Card
        item {
            LuxuryCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ext.gold.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المكافأة اليومية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (claimedToday) {
                                    "تم الاستلام اليوم! سلسلتك الحالية: $currentStreak من 7 أيام"
                                } else {
                                    "اليوم $nextDayNumber من 7 • احصل على +$nextBonusPts نقطة"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onClaimDailyBonus,
                            enabled = !claimedToday && !isBusy,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("claim_daily_bonus_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (claimedToday) MaterialTheme.colorScheme.surfaceContainerHighest else ext.goldContainer,
                                contentColor = if (claimedToday) MaterialTheme.colorScheme.onSurfaceVariant else ext.goldBright
                            )
                        ) {
                            Icon(
                                if (claimedToday) Icons.Filled.CheckCircle else Icons.Filled.CardGiftcard,
                                null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (claimedToday) "مُستلمة" else "+$nextBonusPts", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { day ->
                            val pts = settings.dailyBonusPoints + ((day - 1) * settings.streakBonusStep)
                            val done = day <= currentStreak && (claimedToday || currentStreak < 7)
                            val isCurrent = !claimedToday && day == nextDayNumber
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            done -> ext.successContainer
                                            isCurrent -> ext.goldContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    )
                                    .border(
                                        width = if (isCurrent) 1.5.dp else 0.5.dp,
                                        color = when {
                                            isCurrent -> ext.goldBright
                                            done -> ext.success.copy(alpha = 0.5f)
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "ي$day",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (done) "✓" else "$pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        done -> ext.success
                                        isCurrent -> ext.goldBright
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Referral Quick Promo Card
        item {
            LuxuryCard(
                onClick = onOpenReferrals,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_referral_card"),
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.goldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.GroupAdd, null, tint = ext.goldBright)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ادعُ أصدقاءك واربح +${settings.referralBonusPoints} نقطة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "رمزك: ${user?.referralCode.orEmpty()} • تُصرف بعد نشاط الصديق الفعلي",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.ChevronLeft, contentDescription = null)
                }
            }
        }

        // Featured Daily Tasks
        item {
            SectionHeader(
                title = "المهام اليومية والمميزة",
                subtitle = "كل مهمة مرتبطة بمصدر مكافأة واضح وتحقق فعلي",
                actionLabel = "عرض الكل",
                onAction = onOpenTasks
            )
        }
        items(featuredTasks, key = { it.id }) { task ->
            val key = "${task.id}|${if (task.isDailyRepeatable) todayKey else "ONCE"}"
            val comp = completedKeys[key]
            CompactTaskItem(
                task = task,
                completionStatus = comp?.let { CompletionStatus.fromRaw(it.status) },
                onClick = { onSelectTask(task) }
            )
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "آخر العمليات",
                actionLabel = "السجل الكامل",
                onAction = onOpenWallet
            )
        }
        if (recentTx.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "لا توجد عمليات بعد",
                    subtitle = "ابدأ باستلام المكافأة اليومية أو إكمال أول مهمة موثّقة لتظهر حركات رصيدك هنا بشفافية.",
                    actionText = "تصفح المهام",
                    onAction = onOpenTasks
                )
            }
        } else {
            items(recentTx, key = { it.id }) { tx ->
                TransactionRowCard(tx)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickStatCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    LuxuryCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactTaskItem(
    task: TaskEntity,
    completionStatus: CompletionStatus?,
    onClick: () -> Unit
) {
    val ext = EarnIraqTheme.extended
    val cat = TaskCategory.fromRaw(task.category)
    LuxuryCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(categoryIcon(cat), contentDescription = null, tint = ext.purpleAccent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.titleAr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${cat.labelAr} • ${task.sourceProvider}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when (completionStatus) {
                CompletionStatus.VERIFIED -> StatusPill("مكتملة", ext.success, ext.successContainer, Icons.Filled.Check)
                CompletionStatus.PENDING_REVIEW -> StatusPill("قيد المراجعة", ext.warning, ext.warningContainer, Icons.Filled.Schedule)
                else -> PointsChip(task.pointsReward)
            }
        }
    }
}
