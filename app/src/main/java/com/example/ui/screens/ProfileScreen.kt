package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AdminEntity
import com.example.data.local.UserEntity
import com.example.data.model.AccountStatus
import com.example.data.model.AdminRole
import com.example.data.model.Formatters
import com.example.data.model.ThemeMode
import com.example.ui.components.*
import com.example.ui.theme.EarnIraqTheme

@Composable
fun ProfileScreen(
    user: UserEntity?,
    adminEntity: AdminEntity?,
    activeAdminCount: Int,
    isAdminUnlocked: Boolean,
    lastVerificationCode: String?,
    themeMode: ThemeMode,
    isBusy: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onUpdateProfile: (fullName: String, username: String, phone: String?, avatarUri: String?) -> Unit,
    onChangePassword: (current: String, newPass: String, onDone: () -> Unit) -> Unit,
    onRequestVerifyCode: () -> Unit,
    onVerifyAccount: (code: String, onDone: () -> Unit) -> Unit,
    onOpenReferrals: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTransparency: () -> Unit,
    onClaimInitialAdmin: (passcode: String, onSuccess: () -> Unit) -> Unit,
    onUnlockAdmin: (passcode: String, onSuccess: () -> Unit) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val ext = EarnIraqTheme.extended

    var showEditDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var showAdminClaimDialog by remember { mutableStateOf(false) }
    var showAdminUnlockDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Google Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && user != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdateProfile(user.fullName, user.username, user.phoneNumber, uri.toString())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(title = "الملف الشخصي والحماية")
        }

        // User Identity Card
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .border(2.dp, ext.goldBright, CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("profile_avatar_picker"),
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
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.goldBright
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ext.goldBright),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.PhotoCamera, null, tint = Color(0xFF0B1228), modifier = Modifier.size(16.dp))
                        }
                    }

                    Text(
                        text = user?.fullName ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@${user?.username.orEmpty()} • ${user?.email.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val verified = user?.emailVerified == true
                        StatusPill(
                            text = if (verified) "حساب موثّق ✓" else "بانتظار التوثيق",
                            textColor = if (verified) ext.success else ext.warning,
                            backgroundColor = if (verified) ext.successContainer else ext.warningContainer,
                            icon = if (verified) Icons.Filled.Verified else Icons.Filled.WarningAmber
                        )
                        val st = AccountStatus.fromRaw(user?.accountStatus)
                        StatusPill(
                            text = st.labelAr,
                            textColor = if (st == AccountStatus.ACTIVE) ext.info else ext.danger,
                            backgroundColor = if (st == AccountStatus.ACTIVE) ext.infoContainer else ext.dangerContainer
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تعديل البيانات")
                        }
                        if (user?.emailVerified != true) {
                            FilledTonalButton(
                                onClick = {
                                    if (lastVerificationCode == null) onRequestVerifyCode()
                                    showVerifyDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("verify_account_button"),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ext.goldContainer,
                                    contentColor = ext.goldBright
                                )
                            ) {
                                Icon(Icons.Filled.VerifiedUser, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("توثيق الحساب")
                            }
                        }
                    }
                }
            }
        }

        // Theme Mode Selector
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("المظهر العام", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.labelAr) },
                                leadingIcon = {
                                    Icon(
                                        when (mode) {
                                            ThemeMode.DARK -> Icons.Filled.DarkMode
                                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                                            ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                                        },
                                        null,
                                        Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_mode_${mode.raw.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Core Navigation Actions
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileMenuRow(
                        icon = Icons.Filled.GroupAdd,
                        title = "نظام الإحالات ودعوة الأصدقاء",
                        subtitle = "رمزك: ${user?.referralCode.orEmpty()}",
                        tint = ext.goldBright,
                        onClick = onOpenReferrals,
                        tag = "profile_referrals_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Filled.Notifications,
                        title = "مركز الإشعارات",
                        subtitle = "المهام الجديدة، النقاط، وطلبات الرصيد",
                        tint = ext.purpleAccent,
                        onClick = onOpenNotifications,
                        tag = "profile_notifications_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Filled.LockReset,
                        title = "تغيير كلمة المرور وحماية الحساب",
                        subtitle = "تشفير PBKDF2-HMAC-SHA256 • بصمة جهاز مسجّلة",
                        tint = ext.info,
                        onClick = { showPasswordDialog = true },
                        tag = "profile_password_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Filled.Policy,
                        title = "الشفافية والشروط وسياسة الخصوصية",
                        subtitle = "مصادر المكافآت، احتساب النقاط، وشروط الاستبدال",
                        tint = ext.success,
                        onClick = onOpenTransparency,
                        tag = "profile_transparency_row"
                    )
                }
            }
        }

        // Protected Admin Access Card:
        // - Visible ONLY if user is an authorized admin, OR if ZERO admins exist yet (one-time bootstrap claim).
        // - Regular users NEVER see or access admin capabilities once initialized!
        if (adminEntity != null || activeAdminCount == 0) {
            item {
                LuxuryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ext.goldBright.copy(alpha = 0.65f),
                    containerColor = ext.goldContainer.copy(alpha = 0.45f)
                ) {
                    if (adminEntity != null) {
                        val role = AdminRole.fromRaw(adminEntity.role)
                        ProfileMenuRow(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "لوحة تحكم الإدارة (${role.labelAr})",
                            subtitle = if (isAdminUnlocked) "الجلسة مفتوحة — 15 أداة إدارة فعالة" else "محمية برمز عبور إداري مستقل",
                            tint = ext.goldBright,
                            onClick = {
                                if (isAdminUnlocked) onOpenAdminPanel() else showAdminUnlockDialog = true
                            },
                            tag = "open_admin_panel_row"
                        )
                    } else {
                        ProfileMenuRow(
                            icon = Icons.Filled.VerifiedUser,
                            title = "إعداد المدير العام الأول (مرة واحدة)",
                            subtitle = "لا يوجد مدير معيّن بعد — يُغلق هذا الخيار نهائياً فور التفعيل",
                            tint = ext.goldBright,
                            onClick = { showAdminClaimDialog = true },
                            tag = "claim_initial_admin_row"
                        )
                    }
                }
            }
        }

        // Account Security Info Footer
        if (user != null) {
            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("معلومات الحماية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "بصمة الجهاز (SHA-256): ${user.deviceFingerprintHash.take(16)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "تاريخ الإنشاء: ${Formatters.formatDateTime(user.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("logout_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.danger),
                border = androidx.compose.foundation.BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f))
            ) {
                Icon(Icons.Filled.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج", fontWeight = FontWeight.Bold)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Dialogs
    if (showEditDialog && user != null) {
        var name by remember { mutableStateOf(user.fullName) }
        var uname by remember { mutableStateOf(user.username) }
        var phone by remember { mutableStateOf(user.phoneNumber.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("تعديل الملف الشخصي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم الكامل") }, singleLine = true)
                    OutlinedTextField(value = uname, onValueChange = { uname = it }, label = { Text("اسم المستخدم") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف العراقي (اختياري)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        onUpdateProfile(name, uname, phone.ifBlank { null }, null)
                        showEditDialog = false
                    }
                ) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showPasswordDialog) {
        var current by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("تغيير كلمة المرور") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = current,
                        onValueChange = { current = it },
                        label = { Text("كلمة المرور الحالية") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = next,
                        onValueChange = { next = it },
                        label = { Text("كلمة المرور الجديدة (8+ أحرف)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && current.isNotBlank() && next.isNotBlank(),
                    onClick = { onChangePassword(current, next) { showPasswordDialog = false } }
                ) { Text("تحديث") }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showVerifyDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            title = { Text("توثيق الحساب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "في الوضع المحلي (بدون خادم بريد SMTP/Firebase)، يُعرض رمز التحقق هنا لتأكيد ملكية الجلسة. عند الربط بخادم الإنتاج يُرسل الرمز لبريدك الإلكتروني.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!lastVerificationCode.isNullOrBlank()) {
                        NoticeCallout(
                            text = "رمز التحقق الصادر: $lastVerificationCode",
                            icon = Icons.Filled.Key,
                            tint = ext.goldBright,
                            containerColor = ext.goldContainer
                        )
                    }
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("أدخل رمز التحقق (6 أرقام)") },
                        singleLine = true,
                        modifier = Modifier.testTag("verify_code_input")
                    )
                    TextButton(onClick = onRequestVerifyCode) { Text("إصدار رمز جديد") }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && codeInput.trim().length == 6,
                    onClick = { onVerifyAccount(codeInput) { showVerifyDialog = false } },
                    modifier = Modifier.testTag("verify_code_confirm_button")
                ) { Text("تأكيد التوثيق") }
            },
            dismissButton = { TextButton(onClick = { showVerifyDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showAdminClaimDialog) {
        var passcode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdminClaimDialog = false },
            title = { Text("تفعيل المدير العام الأول") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "أنشئ رمز عبور إدارياً مستقلاً وقوياً (8+ أحرف، حرف كبير وصغير ورقم). يُشفّر بـ PBKDF2-HMAC-SHA256 وتُقفل بوابة التأسيس تلقائياً بعد هذه الخطوة.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        label = { Text("رمز عبور الإدارة القوي") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("admin_claim_passcode_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && passcode.length >= 8,
                    onClick = {
                        onClaimInitialAdmin(passcode) {
                            showAdminClaimDialog = false
                            onOpenAdminPanel()
                        }
                    },
                    modifier = Modifier.testTag("admin_claim_confirm_button")
                ) { Text("تفعيل والدخول") }
            },
            dismissButton = { TextButton(onClick = { showAdminClaimDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showAdminUnlockDialog) {
        var passcode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdminUnlockDialog = false },
            title = { Text("فتح لوحة تحكم الإدارة") },
            text = {
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("رمز عبور الإدارة") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.testTag("admin_unlock_passcode_input")
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && passcode.isNotBlank(),
                    onClick = {
                        onUnlockAdmin(passcode) {
                            showAdminUnlockDialog = false
                            onOpenAdminPanel()
                        }
                    },
                    modifier = Modifier.testTag("admin_unlock_confirm_button")
                ) { Text("دخول") }
            },
            dismissButton = { TextButton(onClick = { showAdminUnlockDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("تأكيد تسجيل الخروج") },
            text = { Text("هل تريد تسجيل الخروج وإغلاق الجلسة الحالية؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger)
                ) { Text("خروج") }
            },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
