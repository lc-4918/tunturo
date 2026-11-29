package com.tunturo.app.ui.components.layermanager

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunturo.app.R
import com.tunturo.app.data.db.MbtilesSortOrder
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.CountryBounds
import com.tunturo.app.map.NewOnlineMap
import com.tunturo.app.ui.settings.ColumnScopeMarker
import com.tunturo.app.ui.settings.FieldRow
import com.tunturo.app.ui.settings.RangeBubbleValueRow
import com.tunturo.app.ui.settings.SettingsTextField
import com.tunturo.app.ui.settings.fieldBoxModifier
import com.tunturo.app.ui.settings.settingsPalette
import kotlinx.coroutines.launch
import java.text.Collator

/** Le vert de la coche d'une connexion valide : lisible sur fond clair comme sombre. */
private val CheckOkColor = Color(0xFF2E9D48)

object NewOnlineMapTags {
    const val Dialog = "new_online_map_dialog"
    const val Name = "new_online_map_name"
    const val Url = "new_online_map_url"
    const val Key = "new_online_map_key"
    const val ScopeWorld = "new_online_map_scope_world"
    const val ScopeCountry = "new_online_map_scope_country"
    const val CountrySelect = "new_online_map_country"
    const val Zoom = "new_online_map_zoom"
    const val Check = "new_online_map_check"
    const val CheckOk = "new_online_map_check_ok"
    const val CheckFailed = "new_online_map_check_failed"
    const val Save = "new_online_map_save"
}

/** Le rang d'une carte creee : apres les cartes en ligne deja la, avant les cartes hors ligne. */
internal fun nextOnlineSortOrder(providers: List<ProviderEntity>): Int =
    ((providers.filter { it.sortOrder < MbtilesSortOrder }.maxOfOrNull { it.sortOrder } ?: -1) + 1)
        .coerceAtMost(MbtilesSortOrder - 1)

/**
 * La creation d'une carte en ligne : nom, URL, cle, niveaux de zoom, et emprise - le monde, ou un pays
 * choisi dans la liste. Le pays donne le drapeau de la carte et l'emprise du recadrage.
 *
 * "Enregistrer" n'est actif qu'apres une verification reussie de la connexion, et toute modification de ce
 * qui la conditionne (URL, cle, niveaux, emprise) demande de verifier a nouveau.
 *
 * @param initialCountry l'emprise proposee d'emblee : celle de la page ouverte (Monde ou Pays).
 * @param check la verification, en parametre pour les tests (cf. NewOnlineMap.check).
 */
@Composable
internal fun NewOnlineMapDialog(
    providers: List<ProviderEntity>,
    initialCountry: Boolean,
    onSave: (ProviderEntity) -> Unit,
    onDismiss: () -> Unit,
    check: suspend (ProviderEntity) -> Boolean = { NewOnlineMap.check(it) },
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var zoom by remember { mutableStateOf(0f..19f) }
    var country by remember { mutableStateOf(initialCountry) }
    var countryCode by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var connectionValid by remember { mutableStateOf<Boolean?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val newId = remember { "user_${java.util.UUID.randomUUID()}" }

    val candidate = NewOnlineMap.build(name, url, key, zoom.start.toInt(), zoom.endInclusive.toInt(),
        country, countryCode, nextOnlineSortOrder(providers), id = newId)
    // Ce que la verification a eprouve : qu'il change, et elle ne vaut plus.
    LaunchedEffect(candidate.urlTemplate, candidate.apiKey, candidate.minZoom, candidate.maxZoom, country, countryCode) {
        connectionValid = null
    }
    val countryChosen = !country || countryCode != null
    val canCheck = NewOnlineMap.isUsableTemplate(url) && countryChosen && !checking
    val canSave = connectionValid == true && name.isNotBlank() && countryChosen

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 420.dp).testTag(NewOnlineMapTags.Dialog),
        ) {
            WithSettingsPalette {
                Column(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.layer_new_online_map), style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp))
                    Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                        with(ColumnScopeMarker) {
                            FieldRow(stringResource(R.string.settings_field_name)) {
                                Box(Modifier.testTag(NewOnlineMapTags.Name)) { SettingsTextField(name, "") { name = it } }
                            }
                            FieldRow(stringResource(R.string.settings_field_url)) {
                                Box(Modifier.testTag(NewOnlineMapTags.Url)) {
                                    SettingsTextField(url, "https://.../{z}/{x}/{y}.png") { url = it }
                                }
                            }
                            FieldRow(stringResource(R.string.settings_field_api_key)) {
                                Box(Modifier.testTag(NewOnlineMapTags.Key)) { SettingsTextField(key, "") { key = it } }
                            }
                            RangeBubbleValueRow(
                                label = stringResource(R.string.offline_config_zoom_label),
                                value = "${zoom.start.toInt()} - ${zoom.endInclusive.toInt()}",
                                range = zoom, bounds = 0f..22f, steps = 21,
                                onRange = { zoom = it }, tag = NewOnlineMapTags.Zoom,
                            )
                            FieldRow(stringResource(R.string.layer_new_map_extent)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExtentChip(stringResource(R.string.layer_scope_world), !country,
                                        Modifier.testTag(NewOnlineMapTags.ScopeWorld)) { country = false }
                                    ExtentChip(stringResource(R.string.layer_scope_country), country,
                                        Modifier.testTag(NewOnlineMapTags.ScopeCountry)) { country = true }
                                }
                            }
                            if (country) {
                                FieldRow(stringResource(R.string.layer_scope_country)) {
                                    CountrySelect(countryCode) { countryCode = it }
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            enabled = canCheck,
                            onClick = {
                                checking = true
                                connectionValid = null
                                coroutineScope.launch {
                                    val result = runCatching { check(candidate) }.getOrDefault(false)
                                    checking = false
                                    connectionValid = result
                                }
                            },
                            modifier = Modifier.testTag(NewOnlineMapTags.Check),
                        ) { Text(stringResource(R.string.action_check)) }
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            when {
                                checking -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                connectionValid == true -> Icon(Icons.Filled.CheckCircle,
                                    stringResource(R.string.layer_new_map_check_ok), tint = CheckOkColor,
                                    modifier = Modifier.size(26.dp).testTag(NewOnlineMapTags.CheckOk))
                                connectionValid == false -> Icon(Icons.Filled.Cancel,
                                    stringResource(R.string.layer_new_map_check_failed), tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(26.dp).testTag(NewOnlineMapTags.CheckFailed))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            enabled = canSave,
                            onClick = { onSave(candidate); onDismiss() },
                            modifier = Modifier.testTag(NewOnlineMapTags.Save),
                        ) { Text(stringResource(R.string.action_save)) }
                    }
                }
            }
        }
    }
}

/**
 * Une puce d'emprise. Aux couleurs du theme, comme les puces Monde / Pays du gestionnaire : la retenue en
 * primaryContainer bordee de primary, l'autre sur le fond, bordee du contour.
 */
@Composable
private fun ExtentChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Box(
        modifier.clip(shape)
            .background(if (selected) colors.primaryContainer else Color.Transparent, shape)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** Le choix du pays : son nom, dans la langue du telephone, et la liste triee de tous les pays connus. */
@Composable
private fun CountrySelect(selected: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val countries = remember {
        val collator = Collator.getInstance()
        CountryBounds.codes().map { it to CountryBounds.displayName(it) }
            .sortedWith { a, b -> collator.compare(a.second, b.second) }
    }
    val palette = settingsPalette
    Box {
        Row(
            fieldBoxModifier().clickable { open = true }.padding(start = 12.dp, end = 4.dp)
                .testTag(NewOnlineMapTags.CountrySelect),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                selected?.let { CountryBounds.displayName(it) } ?: stringResource(R.string.layer_new_map_choose_country),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected == null) palette.subtle else palette.label,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.ArrowDropDown, null, tint = palette.subtle)
            Spacer(Modifier.width(4.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            countries.forEach { (code, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { onSelect(code); open = false },
                    modifier = Modifier.testTag("new_online_map_country_$code"),
                )
            }
        }
    }
}
