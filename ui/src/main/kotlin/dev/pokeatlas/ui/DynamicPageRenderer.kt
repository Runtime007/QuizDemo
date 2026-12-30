package dev.pokeatlas.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import dev.pokeatlas.feature.ActionDispatcher
import dev.pokeatlas.feature.AtlasAction
import dev.pokeatlas.feature.PageModel

@Composable
internal fun DynamicPageRenderer(
    page: PageModel,
    list: LazyListState,
    dispatch: ActionDispatcher,
    artwork: Artwork,
    registry: ComponentRegistry = atlasComponents,
) {
    val focus = LocalFocusManager.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        val compact = maxHeight < 420.dp
        val scope = remember(dispatch, focus, artwork, compact, registry) {
            val actions = ActionDispatcher { action ->
                if (action !is AtlasAction.Edit) focus.clearFocus()
                dispatch.dispatch(action)
            }
            RenderScope(actions, artwork, compact, registry)
        }
        Column {
            scope.Children(page.header)
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = if (page.back == null) 20.dp else 0.dp, bottom = 28.dp),
            ) {
                items(page.modules, key = { it.id }, contentType = { it.content::class }) { module ->
                    scope.Render(module)
                }
            }
        }
    }
}
