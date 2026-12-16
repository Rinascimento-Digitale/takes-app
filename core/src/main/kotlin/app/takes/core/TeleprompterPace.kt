package app.takes.core

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The teleprompter's fixed pace: the script advances one word at a time at a
 * constant number of words per second, whatever the length of each word.
 */
object TeleprompterPace {
    const val MIN_WORDS_PER_SECOND = 1.0f
    const val MAX_WORDS_PER_SECOND = 5.0f
    const val DEFAULT_WORDS_PER_SECOND = 2.5f

    private val word = Regex("\\S+")

    /** The character range of each word: every run of non-blank characters. */
    fun wordSpans(text: String): List<IntRange> = word.findAll(text).map { it.range }.toList()

    /** The word read after [elapsedSeconds], or -1 when there are no words. */
    fun wordIndexAt(elapsedSeconds: Double, wordsPerSecond: Double, wordCount: Int): Int {
        if (wordCount <= 0) return -1
        // The small epsilon keeps 0.4 s at 2.5 words per second on word 1, not 0.99999.
        val index = floor(elapsedSeconds * wordsPerSecond + 1e-9)
        return index.coerceIn(0.0, (wordCount - 1).toDouble()).toInt()
    }

    /** The elapsed time at which word [index] starts. */
    fun secondsAtWord(index: Int, wordsPerSecond: Double): Double =
        index.coerceAtLeast(0) / wordsPerSecond

    /** A rate within range, on steps of a tenth. */
    fun clampRate(wordsPerSecond: Float): Float =
        ((wordsPerSecond * 10f).roundToInt() / 10f).coerceIn(MIN_WORDS_PER_SECOND, MAX_WORDS_PER_SECOND)
}
