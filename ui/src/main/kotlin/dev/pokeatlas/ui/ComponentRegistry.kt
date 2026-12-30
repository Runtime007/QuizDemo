package dev.pokeatlas.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pokeatlas.feature.ActionDispatcher
import dev.pokeatlas.feature.AtlasAction
import dev.pokeatlas.feature.Component
import dev.pokeatlas.feature.ModuleModel
import kotlin.reflect.KClass

internal typealias Renderer<T> = @Composable RenderScope.(T) -> Unit

internal class RenderScope(
    val actions: ActionDispatcher,
    val artwork: Artwork,
    val compact: Boolean,
    private val registry: ComponentRegistry,
) {
    @Composable
    fun Render(module: ModuleModel) {
        val render = registry[module.content::class]
        if (render != null) render(module.content) else FallbackRenderer()
    }

    @Composable
    fun Children(rows: List<ModuleModel>) {
        rows.forEach { child -> key(child.id) { Render(child) } }
    }
}

@Composable
private fun FallbackRenderer() {
    Text(stringResource(R.string.unsupported_component), color = Muted)
}

/** One typed delegate per component. Keys are local Kotlin types, never executable names from JSON. */
internal class ComponentRegistry private constructor(
    private val entries: Map<KClass<out Component>, Renderer<Component>>,
) {
    operator fun get(type: KClass<out Component>) = entries[type]

    class Builder {
        private val delegates = mutableMapOf<KClass<out Component>, Renderer<Component>>()

        inline fun <reified T : Component> register(noinline renderer: Renderer<T>) {
            check(T::class !in delegates) { "Duplicate renderer for ${T::class}" }
            delegates[T::class] = { content -> renderer(content as T) }
        }

        fun build() = ComponentRegistry(delegates.toMap())
    }
}

internal val atlasComponents = ComponentRegistry.Builder().apply {
    register<Component.Brand> { if (!compact) Brand() }
    register<Component.SearchBar> { bar ->
        SearchInput(bar.input, bar.canSubmit, { actions.dispatch(AtlasAction.Edit(it)) }) {
            actions.dispatch(AtlasAction.Submit)
        }
    }
    register<Component.Intro> { SearchIntro() }
    register<Component.Suggestions> { SearchSuggestions(it.items, actions) }
    register<Component.Notice> { Notice(it.text) }
    register<Component.ResultsTitle> {
        Text(stringResource(R.string.results, it.query), color = Muted,
            fontWeight = FontWeight.Medium, modifier = Modifier.semantics { heading() })
    }
    register<Component.SpeciesCard> { SpeciesCard(it) }
    register<Component.PokemonItem> { PokemonItem(it) }
    register<Component.Loading> { Loading(it.append) }
    register<Component.Empty> { NoResults(it.query) }
    register<Component.Error> { LoadError(it.reason) { actions.dispatch(AtlasAction.Retry) } }
    register<Component.Pagination> {
        if (it.hasMore) {
            OutlinedButton(
                onClick = { actions.dispatch(AtlasAction.NextPage) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) { Text(stringResource(R.string.more)) }
        } else {
            Text(stringResource(R.string.end), color = Muted, fontSize = 14.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(10.dp))
        }
    }
    register<Component.Back> { DetailHeader { actions.dispatch(AtlasAction.Back) } }
    register<Component.Hero> { PokemonHero(it, artwork) }
    register<Component.Abilities> { Abilities(it.rows) }
    register<Component.Ability> { Ability(it.name) }
}.build()
