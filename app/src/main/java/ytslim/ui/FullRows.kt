package ytslim.ui

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import ytslim.data.MusicShelf

/**
 * [items] até a última linha inteira da [grid], com as colunas que ela tem neste aparelho
 * ([MusicShelf.fullRows]). Antes da primeira medida (colunas ainda 0), vão até o limite; o corte
 * chega no quadro seguinte, nas últimas linhas, fora da tela.
 */
@Composable
internal fun <T> rememberFullRows(grid: LazyGridState, items: List<T>): List<T> {
    // Só as colunas: rolar a grade não recompõe quem chama.
    val columns by remember(grid) { derivedStateOf { grid.layoutInfo.maxSpan } }
    return remember(items, columns) { MusicShelf.fullRows(items, columns) }
}
