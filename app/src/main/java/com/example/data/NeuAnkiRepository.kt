package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class NeuAnkiRepository(private val dao: NeuAnkiDao) {

    constructor(context: Context) : this(
        NeuAnkiDatabase.getInstance(context).dao()
    )

    fun observeProfile(): Flow<LauncherProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    fun observeFlashcards(): Flow<List<AnkiFlashcard>> =
        dao.observeFlashcards().map { list -> list.map { it.toDomain() } }

    suspend fun getAllFlashcardsOnce(): List<AnkiFlashcard> =
        dao.getAllFlashcardsOnce().map { it.toDomain() }

    suspend fun getProfileOnce(): LauncherProfile? =
        dao.getProfileOnce()?.toDomain()

    suspend fun upsertImportedFlashcards(cards: List<AnkiFlashcard>): Result<Unit> {
        return try {
            if (cards.isNotEmpty()) {
                dao.upsertFlashcards(cards.map { AnkiFlashcardEntity.fromDomain(it) })
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun ensureProfileInitialized(): Result<Unit> {
        return try {
            val existing = dao.getProfileOnce()
            if (existing == null) {
                val today = todayIsoString()
                dao.upsertProfile(
                    LauncherProfileEntity(
                        id = "local_profile",
                        dockPosition = "RIGHT",
                        themeMode = "MONOCHROME",
                        batteryEcoMode = false,
                        dockPackagesCsv = "shortcut.phone,shortcut.browser,shortcut.messages,shortcut.clock,shortcut.settings",
                        dailyGoal = 20L,
                        reviewedToday = 0L,
                        streakDays = 1L,
                        lastReviewDate = today,
                        adaptiveCardSizeMode = AdaptiveCardSizeMode.AUTO_FIT.name
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun seedStarterDecksIfEmpty(): Result<Unit> {
        return try {
            val count = dao.getFlashcardCount()
            if (count == 0) {
                seedStarterCardsInternal()
            } else {
                // Ensure the new Image Occlusion & Side-Specific visual starter cards exist on upgraded DBs
                val occlusionSeed = dao.getFlashcardById("starter_card_1")
                if (occlusionSeed != null && occlusionSeed.frontImagePath.isBlank()) {
                    seedStarterCardsInternal()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreStarterDecks(): Result<Unit> {
        return try {
            seedStarterCardsInternal()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun seedStarterCardsInternal() {
        val now = System.currentTimeMillis()
        val entities = StarterDecks.defaultCards.mapIndexed { index, seed ->
            AnkiFlashcardEntity(
                id = "starter_card_${index + 1}",
                deckName = seed.deckName.take(60),
                front = seed.front.take(500),
                back = seed.back.take(1500),
                hint = seed.hint.take(300),
                tagsCsv = seed.tags.take(5).joinToString(",") { it.take(40) },
                intervalDays = 0L,
                easeFactorPermille = 2500L,
                repetitions = 0L,
                lapses = 0L,
                dueEpochMillis = (now - (StarterDecks.defaultCards.size - index) * 1000L).coerceAtLeast(0L),
                cardState = "NEW",
                lastRating = "NONE",
                createdAtMillis = now,
                updatedAtMillis = now,
                frontImagePath = seed.frontImagePath,
                backImagePath = seed.backImagePath,
                imageSideMode = seed.imageSideMode,
                occlusionRectsJson = seed.occlusionRectsJson
            )
        }
        dao.upsertFlashcards(entities)
    }

    suspend fun updateLauncherSettings(
        dockPosition: String,
        condensedThumbDock: Boolean,
        themeMode: String,
        batteryEcoMode: Boolean,
        dockPackages: List<String>,
        dailyGoal: Long,
        adaptiveCardSizeMode: String? = null
    ): Result<Unit> {
        return try {
            val safeDock = if (dockPosition == "LEFT") "LEFT" else "RIGHT"
            val safeTheme = com.example.ui.theme.CustomThemeColors.parse(themeMode).serialize()
            val safePackages = dockPackages.filter { it.isNotBlank() && it.length <= 120 }.take(8)
            val safeGoal = dailyGoal.coerceIn(1L, 500L)

            val existing = dao.getProfileOnce() ?: LauncherProfileEntity(lastReviewDate = todayIsoString())
            val safeSizeMode = adaptiveCardSizeMode?.let { AdaptiveCardSizeMode.fromRaw(it).name }
                ?: existing.adaptiveCardSizeMode

            dao.upsertProfile(
                existing.copy(
                    dockPosition = safeDock,
                    condensedThumbDock = condensedThumbDock,
                    themeMode = safeTheme,
                    batteryEcoMode = batteryEcoMode,
                    dockPackagesCsv = safePackages.joinToString(","),
                    dailyGoal = safeGoal,
                    adaptiveCardSizeMode = safeSizeMode
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordFlashcardReview(
        card: AnkiFlashcard,
        rating: ReviewRating,
        currentProfile: LauncherProfile?
    ): Result<Unit> {
        return try {
            require(card.id.isNotBlank()) { "Card ID must not be blank" }
            val sm2 = Sm2Scheduler.schedule(card, rating)
            val now = System.currentTimeMillis()
            val existingCard = dao.getFlashcardById(card.id)
            val updatedEntity = AnkiFlashcardEntity(
                id = card.id,
                deckName = card.deckName,
                front = card.front,
                back = card.back,
                hint = card.hint,
                tagsCsv = card.tags.joinToString(","),
                intervalDays = sm2.intervalDays.coerceIn(0L, 36500L),
                easeFactorPermille = sm2.easeFactorPermille.coerceIn(1300L, 5000L),
                repetitions = sm2.repetitions.coerceIn(0L, 10000L),
                lapses = sm2.lapses.coerceIn(0L, 10000L),
                dueEpochMillis = sm2.dueEpochMillis.coerceIn(0L, 9999999999999L),
                cardState = sm2.cardState,
                lastRating = sm2.lastRating,
                createdAtMillis = existingCard?.createdAtMillis ?: card.createdAtMillis,
                updatedAtMillis = now,
                frontImagePath = existingCard?.frontImagePath ?: card.frontImagePath,
                backImagePath = existingCard?.backImagePath ?: card.backImagePath,
                imageSideMode = existingCard?.imageSideMode ?: card.imageSideMode,
                occlusionRectsJson = existingCard?.occlusionRectsJson ?: card.occlusionRectsJson
            )
            dao.upsertFlashcard(updatedEntity)

            val existingProfile = dao.getProfileOnce()
                ?: LauncherProfileEntity(lastReviewDate = todayIsoString())
            val today = todayIsoString()
            val baseProfile = currentProfile ?: existingProfile.toDomain()
            val isSameDay = baseProfile.lastReviewDate == today
            val newReviewedToday = if (isSameDay) {
                (baseProfile.reviewedToday + 1L).coerceIn(0L, 10000L)
            } else {
                1L
            }
            val newStreak = if (isSameDay) {
                baseProfile.streakDays.coerceIn(1L, 10000L)
            } else {
                (baseProfile.streakDays + 1L).coerceIn(1L, 10000L)
            }
            dao.upsertProfile(
                existingProfile.copy(
                    reviewedToday = newReviewedToday,
                    streakDays = newStreak,
                    lastReviewDate = today
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addFlashcard(
        deckName: String,
        front: String,
        back: String,
        hint: String,
        tags: List<String>,
        frontImagePath: String = "",
        backImagePath: String = "",
        imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
        occlusionRectsJson: String = ""
    ): Result<Unit> {
        return try {
            val cleanDeck = deckName.trim().ifBlank { "General" }.take(60)
            val cleanFront = front.trim().take(500)
            val cleanBack = back.trim().take(1500)
            val cleanHint = hint.trim().take(300)
            require(cleanFront.isNotEmpty()) { "Card front question is required" }
            require(cleanBack.isNotEmpty()) { "Card back answer is required" }
            val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(5)
            val now = System.currentTimeMillis()

            dao.upsertFlashcard(
                AnkiFlashcardEntity(
                    id = "card_${UUID.randomUUID()}",
                    deckName = cleanDeck,
                    front = cleanFront,
                    back = cleanBack,
                    hint = cleanHint,
                    tagsCsv = cleanTags.joinToString(","),
                    intervalDays = 0L,
                    easeFactorPermille = 2500L,
                    repetitions = 0L,
                    lapses = 0L,
                    dueEpochMillis = now,
                    cardState = "NEW",
                    lastRating = "NONE",
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    frontImagePath = frontImagePath.trim(),
                    backImagePath = backImagePath.trim(),
                    imageSideMode = CardImageSideMode.fromRaw(imageSideMode).name,
                    occlusionRectsJson = occlusionRectsJson.trim()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateFlashcardContent(
        cardId: String,
        deckName: String,
        front: String,
        back: String,
        hint: String,
        tags: List<String>,
        frontImagePath: String = "",
        backImagePath: String = "",
        imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
        occlusionRectsJson: String = ""
    ): Result<Unit> {
        return try {
            require(cardId.isNotBlank()) { "Card ID must not be blank" }
            val existing = dao.getFlashcardById(cardId)
                ?: error("Flashcard not found")
            val cleanDeck = deckName.trim().ifBlank { "General" }.take(60)
            val cleanFront = front.trim().take(500)
            val cleanBack = back.trim().take(1500)
            val cleanHint = hint.trim().take(300)
            require(cleanFront.isNotEmpty()) { "Card front question is required" }
            require(cleanBack.isNotEmpty()) { "Card back answer is required" }
            val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(5)

            dao.updateFlashcard(
                existing.copy(
                    deckName = cleanDeck,
                    front = cleanFront,
                    back = cleanBack,
                    hint = cleanHint,
                    tagsCsv = cleanTags.joinToString(","),
                    updatedAtMillis = System.currentTimeMillis(),
                    frontImagePath = frontImagePath.trim(),
                    backImagePath = backImagePath.trim(),
                    imageSideMode = CardImageSideMode.fromRaw(imageSideMode).name,
                    occlusionRectsJson = occlusionRectsJson.trim()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFlashcard(cardId: String): Result<Unit> {
        return try {
            require(cardId.isNotBlank()) { "Card ID must not be blank" }
            dao.deleteFlashcardById(cardId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun todayIsoString(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date())
    }
}
