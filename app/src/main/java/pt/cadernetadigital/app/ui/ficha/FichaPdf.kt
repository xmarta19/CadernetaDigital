package pt.cadernetadigital.app.ui.ficha

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import pt.cadernetadigital.app.R
import java.io.File

/**
 * Desenha a ficha num PDF A4, com a letra da app, e passa para a página seguinte quando acaba o espaço.
 * Usa o PdfDocument do Android: não precisa de bibliotecas.
 */
object FichaPdf {

    private const val LARGURA = 595 // A4 em pontos
    private const val ALTURA = 842
    private const val MARGEM = 48f
    private const val PASTA = "fichas"

    /** Gera o PDF na cache da app e devolve o ficheiro. Substitui a ficha anterior. */
    fun gerar(context: Context, blocos: List<Bloco>, nomeFicheiro: String): File {
        val base = ResourcesCompat.getFont(context, R.font.atkinson) ?: Typeface.DEFAULT
        val negrito = Typeface.create(base, Typeface.BOLD)
        val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = base; textSize = 10.5f; color = COR_TEXTO }
        val cinza = Paint(texto).apply { color = COR_SECUNDARIA }
        val seccao = Paint(texto).apply { typeface = negrito; textSize = 13f; color = COR_VERDE }
        val titulo = Paint(texto).apply { typeface = negrito; textSize = 22f }
        val etiqueta = Paint(texto).apply { color = COR_SECUNDARIA }
        val linhaVerde = Paint().apply { color = COR_VERDE; strokeWidth = 1f }

        val pdf = PdfDocument()
        var numero = 0
        lateinit var pagina: PdfDocument.Page
        lateinit var tela: Canvas
        var y = 0f
        val larguraUtil = LARGURA - 2 * MARGEM

        fun novaPagina() {
            if (numero > 0) {
                rodape(tela, numero, cinza)
                pdf.finishPage(pagina)
            }
            numero++
            pagina = pdf.startPage(PdfDocument.PageInfo.Builder(LARGURA, ALTURA, numero).create())
            tela = pagina.canvas
            y = MARGEM
        }

        fun garantir(altura: Float) {
            if (y + altura > ALTURA - MARGEM - 20) novaPagina()
        }

        fun escrever(txt: String, paint: Paint, recuo: Float = 0f) {
            val altura = paint.textSize * 1.45f
            partirEmLinhas(txt, paint, larguraUtil - recuo).forEach { linha ->
                garantir(altura)
                y += altura
                tela.drawText(linha, MARGEM + recuo, y - paint.textSize * 0.35f, paint)
            }
        }

        novaPagina()
        for (b in blocos) when (b) {
            is Bloco.Titulo -> escrever(b.texto, titulo)
            is Bloco.Seccao -> {
                garantir(40f)
                y += 6f
                escrever(b.texto, seccao)
                tela.drawLine(MARGEM, y + 2f, LARGURA - MARGEM, y + 2f, linhaVerde)
                y += 6f
            }
            is Bloco.Campo -> {
                // Etiqueta à esquerda e valor à direita; se não couberem, o valor vai para a linha de baixo.
                val altura = texto.textSize * 1.45f
                val larguraEtiqueta = etiqueta.measureText(b.etiqueta)
                val larguraValor = texto.measureText(b.valor)
                if (larguraEtiqueta + larguraValor + 16f <= larguraUtil) {
                    garantir(altura)
                    y += altura
                    val base1 = y - texto.textSize * 0.35f
                    tela.drawText(b.etiqueta, MARGEM, base1, etiqueta)
                    tela.drawText(b.valor, LARGURA - MARGEM - larguraValor, base1, texto)
                } else {
                    escrever(b.etiqueta, etiqueta)
                    escrever(b.valor, texto, recuo = 12f)
                }
            }
            is Bloco.Texto -> escrever(b.texto, if (b.secundario) cinza else texto)
            Bloco.Espaco -> y += 10f
        }
        rodape(tela, numero, cinza)
        pdf.finishPage(pagina)

        val pasta = File(context.cacheDir, PASTA).apply { mkdirs() }
        val ficheiro = File(pasta, nomeFicheiro)
        ficheiro.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return ficheiro
    }

    /** Abre o menu do sistema para guardar a ficha (Ficheiros, Drive) ou enviá-la. */
    fun partilhar(context: Context, ficheiro: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.ficheiros", ficheiro)
        val intent = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Guardar ou partilhar a ficha"))
    }

    /** Apaga as fichas geradas (ao terminar a sessão, para não ficarem no telemóvel). */
    fun apagarTodas(context: Context) {
        File(context.cacheDir, PASTA).deleteRecursively()
    }

    private fun rodape(tela: Canvas, numero: Int, paint: Paint) {
        val texto = "Caderneta Digital - página $numero"
        tela.drawText(texto, LARGURA - MARGEM - paint.measureText(texto), ALTURA - MARGEM / 2, paint)
    }

    /** Parte um texto em linhas que cabem na largura dada, sem cortar palavras. */
    private fun partirEmLinhas(texto: String, paint: Paint, largura: Float): List<String> {
        val linhas = mutableListOf<String>()
        texto.split("\n").forEach { paragrafo ->
            var atual = ""
            paragrafo.split(" ").forEach { palavra ->
                val tentativa = if (atual.isEmpty()) palavra else "$atual $palavra"
                if (paint.measureText(tentativa) <= largura || atual.isEmpty()) {
                    atual = tentativa
                } else {
                    linhas += atual
                    atual = palavra
                }
            }
            linhas += atual
        }
        return linhas
    }

    private val COR_TEXTO = Color.rgb(0x1E, 0x23, 0x28)
    private val COR_SECUNDARIA = Color.rgb(0x5B, 0x63, 0x5D)
    private val COR_VERDE = Color.rgb(0x4F, 0x7D, 0x64)
}
