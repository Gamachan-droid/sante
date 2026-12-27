package fr.perso.sante.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import fr.perso.sante.MainActivity
import fr.perso.sante.R
import fr.perso.sante.data.WidgetDonnees
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.tx
import fr.perso.sante.ui.theme.Acier

private val PAS = longPreferencesKey("pas")
private val FC_REPOS = longPreferencesKey("fc_repos")
private val NUIT_MIN = longPreferencesKey("nuit_min")
private val OBJECTIF = longPreferencesKey("objectif_pas")
private val MAJ = longPreferencesKey("maj")

/** Widget « Santé » : pas du jour, FC au repos et nuit dernière, dans le style acier bleu. */
class SanteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Contenu(currentState()) }
    }
}

class SanteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SanteWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetWorker.planifier(context)
        WidgetWorker.maintenant(context)
    }
}

/** Enregistre les valeurs dans chaque widget posé sur l'écran d'accueil, puis le redessine. */
suspend fun publierWidget(context: Context, d: WidgetDonnees) {
    val ids = GlanceAppWidgetManager(context).getGlanceIds(SanteWidget::class.java)
    ids.forEach { id ->
        updateAppWidgetState(context, id) { p ->
            p[PAS] = d.pas
            if (d.fcRepos != null) p[FC_REPOS] = d.fcRepos else p.remove(FC_REPOS)
            if (d.nuitMin != null) p[NUIT_MIN] = d.nuitMin else p.remove(NUIT_MIN)
            p[OBJECTIF] = Reglages.OBJECTIF_PAS.toLong()
            p[MAJ] = System.currentTimeMillis()
        }
        SanteWidget().update(context, id)
    }
}

private fun c(couleur: Color) = ColorProvider(couleur)

@Composable
private fun Contenu(p: Preferences) {
    val pas = p[PAS]
    val objectif = p[OBJECTIF] ?: Reglages.DEFAUT_OBJECTIF_PAS.toLong()
    Row(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_fond))
            .padding(6.dp).clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniTuile(
            R.drawable.widget_tuile_vert, R.drawable.ic_w_pas, Acier.Vert,
            pas?.milliers() ?: "–", tx("pas", "steps"),
            GlanceModifier.defaultWeight().fillMaxHeight(),
            progression = pas?.let { (it.toFloat() / objectif).coerceIn(0f, 1f) },
        )
        Spacer(GlanceModifier.width(6.dp))
        MiniTuile(
            R.drawable.widget_tuile_coeur, R.drawable.ic_w_coeur, Acier.Coeur,
            p[FC_REPOS]?.toString() ?: "–", "bpm",
            GlanceModifier.defaultWeight().fillMaxHeight(),
        )
        Spacer(GlanceModifier.width(6.dp))
        MiniTuile(
            R.drawable.widget_tuile_violet, R.drawable.ic_w_lune, Acier.Violet,
            p[NUIT_MIN]?.let { "${it / 60}h${"%02d".format(it % 60)}" } ?: "–", null,
            GlanceModifier.defaultWeight().fillMaxHeight(),
        )
    }
}

/** Mini-tuile allongée : pictogramme coloré, valeur et unité sur une ligne, fond acier avec halo. */
@Composable
private fun MiniTuile(
    fond: Int,
    icone: Int,
    couleur: Color,
    valeur: String,
    unite: String?,
    modifier: GlanceModifier,
    progression: Float? = null,
) {
    Column(
        modifier.background(ImageProvider(fond)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(icone), contentDescription = null, modifier = GlanceModifier.size(15.dp))
            Spacer(GlanceModifier.width(6.dp))
            Text(valeur, style = TextStyle(color = c(Acier.Texte), fontSize = 16.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            if (unite != null) {
                Text(" $unite", style = TextStyle(color = c(Acier.Secondaire), fontSize = 10.sp), maxLines = 1)
            }
        }
        if (progression != null) {
            Spacer(GlanceModifier.height(4.dp))
            LinearProgressIndicator(
                progress = progression,
                modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                color = c(couleur),
                backgroundColor = c(Acier.Piste),
            )
        }
    }
}
