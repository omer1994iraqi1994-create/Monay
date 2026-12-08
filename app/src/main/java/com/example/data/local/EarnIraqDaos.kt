package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUser(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE referralCode = :code LIMIT 1")
    suspend fun getByReferralCode(code: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE deviceFingerprintHash = :hash")
    suspend fun countByDeviceHash(hash: String): Int

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    suspend fun getAllUsers(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity)

    @Update
    suspend fun update(user: UserEntity)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    fun observeWallet(userId: String): Flow<WalletEntity?>

    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    suspend fun getWallet(userId: String): WalletEntity?

    @Query("SELECT * FROM wallets")
    fun observeAllWallets(): Flow<List<WalletEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity)

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("SELECT COALESCE(SUM(totalEarnedPoints), 0) FROM wallets")
    suspend fun sumTotalEarnedPoints(): Long

    @Query("SELECT COALESCE(SUM(redeemedPoints), 0) FROM wallets")
    suspend fun sumTotalRedeemedPoints(): Long
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC LIMIT :limit")
    fun observeUserTransactions(userId: String, limit: Int = 100): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC LIMIT :limit")
    fun observeAllTransactions(limit: Int = 250): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(pointsDelta), 0) FROM transactions WHERE userId = :userId AND pointsDelta > 0 AND status = 'COMPLETED' AND createdAt >= :sinceMs")
    fun observeEarnedSince(userId: String, sinceMs: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE active = 1 ORDER BY sortOrder ASC, createdAt DESC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getById(taskId: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: String)
}

@Dao
interface TaskCompletionDao {
    @Query("SELECT * FROM task_completions WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserCompletions(userId: String): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions ORDER BY createdAt DESC LIMIT 200")
    fun observeAllCompletions(): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskCompletionEntity?

    @Query("SELECT * FROM task_completions WHERE userId = :userId AND taskId = :taskId AND completionWindowKey = :windowKey LIMIT 1")
    suspend fun findByUniqueKey(userId: String, taskId: String, windowKey: String): TaskCompletionEntity?

    @Query("SELECT COUNT(*) FROM task_completions WHERE userId = :userId AND status = 'VERIFIED'")
    suspend fun countVerifiedForUser(userId: String): Int

    @Query("SELECT COALESCE(SUM(estimatedRevenueIqd), 0) FROM task_completions WHERE status = 'VERIFIED'")
    suspend fun sumVerifiedRevenueIqd(): Long

    @Query("SELECT COUNT(*) FROM task_completions WHERE status = 'VERIFIED'")
    suspend fun countVerifiedTotal(): Int

    @Query("SELECT COUNT(*) FROM task_completions WHERE status = 'PENDING_REVIEW'")
    suspend fun countPendingTotal(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(completion: TaskCompletionEntity)

    @Update
    suspend fun update(completion: TaskCompletionEntity)
}

@Dao
interface RewardDao {
    @Query("SELECT * FROM rewards WHERE active = 1 ORDER BY carrier ASC, sortOrder ASC, amountIqd ASC")
    fun observeActiveRewards(): Flow<List<RewardEntity>>

    @Query("SELECT * FROM rewards ORDER BY carrier ASC, sortOrder ASC, amountIqd ASC")
    fun observeAllRewards(): Flow<List<RewardEntity>>

    @Query("SELECT * FROM rewards WHERE id = :rewardId LIMIT 1")
    suspend fun getById(rewardId: String): RewardEntity?

    @Query("SELECT COUNT(*) FROM rewards")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reward: RewardEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(rewards: List<RewardEntity>)

    @Query("DELETE FROM rewards WHERE id = :rewardId")
    suspend fun deleteById(rewardId: String)
}

@Dao
interface RedemptionDao {
    @Query("SELECT * FROM redemption_requests WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserRedemptions(userId: String): Flow<List<RedemptionRequestEntity>>

    @Query("SELECT * FROM redemption_requests ORDER BY createdAt DESC")
    fun observeAllRedemptions(): Flow<List<RedemptionRequestEntity>>

    @Query("SELECT * FROM redemption_requests WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RedemptionRequestEntity?

    @Query("SELECT COUNT(*) FROM redemption_requests WHERE userId = :userId AND createdAt >= :sinceMs")
    suspend fun countUserRequestsSince(userId: String, sinceMs: Long): Int

    @Query("SELECT COALESCE(SUM(providerCostIqd), 0) FROM redemption_requests WHERE status = 'Completed'")
    suspend fun sumCompletedCostIqd(): Long

    @Query("SELECT COALESCE(SUM(providerCostIqd), 0) FROM redemption_requests WHERE status IN ('Pending', 'Processing')")
    suspend fun sumPendingCostIqd(): Long

    @Query("SELECT COUNT(*) FROM redemption_requests WHERE status = 'Completed'")
    suspend fun countCompleted(): Int

    @Query("SELECT COUNT(*) FROM redemption_requests WHERE status IN ('Pending', 'Processing')")
    suspend fun countPending(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(request: RedemptionRequestEntity)

    @Update
    suspend fun update(request: RedemptionRequestEntity)
}

@Dao
interface ReferralDao {
    @Query("SELECT * FROM referrals WHERE referrerUserId = :userId ORDER BY createdAt DESC")
    fun observeUserReferrals(userId: String): Flow<List<ReferralEntity>>

    @Query("SELECT * FROM referrals ORDER BY createdAt DESC")
    fun observeAllReferrals(): Flow<List<ReferralEntity>>

    @Query("SELECT * FROM referrals WHERE referredUserId = :referredUserId LIMIT 1")
    suspend fun getByReferredUser(referredUserId: String): ReferralEntity?

    @Query("SELECT * FROM referrals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReferralEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(referral: ReferralEntity)

    @Update
    suspend fun update(referral: ReferralEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId OR userId = 'ALL' ORDER BY createdAt DESC LIMIT 100")
    fun observeForUser(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE (userId = :userId OR userId = 'ALL') AND isRead = 0")
    fun observeUnreadCount(userId: String): Flow<Int>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId OR userId = 'ALL'")
    suspend fun markAllRead(userId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(notification: NotificationEntity)
}

@Dao
interface AdminDao {
    @Query("SELECT * FROM admins WHERE userId = :userId AND active = 1 LIMIT 1")
    fun observeActiveAdmin(userId: String): Flow<AdminEntity?>

    @Query("SELECT * FROM admins WHERE userId = :userId AND active = 1 LIMIT 1")
    suspend fun getActiveAdmin(userId: String): AdminEntity?

    @Query("SELECT * FROM admins")
    fun observeAllAdmins(): Flow<List<AdminEntity>>

    @Query("SELECT COUNT(*) FROM admins WHERE active = 1")
    fun observeActiveAdminCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM admins WHERE active = 1")
    suspend fun countActiveAdmins(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(admin: AdminEntity)

    @Query("UPDATE admins SET active = 0 WHERE userId = :userId")
    suspend fun deactivate(userId: String)
}

@Dao
interface AppSettingDao {
    @Query("SELECT * FROM app_settings ORDER BY category ASC, key ASC")
    fun observeAll(): Flow<List<AppSettingEntity>>

    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettingEntity>

    @Query("SELECT value FROM app_settings WHERE key = :key LIMIT 1")
    suspend fun getValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: AppSettingEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(settings: List<AppSettingEntity>)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 250")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(log: AuditLogEntity)
}
