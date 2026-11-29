package pt.cadernetadigital.app.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Ecrã temporário enquanto o ecrã verdadeiro não existe. Mostra quem entrou e deixa terminar sessão. */
@Composable
fun EcraEmConstrucao(titulo: String, nome: String?, aoSair: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!nome.isNullOrBlank()) {
            Text("Olá, $nome", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(titulo, style = MaterialTheme.typography.headlineLarge)
        Text(
            "Este ecrã ainda está a ser feito.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = aoSair, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Terminar sessão")
        }
    }
}
