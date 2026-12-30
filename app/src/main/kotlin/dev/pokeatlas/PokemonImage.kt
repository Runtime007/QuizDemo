package dev.pokeatlas

import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import dev.pokeatlas.ui.R

/** Artwork is decorative. A failed image never blocks search or navigation. */
@Composable
internal fun PokemonImage(id: Int, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context -> ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        onRelease = { image -> Glide.with(image.context.applicationContext).clear(image) },
        update = { image ->
            Glide.with(image)
                .load("https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png")
                .placeholder(R.drawable.ic_ball)
                .error(R.drawable.ic_ball)
                .into(image)
        },
    )
}
