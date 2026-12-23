package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.ui.componentes.Avatar
import pt.cadernetadigital.app.ui.componentes.BarraProgresso
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.EsqueletoCartoes
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.theme.LaranjaClaro
import pt.cadernetadigital.app.ui.theme.LaranjaTexto

@Composable
fun AlunosScreen(estado: InstrutorEstado, aoAbrirAluno: (String) -> Unit, aoVerRecusados: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Alunos")
        if (estado.pendentes > 0 || estado.recusados.isNotEmpty() || estado.aviso != null) Spacer(Modifier.height(10.dp))
        AvisosSincronizacao(estado, aoVerRecusados)
        when {
            estado.aCarregar -> Box(Modifier.padding(16.dp)) { EsqueletoCartoes(3) }
            estado.alunos.isEmpty() -> Text(
                "Ainda não tens alunos. A escola associa os alunos ao teu perfil.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(estado.alunos, key = { it.aluno.uid }) { item ->
                    CartaoAluno(item, aoAbrir = { aoAbrirAluno(item.aluno.uid) })
                }
            }
        }
    }
}

/** Aulas não aceites e por sincronizar (âmbar) e aviso se o Firestore recusar a leitura. */
@Composable
fun AvisosSincronizacao(estado: InstrutorEstado, aoVerRecusados: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (estado.recusados.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(LaranjaClaro)
                    .clickable(role = Role.Button, onClickLabel = "Ver aulas não aceites", onClick = aoVerRecusados)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    if (estado.recusados.size == 1) "1 aula não foi aceite" else "${estado.recusados.size} aulas não foram aceites",
                    style = MaterialTheme.typography.titleSmall,
                    color = LaranjaTexto,
                    modifier = Modifier.weight(1f),
                )
                Text("Ver", style = MaterialTheme.typography.labelLarge, color = LaranjaTexto)
            }
        }
        if (estado.pendentes > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(LaranjaClaro)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    if (estado.pendentes == 1) "1 aula por sincronizar" else "${estado.pendentes} aulas por sincronizar",
                    style = MaterialTheme.typography.titleSmall,
                    color = LaranjaTexto,
                    modifier = Modifier.weight(1f),
                )
                Text("Envia quando houver rede", style = MaterialTheme.typography.bodySmall, color = LaranjaTexto)
            }
        }
        estado.aviso?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CartaoAluno(item: AlunoComAulas, aoAbrir: () -> Unit) {
    val p = item.prontidao
    val ultima = item.aulas.maxOfOrNull { it.data }
    Cartao(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Abrir ficha", onClick = aoAbrir)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(item.aluno.nome)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.aluno.nome, style = MaterialTheme.typography.titleMedium)
                Text(
                    // Com letra grande a data passa inteira para a linha de baixo.
                    if (ultima != null) "Última aula: ${dataCurta(ultima).replace(' ', '\u00A0')}" else "Ainda sem aulas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (p.pronto) Chip("Pronto para exame", TipoChip.PRINCIPAL)
            else Text(
                "${p.competenciasProntas} de 12 prontas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BarraProgresso(p.aulasFeitas.toFloat() / p.minAulas, Modifier.weight(1f))
            Text(
                "${p.aulasFeitas} de ${p.minAulas}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
