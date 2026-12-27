package fr.perso.sante.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.perso.sante.data.Point
import fr.perso.sante.ui.theme.Acier
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Une série à tracer sur un axe des dates commun. */
data class Serie(
    val points: List<Point>,
    val couleur: Color,
    val tirets: Boolean = false,
    val aire: Boolean = false,
    val pastilles: Boolean = false,
    /** false : seulement les points (pesées brutes sous une tendance). */
    val ligne: Boolean = true,
    /** Les séries d'un même groupe (≥ 0) partagent la même échelle verticale. */
    val groupe: Int = -1,
)

@Composable
fun PasDeDonnees(hauteur: Dp, texte: String = "Pas encore de données") {
    Box(Modifier.fillMaxWidth().height(hauteur), contentAlignment = Alignment.Center) {
        Petit(texte)
    }
}

/**
 * Courbes sur un même axe des dates. Chaque série a sa propre échelle verticale :
 * c'est ce qui permet de superposer poids (kg) et masse grasse (%).
 */
@Composable
fun Courbes(
    series: List<Serie>,
    debut: LocalDate,
    fin: LocalDate,
    hauteur: Dp = 84.dp,
    ligneMoyenne: Boolean = false,
    /** Valeur cible de la première série (objectif de poids), tracée en pointillés. */
    cible: Double? = null,
) {
    if (series.all { it.points.isEmpty() }) return PasDeDonnees(hauteur)
    val jours = ChronoUnit.DAYS.between(debut, fin).coerceAtLeast(1).toFloat()
    Canvas(Modifier.fillMaxWidth().height(hauteur)) {
        val pad = 6.dp.toPx()
        val h = size.height - 2 * pad
        // Une échelle par groupe (ou par série seule) ; le groupe de la première série porte la cible.
        val cles = series.mapIndexed { i, s -> if (s.groupe >= 0) "g${s.groupe}" else "s$i" }
        val distinctes = cles.distinct()
        series.forEachIndexed { i, s ->
            if (s.points.isEmpty()) return@forEachIndexed
            val cle = cles[i]
            val valeurs = series.filterIndexed { k, _ -> cles[k] == cle }.flatMap { it.points.map { p -> p.value } }
            val avecCible = if (cle == cles[0] && cible != null) valeurs + cible else valeurs
            val min = avecCible.min()
            val max = avecCible.max()
            // Chaque échelle occupe une bande, pour que deux courbes ne se chevauchent pas trop.
            val rang = distinctes.indexOf(cle)
            val bande = if (distinctes.size == 1) 0f to 1f else if (rang == 0) 0f to 0.62f else 0.55f to 1f
            val etendue = (max - min).takeIf { it > 0 } ?: 1.0
            fun xy(p: Point): Offset {
                val x = ChronoUnit.DAYS.between(debut, p.date) / jours * size.width
                val t = ((p.value - min) / etendue).toFloat()
                val y = pad + h * (bande.first + (1 - t) * (bande.second - bande.first))
                return Offset(x, y)
            }
            val pts = s.points.sortedBy { it.date }.map(::xy)
            if (i == 0 && cible != null && s.ligne) {
                val y = xy(Point(debut, cible)).y
                drawLine(s.couleur.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)))
            }
            if (ligneMoyenne && i == 0) {
                val moy = s.points.map { it.value }.average()
                val y = xy(Point(debut, moy)).y
                drawLine(Acier.Piste, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
            }
            val path = Path().apply {
                pts.forEachIndexed { j, o -> if (j == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            }
            if (s.aire && pts.size > 1) {
                val aire = Path().apply {
                    addPath(path)
                    lineTo(pts.last().x, size.height)
                    lineTo(pts.first().x, size.height)
                    close()
                }
                drawPath(aire, s.couleur.copy(alpha = 0.12f))
            }
            if (s.ligne) drawPath(
                path, s.couleur,
                style = Stroke(
                    width = 2.dp.toPx(),
                    join = StrokeJoin.Round,
                    pathEffect = if (s.tirets) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                ),
            )
            if (s.pastilles || pts.size == 1 || !s.ligne) {
                val r = if (s.ligne) 3.dp.toPx() else 2.5.dp.toPx()
                pts.forEach { drawCircle(s.couleur, r, it) }
            }
        }
    }
}

/** Barres par jour (sommeil). La dernière est mise en avant. */
@Composable
fun Barres(
    points: List<Point>,
    debut: LocalDate,
    fin: LocalDate,
    hauteur: Dp = 84.dp,
    couleur: Color = Acier.Glace,
    objectif: Double? = null,
) {
    if (points.isEmpty()) return PasDeDonnees(hauteur)
    val jours = ChronoUnit.DAYS.between(debut, fin).coerceAtLeast(1) + 1
    Canvas(Modifier.fillMaxWidth().height(hauteur)) {
        val pas = size.width / jours
        // Écart minimal entre deux points : 1 jour en vue mois, 7 jours en vue année (moyennes par semaine).
        val ecart = points.map { it.date }.sorted().zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }
            .minOrNull()?.coerceAtLeast(1) ?: 1
        val largeur = (pas * ecart * 0.62f).coerceIn(1.dp.toPx(), 14.dp.toPx())
        val max = maxOf(points.maxOf { it.value }, (objectif ?: 0.0) * 1.1).coerceAtLeast(1.0)
        val dernier = points.maxOf { it.date }
        objectif?.let { o ->
            val y = (size.height * (1 - o / max)).toFloat()
            drawLine(
                Acier.Texte.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }
        points.forEach { p ->
            val i = ChronoUnit.DAYS.between(debut, p.date)
            val bh = (p.value / max * size.height).toFloat()
            drawRoundRect(
                if (p.date == dernier) Acier.Texte else couleur,
                topLeft = Offset((i * pas + pas / 2 - largeur / 2).coerceIn(0f, size.width - largeur), size.height - bh),
                size = Size(largeur, bh),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/** Barres (activité) avec une courbe par-dessus (poids), chacune sur sa propre échelle. */
@Composable
fun BarresEtCourbe(barres: List<Double>, courbe: List<Double?>, hauteur: Dp = 150.dp) {
    if (barres.isEmpty()) return PasDeDonnees(hauteur)
    Canvas(Modifier.fillMaxWidth().height(hauteur)) {
        val n = barres.size
        val pas = size.width / n
        val largeur = pas * 0.66f
        val maxB = barres.max().coerceAtLeast(1.0)
        barres.forEachIndexed { i, v ->
            val bh = (v / maxB * size.height * 0.75).toFloat()
            drawRoundRect(
                if (i == n - 1) Acier.Glace else Acier.BleuProfond,
                topLeft = Offset(i * pas + (pas - largeur) / 2, size.height - bh),
                size = Size(largeur, bh),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
        }
        val valides = courbe.filterNotNull()
        if (valides.isEmpty()) return@Canvas
        val min = valides.min()
        val etendue = (valides.max() - min).takeIf { it > 0 } ?: 1.0
        val pts = courbe.mapIndexedNotNull { i, v ->
            v?.let { Offset(i * pas + pas / 2, (size.height * (0.12 + 0.35 * (1 - (it - min) / etendue))).toFloat()) }
        }
        val path = Path().apply { pts.forEachIndexed { j, o -> if (j == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
        drawPath(path, Acier.Texte, style = Stroke(2.2.dp.toPx(), join = StrokeJoin.Round))
        pts.forEach {
            drawCircle(Acier.Fond, 3.5.dp.toPx(), it)
            drawCircle(Acier.Texte, 3.5.dp.toPx(), it, style = Stroke(2.dp.toPx()))
        }
    }
}

/** Nuage de points avec droite de tendance (moindres carrés). */
@Composable
fun Nuage(
    xs: List<Double>,
    ys: List<Double>,
    hauteur: Dp = 160.dp,
    couleur: Color = Acier.Glace,
    vide: String = "Il faut au moins 3 nuits avec FC au repos",
) {
    if (xs.size < 3) return PasDeDonnees(hauteur, vide)
    Canvas(Modifier.fillMaxWidth().height(hauteur)) {
        val pad = 10.dp.toPx()
        val x0 = xs.min(); val x1 = xs.max().let { if (it == x0) x0 + 1 else it }
        val y0 = ys.min(); val y1 = ys.max().let { if (it == y0) y0 + 1 else it }
        fun px(x: Double) = (pad + (x - x0) / (x1 - x0) * (size.width - 2 * pad)).toFloat()
        fun py(y: Double) = (pad + (1 - (y - y0) / (y1 - y0)) * (size.height - 2 * pad)).toFloat()
        axes()
        val (a, b) = regression(xs, ys)
        drawLine(
            Acier.Bleu, Offset(px(x0), py(a + b * x0)), Offset(px(x1), py(a + b * x1)),
            strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
        xs.indices.forEach { i ->
            drawCircle(couleur.copy(alpha = 0.75f), 4.dp.toPx(), Offset(px(xs[i]), py(ys[i])))
        }
        drawCircle(Acier.Texte, 6.dp.toPx(), Offset(px(xs.last()), py(ys.last())))
    }
}

private fun DrawScope.axes() {
    drawLine(Acier.Piste, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
    drawLine(Acier.Piste, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
}

/** Renvoie (ordonnée à l'origine, pente). */
fun regression(xs: List<Double>, ys: List<Double>): Pair<Double, Double> {
    val mx = xs.average(); val my = ys.average()
    val num = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
    val den = xs.sumOf { (it - mx) * (it - mx) }.takeIf { it > 0 } ?: return my to 0.0
    val b = num / den
    return (my - b * mx) to b
}
