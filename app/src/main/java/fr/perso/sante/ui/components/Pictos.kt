package fr.perso.sante.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Petits pictogrammes au trait, dessinés sur une grille 24×24 (même style que la maquette). */
enum class Picto(val chemins: List<String>) {
    JOUR(listOf("M12 4a8 8 0 1 0 0.01 0", "M12 8v4l3 2")),
    TENDANCES(listOf("M3 17l5-6 4 3 7-8")),
    CROISEES(listOf("M9 7a5 5 0 1 0 0.01 0", "M15 7a5 5 0 1 0 0.01 0")),
    SEANCES(listOf("M4 6h16", "M4 12h16", "M4 18h10")),
    SYNCHRO(listOf("M21 12a9 9 0 1 1-3-6.7L21 8", "M21 3v5h-5")),
    RETOUR(listOf("M15 6l-6 6 6 6")),
    COURSE(listOf("M14 2a2 2 0 1 0 0.01 0", "M8 21l3-6 3 2v5", "M6 12l3-4 4 1 3 4h3")),
    VELO(listOf("M5.5 13.5a3.5 3.5 0 1 0 0.01 0", "M18.5 13.5a3.5 3.5 0 1 0 0.01 0", "M5.5 17l4-8h6l3 8", "M9.5 9L8 6h3")),
    MARCHE(listOf("M13 4l-2 5 3 3-2 8", "M14 1.5a1.5 1.5 0 1 0 0.01 0")),
    MUSCU(listOf("M6 8v8", "M18 8v8", "M3 10v4", "M21 10v4", "M6 12h12")),
    COEUR(listOf("M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")),
    LUNE(listOf("M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z")),
    PAS(listOf("M8 3c1.7 0 2.5 2 2.5 4.5S9.5 12 8 12 5.5 10 5.5 7.5 6.3 3 8 3z", "M6 14.5h4v1.5a2 2 0 0 1-4 0z", "M16 7c1.7 0 2.5 2 2.5 4.5S17.5 16 16 16s-2.5-2-2.5-4.5S14.3 7 16 7z", "M14 18.5h4v.5a2 2 0 0 1-4 0z")),
    ECLAIR(listOf("M13 2L4 14h7l-1 8 9-12h-7z")),
    REPERE(listOf("M12 21s-6-5.5-6-11a6 6 0 0 1 12 0c0 5.5-6 11-6 11z", "M12 7.5a2.5 2.5 0 1 0 0.01 0")),
    BALANCE(listOf("M4 20h16l-1.5-13h-13z", "M12 12l2-2.5", "M8.5 12a3.5 3.5 0 0 1 7 0")),
    CHRONO(listOf("M12 6.5a7.5 7.5 0 1 0 0.01 0", "M12 10v4l2.5 1.5", "M10 2.5h4", "M12 2.5v4")),
    /** Volant de badminton : bouchon arrondi en bas, jupe de plumes en haut. */
    RAQUETTE(listOf("M9 17.5h6a3 3 0 0 1-6 0z", "M9 17.5L5 4.5q7-2 14 0l-4 13", "M11 17.5L10 3.6", "M13 17.5L14 3.6", "M6.8 10.5h10.4")),
    NAGE(listOf("M2 16c2 0 2-1.5 4-1.5s2 1.5 4 1.5 2-1.5 4-1.5 2 1.5 4 1.5 2-1.5 4-1.5", "M8 11l4-4 3 2")),
    OEIL(listOf("M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12z", "M12 9.5a2.5 2.5 0 1 0 0.01 0")),
    OEIL_BARRE(listOf("M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12z", "M12 9.5a2.5 2.5 0 1 0 0.01 0", "M4 4l16 16")),
    POIGNEE(listOf("M5 9h14", "M5 15h14")),
    REGLAGES(listOf("M12 9a3 3 0 1 0 0.01 0", "M12 5a7 7 0 1 0 0.01 0", "M12 2v3", "M12 19v3", "M2 12h3", "M19 12h3", "M4.9 4.9L7 7", "M17 17l2.1 2.1", "M4.9 19.1L7 17", "M17 7l2.1-2.1")),
    TROPHEE(listOf("M8 4h8v5a4 4 0 0 1-8 0z", "M8 6H5a3 3 0 0 0 3 4", "M16 6h3a3 3 0 0 1-3 4", "M12 13v4", "M8.5 20h7", "M10 17h4v3h-4z")),
    BILAN(listOf("M4 6h16v14H4z", "M4 10h16", "M8 3v4", "M16 3v4", "M8 14h3", "M8 17h6")),
    AGRANDIR(listOf("M4 9V4h5", "M20 15v5h-5", "M15 4h5v5", "M9 20H4v-5")),
    FORME(listOf("M3 12h4l2.5-6 4 12 2.5-6H21")),
    CHARGE(listOf("M5 20v-5", "M10 20v-9", "M15 20v-13", "M20 20v-7")),
    REDUIRE(listOf("M9 4v5H4", "M15 20v-5h5", "M20 9h-5V4", "M4 15h5v5")),
    FLAMME(listOf("M12 3c1 3 5 5.5 5 10a5 5 0 0 1-10 0c0-2.5 1.5-4 2.5-5 0 2 1 3 2 3.5C11 9 11 6 12 3z")),
    POUMONS(listOf("M12 4v7", "M12 11l-3 2", "M12 11l3 2", "M9 7.5C6 7.5 4 12 4 16.5c0 2 1.5 3 3 2.5l2.5-1V10", "M15 7.5c3 0 5 4.5 5 9 0 2-1.5 3-3 2.5l-2.5-1V10")),
    VFC(listOf("M2 12h3l2-5 3 10 2-5h2", "M17 8v8", "M21 8v8", "M17 12h4")),
    CRAYON(listOf("M4 20l4-1 11-11-3-3L5 16z", "M14 6l3 3")),
    THERMO(listOf("M10 4a2 2 0 0 1 4 0v10a4 4 0 1 1-4 0z", "M12 9v7")),
}

@Composable
fun Icone(picto: Picto, couleur: Color, taille: Dp = 20.dp, modifier: Modifier = Modifier) {
    val chemins = remember(picto) { picto.chemins.map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier.size(taille)) {
        val s = size.width / 24f
        scale(s, s, pivot = Offset.Zero) {
            chemins.forEach {
                drawPath(it, couleur, style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
