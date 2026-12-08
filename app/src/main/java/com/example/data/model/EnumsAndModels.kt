package com.example.data.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ThemeMode(val raw: String, val labelAr: String) {
    DARK("DARK", "ليلي"),
    LIGHT("LIGHT", "نهاري"),
    SYSTEM("SYSTEM", "تلقائي");

    companion object {
        fun fromRaw(raw: String?): ThemeMode = entries.firstOrNull { it.raw == raw } ?: DARK
    }
}

enum class TaskCategory(val raw: String, val labelAr: String, val shortLabelAr: String) {
    DAILY("DAILY", "المهام اليومية", "اليومية"),
    REWARDED_AD("REWARDED_AD", "الإعلانات المدفوعة", "الإعلانات"),
    QUESTIONS("QUESTIONS", "الإجابة عن الأسئلة", "الأسئلة"),
    EDUCATIONAL_QUIZ("EDUCATIONAL_QUIZ", "المسابقات التعليمية", "المسابقات"),
    SURVEY("SURVEY", "استطلاعات الرأي", "الاستطلاعات"),
    PARTNER_OFFER("PARTNER_OFFER", "عروض الشركاء", "الشركاء"),
    REFERRAL("REFERRAL", "دعوة الأصدقاء", "الإحالات"),
    LOGIN_BONUS("LOGIN_BONUS", "مكافآت تسجيل الدخول", "الدخول");

    companion object {
        fun fromRaw(raw: String?): TaskCategory = entries.firstOrNull { it.raw == raw } ?: DAILY
    }
}

enum class VerificationMode(val raw: String, val labelAr: String) {
    DAILY_CHECKIN("DAILY_CHECKIN", "تحقق يومي تلقائي"),
    QUIZ_VERIFIED("QUIZ_VERIFIED", "تحقق عبر الإجابات الصحيحة"),
    AD_SSV_REQUIRED("AD_SSV_REQUIRED", "تحقق إعلانات من الخادم (SSV)"),
    SURVEY_WEBHOOK_OR_REVIEW("SURVEY_WEBHOOK_OR_REVIEW", "تحقق مزوّد الاستطلاع / مراجعة"),
    MANUAL_REVIEW("MANUAL_REVIEW", "مراجعة إدارية يدوية (نقاط معلقة)"),
    REFERRAL_RULE("REFERRAL_RULE", "تحقق شرط نشاط المُحال");

    companion object {
        fun fromRaw(raw: String?): VerificationMode =
            entries.firstOrNull { it.raw == raw } ?: MANUAL_REVIEW
    }
}

enum class CarrierType(
    val raw: String,
    val titleAr: String,
    val titleEn: String,
    val prefixesHint: String
) {
    ASIACELL("ASIACELL", "آسياسيل", "Asiacell", "077X XXX XXXX"),
    ZAIN_IRAQ("ZAIN_IRAQ", "زين العراق", "Zain Iraq", "078X / 079X XXX XXXX"),
    KOREK("KOREK", "كورك", "Korek", "075X XXX XXXX");

    companion object {
        fun fromRaw(raw: String?): CarrierType = entries.firstOrNull { it.raw == raw } ?: ASIACELL
    }
}

enum class RedemptionStatus(val raw: String, val labelAr: String) {
    PENDING("Pending", "قيد الانتظار (Pending)"),
    PROCESSING("Processing", "قيد المعالجة (Processing)"),
    COMPLETED("Completed", "مكتمل (Completed)"),
    REJECTED("Rejected", "مرفوض (Rejected)");

    companion object {
        fun fromRaw(raw: String?): RedemptionStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class TransactionType(val raw: String, val labelAr: String) {
    TASK_REWARD("TASK_REWARD", "مكافأة مهمة"),
    DAILY_BONUS("DAILY_BONUS", "المكافأة اليومية"),
    LOGIN_REWARD("LOGIN_REWARD", "مكافأة تسجيل الدخول"),
    QUIZ_REWARD("QUIZ_REWARD", "مكافأة مسابقة"),
    SURVEY_REWARD("SURVEY_REWARD", "مكافأة استطلاع"),
    AD_REWARD("AD_REWARD", "مكافأة إعلان معتمد"),
    PARTNER_OFFER("PARTNER_OFFER", "عرض شريك"),
    REFERRAL_BONUS("REFERRAL_BONUS", "مكافأة إحالة"),
    REDEMPTION_HOLD("REDEMPTION_HOLD", "حجز نقاط للاستبدال"),
    REDEMPTION_COMPLETE("REDEMPTION_COMPLETE", "إتمام استبدال رصيد"),
    REDEMPTION_REFUND("REDEMPTION_REFUND", "استرجاع نقاط طلب مرفوض"),
    ADMIN_CREDIT("ADMIN_CREDIT", "إضافة إدارية"),
    ADMIN_DEBIT("ADMIN_DEBIT", "خصم إداري");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.raw == raw } ?: TASK_REWARD
    }
}

enum class CompletionStatus(val raw: String, val labelAr: String) {
    VERIFIED("VERIFIED", "تم التحقق والإضافة"),
    PENDING_REVIEW("PENDING_REVIEW", "بانتظار مراجعة الإدارة"),
    REJECTED("REJECTED", "مرفوض");

    companion object {
        fun fromRaw(raw: String?): CompletionStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING_REVIEW
    }
}

enum class ReferralStatus(val raw: String, val labelAr: String) {
    PENDING_ACTIVITY("PENDING_ACTIVITY", "بانتظار إكمال شروط النشاط"),
    QUALIFIED_PAID("QUALIFIED_PAID", "مؤهّلة وتم صرف المكافأة"),
    FLAGGED_DUPLICATE("FLAGGED_DUPLICATE", "مشتبه بتكرار الجهاز"),
    REJECTED("REJECTED", "مرفوضة");

    companion object {
        fun fromRaw(raw: String?): ReferralStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING_ACTIVITY
    }
}

enum class NotificationType(val raw: String, val labelAr: String) {
    NEW_TASK("NEW_TASK", "مهمة جديدة"),
    POINTS_ADDED("POINTS_ADDED", "إضافة نقاط"),
    REDEMPTION_UPDATE("REDEMPTION_UPDATE", "حالة طلب رصيد"),
    DAILY_REWARD("DAILY_REWARD", "مكافأة يومية"),
    ADMIN_ALERT("ADMIN_ALERT", "إشعار الإدارة"),
    SECURITY("SECURITY", "تنبيه أمني");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.raw == raw } ?: ADMIN_ALERT
    }
}

enum class AccountStatus(val raw: String, val labelAr: String) {
    ACTIVE("ACTIVE", "نشط"),
    SUSPENDED("SUSPENDED", "مجمّد"),
    FLAGGED("FLAGGED", "قيد المراجعة الأمنية");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.raw == raw } ?: ACTIVE
    }
}

enum class AdminRole(val raw: String, val labelAr: String) {
    SUPER_ADMIN("SUPER_ADMIN", "مدير عام"),
    REVIEWER("REVIEWER", "مراجع طلبات"),
    FINANCE("FINANCE", "مالية"),
    MODERATOR("MODERATOR", "مشرف مهام");

    companion object {
        fun fromRaw(raw: String?): AdminRole =
            entries.firstOrNull { it.raw == raw } ?: REVIEWER
    }
}

data class QuizQuestion(
    val promptAr: String,
    val optionsAr: List<String>,
    val correctIndex: Int
)

data class SettingKeysSnapshot(
    val minRedemptionPoints: Long = 5000L,
    val iqdPerPoint: Double = 1.0,
    val dailyBonusPoints: Long = 25L,
    val streakBonusStep: Long = 10L,
    val referralBonusPoints: Long = 150L,
    val referralRequiredTasks: Int = 2,
    val maxRedemptionsPerDay: Int = 3,
    val adDailyCap: Int = 5,
    val adRewardPoints: Long = 15L,
    val adEcpmIqd: Long = 3200L,
    val adSsvEnabled: Boolean = false,
    val adSsvEndpoint: String = "",
    val backendApiUrl: String = "",
    val fcmConfigured: Boolean = false,
    val maintenanceMode: Boolean = false
)

data class RevenueCostReport(
    val estimatedTaskRevenueIqd: Long,
    val completedPayoutCostIqd: Long,
    val pendingPayoutLiabilityIqd: Long,
    val totalPointsIssued: Long,
    val totalPointsRedeemed: Long,
    val netEstimatedMarginIqd: Long,
    val verifiedCompletionsCount: Int,
    val pendingCompletionsCount: Int,
    val completedRedemptionsCount: Int,
    val pendingRedemptionsCount: Int
)

data class AdminUserRow(
    val userId: String,
    val fullName: String,
    val username: String,
    val email: String,
    val emailVerified: Boolean,
    val status: AccountStatus,
    val isAdmin: Boolean,
    val adminRole: AdminRole?,
    val availablePoints: Long,
    val pendingPoints: Long,
    val totalEarnedPoints: Long,
    val duplicateDeviceCount: Int,
    val createdAt: Long
)

object Formatters {
    private val baghdadTz: TimeZone = TimeZone.getTimeZone("Asia/Baghdad")

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = baghdadTz
        return sdf.format(Date(nowMs))
    }

    fun yesterdayKey(nowMs: Long = System.currentTimeMillis()): String =
        todayKey(nowMs - 24L * 60L * 60L * 1000L)

    fun formatDateTime(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar", "IQ"))
        sdf.timeZone = baghdadTz
        return sdf.format(Date(timestampMs))
    }

    fun formatShortDate(timestampMs: Long): String {
        val sdf = SimpleDateFormat("dd/MM - HH:mm", Locale.US)
        sdf.timeZone = baghdadTz
        return sdf.format(Date(timestampMs))
    }

    fun formatNumber(value: Long): String =
        NumberFormat.getNumberInstance(Locale.US).format(value)

    fun formatIqd(amountIqd: Long): String = "${formatNumber(amountIqd)} د.ع"

    fun pointsToIqd(points: Long, iqdPerPoint: Double): Long =
        (points * iqdPerPoint).toLong()
}

object QuizCodec {
    private const val Q_SEP = "\n###\n"
    private const val F_SEP = "|||"
    private const val O_SEP = ":::"

    fun encode(questions: List<QuizQuestion>): String =
        questions.joinToString(Q_SEP) { q ->
            listOf(q.promptAr, q.optionsAr.joinToString(O_SEP), q.correctIndex.toString()).joinToString(F_SEP)
        }

    fun decode(payload: String): List<QuizQuestion> {
        if (payload.isBlank()) return emptyList()
        return payload.split(Q_SEP).mapNotNull { block ->
            val parts = block.split(F_SEP)
            if (parts.size < 3) return@mapNotNull null
            val options = parts[1].split(O_SEP).filter { it.isNotBlank() }
            val correct = parts[2].trim().toIntOrNull() ?: return@mapNotNull null
            if (options.size < 2 || correct !in options.indices) return@mapNotNull null
            QuizQuestion(parts[0].trim(), options, correct)
        }
    }
}
