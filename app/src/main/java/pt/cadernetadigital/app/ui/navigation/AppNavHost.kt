package pt.cadernetadigital.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.ui.aluno.AlunoApp
import pt.cadernetadigital.app.ui.instrutor.InstrutorApp
import pt.cadernetadigital.app.ui.login.LoginScreen

/** Nomes das rotas da app. */
object Rotas {
    const val LOGIN = "login"
    const val INSTRUTOR = "instrutor"
    const val ALUNO = "aluno"

    fun doPerfil(perfil: Perfil): String = when (perfil) {
        Perfil.INSTRUTOR -> INSTRUTOR
        Perfil.ALUNO -> ALUNO
        Perfil.SECRETARIA, Perfil.ADMIN -> LOGIN // estes perfis usam o painel web
    }
}

@Composable
fun AppNavHost(modifier: Modifier = Modifier) {
    val container = (LocalContext.current.applicationContext as CadernetaApp).container
    val navController = rememberNavController()

    // Se já houver sessão, a app abre logo no ecrã do perfil, mesmo sem rede.
    val inicio = remember { container.perfilComSessao()?.let(Rotas::doPerfil) ?: Rotas.LOGIN }

    val escopo = rememberCoroutineScope()

    // Termina a sessão e apaga os dados deste utilizador no telemóvel (privacidade). Fica só o que está por enviar.
    val sair: () -> Unit = {
        escopo.launch {
            container.terminarSessaoEApagarDados()
            navController.irPara(Rotas.LOGIN)
        }
    }

    // Com sessão já iniciada, atualiza o perfil guardado sempre que a app volta ao ecrã.
    // Se a escola desativou a conta, termina a sessão e o login mostra o aviso.
    val ciclo = LocalLifecycleOwner.current
    LaunchedEffect(ciclo) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (container.perfilComSessao() != null && !container.atualizarPerfil()) sair()
        }
    }

    NavHost(navController = navController, startDestination = inicio, modifier = modifier) {
        composable(Rotas.LOGIN) {
            LoginScreen(aoEntrar = { perfil -> navController.irPara(Rotas.doPerfil(perfil)) })
        }
        composable(Rotas.INSTRUTOR) {
            InstrutorApp(aoSair = sair)
        }
        composable(Rotas.ALUNO) {
            AlunoApp(aoSair = sair)
        }
    }
}

/** Navega e limpa o histórico, para o botão "voltar" não regressar ao login (ou ao ecrã anterior ao sair). */
private fun NavHostController.irPara(rota: String) {
    navigate(rota) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
