package pt.cadernetadigital.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Base de dados local (Room). Guarda as aulas pendentes do modo B e uma cópia para abrir sem rede. */
@Database(
    entities = [AlunoEntity::class, AulaEntity::class, MarcacaoEntity::class],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun aulaDao(): AulaDao
    abstract fun marcacaoDao(): MarcacaoDao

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

        fun criar(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "caderneta.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3, MIGRACAO_3_4, MIGRACAO_4_5)
                .build()
    }
}
