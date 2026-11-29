package pt.cadernetadigital.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Base de dados local (Room). Guarda as aulas pendentes do modo B e uma cópia para abrir sem rede. */
@Database(entities = [AlunoEntity::class, AulaEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun aulaDao(): AulaDao

    companion object {
        fun criar(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "caderneta.db").build()
    }
}
