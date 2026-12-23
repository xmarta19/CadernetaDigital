package pt.cadernetadigital.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import pt.cadernetadigital.app.model.MudancasTeorica

@Dao
abstract class AlunoDao {

    @Query("SELECT * FROM alunos WHERE instrutorId = :instrutorId ORDER BY nome COLLATE NOCASE")
    abstract fun observarDoInstrutor(instrutorId: String): Flow<List<AlunoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun inserir(alunos: List<AlunoEntity>)

    @Query("DELETE FROM alunos WHERE instrutorId = :instrutorId")
    protected abstract suspend fun apagarDoInstrutor(instrutorId: String)

    /** Põe no telemóvel a lista que veio do Firestore. */
    @Transaction
    open suspend fun substituirDoInstrutor(instrutorId: String, alunos: List<AlunoEntity>) {
        apagarDoInstrutor(instrutorId)
        inserir(alunos)
    }

    @Query("DELETE FROM alunos")
    abstract suspend fun apagarTudo()
}

@Dao
abstract class MarcacaoDao {

    @Query("SELECT * FROM marcacoes WHERE instrutorId = :instrutorId ORDER BY inicio")
    abstract fun observarDoInstrutor(instrutorId: String): Flow<List<MarcacaoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun inserir(marcacoes: List<MarcacaoEntity>)

    @Query("DELETE FROM marcacoes WHERE instrutorId = :instrutorId")
    protected abstract suspend fun apagarDoInstrutor(instrutorId: String)

    /** Põe no telemóvel as marcações que vieram do Firestore. */
    @Transaction
    open suspend fun substituirDoInstrutor(instrutorId: String, marcacoes: List<MarcacaoEntity>) {
        apagarDoInstrutor(instrutorId)
        inserir(marcacoes)
    }

    @Query("DELETE FROM marcacoes")
    abstract suspend fun apagarTudo()
}

@Dao
abstract class AulaDao {

    @Query("SELECT * FROM aulas WHERE instrutorId = :instrutorId ORDER BY data")
    abstract fun observarDoInstrutor(instrutorId: String): Flow<List<AulaEntity>>

    @Query("SELECT * FROM aulas WHERE instrutorId = :instrutorId AND estado = 'PENDENTE' ORDER BY criadoEm")
    abstract suspend fun pendentes(instrutorId: String): List<AulaEntity>

    @Query("SELECT COUNT(*) FROM aulas WHERE instrutorId = :instrutorId AND estado = 'PENDENTE'")
    abstract fun contarPendentes(instrutorId: String): Flow<Int>

    /** Marcações com uma aula registada que ainda só está no telemóvel (por enviar ou recusada). */
    @Query("SELECT marcacaoId FROM aulas WHERE instrutorId = :instrutorId AND estado != 'SINCRONIZADA' AND marcacaoId IS NOT NULL")
    abstract suspend fun marcacoesPorEnviar(instrutorId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardar(aula: AulaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun guardarVarias(aulas: List<AulaEntity>)

    @Query("UPDATE aulas SET estado = 'SINCRONIZADA' WHERE id = :id")
    abstract suspend fun marcarSincronizada(id: String)

    @Query("UPDATE aulas SET estado = 'RECUSADA' WHERE id = :id AND estado = 'PENDENTE'")
    abstract suspend fun marcarRecusada(id: String)

    @Query("UPDATE aulas SET estado = 'PENDENTE' WHERE id = :id AND estado = 'RECUSADA'")
    abstract suspend fun repetir(id: String)

    /** A aula deixa a marcação de onde veio, que ainda está para acontecer. */
    @Query("UPDATE aulas SET estado = 'PENDENTE', data = :agora, criadoEm = :agora, marcacaoId = NULL WHERE id = :id AND estado = 'RECUSADA'")
    abstract suspend fun repetirComData(id: String, agora: Long)

    @Query("DELETE FROM aulas WHERE id = :id AND estado = 'RECUSADA'")
    abstract suspend fun apagarRecusada(id: String)

    @Query("DELETE FROM aulas WHERE instrutorId = :instrutorId AND estado = 'SINCRONIZADA'")
    protected abstract suspend fun apagarSincronizadas(instrutorId: String)

    /**
     * Põe no telemóvel as aulas que estão no Firestore. As pendentes que ainda não chegaram
     * ao servidor ficam como estão. Se uma pendente já aparece no servidor, passa a sincronizada.
     */
    @Transaction
    open suspend fun espelhar(instrutorId: String, doServidor: List<AulaEntity>) {
        apagarSincronizadas(instrutorId)
        guardarVarias(doServidor)
    }

    /** Ao limpar o telemóvel: o que ainda não chegou ao servidor fica, ligado ao instrutor que o registou. */
    @Query("DELETE FROM aulas WHERE estado = 'SINCRONIZADA'")
    abstract suspend fun apagarEnviadas()
}

@Dao
abstract class PresencasDao {

    @Query("SELECT * FROM presencas WHERE instrutorId = :instrutorId")
    abstract fun observarDoInstrutor(instrutorId: String): Flow<List<PresencasEntity>>

    @Query("SELECT * FROM presencas WHERE instrutorId = :instrutorId AND estado = 'PENDENTE'")
    abstract suspend fun pendentes(instrutorId: String): List<PresencasEntity>

    @Query("SELECT COUNT(*) FROM presencas WHERE instrutorId = :instrutorId AND estado = 'PENDENTE'")
    abstract fun contarPendentes(instrutorId: String): Flow<Int>

    @Query("SELECT * FROM presencas WHERE teoricaId = :teoricaId")
    protected abstract suspend fun ler(teoricaId: String): PresencasEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun guardar(presencas: PresencasEntity)

    @Transaction
    open suspend fun juntar(teoricaId: String, instrutorId: String, mudancas: MudancasTeorica, agora: Long) {
        guardar(PresencasEntity.deModelo(teoricaId, instrutorId, mudancas.depoisDe(ler(teoricaId)?.paraModelo()), agora))
    }

    /** Só sai se não houver mudanças mais novas, feitas durante o envio. */
    @Query("DELETE FROM presencas WHERE teoricaId = :teoricaId AND guardadoEm = :guardadoEm")
    abstract suspend fun apagarEnviada(teoricaId: String, guardadoEm: Long)

    /** Como em [apagarEnviada], as mudanças feitas durante o envio continuam por enviar. */
    @Query("UPDATE presencas SET estado = 'RECUSADA' WHERE teoricaId = :teoricaId AND guardadoEm = :guardadoEm")
    abstract suspend fun marcarRecusada(teoricaId: String, guardadoEm: Long)

    @Query("UPDATE presencas SET estado = 'PENDENTE' WHERE teoricaId = :teoricaId AND estado = 'RECUSADA'")
    abstract suspend fun repetir(teoricaId: String)

    @Query("DELETE FROM presencas WHERE teoricaId = :teoricaId AND estado = 'RECUSADA'")
    abstract suspend fun apagarRecusada(teoricaId: String)
}
