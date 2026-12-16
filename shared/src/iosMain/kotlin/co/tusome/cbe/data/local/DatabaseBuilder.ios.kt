package co.tusome.cbe.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
actual fun getDatabaseBuilder(): RoomDatabase.Builder<TusomeDatabase> {
    val documentsDir = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory, inDomain = NSUserDomainMask,
        appropriateForURL = null, create = false, error = null
    )
    val dbFilePath = requireNotNull(documentsDir).path + "/tusome.db"
    return Room.databaseBuilder<TusomeDatabase>(name = dbFilePath)
}

actual object TusomeDatabaseConstructor : androidx.room.RoomDatabaseConstructor<TusomeDatabase> {
    override fun initialize(): TusomeDatabase = error("iOS uses Room.databaseBuilder directly, not this constructor path")
}
