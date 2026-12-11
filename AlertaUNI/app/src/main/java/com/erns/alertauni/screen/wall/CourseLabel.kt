package com.erns.alertauni.screen.wall

private val connectors = setOf("de", "del", "al", "la", "el", "las", "los", "en", "y", "para", "a", "e")
private val words = Regex("[\\p{L}\\d]+")
private val elective = Regex("\\s*\\(E\\)\\s*$", RegexOption.IGNORE_CASE)

fun courseLabel(name: String?, fallback: String): String {
    if (name.isNullOrBlank()) return fallback
    val base = name.replace(elective, "").trim()
    val parts = words.findAll(base).map { it.value }.filterNot { it.lowercase() in connectors }.toList()
    val label = when {
        base.equals("Calidad de Software", ignoreCase = true) -> "CaS"
        parts.isEmpty() -> fallback
        parts.size == 1 -> parts.first().take(10)
        else -> parts.joinToString("") { word ->
            if (word.all(Char::isDigit) || word in setOf("II", "III", "IV")) word
            else word.first().uppercase()
        }
    }
    return if (elective.containsMatchIn(name)) "$label (E)" else label
}
