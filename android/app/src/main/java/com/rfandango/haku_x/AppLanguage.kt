package com.rfandango.haku_x

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/** Keeps the app's Android and Compose resources in Indonesian on every supported Android version. */
internal object AppLanguage {
  private val INDONESIAN = Locale.forLanguageTag("id")

  fun wrap(base: Context): Context {
    val currentLocales = base.resources.configuration.locales
    if (!currentLocales.isEmpty && currentLocales[0].language == INDONESIAN.language) return base

    val configuration = Configuration(base.resources.configuration).apply {
      setLocales(LocaleList(INDONESIAN))
    }
    return base.createConfigurationContext(configuration)
  }
}
