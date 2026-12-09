package com.tunturo.app.ui.poi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.ui.components.MapController
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Le bandeau qui dit pourquoi la couche des points d'interet ne montre rien, et sa croix.
 *
 * Le message du zoom ne part pas tout seul : sans la croix, il n'y avait pas d'autre moyen de le lever que
 * de zoomer. On l'eprouve donc pour de vrai, sur la JVM (cf. TESTS.md).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class PoiStatusBannerUiTest {

    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun showBanner(poiState: PoiState) {
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                PoiStatusBanner(poi = poiState, controller = MapController(), topControlsPx = 0)
            }
        }
    }

    @Test fun `la croix leve un constat`() {
        val poiState = PoiState().apply {
            showLayer(true)
            show(emptyList(), pending = false, cache = true, missing = false)
        }
        showBanner(poiState)
        val message = context.getString(R.string.poi_from_cache)
        compose.onNodeWithText(message).assertIsDisplayed()

        compose.onNodeWithContentDescription(context.getString(R.string.action_close)).performClick()

        compose.onNodeWithText(message).assertDoesNotExist()
    }

    @Test fun `un autre message revient apres la croix`() {
        val poiState = PoiState().apply {
            showLayer(true)
            show(emptyList(), pending = false, cache = true, missing = false)
        }
        showBanner(poiState)
        compose.onNodeWithContentDescription(context.getString(R.string.action_close)).performClick()

        // Le reseau manque a present : c'est une autre nouvelle, elle se montre.
        poiState.show(emptyList(), pending = false, cache = false, missing = true)

        compose.onNodeWithText(context.getString(R.string.poi_needs_network)).assertIsDisplayed()
    }
}
