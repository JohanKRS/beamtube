package ytslim.ui.mobile

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

/**
 * Quantas vezes a aba aberta foi tocada de novo na barra de baixo (ou no trilho do tablet deitado).
 * Cada aba recebe o dela; fora das abas (playlist, canal, Relacionados) fica sempre 0.
 */
val LocalTabTaps = compositionLocalOf { 0 }

/**
 * Tocar de novo na aba aberta sobe a lista dela até o começo (1.0.22, pedido do Johan), como no app
 * do YouTube. Não recarrega nada: puxar para baixo continua sendo o jeito de atualizar. Numa lista
 * longa, pula para perto do topo e anima só o fim, para não rolar centenas de vídeos.
 */
@Composable
fun ToTopOnTabTap(grid: LazyGridState) {
    val taps = LocalTabTaps.current
    // A contagem de quando a lista apareceu não conta: só os toques depois disso.
    val seen = remember { intArrayOf(taps) }
    LaunchedEffect(taps) {
        if (taps == seen[0]) return@LaunchedEffect
        seen[0] = taps
        if (grid.firstVisibleItemIndex > JUMP_FROM) grid.scrollToItem(JUMP_TO)
        grid.animateScrollToItem(0)
    }
}

private const val JUMP_FROM = 12
private const val JUMP_TO = 6
