package fr.perso.sante.ui

import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/**
 * Langue de l'appli : celle du téléphone par défaut (français si le téléphone est en français,
 * anglais sinon), ou forcée dans les Réglages. Le choix est gardé dans les réglages (et donc dans la sauvegarde).
 */
object Langue {
    const val AUTO = "auto"
    const val FR = "fr"
    const val EN_CODE = "en"

    private val choix = mutableStateOf(AUTO)

    /** auto, fr ou en. */
    val CHOIX: String get() = choix.value

    /** Vrai si l'appli s'affiche en anglais. */
    val EN: Boolean
        get() = when (choix.value) {
            FR -> false
            EN_CODE -> true
            else -> Locale.getDefault().language != "fr"
        }

    /** Pour les dates et les nombres : virgule et mois en français, ou point et mois en anglais. */
    val locale: Locale get() = if (EN) Locale.UK else Locale.FRANCE

    fun appliquer(code: String) {
        choix.value = if (code == FR || code == EN_CODE) code else AUTO
    }
}

/** Le texte dans la langue de l'appli : [fr] en français, [en] en anglais. */
fun tx(fr: String, en: String): String = if (Langue.EN) en else fr
