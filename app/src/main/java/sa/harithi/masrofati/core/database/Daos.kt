package sa.harithi.masrofati.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE kind = :kind ORDER BY id ASC LIMIT 1")
    suspend fun getFirstByKind(kind: String): CategoryEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM categories")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExpenseDao {
    @Query(
        "SELECT * FROM expenses WHERE epochDay >= :startDay AND epochDay < :endDay " +
            "ORDER BY epochDay DESC, createdAtMillis DESC",
    )
    fun observeInRange(startDay: Long, endDay: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY epochDay DESC, createdAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY epochDay ASC, createdAtMillis ASC")
    suspend fun getAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY epochDay DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE expenses SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun reassignCategory(fromId: Long, toId: Long)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY epochDay DESC, createdAtMillis DESC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM repayments ORDER BY epochDay ASC, createdAtMillis ASC")
    fun observeRepayments(): Flow<List<RepaymentEntity>>

    @Query("SELECT * FROM loans ORDER BY epochDay ASC, createdAtMillis ASC")
    suspend fun getAllLoans(): List<LoanEntity>

    @Query("SELECT * FROM repayments ORDER BY epochDay ASC, createdAtMillis ASC")
    suspend fun getAllRepayments(): List<RepaymentEntity>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoan(id: Long): LoanEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM repayments WHERE loanId = :loanId")
    suspend fun repaidFor(loanId: Long): Long

    @Insert
    suspend fun insertLoan(loan: LoanEntity): Long

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: Long)

    @Insert
    suspend fun insertRepayment(repayment: RepaymentEntity): Long

    @Query("DELETE FROM repayments WHERE id = :id")
    suspend fun deleteRepayment(id: Long)

    @Query("DELETE FROM repayments WHERE loanId = :loanId")
    suspend fun deleteRepaymentsFor(loanId: Long)
}

/** عمليات تمسّ عدة جداول وتحتاج معاملة واحدة (حذف تصنيف، استعادة نسخة احتياطية). */
@Dao
abstract class MaintenanceDao {
    @Query("UPDATE expenses SET categoryId = :toId WHERE categoryId = :fromId")
    abstract suspend fun reassign(fromId: Long, toId: Long)

    @Query("DELETE FROM categories WHERE id = :id")
    abstract suspend fun deleteCategory(id: Long)

    @Query("DELETE FROM repayments WHERE loanId = :loanId")
    abstract suspend fun deleteRepaymentsFor(loanId: Long)

    @Query("DELETE FROM loans WHERE id = :id")
    abstract suspend fun deleteLoanRow(id: Long)

    @Query("DELETE FROM expenses")
    abstract suspend fun clearExpenses()

    @Query("DELETE FROM categories")
    abstract suspend fun clearCategories()

    @Query("DELETE FROM loans")
    abstract suspend fun clearLoans()

    @Query("DELETE FROM repayments")
    abstract suspend fun clearRepayments()

    @Insert
    abstract suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert
    abstract suspend fun insertExpenses(items: List<ExpenseEntity>)

    @Insert
    abstract suspend fun insertLoans(items: List<LoanEntity>)

    @Insert
    abstract suspend fun insertRepayments(items: List<RepaymentEntity>)

    @Query("DELETE FROM sections")
    abstract suspend fun clearSections()

    @Query("DELETE FROM obligations")
    abstract suspend fun clearObligations()

    @Query("DELETE FROM notes")
    abstract suspend fun clearNotes()

    @Insert
    abstract suspend fun insertSections(items: List<SectionEntity>)

    @Insert
    abstract suspend fun insertObligations(items: List<ObligationEntity>)

    @Insert
    abstract suspend fun insertNotes(items: List<NoteEntity>)

    @Query("DELETE FROM repayments WHERE loanId IN (SELECT id FROM loans WHERE sectionId = :sectionId)")
    abstract suspend fun deleteRepaymentsInSection(sectionId: Long)

    @Query("DELETE FROM loans WHERE sectionId = :sectionId")
    abstract suspend fun deleteLoansInSection(sectionId: Long)

    @Query("DELETE FROM obligations WHERE sectionId = :sectionId")
    abstract suspend fun deleteObligationsInSection(sectionId: Long)

    @Query("DELETE FROM notes WHERE sectionId = :sectionId")
    abstract suspend fun deleteNotesInSection(sectionId: Long)

    @Query("DELETE FROM sections WHERE id = :sectionId")
    abstract suspend fun deleteSectionRow(sectionId: Long)

    /** يحذف القسم وكل ما فيه (سلف ودفعات والتزامات وملاحظات) في معاملة واحدة. */
    @Transaction
    open suspend fun deleteSectionWithItems(sectionId: Long) {
        deleteRepaymentsInSection(sectionId)
        deleteLoansInSection(sectionId)
        deleteObligationsInSection(sectionId)
        deleteNotesInSection(sectionId)
        deleteSectionRow(sectionId)
    }

    /** ينقل مصروفات التصنيف إلى «أخرى» ثم يحذفه، في معاملة واحدة. */
    @Transaction
    open suspend fun deleteCategoryMovingExpenses(categoryId: Long, fallbackId: Long) {
        reassign(categoryId, fallbackId)
        deleteCategory(categoryId)
    }

    @Transaction
    open suspend fun deleteLoanWithRepayments(loanId: Long) {
        deleteRepaymentsFor(loanId)
        deleteLoanRow(loanId)
    }

    @Transaction
    open suspend fun replaceAll(
        categories: List<CategoryEntity>,
        expenses: List<ExpenseEntity>,
        sections: List<SectionEntity>,
        loans: List<LoanEntity>,
        repayments: List<RepaymentEntity>,
        obligations: List<ObligationEntity>,
        notes: List<NoteEntity>,
    ) {
        clearRepayments()
        clearLoans()
        clearObligations()
        clearNotes()
        clearSections()
        clearExpenses()
        clearCategories()
        insertCategories(categories)
        insertExpenses(expenses)
        insertSections(sections)
        insertLoans(loans)
        insertRepayments(repayments)
        insertObligations(obligations)
        insertNotes(notes)
    }
}

@Dao
interface SectionDao {
    @Query("SELECT * FROM sections ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<SectionEntity>

    @Query("SELECT COUNT(*) FROM sections")
    suspend fun count(): Int

    @Query("SELECT * FROM sections WHERE id = :id")
    suspend fun getById(id: Long): SectionEntity?

    @Query("SELECT * FROM sections WHERE systemKey = :key ORDER BY id ASC LIMIT 1")
    suspend fun getBySystemKey(key: String): SectionEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM sections")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insert(section: SectionEntity): Long

    @Update
    suspend fun update(section: SectionEntity)
}

@Dao
interface ObligationDao {
    @Query("SELECT * FROM obligations ORDER BY isPaid ASC, dueEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations ORDER BY id ASC")
    suspend fun getAll(): List<ObligationEntity>

    @Query("SELECT * FROM obligations WHERE id = :id")
    suspend fun getById(id: Long): ObligationEntity?

    @Insert
    suspend fun insert(item: ObligationEntity): Long

    @Update
    suspend fun update(item: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY id ASC")
    suspend fun getAll(): List<NoteEntity>

    @Insert
    suspend fun insert(item: NoteEntity): Long

    @Update
    suspend fun update(item: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}
