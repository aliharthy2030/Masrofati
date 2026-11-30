package sa.harithi.masrofati.core.common

import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** المستودع هو حدّ الأخطاء: ينفّذ على خيط الإدخال والإخراج ويعيد Result، ولا يبتلع الإلغاء أبدًا. */
suspend fun <T> ioResult(io: CoroutineDispatcher, block: suspend () -> T): Result<T> = withContext(io) {
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

/** مصدر الوقت يُحقن ليمكن اختبار الحسابات المرتبطة باليوم الحالي. */
interface TimeProvider {
    fun today(): LocalDate
    fun nowMillis(): Long
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun today(): LocalDate = LocalDate.now(ZoneId.systemDefault())
    override fun nowMillis(): Long = System.currentTimeMillis()
}
