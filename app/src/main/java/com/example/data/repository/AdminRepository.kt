package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.data.model.*
import com.example.security.PasswordHasher
import com.example.security.SecurityValidators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

/**
 * Strictly permission-guarded repository powering all 15 Admin Panel features.
 * Every privileged mutation verifies active membership inside the `admins` table
 * AND writes an immutable record to `audit_logs`.
 */
class AdminRepository(
    private val db: EarnIraqDatabase,
    private val coreRepo: EarnIraqRepository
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
    private val auditDao = db.auditLogDao()

    // ---- One-Time First-Run Admin Claim (Locks immediately once first admin exists!) ----
    suspend fun claimInitialAdmin(userId: String, adminPasscode: String): Result<Unit> = runCatching {
        SecurityValidators.validatePasswordStrength(adminPasscode)?.let {
            error("رمز عبور الإدارة ضعيف: $it")
        }
        val hashed = PasswordHasher.hashSecret(adminPasscode)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val count = adminDao.countActiveAdmins()
            if (count > 0) {
                error("تم تعيين مدير النظام مسبقاً. اطلب من المدير العام منحك الصلاحية.")
            }
            val user = userDao.getById(userId) ?: error("الحساب غير موجود.")
            adminDao.upsert(
                AdminEntity(
                    userId = userId,
                    role = AdminRole.SUPER_ADMIN.raw,
                    active = true,
                    passcodeHash = hashed.hashBase64,
                    passcodeSalt = hashed.saltBase64,
                    grantedByUserId = userId,
                    createdAt = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    adminUserId = userId,
                    adminName = user.fullName,
                    action = "CLAIM_INITIAL_SUPER_ADMIN",
                    targetType = "ADMIN",
                    targetId = userId,
                    detailsAr = "تفعيل حساب المدير العام الأول وإغلاق بوابة التأسيس.",
                    createdAt = now
                )
            )
        }
    }

    suspend fun verifyAdminPasscode(userId: String, passcode: String): Result<AdminEntity> = runCatching {
        val admin = adminDao.getActiveAdmin(userId)
            ?: error("صلاحية مرفوضة: ليس لديك حساب مدير نشط.")
        if (!PasswordHasher.verifySecret(passcode, admin.passcodeHash, admin.passcodeSalt)) {
            error("رمز عبور لوحة الإدارة غير صحيح.")
        }
        admin
    }

    private suspend fun requireAdminLocked(adminUserId: String): Pair<AdminEntity, UserEntity> {
        val admin = adminDao.getActiveAdmin(adminUserId)
            ?: error("غير مصرح لك بالوصول: صلاحيات الإدارة مطلوبة.")
        val user = userDao.getById(adminUserId)
            ?: error("حساب المدير غير موجود.")
        if (AccountStatus.fromRaw(user.accountStatus) == AccountStatus.SUSPENDED) {
            error("حساب المدير مجمّد.")
        }
        return admin to user
    }

    private suspend fun logActionLocked(
        adminUser: UserEntity,
        action: String,
        targetType: String,
        targetId: String,
        detailsAr: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        auditDao.insert(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                adminUserId = adminUser.id,
                adminName = adminUser.fullName,
                action = action,
                targetType = targetType,
                targetId = targetId,
                detailsAr = detailsAr,
                createdAt = nowMs
            )
        )
    }

    // ---- Reactive Streams for Admin Dashboard ----
    fun observeAdminUsers(): Flow<List<AdminUserRow>> = combine(
        userDao.observeAllUsers(),
        walletDao.observeAllWallets(),
        adminDao.observeAllAdmins()
    ) { users, wallets, admins ->
        val walletMap = wallets.associateBy { it.userId }
        val adminMap = admins.filter { it.active }.associateBy { it.userId }
        val deviceCounts = users.groupingBy { it.deviceFingerprintHash }.eachCount()
        users.map { u ->
            val w = walletMap[u.id]
            val a = adminMap[u.id]
            AdminUserRow(
                userId = u.id,
                fullName = u.fullName,
                username = u.username,
                email = u.email,
                emailVerified = u.emailVerified,
                status = AccountStatus.fromRaw(u.accountStatus),
                isAdmin = a != null,
                adminRole = a?.let { AdminRole.fromRaw(it.role) },
                availablePoints = w?.availablePoints ?: 0L,
                pendingPoints = w?.pendingPoints ?: 0L,
                totalEarnedPoints = w?.totalEarnedPoints ?: 0L,
                duplicateDeviceCount = deviceCounts[u.deviceFingerprintHash] ?: 1,
                createdAt = u.createdAt
            )
        }
    }

    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    fun observeAllCompletions(): Flow<List<TaskCompletionEntity>> = completionDao.observeAllCompletions()
    fun observeAllRewards(): Flow<List<RewardEntity>> = rewardDao.observeAllRewards()
    fun observeAllRedemptions(): Flow<List<RedemptionRequestEntity>> = redemptionDao.observeAllRedemptions()
    fun observeAllTransactions(): Flow<List<TransactionEntity>> = txDao.observeAllTransactions()
    fun observeAllReferrals(): Flow<List<ReferralEntity>> = referralDao.observeAllReferrals()
    fun observeAllSettings(): Flow<List<AppSettingEntity>> = settingDao.observeAll()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = auditDao.observeAll()

    // 13. Revenue & Cost Report (Real Database Totals — ZERO Fabricated Numbers!)
    suspend fun computeRevenueCostReport(adminUserId: String): Result<RevenueCostReport> = runCatching {
        requireAdminLocked(adminUserId)
        val revenue = completionDao.sumVerifiedRevenueIqd()
        val completedCost = redemptionDao.sumCompletedCostIqd()
        val pendingCost = redemptionDao.sumPendingCostIqd()
        val issued = walletDao.sumTotalEarnedPoints()
        val redeemed = walletDao.sumTotalRedeemedPoints()
        RevenueCostReport(
            estimatedTaskRevenueIqd = revenue,
            completedPayoutCostIqd = completedCost,
            pendingPayoutLiabilityIqd = pendingCost,
            totalPointsIssued = issued,
            totalPointsRedeemed = redeemed,
            netEstimatedMarginIqd = revenue - completedCost,
            verifiedCompletionsCount = completionDao.countVerifiedTotal(),
            pendingCompletionsCount = completionDao.countPendingTotal(),
            completedRedemptionsCount = redemptionDao.countCompleted(),
            pendingRedemptionsCount = redemptionDao.countPending()
        )
    }

    // 2. Account Management
    suspend fun updateUserStatus(
        adminUserId: String,
        targetUserId: String,
        newStatus: AccountStatus
    ): Result<Unit> = runCatching {
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            if (targetUserId == adminUserId && newStatus == AccountStatus.SUSPENDED) {
                error("لا يمكنك تجميد حسابك الإداري الحالي.")
            }
            val target = userDao.getById(targetUserId) ?: error("المستخدم غير موجود.")
            userDao.update(target.copy(accountStatus = newStatus.raw, updatedAt = System.currentTimeMillis()))
            logActionLocked(
                adminUser,
                "UPDATE_USER_STATUS",
                "USER",
                targetUserId,
                "تغيير حالة (${target.username}) إلى ${newStatus.labelAr}"
            )
        }
    }

    suspend fun toggleUserVerified(adminUserId: String, targetUserId: String, verified: Boolean): Result<Unit> =
        runCatching {
            db.withTransaction {
                val (_, adminUser) = requireAdminLocked(adminUserId)
                val target = userDao.getById(targetUserId) ?: error("المستخدم غير موجود.")
                userDao.update(target.copy(emailVerified = verified, updatedAt = System.currentTimeMillis()))
                logActionLocked(
                    adminUser,
                    "TOGGLE_USER_VERIFIED",
                    "USER",
                    targetUserId,
                    if (verified) "توثيق حساب (${target.username})" else "إلغاء توثيق (${target.username})"
                )
            }
        }

    suspend fun grantOrRevokeAdmin(
        adminUserId: String,
        targetUserId: String,
        grant: Boolean,
        role: AdminRole = AdminRole.REVIEWER,
        passcodeForNewAdmin: String = ""
    ): Result<Unit> = runCatching {
        db.withTransaction {
            val (callerAdmin, adminUser) = requireAdminLocked(adminUserId)
            if (AdminRole.fromRaw(callerAdmin.role) != AdminRole.SUPER_ADMIN) {
                error("تعديل صلاحيات المديرين محصور بالمدير العام فقط.")
            }
            val target = userDao.getById(targetUserId) ?: error("المستخدم غير موجود.")
            if (grant) {
                SecurityValidators.validatePasswordStrength(passcodeForNewAdmin)?.let { error(it) }
                val h = PasswordHasher.hashSecret(passcodeForNewAdmin)
                adminDao.upsert(
                    AdminEntity(
                        userId = targetUserId,
                        role = role.raw,
                        active = true,
                        passcodeHash = h.hashBase64,
                        passcodeSalt = h.saltBase64,
                        grantedByUserId = adminUserId
                    )
                )
                logActionLocked(adminUser, "GRANT_ADMIN", "ADMIN", targetUserId, "منح صلاحية ${role.labelAr} إلى ${target.username}")
            } else {
                if (targetUserId == adminUserId) error("لا يمكنك سحب صلاحيتك الإدارية بنفسك.")
                adminDao.deactivate(targetUserId)
                logActionLocked(adminUser, "REVOKE_ADMIN", "ADMIN", targetUserId, "إلغاء صلاحية الإدارة عن ${target.username}")
            }
        }
    }

    // 3 & 4. Task & Ad Campaign Management
    suspend fun saveTask(adminUserId: String, task: TaskEntity): Result<Unit> = runCatching {
        require(task.titleAr.trim().length >= 3) { "عنوان المهمة قصير جداً." }
        require(task.pointsReward in 1..500_000) { "قيمة النقاط يجب أن تكون بين 1 و 500,000." }
        require(task.estimatedRevenueIqd >= 0) { "الإيراد التقديري غير صالح." }
        if (!task.externalActionUrl.isNullOrBlank() && !SecurityValidators.isSafeExternalHttpsUrl(task.externalActionUrl)) {
            error("الرابط الخارجي يجب أن يكون HTTPS عام وآمن.")
        }
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val isNew = taskDao.getById(task.id) == null
            taskDao.upsert(task.copy(updatedAt = System.currentTimeMillis()))
            logActionLocked(
                adminUser,
                if (isNew) "CREATE_TASK" else "UPDATE_TASK",
                "TASK",
                task.id,
                "${if (isNew) "إضافة" else "تعديل"} مهمة (${task.titleAr}) — ${task.pointsReward} نقطة"
            )
            if (isNew && task.active) {
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = "ALL",
                        type = NotificationType.NEW_TASK.raw,
                        titleAr = "مهمة جديدة متاحة!",
                        bodyAr = "${task.titleAr} — اربح ${task.pointsReward} نقطة بعد التحقق.",
                        relatedRef = task.id
                    )
                )
            }
        }
    }

    suspend fun deleteTask(adminUserId: String, taskId: String): Result<Unit> = runCatching {
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val existing = taskDao.getById(taskId) ?: error("المهمة غير موجودة.")
            taskDao.deleteById(taskId)
            logActionLocked(adminUser, "DELETE_TASK", "TASK", taskId, "حذف مهمة (${existing.titleAr})")
        }
    }

    suspend fun reviewPendingCompletion(
        adminUserId: String,
        completionId: String,
        approve: Boolean,
        note: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val comp = completionDao.getById(completionId) ?: error("سجل الإكمال غير موجود.")
            if (comp.status != CompletionStatus.PENDING_REVIEW.raw) {
                error("تمت مراجعة هذا الطلب مسبقاً.")
            }
            val wallet = walletDao.getWallet(comp.userId) ?: error("المحفظة غير موجودة.")
            val newPending = (wallet.pendingPoints - comp.pointsAwarded).coerceAtLeast(0L)

            if (approve) {
                val newAvail = wallet.availablePoints + comp.pointsAwarded
                completionDao.update(
                    comp.copy(
                        status = CompletionStatus.VERIFIED.raw,
                        reviewerAdminId = adminUserId,
                        reviewNote = note.trim().ifEmpty { "تم التحقق والاعتماد." },
                        verifiedAt = now
                    )
                )
                walletDao.update(
                    wallet.copy(
                        totalEarnedPoints = wallet.totalEarnedPoints + comp.pointsAwarded,
                        availablePoints = newAvail,
                        pendingPoints = newPending,
                        updatedAt = now
                    )
                )
                txDao.insert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = comp.userId,
                        type = TransactionType.TASK_REWARD.raw,
                        pointsDelta = comp.pointsAwarded,
                        balanceAfter = newAvail,
                        status = "COMPLETED",
                        referenceCode = comp.verificationToken,
                        titleAr = "اعتماد مهمة: ${comp.taskTitleAr}",
                        descriptionAr = note.trim().ifEmpty { "تمت موافقة الإدارة وتحويل النقاط للمتاح." },
                        createdAt = now
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = comp.userId,
                        type = NotificationType.POINTS_ADDED.raw,
                        titleAr = "تمت الموافقة على +${comp.pointsAwarded} نقطة",
                        bodyAr = "اعتمَدت الإدارة إكمال (${comp.taskTitleAr}) وتحويل النقاط لرصيدك المتاح.",
                        relatedRef = comp.verificationToken,
                        createdAt = now
                    )
                )
                coreRepo.evaluateReferralQualificationLocked(comp.userId, now)
            } else {
                completionDao.update(
                    comp.copy(
                        status = CompletionStatus.REJECTED.raw,
                        reviewerAdminId = adminUserId,
                        reviewNote = note.trim().ifEmpty { "لم يثبت إكمال المهمة." },
                        verifiedAt = now
                    )
                )
                walletDao.update(wallet.copy(pendingPoints = newPending, updatedAt = now))
                txDao.insert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = comp.userId,
                        type = TransactionType.TASK_REWARD.raw,
                        pointsDelta = 0L,
                        balanceAfter = wallet.availablePoints,
                        status = "REVERSED",
                        referenceCode = comp.verificationToken,
                        titleAr = "رفض مهمة: ${comp.taskTitleAr}",
                        descriptionAr = note.trim().ifEmpty { "تم إلغاء النقاط المعلقة لعدم استيفاء التحقق." },
                        createdAt = now
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = comp.userId,
                        type = NotificationType.ADMIN_ALERT.raw,
                        titleAr = "رفض تحقق مهمة",
                        bodyAr = "رُفض إكمال (${comp.taskTitleAr}): ${note.trim().ifEmpty { "المرجع غير مطابق." }}",
                        relatedRef = comp.verificationToken,
                        createdAt = now
                    )
                )
            }
            logActionLocked(
                adminUser,
                if (approve) "APPROVE_TASK_COMPLETION" else "REJECT_TASK_COMPLETION",
                "TASK_COMPLETION",
                completionId,
                "${if (approve) "اعتماد" else "رفض"} (${comp.taskTitleAr}) — ${comp.pointsAwarded} نقطة. $note",
                now
            )
        }
    }

    // 6. Telecom Carriers & Reward Packages Management
    suspend fun saveReward(adminUserId: String, reward: RewardEntity): Result<Unit> = runCatching {
        require(reward.packageTitleAr.trim().length >= 3) { "اسم الباقة مطلوب." }
        require(reward.amountIqd > 0 && reward.pointsCost > 0) { "المبلغ والنقاط يجب أن يكونا أكبر من صفر." }
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            rewardDao.upsert(reward.copy(updatedAt = System.currentTimeMillis()))
            logActionLocked(
                adminUser,
                "SAVE_REWARD_PACKAGE",
                "REWARD",
                reward.id,
                "حفظ باقة (${reward.packageTitleAr}) — ${reward.pointsCost} نقطة / تكلفة ${reward.providerCostIqd} د.ع"
            )
        }
    }

    suspend fun deleteReward(adminUserId: String, rewardId: String): Result<Unit> = runCatching {
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val existing = rewardDao.getById(rewardId) ?: error("الباقة غير موجودة.")
            rewardDao.deleteById(rewardId)
            logActionLocked(adminUser, "DELETE_REWARD_PACKAGE", "REWARD", rewardId, "حذف باقة (${existing.packageTitleAr})")
        }
    }

    // 7 & 8. Review, Approve, Process, Complete or Reject Redemption Requests (Atomic Refund!)
    suspend fun updateRedemptionStatus(
        adminUserId: String,
        requestId: String,
        newStatus: RedemptionStatus,
        providerTxId: String = "",
        adminNote: String = ""
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val req = redemptionDao.getById(requestId) ?: error("طلب الاستبدال غير موجود.")
            val currentStatus = RedemptionStatus.fromRaw(req.status)
            if (currentStatus == RedemptionStatus.COMPLETED || currentStatus == RedemptionStatus.REJECTED) {
                error("تم إغلاق هذا الطلب نهائياً (${currentStatus.raw}) ولا يمكن تعديله.")
            }

            val wallet = walletDao.getWallet(req.userId) ?: error("محفظة المستخدم غير موجودة.")
            val cleanNote = adminNote.trim()
            val cleanProviderTx = providerTxId.trim().takeIf { it.isNotEmpty() }

            when (newStatus) {
                RedemptionStatus.PROCESSING -> {
                    redemptionDao.update(
                        req.copy(
                            status = RedemptionStatus.PROCESSING.raw,
                            adminNote = cleanNote.ifEmpty { "جاري تنفيذ الشحن من قبل فريق الإدارة." },
                            reviewedByAdminId = adminUserId,
                            updatedAt = now
                        )
                    )
                    notificationDao.insert(
                        NotificationEntity(
                            id = UUID.randomUUID().toString(),
                            userId = req.userId,
                            type = NotificationType.REDEMPTION_UPDATE.raw,
                            titleAr = "طلبك قيد المعالجة (${req.referenceNumber})",
                            bodyAr = "جاري معالجة شحن ${req.packageTitleAr} للرقم ${req.phoneNumber}.",
                            relatedRef = req.referenceNumber,
                            createdAt = now
                        )
                    )
                }
                RedemptionStatus.COMPLETED -> {
                    val newPending = (wallet.pendingPoints - req.pointsDeducted).coerceAtLeast(0L)
                    walletDao.update(
                        wallet.copy(
                            pendingPoints = newPending,
                            redeemedPoints = wallet.redeemedPoints + req.pointsDeducted,
                            updatedAt = now
                        )
                    )
                    redemptionDao.update(
                        req.copy(
                            status = RedemptionStatus.COMPLETED.raw,
                            providerTransactionId = cleanProviderTx,
                            adminNote = cleanNote.ifEmpty { "تم تأكيد إرسال الرصيد بنجاح." },
                            reviewedByAdminId = adminUserId,
                            updatedAt = now
                        )
                    )
                    txDao.insert(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            userId = req.userId,
                            type = TransactionType.REDEMPTION_COMPLETE.raw,
                            pointsDelta = 0L,
                            balanceAfter = wallet.availablePoints,
                            status = "COMPLETED",
                            referenceCode = req.referenceNumber,
                            titleAr = "اكتمال شحن ${req.packageTitleAr}",
                            descriptionAr = buildString {
                                append("الرقم: ${req.phoneNumber}")
                                if (cleanProviderTx != null) append(" — مرجع المزود: $cleanProviderTx")
                            },
                            createdAt = now
                        )
                    )
                    notificationDao.insert(
                        NotificationEntity(
                            id = UUID.randomUUID().toString(),
                            userId = req.userId,
                            type = NotificationType.REDEMPTION_UPDATE.raw,
                            titleAr = "تم إكمال طلب الرصيد!",
                            bodyAr = "تم شحن ${req.packageTitleAr} للرقم ${req.phoneNumber} (${req.referenceNumber}).",
                            relatedRef = req.referenceNumber,
                            createdAt = now
                        )
                    )
                }
                RedemptionStatus.REJECTED -> {
                    val newPending = (wallet.pendingPoints - req.pointsDeducted).coerceAtLeast(0L)
                    val refundedBalance = wallet.availablePoints + req.pointsDeducted
                    walletDao.update(
                        wallet.copy(
                            availablePoints = refundedBalance,
                            pendingPoints = newPending,
                            updatedAt = now
                        )
                    )
                    redemptionDao.update(
                        req.copy(
                            status = RedemptionStatus.REJECTED.raw,
                            adminNote = cleanNote.ifEmpty { "تم رفض الطلب واسترجاع النقاط للمحفظة." },
                            reviewedByAdminId = adminUserId,
                            updatedAt = now
                        )
                    )
                    txDao.insert(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            userId = req.userId,
                            type = TransactionType.REDEMPTION_REFUND.raw,
                            pointsDelta = req.pointsDeducted,
                            balanceAfter = refundedBalance,
                            status = "REVERSED",
                            referenceCode = req.referenceNumber,
                            titleAr = "استرجاع نقاط طلب مرفوض",
                            descriptionAr = "الطلب ${req.referenceNumber}: ${cleanNote.ifEmpty { "استرجاع كامل النقاط" }}",
                            createdAt = now
                        )
                    )
                    notificationDao.insert(
                        NotificationEntity(
                            id = UUID.randomUUID().toString(),
                            userId = req.userId,
                            type = NotificationType.REDEMPTION_UPDATE.raw,
                            titleAr = "تم رفض الطلب واسترجاع النقاط",
                            bodyAr = "رُفض الطلب ${req.referenceNumber} وأُعيدت ${req.pointsDeducted} نقطة إلى رصيدك المتاح. السبب: ${cleanNote.ifEmpty { "مراجعة إدارية" }}",
                            relatedRef = req.referenceNumber,
                            createdAt = now
                        )
                    )
                }
                RedemptionStatus.PENDING -> error("الطلب قيد الانتظار بالفعل.")
            }

            logActionLocked(
                adminUser,
                "REDEMPTION_${newStatus.raw.uppercase()}",
                "REDEMPTION",
                req.referenceNumber,
                "تغيير حالة ${req.referenceNumber} (${req.packageTitleAr} - ${req.phoneNumber}) إلى ${newStatus.raw}. $cleanNote",
                now
            )
        }
    }

    // 10. Manual Points Adjustment (Atomic + Mandatory Reason + AuditLog)
    suspend fun adjustUserPoints(
        adminUserId: String,
        targetUserId: String,
        deltaPoints: Long,
        reasonAr: String
    ): Result<Unit> = runCatching {
        require(deltaPoints != 0L) { "أدخل عدد نقاط غير صفري." }
        require(reasonAr.trim().length >= 3) { "يجب كتابة سبب واضح لتعديل النقاط." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val target = userDao.getById(targetUserId) ?: error("المستخدم غير موجود.")
            val wallet = walletDao.getWallet(targetUserId) ?: error("المحفظة غير موجودة.")
            val newAvail = wallet.availablePoints + deltaPoints
            if (newAvail < 0L) error("لا يمكن خصم نقاط أكثر من الرصيد المتاح (${wallet.availablePoints}).")

            val ref = PasswordHasher.generateReferenceNumber("ADM")
            walletDao.update(
                wallet.copy(
                    availablePoints = newAvail,
                    totalEarnedPoints = if (deltaPoints > 0) wallet.totalEarnedPoints + deltaPoints else wallet.totalEarnedPoints,
                    updatedAt = now
                )
            )
            txDao.insert(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = targetUserId,
                    type = if (deltaPoints > 0) TransactionType.ADMIN_CREDIT.raw else TransactionType.ADMIN_DEBIT.raw,
                    pointsDelta = deltaPoints,
                    balanceAfter = newAvail,
                    status = "COMPLETED",
                    referenceCode = ref,
                    titleAr = if (deltaPoints > 0) "تسوية إضافة إدارية" else "تسوية خصم إداري",
                    descriptionAr = reasonAr.trim(),
                    createdAt = now
                )
            )
            notificationDao.insert(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = targetUserId,
                    type = NotificationType.ADMIN_ALERT.raw,
                    titleAr = if (deltaPoints > 0) "إضافة إدارية: +$deltaPoints نقطة" else "خصم إداري: $deltaPoints نقطة",
                    bodyAr = "السبب: ${reasonAr.trim()}",
                    relatedRef = ref,
                    createdAt = now
                )
            )
            logActionLocked(
                adminUser,
                "ADJUST_POINTS",
                "WALLET",
                targetUserId,
                "تعديل رصيد (${target.username}) بمقدار $deltaPoints نقطة — السبب: ${reasonAr.trim()}",
                now
            )
        }
    }

    // 11. Referral Moderation
    suspend fun moderateReferral(
        adminUserId: String,
        referralId: String,
        approveAndPay: Boolean
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val referral = referralDao.getById(referralId) ?: error("الإحالة غير موجودة.")
            if (referral.status == ReferralStatus.QUALIFIED_PAID.raw || referral.status == ReferralStatus.REJECTED.raw) {
                error("تمت تسوية هذه الإحالة مسبقاً.")
            }
            if (approveAndPay) {
                val wallet = walletDao.getWallet(referral.referrerUserId) ?: error("محفظة الداعي غير موجودة.")
                val newAvail = wallet.availablePoints + referral.bonusPoints
                val refCode = PasswordHasher.generateReferenceNumber("REF")
                referralDao.update(referral.copy(status = ReferralStatus.QUALIFIED_PAID.raw, paidAt = now))
                walletDao.update(
                    wallet.copy(
                        totalEarnedPoints = wallet.totalEarnedPoints + referral.bonusPoints,
                        availablePoints = newAvail,
                        updatedAt = now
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
                        titleAr = "اعتماد إحالة (${referral.referredUsername})",
                        descriptionAr = "موافقة إدارية بعد المراجعة الأمنية.",
                        createdAt = now
                    )
                )
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = referral.referrerUserId,
                        type = NotificationType.POINTS_ADDED.raw,
                        titleAr = "تم اعتماد مكافأة الإحالة",
                        bodyAr = "أُضيفت ${referral.bonusPoints} نقطة لإحالة (${referral.referredUsername}).",
                        relatedRef = refCode,
                        createdAt = now
                    )
                )
            } else {
                referralDao.update(referral.copy(status = ReferralStatus.REJECTED.raw))
                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = referral.referrerUserId,
                        type = NotificationType.SECURITY.raw,
                        titleAr = "رفض إحالة غير مؤهلة",
                        bodyAr = "رُفضت إحالة (${referral.referredUsername}) لعدم مطابقة شروط الحماية.",
                        createdAt = now
                    )
                )
            }
            logActionLocked(
                adminUser,
                if (approveAndPay) "APPROVE_REFERRAL" else "REJECT_REFERRAL",
                "REFERRAL",
                referralId,
                "${if (approveAndPay) "اعتماد وصرف" else "رفض"} إحالة (${referral.referredUsername})",
                now
            )
        }
    }

    // 12. Notification Broadcast / Targeted Alert
    suspend fun sendAdminNotification(
        adminUserId: String,
        targetUserId: String, // "ALL" or specific userId
        titleAr: String,
        bodyAr: String
    ): Result<Unit> = runCatching {
        require(titleAr.trim().length >= 2) { "عنوان الإشعار مطلوب." }
        require(bodyAr.trim().length >= 4) { "نص الإشعار مطلوب." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val id = UUID.randomUUID().toString()
            notificationDao.insert(
                NotificationEntity(
                    id = id,
                    userId = targetUserId,
                    type = NotificationType.ADMIN_ALERT.raw,
                    titleAr = titleAr.trim(),
                    bodyAr = bodyAr.trim(),
                    createdAt = now
                )
            )
            logActionLocked(
                adminUser,
                "SEND_NOTIFICATION",
                "NOTIFICATION",
                targetUserId,
                "إرسال إشعار (${titleAr.trim()}) إلى ${if (targetUserId == "ALL") "الجميع" else targetUserId}",
                now
            )
        }
    }

    // 4, 5 & 14. App Settings / Ad Settings / Reward Values
    suspend fun updateSetting(adminUserId: String, key: String, value: String): Result<Unit> = runCatching {
        val cleanVal = value.trim()
        if ((key == "backend_api_url" || key == "ad_ssv_endpoint") && cleanVal.isNotEmpty()) {
            require(SecurityValidators.isSafeExternalHttpsUrl(cleanVal)) {
                "الرابط يجب أن يكون HTTPS عام وآمن (يُمنع localhost أو الشبكات الخاصة)."
            }
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val (_, adminUser) = requireAdminLocked(adminUserId)
            val existing = settingDao.getAll().firstOrNull { it.key == key }
            settingDao.upsert(
                AppSettingEntity(
                    key = key,
                    value = cleanVal,
                    labelAr = existing?.labelAr ?: key,
                    category = existing?.category ?: "GENERAL",
                    updatedAt = now,
                    updatedByUserId = adminUserId
                )
            )
            logActionLocked(
                adminUser,
                "UPDATE_SETTING",
                "SETTING",
                key,
                "تعديل الإعداد ($key) إلى: ${cleanVal.ifEmpty { "(فارغ)" }}",
                now
            )
        }
    }
}
