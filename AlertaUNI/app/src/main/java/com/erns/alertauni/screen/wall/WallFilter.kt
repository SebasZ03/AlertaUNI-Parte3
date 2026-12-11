package com.erns.alertauni.screen.wall

import androidx.compose.runtime.Immutable
import java.text.Normalizer
import java.util.Locale

enum class VisibilityFilter { ALL, PUBLIC, PRIVATE }

/** Filtros locales del muro: solo reducen lo ya autorizado por el servidor, no protegen nada. */
@Immutable
data class WallFilters(
    val query: String = "",
    val visibility: VisibilityFilter = VisibilityFilter.ALL,
    val courseCatalogId: String? = null
) {
    val isActive: Boolean
        get() = query.isNotBlank() || visibility != VisibilityFilter.ALL || courseCatalogId != null
}

@Immutable
data class CourseOption(val courseCatalogId: String, val label: String)

/** Búsqueda y filtrado en memoria, sin red. Puro para probarlo en JVM. */
object WallFilter {

    fun apply(
        items: List<WallItem>,
        filters: WallFilters,
        recipientNames: Map<String, String> = emptyMap()
    ): List<WallItem> {
        if (!filters.isActive) return items
        val terms = normalize(filters.query).split(' ').filter { it.isNotEmpty() }
        return items.filter { item ->
            matchesVisibility(item, filters.visibility) &&
                (filters.courseCatalogId == null || item.courseCatalogId() == filters.courseCatalogId) &&
                (terms.isEmpty() || searchableText(item, recipientNames).let { text -> terms.all { it in text } })
        }
    }

    /** Cursos presentes en el muro, para los chips de filtro (sin consultas extra). */
    fun courseOptions(items: List<WallItem>): List<CourseOption> = items
        .mapNotNull { item ->
            val id = item.courseCatalogId().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val code = when (item) {
                is WallItem.Confirmed -> courseLabel(item.post.courseName, item.post.courseCode)
                is WallItem.Pending -> item.pending.courseCode
            }
            CourseOption(id, code.ifBlank { id })
        }
        .distinctBy { it.courseCatalogId }
        .sortedWith(compareBy({ it.label }, { it.courseCatalogId }))

    private fun matchesVisibility(item: WallItem, filter: VisibilityFilter): Boolean {
        val isPrivate = when (item) {
            is WallItem.Confirmed -> item.post.isPrivate
            is WallItem.Pending -> item.pending.isPrivate
        }
        return when (filter) {
            VisibilityFilter.ALL -> true
            VisibilityFilter.PUBLIC -> !isPrivate
            VisibilityFilter.PRIVATE -> isPrivate
        }
    }

    private fun WallItem.courseCatalogId(): String = when (this) {
        is WallItem.Confirmed -> post.courseCatalogId
        is WallItem.Pending -> pending.courseCatalogId
    }

    private fun searchableText(item: WallItem, recipientNames: Map<String, String>): String = normalize(
        when (item) {
            is WallItem.Confirmed -> with(item.post) {
                listOf(title, content, courseCode, courseLabel(courseName, courseCode), courseName.orEmpty(), authorName.orEmpty(),
                    receiverPrivate?.let { recipientNames[it] }.orEmpty())
            }
            is WallItem.Pending -> with(item.pending) { listOf(title, content, courseCode, courseCatalogId) }
        }.joinToString(" ")
    )

    /** Minúsculas y sin tildes: «matemática» encuentra «Matematica». */
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
