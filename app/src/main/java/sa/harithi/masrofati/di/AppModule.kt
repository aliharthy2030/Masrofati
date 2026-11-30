package sa.harithi.masrofati.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.SystemTimeProvider
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.BackupRepository
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.FileBackupRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.data.OfflineCategoryRepository
import sa.harithi.masrofati.core.data.OfflineExpenseRepository
import sa.harithi.masrofati.core.data.OfflineLoanRepository
import sa.harithi.masrofati.core.database.AppDatabase
import sa.harithi.masrofati.core.database.CategoryDao
import sa.harithi.masrofati.core.database.ExpenseDao
import sa.harithi.masrofati.core.database.LoanDao
import sa.harithi.masrofati.core.database.MaintenanceDao
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.UserSettingsRepository

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder<AppDatabase>(context = context, name = "masrofati.db")
            .setDriver(BundledSQLiteDriver())
            .build()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideExpenseDao(db: AppDatabase): ExpenseDao = db.expenseDao()

    @Provides
    fun provideLoanDao(db: AppDatabase): LoanDao = db.loanDao()

    @Provides
    fun provideMaintenanceDao(db: AppDatabase): MaintenanceDao = db.maintenanceDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindCategories(impl: OfflineCategoryRepository): CategoryRepository

    @Binds abstract fun bindExpenses(impl: OfflineExpenseRepository): ExpenseRepository

    @Binds abstract fun bindLoans(impl: OfflineLoanRepository): LoanRepository

    @Binds abstract fun bindBackup(impl: FileBackupRepository): BackupRepository

    @Binds abstract fun bindSettings(impl: UserSettingsRepository): SettingsRepository

    @Binds abstract fun bindTime(impl: SystemTimeProvider): TimeProvider
}
