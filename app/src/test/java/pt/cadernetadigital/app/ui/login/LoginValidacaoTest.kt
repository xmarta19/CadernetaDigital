package pt.cadernetadigital.app.ui.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoginValidacaoTest {

    @Test
    fun camposVazios() {
        assertEquals("Preenche o email e a password.", validarLogin("", ""))
        assertEquals("Preenche o email.", validarLogin("   ", "abc123"))
        assertEquals("Preenche a password.", validarLogin("rui@caderneta.test", ""))
    }

    @Test
    fun emailInvalido() {
        assertEquals("O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com.", validarLogin("rui", "abc123"))
        assertEquals("O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com.", validarLogin("rui@", "abc123"))
        assertEquals("O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com.", validarLogin("rui@caderneta", "abc123"))
    }

    @Test
    fun camposCertos_semErro() {
        assertNull(validarLogin("rui@caderneta.test", "abc123"))
        assertNull(validarLogin("  rui@caderneta.test  ", "abc123"))
    }
}
