package sa.harithi.masrofati.core.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import sa.harithi.masrofati.core.common.IoDispatcher
import sa.harithi.masrofati.core.common.ioResult
import sa.harithi.masrofati.core.database.CategoryDao
import sa.harithi.masrofati.core.database.CategoryEntity
import sa.harithi.masrofati.core.database.MaintenanceDao
import sa.harithi.masrofati.core.database.asDomain
import sa.harithi.masrofati.core.database.asEntity
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind

interface CategoryRepository {
    val categories: Flow<List<Category>>
    suspend fun ensureSeeded(): Result<Unit>
    suspend fun add(
        name: String,
        iconKey: String,
        colorIndex: Int,
        hints: List<String>,
        monthlyBudget: Long,
    ): Result<Long>
    suspend fun update(category: Category): Result<Unit>

    /** يحذف تصنيفًا عاديًا وينقل مصروفاته إلى «أخرى». */
    suspend fun delete(categoryId: Long): Result<Unit>
}

class CategoryNotDeletableException : IllegalStateException("category cannot be deleted")

@Singleton
class OfflineCategoryRepository @Inject constructor(
    // سياق التطبيق (لا النشاط) لقراءة أسماء التصنيفات الافتراضية بلغة الجهاز.
    @ApplicationContext private val context: Context,
    private val dao: CategoryDao,
    private val maintenanceDao: MaintenanceDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : CategoryRepository {

    override val categories: Flow<List<Category>> =
        dao.observeAll().map { list -> list.map(CategoryEntity::asDomain) }

    override suspend fun ensureSeeded(): Result<Unit> = ioResult(io) {
        if (dao.count() == 0) {
            val res = context.resources
            dao.insertAll(
                DEFAULT_CATEGORIES.mapIndexed { index, def ->
                    CategoryEntity(
                        name = res.getString(def.name),
                        iconKey = def.iconKey,
                        colorIndex = def.colorIndex,
                        hints = res.getStringArray(def.hints).joinToString("|"),
                        kind = def.kind.name,
                        monthlyBudget = 0L,
                        sortOrder = index,
                    )
                },
            )
        }
    }

    override suspend fun add(
        name: String,
        iconKey: String,
        colorIndex: Int,
        hints: List<String>,
        monthlyBudget: Long,
    ): Result<Long> = ioResult(io) {
        val order = dao.maxSortOrder() + 1
        dao.insert(
            Category(
                id = 0,
                name = name.trim(),
                iconKey = iconKey,
                colorIndex = colorIndex,
                hints = hints,
                kind = CategoryKind.NORMAL,
                monthlyBudget = monthlyBudget.coerceAtLeast(0L),
                sortOrder = order,
            ).asEntity(),
        )
    }

    override suspend fun update(category: Category): Result<Unit> = ioResult(io) {
        dao.update(category.copy(name = category.name.trim()).asEntity())
    }

    override suspend fun delete(categoryId: Long): Result<Unit> = ioResult(io) {
        val target = dao.getById(categoryId)?.asDomain() ?: return@ioResult
        if (!target.isDeletable) throw CategoryNotDeletableException()
        val fallback = dao.getFirstByKind(CategoryKind.OTHER.name)
            ?: throw CategoryNotDeletableException()
        maintenanceDao.deleteCategoryMovingExpenses(categoryId, fallback.id)
    }
}
