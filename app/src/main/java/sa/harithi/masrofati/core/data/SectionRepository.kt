package sa.harithi.masrofati.core.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.common.ioResult
import sa.harithi.masrofati.core.database.MaintenanceDao
import sa.harithi.masrofati.core.database.NoteDao
import sa.harithi.masrofati.core.database.NoteEntity
import sa.harithi.masrofati.core.database.ObligationDao
import sa.harithi.masrofati.core.database.ObligationEntity
import sa.harithi.masrofati.core.database.SYSTEM_KEY_LOANS
import sa.harithi.masrofati.core.database.SectionDao
import sa.harithi.masrofati.core.database.SectionEntity
import sa.harithi.masrofati.core.database.asDomain
import sa.harithi.masrofati.core.database.asEntity
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.FinanceNote
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.core.model.Section
import sa.harithi.masrofati.core.model.SectionType

// ───────────── الأقسام ─────────────

interface SectionRepository {
    val sections: Flow<List<Section>>
    suspend fun ensureSeeded(): Result<Unit>
    suspend fun add(name: String, type: SectionType, iconKey: String, colorIndex: Int): Result<Long>
    suspend fun update(section: Section): Result<Unit>

    /** يحذف القسم وكل ما فيه. قسم السلف الأساسي لا يُحذف. */
    suspend fun delete(sectionId: Long): Result<Unit>
}

class SectionNotDeletableException : IllegalStateException("section cannot be deleted")

@Singleton
class OfflineSectionRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: SectionDao,
    private val maintenanceDao: MaintenanceDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : SectionRepository {

    override val sections: Flow<List<Section>> = dao.observeAll().map { list -> list.map { it.asDomain() } }

    override suspend fun ensureSeeded(): Result<Unit> = ioResult(io) {
        if (dao.count() == 0) {
            dao.insert(
                SectionEntity(
                    id = DEFAULT_LOANS_SECTION_ID,
                    name = context.getString(R.string.cat_loans),
                    type = SectionType.TRACKING.name,
                    iconKey = "loan",
                    colorIndex = 1,
                    sortOrder = 0,
                    systemKey = SYSTEM_KEY_LOANS,
                ),
            )
        }
    }

    override suspend fun add(name: String, type: SectionType, iconKey: String, colorIndex: Int): Result<Long> =
        ioResult(io) {
            require(name.isNotBlank())
            dao.insert(
                SectionEntity(
                    name = name.trim(),
                    type = type.name,
                    iconKey = iconKey,
                    colorIndex = colorIndex,
                    sortOrder = dao.maxSortOrder() + 1,
                    systemKey = "",
                ),
            )
        }

    override suspend fun update(section: Section): Result<Unit> = ioResult(io) {
        val existing = dao.getById(section.id) ?: throw NoSuchElementException("section ${section.id}")
        // النوع ومفتاح النظام لا يتغيران بعد الإنشاء حتى لا تضيع بيانات القسم.
        dao.update(
            existing.copy(
                name = section.name.trim(),
                iconKey = section.iconKey,
                colorIndex = section.colorIndex,
            ),
        )
    }

    override suspend fun delete(sectionId: Long): Result<Unit> = ioResult(io) {
        val section = dao.getById(sectionId)?.asDomain() ?: return@ioResult
        if (!section.isDeletable) throw SectionNotDeletableException()
        maintenanceDao.deleteSectionWithItems(sectionId)
    }
}

// ───────────── الالتزامات ─────────────

interface ObligationRepository {
    val obligations: Flow<List<Obligation>>
    suspend fun add(
        sectionId: Long,
        title: String,
        amount: Long,
        dueDate: LocalDate,
        recurringMonthly: Boolean,
        note: String,
    ): Result<Long>
    suspend fun update(obligation: Obligation): Result<Unit>
    suspend fun delete(id: Long): Result<Unit>

    /**
     * يسجّل الدفع. إن كان شهريًا يُنشأ استحقاق الشهر التالي، وإن مُرّر [expenseCategoryId]
     * يُسجَّل المبلغ مصروفًا في ذلك التصنيف حتى يظهر في التقارير.
     */
    suspend fun markPaid(id: Long, paidDate: LocalDate, expenseCategoryId: Long?): Result<Unit>
    suspend fun markUnpaid(id: Long): Result<Unit>
}

@Singleton
class OfflineObligationRepository @Inject constructor(
    private val dao: ObligationDao,
    private val expenseRepository: ExpenseRepository,
    private val time: TimeProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ObligationRepository {

    override val obligations: Flow<List<Obligation>> = dao.observeAll().map { list -> list.map { it.asDomain() } }

    override suspend fun add(
        sectionId: Long,
        title: String,
        amount: Long,
        dueDate: LocalDate,
        recurringMonthly: Boolean,
        note: String,
    ): Result<Long> = ioResult(io) {
        require(title.isNotBlank() && amount > 0)
        dao.insert(
            ObligationEntity(
                sectionId = sectionId,
                title = title.trim(),
                amount = amount,
                dueEpochDay = dueDate.toEpochDay(),
                isPaid = false,
                paidEpochDay = null,
                recurringMonthly = recurringMonthly,
                note = note.trim(),
                createdAtMillis = time.nowMillis(),
            ),
        )
    }

    override suspend fun update(obligation: Obligation): Result<Unit> = ioResult(io) {
        require(obligation.title.isNotBlank() && obligation.amount > 0)
        dao.update(obligation.asEntity())
    }

    override suspend fun delete(id: Long): Result<Unit> = ioResult(io) { dao.deleteById(id) }

    override suspend fun markPaid(id: Long, paidDate: LocalDate, expenseCategoryId: Long?): Result<Unit> = ioResult(io) {
        val item = dao.getById(id)?.asDomain() ?: throw NoSuchElementException("obligation $id")
        if (item.isPaid) return@ioResult
        dao.update(item.copy(isPaid = true, paidDate = paidDate).asEntity())
        if (item.recurringMonthly) {
            dao.insert(
                item.copy(id = 0, dueDate = item.dueDate.plusMonths(1), isPaid = false, paidDate = null, createdAtMillis = time.nowMillis())
                    .asEntity(),
            )
        }
        if (expenseCategoryId != null) {
            expenseRepository.add(item.amount, expenseCategoryId, item.title, paidDate).getOrThrow()
        }
    }

    override suspend fun markUnpaid(id: Long): Result<Unit> = ioResult(io) {
        val item = dao.getById(id)?.asDomain() ?: throw NoSuchElementException("obligation $id")
        dao.update(item.copy(isPaid = false, paidDate = null).asEntity())
    }
}

// ───────────── الملاحظات ─────────────

interface NoteRepository {
    val notes: Flow<List<FinanceNote>>
    suspend fun save(note: FinanceNote): Result<Long>
    suspend fun delete(id: Long): Result<Unit>
}

@Singleton
class OfflineNoteRepository @Inject constructor(
    private val dao: NoteDao,
    private val time: TimeProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : NoteRepository {

    override val notes: Flow<List<FinanceNote>> = dao.observeAll().map { list -> list.map { it.asDomain() } }

    /** id = 0 لإضافة ملاحظة جديدة، وغير ذلك للتعديل. */
    override suspend fun save(note: FinanceNote): Result<Long> = ioResult(io) {
        require(note.title.isNotBlank() || note.body.isNotBlank())
        val entity = NoteEntity(
            id = note.id,
            sectionId = note.sectionId,
            title = note.title.trim(),
            body = note.body.trim(),
            amount = note.amount.coerceAtLeast(0),
            updatedAtMillis = time.nowMillis(),
        )
        if (note.id == 0L) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            note.id
        }
    }

    override suspend fun delete(id: Long): Result<Unit> = ioResult(io) { dao.deleteById(id) }
}
