package co.tusome.cbe.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

actual fun getDatabaseBuilder(): RoomDatabase.Builder<TusomeDatabase> {
    val dbFile = File(System.getProperty("user.home"), ".tusome-cbe/tusome.db")
    dbFile.parentFile.mkdirs()
    return Room.databaseBuilder<TusomeDatabase>(name = dbFile.absolutePath)
}

// actual object TusomeDatabaseConstructor : RoomDatabaseConstructor<TusomeDatabase> {
//     override fun initialize(): TusomeDatabase = error("Not used")
// }
