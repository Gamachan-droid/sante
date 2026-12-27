package fr.perso.sante.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.ui.theme.Acier

/** Fond de page : halo bleu en haut, comme le cadran. */
fun Modifier.fondAcier(): Modifier = drawBehind {
    drawRect(
        Brush.radialGradient(
            0f to Acier.FondHaut, 0.55f to Acier.Fond, 1f to Acier.FondBas,
            center = Offset(size.width / 2, 0f),
            radius = size.height * 0.75f,
        )
    )
}

/**
 * Carte « acier ».
 * [relief] : dégradé et bord plus clair pour les cartes principales.
 * [pointille] : bord en pointillés pour les données qui ne viennent pas de Health Connect.
 * [accent] : couleur de la tuile, en reflet dans le coin haut gauche et sur le bord.
 */
@Composable
fun Carte(
    modifier: Modifier = Modifier,
    relief: Boolean = false,
    pointille: Boolean = false,
    rayon: Dp = 20.dp,
    padding: Dp = 16.dp,
    accent: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(rayon)
    val fond = if (relief || accent != null) Brush.linearGradient(listOf(Acier.CarteHaut, Acier.CarteBas))
    else Brush.linearGradient(listOf(Acier.Carte, Acier.Carte))
    var m = modifier.fillMaxWidth().clip(shape).background(fond)
    if (accent != null) {
        m = m.drawBehind {
            // Halo de la couleur de la tuile, depuis le coin haut gauche
            drawRect(
                Brush.radialGradient(
                    0f to accent.copy(alpha = 0.22f), 1f to Color.Transparent,
                    center = Offset(0f, 0f), radius = size.maxDimension * 0.9f,
                )
            )
            // Fin liseré lumineux en haut, effet métal poli
            drawRect(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.05f), 0.25f to Color.Transparent),
            )
        }
    }
    m = if (pointille) {
        m.drawBehind {
            val r = rayon.toPx()
            drawRoundRect(
                color = Color(0xFF3E5A82),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
            )
        }
    } else if (accent != null) {
        m.border(
            1.dp,
            Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Acier.Bord, Acier.Bord.copy(alpha = 0.6f))),
            shape,
        )
    } else {
        m.border(1.dp, if (relief) Acier.BordClair else Acier.Bord, shape)
    }
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

@Composable
fun Etiquette(texte: String, modifier: Modifier = Modifier, couleur: Color = Acier.Secondaire) {
    Text(
        texte.uppercase(),
        modifier = modifier,
        style = TextStyle(fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium, color = couleur),
    )
}

@Composable
fun Valeur(texte: String, unite: String? = null, taille: Int = 26, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(texte, style = TextStyle(fontSize = taille.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
        if (unite != null) {
            Text(
                " $unite",
                modifier = Modifier.padding(bottom = (taille / 7).dp),
                style = TextStyle(fontSize = (taille * 0.5).sp, color = Acier.Secondaire),
            )
        }
    }
}

@Composable
fun Petit(texte: String, couleur: Color = Acier.Secondaire, modifier: Modifier = Modifier, taille: Int = 12) {
    Text(texte, modifier = modifier, style = TextStyle(fontSize = taille.sp, color = couleur))
}

@Composable
fun EnTete(surtitre: String, titre: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            surtitre,
            style = TextStyle(fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium, color = Acier.Secondaire),
        )
        Text(
            titre,
            modifier = Modifier.padding(top = 4.dp),
            style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp, color = Acier.Texte),
        )
    }
}

/** Barre horizontale découpée en segments proportionnels (phases du sommeil, zones, composition). */
@Composable
fun BarreSegments(parts: List<Pair<Float, Color>>, hauteur: Dp = 10.dp, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.first.toDouble() }.toFloat()
    Row(
        modifier.fillMaxWidth().height(hauteur).clip(RoundedCornerShape(hauteur / 2)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (total <= 0f) {
            Box(Modifier.fillMaxWidth().fillMaxHeight().background(Acier.Piste))
        } else {
            parts.filter { it.first > 0f }.forEach { (v, c) ->
                Box(Modifier.weight(v / total).fillMaxHeight().background(c))
            }
        }
    }
}

@Composable
fun Jauge(fraction: Float, couleur: Color = Acier.Glace, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Acier.Piste)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .clip(RoundedCornerShape(3.dp)).background(couleur)
        )
    }
}

@Composable
fun Legende(couleur: Color, texte: String, tirets: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(14.dp).height(10.dp).drawBehind {
                drawLine(
                    couleur, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = if (tirets) PathEffect.dashPathEffect(floatArrayOf(6f, 4f)) else null,
                )
            }
        )
        Spacer(Modifier.width(5.dp))
        Petit(texte, taille = 11)
    }
}

/** Titre de tuile avec son pictogramme coloré. */
@Composable
fun TitreTuile(picto: Picto, texte: String, couleur: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icone(picto, couleur, 16.dp)
        Spacer(Modifier.width(8.dp))
        Etiquette(texte)
    }
}

/** Jauge en arc (270°) avec un contenu au centre. */
@Composable
fun Anneau(
    fraction: Float,
    couleur: Color,
    taille: Dp,
    epaisseur: Dp = 8.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.size(taille), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(taille)) {
            val w = epaisseur.toPx()
            val tl = Offset(w / 2, w / 2)
            val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(Acier.Piste, 135f, 270f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            val f = fraction.coerceIn(0f, 1f)
            if (f > 0f) {
                drawArc(
                    Brush.sweepGradient(listOf(couleur.copy(alpha = 0.55f), couleur, couleur.copy(alpha = 0.55f))),
                    135f, 270f * f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}
