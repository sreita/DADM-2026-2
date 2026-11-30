package co.edu.unal.reto11

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The few Markdown blocks Gemini uses in its answers. */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val text: String, val indent: Int) : MdBlock
    data class Numbered(val number: String, val text: String, val indent: Int) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data object Rule : MdBlock
}

object Markdown {
    private val heading = Regex("^(#{1,6})\\s+(.*)$")
    private val bullet = Regex("^(\\s*)[-*•]\\s+(.*)$")
    private val numbered = Regex("^(\\s*)(\\d{1,2})[.)]\\s+(.*)$")
    private val rule = Regex("^\\s*([-*_])\\s*\\1\\s*\\1[\\s\\-*_]*$")

    fun blocks(md: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val paragraph = StringBuilder()
        fun flush() {
            if (paragraph.isNotBlank()) out += MdBlock.Paragraph(paragraph.toString().trim())
            paragraph.clear()
        }
        for (raw in md.lines()) {
            val line = raw.trimEnd()
            when {
                line.isBlank() -> flush()
                rule.matches(line) -> { flush(); out += MdBlock.Rule }
                heading.matches(line) -> {
                    flush()
                    val m = heading.find(line)!!
                    out += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2].replace("**", "").trim())
                }
                numbered.matches(line) -> {
                    flush()
                    val m = numbered.find(line)!!
                    out += MdBlock.Numbered(m.groupValues[2], m.groupValues[3], m.groupValues[1].length / 2)
                }
                bullet.matches(line) -> {
                    flush()
                    val m = bullet.find(line)!!
                    out += MdBlock.Bullet(m.groupValues[2], m.groupValues[1].length / 2)
                }
                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(line.trim())
                }
            }
        }
        flush()
        return out
    }

    /** **bold**, *italic* / _italic_ and `code`. Unclosed marks are shown as they are. */
    fun inline(text: String, accent: Color, code: Color): AnnotatedString = buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) || text.startsWith("__", i) -> {
                    val mark = text.substring(i, i + 2)
                    val end = text.indexOf(mark, i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent)) {
                            append(inline(text.substring(i + 2, end), accent, code))
                        }
                        i = end + 2
                    } else {
                        append(mark); i += 2
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i) {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = code)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('`'); i++
                    }
                }
                (text[i] == '*' || text[i] == '_') && i + 1 < text.length && !text[i + 1].isWhitespace() &&
                    (i == 0 || !text[i - 1].isLetterOrDigit()) -> {
                    val end = text.indexOf(text[i], i + 1)
                    if (end > i + 1 && !text[end - 1].isWhitespace()) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                        i = end + 1
                    } else {
                        append(text[i]); i++
                    }
                }
                else -> { append(text[i]); i++ }
            }
        }
    }
}

@Composable
fun MarkdownText(md: String, color: Color, accent: Color, muted: Color, modifier: Modifier = Modifier) {
    val blocks = Markdown.blocks(md)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    Markdown.inline(block.text, accent, muted),
                    color = color,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (block.level <= 2) 17.sp else 15.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                is MdBlock.Paragraph -> Text(
                    Markdown.inline(block.text, accent, muted), color = color, fontSize = 15.sp, lineHeight = 21.sp
                )
                is MdBlock.Bullet -> Row(Modifier.padding(start = (block.indent * 14).dp)) {
                    Text("•", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(Markdown.inline(block.text, accent, muted), color = color, fontSize = 15.sp, lineHeight = 21.sp)
                }
                is MdBlock.Numbered -> Row(Modifier.padding(start = (block.indent * 14).dp)) {
                    Text(
                        "${block.number}.", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(Markdown.inline(block.text, accent, muted), color = color, fontSize = 15.sp, lineHeight = 21.sp)
                }
                MdBlock.Rule -> HorizontalDivider(color = muted.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
