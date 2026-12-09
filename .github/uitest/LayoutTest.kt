import org.apache.pdfbox.pdmodel.PDDocument
import java.io.File

fun main(args: Array<String>) {
    val doc = PDDocument.load(File(args[0]))
    val lay = com.omer.pdf.engine.PageTextLayout.extract(doc, 0)
    println("glyphs=" + lay.glyphs.size)
    val lines = lay.glyphs.groupBy { it.line }
    for ((ln, gs) in lines) {
        val a = lay.glyphs.indexOf(gs.first()); val b = lay.glyphs.lastIndexOf(gs.last())
        println("LINE $ln: [" + lay.textOf(a, b) + "]")
    }
    fun word(x: Float, y: Float): String {
        val i = lay.nearestGlyph(x, y)!!
        val (a, b) = lay.wordRange(i)
        return lay.textOf(a, b)
    }
    println("WORD quick -> [" + word(0.1167f, 0.0968f) + "]")
    println("WORD lazy -> [" + word(0.4145f, 0.0968f) + "]")
    println("WORD arab -> [" + word(0.820f, 0.2427f) + "]")
    println("WORD 1185 -> [" + word(0.748f, 0.2793f) + "]")
    println("ALL ->\n" + lay.textOf(0, lay.glyphs.lastIndex))
}
