package dev.alinanova.tidalwatch.core.backup

import dev.alinanova.tidalwatch.core.model.Settings
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * [settings] as the JSON of a backup's `settings` object, plus what is bound to this phone
 * ([Settings.lastCarry]), for keeping them outside a backup. A backup file never has that.
 */
fun settingsToJson(settings: Settings): String =
    JsonObject(
            settingsJson(settings) +
                buildJsonObject { put(Keys.LAST_CARRY, settings.lastCarry?.toString()) }
        )
        .toString()

/**
 * The settings in [text], read as those of a backup are: a setting that is missing or wrong gets
 * its default and the others are kept. Text that cannot be read at all gives `Settings()`. Nothing
 * in [text] makes this throw, so a damaged file cannot stop the app from starting.
 */
fun settingsFromJson(text: String): Settings =
    parseObject(text)?.let { values ->
      readSettings(values, Notes())
          .copy(lastCarry = dateOrNull(values[Keys.LAST_CARRY].textOrNull()))
    } ?: Settings()
