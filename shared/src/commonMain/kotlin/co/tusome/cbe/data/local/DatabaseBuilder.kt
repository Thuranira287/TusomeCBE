package co.tusome.cbe.data.local

import androidx.room.RoomDatabase

/** Each platform supplies the real Room builder — file path differs per OS. */
expect fun getDatabaseBuilder(): RoomDatabase.Builder<TusomeDatabase>

fun buildDatabase(): TusomeDatabase =
    getDatabaseBuilder()
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
        // No fallbackToDestructiveMigration() — a destructive fallback would silently wipe real learner progress.
        .build()
