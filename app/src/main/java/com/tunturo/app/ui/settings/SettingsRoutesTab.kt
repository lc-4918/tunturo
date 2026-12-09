package com.tunturo.app.ui.settings

import com.tunturo.app.domain.geo.ProfileScale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.ui.profile.SlopeLegend
import com.tunturo.app.ui.profile.SlopeRamp
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.data.db.routePrefs
import com.tunturo.app.data.db.routeUrl
import com.tunturo.app.data.db.withRoutePrefs
import com.tunturo.app.data.db.withDefaultRoutePrefs
import com.tunturo.app.data.db.withRouteUrl
import com.tunturo.app.domain.model.GroupCheck
import com.tunturo.app.domain.model.HillPref
import com.tunturo.app.domain.model.PlannerHistory
import com.tunturo.app.domain.model.PoiCategory
import com.tunturo.app.domain.model.PoiFilters
import com.tunturo.app.domain.model.PoiGroup
import com.tunturo.app.domain.model.RouteEngine
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.domain.model.SurfacePref
import com.tunturo.app.domain.model.WayPref
import com.tunturo.app.elevation.IgnElevation
import com.tunturo.app.elevation.OpenTopo
import com.tunturo.app.geocode.Photon
import com.tunturo.app.poi.Overpass
import com.tunturo.app.routing.Router
import com.tunturo.app.ui.poi.poiCategoryLabel
import com.tunturo.app.update.ReleaseInfo
import com.tunturo.app.update.UpdateCheck
import com.tunturo.app.update.UpdateFlow
import com.tunturo.app.update.UpdateManager
import kotlinx.coroutines.launch

/**
 * L'onglet Trajets : profil altimetrique, moteurs d'itineraire, points d'interet, mises a jour.
 *
 * Les libelles des enumerations de trace - discipline, voie, relief, revetement - sont ici et non dans le
 * domaine : ce sont des textes d'interface, traduits, et le domaine ne connait pas les ressources.
 */

/**
 * Onglet "Itineraires" : comment le calcul se fait, non ce qui s'affiche.
 *
 * Discipline et preferences de trace en tete, moteur et services en queue : les premieres se rouvrent a
 * chaque sortie, les seconds se reglent une fois pour toutes et se laissent oublier. Le geocodage figure
 * parmi les services bien qu'il ne soit pas du calcul d'itineraire : chercher un lieu est le premier geste
 * de la planification, et les deux URL se reglent ensemble. Les interrupteurs qui montrent leurs boutons
 * sur la carte, eux, restent dans l'onglet "Carte".
 */
/**
 * Onglet "Parcours" : comment le calcul d'itineraire se fait - preferences de trace, coloration, moteur et
 * services -, puis l'opacite et les largeurs du gestionnaire de couches. Tout y est reglage expert : la
 * discipline par defaut et l'itineraire hors ligne sont passes sous l'interrupteur du calcul d'itineraire
 * (onglet Carte), le profil dans sa rubrique de l'onglet Carte. Hors mode expert, l'onglet n'est donc pas
 * montre (cf. SettingsScreen).
 */
@Composable internal fun RoutesTab(cur: SettingsEntity, vm: SettingsViewModel) {
    /*
     * Ce que le calcul doit privilégier - et qu'il ignorait jusqu'ici, d'où cette rubrique : sans elle, un
     * VTC part sur la départementale quand la voie verte longe la même vallée.
     *
     * Discipline par discipline, et non un réglage unique : on ne demande pas la même chose à un vélo de
     * route qu'à un VTT, et la mesure l'a confirmé - accepter les chemins fait gagner au VTT, et fait
     * perdre au vélo de route, qu'un long détour éloigne alors des voies vertes qu'il aurait prises.
     *
     * La discipline réglée ici n'est PAS celle du dessus : celle du dessus est le défaut du planificateur,
     * celle-ci désigne le jeu de préférences qu'on modifie. On peut donc régler le VTT sans rouler en VTT.
     * Elle s'ouvre néanmoins sur la discipline par défaut, la plus probable, et la suit si on la change.
     */
    // Une ligne a accordeon et non plus une rubrique : on la deplie pour une discipline, on la replie.
    if (cur.expertMode) {
        Spacer(Modifier.height(14.dp))
        var tuned by remember(cur.routingProfile) { mutableStateOf(RoutingProfile.of(cur.routingProfile)) }
        SettingsCard {
            AccordionLine(stringResource(R.string.settings_line_route_prefs)) {
                RoutingProfilePicker(tuned) { tuned = it }
                RowDivider()
                val prefs = cur.routePrefs(tuned)
                PickRow(stringResource(R.string.settings_label_route_ways), prefs.ways,
                    WayPref.entries, optionLabel = { wayPrefLabel(it) }) {
                    vm.save(cur.withRoutePrefs(tuned, prefs.copy(ways = it)))
                }
                RowDivider()
                PickRow(stringResource(R.string.settings_label_route_hills), prefs.hills,
                    HillPref.entries, optionLabel = { hillPrefLabel(it) }) {
                    vm.save(cur.withRoutePrefs(tuned, prefs.copy(hills = it)))
                }
                RowDivider()
                PickRow(stringResource(R.string.settings_label_route_surface), prefs.surface,
                    SurfacePref.entries, optionLabel = { surfacePrefLabel(it) }) {
                    vm.save(cur.withRoutePrefs(tuned, prefs.copy(surface = it)))
                }
                // Les cinq disciplines ensemble : une preference retouchee pour l'une se retrouve
                // rarement seule, et l'on revient au point de depart d'un seul geste.
                CardAction(stringResource(R.string.action_reset_defaults)) {
                    vm.save(cur.withDefaultRoutePrefs())
                }
            }
        }
    }

    // La coloration par pente de l'itineraire est passee sous le calcul d'itineraire, onglet Carte.

    /*
     * Moteur d'itineraire et services techniques, en fin de liste : ce sont des reglages qu'on pose une
     * fois puis qu'on oublie, a la difference de la discipline et des preferences de trace, ajustees a
     * chaque sortie. Le moteur juste avant les services, puisque c'est lui qui decide QUELLE des deux
     * adresses en dessous est la sienne.
     */
    if (cur.expertMode) {
        SectionTitle(
            stringResource(R.string.settings_section_route_engine),
            info = stringResource(R.string.settings_route_engine_hint),
        )
        SettingsCard {
            SegChips(RouteEngine.entries.map { it.key to routeEngineLabel(it) }, cur.routeEngine) {
                vm.save(cur.copy(routeEngine = it))
            }
        }
    }

    if (cur.expertMode) {
        SectionTitle(
            stringResource(R.string.settings_section_services),
            info = stringResource(R.string.settings_services_hint),
        )
        SettingsCard {
            FieldRow(stringResource(R.string.settings_section_geocoding_service)) {
                SettingsTextField(cur.geocodingUrl, Photon.DEFAULT_URL) { vm.save(cur.copy(geocodingUrl = it.trim())) }
            }
            RowDivider()
            /*
             * L'instance Overpass, aupres du geocodeur et du moteur d'itineraire : c'est le troisieme service
             * tiers que l'application interroge, et le seul qui n'etait pas reglable.
             *
             * Ce n'est pas un raffinement : releve sur cinq tentatives identiques, l'instance publique a rendu
             * deux 504 et trois reponses, entre 1,6 et 9,3 s. Une instance de repli est la seule parade a la
             * disposition de l'utilisateur quand celle-ci sature.
             */
            if (cur.poiEnabled) {
                FieldRow(stringResource(R.string.settings_section_poi_osm_service)) {
                    SettingsTextField(cur.poiOsmUrl, Overpass.DEFAULT_URL) {
                        vm.save(cur.copy(poiOsmUrl = it.trim()))
                    }
                }
                RowDivider()
            }
            FieldRow(stringResource(R.string.settings_section_routing_service)) {
                // Le champ ENTIER suit le moteur retenu, valeur et gabarit : chaque moteur garde son adresse,
                // si bien que basculer pour comparer ne fait pas perdre celle de l'autre - et qu'on n'envoie
                // jamais la requete d'un moteur au serveur du voisin, faute qui echouerait en silence.
                val moteur = RouteEngine.of(cur.routeEngine)
                SettingsTextField(cur.routeUrl(moteur), Router.defaultUrlOf(moteur)) {
                    vm.save(cur.withRouteUrl(moteur, it.trim()))
                }
            }
        }
    }
    // L'opacite et les largeurs du gestionnaire de couches, sorties de l'en-tete du panneau.
    if (cur.expertMode) LayerManagerSettingsGroup(cur, vm)
}

/**
 * Reglages d'apparence du profil altimetrique, communs au profil d'une trace et a celui d'un itineraire
 * planifie. Composable a part, et non un onglet : ils tiennent desormais a la fin de l'onglet "Carte",
 * l'onglet qu'ils occupaient etant rendu au calcul d'itineraire.
 */
@Composable internal fun ProfileSettings(cur: SettingsEntity, vm: SettingsViewModel) {
    SettingsCard {
        SwitchLine(stringResource(R.string.settings_profile_grid), cur.profileGrid) { vm.save(cur.copy(profileGrid = it)) }
        // Ni coloration par pente ni largeur des classes ici : l'aire d'un profil se colorie des que sa
        // couche l'est (menu de la couche), et les classes gardent leur largeur par defaut
        // (SlopeRamp.DefaultClassTenths). Les colonnes profileSlope et slopeClassTenths ne sont plus lues.
        RowDivider()
        AccordionLine(stringResource(R.string.settings_section_title_line_info)) {
            // Un interrupteur par info, comme les champs du tableau de bord : on en allume autant qu'on veut.
            // Les noms ENTIERS, ceux des bulles du profil, et non les abreviations des colonnes.
            InfoSwitchRows(
                listOf(
                    "dist" to stringResource(R.string.info_name_distance),
                    "asc" to stringResource(R.string.info_name_ascent),
                    "desc" to stringResource(R.string.info_name_descent),
                    "dur" to stringResource(R.string.info_name_duration),
                    "min" to stringResource(R.string.info_name_alt_min),
                    "max" to stringResource(R.string.info_name_alt_max),
                ),
                cur.titleInfos,
            ) { vm.save(cur.copy(titleInfos = it)) }
        }
        RowDivider()
        AccordionLine(stringResource(R.string.settings_label_current_point)) {
            InfoSwitchRows(
                listOf("dist" to stringResource(R.string.chip_distance), "ele" to stringResource(R.string.chip_altitude),
                    "slope" to stringResource(R.string.chip_slope), "time" to stringResource(R.string.chip_time)),
                cur.cursorInfos,
            ) { vm.save(cur.copy(cursorInfos = it)) }
        }
        RowDivider()
        AccordionLine(stringResource(R.string.settings_section_font_sizes)) {
            FontSizeLine(stringResource(R.string.font_axes), cur.profAxisFont, 7, 28, tag = "profile_axis_font",
                bold = cur.profAxisBold, onBold = { vm.save(cur.copy(profAxisBold = it)) }) { vm.save(cur.copy(profAxisFont = it)) }
            RowDivider()
            FontSizeLine(stringResource(R.string.font_title), cur.profTitleFont, 7, 28, tag = "profile_title_font",
                bold = cur.profTitleBold, onBold = { vm.save(cur.copy(profTitleBold = it)) }) { vm.save(cur.copy(profTitleFont = it)) }
            RowDivider()
            FontSizeLine(stringResource(R.string.font_title_bar_info), cur.profBarFont, 7, 28, tag = "profile_bar_font",
                bold = cur.profBarBold, onBold = { vm.save(cur.copy(profBarBold = it)) }) { vm.save(cur.copy(profBarFont = it)) }
            RowDivider()
            FontSizeLine(stringResource(R.string.settings_profile_slope_legend), cur.profLegendFont, 7, 28, tag = "profile_legend_font",
                bold = cur.profLegendBold, onBold = { vm.save(cur.copy(profLegendBold = it)) }) { vm.save(cur.copy(profLegendFont = it)) }
            RowDivider()
            FontSizeLine(stringResource(R.string.font_cursor_point), cur.profCursorFont, 7, 28, tag = "profile_cursor_font",
                bold = cur.profCursorBold, onBold = { vm.save(cur.copy(profCursorBold = it)) }) { vm.save(cur.copy(profCursorFont = it)) }
            CardAction(stringResource(R.string.action_reset_defaults)) {
                vm.save(cur.copy(
                    profAxisFont = 9, profAxisBold = false,
                    profTitleFont = 16, profTitleBold = true,
                    profBarFont = 11, profBarBold = false,
                    profLegendFont = 9, profLegendBold = false,
                    profCursorFont = 11, profCursorBold = false,
                ))
            }
        }
        RowDivider()
        // Le lissage et l'echelle verticale : comment le profil se CALCULE, venus de l'onglet Trajets. Leur
        // bonne valeur ne se devine pas a l'oeil, et leurs defauts conviennent a qui ne les cherche pas.
        AccordionLine(stringResource(R.string.settings_section_profile_calc)) {
            // Valeurs autorisees : 1 m, puis pas de 5 jusqu'a 100 m (souvent ~1 point GPS tous les 80 m). Non
            // equidistantes (1->5) : le curseur parcourt un index et rend la valeur, plutot qu'une plage
            // continue. Un reglage existant hors liste est ramene a la valeur la plus proche.
            val smoothing = remember { listOf(1) + (5..100 step 5).toList() }
            val smoothingIdx = smoothing.indexOf(cur.profileSmoothingM).let { exact ->
                if (exact >= 0) exact
                else smoothing.indices.minByOrNull { kotlin.math.abs(smoothing[it] - cur.profileSmoothingM) } ?: 0
            }
            BubbleValueRow(
                stringResource(R.string.settings_label_smoothing), "${cur.profileSmoothingM} m",
                fractionOf(smoothingIdx, 0, smoothing.lastIndex), steps = smoothing.size - 2,
                onFraction = { vm.save(cur.copy(profileSmoothingM = smoothing[valueOf(it, 0, smoothing.lastIndex)])) },
                info = stringResource(R.string.settings_profile_smoothing_hint),
                tag = "profile_smoothing",
            )
            RowDivider()
            // Echelle verticale : Auto (0 = remplit la hauteur) ou "1 cm = N m" (metres d'altitude par cm
            // physique). Bornes choisies d'apres la hauteur du graphe (~1,6 cm). Valeurs non equidistantes,
            // donc curseur indexe, comme le lissage.
            /*
             * L'echelle verticale, en deux lignes : le REGIME, puis sa valeur.
             *
             * Les deux ne repondent pas a la meme question (cf. ProfileScale) : remplir la hauteur sans
             * dresser une pente douce en muraille, ou comparer des AMPLITUDES a la regle.
             *
             * Un troisieme regime, l'exageration fixe, a ete retire : il ne donnait un dessin lisible pour
             * aucune valeur sur la hauteur d'un telephone (cf. ProfileScale).
             */
            val vertical = remember(cur.profileVerticalScale) { ProfileScale.parse(cur.profileVerticalScale) }
            PickRow(
                stringResource(R.string.settings_label_vertical_scale), vertical.mode,
                ProfileScale.Mode.entries,
                optionLabel = { verticalModeLabel(it) },
                info = stringResource(R.string.settings_vertical_scale_hint),
            ) { mode ->
                val v = when (mode) {
                    ProfileScale.Mode.CAP -> ProfileScale.Vertical(mode, ProfileScale.DEFAULT_CAP)
                    ProfileScale.Mode.M_PER_CM -> ProfileScale.DEFAULT
                }
                vm.save(cur.copy(profileVerticalScale = ProfileScale.store(v)))
            }
            if (vertical.mode != ProfileScale.Mode.CAP) {
                RowDivider()
                val crans = VerticalScaleSteps
                val cran = crans.indexOf(vertical.value.toInt())
                    .let { if (it >= 0) it else crans.indices.minBy { i -> kotlin.math.abs(crans[i] - vertical.value) } }
                BubbleValueRow(
                    stringResource(R.string.settings_label_vertical_scale_value),
                    stringResource(R.string.settings_vertical_scale_value, vertical.value.toInt()),
                    fractionOf(cran, 0, crans.lastIndex), steps = crans.size - 2,
                    onFraction = {
                        val v = crans[valueOf(it, 0, crans.lastIndex)].toDouble()
                        vm.save(cur.copy(profileVerticalScale = ProfileScale.store(vertical.copy(value = v))))
                    },
                    tag = "profile_vertical_scale",
                )
            }
            // Ne remet a zero que les DEUX reglages ci-dessus, les seuls dont la bonne valeur ne se devine pas
            // a l'oeil : un lissage ou une echelle mal regles se remarquent longtemps apres, sur une autre
            // trace. Les autres reglages du profil se jugent immediatement et se defont seuls.
            CardAction(stringResource(R.string.action_reset_defaults)) {
                vm.save(cur.copy(
                    profileSmoothingM = 5,
                    profileVerticalScale = ProfileScale.store(ProfileScale.DEFAULT),
                ))
            }
        }
        RowDivider()
        // L'altimetrie manquante, completee a l'import : la matiere du profil, venue de l'onglet Trajets. Les
        // adresses des services ne s'ouvrent qu'une fois le completement demande.
        AccordionLine(stringResource(R.string.settings_section_elevation_fill)) {
            SwitchLine(
                stringResource(R.string.settings_label_fill_elevation), cur.fillMissingElevation,
                info = stringResource(R.string.settings_fill_elevation_hint),
            ) { vm.save(cur.copy(fillMissingElevation = it)) }
            // Les adresses des services : mode expert seulement. Le completement se demande d'un interrupteur,
            // et ses serveurs par defaut conviennent a qui ne les a jamais regardes.
            if (cur.fillMissingElevation) {
                RowDivider()
                FieldRow(stringResource(R.string.settings_label_elevation_france)) {
                    SettingsTextField(cur.elevationIgnUrl, IgnElevation.DEFAULT_URL) {
                        vm.save(cur.copy(elevationIgnUrl = it.trim()))
                    }
                }
                RowDivider()
                FieldRow(stringResource(R.string.settings_label_elevation_world)) {
                    SettingsTextField(cur.elevationWorldUrl, OpenTopo.DEFAULT_URL) {
                        vm.save(cur.copy(elevationWorldUrl = it.trim()))
                    }
                }
                RowDivider()
                FieldRow(stringResource(R.string.settings_label_elevation_world_key)) {
                    SettingsTextField(cur.elevationWorldKey, OpenTopo.DEFAULT_KEY) {
                        vm.save(cur.copy(elevationWorldKey = it.trim()))
                    }
                }
                Hint(stringResource(R.string.settings_services_hint))
            }
        }
    }
}

/**
 * Reglage "Mises a jour" : mode Auto/Manuel, et en Manuel seulement le bouton de verification immediate.
 *
 * **Le bouton est SOUS la ligne, aligne a droite**, et non au bout de celle-ci. Il y etait, et la ligne
 * n'en voulait pas : son contenu de fin partage sa largeur avec le libelle, qui a le poids. Une troisieme
 * commande comprimait donc "Mises a jour" jusqu'a le faire disparaitre, et la ligne enflait en hauteur
 * pour loger le texte replie - un grand vide au-dessus de trois commandes sans intitule.
 *
 * En build debug, la verification est inoperante (cf. UpdateManager.isSupported) : on le dit plutot que de
 * laisser un bouton qui ne repondrait jamais rien.
 */
@Composable internal fun ColumnScopeMarker.UpdatesRow(cur: SettingsEntity, vm: SettingsViewModel) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<ReleaseInfo?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val upToDate = stringResource(R.string.update_none_available)
    val failed = stringResource(R.string.update_check_failed)

    // Un select plutot que deux puces : deux choix exclusifs, dont on ne lit que celui en cours.
    PickRow(
        stringResource(R.string.settings_label_updates),
        if (cur.updateCheckMode == "manual") "manual" else "auto", listOf("auto", "manual"),
        optionLabel = { stringResource(if (it == "manual") R.string.update_mode_manual else R.string.update_mode_auto) },
    ) { vm.save(cur.copy(updateCheckMode = it)) }
    if (UpdateManager.isSupported && cur.updateCheckMode == "manual") {
        RowTrailingBelow {
            if (checking) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                InlineButton(stringResource(R.string.update_action_check)) {
                    checking = true; message = null
                    scope.launch {
                        when (val r = UpdateManager.check()) {
                            is UpdateCheck.Available -> found = r.release
                            UpdateCheck.UpToDate -> message = upToDate
                            UpdateCheck.Failed -> message = failed
                        }
                        checking = false
                    }
                }
            }
        }
    }
    // En build debug, la verification est inoperante (cf. UpdateManager.isSupported) : on le dit plutot
    // que de laisser un bouton qui ne repondrait jamais rien.
    if (!UpdateManager.isSupported) Hint(stringResource(R.string.update_unsupported_debug))
    message?.let { Hint(it) }
    UpdateFlow(release = found, onDone = { found = null })
}

/** Choix de la discipline : les cinq icônes en ligne, la retenue en pastille pleine. Un select déroulant
 *  aurait caché quatre choix sur cinq derrière un tap, pour un réglage qu'on change au gré de la sortie. */
/** Ligne des disciplines. Partagee avec le planificateur, qui doit offrir exactement le meme choix, dans
 *  la meme forme : c'est le meme reglage, une fois par defaut et une fois pour le trajet en cours. */
@Composable internal fun RoutingProfilePicker(current: RoutingProfile, onSelect: (RoutingProfile) -> Unit) {
    // Marge egale sur les quatre cotes, et non un simple decalage vers le bas : la rangee se pose ainsi au
    // milieu de la carte qui la porte, sans blanc en trop au-dessus de la pastille retenue, et les
    // disciplines des extremites detachent leurs quatre angles arrondis comme celles du milieu - collees au
    // bord, leurs deux angles exterieurs disparaissaient dans l'arrondi de la carte.
    Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        RoutingProfile.entries.forEach { p ->
            val selected = p == current
            val label = routingProfileLabel(p)
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    // Aplat d'accent translucide plutot que le couple primary/onPrimary : `onPrimary`
                    // appartient au jeu par defaut de Material, que l'application ne redefinit pas - il
                    // est violet. Le meme bleu, pose a 18 %, dit "retenu" dans les deux themes.
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(p) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(routingProfileIcon(p), label, modifier = Modifier.size(24.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                    textAlign = TextAlign.Center,
                    color = if (selected) MaterialTheme.colorScheme.primary else LocalContentColor.current)
            }
        }
    }
}

/**
 * Libellé COURT d'une discipline, pour le sélecteur de la bande d'itinéraire : il y partage sa ligne avec
 * trois boutons. Seul le vélo de route en a un à lui ("Route") ; les autres sont déjà brefs.
 */
@Composable fun routingProfileShortLabel(p: RoutingProfile): String =
    if (p == RoutingProfile.ROAD_BIKE) stringResource(R.string.profile_road_short) else routingProfileLabel(p)

/**
 * Le menu des cinq disciplines, chacune avec son icone, la retenue en aplat et cochee. Partage par la
 * pastille du planificateur et la ligne de la discipline par defaut des reglages : le meme choix, sous la
 * meme forme, aux deux endroits.
 */
@Composable
internal fun DisciplineMenu(
    expanded: Boolean, current: RoutingProfile, onDismiss: () -> Unit, onSelect: (RoutingProfile) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = scheme.surfaceContainer,
        modifier = Modifier.width(212.dp),
    ) {
        RoutingProfile.entries.forEach { profile ->
            val isCurrent = profile == current
            DropdownMenuItem(
                text = {
                    Text(routingProfileShortLabel(profile), style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal)
                },
                leadingIcon = { Icon(routingProfileIcon(profile), null, Modifier.size(20.dp)) },
                trailingIcon = if (isCurrent) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                onClick = { onDismiss(); onSelect(profile) },
                colors = MenuDefaults.itemColors(
                    textColor = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurface,
                    leadingIconColor = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    trailingIconColor = scheme.onPrimaryContainer,
                ),
                modifier = Modifier.padding(horizontal = 6.dp).clip(MaterialTheme.shapes.small)
                    .then(if (isCurrent) Modifier.background(scheme.primaryContainer) else Modifier),
            )
        }
    }
}

/** Nom du moteur d'itinéraire. Pas de chaîne traduite : ce sont deux noms propres. */
@Composable private fun routeEngineLabel(e: RouteEngine): String = when (e) {
    RouteEngine.VALHALLA -> "Valhalla"
    RouteEngine.BROUTER -> "BRouter"
}

/** Libellé traduit d'une discipline d'itinéraire. */
@Composable fun routingProfileLabel(p: RoutingProfile): String = stringResource(
    when (p) {
        RoutingProfile.ROAD_BIKE -> R.string.profile_road_bike
        RoutingProfile.GRAVEL -> R.string.profile_gravel
        RoutingProfile.HYBRID_BIKE -> R.string.profile_hybrid_bike
        RoutingProfile.MOUNTAIN_BIKE -> R.string.profile_mtb
        RoutingProfile.FOOT -> R.string.profile_foot
    }
)

/**
 * Libellés des trois préférences de tracé, en mots de sortie et non en options de moteur.
 *
 * La position centrale des trois porte le MÊME libellé, "Sans préférence", parce qu'elle fait la même
 * chose : ne rien demander au service (cf. Valhalla.costingOptionsOf). Trois formulations différentes
 * laisseraient croire à trois comportements.
 */
@Composable private fun wayPrefLabel(p: WayPref): String = stringResource(
    when (p) {
        WayPref.ROADS -> R.string.route_ways_roads
        WayPref.BALANCED -> R.string.route_pref_none
        WayPref.SOFT -> R.string.route_ways_soft
    }
)

@Composable private fun hillPrefLabel(p: HillPref): String = stringResource(
    when (p) {
        HillPref.AVOID -> R.string.route_hills_avoid
        HillPref.BALANCED -> R.string.route_pref_none
        HillPref.SEEK -> R.string.route_hills_seek
    }
)

@Composable private fun surfacePrefLabel(p: SurfacePref): String = stringResource(
    when (p) {
        SurfacePref.PAVED -> R.string.route_surface_paved
        SurfacePref.BALANCED -> R.string.route_pref_none
        SurfacePref.ROUGH -> R.string.route_surface_rough
    }
)

/** Icône d'une discipline. Le libellé l'accompagne toujours : les cinq pictogrammes se distinguent bien
 *  entre eux, mais aucun ne dit à lui seul "gravel" plutôt que "VTC". */
internal fun routingProfileIcon(p: RoutingProfile): ImageVector = when (p) {
    RoutingProfile.ROAD_BIKE -> Icons.AutoMirrored.Filled.DirectionsBike
    RoutingProfile.GRAVEL -> Icons.Filled.Grain
    RoutingProfile.HYBRID_BIKE -> Icons.Filled.PedalBike
    RoutingProfile.MOUNTAIN_BIKE -> Icons.Filled.Terrain
    RoutingProfile.FOOT -> Icons.AutoMirrored.Filled.DirectionsWalk
}

/** Metres d'altitude par centimetre proposes : de la trace de vallee au massif entier. */
private val VerticalScaleSteps = listOf(50, 100, 150, 200, 250, 300, 500, 800, 1200)

/** Libelle traduit d'un regime d'echelle verticale (cf. ProfileScale.Mode). */
@Composable private fun verticalModeLabel(m: ProfileScale.Mode): String = stringResource(
    when (m) {
        ProfileScale.Mode.CAP -> R.string.settings_vertical_scale_auto
        ProfileScale.Mode.M_PER_CM -> R.string.settings_vertical_scale_absolute
    }
)
