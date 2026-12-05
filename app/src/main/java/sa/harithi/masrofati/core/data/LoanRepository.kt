package sa.harithi.masrofati.core.data

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.common.ioResult
import sa.harithi.masrofati.core.database.LoanDao
import sa.harithi.masrofati.core.database.LoanEntity
import sa.harithi.masrofati.core.database.MaintenanceDao
import sa.harithi.masrofati.core.database.RepaymentEntity
import sa.harithi.masrofati.core.database.asDomain
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Loan

interface LoanRepository {
    /** كل السلف مع دفعات استردادها، الأحدث أولًا. */
    val loans: Flow<List<Loan>>
    suspend fun addLoan(
        personName: String,
        amount: Long,
        note: String,
        date: LocalDate,
        sectionId: Long = DEFAULT_LOANS_SECTION_ID,
    ): Result<Long>

    /** يسجّل مبلغًا مستردًا؛ يُرفض إن تجاوز المتبقي. */
    suspend fun addRepayment(loanId: Long, amount: Long, date: LocalDate): Result<Long>
    suspend fun deleteRepayment(repaymentId: Long): Result<Unit>
    suspend fun deleteLoan(loanId: Long): Result<Unit>
}

class RepaymentExceedsRemainingException : IllegalArgumentException("repayment exceeds remaining")

@Singleton
class OfflineLoanRepository @Inject constructor(
    private val dao: LoanDao,
    private val maintenanceDao: MaintenanceDao,
    private val time: TimeProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : LoanRepository {

    override val loans: Flow<List<Loan>> =
        combine(dao.observeLoans(), dao.observeRepayments()) { loans, repayments ->
            val byLoan = repayments.map(RepaymentEntity::asDomain).groupBy { it.loanId }
            loans.map { it.asDomain(byLoan[it.id].orEmpty()) }
        }

    override suspend fun addLoan(
        personName: String,
        amount: Long,
        note: String,
        date: LocalDate,
        sectionId: Long,
    ): Result<Long> =
        ioResult(io) {
            require(amount > 0L && personName.isNotBlank())
            dao.insertLoan(
                LoanEntity(
                    sectionId = sectionId,
                    personName = personName.trim(),
                    amount = amount,
                    note = note.trim(),
                    epochDay = date.toEpochDay(),
                    createdAtMillis = time.nowMillis(),
                ),
            )
        }

    override suspend fun addRepayment(loanId: Long, amount: Long, date: LocalDate): Result<Long> = ioResult(io) {
        require(amount > 0L)
        val loan = dao.getLoan(loanId) ?: throw NoSuchElementException("loan $loanId")
        val remaining = loan.amount - dao.repaidFor(loanId)
        if (amount > remaining) throw RepaymentExceedsRemainingException()
        dao.insertRepayment(
            RepaymentEntity(
                loanId = loanId,
                amount = amount,
                epochDay = date.toEpochDay(),
                createdAtMillis = time.nowMillis(),
            ),
        )
    }

    override suspend fun deleteRepayment(repaymentId: Long): Result<Unit> = ioResult(io) {
        dao.deleteRepayment(repaymentId)
    }

    override suspend fun deleteLoan(loanId: Long): Result<Unit> = ioResult(io) {
        maintenanceDao.deleteLoanWithRepayments(loanId)
    }
}
