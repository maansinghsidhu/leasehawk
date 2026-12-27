package com.northfield.leasehawk.data.db

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.northfield.leasehawk.domain.ClauseCategory
import com.northfield.leasehawk.domain.ClauseSeverity
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseAnalyzerEngine
import com.northfield.leasehawk.domain.LeaseClause
import com.northfield.leasehawk.domain.LeaseDocument
import com.northfield.leasehawk.domain.MandatoryFeeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

@Entity(tableName = "leases")
data class LeaseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_name") val propertyName: String,
    @ColumnInfo(name = "state_code") val stateCode: String,
    @ColumnInfo(name = "base_rent_cents") val baseRentCents: Long,
    @ColumnInfo(name = "security_deposit_cents") val securityDepositCents: Long,
    @ColumnInfo(name = "lease_term_months") val leaseTermMonths: Int,
    @ColumnInfo(name = "notice_period_days") val noticePeriodDays: Int,
    @ColumnInfo(name = "early_termination_months") val earlyTerminationMonths: Double,
    @ColumnInfo(name = "lease_start_iso") val leaseStartIso: String,
    @ColumnInfo(name = "lease_end_iso") val leaseEndIso: String,
    @ColumnInfo(name = "has_auto_renewal_trap") val hasAutoRenewalTrap: Boolean,
    @ColumnInfo(name = "raw_text") val rawText: String,
    @ColumnInfo(name = "source_type") val sourceType: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long,
    @ColumnInfo(name = "ai_audit_json") val aiAuditJson: String? = null,
)

@Entity(
    tableName = "mandatory_fees",
    primaryKeys = ["lease_id", "fee_id"],
    foreignKeys = [
        ForeignKey(
            entity = LeaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["lease_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("lease_id")],
)
data class MandatoryFeeEntity(
    @ColumnInfo(name = "lease_id") val leaseId: String,
    @ColumnInfo(name = "fee_id") val feeId: String,
    val name: String,
    @ColumnInfo(name = "monthly_amount_cents") val monthlyAmountCents: Long,
    @ColumnInfo(name = "is_one_time_move_in") val isOneTimeMoveIn: Boolean,
    @ColumnInfo(name = "is_included") val isIncludedInEffectiveRent: Boolean,
    @ColumnInfo(name = "source_excerpt") val sourceExcerpt: String,
)

@Entity(
    tableName = "lease_clauses",
    foreignKeys = [
        ForeignKey(
            entity = LeaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["lease_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("lease_id")],
)
data class LeaseClauseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "lease_id") val leaseId: String,
    val category: String,
    val severity: String,
    val title: String,
    @ColumnInfo(name = "verbatim_excerpt") val verbatimExcerpt: String,
    @ColumnInfo(name = "plain_english_summary") val plainEnglishSummary: String,
    @ColumnInfo(name = "estimated_monthly_impact_cents") val estimatedMonthlyImpactCents: Long,
    @ColumnInfo(name = "statutory_reference") val statutoryReference: String,
    @ColumnInfo(name = "suggested_redline") val suggestedRedline: String,
    @ColumnInfo(name = "user_margin_note") val userMarginNote: String,
    @ColumnInfo(name = "is_bookmarked") val isBookmarked: Boolean,
)

@Dao
interface LeaseDao {
    @Query("SELECT * FROM leases ORDER BY updated_at_epoch_ms DESC")
    fun observeLeases(): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM mandatory_fees")
    fun observeAllFees(): Flow<List<MandatoryFeeEntity>>

    @Query("SELECT * FROM lease_clauses")
    fun observeAllClauses(): Flow<List<LeaseClauseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLease(lease: LeaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFees(fees: List<MandatoryFeeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClauses(clauses: List<LeaseClauseEntity>)

    @Query("DELETE FROM mandatory_fees WHERE lease_id = :leaseId")
    suspend fun deleteFeesForLease(leaseId: String)

    @Query("DELETE FROM lease_clauses WHERE lease_id = :leaseId")
    suspend fun deleteClausesForLease(leaseId: String)

    @Query("DELETE FROM leases WHERE id = :leaseId")
    suspend fun deleteLeaseById(leaseId: String)

    @Query("UPDATE mandatory_fees SET is_included = :included WHERE lease_id = :leaseId AND fee_id = :feeId")
    suspend fun setFeeIncluded(leaseId: String, feeId: String, included: Boolean)

    @Query("UPDATE lease_clauses SET user_margin_note = :note WHERE id = :clauseId")
    suspend fun updateClauseNote(clauseId: String, note: String)

    @Query("UPDATE lease_clauses SET is_bookmarked = :bookmarked WHERE id = :clauseId")
    suspend fun setClauseBookmarked(clauseId: String, bookmarked: Boolean)

    @Query("UPDATE leases SET ai_audit_json = :aiAuditJson, updated_at_epoch_ms = :updatedAt WHERE id = :leaseId")
    suspend fun saveAiAuditJson(leaseId: String, aiAuditJson: String, updatedAt: Long)

    @Transaction
    suspend fun replaceLeaseBundle(
        lease: LeaseEntity,
        fees: List<MandatoryFeeEntity>,
        clauses: List<LeaseClauseEntity>,
    ) {
        upsertLease(lease)
        deleteFeesForLease(lease.id)
        deleteClausesForLease(lease.id)
        if (fees.isNotEmpty()) upsertFees(fees)
        if (clauses.isNotEmpty()) upsertClauses(clauses)
    }
}

@Database(
    entities = [LeaseEntity::class, MandatoryFeeEntity::class, LeaseClauseEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class LeaseDatabase : RoomDatabase() {
    abstract fun leaseDao(): LeaseDao

    companion object {
        @Volatile
        private var instance: LeaseDatabase? = null

        fun getInstance(context: Context): LeaseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LeaseDatabase::class.java,
                    "leasehawk.db",
                ).build().also { instance = it }
            }
        }
    }
}

interface LeaseRepository {
    fun observeBundles(): Flow<List<LeaseAnalysisBundle>>
    suspend fun saveBundle(bundle: LeaseAnalysisBundle)
    suspend fun deleteLease(leaseId: String)
    suspend fun toggleFeeIncluded(leaseId: String, feeId: String, included: Boolean)
    suspend fun updateMarginNote(clauseId: String, note: String)
    suspend fun toggleClauseBookmark(clauseId: String, bookmarked: Boolean)
    suspend fun saveAiAudit(leaseId: String, aiJson: String)
}

class RoomLeaseRepository(private val dao: LeaseDao) : LeaseRepository {
    override fun observeBundles(): Flow<List<LeaseAnalysisBundle>> {
        return combine(
            dao.observeLeases(),
            dao.observeAllFees(),
            dao.observeAllClauses(),
        ) { leases, fees, clauses ->
            val feesByLease = fees.groupBy { it.leaseId }
            val clausesByLease = clauses.groupBy { it.leaseId }
            leases.map { entity ->
                val doc = entity.toDomain()
                val domainFees = feesByLease[entity.id].orEmpty().map { it.toDomain() }
                val domainClauses = clausesByLease[entity.id].orEmpty().map { it.toDomain() }
                LeaseAnalyzerEngine.recomputeBundle(doc, domainFees, domainClauses)
            }
        }
    }

    override suspend fun saveBundle(bundle: LeaseAnalysisBundle) = withContext(Dispatchers.IO) {
        dao.replaceLeaseBundle(
            lease = bundle.document.toEntity(),
            fees = bundle.fees.map { it.toEntity(bundle.document.id) },
            clauses = bundle.clauses.map { it.toEntity() },
        )
    }

    override suspend fun deleteLease(leaseId: String) = withContext(Dispatchers.IO) {
        dao.deleteLeaseById(leaseId)
    }

    override suspend fun toggleFeeIncluded(
        leaseId: String,
        feeId: String,
        included: Boolean,
    ) = withContext(Dispatchers.IO) {
        dao.setFeeIncluded(leaseId, feeId, included)
    }

    override suspend fun updateMarginNote(clauseId: String, note: String) = withContext(Dispatchers.IO) {
        dao.updateClauseNote(clauseId, note.take(1000))
    }

    override suspend fun toggleClauseBookmark(
        clauseId: String,
        bookmarked: Boolean,
    ) = withContext(Dispatchers.IO) {
        dao.setClauseBookmarked(clauseId, bookmarked)
    }

    override suspend fun saveAiAudit(leaseId: String, aiJson: String) = withContext(Dispatchers.IO) {
        dao.saveAiAuditJson(leaseId, aiJson, System.currentTimeMillis())
    }
}

private fun LeaseEntity.toDomain() = LeaseDocument(
    id = id,
    propertyName = propertyName,
    stateCode = stateCode,
    baseRentCents = baseRentCents,
    securityDepositCents = securityDepositCents,
    leaseTermMonths = leaseTermMonths,
    noticePeriodDays = noticePeriodDays,
    earlyTerminationMonths = earlyTerminationMonths,
    leaseStartIso = leaseStartIso,
    leaseEndIso = leaseEndIso,
    hasAutoRenewalTrap = hasAutoRenewalTrap,
    rawText = rawText,
    sourceType = sourceType,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    aiAuditJson = aiAuditJson,
)

private fun LeaseDocument.toEntity() = LeaseEntity(
    id = id,
    propertyName = propertyName,
    stateCode = stateCode,
    baseRentCents = baseRentCents,
    securityDepositCents = securityDepositCents,
    leaseTermMonths = leaseTermMonths,
    noticePeriodDays = noticePeriodDays,
    earlyTerminationMonths = earlyTerminationMonths,
    leaseStartIso = leaseStartIso,
    leaseEndIso = leaseEndIso,
    hasAutoRenewalTrap = hasAutoRenewalTrap,
    rawText = rawText,
    sourceType = sourceType,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    aiAuditJson = aiAuditJson,
)

private fun MandatoryFeeEntity.toDomain() = MandatoryFeeItem(
    id = feeId,
    name = name,
    monthlyAmountCents = monthlyAmountCents,
    isOneTimeMoveIn = isOneTimeMoveIn,
    isIncludedInEffectiveRent = isIncludedInEffectiveRent,
    sourceExcerpt = sourceExcerpt,
)

private fun MandatoryFeeItem.toEntity(leaseId: String) = MandatoryFeeEntity(
    leaseId = leaseId,
    feeId = id,
    name = name,
    monthlyAmountCents = monthlyAmountCents,
    isOneTimeMoveIn = isOneTimeMoveIn,
    isIncludedInEffectiveRent = isIncludedInEffectiveRent,
    sourceExcerpt = sourceExcerpt,
)

private fun LeaseClauseEntity.toDomain() = LeaseClause(
    id = id,
    leaseId = leaseId,
    category = runCatching { ClauseCategory.valueOf(category) }.getOrDefault(ClauseCategory.HIDDEN_FEES),
    severity = runCatching { ClauseSeverity.valueOf(severity) }.getOrDefault(ClauseSeverity.INFO),
    title = title,
    verbatimExcerpt = verbatimExcerpt,
    plainEnglishSummary = plainEnglishSummary,
    estimatedMonthlyImpactCents = estimatedMonthlyImpactCents,
    statutoryReference = statutoryReference,
    suggestedRedline = suggestedRedline,
    userMarginNote = userMarginNote,
    isBookmarked = isBookmarked,
)

private fun LeaseClause.toEntity() = LeaseClauseEntity(
    id = id,
    leaseId = leaseId,
    category = category.name,
    severity = severity.name,
    title = title,
    verbatimExcerpt = verbatimExcerpt,
    plainEnglishSummary = plainEnglishSummary,
    estimatedMonthlyImpactCents = estimatedMonthlyImpactCents,
    statutoryReference = statutoryReference,
    suggestedRedline = suggestedRedline,
    userMarginNote = userMarginNote,
    isBookmarked = isBookmarked,
)
