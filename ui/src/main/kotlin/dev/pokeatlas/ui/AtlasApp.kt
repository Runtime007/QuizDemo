package dev.pokeatlas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pokeatlas.feature.AtlasAction
import dev.pokeatlas.feature.ActionDispatcher
import dev.pokeatlas.feature.PageModel
import kotlinx.coroutines.delay

typealias Artwork = @Composable (Int, Modifier) -> Unit

@Composable
fun AtlasApp(
    page: PageModel,
    dispatch: ActionDispatcher,
    artwork: Artwork = { _, modifier -> Image(painterResource(R.drawable.ic_ball), null, modifier) },
) {
    MaterialTheme(colorScheme = AtlasColors) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                    // Reset only the list on submit or clear so deleting text keeps keyboard focus.
                    val searchList = key(page.searchId) { rememberLazyListState() }
                    val back = page.back
                    BackHandler(enabled = back != null) { back?.let(dispatch::dispatch) }
                    key(page.pageId) {
                        if (page.pageId == "welcome") {
                            Welcome { dispatch.dispatch(AtlasAction.WelcomeFinished) }
                        } else {
                            val list = if (back == null) searchList else rememberLazyListState()
                            DynamicPageRenderer(page, list, dispatch, artwork)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Meadow(modifier: Modifier = Modifier) {
    Image(
        painterResource(R.drawable.meadow), contentDescription = null,
        modifier = modifier.fillMaxWidth().aspectRatio(5f / 3f).clip(RoundedCornerShape(26.dp)),
    )
}

@Composable
private fun Welcome(onFinished: () -> Unit) {
    if (LocalWindowInfo.current.isWindowFocused) {
        LaunchedEffect(Unit) {
            // Give the focused window a frame to display the text before counting down.
            withFrameNanos { }
            delay(2200)
            onFinished()
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Meadow()
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.welcome), color = Pine, fontWeight = FontWeight.Medium)
        Text(stringResource(R.string.brand), fontSize = 42.sp, lineHeight = 54.sp,
            letterSpacing = (-1.5).sp, fontWeight = FontWeight.Black)
        Text(stringResource(R.string.welcome_message), textAlign = TextAlign.Center, color = Muted)
    }
}
