package pt.cadernetadigital.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.ui.componentes.Logo
import pt.cadernetadigital.app.ui.theme.CadernetaDigitalTheme

@Composable
fun LoginScreen(
    aoEntrar: (Perfil) -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    LaunchedEffect(estado.destino) {
        estado.destino?.let {
            aoEntrar(it)
            viewModel.navegou()
        }
    }

    LoginConteudo(
        estado = estado,
        aoMudarEmail = viewModel::mudarEmail,
        aoMudarPassword = viewModel::mudarPassword,
        aoEntrar = viewModel::entrar,
        aoEntrarComGoogle = { viewModel.entrarComGoogle(contexto) },
    )
}

@Composable
private fun LoginConteudo(
    estado: LoginEstado,
    aoMudarEmail: (String) -> Unit,
    aoMudarPassword: (String) -> Unit,
    aoEntrar: () -> Unit,
    aoEntrarComGoogle: () -> Unit,
) {
    val foco = LocalFocusManager.current
    val cores = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Logo()
            Spacer(Modifier.size(10.dp))
            Text("Caderneta Digital", style = MaterialTheme.typography.titleMedium)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bem-vindo de volta", style = MaterialTheme.typography.displaySmall)
            Text(
                "As tuas aulas, a tua agenda e o teu progresso num só sítio.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedTextField(
                value = estado.email,
                onValueChange = aoMudarEmail,
                label = { Text("Email") },
                singleLine = true,
                enabled = !estado.aCarregar,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.small,
                colors = cores,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = estado.password,
                onValueChange = aoMudarPassword,
                label = { Text("Password") },
                singleLine = true,
                enabled = !estado.aCarregar,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { foco.clearFocus(); aoEntrar() }),
                shape = MaterialTheme.shapes.small,
                colors = cores,
                modifier = Modifier.fillMaxWidth(),
            )

            estado.erro?.let { erro ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        erro,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            Button(
                onClick = { foco.clearFocus(); aoEntrar() },
                enabled = !estado.aCarregar,
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                if (estado.aCarregar) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Entrar", style = MaterialTheme.typography.titleMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    "ou",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            }

            OutlinedButton(
                onClick = { foco.clearFocus(); aoEntrarComGoogle() },
                enabled = !estado.aCarregar,
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text(
                    "Continuar com Google",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(Modifier.weight(1f, fill = false))
        Text(
            "Versão de demonstração com dados fictícios",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    CadernetaDigitalTheme {
        LoginConteudo(
            estado = LoginEstado(email = "rui@caderneta.test", erro = "Email ou password errados."),
            aoMudarEmail = {},
            aoMudarPassword = {},
            aoEntrar = {},
            aoEntrarComGoogle = {},
        )
    }
}
