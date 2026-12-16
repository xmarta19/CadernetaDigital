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

    @Query("SELECT * FROM aulas WHERE alunoId = :alunoId ORDER BY data")
    abstract suspend fun doAluno(alunoId: String): List<AulaEntity>

    @Query("SELECT * FROM aulas WHERE estado = 'PENDENTE' ORDER BY criadoEm")
    abstract suspend fun pendentes(): List<AulaEntity>

    @Query("SELECT COUNT(*) FROM aulas WHERE estado = 'PENDENTE'")
    abstract fun contarPendentes(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardar(aula: AulaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun guardarVarias(aulas: List<AulaEntity>)

    @Query("UPDATE aulas SET estado = 'SINCRONIZADA' WHERE id = :id")
    abstract suspend fun marcarSincronizada(id: String)

    @Query("DELETE FROM aulas WHERE instrutorId = :instrutorId AND estado = 'SINCRONIZADA' AND id NOT IN (:manter)")
    protected abstract suspend fun apagarSincronizadasExceto(instrutorId: String, manter: List<String>)

    /**
     * Põe no telemóvel as aulas que estão no Firestore. As pendentes que ainda não chegaram
     * ao servidor ficam como estão. Se uma pendente já aparece no servidor, passa a sincronizada.
     */
    @Transaction
    open suspend fun espelhar(instrutorId: String, doServidor: List<AulaEntity>) {
        apagarSincronizadasExceto(instrutorId, doServidor.map { it.id })
        guardarVarias(doServidor)
    }

    @Query("DELETE FROM aulas")
    abstract suspend fun apagarTudo()
}

@Dao
abstract class PresencasDao {

    @Query("SELECT * FROM presencas")
    abstract fun observar(): Flow<List<PresencasEntity>>

    @Query("SELECT * FROM presencas")
    abstract suspend fun porEnviar(): List<PresencasEntity>

    @Query("SELECT COUNT(*) FROM presencas")
    abstract fun contar(): Flow<Int>

    @Query("SELECT * FROM presencas WHERE teoricaId = :teoricaId")
    protected abstract suspend fun ler(teoricaId: String): PresencasEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun guardar(presencas: PresencasEntity)

    @Transaction
    open suspend fun juntar(teoricaId: String, mudancas: MudancasTeorica, agora: Long) {
        guardar(PresencasEntity.deModelo(teoricaId, mudancas.depoisDe(ler(teoricaId)?.paraModelo()), agora))
    }

    /** Só sai se não houver mudanças mais novas, feitas durante o envio. */
    @Query("DELETE FROM presencas WHERE teoricaId = :teoricaId AND guardadoEm = :guardadoEm")
    abstract suspend fun apagarEnviada(teoricaId: String, guardadoEm: Long)

    @Query("DELETE FROM presencas")
    abstract suspend fun apagarTudo()
}
