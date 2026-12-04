package pt.cadernetadigital.app.ui.aluno

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.contarTeoricas
import pt.cadernetadigital.app.model.tentativa
import pt.cadernetadigital.app.ui.componentes.BarraProgresso
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.horarioTeorica

/** "Código: aprovado", "Código a Qui, 10 dez, 10:00"... */
fun estadoDoCodigo(codigos: List<Exame>, agora: Long): String {
    codigos.firstOrNull { it.resultado == ResultadoExame.APROVADO }?.let { return "Código aprovado a ${dataCurta(it.inicio)}" }
    codigos.lastOrNull { it.resultado == null && it.fim > agora }?.let { return "Código a ${dataEHora(it.inicio)}" }
    if (codigos.any { it.resultado == null }) return "Código à espera do resultado"
    return "Código por marcar"
}

/** Separador das teóricas na agenda do aluno: quantas já fez, o código, as próximas e as que já fez. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeoricasDoAluno(estado: AlunoEstado) {
    val definicoes = LocalDefinicoes.current
    val minimo = definicoes.minTeoricas
    val agora = System.currentTimeMillis()
    val feitas = contarTeoricas(estado.minhasTeoricas, definicoes.teoricasPorHora)
    val fui = estado.minhasTeoricas.map { it.id }.toSet()
    // Uma aula em que o aluno já está marcado passa logo para "Já fui", mesmo antes de acabar.
    val proximas = estado.proximasTeoricas.filter { it.fim > agora && it.id !in fui }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Cartao(Modifier.fillMaxWidth()) {
            Text("$feitas de $minimo teóricas", style = MaterialTheme.typography.titleMedium)
            BarraProgresso((feitas.toFloat() / minimo).coerceIn(0f, 1f))
            Text(
                estadoDoCodigo(estado.codigos, agora),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            estado.codigos.filter { it.resultado != null }.forEach { e ->
                // Se não couber numa linha, o resultado passa para baixo em vez de partir a data.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${tentativa(e, estado.exames)}.ª tentativa, ${dataCurta(e.inicio)}",
                        style = MaterialTheme.typography.bodyMedium,
                        softWrap = false,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    val erradas = e.erradas?.let { if (it == 1) ", 1 errada" else ", $it erradas" }.orEmpty()
                    if (e.resultado == ResultadoExame.APROVADO) Chip("Aprovado$erradas", TipoChip.PRINCIPAL)
                    else Chip("Reprovado$erradas", TipoChip.AVISO)
                }
            }
        }

        Titulo("Próximas")
        if (proximas.isEmpty()) {
            Texto("Ainda não há teóricas marcadas.")
        }
        proximas.forEach { t -> CartaoTeorica(t, proxima = true) }

        Titulo("Já fui")
        val anteriores = estado.minhasTeoricas.asReversed()
        if (anteriores.isEmpty()) Texto("Ainda não foste a nenhuma teórica.")
        anteriores.forEach { t -> CartaoTeorica(t, proxima = false) }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Texto(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CartaoTeorica(t: Teorica, proxima: Boolean) {
    Cartao(Modifier.fillMaxWidth(), contorno = if (proxima) MaterialTheme.colorScheme.primary else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(horarioTeorica(t), style = MaterialTheme.typography.titleSmall)
                Text(t.tema, style = MaterialTheme.typography.bodyMedium)
                if (t.sumario.isNotBlank()) {
                    Text(t.sumario, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!proxima) Chip("Fui", TipoChip.PRINCIPAL)
        }
    }
}
