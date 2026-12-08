package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.BuildConfig
import com.example.data.model.CarrierType
import com.example.data.model.QuizCodec
import com.example.data.model.QuizQuestion
import com.example.data.model.TaskCategory
import com.example.data.model.VerificationMode

@Database(
    entities = [
        UserEntity::class,
        WalletEntity::class,
        TransactionEntity::class,
        TaskEntity::class,
        TaskCompletionEntity::class,
        RewardEntity::class,
        RedemptionRequestEntity::class,
        ReferralEntity::class,
        NotificationEntity::class,
        AdminEntity::class,
        AppSettingEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EarnIraqDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun walletDao(): WalletDao
    abstract fun transactionDao(): TransactionDao
    abstract fun taskDao(): TaskDao
    abstract fun taskCompletionDao(): TaskCompletionDao
    abstract fun rewardDao(): RewardDao
    abstract fun redemptionDao(): RedemptionDao
    abstract fun referralDao(): ReferralDao
    abstract fun notificationDao(): NotificationDao
    abstract fun adminDao(): AdminDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var instance: EarnIraqDatabase? = null

        fun getInstance(context: Context): EarnIraqDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EarnIraqDatabase::class.java,
                    "earn_iraq_secure.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
    }
}

/**
 * Seeds ONLY genuine catalog structure (Iraqi telecom packages, default admin settings,
 * and verifiable tasks across all 8 sections). NEVER seeds fake user earnings or fake balances.
 */
object SeedCatalog {
    fun defaultSettings(): List<AppSettingEntity> = listOf(
        AppSettingEntity("min_redemption_points", "5000", "الحد الأدنى للاستبدال (نقطة)", "POINTS"),
        AppSettingEntity("iqd_per_point", "1.0", "قيمة النقطة الواحدة (د.ع)", "POINTS"),
        AppSettingEntity("daily_bonus_points", "25", "المكافأة اليومية الأساسية (نقطة)", "REWARDS"),
        AppSettingEntity("streak_bonus_step", "10", "زيادة السلسلة اليومية (نقطة)", "REWARDS"),
        AppSettingEntity("referral_bonus_points", "150", "مكافأة الإحالة المؤهلة (نقطة)", "REWARDS"),
        AppSettingEntity("referral_required_tasks", "2", "المهام المطلوبة لتأهيل الإحالة", "REFERRALS"),
        AppSettingEntity("max_redemptions_per_day", "3", "أقصى عدد طلبات استبدال يومياً", "SECURITY"),
        AppSettingEntity("ad_daily_cap", "5", "الحد اليومي لمشاهدة الإعلانات", "ADS"),
        AppSettingEntity("ad_reward_points", "15", "نقاط الإعلان المعتمد (بعد SSV)", "ADS"),
        AppSettingEntity("ad_ecpm_iqd", "3200", "متوسط عائد eCPM التقديري (د.ع)", "ADS"),
        AppSettingEntity("ad_ssv_enabled", "false", "تفعيل التحقق من الإعلانات عبر الخادم (SSV)", "ADS"),
        AppSettingEntity("ad_ssv_endpoint", "", "رابط خادم التحقق من الإعلانات (HTTPS)", "ADS"),
        AppSettingEntity("backend_api_url", BuildConfig.BACKEND_API_BASE_URL, "رابط الخادم الرسمي للشحن (HTTPS)", "INTEGRATION"),
        AppSettingEntity("fcm_configured", "false", "حالة تفعيل Firebase Cloud Messaging", "INTEGRATION"),
        AppSettingEntity("maintenance_mode", "false", "وضع الصيانة للتطبيق", "GENERAL")
    )

    fun defaultRewards(): List<RewardEntity> = listOf(
        // Asiacell
        RewardEntity("rew_asia_5", CarrierType.ASIACELL.raw, "آسياسيل", "رصيد آسياسيل 5,000 د.ع", 5000, 5000, 4850, "IQ-ASIA-5K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 1),
        RewardEntity("rew_asia_10", CarrierType.ASIACELL.raw, "آسياسيل", "رصيد آسياسيل 10,000 د.ع", 10000, 10000, 9650, "IQ-ASIA-10K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 2),
        RewardEntity("rew_asia_15", CarrierType.ASIACELL.raw, "آسياسيل", "رصيد آسياسيل 15,000 د.ع", 15000, 15000, 14450, "IQ-ASIA-15K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 3),
        RewardEntity("rew_asia_25", CarrierType.ASIACELL.raw, "آسياسيل", "رصيد آسياسيل 25,000 د.ع", 25000, 25000, 24000, "IQ-ASIA-25K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 4),
        // Zain Iraq
        RewardEntity("rew_zain_5", CarrierType.ZAIN_IRAQ.raw, "زين العراق", "رصيد زين العراق 5,000 د.ع", 5000, 5000, 4850, "IQ-ZAIN-5K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 1),
        RewardEntity("rew_zain_10", CarrierType.ZAIN_IRAQ.raw, "زين العراق", "رصيد زين العراق 10,000 د.ع", 10000, 10000, 9650, "IQ-ZAIN-10K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 2),
        RewardEntity("rew_zain_15", CarrierType.ZAIN_IRAQ.raw, "زين العراق", "رصيد زين العراق 15,000 د.ع", 15000, 15000, 14450, "IQ-ZAIN-15K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 3),
        RewardEntity("rew_zain_25", CarrierType.ZAIN_IRAQ.raw, "زين العراق", "رصيد زين العراق 25,000 د.ع", 25000, 25000, 24000, "IQ-ZAIN-25K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 4),
        // Korek
        RewardEntity("rew_korek_5", CarrierType.KOREK.raw, "كورك", "رصيد كورك 5,000 د.ع", 5000, 5000, 4820, "IQ-KOREK-5K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 1),
        RewardEntity("rew_korek_10", CarrierType.KOREK.raw, "كورك", "رصيد كورك 10,000 د.ع", 10000, 10000, 9600, "IQ-KOREK-10K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 2),
        RewardEntity("rew_korek_15", CarrierType.KOREK.raw, "كورك", "رصيد كورك 15,000 د.ع", 15000, 15000, 14400, "IQ-KOREK-15K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 3),
        RewardEntity("rew_korek_25", CarrierType.KOREK.raw, "كورك", "رصيد كورك 25,000 د.ع", 25000, 25000, 23900, "IQ-KOREK-25K", true, true, "تسليم بعد المراجعة اليدوية (أو API رسمي عند الربط)", 4)
    )

    fun defaultTasks(): List<TaskEntity> = listOf(
        // 1. Daily Tasks
        TaskEntity(
            id = "task_daily_checkin",
            category = TaskCategory.DAILY.raw,
            titleAr = "تأكيد الحضور اليومي",
            descriptionAr = "سجّل حضورك اليومي داخل التطبيق للحصول على نقاط النشاط المنتظم.",
            instructionsAr = "اضغط على زر تأكيد الحضور مرة واحدة كل يوم بتوقيت بغداد.",
            pointsReward = 20,
            estimatedRevenueIqd = 30,
            sourceProvider = "ميزانية الولاء والاحتفاظ بالمستخدمين",
            verificationMode = VerificationMode.DAILY_CHECKIN.raw,
            isDailyRepeatable = true,
            featured = true,
            sortOrder = 1
        ),
        TaskEntity(
            id = "task_daily_transparency",
            category = TaskCategory.DAILY.raw,
            titleAr = "التزام سياسة الاستخدام العادل",
            descriptionAr = "مراجعة وتأكيد قواعد منع الحسابات المكررة والنشاط الحقيقي.",
            instructionsAr = "أجب عن سؤال التحقق البسيط لتأكيد فهمك لشروط المنصة (مرة واحدة).",
            pointsReward = 40,
            estimatedRevenueIqd = 50,
            sourceProvider = "برنامج الترحيب المعتمد",
            verificationMode = VerificationMode.QUIZ_VERIFIED.raw,
            isDailyRepeatable = false,
            minPassPercent = 100,
            quizPayload = QuizCodec.encode(
                listOf(
                    QuizQuestion(
                        promptAr = "هل يُسمح بإنشاء حسابات مكررة أو استخدام نقرات وهمية لجمع النقاط؟",
                        optionsAr = listOf(
                            "لا، يؤدي ذلك لتجميد الحساب ورفض المكافآت",
                            "نعم، بلا قيود",
                            "فقط في عطلة نهاية الأسبوع"
                        ),
                        correctIndex = 0
                    )
                )
            ),
            featured = true,
            sortOrder = 2
        ),

        // 2. Rewarded Ads (STRICT SSV — zero fake clicks!)
        TaskEntity(
            id = "task_ad_admob_rewarded",
            category = TaskCategory.REWARDED_AD.raw,
            titleAr = "إعلان مكافأة معتمد (AdMob SSV)",
            descriptionAr = "مشاهدة إعلان فيديو كامل من شبكة Google AdMob مع تحقق خادمي.",
            instructionsAr = "تُضاف النقاط حصراً بعد استلام إشعار التحقق الموقّع (Server-Side Verification) من الخادم لمنع المشاهدات المصطنعة.",
            pointsReward = 15,
            estimatedRevenueIqd = 25,
            sourceProvider = "Google AdMob Rewarded (SSV)",
            verificationMode = VerificationMode.AD_SSV_REQUIRED.raw,
            isDailyRepeatable = true,
            featured = true,
            sortOrder = 3
        ),
        TaskEntity(
            id = "task_ad_unity_rewarded",
            category = TaskCategory.REWARDED_AD.raw,
            titleAr = "إعلان فيديو شريك (Unity Ads SSV)",
            descriptionAr = "إعلان مدفوع معتمد عبر Unity Ads مع توقيع HMAC من الخادم.",
            instructionsAr = "يتطلب تفعيل رابط خادم SSV في إعدادات الإدارة وربط SDK الرسمي عند النشر.",
            pointsReward = 15,
            estimatedRevenueIqd = 24,
            sourceProvider = "Unity LevelPlay / Ads (SSV)",
            verificationMode = VerificationMode.AD_SSV_REQUIRED.raw,
            isDailyRepeatable = true,
            sortOrder = 4
        ),

        // 3. Questions
        TaskEntity(
            id = "task_q_iraq_geography",
            category = TaskCategory.QUESTIONS.raw,
            titleAr = "سؤال اليوم: جغرافية العراق",
            descriptionAr = "أجب بشكل صحيح عن سؤال ثقافي حول مدن وأنهار العراق.",
            instructionsAr = "اختر الإجابة الصحيحة للتحقق الفوري وإضافة النقاط.",
            pointsReward = 35,
            estimatedRevenueIqd = 45,
            sourceProvider = "رعاية المحتوى الثقافي",
            verificationMode = VerificationMode.QUIZ_VERIFIED.raw,
            isDailyRepeatable = true,
            minPassPercent = 100,
            quizPayload = QuizCodec.encode(
                listOf(
                    QuizQuestion(
                        promptAr = "أين يلتقي نهرا دجلة والفرات ليشكّلا شط العرب؟",
                        optionsAr = listOf("القرنة في محافظة البصرة", "مدينة سامراء", "مدينة الرمادي", "قضاء زاخو"),
                        correctIndex = 0
                    )
                )
            ),
            featured = true,
            sortOrder = 5
        ),
        TaskEntity(
            id = "task_q_digital_safety",
            category = TaskCategory.QUESTIONS.raw,
            titleAr = "سؤال الأمان الرقمي",
            descriptionAr = "اختبر وعيك بحماية الحسابات وكلمات المرور.",
            instructionsAr = "أجب بدقة لإكمال التحقق وحصد النقاط.",
            pointsReward = 30,
            estimatedRevenueIqd = 40,
            sourceProvider = "حملة التوعية الرقمية",
            verificationMode = VerificationMode.QUIZ_VERIFIED.raw,
            isDailyRepeatable = false,
            minPassPercent = 100,
            quizPayload = QuizCodec.encode(
                listOf(
                    QuizQuestion(
                        promptAr = "ما الإجراء الأصح عند تلقي رسالة تطلب رمز التحقق وكلمة مرورك؟",
                        optionsAr = listOf(
                            "عدم مشاركتها أبداً والإبلاغ عن الرسالة",
                            "إرسالها بسرعة للحصول على هدية",
                            "نشرها في التعليقات"
                        ),
                        correctIndex = 0
                    )
                )
            ),
            sortOrder = 6
        ),

        // 4. Educational Quizzes
        TaskEntity(
            id = "task_quiz_mesopotamia",
            category = TaskCategory.EDUCATIONAL_QUIZ.raw,
            titleAr = "مسابقة حضارة وادي الرافدين",
            descriptionAr = "اختبار تعليمي من 3 أسئلة حول تاريخ العراق العريق (النجاح 67%+).",
            instructionsAr = "أكمل الأسئلة الثلاثة بنجاح للحصول على المكافأة الكاملة مرة واحدة.",
            pointsReward = 80,
            estimatedRevenueIqd = 110,
            sourceProvider = "رعاية المسابقات التعليمية",
            verificationMode = VerificationMode.QUIZ_VERIFIED.raw,
            isDailyRepeatable = false,
            minPassPercent = 67,
            quizPayload = QuizCodec.encode(
                listOf(
                    QuizQuestion(
                        promptAr = "ما اسم أول نظام كتابة اخترعه السومريون في جنوب العراق؟",
                        optionsAr = listOf("الكتابة المسمارية", "الهيروغليفية", "الأبجدية اللاتينية"),
                        correctIndex = 0
                    ),
                    QuizQuestion(
                        promptAr = "في أي مدينة بُنيت بوابة عشتار الشهيرة؟",
                        optionsAr = listOf("بابل", "أربيل", "النجف"),
                        correctIndex = 0
                    ),
                    QuizQuestion(
                        promptAr = "مَن أسس مدينة بغداد المدورة عام 762 ميلادي؟",
                        optionsAr = listOf("أبو جعفر المنصور", "حمورابي", "آشوربانيبال"),
                        correctIndex = 0
                    )
                )
            ),
            featured = true,
            sortOrder = 7
        ),
        TaskEntity(
            id = "task_quiz_tech_basics",
            category = TaskCategory.EDUCATIONAL_QUIZ.raw,
            titleAr = "مسابقة أساسيات التقنية والبرمجة",
            descriptionAr = "3 أسئلة تعليمية في الهواتف الذكية والإنترنت والأمن السيبراني.",
            instructionsAr = "حقق إجابتين صحيحتين على الأقل لتجاوز الاختبار.",
            pointsReward = 90,
            estimatedRevenueIqd = 120,
            sourceProvider = "رعاية الشركاء التقنيين",
            verificationMode = VerificationMode.QUIZ_VERIFIED.raw,
            isDailyRepeatable = false,
            minPassPercent = 67,
            quizPayload = QuizCodec.encode(
                listOf(
                    QuizQuestion(
                        promptAr = "ما البروتوكول الآمن لتشفير الاتصال بين التطبيق والخادم؟",
                        optionsAr = listOf("HTTPS", "FTP غير المشفر", "HTTP العادي"),
                        correctIndex = 0
                    ),
                    QuizQuestion(
                        promptAr = "ما اللغة الرسمية المفضلة لتطوير تطبيقات Android الحديثة؟",
                        optionsAr = listOf("Kotlin", "COBOL", "Pascal"),
                        correctIndex = 0
                    ),
                    QuizQuestion(
                        promptAr = "كيف يجب حفظ كلمات المرور في قاعدة البيانات؟",
                        optionsAr = listOf("مشفّرة بتجزئة آمنة مع Salt", "كنص صريح قابل للقراءة", "في اسم المستخدم"),
                        correctIndex = 0
                    )
                )
            ),
            sortOrder = 8
        ),

        // 5. Surveys (Trusted providers -> webhook / pending admin review)
        TaskEntity(
            id = "task_survey_bitlabs",
            category = TaskCategory.SURVEY.raw,
            titleAr = "استطلاع أبحاث السوق العراقي (BitLabs)",
            descriptionAr = "شارك رأيك حول خدمات الإنترنت والاتصالات في العراق.",
            instructionsAr = "بعد إتمام الاستطلاع لدى المزود المعتمد، أدخل رمز إتمام الاستطلاع ليُراجع وتُعتمد النقاط المعلقة.",
            pointsReward = 250,
            estimatedRevenueIqd = 380,
            sourceProvider = "BitLabs / Pollfish Surveys",
            verificationMode = VerificationMode.SURVEY_WEBHOOK_OR_REVIEW.raw,
            externalActionUrl = "https://www.bitlabs.ai",
            isDailyRepeatable = false,
            sortOrder = 9
        ),
        TaskEntity(
            id = "task_survey_cpx",
            category = TaskCategory.SURVEY.raw,
            titleAr = "استبيان تجربة التسوق الإلكتروني (CPX)",
            descriptionAr = "استطلاع قصير (5 دقائق) من مزود أبحاث رأي موثوق.",
            instructionsAr = "تبقى النقاط معلّقة حتى تأكيد Webhook المزود أو موافقة الإدارة لمنع الإجابات العشوائية.",
            pointsReward = 180,
            estimatedRevenueIqd = 280,
            sourceProvider = "CPX Research",
            verificationMode = VerificationMode.SURVEY_WEBHOOK_OR_REVIEW.raw,
            externalActionUrl = "https://www.cpx-research.com",
            isDailyRepeatable = false,
            sortOrder = 10
        ),

        // 6. Partner Offers (Pending manual review)
        TaskEntity(
            id = "task_partner_app_trial",
            category = TaskCategory.PARTNER_OFFER.raw,
            titleAr = "عرض شريك: التسجيل في خدمة معتمدة",
            descriptionAr = "جرّب تطبيق أحد الشركاء الرسميين وأرسل رقم مرجع التسجيل للتحقق.",
            instructionsAr = "أدخل رقم الطلب أو البريد المسجل لدى الشريك. تُضاف النقاط كـ (معلقة) حتى اعتماد الإدارة.",
            pointsReward = 400,
            estimatedRevenueIqd = 600,
            sourceProvider = "شبكة عروض الشركاء المعتمدة (CPA)",
            verificationMode = VerificationMode.MANUAL_REVIEW.raw,
            isDailyRepeatable = false,
            sortOrder = 11
        ),

        // 7. Referrals
        TaskEntity(
            id = "task_referral_invite",
            category = TaskCategory.REFERRAL.raw,
            titleAr = "ادعُ صديقاً موثوقاً للانضمام",
            descriptionAr = "شارك رمز دعوتك الخاص واحصل على مكافأة بعد تسجيل صديقك وإكماله لمهمتين حقيقيتين.",
            instructionsAr = "تُرفض الإحالات من نفس الجهاز أو الحسابات المكررة تلقائياً.",
            pointsReward = 150,
            estimatedRevenueIqd = 220,
            sourceProvider = "برنامج النمو والإحالات",
            verificationMode = VerificationMode.REFERRAL_RULE.raw,
            isDailyRepeatable = true,
            sortOrder = 12
        ),

        // 8. Login Bonus
        TaskEntity(
            id = "task_login_daily_streak",
            category = TaskCategory.LOGIN_BONUS.raw,
            titleAr = "مكافأة تسجيل الدخول اليومية",
            descriptionAr = "افتح التطبيق يومياً وحافظ على سلسلتك لمضاعفة مكافأة الدخول حتى 7 أيام.",
            instructionsAr = "تُحتسب مرة واحدة يومياً فقط عبر زر استلام المكافأة اليومية.",
            pointsReward = 25,
            estimatedRevenueIqd = 35,
            sourceProvider = "ميزانية مكافآت الدخول",
            verificationMode = VerificationMode.DAILY_CHECKIN.raw,
            isDailyRepeatable = true,
            featured = true,
            sortOrder = 13
        )
    )
}
