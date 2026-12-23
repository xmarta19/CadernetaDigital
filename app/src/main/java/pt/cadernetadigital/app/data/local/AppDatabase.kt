package pt.cadernetadigital.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Base de dados local (Room). Guarda os registos por enviar e a cópia do instrutor para abrir sem rede. */
@Database(
    entities = [AlunoEntity::class, AulaEntity::class, MarcacaoEntity::class, PresencasEntity::class],
    version = 7,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun aulaDao(): AulaDao
    abstract fun marcacaoDao(): MarcacaoDao
    abstract fun presencasDao(): PresencasDao

    companion object {
        /** Versão 2: tabela das marcações. Sem apagar as aulas pendentes que já existam. */
        private val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marcacoes` (`id` TEXT NOT NULL, `alunoId` TEXT NOT NULL, " +
                        "`instrutorId` TEXT NOT NULL, `inicio` INTEGER NOT NULL, `estado` TEXT NOT NULL, " +
                        "`lessonId` TEXT, PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_marcacoes_instrutorId` ON `marcacoes` (`instrutorId`)")
            }
        }

        /** Versão 3: cada aula pode contar como várias aulas seguidas. As aulas que já existem contam 1. */
        private val MIGRACAO_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `aulas` ADD COLUMN `numeroAulas` INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** Versão 4: blocos de exame prático na agenda. */
        private val MIGRACAO_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `marcacoes` ADD COLUMN `exameId` TEXT")
            }
        }

        /** Versão 5: prazo das propostas a que o aluno ainda não respondeu. */
        private val MIGRACAO_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `marcacoes` ADD COLUMN `expiraEm` INTEGER")
            }
        }

        /** Versão 6: presenças das teóricas marcadas sem rede. */
        private val MIGRACAO_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `presencas` (`teoricaId` TEXT NOT NULL, `adicionar` TEXT NOT NULL, " +
                        "`remover` TEXT NOT NULL, `sumario` TEXT, `guardadoEm` INTEGER NOT NULL, PRIMARY KEY(`teoricaId`))",
                )
            }
        }

        /** Versão 7: de quem são as presenças por enviar (o ID da teórica é instrutorId_inicio) e se foram aceites. */
        private val MIGRACAO_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `presencas` ADD COLUMN `instrutorId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `presencas` ADD COLUMN `estado` TEXT NOT NULL DEFAULT 'PENDENTE'")
                db.execSQL(
                    "UPDATE `presencas` SET `instrutorId` = " +
                        "substr(`teoricaId`, 1, length(rtrim(`teoricaId`, '0123456789')) - 1)",
                )
            }
        }

        fun criar(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "caderneta.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3, MIGRACAO_3_4, MIGRACAO_4_5, MIGRACAO_5_6, MIGRACAO_6_7)
                .build()
    }
}
