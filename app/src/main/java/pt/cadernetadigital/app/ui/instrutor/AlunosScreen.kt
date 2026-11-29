package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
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
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.theme.AmbarClaro
import pt.cadernetadigital.app.ui.theme.AmbarTexto

@Composable
fun AlunosScreen(estado: InstrutorEstado, aoAbrirAluno: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Alunos")
        AvisosSincronizacao(estado)
        when {
            estado.aCarregar -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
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

/** Aulas por sincronizar (âmbar) e aviso de que se está a ver o que está guardado no telemóvel. */
@Composable
fun AvisosSincronizacao(estado: InstrutorEstado) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (estado.pendentes > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(AmbarClaro)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    if (estado.pendentes == 1) "1 aula por sincronizar" else "${estado.pendentes} aulas por sincronizar",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmbarTexto,
                    modifier = Modifier.weight(1f),
                )
                Text("Envia quando houver rede", style = MaterialTheme.typography.bodySmall, color = AmbarTexto)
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
                    if (ultima != null) "Última aula: ${dataCurta(ultima)}" else "Ainda sem aulas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (p.pronto) Chip("Pronto para exame", TipoChip.PRINCIPAL)
            else Chip("${p.competenciasProntas}/12 competências")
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
