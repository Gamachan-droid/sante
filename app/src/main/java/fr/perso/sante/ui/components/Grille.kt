package fr.perso.sante.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import kotlin.math.roundToInt

/**
 * Une tuile d'écran.
 * [large] : prend toute la largeur ; sinon elle se range à côté d'une autre petite tuile.
 * [compacte] : apparence dédiée quand une grande tuile est passée en petite.
 * [contenu] reçoit le Modifier de taille à appliquer à sa Carte.
 */
class TuileDef(
    val id: String,
    val nom: String,
    val picto: Picto,
    val couleur: Color,
    val large: Boolean,
    val compacte: (@Composable (Modifier) -> Unit)? = null,
    val contenu: @Composable (Modifier) -> Unit,
) {
    fun avecTaille(grande: Boolean) = TuileDef(id, nom, picto, couleur, grande, compacte, contenu)

    /** Ce qu'on affiche en petit : la version compacte si elle existe. */
    val petit: @Composable (Modifier) -> Unit get() = compacte ?: contenu
}

/** Ordre et tuiles masquées, enregistrés sur le téléphone uniquement. */
private class Disposition(context: Context) {
    private val prefs = context.getSharedPreferences("disposition_tuiles", Context.MODE_PRIVATE)

    fun ordre(ecran: String): List<String> =
        prefs.getString("${ecran}_ordre", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

    fun masques(ecran: String): Set<String> = prefs.getStringSet("${ecran}_masques", emptySet())?.toSet() ?: emptySet()

    /** Tuiles dont la taille a été changée (grande devenue petite, ou l'inverse). */
    fun inverses(ecran: String): Set<String> = prefs.getStringSet("${ecran}_tailles", emptySet())?.toSet() ?: emptySet()

    fun enregistrer(ecran: String, ordre: List<String>, masques: Set<String>, inverses: Set<String>) {
        prefs.edit()
            .putString("${ecran}_ordre", ordre.joinToString(","))
            .putStringSet("${ecran}_masques", masques)
            .putStringSet("${ecran}_tailles", inverses)
            .apply()
    }
}

/**
 * Ordre enregistré, complété par les tuiles nouvelles (ajoutées dans une version plus récente) :
 * chacune est insérée à sa place par défaut.
 */
private fun fusion(enregistre: List<String>, toutes: List<String>): List<String> {
    val res = enregistre.filter { it in toutes }.toMutableList()
    if (res.isEmpty()) return toutes
    toutes.forEachIndexed { i, id -> if (id !in res) res.add(minOf(i, res.size), id) }
    return res
}

/** Regroupe les petites tuiles deux par deux ; une grande tuile occupe sa ligne seule. */
private fun lignes(tuiles: List<TuileDef>): List<List<TuileDef>> {
    val res = mutableListOf<List<TuileDef>>()
    var i = 0
    while (i < tuiles.size) {
        val t = tuiles[i]
        if (!t.large && i + 1 < tuiles.size && !tuiles[i + 1].large) {
            res += listOf(t, tuiles[i + 1]); i += 2
        } else {
            res += listOf(t); i += 1
        }
    }
    return res
}

/**
 * Affiche les tuiles d'un écran dans l'ordre choisi.
 * Appui long sur une tuile : mode Organiser (glisser pour déplacer, œil pour masquer).
 */
@Composable
fun GrilleTuiles(ecran: String, tuiles: List<TuileDef>) {
    val context = LocalContext.current
    val store = remember { Disposition(context) }
    val ids = tuiles.map { it.id }
    var ordre by remember(ecran, ids) { mutableStateOf(fusion(store.ordre(ecran), ids)) }
    var masques by remember(ecran, ids) { mutableStateOf(store.masques(ecran)) }
    var inverses by remember(ecran, ids) { mutableStateOf(store.inverses(ecran)) }
    var edition by remember { mutableStateOf(false) }
    val parId = tuiles.associate { t -> t.id to if (t.id in inverses) t.avecTaille(!t.large) else t }
    val haptique = LocalHapticFeedback.current

    fun terminer() {
        edition = false
        store.enregistrer(ecran, ordre, masques, inverses)
    }
    BackHandler(enabled = edition) { terminer() }

    if (edition) {
        EditionTuiles(
            ordre = ordre,
            parId = parId,
            masques = masques,
            onOrdre = { ordre = it },
            onMasque = { id -> masques = if (id in masques) masques - id else masques + id },
            onTaille = { id -> inverses = if (id in inverses) inverses - id else inverses + id },
            onTerminer = ::terminer,
        )
        return
    }

    val visibles = ordre.mapNotNull { parId[it] }.filter { it.id !in masques }
    val ouvrir = {
        haptique.performHapticFeedback(HapticFeedbackType.LongPress)
        edition = true
    }
    if (visibles.isEmpty()) {
        Carte(onClick = ouvrir) { Petit(tx("Toutes les tuiles sont masquées. Touche ici pour en réafficher.", "All tiles are hidden. Tap here to show them again.")) }
    }
    lignes(visibles).forEach { ligne ->
        val seule = ligne.singleOrNull()
        if (seule != null && seule.large) {
            Box(Modifier.fillMaxWidth().appuiLong(ouvrir)) { seule.contenu(Modifier) }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ligne.forEach { t ->
                    Box(Modifier.weight(1f).fillMaxHeight().appuiLong(ouvrir)) { t.petit(Modifier.fillMaxHeight()) }
                }
                if (ligne.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Détecte un appui long sans gêner le clic ni le défilement :
 * si le doigt bouge avant le délai, ce n'est pas un appui long.
 */
private fun Modifier.appuiLong(onLong: () -> Unit): Modifier = pointerInput(Unit) {
    val delai = viewConfiguration.longPressTimeoutMillis
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val fini = withTimeoutOrNull(delai) {
            var arret = false
            while (!arret) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val c = ev.changes.firstOrNull { it.id == down.id }
                if (c == null || !c.pressed || (c.position - down.position).getDistance() > slop) arret = true
            }
            true
        }
        if (fini == null) {
            onLong()
            // On absorbe la suite du geste pour que la tuile ne s'ouvre pas en plus.
            var relache = false
            while (!relache) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                ev.changes.forEach { it.consume() }
                relache = ev.changes.none { it.pressed }
            }
        }
    }
}

// ---------------------------------------------------------------- Mode Organiser

@Composable
private fun EditionTuiles(
    ordre: List<String>,
    parId: Map<String, TuileDef>,
    masques: Set<String>,
    onOrdre: (List<String>) -> Unit,
    onMasque: (String) -> Unit,
    onTaille: (String) -> Unit,
    onTerminer: () -> Unit,
) {
    val hauteur = 64.dp
    val ecart = 10.dp
    val pasPx = with(LocalDensity.current) { (hauteur + ecart).toPx() }
    val ordreActuel by rememberUpdatedState(ordre)
    val changerOrdre by rememberUpdatedState(onOrdre)
    var glisse by remember { mutableStateOf<String?>(null) }
    var decalage by remember { mutableFloatStateOf(0f) }

    val transition = rememberInfiniteTransition(label = "tremble")
    val angle by transition.animateFloat(
        initialValue = -0.6f, targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(150), RepeatMode.Reverse), label = "angle",
    )

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Etiquette(tx("Organiser", "Arrange"), couleur = Acier.Glace)
            Petit(tx("≡ déplacer · ⤢ taille · œil masquer", "≡ move · ⤢ size · eye hide"), taille = 12)
        }
        Button(
            onClick = onTerminer,
            colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
        ) { Text(tx("Terminé", "Done"), fontSize = 14.sp) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(ecart)) {
        ordre.mapNotNull { parId[it] }.forEach { t ->
            key(t.id) {
                val enCours = glisse == t.id
                val masque = t.id in masques
                Carte(
                    Modifier.height(hauteur).zIndex(if (enCours) 1f else 0f).graphicsLayer {
                        translationY = if (enCours) decalage else 0f
                        rotationZ = if (enCours) 0f else angle
                        val s = if (enCours) 1.03f else 1f
                        scaleX = s; scaleY = s
                        alpha = if (masque) 0.55f else 1f
                    },
                    accent = t.couleur,
                    padding = 0.dp,
                    rayon = 16.dp,
                ) {
                    Row(Modifier.fillMaxSize().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icone(t.picto, t.couleur, 20.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.nom, style = TextStyle(fontSize = 15.sp, color = if (masque) Acier.Secondaire else Acier.Texte))
                            Petit(if (masque) tx("masquée", "hidden") else if (t.large) tx("grande tuile", "large tile") else tx("petite tuile", "small tile"), taille = 11)
                        }
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { onTaille(t.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icone(if (t.large) Picto.REDUIRE else Picto.AGRANDIR, Acier.TexteDoux, 18.dp)
                        }
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { onMasque(t.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icone(if (masque) Picto.OEIL_BARRE else Picto.OEIL, if (masque) Acier.Secondaire else Acier.TexteDoux, 20.dp)
                        }
                        Box(
                            Modifier.size(52.dp).pointerInput(t.id) {
                                detectDragGestures(
                                    onDragStart = { glisse = t.id; decalage = 0f },
                                    onDragEnd = { glisse = null; decalage = 0f },
                                    onDragCancel = { glisse = null; decalage = 0f },
                                    onDrag = { change, delta ->
                                        change.consume()
                                        decalage += delta.y
                                        val liste = ordreActuel
                                        val idx = liste.indexOf(t.id)
                                        val cible = (idx + (decalage / pasPx).roundToInt()).coerceIn(0, liste.lastIndex)
                                        if (cible != idx && idx >= 0) {
                                            val m = liste.toMutableList()
                                            m.add(cible, m.removeAt(idx))
                                            changerOrdre(m)
                                            decalage -= (cible - idx) * pasPx
                                        }
                                    },
                                )
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icone(Picto.POIGNEE, Acier.TexteDoux, 22.dp)
                        }
                    }
                }
            }
        }
    }
}
