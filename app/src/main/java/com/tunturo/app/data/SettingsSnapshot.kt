package com.tunturo.app.data

import android.content.Context
import androidx.core.content.edit
import com.tunturo.app.data.db.SettingsEntity
import kotlinx.serialization.json.Json

/**
 * La copie des reglages de la derniere session, lue sans attendre la base.
 *
 * La ligne des reglages arrive de Room pres d'une seconde apres l'ouverture de l'ecran (mesure sur le S10e) :
 * l'ecran se dessinait d'abord sur les reglages par defaut, puis basculait - les boutons du menu et des
 * couches, regles en "glissement seul", apparaissaient puis disparaissaient. Une copie dans des preferences
 * se lit, elle, a la construction de l'ecran : l'application repart sur l'affichage qu'on a quitte.
 *
 * La base reste la seule source de verite : la copie ne sert qu'au premier affichage, et n'est jamais ecrite
 * en base (cf. MainViewModel.settings).
 */
object SettingsSnapshot {
    private const val PREFS_NAME = "settings_snapshot"
    private const val KEY_SETTINGS = "settings"

    // Un champ ajoute depuis la copie prend son defaut, un champ retire est ignore.
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(settings: SettingsEntity): String = json.encodeToString(SettingsEntity.serializer(), settings)

    /** La copie relue, ou null si elle manque ou ne se lit pas (format d'une autre version). */
    fun decode(text: String?): SettingsEntity? =
        text?.let { runCatching { json.decodeFromString(SettingsEntity.serializer(), it) }.getOrNull() }

    fun load(context: Context): SettingsEntity? =
        decode(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SETTINGS, null))

    fun save(context: Context, settings: SettingsEntity) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putString(KEY_SETTINGS, encode(settings)) }
    }
}
