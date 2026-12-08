package pt.cadernetadigital.app.ui.login

import androidx.compose.foundation.background
import pt.cadernetadigital.app.ui.theme.FormaBotao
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.res.painterResource
import pt.cadernetadigital.app.R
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

    // No ecrã "Ativar conta", voltar atrás regressa a "Entrar".
    BackHandler(enabled = estado.ativar) { viewModel.mudarParaAtivar(false) }

    LoginConteudo(
        estado = estado,
        acoes = AcoesLogin(
            aoMudarEmail = viewModel::mudarEmail,
            aoMudarPassword = viewModel::mudarPassword,
            aoMudarCodigo = viewModel::mudarCodigo,
            aoEntrar = viewModel::entrar,
            aoAtivar = viewModel::ativar,
            aoEntrarComGoogle = { viewModel.entrarComGoogle(contexto) },
            aoEsquecerPassword = viewModel::pedirNovaPassword,
            aoMudarParaAtivar = viewModel::mudarParaAtivar,
        ),
    )
}

/** O que o ecrã de login pode pedir ao ViewModel. */
private class AcoesLogin(
    val aoMudarEmail: (String) -> Unit = {},
    val aoMudarPassword: (String) -> Unit = {},
    val aoMudarCodigo: (String) -> Unit = {},
    val aoEntrar: () -> Unit = {},
    val aoAtivar: () -> Unit = {},
    val aoEntrarComGoogle: () -> Unit = {},
    val aoEsquecerPassword: () -> Unit = {},
    val aoMudarParaAtivar: (Boolean) -> Unit = {},
)

@Composable
private fun LoginConteudo(estado: LoginEstado, acoes: AcoesLogin) {
    val ativar = estado.ativar
    val confirmar = if (ativar) acoes.aoAtivar else acoes.aoEntrar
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

        Text(if (ativar) "Ativar conta" else "Entrar", style = MaterialTheme.typography.displaySmall)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Email", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = estado.email,
                onValueChange = acoes.aoMudarEmail,
                placeholder = { Text("nome@exemplo.pt") },
                singleLine = true,
                enabled = !estado.aCarregar,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.small,
                colors = cores,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Email" },
            )
            if (ativar) {
                Text("Código da escola", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                OutlinedTextField(
                    value = estado.codigo,
                    onValueChange = acoes.aoMudarCodigo,
                    placeholder = { Text("ABCD-2345") },
                    singleLine = true,
                    enabled = !estado.aCarregar,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    shape = MaterialTheme.shapes.small,
                    colors = cores,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Código da escola" },
                )
            }
            Text(
                if (ativar) "Escolhe uma password" else "Password",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
            var verPassword by rememberSaveable { mutableStateOf(false) }
            OutlinedTextField(
                value = estado.password,
                onValueChange = acoes.aoMudarPassword,
                singleLine = true,
                enabled = !estado.aCarregar,
                visualTransformation = if (verPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { verPassword = !verPassword }) {
                        Icon(
                            painterResource(if (verPassword) R.drawable.ic_olho_fechado else R.drawable.ic_olho),
                            contentDescription = if (verPassword) "Esconder password" else "Mostrar password",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                supportingText = if (ativar) ({ Text("Pelo menos $MIN_PASSWORD caracteres") }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { foco.clearFocus(); confirmar() }),
                shape = MaterialTheme.shapes.small,
                colors = cores,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Password" },
            )
            if (!ativar) {
                TextButton(
                    onClick = { foco.clearFocus(); acoes.aoEsquecerPassword() },
                    enabled = !estado.aCarregar,
                    modifier = Modifier.align(Alignment.End),
                ) { Text("Esqueci-me da password") }
            }

            estado.info?.let { info ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        info,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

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
                shape = FormaBotao,
                onClick = { foco.clearFocus(); confirmar() },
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
                    Text(if (ativar) "Ativar conta" else "Entrar", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (ativar) {
                TextButton(
                    onClick = { foco.clearFocus(); acoes.aoMudarParaAtivar(false) },
                    enabled = !estado.aCarregar,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Já tenho conta. Entrar") }
                return@Column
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
                shape = FormaBotao,
                onClick = { foco.clearFocus(); acoes.aoEntrarComGoogle() },
                enabled = !estado.aCarregar,
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text(
                    "Continuar com Google",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            TextButton(
                onClick = { foco.clearFocus(); acoes.aoMudarParaAtivar(true) },
                enabled = !estado.aCarregar,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Tenho um código da escola") }
        }

    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    CadernetaDigitalTheme {
        LoginConteudo(
            estado = LoginEstado(email = "rui@caderneta.test", erro = "Email ou password errados."),
            acoes = AcoesLogin(),
        )
    }
}
