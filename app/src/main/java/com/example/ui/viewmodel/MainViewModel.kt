package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.remote.NetworkMonitor
import com.example.data.repository.AdminRepository
import com.example.data.repository.EarnIraqRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class PrimaryTab(val route: String, val labelAr: String) {
    HOME("route_home", "الرئيسية"),
    TASKS("route_tasks", "المهام"),
    WALLET("route_wallet", "المحفظة"),
    REDEEM("route_redeem", "الاستبدال"),
    PROFILE("route_profile", "حسابي")
}

sealed interface SubScreen {
    data object None : SubScreen
    data object Notifications : SubScreen
    data object Referrals : SubScreen
    data object Transparency : SubScreen
    data object AdminPanel : SubScreen
}

data class FeedbackBanner(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val isError: Boolean = false
)

data class UserSessionData(
    val user: UserEntity? = null,
    val wallet: WalletEntity? = null,
    val todayEarned: Long = 0L,
    val transactions: List<TransactionEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val completions: List<TaskCompletionEntity> = emptyList(),
    val rewards: List<RewardEntity> = emptyList(),
    val redemptions: List<RedemptionRequestEntity> = emptyList(),
    val referrals: List<ReferralEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val unreadCount: Int = 0,
    val adminEntity: AdminEntity? = null
)

data class AdminDashboardData(
    val users: List<AdminUserRow> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val completions: List<TaskCompletionEntity> = emptyList(),
    val rewards: List<RewardEntity> = emptyList(),
    val redemptions: List<RedemptionRequestEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val referrals: List<ReferralEntity> = emptyList(),
    val settings: List<AppSettingEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val report: RevenueCostReport? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repo: EarnIraqRepository,
    private val adminRepo: AdminRepository,
    private val sessionManager: SessionManager,
    private val networkMonitor: NetworkMonitor,
    val deviceFingerprintHash: String
) : ViewModel() {

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    private val _selectedTab = MutableStateFlow(PrimaryTab.HOME)
    val selectedTab: StateFlow<PrimaryTab> = _selectedTab.asStateFlow()

    private val _subScreen = MutableStateFlow<SubScreen>(SubScreen.None)
    val subScreen: StateFlow<SubScreen> = _subScreen.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<FeedbackBanner?>(null)
    val feedback: StateFlow<FeedbackBanner?> = _feedback.asStateFlow()

    private val _lastIssuedVerificationCode = MutableStateFlow<String?>(null)
    val lastIssuedVerificationCode: StateFlow<String?> = _lastIssuedVerificationCode.asStateFlow()

    // Kept strictly in memory (auto-locks on logout or process restart)
    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _adminReport = MutableStateFlow<RevenueCostReport?>(null)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val themeMode: StateFlow<ThemeMode> = sessionManager.themeModeFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ThemeMode.DARK
    )

    val activeUserId: StateFlow<String?> = sessionManager.activeUserIdFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val settings: StateFlow<SettingKeysSnapshot> = repo.observeSettingsSnapshot().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SettingKeysSnapshot()
    )

    val activeAdminCount: StateFlow<Int> = repo.observeActiveAdminCount().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val sessionData: StateFlow<UserSessionData> = activeUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf(UserSessionData())
        } else {
            val partA = combine(
                repo.observeUser(uid),
                repo.observeWallet(uid),
                repo.observeTodayEarned(uid),
                repo.observeTransactions(uid),
                repo.observeActiveTasks()
            ) { user, wallet, today, txs, tasks ->
                Quint(user, wallet, today, txs, tasks)
            }
            val partB = combine(
                repo.observeUserCompletions(uid),
                repo.observeActiveRewards(),
                repo.observeUserRedemptions(uid),
                repo.observeUserReferrals(uid),
                repo.observeNotifications(uid)
            ) { comps, rewards, redemptions, referrals, notes ->
                Quint(comps, rewards, redemptions, referrals, notes)
            }
            combine(
                partA,
                partB,
                repo.observeUnreadNotificationsCount(uid),
                repo.observeActiveAdmin(uid)
            ) { a, b, unread, admin ->
                UserSessionData(
                    user = a.a,
                    wallet = a.b,
                    todayEarned = a.c,
                    transactions = a.d,
                    tasks = a.e,
                    completions = b.a,
                    rewards = b.b,
                    redemptions = b.c,
                    referrals = b.d,
                    notifications = b.e,
                    unreadCount = unread,
                    adminEntity = admin
                )
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserSessionData()
    )

    val adminData: StateFlow<AdminDashboardData> = combine(activeUserId, isAdminUnlocked) { uid, unlocked ->
        uid.takeIf { unlocked && !it.isNullOrBlank() }
    }.flatMapLatest { adminUid ->
        if (adminUid == null) {
            flowOf(AdminDashboardData())
        } else {
            val g1 = combine(
                adminRepo.observeAdminUsers(),
                adminRepo.observeAllTasks(),
                adminRepo.observeAllCompletions(),
                adminRepo.observeAllRewards(),
                adminRepo.observeAllRedemptions()
            ) { u, t, c, r, red -> Quint(u, t, c, r, red) }

            val g2 = combine(
                adminRepo.observeAllTransactions(),
                adminRepo.observeAllReferrals(),
                adminRepo.observeAllSettings(),
                adminRepo.observeAuditLogs(),
                _adminReport
            ) { tx, ref, set, logs, rep -> Quint(tx, ref, set, logs, rep) }

            combine(g1, g2) { a, b ->
                AdminDashboardData(
                    users = a.a,
                    tasks = a.b,
                    completions = a.c,
                    rewards = a.d,
                    redemptions = a.e,
                    transactions = b.a,
                    referrals = b.b,
                    settings = b.c,
                    auditLogs = b.d,
                    report = b.e
                )
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AdminDashboardData()
    )

    init {
        viewModelScope.launch {
            runCatching { repo.ensureSeeded() }
            _isBootstrapping.value = false
        }
    }

    // ---- Navigation & UI Helpers ----
    fun selectTab(tab: PrimaryTab) {
        _subScreen.value = SubScreen.None
        _selectedTab.value = tab
    }

    fun openSubScreen(screen: SubScreen) {
        _subScreen.value = screen
        if (screen == SubScreen.AdminPanel && _isAdminUnlocked.value) {
            refreshAdminReport()
        }
    }

    fun navigateBack(): Boolean {
        return if (_subScreen.value != SubScreen.None) {
            _subScreen.value = SubScreen.None
            true
        } else if (_selectedTab.value != PrimaryTab.HOME) {
            _selectedTab.value = PrimaryTab.HOME
            true
        } else {
            false
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearIssuedVerificationCode() {
        _lastIssuedVerificationCode.value = null
    }

    fun showMessage(msg: String, isError: Boolean = false) {
        _feedback.value = FeedbackBanner(message = msg, isError = isError)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { sessionManager.setThemeMode(mode) }
    }

    fun cycleThemeMode() {
        val next = when (themeMode.value) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    // ---- Auth Actions ----
    fun register(
        fullName: String,
        username: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String,
        referralCode: String
    ) = launchBusy {
        repo.registerAccount(
            fullName = fullName,
            username = username,
            email = email,
            password = password,
            securityQuestion = securityQuestion,
            securityAnswer = securityAnswer,
            referralCodeInput = referralCode,
            deviceFingerprintHash = deviceFingerprintHash
        ).onSuccess { (user, code) ->
            _lastIssuedVerificationCode.value = code
            sessionManager.setActiveUserId(user.id)
            _selectedTab.value = PrimaryTab.HOME
            _subScreen.value = SubScreen.None
            showMessage("مرحباً ${user.fullName}! تم إنشاء حسابك برصيد 0 نقطة.")
        }.onFailure {
            showMessage(it.message ?: "تعذر إنشاء الحساب.", isError = true)
        }
    }

    fun login(email: String, password: String) = launchBusy {
        repo.login(email, password).onSuccess { user ->
            _isAdminUnlocked.value = false
            sessionManager.setActiveUserId(user.id)
            _selectedTab.value = PrimaryTab.HOME
            _subScreen.value = SubScreen.None
            showMessage("أهلاً بعودتك، ${user.fullName}")
        }.onFailure {
            showMessage(it.message ?: "فشل تسجيل الدخول.", isError = true)
        }
    }

    fun logout() = launchBusy {
        _isAdminUnlocked.value = false
        _adminReport.value = null
        _lastIssuedVerificationCode.value = null
        _subScreen.value = SubScreen.None
        _selectedTab.value = PrimaryTab.HOME
        sessionManager.setActiveUserId(null)
        showMessage("تم تسجيل الخروج بأمان.")
    }

    fun lookupSecurityQuestion(email: String, onFound: (String) -> Unit) = launchBusy {
        repo.lookupSecurityQuestion(email)
            .onSuccess(onFound)
            .onFailure { showMessage(it.message ?: "تعذر العثور على الحساب.", isError = true) }
    }

    fun resetPassword(email: String, answer: String, newPassword: String, onDone: () -> Unit) = launchBusy {
        repo.resetPasswordWithSecurityAnswer(email, answer, newPassword)
            .onSuccess {
                showMessage("تم تحديث كلمة المرور بنجاح. يمكنك تسجيل الدخول الآن.")
                onDone()
            }
            .onFailure { showMessage(it.message ?: "تعذر إعادة تعيين كلمة المرور.", isError = true) }
    }

    fun changePassword(current: String, newPass: String, onDone: () -> Unit) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.changePassword(uid, current, newPass)
            .onSuccess {
                showMessage("تم تغيير كلمة المرور بنجاح.")
                onDone()
            }
            .onFailure { showMessage(it.message ?: "تعذر تغيير كلمة المرور.", isError = true) }
    }

    fun requestVerificationCode() = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.requestNewVerificationCode(uid)
            .onSuccess { code ->
                _lastIssuedVerificationCode.value = code
                showMessage("تم إنشاء رمز التحقق المحلي.")
            }
            .onFailure { showMessage(it.message ?: "خطأ في توليد الرمز.", isError = true) }
    }

    fun verifyAccount(code: String, onDone: () -> Unit = {}) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.verifyAccountWithCode(uid, code)
            .onSuccess {
                _lastIssuedVerificationCode.value = null
                showMessage("تم توثيق حسابك بنجاح!")
                onDone()
            }
            .onFailure { showMessage(it.message ?: "رمز التحقق غير صحيح.", isError = true) }
    }

    fun updateProfile(fullName: String, username: String, phone: String?, avatarUri: String?) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.updateProfile(uid, fullName, username, phone, avatarUri)
            .onSuccess { showMessage("تم حفظ بيانات الملف الشخصي.") }
            .onFailure { showMessage(it.message ?: "تعذر تحديث البيانات.", isError = true) }
    }

    // ---- Rewards & Tasks ----
    fun claimDailyBonus() = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.claimDailyBonus(uid)
            .onSuccess { pts -> showMessage("مبارك! تمت إضافة $pts نقطة كمكافأة يومية.") }
            .onFailure { showMessage(it.message ?: "تعذر استلام المكافأة.", isError = true) }
    }

    fun submitTask(
        taskId: String,
        quizAnswers: List<Int> = emptyList(),
        proof: String = "",
        ssvTxId: String = "",
        onDone: () -> Unit = {}
    ) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.submitTaskCompletion(uid, taskId, quizAnswers, proof, ssvTxId)
            .onSuccess { comp ->
                val msg = if (comp.status == CompletionStatus.VERIFIED.raw) {
                    "تم التحقق وإضافة +${comp.pointsAwarded} نقطة إلى رصيدك المتاح!"
                } else {
                    "تم إرسال طلب التحقق! أُضيفت ${comp.pointsAwarded} نقطة كـ (معلّقة) بانتظار مراجعة الإدارة."
                }
                showMessage(msg)
                onDone()
            }
            .onFailure { showMessage(it.message ?: "تعذر إكمال المهمة.", isError = true) }
    }

    fun submitRedemption(rewardId: String, phone: String, onDone: (RedemptionRequestEntity) -> Unit) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        repo.submitRedemptionRequest(uid, rewardId, phone)
            .onSuccess { req ->
                showMessage("تم تسجيل الطلب رقم ${req.referenceNumber} للمراجعة (${req.status}).")
                onDone(req)
            }
            .onFailure { showMessage(it.message ?: "تعذر إرسال طلب الاستبدال.", isError = true) }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val uid = activeUserId.value ?: return
        viewModelScope.launch { repo.markAllNotificationsRead(uid) }
    }

    // ---- Protected Admin Actions ----
    fun claimInitialAdmin(passcode: String, onSuccess: () -> Unit) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        adminRepo.claimInitialAdmin(uid, passcode)
            .onSuccess {
                _isAdminUnlocked.value = true
                refreshAdminReport()
                showMessage("تم تفعيل حساب المدير العام الأول بنجاح وإغلاق بوابة التأسيس.")
                onSuccess()
            }
            .onFailure { showMessage(it.message ?: "تعذر تفعيل الإدارة.", isError = true) }
    }

    fun unlockAdmin(passcode: String, onSuccess: () -> Unit) = launchBusy {
        val uid = activeUserId.value ?: return@launchBusy
        adminRepo.verifyAdminPasscode(uid, passcode)
            .onSuccess {
                _isAdminUnlocked.value = true
                refreshAdminReport()
                onSuccess()
            }
            .onFailure { showMessage(it.message ?: "رمز العبور غير صحيح.", isError = true) }
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
        if (_subScreen.value == SubScreen.AdminPanel) {
            _subScreen.value = SubScreen.None
        }
    }

    fun refreshAdminReport() {
        val uid = activeUserId.value ?: return
        if (!_isAdminUnlocked.value) return
        viewModelScope.launch {
            adminRepo.computeRevenueCostReport(uid).onSuccess { _adminReport.value = it }
        }
    }

    fun adminUpdateUserStatus(targetUserId: String, status: AccountStatus) = launchAdmin { adminUid ->
        adminRepo.updateUserStatus(adminUid, targetUserId, status)
            .onSuccess { showMessage("تم تحديث حالة الحساب إلى ${status.labelAr}.") }
            .onFailure { showMessage(it.message ?: "فشل التحديث.", isError = true) }
    }

    fun adminToggleVerified(targetUserId: String, verified: Boolean) = launchAdmin { adminUid ->
        adminRepo.toggleUserVerified(adminUid, targetUserId, verified)
            .onSuccess { showMessage(if (verified) "تم توثيق الحساب." else "تم إلغاء التوثيق.") }
            .onFailure { showMessage(it.message ?: "فشل التحديث.", isError = true) }
    }

    fun adminGrantOrRevoke(targetUserId: String, grant: Boolean, role: AdminRole, passcode: String) =
        launchAdmin { adminUid ->
            adminRepo.grantOrRevokeAdmin(adminUid, targetUserId, grant, role, passcode)
                .onSuccess { showMessage(if (grant) "تم منح صلاحية الإدارة." else "تم إلغاء صلاحية الإدارة.") }
                .onFailure { showMessage(it.message ?: "فشل تعديل الصلاحية.", isError = true) }
        }

    fun adminSaveTask(task: TaskEntity, onDone: () -> Unit = {}) = launchAdmin { adminUid ->
        adminRepo.saveTask(adminUid, task)
            .onSuccess {
                showMessage("تم حفظ المهمة بنجاح.")
                onDone()
            }
            .onFailure { showMessage(it.message ?: "تعذر حفظ المهمة.", isError = true) }
    }

    fun adminDeleteTask(taskId: String) = launchAdmin { adminUid ->
        adminRepo.deleteTask(adminUid, taskId)
            .onSuccess { showMessage("تم حذف المهمة.") }
            .onFailure { showMessage(it.message ?: "تعذر حذف المهمة.", isError = true) }
    }

    fun adminReviewCompletion(completionId: String, approve: Boolean, note: String) = launchAdmin { adminUid ->
        adminRepo.reviewPendingCompletion(adminUid, completionId, approve, note)
            .onSuccess {
                refreshAdminReport()
                showMessage(if (approve) "تم اعتماد المهمة وإضافة النقاط." else "تم رفض المهمة وإلغاء النقاط المعلقة.")
            }
            .onFailure { showMessage(it.message ?: "فشل المراجعة.", isError = true) }
    }

    fun adminSaveReward(reward: RewardEntity, onDone: () -> Unit = {}) = launchAdmin { adminUid ->
        adminRepo.saveReward(adminUid, reward)
            .onSuccess {
                showMessage("تم حفظ باقة الاتصالات.")
                onDone()
            }
            .onFailure { showMessage(it.message ?: "تعذر حفظ الباقة.", isError = true) }
    }

    fun adminDeleteReward(rewardId: String) = launchAdmin { adminUid ->
        adminRepo.deleteReward(adminUid, rewardId)
            .onSuccess { showMessage("تم حذف الباقة.") }
            .onFailure { showMessage(it.message ?: "تعذر حذف الباقة.", isError = true) }
    }

    fun adminUpdateRedemption(
        requestId: String,
        newStatus: RedemptionStatus,
        providerTxId: String,
        note: String
    ) = launchAdmin { adminUid ->
        adminRepo.updateRedemptionStatus(adminUid, requestId, newStatus, providerTxId, note)
            .onSuccess {
                refreshAdminReport()
                showMessage("تم تحديث حالة الطلب إلى ${newStatus.raw}.")
            }
            .onFailure { showMessage(it.message ?: "فشل تحديث الطلب.", isError = true) }
    }

    fun adminAdjustPoints(targetUserId: String, delta: Long, reason: String) = launchAdmin { adminUid ->
        adminRepo.adjustUserPoints(adminUid, targetUserId, delta, reason)
            .onSuccess {
                refreshAdminReport()
                showMessage("تم تعديل النقاط وتسجيل العملية في سجل التدقيق.")
            }
            .onFailure { showMessage(it.message ?: "تعذر تعديل النقاط.", isError = true) }
    }

    fun adminModerateReferral(referralId: String, approve: Boolean) = launchAdmin { adminUid ->
        adminRepo.moderateReferral(adminUid, referralId, approve)
            .onSuccess {
                refreshAdminReport()
                showMessage(if (approve) "تم اعتماد الإحالة وصرف المكافأة." else "تم رفض الإحالة.")
            }
            .onFailure { showMessage(it.message ?: "تعذر مراجعة الإحالة.", isError = true) }
    }

    fun adminSendNotification(targetUserId: String, title: String, body: String, onDone: () -> Unit = {}) =
        launchAdmin { adminUid ->
            adminRepo.sendAdminNotification(adminUid, targetUserId, title, body)
                .onSuccess {
                    showMessage("تم إرسال الإشعار بنجاح.")
                    onDone()
                }
                .onFailure { showMessage(it.message ?: "تعذر إرسال الإشعار.", isError = true) }
        }

    fun adminUpdateSetting(key: String, value: String) = launchAdmin { adminUid ->
        adminRepo.updateSetting(adminUid, key, value)
            .onSuccess { showMessage("تم حفظ الإعداد ($key).") }
            .onFailure { showMessage(it.message ?: "تعذر حفظ الإعداد.", isError = true) }
    }

    private fun launchBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun launchAdmin(block: suspend (String) -> Unit) {
        val uid = activeUserId.value
        if (uid.isNullOrBlank() || !_isAdminUnlocked.value) {
            showMessage("صلاحية مرفوضة: افتح جلسة الإدارة أولاً.", isError = true)
            return
        }
        launchBusy { block(uid) }
    }

    private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
