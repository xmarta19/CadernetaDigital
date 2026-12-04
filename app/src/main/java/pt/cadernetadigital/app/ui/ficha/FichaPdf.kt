package pt.cadernetadigital.app.ui.ficha

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
        val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = base; textSize = 10.5f; color = COR_TEXTO; fontFeatureSettings = "tnum"
        }
        val cinza = Paint(texto).apply { color = COR_SECUNDARIA }
        val laranja = Paint(texto).apply { typeface = negrito; color = COR_LARANJA }
        val seccao = Paint(texto).apply { typeface = negrito; textSize = 12f; color = COR_VERDE }
        val tipo = Paint(seccao).apply { textSize = 11f }
        val nome = Paint(texto).apply { typeface = negrito; textSize = 22f }
        val forte = Paint(texto).apply { typeface = negrito; textSize = 12.5f }
        val numero = Paint(texto).apply { typeface = negrito; textSize = 18f }
        val pequeno = Paint(cinza).apply { textSize = 9f }
        val linhaVerde = Paint().apply { color = COR_VERDE; strokeWidth = 0.8f }
        val fundoVerde = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_VERDE_CLARO }
        val barra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_VERDE }
        val linhaBase = Paint().apply { color = COR_VERDE_CLARO; strokeWidth = 1f }

        val pdf = PdfDocument()
        var numeroPagina = 0
        lateinit var pagina: PdfDocument.Page
        lateinit var tela: Canvas
        var y = 0f
        val larguraUtil = LARGURA - 2 * MARGEM
        val direita = LARGURA - MARGEM

        fun novaPagina() {
            if (numeroPagina > 0) {
                rodape(tela, numeroPagina, cinza)
                pdf.finishPage(pagina)
            }
            numeroPagina++
            pagina = pdf.startPage(PdfDocument.PageInfo.Builder(LARGURA, ALTURA, numeroPagina).create())
            tela = pagina.canvas
            y = MARGEM
        }

        fun garantir(altura: Float) {
            if (y + altura > ALTURA - MARGEM - 20) novaPagina()
        }

        fun altura(paint: Paint) = paint.textSize * 1.5f

        /** Escreve [txt] em linhas que cabem na largura, a partir de [x]. */
        fun escrever(txt: String, paint: Paint, x: Float = MARGEM, largura: Float = larguraUtil) {
            partirEmLinhas(txt, paint, largura).forEach { linha ->
                garantir(altura(paint))
                y += altura(paint)
                tela.drawText(linha, x, y - paint.textSize * 0.4f, paint)
            }
        }

        val colunaMes = 64f
        val colunaTotal = 64f

        fun desenhar(b: Bloco) {
            when (b) {
                is Bloco.Cabecalho -> {
                    y += altura(tipo)
                    tela.drawText(b.tipo, MARGEM, y - tipo.textSize * 0.4f, tipo)
                    tela.drawText(b.data, direita - cinza.measureText(b.data), y - tipo.textSize * 0.4f, cinza)
                    escrever(b.nome, nome)
                    if (b.contexto.isNotBlank()) escrever(b.contexto, cinza)
                    y += 12f
                }
                is Bloco.Destaque -> {
                    val dentro = larguraUtil - 24f
                    val linhasTitulo = partirEmLinhas(b.titulo, forte, dentro)
                    val linhasTexto = partirEmLinhas(b.texto, cinza, dentro)
                    val alto = 20f + linhasTitulo.size * altura(forte) + linhasTexto.size * altura(cinza)
                    garantir(alto)
                    tela.drawRoundRect(RectF(MARGEM, y, direita, y + alto), 8f, 8f, fundoVerde)
                    y += 10f
                    linhasTitulo.forEach { y += altura(forte); tela.drawText(it, MARGEM + 12f, y - forte.textSize * 0.4f, forte) }
                    linhasTexto.forEach { y += altura(cinza); tela.drawText(it, MARGEM + 12f, y - cinza.textSize * 0.4f, cinza) }
                    y += 18f
                }
                is Bloco.Numeros -> {
                    val espaco = 8f
                    val largura = (larguraUtil - espaco * (b.itens.size - 1)) / b.itens.size
                    val alto = 16f + altura(numero) + altura(cinza)
                    garantir(alto)
                    b.itens.forEachIndexed { i, (valor, etiqueta) ->
                        val x = MARGEM + i * (largura + espaco)
                        tela.drawRoundRect(RectF(x, y, x + largura, y + alto), 8f, 8f, fundoVerde)
                        tela.drawText(valor, x + 10f, y + 8f + altura(numero) - numero.textSize * 0.4f, numero)
                        tela.drawText(etiqueta, x + 10f, y + 8f + altura(numero) + altura(cinza) - cinza.textSize * 0.4f, cinza)
                    }
                    y += alto
                }
                is Bloco.Seccao -> {
                    garantir(50f)
                    y += 16f
                    escrever(b.texto, seccao)
                    tela.drawLine(MARGEM, y + 1f, direita, y + 1f, linhaVerde)
                    y += 5f
                }
                is Bloco.Campo -> {
                    // Etiqueta à esquerda e valor à direita; se não couberem, o valor vai para a linha de baixo.
                    val larguraValor = texto.measureText(b.valor) + laranja.measureText(b.fim)
                    if (texto.measureText(b.etiqueta) + larguraValor + 16f <= larguraUtil) {
                        garantir(altura(texto))
                        y += altura(texto)
                        val linha = y - texto.textSize * 0.4f
                        tela.drawText(b.etiqueta, MARGEM, linha, texto)
                        tela.drawText(b.fim, direita - laranja.measureText(b.fim), linha, laranja)
                        tela.drawText(b.valor, direita - larguraValor, linha, cinza)
                    } else {
                        escrever(b.etiqueta, texto)
                        escrever(b.valor + b.fim, cinza, x = MARGEM + 12f, largura = larguraUtil - 12f)
                    }
                }
                is Bloco.Texto -> escrever(b.texto, if (b.secundario) cinza else texto)
                is Bloco.Barras -> {
                    val alturaMax = 48f
                    val alto = alturaMax + altura(pequeno) * 2 + 4f
                    garantir(alto)
                    val maior = b.itens.maxOf { it.second }.coerceAtLeast(1)
                    // Uma coluna por mês em toda a largura, com barras finas.
                    val coluna = larguraUtil / b.itens.size
                    val largura = 14f
                    val fundo = y + altura(pequeno) + alturaMax
                    b.itens.forEachIndexed { i, (mes, valor) ->
                        val centro = MARGEM + i * coluna + coluna / 2
                        if (valor > 0) {
                            val h = (alturaMax * valor / maior).coerceAtLeast(2f)
                            tela.drawRoundRect(RectF(centro - largura / 2, fundo - h, centro + largura / 2, fundo), 2f, 2f, barra)
                            val v = "$valor"
                            tela.drawText(v, centro - pequeno.measureText(v) / 2, fundo - h - 3f, pequeno)
                        }
                        tela.drawLine(MARGEM + i * coluna + 2f, fundo, MARGEM + (i + 1) * coluna - 2f, fundo, linhaBase)
                        tela.drawText(mes, centro - pequeno.measureText(mes) / 2, fundo + altura(pequeno), pequeno)
                    }
                    y += alto
                }
                is Bloco.Mes -> {
                    val linhas = partirEmLinhas(b.dias, texto, larguraUtil - colunaMes - colunaTotal)
                    garantir(linhas.size * altura(texto))
                    linhas.forEachIndexed { i, linha ->
                        y += altura(texto)
                        val base1 = y - texto.textSize * 0.4f
                        if (i == 0) {
                            tela.drawText(b.mes, MARGEM, base1, cinza)
                            tela.drawText(b.total, direita - cinza.measureText(b.total), base1, cinza)
                        }
                        tela.drawText(linha, MARGEM + colunaMes, base1, texto)
                    }
                }
            }
        }

        novaPagina()
        blocos.forEach { desenhar(it) }
        rodape(tela, numeroPagina, cinza)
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
        val texto = if (numero == 1) "Caderneta Digital" else "Caderneta Digital - página $numero"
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
    private val COR_VERDE_CLARO = Color.rgb(0xE3, 0xEB, 0xE4)
    private val COR_LARANJA = Color.rgb(0xB4, 0x57, 0x2A)
}
