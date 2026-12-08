package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RedemptionRequestEntity
import com.example.data.local.RewardEntity
import com.example.data.model.CarrierType
import com.example.data.model.Formatters
import com.example.data.model.SettingKeysSnapshot
import com.example.security.SecurityValidators
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme

@Composable
fun RedeemScreen(
    availablePoints: Long,
    defaultPhone: String?,
    rewards: List<RewardEntity>,
    recentRedemptions: List<RedemptionRequestEntity>,
    settings: SettingKeysSnapshot,
    isBusy: Boolean,
    onSubmitRedemption: (rewardId: String, phone: String, onDone: (RedemptionRequestEntity) -> Unit) -> Unit
) {
    var selectedCarrier by remember { mutableStateOf(CarrierType.ASIACELL) }
    var selectedRewardId by remember { mutableStateOf<String?>(null) }
    var phoneInput by remember(defaultPhone) { mutableStateOf(defaultPhone.orEmpty()) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var receiptRequest by remember { mutableStateOf<RedemptionRequestEntity?>(null) }

    val ext = EarnIraqTheme.extended
    val carrierRewards = remember(rewards, selectedCarrier) {
        rewards.filter { it.carrier == selectedCarrier.raw }
    }
    val selectedReward = carrierRewards.firstOrNull { it.id == selectedRewardId } ?: carrierRewards.firstOrNull()
    val hasOfficialApi = settings.backendApiUrl.isNotBlank() &&
        SecurityValidators.isSafeExternalHttpsUrl(settings.backendApiUrl)

    val (phoneValid, phoneMsgOrClean) = remember(phoneInput, selectedCarrier) {
        if (phoneInput.isBlank()) false to "" else SecurityValidators.validateIraqiPhoneForCarrier(phoneInput, selectedCarrier)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "استبدال الرصيد العراقي",
                subtitle = "رصيدك المتاح: ${Formatters.formatNumber(availablePoints)} نقطة (الحد الأدنى: ${Formatters.formatNumber(settings.minRedemptionPoints)})"
            )
        }

        // Transparency banner about official API vs manual admin review
        item {
            NoticeCallout(
                text = if (hasOfficialApi) {
                    "بوابة الشحن الرسمية مهيأة (${settings.backendApiUrl}). تخضع الباقات التي تتطلب مراجعة لتأكيد الإدارة."
                } else {
                    stringResource(R.string.manual_topup_notice)
                },
                icon = if (hasOfficialApi) Icons.Filled.CloudDone else Icons.Filled.AdminPanelSettings,
                tint = if (hasOfficialApi) ext.success else ext.warning,
                containerColor = if (hasOfficialApi) ext.successContainer else ext.warningContainer
            )
        }

        // Carrier Selection: Asiacell, Zain Iraq, Korek
        item {
            Text(
                text = "1. اختر شركة الاتصالات",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CarrierType.entries.forEach { carrier ->
                    val isSelected = selectedCarrier == carrier
                    val accent = carrierColor(carrier)
                    LuxuryCard(
                        onClick = {
                            selectedCarrier = carrier
                            selectedRewardId = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 92.dp)
                            .testTag("carrier_${carrier.raw.lowercase()}"),
                        containerColor = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                        borderColor = if (isSelected) accent else ext.cardBorder.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = carrier.titleAr,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = carrier.titleEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Package Denomination Selection
        item {
            Text(
                text = "2. اختر فئة الرصيد (${selectedCarrier.titleAr})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (carrierRewards.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.SimCardAlert,
                    title = "لا توجد فئات مفعّلة حالياً",
                    subtitle = "يمكن للإدارة إضافة أو تفعيل فئات ${selectedCarrier.titleAr} من لوحة التحكم."
                )
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    carrierRewards.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { reward ->
                                val isSel = selectedReward?.id == reward.id
                                val canAfford = availablePoints >= reward.pointsCost
                                val accent = carrierColor(selectedCarrier)
                                LuxuryCard(
                                    onClick = { selectedRewardId = reward.id },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reward_${reward.id}"),
                                    containerColor = if (isSel) ext.goldContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    borderColor = if (isSel) ext.goldBright else ext.cardBorder.copy(alpha = 0.5f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = Formatters.formatIqd(reward.amountIqd),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isSel) ext.goldBright else accent
                                            )
                                            if (isSel) {
                                                Icon(Icons.Filled.CheckCircle, null, tint = ext.goldBright, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Text(
                                            text = "${Formatters.formatNumber(reward.pointsCost)} نقطة",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (canAfford) "متاح للاستبدال" else "ينقصك ${Formatters.formatNumber(reward.pointsCost - availablePoints)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (canAfford) ext.success else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Phone Input & Confirmation Card
        if (selectedReward != null) {
            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "3. رقم الهاتف العراقي والتأكيد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("رقم ${selectedCarrier.titleAr} (${selectedCarrier.prefixesHint})") },
                            leadingIcon = { Icon(Icons.Filled.PhoneAndroid, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            isError = phoneInput.isNotBlank() && !phoneValid,
                            supportingText = {
                                if (phoneInput.isNotBlank()) {
                                    Text(
                                        text = if (phoneValid) "رقم صحيح ✓ ($phoneMsgOrClean)" else phoneMsgOrClean,
                                        color = if (phoneValid) ext.success else ext.danger
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("redeem_phone_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SummaryLine("الباقة المختارة", selectedReward.packageTitleAr)
                            SummaryLine("النقاط المطلوبة", "${Formatters.formatNumber(selectedReward.pointsCost)} نقطة")
                            SummaryLine("رصيدك الحالي", "${Formatters.formatNumber(availablePoints)} نقطة")
                            SummaryLine(
                                "طريقة التنفيذ",
                                if (hasOfficialApi && !selectedReward.requiresManualReview) "بوابة API رسمية" else "مراجعة يدوية من الإدارة (Pending)"
                            )
                        }

                        val canSubmit = !isBusy && phoneValid &&
                            availablePoints >= selectedReward.pointsCost &&
                            selectedReward.pointsCost >= settings.minRedemptionPoints

                        GoldPrimaryButton(
                            text = if (isBusy) "جاري الإرسال..." else "تأكيد طلب الاستبدال",
                            icon = Icons.Filled.Send,
                            enabled = canSubmit,
                            onClick = { showConfirmDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("redeem_submit_button")
                        )

                        if (availablePoints < selectedReward.pointsCost) {
                            Text(
                                text = "تحتاج إلى ${Formatters.formatNumber(selectedReward.pointsCost - availablePoints)} نقطة إضافية لطلب هذه الفئة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.warning
                            )
                        }
                    }
                }
            }
        }

        // Order Tracking Section
        item {
            SectionHeader(
                title = "متابعة طلباتك",
                subtitle = "Pending → Processing → Completed / Rejected"
            )
        }
        if (recentRedemptions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "لا توجد طلبات شحن مرسلة",
                    subtitle = "عند إرسال طلب سيحصل فوراً على رقم مرجعي لمتابعة حالته هنا."
                )
            }
        } else {
            items(recentRedemptions.take(10), key = { it.id }) { req ->
                RedemptionRowCard(req)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showConfirmDialog && selectedReward != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("تأكيد طلب شحن الرصيد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("هل أنت متأكد من إرسال الطلب التالي؟")
                    Text("• الشركة: ${selectedCarrier.titleAr}", fontWeight = FontWeight.Bold)
                    Text("• الفئة: ${Formatters.formatIqd(selectedReward.amountIqd)}", fontWeight = FontWeight.Bold)
                    Text("• الرقم: $phoneMsgOrClean", fontWeight = FontWeight.Bold)
                    Text("• الخصم: ${Formatters.formatNumber(selectedReward.pointsCost)} نقطة (تُحجز كمعلّقة)")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "تنويه شفاف: سيظهر الطلب بحالة Pending للمراجعة الإدارية اليدوية ولا يتم شحن الرصيد إلا بعد التأكيد الفعلي. في حال الرفض تُسترجع كامل النقاط تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.warning
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onSubmitRedemption(selectedReward.id, phoneMsgOrClean) { created ->
                            receiptRequest = created
                        }
                    },
                    modifier = Modifier.testTag("redeem_confirm_dialog_button")
                ) { Text("تأكيد وإرسال") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("إلغاء") }
            }
        )
    }

    receiptRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { receiptRequest = null },
            icon = { Icon(Icons.Filled.ReceiptLong, null, tint = ext.goldBright) },
            title = { Text("تم تسجيل الطلب للمراجعة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الرقم المرجعي: ${req.referenceNumber}", fontWeight = FontWeight.ExtraBold, color = ext.goldBright)
                    Text("الباقة: ${req.packageTitleAr}")
                    Text("الهاتف: ${req.phoneNumber}")
                    Text("الحالة الحالية: ${req.status}")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "لم يُرسل الرصيد بعد — يرجى انتظار مراجعة الإدارة ومتابعة الحالة من المحفظة أو الإشعارات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { receiptRequest = null }) { Text("حسناً") }
            }
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}
