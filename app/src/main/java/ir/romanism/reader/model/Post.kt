package ir.romanism.reader.model

data class Post(
    val fileName: String,
    val description: String,
    val fileUrl: String,
    // شماره‌ی ردیف رمان در فهرست (۱ تا …)؛ هرچه بزرگ‌تر، تازه‌تر.
    // برای مرتب‌سازی «جدیدترین» و «قدیمی‌ترین» استفاده می‌شود.
    val code: Int = 0,
)
