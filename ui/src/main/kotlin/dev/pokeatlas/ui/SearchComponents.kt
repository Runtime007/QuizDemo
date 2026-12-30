package dev.pokeatlas.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pokeatlas.domain.SearchError
import dev.pokeatlas.feature.ActionDispatcher
import dev.pokeatlas.feature.Suggestion

@Composable
internal fun Brand() {
    Row(Modifier.padding(top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_ball), null, Modifier.size(36.dp).rotate(-18f))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.brand), fontSize = 29.sp, fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp, modifier = Modifier.semantics { heading() })
    }
}

@Composable
internal fun Notice(text: String) {
    Text(text, color = Pine, lineHeight = 22.sp,
        modifier = Modifier.fillMaxWidth().background(Mint, RoundedCornerShape(16.dp)).padding(16.dp))
}

@Composable
internal fun SearchInput(text: String, enabled: Boolean, onEdit: (String) -> Unit, onSubmit: () -> Unit) {
    val label = stringResource(R.string.hint)
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicTextField(
            value = text, onValueChange = onEdit, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onSearch = { if (enabled) onSubmit() }),
            textStyle = TextStyle(color = Ink, fontSize = 16.sp),
            cursorBrush = SolidColor(Pine),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
                .background(Color.White, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) Pine else MaterialTheme.colorScheme.outline, shape)
                .semantics { contentDescription = label },
            decorationBox = { field ->
                Row(Modifier.heightIn(min = 56.dp).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_search), null, Modifier.size(21.dp), tint = Muted)
                    Spacer(Modifier.width(9.dp))
                    Box(Modifier.weight(1f)) {
                        if (text.isEmpty()) Text(label, color = Muted, maxLines = 1)
                        field()
                    }
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { onEdit("") }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear), Modifier.size(20.dp))
                        }
                    }
                }
            },
        )
        Button(onClick = onSubmit, enabled = enabled, shape = shape,
            contentPadding = PaddingValues(horizontal = 20.dp),
            modifier = Modifier.heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = Color(0xFFE2E5E0), disabledContentColor = Color(0xFF767D78),
            ),
        ) {
            Text(stringResource(R.string.search), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
internal fun SearchIntro() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Meadow(Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.explore), fontSize = 26.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.prompt), color = Muted, lineHeight = 23.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable
internal fun SearchSuggestions(items: List<Suggestion>, actions: ActionDispatcher) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.suggestions), color = Muted, fontSize = 14.sp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            for (example in items) {
                FilledTonalButton(
                    onClick = { actions.dispatch(example.action) },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Mint, contentColor = Pine),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_search), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(example.name)
                }
            }
        }
    }
}

@Composable
internal fun Loading(append: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = if (append) 12.dp else 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(58.dp), strokeWidth = 3.dp)
            Image(painterResource(R.drawable.ic_ball), null, Modifier.size(40.dp).rotate(-18f))
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(if (append) R.string.loading_more else R.string.loading), color = Muted,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun NoResults(query: String) {
    Column(Modifier.fillMaxWidth().padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(48.dp), tint = Pine)
        Text(stringResource(R.string.no_results, query), fontWeight = FontWeight.Bold,
            fontSize = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
        Text(stringResource(R.string.empty_hint), color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun LoadError(error: SearchError, retry: () -> Unit) {
    val message = when (error) {
        SearchError.CONNECTION -> R.string.offline
        SearchError.BUSY -> R.string.busy
        SearchError.SERVICE -> R.string.service
        SearchError.INVALID_RESPONSE -> R.string.invalid
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(message), textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
        Button(onClick = retry) { Text(stringResource(R.string.retry)) }
    }
}
