package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "launcher_profile")
data class LauncherProfileEntity(
    @PrimaryKey val id: String = "local_profile",
    val dockPosition: String = "RIGHT",
    val condensedThumbDock: Boolean = true,
    val themeMode: String = "SAGE_DARK",
    val batteryEcoMode: Boolean = false,
    val dockPackagesCsv: String = "shortcut.phone,shortcut.browser,shortcut.messages,shortcut.clock,shortcut.settings",
    val dailyGoal: Long = 20L,
    val reviewedToday: Long = 0L,
    val streakDays: Long = 1L,
    val lastReviewDate: String = ""
) {
    fun toDomain(): LauncherProfile = LauncherProfile(
        id = id,
        dockPosition = dockPosition,
        condensedThumbDock = condensedThumbDock,
        themeMode = themeMode,
        batteryEcoMode = batteryEcoMode,
        dockPackages = dockPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        dailyGoal = dailyGoal,
        reviewedToday = reviewedToday,
        streakDays = streakDays,
        lastReviewDate = lastReviewDate
    )
}

@Entity(tableName = "anki_flashcards")
data class AnkiFlashcardEntity(
    @PrimaryKey val id: String,
    val deckName: String,
    val front: String,
    val back: String,
    val hint: String,
    val tagsCsv: String,
    val intervalDays: Long,
    val easeFactorPermille: Long,
    val repetitions: Long,
    val lapses: Long,
    val dueEpochMillis: Long,
    val cardState: String,
    val lastRating: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): AnkiFlashcard = AnkiFlashcard(
        id = id,
        deckName = deckName,
        front = front,
        back = back,
        hint = hint,
        tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        intervalDays = intervalDays,
        easeFactorPermille = easeFactorPermille,
        repetitions = repetitions,
        lapses = lapses,
        dueEpochMillis = dueEpochMillis,
        cardState = cardState,
        lastRating = lastRating,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Dao
interface NeuAnkiDao {
    @Query("SELECT * FROM launcher_profile WHERE id = 'local_profile' LIMIT 1")
    fun observeProfile(): Flow<LauncherProfileEntity?>

    @Query("SELECT * FROM launcher_profile WHERE id = 'local_profile' LIMIT 1")
    suspend fun getProfileOnce(): LauncherProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LauncherProfileEntity)

    @Query("SELECT * FROM anki_flashcards ORDER BY dueEpochMillis ASC")
    fun observeFlashcards(): Flow<List<AnkiFlashcardEntity>>

    @Query("SELECT COUNT(*) FROM anki_flashcards")
    suspend fun getFlashcardCount(): Int

    @Query("SELECT * FROM anki_flashcards WHERE id = :cardId LIMIT 1")
    suspend fun getFlashcardById(cardId: String): AnkiFlashcardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: AnkiFlashcardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcards(cards: List<AnkiFlashcardEntity>)

    @Update
    suspend fun updateFlashcard(card: AnkiFlashcardEntity)

    @Query("DELETE FROM anki_flashcards WHERE id = :cardId")
    suspend fun deleteFlashcardById(cardId: String)
}

@Database(
    entities = [LauncherProfileEntity::class, AnkiFlashcardEntity::class],
    version = 3,
    exportSchema = false
)
abstract class NeuAnkiDatabase : RoomDatabase() {
    abstract fun dao(): NeuAnkiDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE launcher_profile ADD COLUMN condensedThumbDock INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE launcher_profile SET dockPosition = 'RIGHT'"
                )
            }
        }

        @Volatile
        private var INSTANCE: NeuAnkiDatabase? = null

        fun getInstance(context: Context): NeuAnkiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NeuAnkiDatabase::class.java,
                    "neu_anki_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
