package dev.pokeatlas.sdui

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/** Validated template. Only this closed set of components and actions can reach a mapper. */
enum class ComponentType {
    BRAND, SEARCH_BAR, INTRO, SUGGESTIONS, RESULTS_TITLE, SPECIES_CARD,
    LOADING, ERROR, EMPTY, PAGINATION, BACK, POKEMON_HERO, ABILITIES, NOTICE,
}

enum class SuggestionAction { SEARCH, PREFILL }
enum class Visibility { ALWAYS, IDLE, RESULTS }

@ConsistentCopyVisibility
data class ModuleSpec internal constructor(
    val id: String,
    val type: ComponentType,
    val text: String = "",
    val examples: List<String> = emptyList(),
    val action: SuggestionAction = SuggestionAction.SEARCH,
    val visibility: Visibility = Visibility.ALWAYS,
)

@ConsistentCopyVisibility
data class PageLayout internal constructor(
    val pageId: String,
    val header: List<ModuleSpec>,
    val modules: List<ModuleSpec>,
)

enum class LayoutIssue {
    INVALID_DOCUMENT, UNSUPPORTED_VERSION, INVALID_PAGE, SKIPPED_MODULE,
}

class LayoutCatalog private constructor(
    val search: PageLayout,
    val detail: PageLayout,
    val issues: List<LayoutIssue>,
) {
    companion object {
        const val MAX_BYTES = 64 * 1024

        val bundled: LayoutCatalog by lazy {
            val json = checkNotNull(LayoutCatalog::class.java.getResourceAsStream("/atlas/layout.json"))
                .bufferedReader().use { it.readText() }
            // Packaging or authoring mistakes in the built-in fallback must fail the contract test.
            LayoutDecoder(json).decode(null).also { check(it.issues.isEmpty()) }
        }

        fun parse(json: String): LayoutCatalog {
            if (json.length > MAX_BYTES || json.toByteArray().size > MAX_BYTES) {
                return fallback(LayoutIssue.INVALID_DOCUMENT)
            }
            return try {
                LayoutDecoder(json).decode(bundled)
            } catch (_: SerializationException) {
                fallback(LayoutIssue.INVALID_DOCUMENT)
            }
        }

        private fun fallback(issue: LayoutIssue) = LayoutCatalog(bundled.search, bundled.detail, listOf(issue))
    }

    private class LayoutDecoder(input: String) {
        private val document = codec.decodeFromString<Document>(input)
        private val issues = mutableListOf<LayoutIssue>()

        fun decode(default: LayoutCatalog?): LayoutCatalog {
            if (document.version != 1) {
                checkNotNull(default)
                return fallback(LayoutIssue.UNSUPPORTED_VERSION)
            }
            val pages = document.pages.mapNotNull { node ->
                decodeOrNull<Page>(node).also { if (it == null) issues += LayoutIssue.INVALID_PAGE }
            }

            fun resolve(id: String, backup: PageLayout?): PageLayout {
                val page = pages.singleOrNull { it.pageId == id }
                val layout = page?.let(::validate)
                if (layout != null) return layout
                issues += LayoutIssue.INVALID_PAGE
                return checkNotNull(backup) { "Invalid bundled page: $id" }
            }

            val search = resolve("search", default?.search)
            val detail = resolve("detail", default?.detail)
            return LayoutCatalog(search, detail, issues.toList())
        }

        private fun validate(page: Page): PageLayout? {
            if (page.version != 1 || page.modules.size + page.header.size > 32) return null
            val isSearch = page.pageId == "search"
            val ids = mutableSetOf<String>()
            val seen = mutableSetOf<ComponentType>()
            fun collect(nodes: List<JsonElement>, allowed: Set<ComponentType>): List<ModuleSpec> {
                val result = mutableListOf<ModuleSpec>()
                for (node in nodes) {
                    val spec = decodeOrNull<Module>(node)?.validate(allowed)
                    if (spec == null || spec.id in ids || (spec.type != ComponentType.NOTICE && spec.type in seen)) {
                        issues += LayoutIssue.SKIPPED_MODULE
                        continue
                    }
                    seen += spec.type
                    ids += spec.id
                    result += spec
                }
                return result
            }
            val header = collect(page.header, if (isSearch) searchHeader else detailHeader)
            val body = collect(page.modules, if (isSearch) searchBody else detailBody)
            if (!seen.containsAll(if (isSearch) requiredSearch else requiredDetail)) return null
            return PageLayout(page.pageId, header, body)
        }
    }
}

private val codec = Json { ignoreUnknownKeys = true }
private val validId = Regex("[a-zA-Z0-9_-]{1,48}")
private val searchHeader = setOf(ComponentType.BRAND, ComponentType.SEARCH_BAR)
private val detailHeader = setOf(ComponentType.BACK)
private val requiredSearch = setOf(
    ComponentType.SEARCH_BAR, ComponentType.SPECIES_CARD, ComponentType.LOADING,
    ComponentType.ERROR, ComponentType.EMPTY, ComponentType.PAGINATION,
)
private val requiredDetail = setOf(ComponentType.BACK, ComponentType.POKEMON_HERO, ComponentType.ABILITIES)
private val searchBody = (requiredSearch - searchHeader) + setOf(
    ComponentType.NOTICE, ComponentType.INTRO, ComponentType.SUGGESTIONS, ComponentType.RESULTS_TITLE,
)
private val detailBody = (requiredDetail - detailHeader) + ComponentType.NOTICE

private inline fun <reified T> decodeOrNull(node: JsonElement): T? = try {
    codec.decodeFromJsonElement<T>(node)
} catch (_: SerializationException) {
    null
}

@Serializable
private data class Document(val version: Int, val pages: List<JsonElement>)

@Serializable
private data class Page(
    val pageId: String,
    val version: Int = 1,
    val header: List<JsonElement>,
    val modules: List<JsonElement>,
)

@Serializable
private data class Module(
    val id: String,
    val type: ComponentType,
    val version: Int = 1,
    val examples: List<String> = emptyList(),
    val action: SuggestionAction? = null,
    val text: String = "",
    val visibility: Visibility = Visibility.ALWAYS,
) {
    fun validate(allowed: Set<ComponentType>): ModuleSpec? {
        if (version != 1 || type !in allowed || !validId.matches(id)) return null
        if (action != null && type != ComponentType.SUGGESTIONS) return null
        if (visibility != Visibility.ALWAYS && type != ComponentType.NOTICE) return null
        return when (type) {
            ComponentType.NOTICE -> {
                if (text.isBlank() || text.length > 180) return null
                ModuleSpec(id, type, text = text.trim(), visibility = visibility)
            }
            ComponentType.SUGGESTIONS -> {
                val names = examples.map { it.trim() }.distinct()
                if (names.size !in 1..6 || names.any { !validId.matches(it) }) return null
                ModuleSpec(id, type, examples = names, action = action ?: SuggestionAction.SEARCH)
            }
            else -> ModuleSpec(id, type)
        }
    }
}
