package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EarnIraqDatabase
import com.example.data.model.*
import com.example.data.repository.AdminRepository
import com.example.data.repository.EarnIraqRepository
import com.example.security.RateLimiter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EarnIraqRepositoryTest {

    private lateinit var db: EarnIraqDatabase
    private lateinit var repo: EarnIraqRepository
    private lateinit var adminRepo: AdminRepository

    @Before
    fun setup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EarnIraqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = EarnIraqRepository(db, RateLimiter())
        adminRepo = AdminRepository(db, repo)
        repo.ensureSeeded()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `1 account registration login duplicate prevention verification and recovery`() = runTest {
        val (user, verifyCode) = repo.registerAccount(
            fullName = "أحمد العراقي",
            username = "ahmed_iq",
            email = "ahmed@example.iq",
            password = "Password123",
            securityQuestion = "ما اسم مدينتك المفضلة في العراق؟",
            securityAnswer = "بغداد",
            referralCodeInput = "",
            deviceFingerprintHash = "device_hash_1"
        ).getOrThrow()

        // New users start strictly with 0 points (zero fake profit)
        val wallet = repo.observeWallet(user.id).first()!!
        assertEquals(0L, wallet.availablePoints)
        assertEquals(0L, wallet.totalEarnedPoints)
        assertFalse(user.emailVerified)

        // Duplicate email blocked
        assertTrue(
            repo.registerAccount(
                "أحمد الثاني", "ahmed_2", "AHMED@example.iq",
                "Password123", "ما اسم مدينتك المفضلة في العراق؟", "بصرة", "", "device_hash_2"
            ).isFailure
        )

        // Verify email code
        assertTrue(repo.verifyAccountWithCode(user.id, "000000").isFailure)
        assertTrue(repo.verifyAccountWithCode(user.id, verifyCode).isSuccess)
        assertTrue(repo.observeUser(user.id).first()!!.emailVerified)

        // Login wrong vs right password
        assertTrue(repo.login("ahmed@example.iq", "WrongPass1").isFailure)
        assertTrue(repo.login("ahmed@example.iq", "Password123").isSuccess)

        // Recover password via security question
        assertTrue(repo.resetPasswordWithSecurityAnswer("ahmed@example.iq", "خطأ", "NewPass999").isFailure)
        assertTrue(repo.resetPasswordWithSecurityAnswer("ahmed@example.iq", "بغداد", "NewPass999").isSuccess)
        assertTrue(repo.login("ahmed@example.iq", "NewPass999").isSuccess)
    }

    @Test
    fun `2 tasks quiz verification ad SSV block and strict duplicate prevention`() = runTest {
        val (user, _) = repo.registerAccount(
            "زهراء كريم", "zahraa", "zahraa@example.iq",
            "SecurePass1", "ما هو كتابك المفضل؟", "المقدمة", "", "dev_a"
        ).getOrThrow()

        // Daily bonus cannot be claimed twice same day
        val fixedNow = 1_765_000_000_000L
        val bonus = repo.claimDailyBonus(user.id, fixedNow).getOrThrow()
        assertEquals(25L, bonus)
        assertTrue(repo.claimDailyBonus(user.id, fixedNow + 60_000L).isFailure)

        // Educational quiz fails with wrong answers, succeeds with right answers, rejects second claim
        val wrongRes = repo.submitTaskCompletion(user.id, "task_quiz_mesopotamia", listOf(1, 2, 1), nowMs = fixedNow)
        assertTrue(wrongRes.isFailure)

        val rightRes = repo.submitTaskCompletion(user.id, "task_quiz_mesopotamia", listOf(0, 0, 0), nowMs = fixedNow)
        assertTrue(rightRes.isSuccess)
        assertEquals(80L, rightRes.getOrThrow().pointsAwarded)

        // Duplicate claim MUST be rejected!
        val dupRes = repo.submitTaskCompletion(user.id, "task_quiz_mesopotamia", listOf(0, 0, 0), nowMs = fixedNow + 1000L)
        assertTrue(dupRes.isFailure)

        // Rewarded ad MUST reject without real SSV server configured (no fake clicks!)
        val adRes = repo.submitTaskCompletion(user.id, "task_ad_admob_rewarded", nowMs = fixedNow)
        assertTrue(adRes.isFailure)

        // Partner offer creates PENDING_REVIEW in pendingPoints (NOT availablePoints!)
        val offerRes = repo.submitTaskCompletion(user.id, "task_partner_app_trial", proofReference = "ORD-778899", nowMs = fixedNow).getOrThrow()
        assertEquals(CompletionStatus.PENDING_REVIEW.raw, offerRes.status)

        val w = repo.observeWallet(user.id).first()!!
        assertEquals(105L, w.availablePoints) // 25 daily + 80 quiz
        assertEquals(400L, w.pendingPoints)   // partner offer pending
    }

    @Test
    fun `3 referrals block same device fraud and pay only after activity qualification`() = runTest {
        val (referrer, _) = repo.registerAccount(
            "علي حسن", "ali_ref", "ali@example.iq",
            "StrongPass1", "سؤال أمان للاختبار", "جواب", "", "device_referrer"
        ).getOrThrow()

        // Same-device signup -> flagged duplicate fraud
        val (sameDevUser, _) = repo.registerAccount(
            "حساب مكرر", "dup_user", "dup@example.iq",
            "StrongPass1", "سؤال أمان للاختبار", "جواب", referrer.referralCode, "device_referrer"
        ).getOrThrow()
        val sameDevRef = repo.observeUserReferrals(referrer.id).first().first { it.referredUserId == sameDevUser.id }
        assertEquals(ReferralStatus.FLAGGED_DUPLICATE.raw, sameDevRef.status)
        assertTrue(sameDevRef.deviceHashMatched)

        // Distinct device signup -> pending activity -> completes 2 verified tasks -> paid 150 points
        val (friend, _) = repo.registerAccount(
            "مصطفى سعد", "mustafa", "mustafa@example.iq",
            "StrongPass1", "سؤال أمان للاختبار", "جواب", referrer.referralCode, "device_friend"
        ).getOrThrow()
        assertEquals(0L, repo.observeWallet(referrer.id).first()!!.availablePoints)

        repo.submitTaskCompletion(friend.id, "task_daily_checkin").getOrThrow()
        assertEquals(0L, repo.observeWallet(referrer.id).first()!!.availablePoints) // only 1 of 2

        repo.submitTaskCompletion(friend.id, "task_q_iraq_geography", listOf(0)).getOrThrow()
        assertEquals(150L, repo.observeWallet(referrer.id).first()!!.availablePoints) // qualified & paid!
    }

    @Test
    fun `4 admin security blocks regular users and handles redemption approval and atomic refund`() = runTest {
        val (adminUser, _) = repo.registerAccount(
            "مدير النظام", "superadmin", "admin@example.iq",
            "AdminPass123", "سؤال أمان للاختبار", "بابل", "", "dev_admin"
        ).getOrThrow()
        val (normalUser, _) = repo.registerAccount(
            "مستخدم عادي", "normal_u", "user@example.iq",
            "UserPass123", "سؤال أمان للاختبار", "أربيل", "", "dev_user"
        ).getOrThrow()

        // Before claiming admin, nobody can call privileged operations
        assertTrue(adminRepo.adjustUserPoints(normalUser.id, normalUser.id, 10000L, "تلاعب").isFailure)

        // First-run admin claim works once, then locks forever
        assertTrue(adminRepo.claimInitialAdmin(adminUser.id, "MasterKey2026").isSuccess)
        assertTrue(adminRepo.claimInitialAdmin(normalUser.id, "HackerKey2026").isFailure)

        // Regular user STILL denied from admin actions
        assertTrue(adminRepo.adjustUserPoints(normalUser.id, normalUser.id, 5000L, "اختراق").isFailure)
        assertTrue(adminRepo.updateSetting(normalUser.id, "min_redemption_points", "1").isFailure)

        // Wrong admin passcode fails, correct passes
        assertTrue(adminRepo.verifyAdminPasscode(adminUser.id, "WrongKey1").isFailure)
        assertTrue(adminRepo.verifyAdminPasscode(adminUser.id, "MasterKey2026").isSuccess)

        // Credit 12,000 points to normalUser via authorized admin (logged in AuditLogs)
        adminRepo.adjustUserPoints(adminUser.id, normalUser.id, 12000L, "رصيد اختبار رسمي").getOrThrow()
        assertEquals(12000L, repo.observeWallet(normalUser.id).first()!!.availablePoints)

        // Submit Asiacell 5,000 IQD redemption -> Pending (available: 7000, pending: 5000)
        val req1 = repo.submitRedemptionRequest(normalUser.id, "rew_asia_5", "07701112233").getOrThrow()
        assertEquals("Pending", req1.status)
        assertEquals("MANUAL_ADMIN_REVIEW", req1.fulfillmentMode)
        assertEquals(7000L, repo.observeWallet(normalUser.id).first()!!.availablePoints)
        assertEquals(5000L, repo.observeWallet(normalUser.id).first()!!.pendingPoints)

        // Admin rejects req1 -> atomic refund restores 12,000 available & 0 pending!
        adminRepo.updateRedemptionStatus(adminUser.id, req1.id, RedemptionStatus.REJECTED, "", "رقم غير نشط").getOrThrow()
        val afterReject = repo.observeWallet(normalUser.id).first()!!
        assertEquals(12000L, afterReject.availablePoints)
        assertEquals(0L, afterReject.pendingPoints)

        // Submit Zain Iraq 5,000 IQD redemption -> Processing -> Completed
        val req2 = repo.submitRedemptionRequest(normalUser.id, "rew_zain_5", "07809998877").getOrThrow()
        adminRepo.updateRedemptionStatus(adminUser.id, req2.id, RedemptionStatus.PROCESSING, "", "قيد الشحن").getOrThrow()
        adminRepo.updateRedemptionStatus(adminUser.id, req2.id, RedemptionStatus.COMPLETED, "ZAIN-TX-99", "تم الشحن").getOrThrow()

        val afterComplete = repo.observeWallet(normalUser.id).first()!!
        assertEquals(7000L, afterComplete.availablePoints)
        assertEquals(0L, afterComplete.pendingPoints)
        assertEquals(5000L, afterComplete.redeemedPoints)

        // Verify immutable audit log entries recorded & revenue/cost report accurate
        val logs = adminRepo.observeAuditLogs().first()
        assertTrue(logs.any { it.action == "CLAIM_INITIAL_SUPER_ADMIN" })
        assertTrue(logs.any { it.action == "ADJUST_POINTS" })
        assertTrue(logs.any { it.action == "REDEMPTION_REJECTED" })
        assertTrue(logs.any { it.action == "REDEMPTION_COMPLETED" })

        val report = adminRepo.computeRevenueCostReport(adminUser.id).getOrThrow()
        assertEquals(4850L, report.completedPayoutCostIqd)
        assertEquals(1, report.completedRedemptionsCount)
    }
}
