package app.takes.core

/** The name of a take recorded on a teleprompter scene: "Scene – Take 3", counted per scene within the project. */
object TakeNames {
    private const val SEPARATOR = " – "
    /** The longest name a source keeps, as [SourceMedia.originalName] is validated. */
    private const val MAX_LENGTH = 255

    fun next(scene: String, takeWord: String, existing: Collection<String?>): String {
        val trimmed = scene.trim()
        val suffix = "$SEPARATOR$takeWord "
        val highest = existing.mapNotNull { name ->
            if (name == null) return@mapNotNull null
            val idx = name.lastIndexOf(suffix)
            if (idx < 0) return@mapNotNull null
            val numPart = name.substring(idx + suffix.length)
            val n = numPart.toIntOrNull()?.takeIf { it > 0 && it.toString() == numPart } ?: return@mapNotNull null
            val expectedScene = trimmed.take((MAX_LENGTH - suffix.length - numPart.length).coerceAtLeast(0))
            if (name.substring(0, idx) == expectedScene) n else null
        }.maxOrNull() ?: 0
        val number = (highest + 1).toString()
        val room = (MAX_LENGTH - suffix.length - number.length).coerceAtLeast(0)
        return trimmed.take(room) + suffix + number
    }
}
