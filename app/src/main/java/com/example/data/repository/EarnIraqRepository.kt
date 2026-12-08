package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.remote.AdSsvVerifyRequest
import com.example.data.remote.RemoteApiClientFactory
import com.example.data.remote.TopUpOrderRequest
import com.example.security.PasswordHasher
import com.example.security.RateLimiter
import com.example.security.SecurityValidators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Central repository enforcing strict atomic database transactions for authentication,
 * task verification, points accounting, wallet balances, telecom redemptions, referrals,
 * and notifications. Regular users can NEVER mutate points directly.
 */
class EarnIraqRepository(
    private val db: EarnIraqDatabase,
    private val rateLimiter: RateLimiter,
    private val remoteFactory: RemoteApiClientFactory = RemoteApiClientFactory()
) {
    private val userDao = db.userDao()
    private val walletDao = db.walletDao()
    private val txDao = db.transactionDao()
    private val taskDao = db.taskDao()
    private val completionDao = db.taskCompletionDao()
    private val rewardDao = db.rewardDao()
    private val redemptionDao = db.redemptionDao()
    private val referralDao = db.referralDao()
    private val notificationDao = db.notificationDao()
    private val adminDao = db.adminDao()
    private val settingDao = db.appSettingDao()

    suspend fun ensureSeeded() {
        db.withTransaction {
            settingDao.insertAllIgnore(SeedCatalog.defaultSettings())
            rewardDao.insertAllIgnore(SeedCatalog.defaultRewards())
            taskDao.insertAllIgnore(SeedCatalog.defaultTasks())
        }
    }

    // ---- Reactive Streams ----
    fun observeUser(userId: String): Flow<UserEntity?> = userDao.observeUser(userId)
    fun observeWallet(userId: String): Flow<WalletEntity?> = walletDao.observeWallet(userId)
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>> =
        txDao.observeUserTransactions(userId)

    fun observeTodayEarned(userId: String): Flow<Long> {
        val startOfDayMs = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
        return txDao.observeEarnedSince(userId, startOfDayMs)
    }

    fun observeActiveTasks(): Flow<List<TaskEntity>> = taskDao.observeActiveTasks()
    fun observeUserCompletions(userId: String): Flow<List<TaskCompletionEntity>> =
        completionDao.observeUserCompletions(userId)

    fun observeActiveRewards(): Flow<List<RewardEntity>> = rewardDao.observeActiveRewards()
    fun observeUserRedemptions(userId: String): Flow<List<RedemptionRequestEntity>> =
        redemptionDao.observeUserRedemptions(userId)

    fun observeUserReferrals(userId: String): Flow<List<ReferralEntity>> =
        referralDao.observeUserReferrals(userId)

    fun observeNotifications(userId: String): Flow<List<NotificationEntity>> =
        notificationDao.observeForUser(userId)

    fun observeUnreadNotificationsCount(userId: String): Flow<Int> =
        notificationDao.observeUnreadCount(userId)

    fun observeActiveAdmin(userId: String): Flow<AdminEntity?> =
        adminDao.observeActiveAdmin(userId)

    fun observeActiveAdminCount(): Flow<Int> = adminDao.observeActiveAdminCount()

    fun observeSettingsSnapshot(): Flow<SettingKeysSnapshot> =
        settingDao.observeAll().map { parseSettings(it) }

    suspend fun getSettingsSnapshot(): SettingKeysSnapshot =
        parseSettings(settingDao.getAll())

    // ---- Authentication & Account Protection ----
    suspend fun registerAccount(
        fullName: String,
        username: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String,
        referralCodeInput: String,
        deviceFingerprintHash: String
    ): Result<Pair<UserEntity, String>> = runCatching {
        if (!rateLimiter.tryAcquire("register:$deviceFingerprintHash", maxRequests = 5, windowMs = 10 * 60_000L)) {
            error("تم تجاوز الحد المسموح لمحاولات التسجيل. يرجى الانتظار بضع دقائق.")
        }
        val cleanName = fullName.trim()
        val cleanUser = username.trim()
        val cleanEmail = SecurityValidators.normalizeEmail(email)
        val cleanQuestion = securityQuestion.trim()
        val cleanAnswer = securityAnswer.trim().lowercase()
        val cleanRef = referralCodeInput.trim().uppercase()

        require(SecurityValidators.isValidFullName(cleanName)) { "الاسم الكامل يجب أن يكون بين 2 و 60 حرفاً." }
        require(SecurityValidators.isValidUsername(cleanUser)) { "اسم المستخدم يجب أن يكون 3 إلى 24 حرفاً بدون رموز غير مسموحة." }
        require(SecurityValidators.isValidEmail(cleanEmail)) { "يرجى إدخال بريد إلكتروني صحيح." }
        SecurityValidators.validatePasswordStrength(password)?.let { error(it) }
        require(cleanQuestion.length >= 6) { "يرجى اختيار سؤال أمان صحيح." }
        require(cleanAnswer.length >= 2) { "إجابة سؤال الأمان قصيرة جداً." }

        val pwHashed = PasswordHasher.hashSecret(password)
        val ansHashed = PasswordHasher.hashSecret(cleanAnswer)
        val verifyCode = PasswordHasher.generateVerificationCode()
        val verifyHashed = PasswordHasher.hashSecret(verifyCode)
        val settings = getSettingsSnapshot()

        val createdUser = db.withTransaction {
            if (userDao.getByEmail(cleanEmail) != null) {
                error("هذا البريد الإلكتروني مسجل مسبقاً.")
            }
            if (userDao.getByUsername(cleanUser) != null) {
                error("اسم المستخدم محجوز، يرجى اختيار اسم آخر.")
            }

            val existingSameDevice = userDao.countByDeviceHash(deviceFingerprintHash)
            val isDuplicateDevice = existingSameDevice > 0
            val initialStatus = if (existingSameDevice >= 3) {
                AccountStatus.FLAGGED.raw
            } else {
                AccountStatus.ACTIVE.raw
            }

            val referrer = if (cleanRef.isNotBlank()) {
                userDao.getByReferralCode(cleanRef)
                    ?: error("رمز الإحالة غير صحيح. اتركه فارغاً إذا لم يكن لديك رمز.")
            } else null

            var generatedCode = PasswordHasher.generateReferralCode(cleanUser)
            while (userDao.getByReferralCode(generatedCode) != null) {
                generatedCode = PasswordHasher.generateReferralCode(cleanUser)
            }

            val now = System.currentTimeMillis()
            val userId = UUID.randomUUID().toString()
            val user = UserEntity(
                id = userId,
                fullName = cleanName,
                username = cleanUser,
                email = cleanEmail,
                passwordHash = pwHashed.hashBase64,
                passwordSalt = pwHashed.saltBase64,
                emailVerified = false,
                verificationCodeHash = verifyHashed.hashBase64,
                verificationCodeSalt = verifyHashed.saltBase64,
                accountStatus = initialStatus,
                referralCode = generatedCode,
                referredByCode = referrer?.referralCode,
                deviceFingerprintHash = deviceFingerprintHash,
                securityQuestion = cleanQuestion,
                securityAnswerHash = ansHashed.hashBase64,
                securityAnswerSalt = ansHashed.saltBase64,
                lastLoginAt = now,
                createdAt = now,
                updatedAt = now
            )
            userDao.insert(user)
            walletDao.insert(WalletEntity(userId = userId, updatedAt = now))

            if (referrer != null) {
                val sameDeviceFraud = referrer.deviceFingerprintHash == deviceFingerprintHash
                val refStatus = if (sameDeviceFraud) {
                    ReferralStatus.FLAGGED_DUPLICATE.raw
                } else {
                    ReferralStatus.PENDING_ACTIVITY.raw
                }
                referralDao.insert(
                    ReferralEntity(
                        id = UUID.randomUUID().toString(),
                        referrerUserId = referrer.id,
                        referredUserId = userId,
                        referredUsername = cleanUser,
                        referralCodeUsed = referrer.referralCode,
                        deviceHashMatched = sameDeviceFraud,
                        qualifiedTasksCompleted = 0,
                        requiredTasksToQualify = settings.referralRequiredTasks,
                        status = refStatus,
                        bonusPoints = settings.referralBonusPoints,
                        createdAt = now
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = referrer.id,
                        type = if (sameDeviceFraud) NotificationType.SECURITY.raw else NotificationType.ADMIN_ALERT.raw,
                        titleAr = if (sameDeviceFraud) "تنبيه إحالة من نفس الجهاز" else "تسجيل صديق جديد عبر دعوتك",
                        bodyAr = if (sameDeviceFraud) {
                            "تم رصد تسجيل ($cleanUser) من نفس الجهاز، أُحيلت الإحالة للمراجعة الأمنية لمنع التكرار."
                        } else {
                            "انضم ($cleanUser) برمز دعوتك. ستصرف المكافأة (${settings.referralBonusPoints} نقطة) بعد إكماله ${settings.referralRequiredTasks} مهام موثّقة."
                        },
                        createdAt = now
                    )
                )
            }

            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    type = NotificationType.SECURITY.raw,
                    titleAr = "أهلاً بك في Earn Iraq – اربح رصيدك",
                    bodyAr = if (isDuplicateDevice) {
                        "تم إنشاء حسابك برصيد 0 نقطة. ملاحظة أمنية: تم تسجيل أكثر من حساب على هذا الجهاز وتخضع الإحالات للمراجعة."
                    } else {
                        "تم إنشاء حسابك بنجاح برصيد 0 نقطة. يمكنك توثيق حسابك من صفحة الملف الشخصي لرفع مستوى الحماية."
                    },
                    createdAt = now
                )
            )
            user
        }
        createdUser to verifyCode
    }

    suspend fun login(email: String, password: String): Result<UserEntity> = runCatching {
        val cleanEmail = SecurityValidators.normalizeEmail(email)
        require(SecurityValidators.isValidEmail(cleanEmail)) { "يرجى إدخال بريد إلكتروني صحيح." }
        require(password.isNotEmpty()) { "يرجى إدخال كلمة المرور." }

        val rateKey = "login:$cleanEmail"
        if (!rateLimiter.tryAcquire(rateKey, maxRequests = 6, windowMs = 5 * 60_000L)) {
            val sec = rateLimiter.remainingCooldownSeconds(rateKey, 6, 5 * 60_000L)
            error("تم إيقاف المحاولات مؤقتاً لحماية حسابك. أعد المحاولة بعد $sec ثانية.")
        }

        val user = userDao.getByEmail(cleanEmail)
            ?: error("البريد الإلكتروني أو كلمة المرور غير صحيحة.")

        if (!PasswordHasher.verifySecret(password, user.passwordHash, user.passwordSalt)) {
            userDao.update(
                user.copy(
                    failedLoginAttempts = user.failedLoginAttempts + 1,
                    updatedAt = System.currentTimeMillis()
                )
            )
            error("البريد الإلكتروني أو كلمة المرور غير صحيحة.")
        }

        if (AccountStatus.fromRaw(user.accountStatus) == AccountStatus.SUSPENDED) {
            error("تم تجميد هذا الحساب من قبل الإدارة. يرجى مراجعة الدعم.")
        }

        rateLimiter.reset(rateKey)
        val now = System.currentTimeMillis()
        val updated = user.copy(
            failedLoginAttempts = 0,
            lastLoginAt = now,
            updatedAt = now
        )
        userDao.update(updated)
        updated
    }

    suspend fun lookupSecurityQuestion(email: String): Result<String> = runCatching {
        val cleanEmail = SecurityValidators.normalizeEmail(email)
        require(SecurityValidators.isValidEmail(cleanEmail)) { "يرجى إدخال بريد إلكتروني صحيح." }
        val user = userDao.getByEmail(cleanEmail) ?: error("لا يوجد حساب مسجل بهذا البريد الإلكتروني.")
        user.securityQuestion
    }

    suspend fun resetPasswordWithSecurityAnswer(
        email: String,
        securityAnswer: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        val cleanEmail = SecurityValidators.normalizeEmail(email)
        if (!rateLimiter.tryAcquire("reset:$cleanEmail", maxRequests = 5, windowMs = 10 * 60_000L)) {
            error("محاولات استعادة كثيرة. يرجى الانتظار بضع دقائق.")
        }
        SecurityValidators.validatePasswordStrength(newPassword)?.let { error(it) }
        val user = userDao.getByEmail(cleanEmail) ?: error("تعذر التحقق من بيانات الحساب.")
        val ok = PasswordHasher.verifySecret(
            securityAnswer.trim().lowercase(),
            user.securityAnswerHash,
            user.securityAnswerSalt
        )
        if (!ok) error("إجابة سؤال الأمان غير صحيحة.")

        val hashed = PasswordHasher.hashSecret(newPassword)
        val now = System.currentTimeMillis()
        db.withTransaction {
            userDao.update(
                user.copy(
                    passwordHash = hashed.hashBase64,
                    passwordSalt = hashed.saltBase64,
                    failedLoginAttempts = 0,
                    updatedAt = now
                )
            )
            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = user.id,
                    type = NotificationType.SECURITY.raw,
                    titleAr = "تم تحديث كلمة المرور",
                    bodyAr = "تم تغيير كلمة مرور حسابك بنجاح عبر سؤال الأمان.",
                    createdAt = now
                )
            )
        }
    }

    suspend fun changePassword(userId: String, currentPassword: String, newPassword: String): Result<Unit> =
        runCatching {
            val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
            if (!PasswordHasher.verifySecret(currentPassword, user.passwordHash, user.passwordSalt)) {
                error("كلمة المرور الحالية غير صحيحة.")
            }
            SecurityValidators.validatePasswordStrength(newPassword)?.let { error(it) }
            val hashed = PasswordHasher.hashSecret(newPassword)
            val now = System.currentTimeMillis()
            db.withTransaction {
                userDao.update(
                    user.copy(
                        passwordHash = hashed.hashBase64,
                        passwordSalt = hashed.saltBase64,
                        updatedAt = now
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = NotificationType.SECURITY.raw,
                        titleAr = "تم تغيير كلمة المرور",
                        bodyAr = "تم تحديث كلمة المرور الخاصة بحسابك بنجاح.",
                        createdAt = now
                    )
                )
            }
        }

    suspend fun requestNewVerificationCode(userId: String): Result<String> = runCatching {
        val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
        val code = PasswordHasher.generateVerificationCode()
        val hashed = PasswordHasher.hashSecret(code)
        userDao.update(
            user.copy(
                verificationCodeHash = hashed.hashBase64,
                verificationCodeSalt = hashed.saltBase64,
                updatedAt = System.currentTimeMillis()
            )
        )
        code
    }

    suspend fun verifyAccountWithCode(userId: String, code: String): Result<Unit> = runCatching {
        val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
        val hash = user.verificationCodeHash ?: error("اطلب رمز تحقق جديد أولاً.")
        val salt = user.verificationCodeSalt ?: error("اطلب رمز تحقق جديد أولاً.")
        if (!PasswordHasher.verifySecret(code.trim(), hash, salt)) {
            error("رمز التحقق غير صحيح.")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            userDao.update(
                user.copy(
                    emailVerified = true,
                    verificationCodeHash = null,
                    verificationCodeSalt = null,
                    updatedAt = now
                )
            )
            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    type = NotificationType.SECURITY.raw,
                    titleAr = "تم توثيق حسابك بنجاح",
                    bodyAr = "حسابك الآن موثّق ومؤهّل للاستبدال ومستوى حماية أعلى.",
                    createdAt = now
                )
            )
        }
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        username: String,
        phoneNumber: String?,
        avatarUri: String?
    ): Result<Unit> = runCatching {
        val cleanName = fullName.trim()
        val cleanUser = username.trim()
        require(SecurityValidators.isValidFullName(cleanName)) { "الاسم الكامل يجب أن يكون بين 2 و 60 حرفاً." }
        require(SecurityValidators.isValidUsername(cleanUser)) { "اسم المستخدم غير صالح." }
        val cleanPhone = phoneNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
            SecurityValidators.normalizeIraqiPhone(it)
        }
        if (cleanPhone != null && (cleanPhone.length != 11 || !cleanPhone.startsWith("07"))) {
            error("رقم الهاتف العراقي يجب أن يبدأ بـ 07 ويتكون من 11 رقماً.")
        }

        db.withTransaction {
            val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
            val conflict = userDao.getByUsername(cleanUser)
            if (conflict != null && conflict.id != userId) {
                error("اسم المستخدم مستخدم بالفعل.")
            }
            userDao.update(
                user.copy(
                    fullName = cleanName,
                    username = cleanUser,
                    phoneNumber = cleanPhone,
                    avatarUri = avatarUri ?: user.avatarUri,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // ---- Daily Login Bonus (Atomic & Deduplicated per Baghdad Day) ----
    suspend fun claimDailyBonus(userId: String, nowMs: Long = System.currentTimeMillis()): Result<Long> =
        runCatching {
            val settings = getSettingsSnapshot()
            if (settings.maintenanceMode) error("التطبيق في وضع الصيانة حالياً.")

            val today = Formatters.todayKey(nowMs)
            val yesterday = Formatters.yesterdayKey(nowMs)

            db.withTransaction {
                val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
                if (AccountStatus.fromRaw(user.accountStatus) == AccountStatus.SUSPENDED) {
                    error("الحساب مجمّد.")
                }
                if (user.lastDailyBonusDay == today) {
                    error("لقد استلمت المكافأة اليومية لهذا اليوم بالفعل. عد غداً!")
                }
                val newStreak = if (user.lastDailyBonusDay == yesterday) {
                    (user.dailyStreak % 7) + 1
                } else {
                    1
                }
                val bonus = settings.dailyBonusPoints + ((newStreak - 1) * settings.streakBonusStep)
                val wallet = walletDao.getWallet(userId) ?: error("المحفظة غير موجودة.")
                val newAvailable = wallet.availablePoints + bonus
                val ref = PasswordHasher.generateReferenceNumber("DLY")

                userDao.update(
                    user.copy(
                        dailyStreak = newStreak,
                        lastDailyBonusDay = today,
                        updatedAt = nowMs
                    )
                )
                walletDao.update(
                    wallet.copy(
                        totalEarnedPoints = wallet.totalEarnedPoints + bonus,
                        availablePoints = newAvailable,
                        updatedAt = nowMs
                    )
                )
                txDao.insert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = TransactionType.DAILY_BONUS.raw,
                        pointsDelta = bonus,
                        balanceAfter = newAvailable,
                        status = "COMPLETED",
                        referenceCode = ref,
                        titleAr = "المكافأة اليومية (اليوم $newStreak من 7)",
                        descriptionAr = "مكافأة تسجيل الدخول المنتظم بتاريخ $today",
                        createdAt = nowMs
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = NotificationType.DAILY_REWARD.raw,
                        titleAr = "تمت إضافة $bonus نقطة!",
                        bodyAr = "استلمت مكافأة الدخول اليومي (سلسلة $newStreak أيام).",
                        relatedRef = ref,
                        createdAt = nowMs
                    )
                )
                bonus
            }
        }

    // ---- Central Verified Task Submission (Strict Deduplication via UNIQUE constraint) ----
    suspend fun submitTaskCompletion(
        userId: String,
        taskId: String,
        selectedQuizAnswers: List<Int> = emptyList(),
        proofReference: String = "",
        ssvTransactionId: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): Result<TaskCompletionEntity> = runCatching {
        if (!rateLimiter.tryAcquire("task:$userId", maxRequests = 12, windowMs = 60_000L, nowMs = nowMs)) {
            error("يرجى التمهل قليلاً قبل إرسال مهمة جديدة.")
        }
        val settings = getSettingsSnapshot()
        if (settings.maintenanceMode) error("التطبيق في وضع الصيانة حالياً.")

        val task = taskDao.getById(taskId) ?: error("المهمة غير موجودة.")
        if (!task.active) error("هذه المهمة غير مفعّلة حالياً.")

        val windowKey = if (task.isDailyRepeatable) Formatters.todayKey(nowMs) else "ONCE"
        val mode = VerificationMode.fromRaw(task.verificationMode)

        // Pre-check SSV remotely OUTSIDE the SQLite transaction if required
        var remoteSsvToken: String? = null
        var remoteSsvPoints: Long = task.pointsReward
        if (mode == VerificationMode.AD_SSV_REQUIRED) {
            if (!settings.adSsvEnabled || settings.adSsvEndpoint.isBlank()) {
                error("لم يتم ربط خادم التحقق من الإعلانات (SSV) بعد. لا يُسمح بإضافة نقاط للإعلانات دون تحقق حقيقي من الخادم.")
            }
            if (ssvTransactionId.trim().length < 6) {
                error("يرجى إدخال رمز معاملة SSV الصادر عن شبكة الإعلانات للتحقق من الخادم.")
            }
            val api = remoteFactory.createIfConfigured(settings.adSsvEndpoint)
                ?: error("رابط خادم SSV غير صالح (يجب أن يكون HTTPS عام).")
            val resp = runCatching {
                api.verifyRewardedAdSsv(
                    AdSsvVerifyRequest(
                        userId = userId,
                        taskId = taskId,
                        adNetwork = task.sourceProvider,
                        ssvTransactionId = ssvTransactionId.trim()
                    )
                )
            }.getOrElse {
                error("تعذر الاتصال بخادم التحقق من الإعلانات: ${it.localizedMessage ?: "خطأ شبكة"}")
            }
            val body = resp.body()
            if (!resp.isSuccessful || body == null || !body.verified) {
                error(body?.reason ?: "رفض خادم التحقق (SSV) عملية الإعلان. لم تُضف أي نقاط.")
            }
            remoteSsvToken = body.verificationToken ?: ssvTransactionId.trim()
            if (body.pointsAwarded > 0L) remoteSsvPoints = body.pointsAwarded
        }

        // Validate Quiz or Proof deterministically
        val (status, pointsAwarded, cleanProof, verificationToken) = when (mode) {
            VerificationMode.DAILY_CHECKIN -> {
                if (task.id == "task_login_daily_streak") {
                    // Route through dedicated streak bonus for consistency
                    val claimed = claimDailyBonus(userId, nowMs).getOrThrow()
                    return@runCatching TaskCompletionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        taskId = task.id,
                        taskTitleAr = task.titleAr,
                        completionWindowKey = windowKey,
                        status = CompletionStatus.VERIFIED.raw,
                        pointsAwarded = claimed,
                        estimatedRevenueIqd = task.estimatedRevenueIqd,
                        verificationToken = "STREAK-$windowKey",
                        createdAt = nowMs,
                        verifiedAt = nowMs
                    )
                }
                Quad(
                    CompletionStatus.VERIFIED,
                    task.pointsReward,
                    "checkin:$windowKey",
                    PasswordHasher.generateReferenceNumber("CHK")
                )
            }
            VerificationMode.QUIZ_VERIFIED -> {
                val questions = QuizCodec.decode(task.quizPayload)
                require(questions.isNotEmpty()) { "لا توجد أسئلة مهيأة لهذه المهمة." }
                require(selectedQuizAnswers.size == questions.size) { "يرجى الإجابة عن جميع الأسئلة." }
                val correctCount = questions.indices.count { i -> selectedQuizAnswers[i] == questions[i].correctIndex }
                val percent = (correctCount * 100) / questions.size
                if (percent < task.minPassPercent) {
                    error("أجبت على $correctCount من ${questions.size} ($percent%). الحد المطلوب للنجاح هو ${task.minPassPercent}%.")
                }
                Quad(
                    CompletionStatus.VERIFIED,
                    task.pointsReward,
                    "score:$correctCount/${questions.size}",
                    PasswordHasher.generateReferenceNumber("QZ")
                )
            }
            VerificationMode.AD_SSV_REQUIRED -> {
                Quad(
                    CompletionStatus.VERIFIED,
                    remoteSsvPoints,
                    "ssv:${ssvTransactionId.trim()}",
                    remoteSsvToken ?: PasswordHasher.generateReferenceNumber("SSV")
                )
            }
            VerificationMode.SURVEY_WEBHOOK_OR_REVIEW,
            VerificationMode.MANUAL_REVIEW -> {
                val trimmed = proofReference.trim()
                require(trimmed.length in 4..180) {
                    "يرجى إدخال رمز إتمام أو مرجع صالح (4 إلى 180 حرفاً) لإحالة المهمة للمراجعة."
                }
                Quad(
                    CompletionStatus.PENDING_REVIEW,
                    task.pointsReward,
                    trimmed,
                    PasswordHasher.generateReferenceNumber("REV")
                )
            }
            VerificationMode.REFERRAL_RULE -> {
                error("تُضاف مكافأة الإحالة تلقائياً عند تسجيل صديق جديد برمزك وإكماله شروط النشاط.")
            }
        }

        db.withTransaction {
            val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
            if (AccountStatus.fromRaw(user.accountStatus) == AccountStatus.SUSPENDED) {
                error("الحساب مجمّد.")
            }

            val existing = completionDao.findByUniqueKey(userId, taskId, windowKey)
            if (existing != null) {
                error(
                    if (task.isDailyRepeatable) {
                        "تم تسجيل هذه المهمة اليوم بالفعل ولا يمكن تكرار المكافأة."
                    } else {
                        "لقد أكملت هذه المهمة مسبقاً ولا يمكن إضافة النقاط مرتين."
                    }
                )
            }

            val wallet = walletDao.getWallet(userId) ?: error("المحفظة غير موجودة.")
            val completion = TaskCompletionEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                taskId = task.id,
                taskTitleAr = task.titleAr,
                completionWindowKey = windowKey,
                status = status.raw,
                proofPayload = cleanProof,
                pointsAwarded = pointsAwarded,
                estimatedRevenueIqd = task.estimatedRevenueIqd,
                verificationToken = verificationToken,
                createdAt = nowMs,
                verifiedAt = if (status == CompletionStatus.VERIFIED) nowMs else null
            )
            completionDao.insert(completion)

            val txType = when (TaskCategory.fromRaw(task.category)) {
                TaskCategory.EDUCATIONAL_QUIZ, TaskCategory.QUESTIONS -> TransactionType.QUIZ_REWARD
                TaskCategory.SURVEY -> TransactionType.SURVEY_REWARD
                TaskCategory.REWARDED_AD -> TransactionType.AD_REWARD
                TaskCategory.PARTNER_OFFER -> TransactionType.PARTNER_OFFER
                TaskCategory.LOGIN_BONUS -> TransactionType.LOGIN_REWARD
                else -> TransactionType.TASK_REWARD
            }

            if (status == CompletionStatus.VERIFIED) {
                val newAvail = wallet.availablePoints + pointsAwarded
                walletDao.update(
                    wallet.copy(
                        totalEarnedPoints = wallet.totalEarnedPoints + pointsAwarded,
                        availablePoints = newAvail,
                        updatedAt = nowMs
                    )
                )
                txDao.insert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = txType.raw,
                        pointsDelta = pointsAwarded,
                        balanceAfter = newAvail,
                        status = "COMPLETED",
                        referenceCode = verificationToken,
                        titleAr = task.titleAr,
                        descriptionAr = "مكافأة موثّقة من: ${task.sourceProvider}",
                        createdAt = nowMs
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = NotificationType.POINTS_ADDED.raw,
                        titleAr = "تمت إضافة $pointsAwarded نقطة",
                        bodyAr = "اكتمل التحقق من مهمة (${task.titleAr}) وأُضيفت النقاط لرصيدك المتاح.",
                        relatedRef = verificationToken,
                        createdAt = nowMs
                    )
                )
                evaluateReferralQualificationLocked(userId, nowMs)
            } else {
                // Pending manual review — goes to pendingPoints ONLY, never availablePoints until Admin approves!
                walletDao.update(
                    wallet.copy(
                        pendingPoints = wallet.pendingPoints + pointsAwarded,
                        updatedAt = nowMs
                    )
                )
                txDao.insert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = txType.raw,
                        pointsDelta = pointsAwarded,
                        balanceAfter = wallet.availablePoints,
                        status = "PENDING",
                        referenceCode = verificationToken,
                        titleAr = "${task.titleAr} (بانتظار المراجعة)",
                        descriptionAr = "مرجع الإثبات: $cleanProof — تُفعّل النقاط بعد تحقق الإدارة.",
                        createdAt = nowMs
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = NotificationType.NEW_TASK.raw,
                        titleAr = "تم استلام طلب التحقق",
                        bodyAr = "أُدرجت $pointsAwarded نقطة كـ (نقاط معلقة) لمهمة (${task.titleAr}) بانتظار المراجعة.",
                        relatedRef = verificationToken,
                        createdAt = nowMs
                    )
                )
            }
            completion
        }
    }

    /**
     * Checks whether a newly verified task satisfies an active non-duplicate referral.
     * Must be invoked inside a Room transaction.
     */
    internal suspend fun evaluateReferralQualificationLocked(referredUserId: String, nowMs: Long) {
        val referral = referralDao.getByReferredUser(referredUserId) ?: return
        if (referral.status != ReferralStatus.PENDING_ACTIVITY.raw) return
        if (referral.deviceHashMatched) return // Anti-fraud block

        val verifiedCount = completionDao.countVerifiedForUser(referredUserId)
        if (verifiedCount >= referral.requiredTasksToQualify) {
            val referrerWallet = walletDao.getWallet(referral.referrerUserId) ?: return
            val newAvail = referrerWallet.availablePoints + referral.bonusPoints
            val refCode = PasswordHasher.generateReferenceNumber("REF")

            referralDao.update(
                referral.copy(
                    qualifiedTasksCompleted = verifiedCount,
                    status = ReferralStatus.QUALIFIED_PAID.raw,
                    paidAt = nowMs
                )
            )
            walletDao.update(
                referrerWallet.copy(
                    totalEarnedPoints = referrerWallet.totalEarnedPoints + referral.bonusPoints,
                    availablePoints = newAvail,
                    updatedAt = nowMs
                )
            )
            txDao.insert(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = referral.referrerUserId,
                    type = TransactionType.REFERRAL_BONUS.raw,
                    pointsDelta = referral.bonusPoints,
                    balanceAfter = newAvail,
                    status = "COMPLETED",
                    referenceCode = refCode,
                    titleAr = "مكافأة إحالة (${referral.referredUsername})",
                    descriptionAr = "أكمل صديقك شروط النشاط ($verifiedCount مهام موثّقة).",
                    createdAt = nowMs
                )
            )
            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = referral.referrerUserId,
                    type = NotificationType.POINTS_ADDED.raw,
                    titleAr = "مكافأة إحالة: +${referral.bonusPoints} نقطة!",
                    bodyAr = "تأهّلت إحالة (${referral.referredUsername}) بعد إتمام شروط النشاط.",
                    relatedRef = refCode,
                    createdAt = nowMs
                )
            )
        } else {
            referralDao.update(referral.copy(qualifiedTasksCompleted = verifiedCount))
        }
    }

    // ---- Iraqi Telecom Redemption (Atomic Deduction + Manual Review / Optional Official API) ----
    suspend fun submitRedemptionRequest(
        userId: String,
        rewardId: String,
        rawPhoneNumber: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<RedemptionRequestEntity> = runCatching {
        if (!rateLimiter.tryAcquire("redeem:$userId", maxRequests = 5, windowMs = 10 * 60_000L, nowMs = nowMs)) {
            error("طلبات استبدال متكررة بسرعة. يرجى الانتظار قليلاً.")
        }
        val settings = getSettingsSnapshot()
        if (settings.maintenanceMode) error("التطبيق في وضع الصيانة حالياً.")

        val reward = rewardDao.getById(rewardId) ?: error("باقة الرصيد غير موجودة.")
        if (!reward.active) error("هذه الباقة غير متاحة حالياً.")
        val carrier = CarrierType.fromRaw(reward.carrier)

        val (phoneValid, phoneOrError) = SecurityValidators.validateIraqiPhoneForCarrier(rawPhoneNumber, carrier)
        if (!phoneValid) error(phoneOrError)
        val normalizedPhone = phoneOrError

        if (reward.pointsCost < settings.minRedemptionPoints) {
            error("الحد الأدنى للاستبدال هو ${Formatters.formatNumber(settings.minRedemptionPoints)} نقطة.")
        }

        val referenceNumber = PasswordHasher.generateReferenceNumber("IQ")

        // Atomic hold inside Room transaction FIRST to stop double-spending races
        val created = db.withTransaction {
            val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
            if (AccountStatus.fromRaw(user.accountStatus) == AccountStatus.SUSPENDED) {
                error("الحساب مجمّد ولا يمكنه الاستبدال.")
            }
            val since24h = nowMs - (24L * 60L * 60L * 1000L)
            val todayCount = redemptionDao.countUserRequestsSince(userId, since24h)
            if (todayCount >= settings.maxRedemptionsPerDay) {
                error("وصلت للحد اليومي لطلبات الاستبدال (${settings.maxRedemptionsPerDay} طلبات).")
            }

            val wallet = walletDao.getWallet(userId) ?: error("المحفظة غير موجودة.")
            if (wallet.availablePoints < reward.pointsCost) {
                error("رصيدك المتاح غير كافٍ. المطلوب ${Formatters.formatNumber(reward.pointsCost)} نقطة.")
            }

            val newAvail = wallet.availablePoints - reward.pointsCost
            walletDao.update(
                wallet.copy(
                    availablePoints = newAvail,
                    pendingPoints = wallet.pendingPoints + reward.pointsCost,
                    updatedAt = nowMs
                )
            )

            val request = RedemptionRequestEntity(
                id = UUID.randomUUID().toString(),
                referenceNumber = referenceNumber,
                userId = userId,
                userDisplayName = user.fullName,
                rewardId = reward.id,
                carrier = reward.carrier,
                packageTitleAr = reward.packageTitleAr,
                amountIqd = reward.amountIqd,
                providerCostIqd = reward.providerCostIqd,
                phoneNumber = normalizedPhone,
                pointsDeducted = reward.pointsCost,
                status = RedemptionStatus.PENDING.raw,
                fulfillmentMode = "MANUAL_ADMIN_REVIEW",
                adminNote = "بانتظار المراجعة اليدوية من الإدارة — لم يُرسل الرصيد بعد.",
                createdAt = nowMs,
                updatedAt = nowMs
            )
            redemptionDao.insert(request)

            txDao.insert(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    type = TransactionType.REDEMPTION_HOLD.raw,
                    pointsDelta = -reward.pointsCost,
                    balanceAfter = newAvail,
                    status = "PENDING",
                    referenceCode = referenceNumber,
                    titleAr = "طلب شحن ${reward.packageTitleAr}",
                    descriptionAr = "رقم الهاتف: $normalizedPhone — الحالة: Pending (مراجعة الإدارة)",
                    createdAt = nowMs
                )
            )
            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    type = NotificationType.REDEMPTION_UPDATE.raw,
                    titleAr = "تم استلام طلب الشحن ($referenceNumber)",
                    bodyAr = "طُلب ${reward.packageTitleAr} للرقم $normalizedPhone وأُحيل للمراجعة اليدوية.",
                    relatedRef = referenceNumber,
                    createdAt = nowMs
                )
            )
            request
        }

        // If an official HTTPS backend proxy URL is configured, forward to it transparently.
        // Never pretend success if the API is absent or unreachable!
        val api = remoteFactory.createIfConfigured(settings.backendApiUrl)
        if (api != null && !reward.requiresManualReview) {
            val remoteResult = runCatching {
                api.submitTopUp(
                    TopUpOrderRequest(
                        referenceNumber = created.referenceNumber,
                        carrier = created.carrier,
                        sku = reward.providerSku,
                        phoneNumber = created.phoneNumber,
                        amountIqd = created.amountIqd
                    )
                )
            }.getOrNull()
            val body = remoteResult?.body()
            if (remoteResult != null && remoteResult.isSuccessful && body != null && body.accepted) {
                val updated = created.copy(
                    status = RedemptionStatus.PROCESSING.raw,
                    fulfillmentMode = "OFFICIAL_API",
                    providerTransactionId = body.providerTransactionId,
                    adminNote = body.message ?: "تم إرسال الطلب لبوابة الشحن الرسمية (Processing).",
                    updatedAt = System.currentTimeMillis()
                )
                redemptionDao.update(updated)
                return@runCatching updated
            }
        }
        created
    }

    // ---- Notifications ----
    suspend fun markNotificationRead(id: String) = notificationDao.markRead(id)
    suspend fun markAllNotificationsRead(userId: String) = notificationDao.markAllRead(userId)

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        fun parseSettings(rows: List<AppSettingEntity>): SettingKeysSnapshot {
            val map = rows.associate { it.key to it.value }
            return SettingKeysSnapshot(
                minRedemptionPoints = map["min_redemption_points"]?.toLongOrNull() ?: 5000L,
                iqdPerPoint = map["iqd_per_point"]?.toDoubleOrNull() ?: 1.0,
                dailyBonusPoints = map["daily_bonus_points"]?.toLongOrNull() ?: 25L,
                streakBonusStep = map["streak_bonus_step"]?.toLongOrNull() ?: 10L,
                referralBonusPoints = map["referral_bonus_points"]?.toLongOrNull() ?: 150L,
                referralRequiredTasks = map["referral_required_tasks"]?.toIntOrNull() ?: 2,
                maxRedemptionsPerDay = map["max_redemptions_per_day"]?.toIntOrNull() ?: 3,
                adDailyCap = map["ad_daily_cap"]?.toIntOrNull() ?: 5,
                adRewardPoints = map["ad_reward_points"]?.toLongOrNull() ?: 15L,
                adEcpmIqd = map["ad_ecpm_iqd"]?.toLongOrNull() ?: 3200L,
                adSsvEnabled = map["ad_ssv_enabled"]?.toBooleanStrictOrNull() ?: false,
                adSsvEndpoint = map["ad_ssv_endpoint"].orEmpty(),
                backendApiUrl = map["backend_api_url"].orEmpty(),
                fcmConfigured = map["fcm_configured"]?.toBooleanStrictOrNull() ?: false,
                maintenanceMode = map["maintenance_mode"]?.toBooleanStrictOrNull() ?: false
            )
        }
    }
}
