package ytslim.ui.tv

import androidx.compose.runtime.Composable

/** A ordem das seções e as posições de rolagem vêm da mesma lista que desenha os Ajustes. */
internal class TvSettingsSections {
    class Destination(val firstRow: String, val titleIndex: Int)

    class Section(
        val key: String,
        val title: Int,
        val hint: Int?,
        val rows: List<Pair<Any, @Composable () -> Unit>>,
        val titleIndex: Int,
        val canJump: Boolean,
    ) {
        val firstRow = "$key:row:${rows.firstOrNull()?.first}"
    }

    val sections = mutableListOf<Section>()
    private var nextIndex = 1 // O título da página é o item 0.

    fun group(
        key: String,
        title: Int,
        hint: Int? = null,
        canJump: Boolean = true,
        rows: List<Pair<Any, @Composable () -> Unit>>,
    ) {
        sections += Section(key, title, hint, rows, nextIndex, canJump && rows.isNotEmpty())
        nextIndex += 1 + rows.size + if (hint == null) 0 else 1
    }

    /** Sem dar a volta nas pontas. Uma seção vazia não tem uma linha para receber o foco. */
    fun neighbor(row: String, forward: Boolean): Destination? {
        val group = row.substringBefore(':')
        val current = sections.indexOfFirst { it.key == group }
        if (current < 0) return null
        val step = if (forward) 1 else -1
        var index = current + step
        while (index in sections.indices) {
            val section = sections[index]
            if (section.canJump) return Destination(section.firstRow, section.titleIndex)
            index += step
        }
        return null
    }

    /** Ao recolher a escolha da playlist ou desbloquear um canal, a linha com foco pode sumir. */
    fun afterRemoval(row: String): Destination? {
        val key = row.substringBefore(':')
        val group = sections.firstOrNull { it.key == key } ?: return null
        val id = row.substringAfter(":row:")
        if (group.rows.any { it.first.toString() == id }) return null
        if (group.canJump) return Destination(group.firstRow, group.titleIndex)
        return neighbor(row, forward = true) ?: neighbor(row, forward = false)
    }
}
