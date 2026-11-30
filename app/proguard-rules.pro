# قواعد R8 للتطبيق.
# مكتبات القالب (Hilt وRoom 3 وkotlinx.serialization وNavigation 3) تحمل قواعدها الخاصة؛ لا تكرّرها هنا.
# AGP 9 يعمل بوضع strict full mode: ‎-keep class A‎ لا يحفظ المُنشئ تلقائيًا، فاذكره صراحة عند الحاجة.

# أرقام الأسطر في تقارير الأعطال مع إخفاء أسماء الملفات الأصلية.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# مثال لصنف يُنشأ بالانعكاس (Reflection) — فعّله فقط عند الحاجة الفعلية:
# -keep class sa.harithi.masrofati.some.ReflectiveModel {
#     <init>();
#     <fields>;
# }
