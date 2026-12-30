package dev.pokeatlas.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pokeatlas.feature.Component
import dev.pokeatlas.feature.ModuleModel

@Composable
internal fun DetailHeader(back: () -> Unit) {
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = back, colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = Mint, contentColor = Ink,
        )) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.detail), fontSize = 21.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun PokemonHero(pokemon: Component.Hero, artwork: Artwork) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = pokemon.color.background, contentColor = pokemon.color.foreground,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(184.dp).background(Color.White.copy(alpha = 0.38f), CircleShape),
                contentAlignment = Alignment.Center) {
                artwork(pokemon.id, Modifier.size(170.dp))
            }
            Spacer(Modifier.height(16.dp))
            DexNumber(pokemon.id)
            Text(pokemon.name, fontSize = 29.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            CaptureRate(pokemon.captureRate)
        }
    }
}

@Composable
internal fun RenderScope.Abilities(rows: List<ModuleModel>) {
    Column {
        Text(stringResource(R.string.abilities), fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp, bottom = 12.dp).semantics { heading() })
        if (rows.isEmpty()) Text(stringResource(R.string.no_abilities), color = Muted)
        Children(rows)
    }
}

@Composable
internal fun Ability(name: String) {
    Row(
        Modifier.padding(bottom = 10.dp).fillMaxWidth()
            .background(Color.White, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_bolt), contentDescription = null, tint = Pine,
            modifier = Modifier.size(38.dp).background(Mint, CircleShape).padding(8.dp),
        )
        Text(name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}
