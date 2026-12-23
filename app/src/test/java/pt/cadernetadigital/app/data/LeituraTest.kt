package pt.cadernetadigital.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeituraTest {

    @Test
    fun umNumeroCertoFicaIgual() {
        assertEquals(60, paraInteiro(60L))
        assertEquals(3, paraInteiro(3.0))
    }

    @Test
    fun umCampoComOTipoErradoContaComoVazio() {
        for (errado in listOf(null, "60", true, listOf(60L))) assertNull(paraInteiro(errado))
    }

    @Test
    fun umNumeroImpossivelNaoDaAVolta() {
        assertEquals(Int.MAX_VALUE, paraInteiro(Long.MAX_VALUE))
        assertEquals(Int.MIN_VALUE, paraInteiro(Long.MIN_VALUE))
        assertEquals(0, paraInteiro(Double.NaN))
    }
}
