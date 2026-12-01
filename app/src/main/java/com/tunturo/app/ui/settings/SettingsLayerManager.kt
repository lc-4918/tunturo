package com.tunturo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tunturo.app.R
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.ui.components.layermanager.LayerPanelBounds

/** Les etiquettes de test du groupe "Gestionnaire de couches". */
internal object LayerManagerSettingsTags {
    const val Opacity = "layer_panel_opacity"
    const val MainWidth = "layer_panel_main_width"
    const val CatalogWidth = "layer_panel_catalog_width"
}

/**
 * Le groupe "Gestionnaire de couches" de l'onglet Parcours : l'opacite du panneau, puis ses deux largeurs -
 * celle de la page principale et celle des pages de cartes - sur une meme ligne, chacune dans sa bulle.
 * Ils se reglaient dans l'en-tete du panneau ; ils se posent une fois et n'ont plus a l'encombrer.
 */
@Composable
internal fun LayerManagerSettingsGroup(cur: SettingsEntity, vm: SettingsViewModel) {
    val opacities = LayerPanelBounds.OpacityPct
    val widths = LayerPanelBounds.WidthPct
    SectionTitle(stringResource(R.string.settings_section_layer_manager))
    SettingsCard {
        BubbleValueRow(
            stringResource(R.string.settings_label_panel_opacity), "${cur.basemapControlOpacityPct} %",
            fractionOf(cur.basemapControlOpacityPct, opacities.first, opacities.last),
            { vm.save(cur.copy(basemapControlOpacityPct = valueOf(it, opacities.first, opacities.last))) },
            tag = LayerManagerSettingsTags.Opacity,
        )
        RowDivider()
        SetRow(stringResource(R.string.settings_label_panel_width)) {
            Column(horizontalAlignment = Alignment.End) {
                WidthValue(
                    caption = stringResource(R.string.settings_layer_width_main_short),
                    bubbleLabel = stringResource(R.string.settings_layer_width_main),
                    valuePct = cur.basemapControlWidthPct, widths = widths, tag = LayerManagerSettingsTags.MainWidth,
                ) { vm.save(cur.copy(basemapControlWidthPct = it)) }
                WidthValue(
                    caption = stringResource(R.string.settings_layer_width_catalog_short),
                    bubbleLabel = stringResource(R.string.settings_layer_width_catalog),
                    valuePct = cur.layerCatalogWidthPct, widths = widths, tag = LayerManagerSettingsTags.CatalogWidth,
                ) { vm.save(cur.copy(layerCatalogWidthPct = it)) }
            }
        }
    }
}

/** Une des deux largeurs : sa page en petit, puis sa valeur, qui ouvre sa bulle. */
@Composable
private fun WidthValue(
    caption: String, bubbleLabel: String, valuePct: Int, widths: IntRange, tag: String,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(caption, style = MaterialTheme.typography.bodySmall, color = settingsPalette.subtle)
        BubbleValue(
            bubbleLabel, "$valuePct %", fractionOf(valuePct, widths.first, widths.last),
            { onChange(valueOf(it, widths.first, widths.last)) }, tag = tag,
        )
    }
}
