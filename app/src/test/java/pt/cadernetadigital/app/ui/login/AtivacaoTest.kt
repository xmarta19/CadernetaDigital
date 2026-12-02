package pt.cadernetadigital.app.ui.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import pt.cadernetadigital.app.model.normalizarCodigo
import pt.cadernetadigital.app.model.validarCodigo

class AtivacaoTest {

    @Test
    fun codigoAceitaHifenEspacosEMinusculas() {
        assertEquals("ABCD2345", normalizarCodigo("abcd-2345"))
        assertEquals("ABCD2345", normalizarCodigo(" ABCD 2345 "))
        assertNull(validarCodigo("abcd-2345"))
    }

    @Test
    fun codigoComTamanhoOuLetrasErradas() {
        assertEquals("Escreve o código que a escola te deu.", validarCodigo(" - "))
        assertNotNull(validarCodigo("ABC-234"))
        // 0, O, 1 e I não existem nos códigos, para não se confundirem.
        assertNotNull(validarCodigo("ABCD-2340"))
        assertNotNull(validarCodigo("ABCI-2345"))
    }

    @Test
    fun ativacaoPedeEmailCodigoEPassword() {
        assertEquals("Preenche o email.", validarAtivacao("", "ABCD-2345", "segredo123"))
        assertEquals("Escreve o código que a escola te deu.", validarAtivacao("ana@escola.pt", "", "segredo123"))
        assertEquals(
            "Escolhe uma password com pelo menos 8 caracteres.",
            validarAtivacao("ana@escola.pt", "ABCD-2345", "curta"),
        )
        assertNull(validarAtivacao("ana@escola.pt", "ABCD-2345", "segredo123"))
    }

    @Test
    fun recuperarPasswordPedeEmailValido() {
        assertNotNull(validarEmail(""))
        assertNotNull(validarEmail("ana"))
        assertNull(validarEmail("ana@escola.pt"))
    }
}
