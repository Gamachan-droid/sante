package fr.perso.sante.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import fr.perso.sante.ui.theme.Acier

/**
 * Petite tuile : titre coloré, un chiffre clé en grand, une ligne de détail,
 * et un mini graphique calé en bas (pour que deux petites tuiles voisines restent alignées).
 */
@Composable
fun TuileCompacte(
    picto: Picto,
    couleur: Color,
    titre: String,
    valeur: String,
    unite: String?,
    detail: String?,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
    graphique: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Carte(modifier, accent = couleur, onClick = onClick) {
        TitreTuile(picto, titre, couleur)
        Valeur(valeur, unite, taille = 28, modifier = Modifier.padding(top = 10.dp))
        if (detail != null) Petit(detail, couleur, Modifier.padding(top = 4.dp), taille = 11)
        Spacer(Modifier.weight(1f))
        if (graphique != null) {
            Spacer(Modifier.height(10.dp))
            graphique()
        }
    }
}

/** Mini courbe avec aire ; [xs] entre 0 et 1 (position horizontale), [ys] les valeurs. */
@Composable
fun MiniCourbe(xs: List<Float>, ys: List<Float>, couleur: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        drawLine(Acier.Piste, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        if (ys.size < 2) return@Canvas
        val min = ys.min()
        val max = maxOf(ys.max(), min + 1e-3f)
        val o = xs.zip(ys).map { (x, y) ->
            Offset(x.coerceIn(0f, 1f) * size.width, size.height * (0.9f - 0.8f * (y - min) / (max - min)))
        }
        val ligne = Path().apply { o.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        val aire = Path().apply {
            addPath(ligne); lineTo(o.last().x, size.height); lineTo(o.first().x, size.height); close()
        }
        drawPath(aire, couleur.copy(alpha = 0.16f))
        drawPath(ligne, couleur, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        drawCircle(couleur, 3.dp.toPx(), o.last())
    }
}

/** Mini barres ; la dernière est mise en avant. */
@Composable
fun MiniBarres(valeurs: List<Float>, couleur: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        if (valeurs.isEmpty()) return@Canvas
        val max = maxOf(valeurs.max(), 1e-3f)
        val pas = size.width / valeurs.size
        val l = (pas * 0.6f).coerceAtMost(10.dp.toPx())
        valeurs.forEachIndexed { i, v ->
            val h = (v / max * size.height).coerceAtLeast(2.dp.toPx())
            drawRoundRect(
                if (i == valeurs.lastIndex) couleur else couleur.copy(alpha = 0.4f),
                topLeft = Offset(i * pas + (pas - l) / 2, size.height - h),
                size = Size(l, h),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}
