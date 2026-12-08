package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RedemptionRequestEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.Formatters
import com.example.data.model.SettingKeysSnapshot
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.theme.PurpleRoyal

private enum class WalletTab(val labelAr: String) {
    TRANSACTIONS("سجل المعاملات"),
    REDEMPTIONS("طلبات الاستبدال")
}

private enum class TxFilter(val labelAr: String) {
    ALL("الكل"),
    EARNED("مكتسبة"),
    PENDING("معلّقة"),
    REDEEMED("استبدال")
}

@Composable
fun WalletScreen(
    wallet: WalletEntity?,
    transactions: List<TransactionEntity>,
    redemptions: List<RedemptionRequestEntity>,
    settings: SettingKeysSnapshot,
    onOpenRedeem: () -> Unit
) {
    var activeTab by remember { mutableStateOf(WalletTab.TRANSACTIONS) }
    var txFilter by remember { mutableStateOf(TxFilter.ALL) }
    val ext = EarnIraqTheme.extended

    val totalEarned = wallet?.totalEarnedPoints ?: 0L
    val available = wallet?.availablePoints ?: 0L
    val pending = wallet?.pendingPoints ?: 0L
    val redeemed = wallet?.redeemedPoints ?: 0L

    val filteredTx = remember(transactions, txFilter) {
        when (txFilter) {
            TxFilter.ALL -> transactions
            TxFilter.EARNED -> transactions.filter { it.pointsDelta > 0 && it.status == "COMPLETED" }
            TxFilter.PENDING -> transactions.filter { it.status == "PENDING" }
            TxFilter.REDEEMED -> transactions.filter { it.type.startsWith("REDEMPTION") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "محفظة المكافآت",
                subtitle = "متابعة دقيقة لجميع نقاطك وطلبات الشحن",
                actionLabel = "استبدال الآن",
                onAction = onOpenRedeem
            )
        }

        // Donut Chart & Breakdown Card
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        PointsDonutChart(
                            available = available,
                            pending = pending,
                            redeemed = redeemed,
                            modifier = Modifier.size(126.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LegendItem("النقاط المتاحة", available, ext.goldBright)
                            LegendItem("النقاط المعلّقة", pending, ext.warning)
                            LegendItem("النقاط المستبدلة", redeemed, ext.purpleAccent)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WalletMetric("إجمالي النقاط", Formatters.formatNumber(totalEarned), ext.success)
                        WalletMetric(
                            "القيمة المتاحة",
                            Formatters.formatIqd(Formatters.pointsToIqd(available, settings.iqdPerPoint)),
                            ext.goldBright
                        )
                    }
                }
            }
        }

        // Security Read-only Reminder
        item {
            NoticeCallout(
                text = "لا يمكن تعديل رصيد النقاط يدوياً من التطبيق؛ تُسجّل كل حركة عبر معاملات ذرية موثّقة.",
                icon = Icons.Filled.Lock
            )
        }

        // Tab Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WalletTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wallet_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PurpleRoyal else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val badge = if (tab == WalletTab.REDEMPTIONS) " (${redemptions.size})" else " (${transactions.size})"
                            Text(
                                text = tab.labelAr + badge,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == WalletTab.TRANSACTIONS) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TxFilter.entries) { f ->
                        FilterChip(
                            selected = txFilter == f,
                            onClick = { txFilter = f },
                            label = { Text(f.labelAr) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
            if (filteredTx.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "لا توجد معاملات مطابقة",
                        subtitle = "ستظهر هنا كل مكافأة مضافة أو نقطة محجوزة أو مسترجعة برقمها المرجعي."
                    )
                }
            } else {
                items(filteredTx, key = { it.id }) { tx ->
                    TransactionRowCard(tx)
                }
            }
        } else {
            if (redemptions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.SimCard,
                        title = "لا توجد طلبات استبدال بعد",
                        subtitle = "عند بلوغ الحد الأدنى (${Formatters.formatNumber(settings.minRedemptionPoints)} نقطة) يمكنك طلب رصيد آسياسيل أو زين أو كورك.",
                        actionText = "الذهاب للاستبدال",
                        onAction = onOpenRedeem
                    )
                }
            } else {
                items(redemptions, key = { it.id }) { req ->
                    RedemptionRowCard(req)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LegendItem(label: String, value: Long, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = Formatters.formatNumber(value),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WalletMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
