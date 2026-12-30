package dev.pokeatlas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pokeatlas.feature.Component

@Composable
internal fun RenderScope.SpeciesCard(species: Component.SpeciesCard) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = species.color.background, contentColor = species.color.foreground,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            val primary = species.open
            val header = if (primary == null) Modifier else Modifier.clickable(role = Role.Button) {
                actions.dispatch(primary)
            }
            Row(header.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    DexNumber(species.id)
                    Text(species.name, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(6.dp))
                    CaptureRate(species.captureRate)
                }
                Box(Modifier.size(80.dp).background(Color.White.copy(alpha = 0.36f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    artwork(species.id, Modifier.size(74.dp))
                }
            }
            if (species.forms.isEmpty()) {
                Text(stringResource(R.string.no_pokemon), modifier = Modifier.padding(20.dp))
            }
            Children(species.forms)
        }
    }
}

@Composable
internal fun RenderScope.PokemonItem(item: Component.PokemonItem) {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = LocalContentColor.current.copy(alpha = 0.15f))
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.dispatch(item.open) }
            .heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(painterResource(R.drawable.ic_next), null, Modifier.size(20.dp))
    }
}

@Composable
internal fun DexNumber(id: Int) {
    Text(stringResource(R.string.dex_number, id), fontFamily = FontFamily.Monospace, fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold, color = LocalContentColor.current.copy(alpha = 0.78f))
}

@Composable
internal fun CaptureRate(value: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(R.drawable.ic_target), null, Modifier.size(17.dp))
        Text(stringResource(R.string.capture_rate), fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
        Text(value?.toString() ?: "—", fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}
