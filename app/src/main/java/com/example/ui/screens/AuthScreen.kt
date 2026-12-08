package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.SecurityValidators
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.NoticeCallout
import com.example.ui.theme.EarnIraqTheme
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.PurpleRoyal

private enum class AuthTab(val labelAr: String) {
    LOGIN("تسجيل الدخول"),
    REGISTER("إنشاء حساب"),
    RECOVER("استعادة كلمة المرور")
}

private val SECURITY_QUESTIONS = listOf(
    "ما اسم أول مدرسة درست فيها؟",
    "ما اسم مدينتك المفضلة في العراق؟",
    "ما اسم صديق طفولتك المقرّب؟",
    "ما هو كتابك المفضل؟"
)

@Composable
fun AuthScreen(
    isBusy: Boolean,
    onLogin: (email: String, password: String) -> Unit,
    onRegister: (
        fullName: String,
        username: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String,
        referralCode: String
    ) -> Unit,
    onLookupQuestion: (email: String, onFound: (String) -> Unit) -> Unit,
    onResetPassword: (email: String, answer: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onToggleTheme: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AuthTab.LOGIN) }

    // Login state
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Register state
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }
    var selectedQuestion by remember { mutableStateOf(SECURITY_QUESTIONS.first()) }
    var questionMenuOpen by remember { mutableStateOf(false) }
    var securityAnswer by remember { mutableStateOf("") }
    var referralCode by remember { mutableStateOf("") }
    var agreedTerms by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    // Recovery state
    var recEmail by remember { mutableStateOf("") }
    var foundQuestion by remember { mutableStateOf<String?>(null) }
    var recAnswer by remember { mutableStateOf("") }
    var recNewPassword by remember { mutableStateOf("") }
    var showRecPassword by remember { mutableStateOf(false) }

    val ext = EarnIraqTheme.extended

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar theme button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_app_icon_fg_1796730653442),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "Earn Iraq",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.goldBright
                        )
                        Text(
                            text = "اربح رصيدك بشفافية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("auth_theme_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Brightness6,
                        contentDescription = stringResource(R.string.cd_toggle_theme)
                    )
                }
            }

            // Hero Artwork Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_auth_art_1796730655079),
                    contentDescription = stringResource(R.string.cd_auth_artwork),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    NavyDeep.copy(alpha = 0.2f),
                                    NavyDeep.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "اجمع النقاط من المهام المعتمدة واستبدلها برصيد آسياسيل وزين وكورك",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }

            // Tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(AuthTab.LOGIN, AuthTab.REGISTER).forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(if (tab == AuthTab.LOGIN) "tab_login" else "tab_register"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PurpleRoyal else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.labelAr,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Auth Card
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                AnimatedContent(targetState = activeTab, label = "auth_tab") { tab ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (tab) {
                            AuthTab.LOGIN -> {
                                Text(
                                    text = "تسجيل الدخول إلى حسابك",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = loginEmail,
                                    onValueChange = { loginEmail = it },
                                    label = { Text("البريد الإلكتروني") },
                                    leadingIcon = { Icon(Icons.Filled.Email, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it },
                                    label = { Text("كلمة المرور") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                            Icon(
                                                if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = stringResource(R.string.cd_toggle_password)
                                            )
                                        }
                                    },
                                    visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            foundQuestion = null
                                            recEmail = loginEmail
                                            activeTab = AuthTab.RECOVER
                                        },
                                        modifier = Modifier.testTag("forgot_password_button")
                                    ) {
                                        Text("نسيت كلمة المرور؟", color = ext.goldBright)
                                    }
                                }
                                GoldPrimaryButton(
                                    text = if (isBusy) "جاري التحقق..." else "دخول آمن",
                                    icon = Icons.Filled.Login,
                                    enabled = !isBusy && loginEmail.isNotBlank() && loginPassword.isNotBlank(),
                                    onClick = { onLogin(loginEmail, loginPassword) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_submit_button")
                                )
                            }

                            AuthTab.REGISTER -> {
                                Text(
                                    text = "إنشاء حساب جديد",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تُشفّر كلمة المرور بتجزئة PBKDF2-HMAC-SHA256 مع حماية منع تكرار الحسابات.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("الاسم الكامل") },
                                    leadingIcon = { Icon(Icons.Filled.Badge, null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_fullname_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    label = { Text("اسم المستخدم") },
                                    leadingIcon = { Icon(Icons.Filled.AlternateEmail, null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_username_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = regEmail,
                                    onValueChange = { regEmail = it },
                                    label = { Text("البريد الإلكتروني") },
                                    leadingIcon = { Icon(Icons.Filled.Email, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_email_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = regPassword,
                                    onValueChange = { regPassword = it },
                                    label = { Text("كلمة مرور قوية (8+ أحرف، كبير/صغير/رقم)") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                            Icon(
                                                if (showRegPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = stringResource(R.string.cd_toggle_password)
                                            )
                                        }
                                    },
                                    visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_password_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                if (regPassword.isNotEmpty()) {
                                    val pwErr = SecurityValidators.validatePasswordStrength(regPassword)
                                    Text(
                                        text = pwErr ?: "قوة كلمة المرور: ممتازة ✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (pwErr == null) ext.success else ext.warning
                                    )
                                }

                                // Security Question dropdown
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = selectedQuestion,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("سؤال الأمان لاستعادة كلمة المرور") },
                                        leadingIcon = { Icon(Icons.Filled.Security, null) },
                                        trailingIcon = {
                                            IconButton(onClick = { questionMenuOpen = true }) {
                                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { questionMenuOpen = true },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    DropdownMenu(
                                        expanded = questionMenuOpen,
                                        onDismissRequest = { questionMenuOpen = false }
                                    ) {
                                        SECURITY_QUESTIONS.forEach { q ->
                                            DropdownMenuItem(
                                                text = { Text(q) },
                                                onClick = {
                                                    selectedQuestion = q
                                                    questionMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = securityAnswer,
                                    onValueChange = { securityAnswer = it },
                                    label = { Text("إجابة سؤال الأمان (تُحفظ مشفّرة)") },
                                    leadingIcon = { Icon(Icons.Filled.Key, null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_security_answer_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = referralCode,
                                    onValueChange = { referralCode = it.uppercase() },
                                    label = { Text("رمز الإحالة (اختياري)") },
                                    leadingIcon = { Icon(Icons.Filled.CardGiftcard, null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_referral_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = agreedTerms,
                                        onCheckedChange = { agreedTerms = it },
                                        modifier = Modifier.testTag("register_terms_checkbox")
                                    )
                                    Text(
                                        text = "أوافق على شروط الاستخدام وسياسة الخصوصية وأعلم أن المنصة لا تضمن أرباحاً ثابتة ولا تطلب أي رسوم.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { showTermsDialog = true }
                                    )
                                }

                                GoldPrimaryButton(
                                    text = if (isBusy) "جاري إنشاء الحساب..." else "إنشاء الحساب الآن",
                                    icon = Icons.Filled.PersonAdd,
                                    enabled = !isBusy && agreedTerms && fullName.isNotBlank() &&
                                        username.isNotBlank() && regEmail.isNotBlank() &&
                                        regPassword.isNotBlank() && securityAnswer.isNotBlank(),
                                    onClick = {
                                        onRegister(
                                            fullName,
                                            username,
                                            regEmail,
                                            regPassword,
                                            selectedQuestion,
                                            securityAnswer,
                                            referralCode
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_submit_button")
                                )
                            }

                            AuthTab.RECOVER -> {
                                Text(
                                    text = "استعادة كلمة المرور",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = recEmail,
                                    onValueChange = { recEmail = it },
                                    label = { Text("البريد الإلكتروني المسجّل") },
                                    leadingIcon = { Icon(Icons.Filled.Email, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                if (foundQuestion == null) {
                                    GoldPrimaryButton(
                                        text = "إحضار سؤال الأمان",
                                        icon = Icons.Filled.Search,
                                        enabled = !isBusy && recEmail.isNotBlank(),
                                        onClick = {
                                            onLookupQuestion(recEmail) { q -> foundQuestion = q }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    NoticeCallout(
                                        text = "سؤال الأمان: $foundQuestion",
                                        icon = Icons.Filled.Security
                                    )
                                    OutlinedTextField(
                                        value = recAnswer,
                                        onValueChange = { recAnswer = it },
                                        label = { Text("إجابتك") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    OutlinedTextField(
                                        value = recNewPassword,
                                        onValueChange = { recNewPassword = it },
                                        label = { Text("كلمة المرور الجديدة") },
                                        trailingIcon = {
                                            IconButton(onClick = { showRecPassword = !showRecPassword }) {
                                                Icon(
                                                    if (showRecPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = stringResource(R.string.cd_toggle_password)
                                                )
                                            }
                                        },
                                        visualTransformation = if (showRecPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    GoldPrimaryButton(
                                        text = "تحديث كلمة المرور",
                                        icon = Icons.Filled.LockReset,
                                        enabled = !isBusy && recAnswer.isNotBlank() && recNewPassword.isNotBlank(),
                                        onClick = {
                                            onResetPassword(recEmail, recAnswer, recNewPassword) {
                                                loginEmail = recEmail
                                                loginPassword = ""
                                                activeTab = AuthTab.LOGIN
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                TextButton(
                                    onClick = { activeTab = AuthTab.LOGIN },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("العودة إلى تسجيل الدخول")
                                }
                            }
                        }
                    }
                }
            }

            NoticeCallout(
                text = stringResource(R.string.local_mode_notice),
                icon = Icons.Filled.Storage,
                tint = ext.goldBright,
                containerColor = ext.goldContainer
            )

            Text(
                text = "مجاني بالكامل • لا نطلب دفع أي رسوم • يبدأ كل حساب جديد برصيد 0 نقطة",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("ملخص الشروط والشفافية") },
            text = {
                Text(
                    "• جميع المكافآت مجانية ولا يُطلب منك دفع أي رسوم.\n" +
                        "• لا توجد أرباح مضمونة أو ثابتة؛ تعتمد النقاط على توفر المهام وإتمام التحقق الفعلي.\n" +
                        "• يُمنع تعدد الحسابات أو الإحالات الوهمية أو النقرات المصطنعة.\n" +
                        "• كلمات المرور تُشفّر محلياً ولا تُحفظ كنص صريح أبداً."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    agreedTerms = true
                    showTermsDialog = false
                }) { Text("موافق") }
            }
        )
    }
}
