package com.tunturo.app.ui.components

import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.domain.model.TrackPoint
import com.tunturo.app.ui.profile.SlopeRamp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Les troncons d'une ligne coloriee par pente, en GeoJSON : ce que la carte dessine pour un itineraire
 * calcule et pour une couche "coloriee selon la pente".
 *
 * Un troncon par plage de meme classe, et non un par segment : deux mille segments feraient deux mille
 * objets a dessiner pour une douzaine de couleurs. Les plages **partagent leur point de jonction**, sans
 * quoi la ligne s'ouvrirait d'un trou a chaque changement de couleur.
 *
 * La couleur voyage dans une propriete de chaque troncon ("color") et non dans le style : le style est
 * fixe, les couleurs changent avec la trace.
 */
object SlopeLines {

    /** Propriete d'un troncon qui dit a qui appartient le trace (cf. [features]). */
    const val OwnerProperty = "owner"

    /** Proprietaire du trace du planificateur : le seul dont un tap rouvre la bande de calcul. */
    const val PlannerOwner = "planner"

    /**
     * Les troncons d'une ligne, separes par des virgules. [classTenths] nul : un seul troncon, de la
     * couleur [plainColor].
     */
    fun features(pts: List<Sample>, classTenths: Int?, plainColor: String, owner: String? = null): String {
        if (pts.size < 2) return ""
        // [owner] marque le proprietaire du trace (cf. OwnerProperty) : il se relit au tap sur la carte.
        val ownerProperty = if (owner == null) "" else ""","$OwnerProperty":"$owner""""
        fun feature(from: Int, to: Int, color: String): String {
            val coords = (from..to).joinToString(",") { "[${pts[it].lon},${pts[it].lat}]" }
            return """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coords]},""" +
                """"properties":{"color":"$color"$ownerProperty}}"""
        }
        if (classTenths == null) return feature(0, pts.lastIndex, plainColor)
        val out = StringBuilder()
        var i = 0
        while (i < pts.lastIndex) {
            // La pente d'un echantillon est celle du segment qui y ARRIVE : le segment i -> i+1 prend donc
            // celle de i+1.
            val cls = SlopeRamp.classOf(pts[i + 1].slope, classTenths)
            var j = i + 1
            while (j < pts.lastIndex && SlopeRamp.classOf(pts[j + 1].slope, classTenths) == cls) j++
            if (out.isNotEmpty()) out.append(',')
            out.append(feature(i, j, SlopeRamp.hex(SlopeRamp.at(cls))))
            i = j
        }
        return out.toString()
    }

    /**
     * La trace COMPLETE [points], chaque point portant la pente de son passage dans le [profile].
     *
     * Le profil ne garde que 2000 echantillons : dessiner le trait de pente sur eux coupait les virages en
     * ligne droite, et les chevrons, poses sur la vraie geometrie, s'en ecartaient. La pente se lit donc
     * au profil, mais le trait suit chaque point de la trace - ceux que [keep] retient, quand la trace est
     * simplifiee pour le rendu. Un point prend la pente du segment de profil ou il tombe : celle de
     * l'echantillon qui clot ce segment, comme dans [features].
     */
    fun alongTrack(points: List<TrackPoint>, profile: List<Sample>, keep: BooleanArray? = null): List<Sample> {
        if (points.isEmpty() || profile.isEmpty()) return emptyList()
        val out = ArrayList<Sample>()
        var x = 0.0
        var k = 0
        for (i in points.indices) {
            val p = points[i]
            if (i > 0) x += TrackMath.haversine(points[i - 1].lon, points[i - 1].lat, p.lon, p.lat)
            if (keep != null && !keep[i]) continue
            // Les distances croissent : l'echantillon courant ne fait qu'avancer.
            while (k < profile.lastIndex && profile[k].x < x) k++
            out.add(Sample(x, 0.0, profile[k].slope, null, p.lon, p.lat))
        }
        return out
    }

    /**
     * Les memes lignes d'UN tenant chacune, quelle que soit leur pente : le support des chevrons du sens de
     * parcours. Poses sur les troncons de [features], ils repartaient de zero a chaque changement de
     * couleur, et leur ecart variait avec le relief (cf. MapController.setRouteLines).
     */
    fun continuous(lines: List<List<Sample>>): String {
        val features = lines.filter { it.size >= 2 }.joinToString(",") { features(it, null, "#000000") }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    /** Une collection pour plusieurs lignes - les segments d'une couche. */
    fun collection(lines: List<List<Sample>>, classTenths: Int): String {
        val features = lines.filter { it.size >= 2 }.joinToString(",") { features(it, classTenths, "#000000") }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }
}

/**
 * Dimensions du chevron du sens de parcours, en pixels.
 *
 * En travers du trait, son encre noire deborde d'au plus [MAX_OVERFLOW] la largeur de la ligne : plus
 * large, elle masquerait le trait sous une file de fleches, alors qu'elle ne doit qu'en dire le sens. Il
 * gagne sa taille en LONGUEUR, le long du trait, et en epaisseur d'encre. Seul un fin lisere blanc, qui le
 * detache d'un trait sombre et se fond dans un trait clair, depasse cette encre.
 */
object TrackChevron {
    const val MAX_OVERFLOW = 1.10f
    private const val STROKE = 0.21f     // epaisseur de l'encre, en part de la hauteur de l'image
    private const val HALO = 1.5f        // largeur du halo, en epaisseurs d'encre

    /** Hauteur de l'image, en travers du trait : l'encre, plus le lisere du halo de part et d'autre. */
    fun heightPx(lineWidthDp: Float, density: Float): Int =
        floor(lineWidthDp * MAX_OVERFLOW * density / (1f - (HALO - 1f) * STROKE)).toInt().coerceIn(4, 160)

    /** Longueur de l'image, le long du trait. */
    fun widthPx(heightPx: Int): Int = (heightPx * 0.8f).roundToInt().coerceAtLeast(4)

    fun strokePx(heightPx: Int): Float = (heightPx * STROKE).coerceAtLeast(1.5f)

    /** Le halo blanc qui detache l'encre du trait, dessine dans le meme cadre que le chevron. */
    fun haloPx(heightPx: Int): Float = strokePx(heightPx) * HALO

    /** Etendue de l'encre noire en travers du trait : la hauteur, moins le lisere du halo de chaque cote. */
    fun inkPx(heightPx: Int): Float = heightPx - (haloPx(heightPx) - strokePx(heightPx))
}

/**
 * Largeur de la mise en evidence d'une categorie sur la carte (cf. MapController.setRouteHighlight), selon
 * le zoom : ce qu'elle ajoute au trait de la trace, et son lisere blanc.
 *
 * **Pourquoi elle suit le zoom.** A largeur fixe, elle convenait a une sortie de la journee, cadree vers le
 * zoom 11, et ecrasait tout sur EV1 Nantes - Hendaye, cadree vers le zoom 6 : un boudin bleu borde de blanc
 * couvrant la cote, ou l'on ne distinguait plus les morceaux les uns des autres. Le TRAIT s'affine donc aux
 * petites echelles. Le LISERE, lui, y garde une vraie largeur : reduit a presque rien, il laissait la trace
 * se perdre dans un fond charge comme le Scan 25 des la vue d'un departement (Luc, 2026-12-08).
 *
 * **Pourquoi en proportion.** Tout se mesure en multiples de la largeur de trace reglee, et non en dp
 * ajoutes : un trait fin garde une mise en evidence fine, un trait epais une mise en evidence epaisse, et
 * le reglage d'epaisseur vaut pour tous les traits.
 */
object HighlightWidth {
    /** En deca, les largeurs sont minimales : on regarde une region, voire le pays. */
    const val LOW_ZOOM = 6f
    /** Au-dela, les largeurs sont entieres : celles qui conviennent a une sortie de la journee. */
    const val FULL_ZOOM = 11f

    // En largeurs de trace : 5,6 / 7 dp et 8,4 / 11 dp pour la trace de 4 dp.
    private const val LINE_LOW = 1.4f
    private const val LINE_FULL = 1.75f
    private const val CASING_LOW = 2.1f
    private const val CASING_FULL = 2.75f

    /** Les paliers du trait mis en evidence, (zoom, largeur en dp), pour la trace de largeur [trackDp]. */
    fun lineStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(LOW_ZOOM to trackDp * LINE_LOW, FULL_ZOOM to trackDp * LINE_FULL)

    /** Les paliers de son lisere blanc. */
    fun casingStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(LOW_ZOOM to trackDp * CASING_LOW, FULL_ZOOM to trackDp * CASING_FULL)

    /** La largeur au zoom [zoom], entre les paliers [stops] (lineaire, constante au-dela). Ce que calcule
     *  la carte a partir des memes paliers ; ici pour le verifier. */
    fun at(stops: List<Pair<Float, Float>>, zoom: Float): Float {
        val (z0, w0) = stops.first()
        val (z1, w1) = stops.last()
        if (zoom <= z0) return w0
        if (zoom >= z1) return w1
        return w0 + (w1 - w0) * (zoom - z0) / (z1 - z0)
    }
}

/**
 * La grammaire des traits sur la carte : ce qui borde un trait dit son role, quelle que soit sa couleur.
 * Tout lisere blanc est lui-meme cerne d'un contour sombre, fin et net (cf. TrackEmphasis.outlineStops) :
 * sur le papier clair d'une carte, un bord blanc seul ne se voit pas.
 *
 * - **rien** : une trace au repos ;
 * - **lisere blanc** : un trait actif - l'enregistrement, le parcours d'un itineraire, les segments d'un
 *   type de voie ou de revetement ;
 * - **lisere et ombrage** : le premier plan - la trace selectionnee, la trace suivie.
 *
 * Les segments de voies et de revetements gardent le lisere seul : ils recouvrent une trace deja au
 * premier plan, une seconde ombre les alourdirait sans rien dire de plus.
 */
object TrackEmphasis {
    enum class Level { NONE, CASING, FOREGROUND }

    /** Le role d'un trait sur la carte. [ROUTE_OPEN] : le parcours, bande du calcul deployee. */
    enum class Role { RESTING, RECORDING, ROUTE, SEGMENT, SELECTED, FOLLOWED, ROUTE_OPEN }

    fun levelOf(role: Role): Level = when (role) {
        Role.RESTING -> Level.NONE
        Role.RECORDING, Role.ROUTE, Role.SEGMENT -> Level.CASING
        Role.SELECTED, Role.FOLLOWED, Role.ROUTE_OPEN -> Level.FOREGROUND
    }

    /**
     * Le parcours de l'itineraire est au premier plan quand la bande du calcul est deployee et qu'il
     * existe - qu'on l'ait ouverte d'un tap sur le parcours ou par son bouton -, ou quand il se montre
     * comme la trace suivie (cf. [routeShownAsFollowed]). Sinon, il redevient un trait actif.
     */
    fun routeInForeground(plannerExpanded: Boolean, hasRoute: Boolean, shownAsFollowed: Boolean = false): Boolean =
        hasRoute && (plannerExpanded || shownAsFollowed)

    /**
     * Le parcours se montre comme une TRACE SUIVIE, sans ses marqueurs d'etapes : le tableau de bord ouvert
     * le suit. Revenir au calcul ([planning] : bande deployee, ou point d'etape a choisir sur la carte) lui
     * rend l'aspect d'un itineraire, marqueurs compris, sans arreter le suivi.
     */
    fun routeShownAsFollowed(followsRoute: Boolean, dashboardOpen: Boolean, planning: Boolean, hasRoute: Boolean): Boolean =
        followsRoute && dashboardOpen && !planning && hasRoute

    /**
     * La trace a mettre en evidence comme SELECTIONNEE, quand [followedKey] est deja suivie : une trace a
     * la fois selectionnee et suivie ne recoit qu'une emphase, celle de la suivie, qui porte la brillance.
     */
    fun selectedKey(selectedKey: String?, followedKey: String?): String? =
        selectedKey?.takeIf { it != followedKey }

    // L'ombrage : une seule lumiere sur la carte, celle de l'ombre portee du marqueur selectionne (decalee
    // en bas a droite, cf. MapController.setSelectedMarker). Comme les largeurs (cf. HighlightWidth), flou
    // et decalage suivent l'epaisseur reglee : en largeurs de trace, 3 dp et (1,5 ; 2) dp pour 4 dp.
    const val SHADOW_COLOR = "#000000"
    const val SHADOW_OPACITY = 0.35f
    private const val SHADOW_BLUR = 0.75f
    private const val SHADOW_TRANSLATE_X = 0.375f
    private const val SHADOW_TRANSLATE_Y = 0.5f

    fun shadowBlurDp(trackDp: Float): Float = trackDp * SHADOW_BLUR
    fun shadowTranslateDp(trackDp: Float): Array<Float> =
        arrayOf(trackDp * SHADOW_TRANSLATE_X, trackDp * SHADOW_TRANSLATE_Y)

    // Le contour sombre de tout lisere blanc : ni flou ni decale, ce n'est pas une ombre.
    const val OUTLINE_COLOR = "#000000"
    const val OUTLINE_OPACITY = 0.65f
    /** Ce que le contour ajoute au lisere, en largeurs de trace, les deux cotes compris : 0,7 dp par cote pour 4 dp. */
    private const val OUTLINE_EXTRA = 0.35f

    /** Les paliers du contour sombre d'un lisere de paliers [casing], pour une trace de largeur [trackDp]. */
    fun outlineStops(casing: List<Pair<Float, Float>>, trackDp: Float): List<Pair<Float, Float>> =
        casing.map { (zoom, width) -> zoom to width + trackDp * OUTLINE_EXTRA }

    /** Ce que l'ombre ajoute au contour, en largeurs de trace : elle deborde a peine sous le flou. */
    private const val SHADOW_EXTRA = 0.25f

    // Le trait mis au premier plan, en largeurs de trace : moins elargi que l'enregistrement ou qu'un
    // segment (1,75), qui faisait une trace selectionnee trop epaisse. C'est le lisere qui la detache :
    // 0,3 a 0,4 de chaque cote. A 0,5 et plus, Luc l'a juge trop epais (2026-12-08).
    private const val LINE_LOW = 1.25f
    private const val LINE_FULL = 1.4f
    private const val CASING_LOW = 1.85f
    private const val CASING_FULL = 2.2f

    /** Les paliers du trait d'une trace au premier plan, (zoom, largeur en dp), pour une trace de [trackDp]. */
    fun lineStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(HighlightWidth.LOW_ZOOM to trackDp * LINE_LOW, HighlightWidth.FULL_ZOOM to trackDp * LINE_FULL)

    /** Les paliers de son lisere blanc. */
    fun casingStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(HighlightWidth.LOW_ZOOM to trackDp * CASING_LOW, HighlightWidth.FULL_ZOOM to trackDp * CASING_FULL)

    /** Les paliers de l'ombrage, (zoom, largeur en dp), pour une trace de largeur [trackDp]. */
    fun shadowStops(trackDp: Float): List<Pair<Float, Float>> =
        outlineStops(casingStops(trackDp), trackDp).map { (zoom, width) -> zoom to width + trackDp * SHADOW_EXTRA }

    /** Flou de la brillance de la trace suivie, en dp. */
    fun shineBlurDp(trackDp: Float): Float = trackDp * SHINE_BLUR
    private const val SHINE_BLUR = 0.375f

    // Le parcours bande repliee, en largeurs de trace : trait de 4,6 / 4,8 dp, lisere de 7 / 7,6 dp pour 4 dp.
    private const val ROUTE_LINE_LOW = 1.15f
    private const val ROUTE_LINE_FULL = 1.2f
    private const val ROUTE_CASING_LOW = 1.75f
    private const val ROUTE_CASING_FULL = 1.9f

    /** Les paliers du trait du parcours d'un itineraire, hors premier plan. */
    fun routeLineStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(HighlightWidth.LOW_ZOOM to trackDp * ROUTE_LINE_LOW, HighlightWidth.FULL_ZOOM to trackDp * ROUTE_LINE_FULL)

    /**
     * Les paliers du lisere du parcours d'un itineraire : plus fin que celui d'une mise en evidence, qui
     * le recouvre et doit rester lisible par-dessus.
     */
    fun routeCasingStops(trackDp: Float): List<Pair<Float, Float>> =
        listOf(HighlightWidth.LOW_ZOOM to trackDp * ROUTE_CASING_LOW, HighlightWidth.FULL_ZOOM to trackDp * ROUTE_CASING_FULL)

    /**
     * Opacite de CHAQUE palier du reflet (cf. FollowShine.LENGTHS) : les paliers se superposent, le centre
     * cumule les trois (un peu plus de la moitie de blanc), les bords restent a un. Un reflet uni a 0,4 ou
     * 0,7 faisait un ver blanc dans un tuyau ; a 0,1 par palier, il ne se voyait pas assez.
     */
    const val SHINE_OPACITY = 0.22f
}

/**
 * La couleur du parcours calcule : celle des segments de surfaces et de voies (cf. RouteHighlightColor).
 *
 * Une categorie choisie se dessine sur lui dans ce meme bleu : le reste du parcours palit alors, pour que
 * ses segments ressortent (Luc, 2026-12-08). La coloration par pente, elle, l'emporte sur les deux.
 */
object PlannerRouteColor {
    /** Opaque, et non translucide : une opacite laisserait voir le lisere et changerait avec le fond. */
    const val Pale = "#A9BFEA"

    fun of(segmentsHighlighted: Boolean): String = if (segmentsHighlighted) Pale else RouteHighlightColor
}

/**
 * Le reflet qui court sur le trait de la trace suivie, dans le sens ou on la parcourt.
 *
 * MapLibre ne sait pas decaler un pointille : la brillance est un pointille long - un reflet court, un
 * grand intervalle - dont on fait defiler une suite de motifs precalcules, chacun decale d'un pas. Le
 * pointille se mesure en largeurs de trait : le reflet garde donc la meme taille a l'ecran quelle que soit
 * la longueur de la trace, la ou un degrade sur la progression le long de la ligne s'etirerait sur des
 * kilometres pour une grande trace.
 */
object FollowShine {
    /**
     * Les paliers d'un reflet, du plus long au plus court, en largeurs de trait : centres sur le meme
     * point, ils font un fondu dans la LONGUEUR du trait, que le flou de MapLibre - en travers seulement -
     * ne sait pas faire. Le reflet n'a ainsi ni bouts droits ni aplat uniforme.
     */
    val LENGTHS = listOf(9f, 6f, 3f)
    /** Longueur du palier le plus long, celle du reflet entier. */
    val DASH = LENGTHS.first()
    /** Periode du motif (reflet + intervalle), en largeurs de trait : l'ecart entre deux reflets. */
    const val PERIOD = 20f
    /**
     * Duree d'un tour du motif : un reflet avance d'une periode par tour, soit ~18,5 largeurs de trait
     * par seconde. Changer la periode sans changer la vitesse demande de garder ce rapport.
     */
    const val CYCLE_MS = 1_083L
    /** Nombre de motifs dans un tour : la cadence de l'animation, ici 30 images par seconde (33 / 1,083 s). */
    const val STEPS = 33

    /** L'indice du motif a l'instant [elapsedMs] depuis le depart de l'animation. */
    fun phaseAt(elapsedMs: Long): Int = ((elapsedMs % CYCLE_MS) * STEPS / CYCLE_MS).toInt()

    /**
     * Le pointille du palier de longueur [dash] au motif [phase] (0 until [STEPS]). [forward] : le reflet
     * avance dans le sens de la trace ; sinon il la remonte. Tous les paliers d'un motif sont centres sur
     * le meme point.
     *
     * Toujours quatre longueurs (trait, vide, trait, vide) dont la somme vaut [PERIOD] : un palier qui
     * chevauche la fin de periode se coupe en deux morceaux, un au debut et un a la fin du motif.
     */
    fun dashArray(phase: Int, forward: Boolean, dash: Float = DASH): Array<Float> {
        val step = Math.floorMod(phase, STEPS)
        val center = PERIOD * (if (forward) step else (STEPS - step) % STEPS) / STEPS
        val offset = ((center - dash / 2) % PERIOD + PERIOD) % PERIOD
        return if (offset + dash <= PERIOD) arrayOf(0f, offset, dash, PERIOD - offset - dash)
        else {
            val head = offset + dash - PERIOD
            arrayOf(head, PERIOD - dash, PERIOD - offset, 0f)
        }
    }
}
