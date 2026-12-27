package fr.perso.sante.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.PeseesManuelles
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val JOUR_HEURE: DateTimeFormatter
    get() = if (fr.perso.sante.ui.Langue.EN) DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK)
    else DateTimeFormatter.ofPattern("d MMM à HH:mm", Locale.FRANCE)

/** Petit bouton « + Pesée » : saisie d'un poids à la main, enregistré sur le téléphone. */
@Composable
internal fun BoutonPesee(onPesee: () -> Unit, modifier: Modifier = Modifier) {
    var ouvert by remember { mutableStateOf(false) }
    Text(
        tx("+ Pesée", "+ Weigh-in"),
        modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Acier.Bord, RoundedCornerShape(10.dp))
            .clickable { ouvert = true }.padding(horizontal = 10.dp, vertical = 5.dp),
        style = TextStyle(fontSize = 12.sp, color = Acier.Cyan),
    )
    if (ouvert) DialoguePesee(onFermer = { ouvert = false }, onPesee = onPesee)
}

@Composable
private fun DialoguePesee(onFermer: () -> Unit, onPesee: () -> Unit) {
    var texte by remember { mutableStateOf("") }
    val kg = texte.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 25.0..300.0 }
    val recentes = PeseesManuelles.TOUTES.takeLast(3).reversed()
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Acier.Carte,
        title = { Text(tx("Nouvelle pesée", "New weigh-in"), color = Acier.Texte) },
        text = {
            Column {
                OutlinedTextField(
                    value = texte,
                    onValueChange = { texte = it },
                    singleLine = true,
                    isError = texte.isNotBlank() && kg == null,
                    suffix = { Text(" kg", fontSize = 12.sp, color = Acier.Secondaire) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(fontSize = 18.sp, color = Acier.Texte),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Acier.Glace,
                        unfocusedBorderColor = Acier.Bord,
                        cursorColor = Acier.Glace,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Petit(
                    tx("Enregistrée sur le téléphone, maintenant. Elle compte comme une pesée de balance (tendance, objectif, VO2max, âge physio).", "Saved on the phone, as of now. It counts like a scale weigh-in (trend, goal, VO2max, fitness age)."),
                    taille = 11, modifier = Modifier.padding(top = 8.dp),
                )
                if (recentes.isNotEmpty()) {
                    Petit(tx("Tes dernières saisies", "Your latest entries"), taille = 11, modifier = Modifier.padding(top = 12.dp))
                    recentes.forEach { m ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Petit(
                                "${m.weightKg.fr(1)} kg · ${JOUR_HEURE.format(m.time.atZone(ZoneId.systemDefault()))}",
                                Acier.TexteDoux, Modifier.weight(1f), taille = 12,
                            )
                            Petit(
                                tx("Supprimer", "Delete"), Acier.Coeur,
                                Modifier.clickable { PeseesManuelles.supprimer(m); onPesee() }.padding(6.dp), taille = 12,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (kg != null) {
                        PeseesManuelles.ajouter(kg)
                        onPesee()
                        onFermer()
                    }
                },
                enabled = kg != null,
            ) { Text(tx("Enregistrer", "Save"), color = if (kg != null) Acier.Glace else Acier.Secondaire) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text(tx("Annuler", "Cancel"), color = Acier.Secondaire) } },
    )
}
