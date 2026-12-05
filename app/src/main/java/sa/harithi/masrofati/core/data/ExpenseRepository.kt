package sa.harithi.masrofati.core.data

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.common.ioResult
import sa.harithi.masrofati.core.database.ExpenseDao
import sa.harithi.masrofati.core.database.ExpenseEntity
import sa.harithi.masrofati.core.database.asDomain
import sa.harithi.masrofati.core.database.asEntity
import sa.harithi.masrofati.core.model.Expense

interface ExpenseRepository {
    /** المصروفات من بداية [from] حتى نهاية [to] (كلاهما فترات مالية). */
    fun observeBetween(from: FinancialPeriod, to: FinancialPeriod): Flow<List<Expense>>
    fun observeRecent(limit: Int): Flow<List<Expense>>
    fun observeAll(): Flow<List<Expense>>
    suspend fun get(id: Long): Result<Expense?>
    suspend fun add(amount: Long, categoryId: Long, note: String, date: LocalDate): Result<Long>
    suspend fun update(expense: Expense): Result<Unit>
    suspend fun delete(id: Long): Result<Expense?>
    suspend fun restore(expense: Expense): Result<Unit>
}

@Singleton
class OfflineExpenseRepository @Inject constructor(
    private val dao: ExpenseDao,
    private val time: TimeProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ExpenseRepository {

    override fun observeBetween(from: FinancialPeriod, to: FinancialPeriod): Flow<List<Expense>> =
        dao.observeInRange(from.start.toEpochDay(), to.endExclusive.toEpochDay())
            .map { list -> list.map(ExpenseEntity::asDomain) }

    override fun observeRecent(limit: Int): Flow<List<Expense>> =
        dao.observeRecent(limit).map { list -> list.map(ExpenseEntity::asDomain) }

    override fun observeAll(): Flow<List<Expense>> =
        dao.observeAll().map { list -> list.map(ExpenseEntity::asDomain) }

    override suspend fun get(id: Long): Result<Expense?> = ioResult(io) { dao.getById(id)?.asDomain() }

    override suspend fun add(amount: Long, categoryId: Long, note: String, date: LocalDate): Result<Long> =
        ioResult(io) {
            require(amount > 0L)
            dao.insert(
                ExpenseEntity(
                    amount = amount,
                    categoryId = categoryId,
                    note = note.trim(),
                    epochDay = date.toEpochDay(),
                    createdAtMillis = time.nowMillis(),
                ),
            )
        }

    override suspend fun update(expense: Expense): Result<Unit> = ioResult(io) {
        require(expense.amount > 0L)
        dao.update(expense.copy(note = expense.note.trim()).asEntity())
    }

    override suspend fun delete(id: Long): Result<Expense?> = ioResult(io) {
        val existing = dao.getById(id)?.asDomain()
        dao.deleteById(id)
        existing
    }

    override suspend fun restore(expense: Expense): Result<Unit> = ioResult(io) {
        dao.insert(expense.asEntity())
        Unit
    }
}
