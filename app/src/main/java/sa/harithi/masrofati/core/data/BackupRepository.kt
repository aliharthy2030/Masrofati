package sa.harithi.masrofati.core.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.common.ioResult
import sa.harithi.masrofati.core.database.CategoryDao
import sa.harithi.masrofati.core.database.CategoryEntity
import sa.harithi.masrofati.core.database.ExpenseDao
import sa.harithi.masrofati.core.database.ExpenseEntity
import sa.harithi.masrofati.core.database.LoanDao
import sa.harithi.masrofati.core.database.LoanEntity
import sa.harithi.masrofati.core.database.MaintenanceDao
import sa.harithi.masrofati.core.database.NoteDao
import sa.harithi.masrofati.core.database.NoteEntity
import sa.harithi.masrofati.core.database.ObligationDao
import sa.harithi.masrofati.core.database.ObligationEntity
import sa.harithi.masrofati.core.database.SYSTEM_KEY_LOANS
import sa.harithi.masrofati.core.database.SectionDao
import sa.harithi.masrofati.core.database.SectionEntity
import sa.harithi.masrofati.core.database.RepaymentEntity
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.SectionType

/**
 * لأن البيانات على الجهاز فقط: تصدير CSV يفتح في Excel، ونسخة احتياطية JSON
 * يحفظها المستخدم أين شاء (Drive، واتساب، ذاكرة) ويستعيدها على أي جهاز.
 * الوصول للملفات عبر Storage Access Framework فلا حاجة لأي إذن تخزين.
 */
interface BackupRepository {
    suspend fun exportCsv(uri: Uri): Result<Int>
    suspend fun exportBackup(uri: Uri): Result<Int>
    suspend fun importBackup(uri: Uri): Result<Int>
}

class InvalidBackupException : IllegalArgumentException("invalid backup file")

@Serializable
internal data class BackupFile(
    val app: String = BACKUP_APP_ID,
    val version: Int = BACKUP_VERSION,
    val categories: List<CategoryDto>,
    val expenses: List<ExpenseDto>,
    val loans: List<LoanDto>,
    val repayments: List<RepaymentDto>,
    // الإصدار 2: الأقسام المرنة (اختيارية لقراءة نسخ الإصدار 1).
    val sections: List<SectionDto> = emptyList(),
    val obligations: List<ObligationDto> = emptyList(),
    val notes: List<NoteDto> = emptyList(),
)

@Serializable
internal data class CategoryDto(
    val id: Long,
    val name: String,
    val iconKey: String,
    val colorIndex: Int,
    val hints: String = "",
    val kind: String,
    val monthlyBudget: Long = 0,
    val sortOrder: Int = 0,
)

@Serializable
internal data class ExpenseDto(
    val id: Long,
    val amount: Long,
    val categoryId: Long,
    val note: String = "",
    val epochDay: Long,
    val createdAtMillis: Long,
)

@Serializable
internal data class LoanDto(
    val id: Long,
    val sectionId: Long = DEFAULT_LOANS_SECTION_ID,
    val personName: String,
    val amount: Long,
    val note: String = "",
    val epochDay: Long,
    val createdAtMillis: Long,
)

@Serializable
internal data class RepaymentDto(
    val id: Long,
    val loanId: Long,
    val amount: Long,
    val epochDay: Long,
    val createdAtMillis: Long,
)

internal const val BACKUP_APP_ID = "masrofati"
@Serializable
internal data class SectionDto(
    val id: Long,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorIndex: Int,
    val sortOrder: Int,
    val systemKey: String = "",
)

@Serializable
internal data class ObligationDto(
    val id: Long,
    val sectionId: Long,
    val title: String,
    val amount: Long,
    val dueEpochDay: Long,
    val isPaid: Boolean,
    val paidEpochDay: Long? = null,
    val recurringMonthly: Boolean = false,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
internal data class NoteDto(
    val id: Long,
    val sectionId: Long,
    val title: String,
    val body: String,
    val amount: Long = 0,
    val updatedAtMillis: Long,
)

internal const val BACKUP_VERSION = 2

/** نسخ الإصدار 1 لا تحوي أقسامًا: نضيف قسم السلف الأساسي ليبقى كل شيء متسقًا. */
internal fun BackupFile.withDefaultSection(loansName: String): BackupFile =
    if (sections.any { it.systemKey == SYSTEM_KEY_LOANS }) {
        this
    } else {
        copy(
            sections = listOf(
                SectionDto(DEFAULT_LOANS_SECTION_ID, loansName, SectionType.TRACKING.name, "loan", 1, 0, SYSTEM_KEY_LOANS),
            ) + sections.filter { it.id != DEFAULT_LOANS_SECTION_ID },
        )
    }

/** فحص سلامة النسخة قبل استبدال البيانات: مراجع صحيحة ومبالغ موجبة وتصنيفات النظام موجودة. */
internal fun BackupFile.isValid(): Boolean {
    if (app != BACKUP_APP_ID || version > BACKUP_VERSION) return false
    val categoryIds = categories.map { it.id }.toSet()
    val loanIds = loans.map { it.id }.toSet()
    val kinds = categories.map { it.kind }
    return categories.isNotEmpty() &&
        categoryIds.size == categories.size &&
        kinds.all { k -> CategoryKind.entries.any { it.name == k } } &&
        CategoryKind.LOAN.name in kinds && CategoryKind.OTHER.name in kinds &&
        expenses.all { it.categoryId in categoryIds && it.amount in 1..Money.MAX_HALALAS } &&
        loans.all { it.amount in 1..Money.MAX_HALALAS && it.personName.isNotBlank() } &&
        repayments.all { it.loanId in loanIds && it.amount > 0 } &&
        sectionIds().let { ids ->
            ids.size == sections.size &&
                sections.all { sec -> SectionType.entries.any { it.name == sec.type } } &&
                loans.all { it.sectionId in ids } &&
                obligations.all { it.sectionId in ids && it.amount in 1..Money.MAX_HALALAS } &&
                notes.all { it.sectionId in ids }
        }
}

private fun BackupFile.sectionIds(): Set<Long> = sections.map { it.id }.toSet()

@Singleton
class FileBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val categoryDao: CategoryDao,
    private val expenseDao: ExpenseDao,
    private val loanDao: LoanDao,
    private val sectionDao: SectionDao,
    private val obligationDao: ObligationDao,
    private val noteDao: NoteDao,
    private val maintenanceDao: MaintenanceDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : BackupRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    override suspend fun exportCsv(uri: Uri): Result<Int> = ioResult(io) {
        val res = context.resources
        val categories = categoryDao.getAll().associateBy { it.id }
        val expenses = expenseDao.getAll()
        val loans = loanDao.getAllLoans()
        val repayments = loanDao.getAllRepayments().groupBy { it.loanId }
        val loanCategory = categories.values.firstOrNull { it.kind == CategoryKind.LOAN.name }?.name
            ?: res.getString(R.string.cat_loans)
        val sectionNames = sectionDao.getAll().associate { it.id to it.name }

        val sb = StringBuilder()
        sb.append(0xFEFF.toChar()) // BOM ليعرض Excel العربية بشكل صحيح
        sb.appendCsvRow(
            res.getString(R.string.csv_date),
            res.getString(R.string.csv_category),
            res.getString(R.string.csv_amount),
            res.getString(R.string.csv_note),
            res.getString(R.string.csv_person),
            res.getString(R.string.csv_repaid),
            res.getString(R.string.csv_remaining),
        )
        expenses.forEach { e ->
            sb.appendCsvRow(
                LocalDate.ofEpochDay(e.epochDay).toString(),
                categories[e.categoryId]?.name.orEmpty(),
                Money.toEditableText(e.amount),
                e.note,
                "", "", "",
            )
        }
        loans.forEach { l ->
            val repaid = repayments[l.id].orEmpty().sumOf { it.amount }
            sb.appendCsvRow(
                LocalDate.ofEpochDay(l.epochDay).toString(),
                if (l.sectionId == DEFAULT_LOANS_SECTION_ID) loanCategory else sectionNames[l.sectionId] ?: loanCategory,
                Money.toEditableText(l.amount),
                l.note,
                l.personName,
                Money.toEditableText(repaid),
                Money.toEditableText((l.amount - repaid).coerceAtLeast(0)),
            )
        }
        writeText(uri, sb.toString())
        expenses.size + loans.size
    }

    override suspend fun exportBackup(uri: Uri): Result<Int> = ioResult(io) {
        val file = BackupFile(
            categories = categoryDao.getAll().map {
                CategoryDto(it.id, it.name, it.iconKey, it.colorIndex, it.hints, it.kind, it.monthlyBudget, it.sortOrder)
            },
            expenses = expenseDao.getAll().map {
                ExpenseDto(it.id, it.amount, it.categoryId, it.note, it.epochDay, it.createdAtMillis)
            },
            loans = loanDao.getAllLoans().map {
                LoanDto(it.id, it.sectionId, it.personName, it.amount, it.note, it.epochDay, it.createdAtMillis)
            },
            repayments = loanDao.getAllRepayments().map {
                RepaymentDto(it.id, it.loanId, it.amount, it.epochDay, it.createdAtMillis)
            },
            sections = sectionDao.getAll().map {
                SectionDto(it.id, it.name, it.type, it.iconKey, it.colorIndex, it.sortOrder, it.systemKey)
            },
            obligations = obligationDao.getAll().map {
                ObligationDto(
                    it.id, it.sectionId, it.title, it.amount, it.dueEpochDay, it.isPaid,
                    it.paidEpochDay, it.recurringMonthly, it.note, it.createdAtMillis,
                )
            },
            notes = noteDao.getAll().map { NoteDto(it.id, it.sectionId, it.title, it.body, it.amount, it.updatedAtMillis) },
        )
        writeText(uri, json.encodeToString(BackupFile.serializer(), file))
        file.expenses.size + file.loans.size
    }

    override suspend fun importBackup(uri: Uri): Result<Int> = ioResult(io) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            // حدّ أعلى للحجم (20MB) حماية من ملفات ضخمة أو خبيثة.
            val bytes = input.readBytes()
            if (bytes.size > MAX_BACKUP_BYTES) throw InvalidBackupException()
            bytes.toString(Charsets.UTF_8)
        } ?: throw IOException("cannot open $uri")

        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException()
        }.withDefaultSection(context.getString(R.string.cat_loans))
        if (!file.isValid()) throw InvalidBackupException()

        maintenanceDao.replaceAll(
            categories = file.categories.map {
                CategoryEntity(it.id, it.name, it.iconKey, it.colorIndex, it.hints, it.kind, it.monthlyBudget, it.sortOrder)
            },
            expenses = file.expenses.map {
                ExpenseEntity(it.id, it.amount, it.categoryId, it.note, it.epochDay, it.createdAtMillis)
            },
            sections = file.sections.map {
                SectionEntity(it.id, it.name, it.type, it.iconKey, it.colorIndex, it.sortOrder, it.systemKey)
            },
            loans = file.loans.map {
                LoanEntity(it.id, it.sectionId, it.personName, it.amount, it.note, it.epochDay, it.createdAtMillis)
            },
            repayments = file.repayments.map {
                RepaymentEntity(it.id, it.loanId, it.amount, it.epochDay, it.createdAtMillis)
            },
            obligations = file.obligations.map {
                ObligationEntity(
                    it.id, it.sectionId, it.title, it.amount, it.dueEpochDay, it.isPaid,
                    it.paidEpochDay, it.recurringMonthly, it.note, it.createdAtMillis,
                )
            },
            notes = file.notes.map { NoteEntity(it.id, it.sectionId, it.title, it.body, it.amount, it.updatedAtMillis) },
        )
        file.expenses.size + file.loans.size + file.obligations.size + file.notes.size
    }

    private fun writeText(uri: Uri, text: String) {
        // "wt" يقتطع الملف إن كان موجودًا بدل الكتابة فوق جزء منه.
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("cannot write $uri")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}

private fun StringBuilder.appendCsvRow(vararg cells: String) {
    cells.forEachIndexed { i, cell ->
        if (i > 0) append(',')
        // حماية من حقن الصيغ في Excel: الخلايا التي تبدأ بـ = + - @ تُسبق بفاصلة عليا.
        val safe = if (cell.isNotEmpty() && cell[0] in "=+-@") "'$cell" else cell
        append('"').append(safe.replace("\"", "\"\"")).append('"')
    }
    append("\r\n")
}
