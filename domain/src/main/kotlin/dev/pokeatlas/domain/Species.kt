package dev.pokeatlas.domain

data class Species(
    val id: Int,
    val name: String,
    val captureRate: Int?,
    val color: SpeciesColor,
    val pokemon: List<Pokemon>,
)

data class Pokemon(val id: Int, val name: String, val abilities: List<String>)

enum class SpeciesColor {
    BLACK, BLUE, BROWN, GRAY, GREEN, PINK, PURPLE, RED, WHITE, YELLOW, UNKNOWN;

    companion object {
        fun fromWire(name: String?): SpeciesColor =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}
