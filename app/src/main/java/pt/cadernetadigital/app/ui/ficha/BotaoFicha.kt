package pt.cadernetadigital.app.ui.ficha

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.cadernetadigital.app.ui.theme.FormaBotao
import java.io.File

/**
 * Botão que gera a ficha pessoal em PDF e abre o menu para a guardar ou partilhar.
 * O PDF é feito fora da linha principal, para o ecrã não prender.
 */
@Composable
fun BotaoFicha(gerar: (Context) -> File, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var aGerar by remember { mutableStateOf(false) }

    OutlinedButton(
        shape = FormaBotao,
        enabled = !aGerar,
        onClick = {
            aGerar = true
            escopo.launch {
                try {
                    val ficheiro = withContext(Dispatchers.IO) { gerar(contexto.applicationContext) }
                    FichaPdf.partilhar(contexto, ficheiro)
                } catch (e: Exception) {
                    Log.w("Ficha", "Não foi possível gerar a ficha", e)
                    Toast.makeText(contexto, "Não foi possível criar a ficha. Tenta outra vez.", Toast.LENGTH_SHORT).show()
                } finally {
                    aGerar = false
                }
            }
        },
        modifier = modifier.fillMaxWidth().height(50.dp),
    ) {
        if (aGerar) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Text("Descarregar a minha ficha (PDF)")
    }
}
