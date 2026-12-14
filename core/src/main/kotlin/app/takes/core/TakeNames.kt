package app.takes.core

/** The name of a take recorded on a teleprompter scene: "Scene – Take 3", counted per scene within the project. */
object TakeNames {
    private const val SEPARATOR = " – "
    /** The longest name a source keeps, as [SourceMedia.originalName] is validated. */
    private const val MAX_LENGTH = 255

    fun next(scene: String, takeWord: String, existing: Collection<String?>): String {
        val prefix = "${scene.trim()}$SEPARATOR$takeWord "
        val highest = existing.mapNotNull { name -> name?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.toIntOrNull() }.maxOrNull() ?: 0
        val number = " ${highest + 1}"
        val name = prefix.trimEnd() + number
        if (name.length <= MAX_LENGTH) return name
        // Too long: shorten the scene, never the take number.
        val room = MAX_LENGTH - (SEPARATOR.length + takeWord.length + number.length)
        return scene.trim().take(room) + SEPARATOR + takeWord + number
    }
}
