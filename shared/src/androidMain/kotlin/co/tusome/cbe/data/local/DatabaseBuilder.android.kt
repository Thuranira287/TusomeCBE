package co.tusome.cbe.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import co.tusome.cbe.platform.AppContextHolder

actual fun getDatabaseBuilder(): RoomDatabase.Builder<TusomeDatabase> {
    val context = requireNotNull(AppContextHolder.applicationContext) {
        "AppContextHolder.applicationContext not set — call it from TusomeApplication.onCreate before any DB access"
    }
    val dbFile = context.getDatabasePath("tusome.db")
    return Room.databaseBuilder(context, TusomeDatabase::class.java, dbFile.absolutePath)
}

// actual object TusomeDatabaseConstructor : RoomDatabaseConstructor<TusomeDatabase> {
//     override fun initialize(): TusomeDatabase = error("Not used")
// }
