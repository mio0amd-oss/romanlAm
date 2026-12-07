# Romanism Reader — ProGuard / R8 rules
# قوانین پیش‌فرض AGP برای Compose و OkHttp کافی است؛ این‌ها فقط از حذف
# کلاس‌های خود برنامه موقع کوچک‌سازی جلوگیری می‌کنند.

-keep class ir.romanism.reader.model.** { *; }
-keep class ir.romanism.reader.network.** { *; }
-keep class ir.romanism.reader.pdf.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
