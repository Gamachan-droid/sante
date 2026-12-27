package fr.perso.sante.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palette « acier bleu », la même que le cadran de la montre. */
object Acier {
    val FondHaut = Color(0xFF1A3358)
    val Fond = Color(0xFF0C1626)
    val FondBas = Color(0xFF080F1B)
    val Carte = Color(0xFF121E33)
    val CarteHaut = Color(0xFF1B2C47)
    val CarteBas = Color(0xFF111D31)
    val Bord = Color(0xFF2A3E5E)
    val BordClair = Color(0xFF2D4466)
    val Piste = Color(0xFF22324D)
    val Texte = Color(0xFFE8EEF7)
    val TexteDoux = Color(0xFFC9D6E8)
    val Secondaire = Color(0xFF9FB0C8)
    val Glace = Color(0xFF7FB8FF)
    val GlaceDouce = Color(0xFF9FC6FF)
    val Bleu = Color(0xFF5E9BEA)
    val BleuMoyen = Color(0xFF3E6FB8)
    val BleuProfond = Color(0xFF2A4C80)
    val Selection = Color(0xFF1E3A64)
    val Coeur = Color(0xFFFF6B7A)
    val CoeurDoux = Color(0xFFFF9AA5)

    // Accents des tuiles : vifs mais posés sur la base acier.
    val Vert = Color(0xFF5FD39A)
    val Orange = Color(0xFFFFAE57)
    val Violet = Color(0xFFA98BFF)
    val VioletProfond = Color(0xFF5B4FD6)
    val Cyan = Color(0xFF5BD3E6)
    val Jaune = Color(0xFFFFD166)
}

@Composable
fun SanteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Acier.Glace,
            background = Acier.Fond,
            surface = Acier.Carte,
            onBackground = Acier.Texte,
            onSurface = Acier.Texte,
        ),
        typography = Typography(),
        content = content,
    )
}
