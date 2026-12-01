package com.omer.pdf.engine

import java.io.FileNotFoundException
import java.io.IOException

/**
 * Turns any Throwable into a short, readable message for the user.
 * The old code showed `ex.message`, which is NULL for OutOfMemoryError and many IO errors ->
 * the snackbar never appeared and saving "silently failed".
 */
object UserErrors {
    fun message(t: Throwable, arabic: Boolean): String {
        val root = generateSequence(t) { it.cause }.last()
        return when {
            t is OutOfMemoryError || root is OutOfMemoryError ->
                if (arabic) "الذاكرة غير كافية لمعالجة الصورة بهذه الدقة. جرّب جودة «عالية متوازنة — JPG 95%» أو عدد صفحات أقل."
                else "Not enough memory at this resolution. Try 'High Balanced — JPG 95%' quality or fewer pages."
            root is SecurityException || (root.message ?: "").contains("permission", true) ->
                if (arabic) "لا توجد صلاحية للحفظ في ذاكرة الجهاز. اسمح للتطبيق بالوصول للتخزين ثم أعد المحاولة."
                else "No permission to write to device storage. Allow storage access and try again."
            (root.message ?: "").contains("ENOSPC", true) || (root.message ?: "").contains("No space", true) ->
                if (arabic) "مساحة التخزين ممتلئة. احذف بعض الملفات ثم أعد المحاولة."
                else "Storage is full. Free up some space and try again."
            root is FileNotFoundException ->
                if (arabic) "الملف غير موجود أو تم حذفه." else "File not found or was deleted."
            root is IOException ->
                (if (arabic) "تعذّر حفظ/قراءة الملف: " else "Could not read/write the file: ") + (root.message ?: root.javaClass.simpleName)
            else ->
                (if (arabic) "حدث خطأ: " else "Error: ") + (t.message ?: root.message ?: t.javaClass.simpleName)
        }
    }

    fun downloadsCopyFailed(arabic: Boolean): String =
        if (arabic) "تم الحفظ داخل التطبيق، لكن تعذّر نسخ الملف إلى مجلد التنزيلات (Download/OmerPDF)."
        else "Saved inside the app, but copying to Downloads/OmerPDF failed."

    fun savedTo(arabic: Boolean, name: String): String =
        if (arabic) "تم الحفظ ✓  Download/OmerPDF/$name" else "Saved ✓  Download/OmerPDF/$name"
}
