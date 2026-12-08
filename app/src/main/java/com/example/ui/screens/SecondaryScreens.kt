package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NotificationEntity
import com.example.data.local.ReferralEntity
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.theme.NavyDeep

@Composable
fun ReferralsScreen(
    referralCode: String,
    referrals: List<ReferralEntity>,
    settings: SettingKeysSnapshot,
    onCopied: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = EarnIraqTheme.extended
    val inviteLink = "https://earniraq.app/invite?ref=$referralCode"
    val qualifiedCount = referrals.count { it.status == ReferralStatus.QUALIFIED_PAID.raw }
    val earnedPoints = referrals.filter { it.status == ReferralStatus.QUALIFIED_PAID.raw }.sumOf { it.bonusPoints }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "نظام الإحالات",
            subtitle = "ادعُ أصدقاءك واكسب بعد تحقق نشاطهم الفعلي",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_referral_banner_1796730654539),
                        contentDescription = stringResource(R.string.cd_referral_banner),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(NavyDeep.copy(alpha = 0.25f), NavyDeep.copy(alpha = 0.90f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PointsChip(settings.referralBonusPoints, prefix = "+")
                        Text(
                            text = "لكل صديق مؤهّل ينضم عبر دعوتك",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "الشرط: تسجيل بجهاز مستقل + إكمال ${settings.referralRequiredTasks} مهام موثّقة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Code & Share Card
            item {
                LuxuryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ext.goldBright.copy(alpha = 0.55f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("رمز الإحالة الخاص بك", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, ext.gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = referralCode,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.goldBright,
                                modifier = Modifier.testTag("referral_code_text")
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(referralCode))
                                    onCopied("تم نسخ رمز الإحالة: $referralCode")
                                },
                                modifier = Modifier.testTag("copy_referral_code_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.cd_copy_code))
                            }
                        }

                        Text(
                            text = "رابط الدعوة: $inviteLink",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GoldPrimaryButton(
                                text = "مشاركة الدعوة",
                                icon = Icons.Filled.Share,
                                onClick = {
                                    val shareText = "انضم إلى تطبيق Earn Iraq – اربح رصيدك واستبدل نقاطك برصيد آسياسيل وزين وكورك! استخدم رمز الدعوة: $referralCode\n$inviteLink"
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "مشاركة رابط الدعوة"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_referral_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(inviteLink))
                                    onCopied("تم نسخ رابط الدعوة.")
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 50.dp)
                                    .testTag("copy_referral_link_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Link, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ الرابط")
                            }
                        }
                    }
                }
            }

            // Summary Stats
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RefStatBox("إجمالي الدعوات", referrals.size.toString(), ext.info, Modifier.weight(1f))
                    RefStatBox("مؤهّلة ومصروفة", qualifiedCount.toString(), ext.success, Modifier.weight(1f))
                    RefStatBox("نقاط مكتسبة", Formatters.formatNumber(earnedPoints), ext.goldBright, Modifier.weight(1f))
                }
            }

            item {
                NoticeCallout(
                    text = "حماية ضد التلاعب: يتم فحص بصمة الجهاز تلقائياً عند كل تسجيل. أي إحالة من نفس الجهاز أو لحساب مكرر تُعلّم بـ FLAGGED_DUPLICATE ولا تُصرف تلقائياً.",
                    icon = Icons.Filled.GppGood,
                    tint = ext.warning,
                    containerColor = ext.warningContainer
                )
            }

            item { SectionHeader(title = "سجل الإحالات (${referrals.size})") }

            if (referrals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.PeopleOutline,
                        title = "لا توجد إحالات مسجّلة بعد",
                        subtitle = "شارك رمزك مع أصدقائك الحقيقيين لمتابعة تقدم نشاطهم هنا."
                    )
                }
            } else {
                items(referrals, key = { it.id }) { ref ->
                    val st = ReferralStatus.fromRaw(ref.status)
                    val (tc, bg) = when (st) {
                        ReferralStatus.QUALIFIED_PAID -> ext.success to ext.successContainer
                        ReferralStatus.PENDING_ACTIVITY -> ext.info to ext.infoContainer
                        ReferralStatus.FLAGGED_DUPLICATE -> ext.warning to ext.warningContainer
                        ReferralStatus.REJECTED -> ext.danger to ext.dangerContainer
                    }
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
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
                                Text("@${ref.referredUsername}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(st.labelAr, tc, bg)
                            }
                            Text(
                                text = "النشاط: ${ref.qualifiedTasksCompleted} / ${ref.requiredTasksToQualify} مهام • المكافأة: ${ref.bonusPoints} نقطة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatDateTime(ref.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RefStatBox(label: String, value: String, color: Color, modifier: Modifier) {
    LuxuryCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    fcmConfigured: Boolean,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = EarnIraqTheme.extended

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "الإشعارات",
            subtitle = "تحديثات فورية للمهام والنقاط والطلبات",
            onBack = onBack,
            actions = {
                if (notifications.any { !it.isRead }) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("mark_all_read_button")
                    ) {
                        Text("قراءة الكل", color = ext.goldBright)
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                NoticeCallout(
                    text = if (fcmConfigured) {
                        "إشعارات Firebase Cloud Messaging مهيأة ومفعّلة."
                    } else {
                        "تعمل الإشعارات الفورية داخل التطبيق مباشرةً. لتفعيل الإشعارات السحابية بالخلفية (FCM)، أضف إعدادات Firebase في ملف docs/BACKEND_AND_API_INTEGRATION.md."
                    },
                    icon = Icons.Filled.NotificationsActive
                )
            }
            if (notifications.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.NotificationsNone,
                        title = "صندوق الإشعارات فارغ",
                        subtitle = "ستصلك هنا تنبيهات المهام الجديدة، إضافة النقاط، وقبول أو رفض طلبات الرصيد."
                    )
                }
            } else {
                items(notifications, key = { it.id }) { note ->
                    val type = NotificationType.fromRaw(note.type)
                    val (icon, tint) = when (type) {
                        NotificationType.NEW_TASK -> Icons.Filled.Assignment to ext.purpleAccent
                        NotificationType.POINTS_ADDED -> Icons.Filled.Stars to ext.success
                        NotificationType.REDEMPTION_UPDATE -> Icons.Filled.SimCard to ext.goldBright
                        NotificationType.DAILY_REWARD -> Icons.Filled.CardGiftcard to ext.goldBright
                        NotificationType.ADMIN_ALERT -> Icons.Filled.Campaign to ext.info
                        NotificationType.SECURITY -> Icons.Filled.Shield to ext.warning
                    }
                    LuxuryCard(
                        onClick = { if (!note.isRead) onMarkRead(note.id) },
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (!note.isRead) tint.copy(alpha = 0.65f) else ext.cardBorder.copy(alpha = 0.4f),
                        containerColor = if (!note.isRead) tint.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tint.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = note.titleAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (!note.isRead) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!note.isRead) {
                                        StatusPill("جديد", tint, tint.copy(alpha = 0.2f))
                                    }
                                }
                                Text(note.bodyAr, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${type.labelAr} • ${Formatters.formatDateTime(note.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransparencyScreen(
    settings: SettingKeysSnapshot,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = EarnIraqTheme.extended

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "الشفافية والسياسات",
            subtitle = "التزام كامل بالمصداقية وحماية المستخدم",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeCallout(
                    text = "التطبيق مجاني 100% — لا نطلب من المستخدم دفع أي رسوم أو عمولات أو اشتراكات لاستلام مكافآته مطلقاً، ولا نضمن أرباحاً مالية ثابتة.",
                    icon = Icons.Filled.VerifiedUser,
                    tint = ext.success,
                    containerColor = ext.successContainer
                )
            }
            item {
                PolicyCard(
                    title = "1. طريقة احتساب النقاط",
                    body = "• المعادلة الحالية المحددة من الإدارة: كل 1 نقطة تعادل تقريباً ${settings.iqdPerPoint} دينار عراقي.\n" +
                        "• الحد الأدنى للاستبدال حالياً: ${Formatters.formatNumber(settings.minRedemptionPoints)} نقطة.\n" +
                        "• جميع النقاط تُدار مركزياً ولا يمكن تعديلها من واجهة المستخدم، ويُمنع احتساب نفس المهمة مرتين بقيد فريد في قاعدة البيانات.\n" +
                        "• تحتفظ الإدارة بحق تحديث قيم النقاط وفئات الشحن وفقاً لتكلفة مزودي الخدمة وعوائد الشركاء."
                )
            }
            item {
                PolicyCard(
                    title = "2. مصادر تمويل المكافآت",
                    body = "تُموَّل المكافآت حصراً من مصادر مشروعة وحقيقية:\n" +
                        "• شبكات الإعلانات المعتمدة بمقابل مشاهدة فعلية مع تحقق خادمي (AdMob / Unity Ads SSV).\n" +
                        "• شركات استطلاعات الرأي وأبحاث السوق الموثوقة (BitLabs / Pollfish / CPX Research).\n" +
                        "• عروض الشركاء المعلنين والرعايات التعليمية والثقافية.\n" +
                        "• لا نستخدم أي نقرات وهمية أو مشاهدات مصطنعة."
                )
            }
            item {
                PolicyCard(
                    title = "3. شروط استبدال الرصيد العراقي",
                    body = "• الشركات المدعومة: آسياسيل (077)، زين العراق (078/079)، كورك (075).\n" +
                        "• الحد اليومي للطلبات: ${settings.maxRedemptionsPerDay} طلبات لكل مستخدم.\n" +
                        "• عند إرسال الطلب تُحجز النقاط كـ (معلّقة) وتمر الحالات عبر: Pending → Processing → Completed أو Rejected.\n" +
                        "• في حال عدم ربط بوابة شحن رسمية معتمدة، يُحال الطلب للمراجعة اليدوية من الإدارة ولا يُدّعى إرسال الرصيد قبل تنفيذه فعلياً.\n" +
                        "• عند رفض أي طلب تُسترجع النقاط المحجوزة بالكامل تلقائياً مع إشعار بالسبب."
                )
            }
            item {
                PolicyCard(
                    title = "4. شروط الاستخدام ومنع التلاعب",
                    body = "• يُسمح بحساب حقيقي واحد لكل شخص؛ تُفحص بصمة الجهاز لكشف الحسابات المكررة والإحالات الوهمية.\n" +
                        "• أي محاولة للتلاعب بالنتائج أو التحايل على الاستطلاعات أو أتمتة الطلبات تعرض الحساب للتجميد ورفض النقاط.\n" +
                        "• لا يضمن التطبيق دخلاً ثابتاً أو أرباحاً يومية محددة، إذ يعتمد ذلك على توفر المهام والحملات الإعلانية في العراق."
                )
            }
            item {
                PolicyCard(
                    title = "5. سياسة الخصوصية وحماية البيانات",
                    body = "• نجمع الحد الأدنى اللازم من البيانات: الاسم، اسم المستخدم، البريد الإلكتروني، ورقم الهاتف العراقي عند طلب الشحن فقط.\n" +
                        "• كلمات المرور وإجابات أسئلة الأمان ورموز الإدارة لا تُحفظ كنص صريح أبداً؛ بل تُشفّر عبر PBKDF2WithHmacSHA256 مع Salt عشوائي.\n" +
                        "• اختيار الصورة الشخصية يتم عبر Android Photo Picker بدون طلب صلاحية الوصول لكامل ملفات الجهاز.\n" +
                        "• لا نضمّن أي مفاتيح إدارية أو مفاتيح سرية لخدمات الشحن داخل ملف APK."
                )
            }
        }
    }
}

@Composable
private fun PolicyCard(title: String, body: String) {
    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EarnIraqTheme.extended.goldBright)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
