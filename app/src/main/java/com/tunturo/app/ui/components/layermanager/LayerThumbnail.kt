package com.tunturo.app.ui.components.layermanager

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import com.tunturo.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.VectorThumbnails
import com.tunturo.app.map.basemapFlagModel
import com.tunturo.app.map.flagCodeFor
import com.tunturo.app.map.offline.OfflineThumbnails
import com.tunturo.app.map.offline.TileHttp
import com.tunturo.app.map.offline.TileUrl
import com.tunturo.app.ui.settings.BasemapPreview
import java.io.File

/** Les etiquettes de test des trois etats d'une miniature. */
internal const val ThumbnailLoadingTag = "layer_thumbnail_loading"
internal const val ThumbnailMissingTag = "layer_thumbnail_missing"
internal const val ThumbnailTag = "layer_thumbnail"
internal const val ThumbnailReliefTag = "layer_thumbnail_relief"
internal const val OfflineBadgeTag = "layer_badge_offline"
internal const val CompositeBadgeTag = "layer_badge_composite"

/** Ce que montre une miniature : une image qui se charge, l'image, ou rien a montrer. */
internal enum class ThumbnailState { LOADING, IMAGE, MISSING }

/** L'etat d'une image chargee par Coil, ramene aux trois de la miniature. */
internal fun thumbnailStateOf(painterState: AsyncImagePainter.State): ThumbnailState = when (painterState) {
    is AsyncImagePainter.State.Success -> ThumbnailState.IMAGE
    is AsyncImagePainter.State.Error -> ThumbnailState.MISSING
    else -> ThumbnailState.LOADING
}

/**
 * L'etat de deux couches superposees (un composite) : en attente tant que l'une se charge, une image des
 * qu'une couche en a une, rien sinon.
 */
internal fun combinedThumbnailState(first: ThumbnailState, second: ThumbnailState): ThumbnailState = when {
    first == ThumbnailState.LOADING || second == ThumbnailState.LOADING -> ThumbnailState.LOADING
    first == ThumbnailState.IMAGE || second == ThumbnailState.IMAGE -> ThumbnailState.IMAGE
    else -> ThumbnailState.MISSING
}

/** Le fichier d'une carte hors ligne : `urlTemplate` porte son nom, ou un chemin `mbtiles://` complet. */
internal fun mbtilesFileOf(provider: ProviderEntity, mbtilesDir: File): File =
    if (provider.urlTemplate.startsWith("mbtiles://")) File(provider.urlTemplate.removePrefix("mbtiles://"))
    else File(mbtilesDir, provider.urlTemplate)

/** Ce que la miniature d'un fond en ligne a tuiles image charge : sa tuile d'apercu (cf. [BasemapPreview]), ou rien. */
@Composable
internal fun rememberOnlineThumbnailModel(provider: ProviderEntity): Any? {
    val context = LocalContext.current
    return remember(provider.id, provider.urlTemplate, provider.apiKey, provider.minZoom, provider.maxZoom) {
        BasemapPreview.tile(provider)?.let { tile ->
            // Les serveurs de tuiles demandent qu'on se presente : le meme nom que pour le telechargement.
            ImageRequest.Builder(context)
                .data(TileUrl.build(provider, tile.x, tile.y, tile.z))
                .httpHeaders(NetworkHeaders.Builder().set("User-Agent", TileHttp.USER_AGENT).build())
                .build()
        }
    }
}

/**
 * Le modele d'une miniature de fond : la tuile d'apercu d'un fond en ligne, ou l'apercu d'une carte hors
 * ligne, extrait du fichier a la premiere demande. [ProviderModel.Pending] tant que cet extrait se fait.
 */
internal sealed interface ProviderModel {
    data object Pending : ProviderModel
    data object None : ProviderModel
    data class Ready(val model: Any) : ProviderModel
}

@Composable
internal fun rememberProviderModel(provider: ProviderEntity, mbtilesDir: File): ProviderModel {
    val context = LocalContext.current
    if (VectorThumbnails.handles(provider)) {
        // Un style vectoriel n'a pas de tuile image : une petite carte dessinee de son style, gardee en cache.
        val model by produceState<ProviderModel>(ProviderModel.Pending, provider.id, provider.urlTemplate, provider.apiKey) {
            value = VectorThumbnails.ensure(context, provider)?.let { ProviderModel.Ready(it) } ?: ProviderModel.None
        }
        return model
    }
    if (provider.type != "MBTILES") {
        return rememberOnlineThumbnailModel(provider)?.let { ProviderModel.Ready(it) } ?: ProviderModel.None
    }
    val model by produceState<ProviderModel>(ProviderModel.Pending, provider.id, provider.urlTemplate, mbtilesDir) {
        val file = OfflineThumbnails.ensurePreview(context, mbtilesFileOf(provider, mbtilesDir))
        value = file?.let { ProviderModel.Ready("file://${it.absolutePath}") } ?: ProviderModel.None
    }
    return model
}

/**
 * La miniature d'une carte, la meme partout dans le gestionnaire - tuile de la mosaique, ligne de liste,
 * info-bulle : un rond d'attente du theme tant que l'image se charge, l'image ensuite, et l'icone « Carte »
 * (celle de l'onglet Carte des reglages) au centre du cadre quand il n'y a rien a montrer.
 *
 * Une carte de pays porte son drapeau en haut a gauche, partout.
 *
 * @param size le cote du carre ; null pour remplir la place donnee (tuile de mosaique).
 */
@Composable
internal fun LayerThumbnail(
    item: LayerItem,
    providers: List<ProviderEntity>,
    mbtilesDir: File,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    cornerRadius: Dp = 8.dp,
    /** La pastille de la nature de la carte (hors ligne, composite), posee sur la page principale. */
    showKindBadge: Boolean = false,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val frame = (if (size != null) modifier.size(size) else modifier)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .testTag(ThumbnailTag)
    BoxWithConstraints(frame, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val state = when (item) {
            is LayerItem.Provider -> ProviderImage(item.provider, mbtilesDir)
            is LayerItem.Composite -> {
                val background = providers.firstOrNull { it.id == item.composite.backgroundProviderId }
                val foreground = providers.firstOrNull { it.id == item.composite.foregroundProviderId }
                val backgroundState = background?.let { ProviderImage(it, mbtilesDir) } ?: ThumbnailState.MISSING
                val foregroundState = foreground?.let {
                    ProviderImage(it, mbtilesDir, Modifier.alpha(item.composite.foregroundOpacity.coerceIn(0f, 1f)))
                } ?: ThumbnailState.MISSING
                combinedThumbnailState(backgroundState, foregroundState)
            }
        }
        // Le relief n'a pas d'image : il porte l'icone de son bouton, dans l'en-tete de la page principale.
        val relief = (item as? LayerItem.Provider)?.provider?.type == "DEM"
        if (relief) ThumbnailStateIndicator(state, side, Icons.Filled.Terrain, ThumbnailReliefTag)
        else ThumbnailStateIndicator(state, side)
        val flag = (item as? LayerItem.Provider)?.provider?.let { flagCodeFor(it) }
        val badgeModifier = Modifier.align(Alignment.TopStart)
        when {
            flag != null -> FlagBadge(flag, side, badgeModifier)
            !showKindBadge -> Unit
            // Plus petit que l'autre : plus large que haut, le dessin des couches touchait presque les
            // bords lateraux de la pastille.
            item is LayerItem.Composite -> KindBadge(painterResource(R.drawable.ic_settings_layers), side,
                badgeModifier.testTag(CompositeBadgeTag), iconScale = 0.68f)
            (item as LayerItem.Provider).provider.type == "MBTILES" ->
                KindBadge(rememberVectorPainter(Icons.Outlined.DownloadForOffline), side, badgeModifier.testTag(OfflineBadgeTag))
        }
    }
}

/**
 * Ce que le cadre montre par-dessus l'image selon son etat : le rond d'attente pendant le chargement,
 * l'icone « Carte » quand il n'y a pas d'image, rien quand l'image est la.
 */
@Composable
internal fun ThumbnailStateIndicator(
    state: ThumbnailState, side: Dp, missingIcon: ImageVector = Icons.Filled.Map, missingTag: String = ThumbnailMissingTag,
) {
    when (state) {
        ThumbnailState.LOADING -> CircularProgressIndicator(
            Modifier.size((side * 0.36f).coerceIn(14.dp, 40.dp)).testTag(ThumbnailLoadingTag),
            strokeWidth = if (side < 60.dp) 2.dp else 3.dp,
        )
        ThumbnailState.MISSING -> Icon(
            missingIcon, null,
            Modifier.size((side * 0.42f).coerceIn(16.dp, 56.dp)).testTag(missingTag),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ThumbnailState.IMAGE -> Unit
    }
}

/** Dessine l'image d'un fond dans le cadre et rend son etat. */
@Composable
private fun ProviderImage(provider: ProviderEntity, mbtilesDir: File, modifier: Modifier = Modifier): ThumbnailState {
    return when (val model = rememberProviderModel(provider, mbtilesDir)) {
        ProviderModel.Pending -> ThumbnailState.LOADING
        ProviderModel.None -> ThumbnailState.MISSING
        is ProviderModel.Ready -> {
            var state by remember(model) { mutableStateOf(ThumbnailState.LOADING) }
            AsyncImage(
                model = model.model, contentDescription = null, contentScale = ContentScale.Crop,
                onState = {
                    state = thumbnailStateOf(it)
                    // Coil ne dit rien d'un echec : sans cette ligne, une miniature absente ne s'explique pas.
                    if (it is AsyncImagePainter.State.Error) {
                        android.util.Log.w("LayerThumbnail", "miniature de ${provider.id} impossible", it.result.throwable)
                    }
                },
                modifier = modifier.fillMaxSize(),
            )
            state
        }
    }
}

/** L'opacite du fond des pastilles de nature : la miniature transparait un peu dessous. */
private const val KindBadgeOpacity = 0.75f

/**
 * La nature d'une carte, en pastille dans le coin haut gauche de sa miniature, comme le drapeau d'une carte
 * nationale : hors ligne (l'icone de l'onglet Hors ligne), composite (les couches empilees).
 */
@Composable
private fun KindBadge(icon: Painter, thumbnailSide: Dp, modifier: Modifier = Modifier, iconScale: Float = 0.8f) {
    val side = (thumbnailSide * 0.24f).coerceIn(14.dp, 24.dp)
    Box(
        modifier.padding((thumbnailSide * 0.05f).coerceIn(2.dp, 6.dp))
            .size(side)
            .shadow(1.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = KindBadgeOpacity)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(side * iconScale), tint = Color(0xFF2B2B2B))
    }
}

/** Le drapeau d'une carte nationale, en pastille dans le coin haut gauche de sa miniature. */
@Composable
private fun FlagBadge(code: String, thumbnailSide: Dp, modifier: Modifier = Modifier) {
    val width = (thumbnailSide * 0.3f).coerceIn(12.dp, 28.dp)
    Box(
        modifier.padding((thumbnailSide * 0.05f).coerceIn(2.dp, 6.dp))
            .size(width, width * 0.7f)
            .shadow(1.dp, RoundedCornerShape(3.dp))
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White)
            .testTag("layer_flag_$code"),
    ) {
        AsyncImage(model = basemapFlagModel(code), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize())
    }
}
