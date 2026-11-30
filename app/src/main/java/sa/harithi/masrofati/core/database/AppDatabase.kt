package sa.harithi.masrofati.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase

// عند تغيير المخطط: ارفع version وأضف Migration أو autoMigrations، واحفظ مجلد app/schemas في Git.
@Database(
    entities = [
        CategoryEntity::class,
        ExpenseEntity::class,
        LoanEntity::class,
        RepaymentEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun loanDao(): LoanDao
    abstract fun maintenanceDao(): MaintenanceDao
}
