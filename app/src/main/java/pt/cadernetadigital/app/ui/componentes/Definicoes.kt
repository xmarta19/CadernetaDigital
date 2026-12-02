package pt.cadernetadigital.app.ui.componentes

import androidx.compose.runtime.compositionLocalOf
import pt.cadernetadigital.app.model.DefinicoesEscola

/**
 * Definições da escola (horário, mínimo de aulas, durações...) disponíveis em qualquer ecrã.
 * São dadas na MainActivity e mudam sozinhas quando o admin as altera no painel.
 */
val LocalDefinicoes = compositionLocalOf { DefinicoesEscola() }
