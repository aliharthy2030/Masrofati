package sa.harithi.masrofati.core.common

import javax.inject.Qualifier

// حقن الـ Dispatcher بدل استدعاء Dispatchers.IO مباشرة يجعل الاختبار ممكنًا.
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
