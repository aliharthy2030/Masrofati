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
import sa.harithi.masrofati.core.database.RepaymentEntity
import sa.harithi.masrofati.core.model.CategoryKind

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
internal const val BACKUP_VERSION = 1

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
        repayments.all { it.loanId in loanIds && it.amount > 0 }
}

@Singleton
class FileBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val categoryDao: CategoryDao,
    private val expenseDao: ExpenseDao,
    private val loanDao: LoanDao,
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
                loanCategory,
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
                LoanDto(it.id, it.personName, it.amount, it.note, it.epochDay, it.createdAtMillis)
            },
            repayments = loanDao.getAllRepayments().map {
                RepaymentDto(it.id, it.loanId, it.amount, it.epochDay, it.createdAtMillis)
            },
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
        }
        if (!file.isValid()) throw InvalidBackupException()

        maintenanceDao.replaceAll(
            categories = file.categories.map {
                CategoryEntity(it.id, it.name, it.iconKey, it.colorIndex, it.hints, it.kind, it.monthlyBudget, it.sortOrder)
            },
            expenses = file.expenses.map {
                ExpenseEntity(it.id, it.amount, it.categoryId, it.note, it.epochDay, it.createdAtMillis)
            },
            loans = file.loans.map {
                LoanEntity(it.id, it.personName, it.amount, it.note, it.epochDay, it.createdAtMillis)
            },
            repayments = file.repayments.map {
                RepaymentEntity(it.id, it.loanId, it.amount, it.epochDay, it.createdAtMillis)
            },
        )
        file.expenses.size + file.loans.size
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
