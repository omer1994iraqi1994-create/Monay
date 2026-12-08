package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// 1. Users
@Entity(
    tableName = "users",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["username"], unique = true),
        Index(value = ["referralCode"], unique = true),
        Index(value = ["deviceFingerprintHash"])
    ]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val username: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val avatarUri: String? = null,
    val phoneNumber: String? = null,
    val emailVerified: Boolean = false,
    val verificationCodeHash: String? = null,
    val verificationCodeSalt: String? = null,
    val accountStatus: String = "ACTIVE",
    val referralCode: String,
    val referredByCode: String? = null,
    val deviceFingerprintHash: String,
    val securityQuestion: String,
    val securityAnswerHash: String,
    val securityAnswerSalt: String,
    val failedLoginAttempts: Int = 0,
    val dailyStreak: Int = 0,
    val lastDailyBonusDay: String? = null,
    val lastLoginAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// 2. Wallets
@Entity(
    tableName = "wallets",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WalletEntity(
    @PrimaryKey val userId: String,
    val totalEarnedPoints: Long = 0L,
    val availablePoints: Long = 0L,
    val pendingPoints: Long = 0L,
    val redeemedPoints: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

// 3. Transactions
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["userId", "createdAt"]),
        Index(value = ["referenceCode"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val pointsDelta: Long,
    val balanceAfter: Long,
    val status: String, // COMPLETED, PENDING, REVERSED
    val referenceCode: String,
    val titleAr: String,
    val descriptionAr: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 4. Tasks
@Entity(
    tableName = "tasks",
    indices = [Index(value = ["category", "active"])]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val category: String,
    val titleAr: String,
    val descriptionAr: String,
    val instructionsAr: String,
    val pointsReward: Long,
    val estimatedRevenueIqd: Long,
    val sourceProvider: String,
    val verificationMode: String,
    val externalActionUrl: String? = null,
    val isDailyRepeatable: Boolean = false,
    val minPassPercent: Int = 70,
    val quizPayload: String = "",
    val active: Boolean = true,
    val featured: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// 5. TaskCompletions — UNIQUE constraint strictly forbids double-crediting the same task window!
@Entity(
    tableName = "task_completions",
    indices = [
        Index(value = ["userId", "taskId", "completionWindowKey"], unique = true),
        Index(value = ["taskId"]),
        Index(value = ["status", "createdAt"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TaskCompletionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val taskId: String,
    val taskTitleAr: String,
    val completionWindowKey: String, // "ONCE" or "yyyy-MM-dd"
    val status: String, // VERIFIED, PENDING_REVIEW, REJECTED
    val proofPayload: String = "",
    val pointsAwarded: Long,
    val estimatedRevenueIqd: Long,
    val verificationToken: String,
    val reviewerAdminId: String? = null,
    val reviewNote: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val verifiedAt: Long? = null
)

// 6. Rewards (Iraqi Telecom Carrier Packages: Asiacell, Zain Iraq, Korek)
@Entity(
    tableName = "rewards",
    indices = [Index(value = ["carrier", "active"])]
)
data class RewardEntity(
    @PrimaryKey val id: String,
    val carrier: String, // ASIACELL, ZAIN_IRAQ, KOREK
    val carrierNameAr: String,
    val packageTitleAr: String,
    val amountIqd: Long,
    val pointsCost: Long,
    val providerCostIqd: Long,
    val providerSku: String,
    val active: Boolean = true,
    val requiresManualReview: Boolean = true,
    val stockNoteAr: String = "شحن مباشر بعد مراجعة الطلب",
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

// 7. RedemptionRequests
@Entity(
    tableName = "redemption_requests",
    indices = [
        Index(value = ["referenceNumber"], unique = true),
        Index(value = ["userId", "createdAt"]),
        Index(value = ["status", "createdAt"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class RedemptionRequestEntity(
    @PrimaryKey val id: String,
    val referenceNumber: String,
    val userId: String,
    val userDisplayName: String,
    val rewardId: String,
    val carrier: String,
    val packageTitleAr: String,
    val amountIqd: Long,
    val providerCostIqd: Long,
    val phoneNumber: String,
    val pointsDeducted: Long,
    val status: String, // Pending, Processing, Completed, Rejected
    val fulfillmentMode: String, // MANUAL_ADMIN_REVIEW, OFFICIAL_API
    val providerTransactionId: String? = null,
    val adminNote: String? = null,
    val reviewedByAdminId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// 8. Referrals — UNIQUE on referredUserId guarantees a user can only count once!
@Entity(
    tableName = "referrals",
    indices = [
        Index(value = ["referredUserId"], unique = true),
        Index(value = ["referrerUserId", "createdAt"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["referrerUserId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["referredUserId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReferralEntity(
    @PrimaryKey val id: String,
    val referrerUserId: String,
    val referredUserId: String,
    val referredUsername: String,
    val referralCodeUsed: String,
    val deviceHashMatched: Boolean,
    val qualifiedTasksCompleted: Int = 0,
    val requiredTasksToQualify: Int = 2,
    val status: String, // PENDING_ACTIVITY, QUALIFIED_PAID, FLAGGED_DUPLICATE, REJECTED
    val bonusPoints: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val paidAt: Long? = null
)

// 9. Notifications
@Entity(
    tableName = "notifications",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String, // specific userId or "ALL"
    val type: String,
    val titleAr: String,
    val bodyAr: String,
    val isRead: Boolean = false,
    val relatedRef: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

// 10. Admins
@Entity(
    tableName = "admins",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AdminEntity(
    @PrimaryKey val userId: String,
    val role: String, // SUPER_ADMIN, REVIEWER, FINANCE, MODERATOR
    val active: Boolean = true,
    val passcodeHash: String,
    val passcodeSalt: String,
    val grantedByUserId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

// 11. Settings
@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val labelAr: String,
    val category: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedByUserId: String? = null
)

// 12. AuditLogs (Append-only immutable admin activity log)
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["createdAt"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val adminUserId: String,
    val adminName: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val detailsAr: String,
    val createdAt: Long = System.currentTimeMillis()
)
