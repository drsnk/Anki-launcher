package com.example.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

data class Sm2UpdateResult(
    val intervalDays: Long,
    val easeFactorPermille: Long,
    val repetitions: Long,
    val lapses: Long,
    val dueEpochMillis: Long,
    val cardState: String,
    val lastRating: String
)

object Sm2Scheduler {
    private const val DAY_MILLIS = 86_400_000L
    private const val MINUTE_MILLIS = 60_000L
    private const val MIN_EASE_PERMILLE = 1300L
    private const val MAX_EASE_PERMILLE = 5000L

    fun schedule(
        card: AnkiFlashcard,
        rating: ReviewRating,
        nowMillis: Long = System.currentTimeMillis()
    ): Sm2UpdateResult {
        val currentEase = card.easeFactorPermille.coerceIn(MIN_EASE_PERMILLE, MAX_EASE_PERMILLE)
        val currentInterval = max(0L, card.intervalDays)
        val currentReps = max(0L, card.repetitions)
        val currentLapses = max(0L, card.lapses)

        return when (rating) {
            ReviewRating.AGAIN -> {
                val newEase = max(MIN_EASE_PERMILLE, currentEase - 200L)
                val newLapses = (currentLapses + 1L).coerceAtMost(10000L)
                val nextState = if (currentReps > 0L) "RELEARNING" else "LEARNING"
                Sm2UpdateResult(
                    intervalDays = 0L,
                    easeFactorPermille = newEase,
                    repetitions = 0L,
                    lapses = newLapses,
                    dueEpochMillis = nowMillis + MINUTE_MILLIS,
                    cardState = nextState,
                    lastRating = rating.name
                )
            }

            ReviewRating.HARD -> {
                val newEase = max(MIN_EASE_PERMILLE, currentEase - 150L)
                val nextInterval = when {
                    currentInterval == 0L -> 1L
                    else -> max(currentInterval + 1L, (currentInterval * 1.2).roundToLong())
                }.coerceAtMost(36500L)
                Sm2UpdateResult(
                    intervalDays = nextInterval,
                    easeFactorPermille = newEase,
                    repetitions = (currentReps + 1L).coerceAtMost(10000L),
                    lapses = currentLapses,
                    dueEpochMillis = nowMillis + nextInterval * DAY_MILLIS,
                    cardState = "REVIEW",
                    lastRating = rating.name
                )
            }

            ReviewRating.GOOD -> {
                val nextInterval = when (currentReps) {
                    0L -> 1L
                    1L -> 3L
                    else -> max(
                        currentInterval + 1L,
                        (currentInterval * (currentEase / 1000.0)).roundToLong()
                    )
                }.coerceAtMost(36500L)
                Sm2UpdateResult(
                    intervalDays = nextInterval,
                    easeFactorPermille = currentEase,
                    repetitions = (currentReps + 1L).coerceAtMost(10000L),
                    lapses = currentLapses,
                    dueEpochMillis = nowMillis + nextInterval * DAY_MILLIS,
                    cardState = "REVIEW",
                    lastRating = rating.name
                )
            }

            ReviewRating.EASY -> {
                val newEase = min(MAX_EASE_PERMILLE, currentEase + 150L)
                val nextInterval = when (currentReps) {
                    0L -> 4L
                    1L -> 7L
                    else -> max(
                        currentInterval + 2L,
                        (currentInterval * (newEase / 1000.0) * 1.3).roundToLong()
                    )
                }.coerceAtMost(36500L)
                Sm2UpdateResult(
                    intervalDays = nextInterval,
                    easeFactorPermille = newEase,
                    repetitions = (currentReps + 1L).coerceAtMost(10000L),
                    lapses = currentLapses,
                    dueEpochMillis = nowMillis + nextInterval * DAY_MILLIS,
                    cardState = "REVIEW",
                    lastRating = rating.name
                )
            }
        }
    }

    fun previewIntervalLabel(card: AnkiFlashcard, rating: ReviewRating): String {
        val scheduled = schedule(card, rating, 0L)
        return if (rating == ReviewRating.AGAIN) {
            "<1m"
        } else {
            val days = scheduled.intervalDays
            when {
                days <= 0L -> "10m"
                days < 30L -> "${days}d"
                days < 365L -> "${days / 30}mo"
                else -> "${days / 365}y"
            }
        }
    }
}

object StarterDecks {
    data class SeedCard(
        val deckName: String,
        val front: String,
        val back: String,
        val hint: String,
        val tags: List<String>,
        val frontImagePath: String = "",
        val backImagePath: String = "",
        val imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
        val occlusionRectsJson: String = ""
    )

    val defaultCards: List<SeedCard> = listOf(
        SeedCard(
            deckName = "Neuroscience Core",
            front = "Identify the two occluded phases (#1 and #2) on the Neuron Action Potential diagram below:",
            back = "#1: Rapid Depolarization (Voltage-gated Na+ channels open, Na+ rushes in to +40 mV).\n#2: Repolarization (Na+ channels inactivate, delayed K+ channels open, K+ exits cell).",
            hint = "#1 is rising phase (Na+); #2 is falling phase (K+)",
            tags = listOf("occlusion", "neuro", "diagram"),
            frontImagePath = "builtin://diagram_action_potential",
            backImagePath = "builtin://diagram_action_potential",
            imageSideMode = CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK.name,
            occlusionRectsJson = ImageOcclusionMask.serializeList(
                listOf(
                    ImageOcclusionMask(
                        id = "mask_depol",
                        normX = 0.21f,
                        normY = 0.26f,
                        normW = 0.25f,
                        normH = 0.22f,
                        label = "#1 Phase?",
                        isTarget = true
                    ),
                    ImageOcclusionMask(
                        id = "mask_repol",
                        normX = 0.56f,
                        normY = 0.30f,
                        normW = 0.26f,
                        normH = 0.22f,
                        label = "#2 Phase?",
                        isTarget = true
                    )
                )
            )
        ),
        SeedCard(
            deckName = "Neuroscience Core",
            front = "Examine this unlabeled cortical lobe diagram. Which functional region is highlighted in the anterior frontal pole?",
            back = "Prefrontal Cortex (Brodmann Areas 9–12, 46–47): Executive working memory, inhibitory control, and goal-directed planning. Notice how the labeled answer diagram appears exclusively on the back side.",
            hint = "Executive control center in the anterior frontal lobe",
            tags = listOf("anatomy", "visual", "side-specific"),
            frontImagePath = "builtin://diagram_synapse_front",
            backImagePath = "builtin://diagram_synapse_back",
            imageSideMode = CardImageSideMode.SIDE_SPECIFIC.name
        ),
        SeedCard(
            deckName = "Neuroscience Core",
            front = "What maintains the -70 mV resting membrane potential in a typical neuron?",
            back = "The Na+/K+ ATPase pump (pumping 3 Na+ out and 2 K+ in) combined with high resting membrane permeability to K+ via potassium leak channels.",
            hint = "3 Sodium out, 2 Potassium in + leak channels",
            tags = listOf("neuro", "physiology")
        ),
        SeedCard(
            deckName = "Neuroscience Core",
            front = "Which brain structure acts as the primary consolidation hub for converting short-term declarative memory into long-term cortical storage?",
            back = "The Hippocampus (specifically via trisynaptic circuit long-term potentiation and sharp-wave ripples during slow-wave sleep).",
            hint = "Medial temporal lobe structure named after a seahorse",
            tags = listOf("memory", "anatomy")
        ),
        SeedCard(
            deckName = "Kotlin & Systems",
            front = "Why does Jetpack Compose recommend `collectAsStateWithLifecycle()` over `collectAsState()` on Android?",
            back = "It automatically stops collecting the underlying Flow when the Lifecycle drops below STARTED (e.g., app in background), saving CPU and battery.",
            hint = "Think background battery efficiency & lifecycle awareness",
            tags = listOf("compose", "battery")
        ),
        SeedCard(
            deckName = "Kotlin & Systems",
            front = "In Kotlin Coroutines, what is the difference between `supervisorScope` and `coroutineScope`?",
            back = "In `supervisorScope`, failure of one child coroutine does not cancel its siblings or the parent scope; in `coroutineScope`, any child failure cancels all siblings.",
            hint = "One isolates child failures; the other propagates them",
            tags = listOf("kotlin", "coroutines")
        ),
        SeedCard(
            deckName = "Japanese JLPT N3",
            front = "木漏れ日 (こもれび · Komorebi)",
            back = "Sunlight filtering through the leaves of trees. Literally: 木 (tree) + 漏れ (leaking/filtering through) + 日 (sunlight).",
            hint = "Tree + filtering + sun",
            tags = listOf("kanji", "nature")
        ),
        SeedCard(
            deckName = "Japanese JLPT N3",
            front = "継続は力なり (けいぞくはちからなり)",
            back = "Continuity is strength / Perseverance is power. The core philosophy behind daily spaced-repetition flashcard habits.",
            hint = "Keizoku (continuation) = Chikara (power)",
            tags = listOf("proverb", "anki")
        ),
        SeedCard(
            deckName = "Cognitive Focus",
            front = "What is the 'Testing Effect' (Active Recall) in cognitive psychology?",
            back = "Retrieving information from memory strengthens neural retrieval pathways significantly more than passively re-reading the same material.",
            hint = "Retrieval practice vs passive review",
            tags = listOf("learning", "cognition")
        ),
        SeedCard(
            deckName = "Cognitive Focus",
            front = "How does the SM-2 Spaced Repetition algorithm combat Ebbinghaus's Forgetting Curve?",
            back = "By scheduling each review just before the predicted memory decay threshold, multiplying the inter-repetition interval by the card's Ease Factor.",
            hint = "Reviews scheduled right at the edge of forgetting",
            tags = listOf("sm2", "memory")
        )
    )
}
