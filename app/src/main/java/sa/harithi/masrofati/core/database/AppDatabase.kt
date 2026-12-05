package sa.harithi.masrofati.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// عند تغيير المخطط: ارفع version وأضف Migration، واحفظ مجلد app/schemas في Git.
@Database(
    entities = [
        CategoryEntity::class,
        ExpenseEntity::class,
        LoanEntity::class,
        RepaymentEntity::class,
        SectionEntity::class,
        ObligationEntity::class,
        NoteEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun loanDao(): LoanDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun sectionDao(): SectionDao
    abstract fun obligationDao(): ObligationDao
    abstract fun noteDao(): NoteDao
}

/**
 * الإصدار 2: الأقسام المرنة. يحافظ على كل بيانات المستخدم:
 * يُنشئ قسم «السلف» برقم 1 وتنتمي إليه كل السلف الموجودة.
 * يجب أن تطابق جمل الإنشاء ما يولّده Room حرفيًا (الأعمدة والفهارس والقيم الافتراضية).
 */
class Migration1To2(private val loansSectionName: String) : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `sections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `type` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorIndex` INTEGER NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, `systemKey` TEXT NOT NULL)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `obligations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sectionId` INTEGER NOT NULL, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                "`dueEpochDay` INTEGER NOT NULL, `isPaid` INTEGER NOT NULL, `paidEpochDay` INTEGER, " +
                "`recurringMonthly` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_sectionId` ON `obligations` (`sectionId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_dueEpochDay` ON `obligations` (`dueEpochDay`)")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sectionId` INTEGER NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                "`amount` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL)",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_sectionId` ON `notes` (`sectionId`)")
        connection.execSQL("ALTER TABLE `loans` ADD COLUMN `sectionId` INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_sectionId` ON `loans` (`sectionId`)")
        connection.prepare(
            "INSERT INTO `sections` (`id`, `name`, `type`, `iconKey`, `colorIndex`, `sortOrder`, `systemKey`) " +
                "VALUES (1, ?, 'TRACKING', 'loan', 1, 0, '$SYSTEM_KEY_LOANS')",
        ).use { statement ->
            statement.bindText(1, loansSectionName)
            statement.step()
        }
    }
}
