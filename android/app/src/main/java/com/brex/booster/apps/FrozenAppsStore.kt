package com.brex.booster.apps

import android.content.Context

/** Persists only package names that Brex Booster successfully suspended. */
class FrozenAppsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): Set<String> = preferences.getStringSet(KEY_PACKAGES, emptySet()).orEmpty().toSet()

    @Synchronized
    fun addAll(packages: Collection<String>) {
        val updated = all() + packages
        preferences.edit().putStringSet(KEY_PACKAGES, updated).apply()
    }

    @Synchronized
    fun removeAll(packages: Collection<String>) {
        val updated = all() - packages.toSet()
        preferences.edit().putStringSet(KEY_PACKAGES, updated).apply()
    }

    private companion object {
        const val PREFERENCES = "brex_frozen_apps"
        const val KEY_PACKAGES = "suspended_user_apps"
    }
}
