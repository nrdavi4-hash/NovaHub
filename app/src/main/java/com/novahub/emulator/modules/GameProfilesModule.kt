package com.novahub.emulator.modules

import com.novahub.emulator.data.GameLibraryRepository
import com.novahub.emulator.model.GameProfileConfig

/** Validates and persists per-game settings without changing unrelated fields. */
class GameProfilesModule(private val repository: GameLibraryRepository) {
    fun get(gameId: String): GameProfileConfig? =
        repository.loadGames().firstOrNull { it.id == gameId }?.config

    fun update(gameId: String, transform: (GameProfileConfig) -> GameProfileConfig): Boolean {
        val games = repository.loadGames()
        val index = games.indexOfFirst { it.id == gameId }
        if (index < 0) return false

        val current = games[index]
        val proposed = transform(current.config)
        val validated = proposed.copy(
            resolution = proposed.resolution.takeIf(::isSupportedResolution) ?: current.config.resolution,
            fpsLimit = proposed.fpsLimit.coerceIn(15, 240),
            fsrSharpness = proposed.fsrSharpness.coerceIn(0, 100),
            launchArgs = proposed.launchArgs.take(2048),
            customEnvVars = proposed.customEnvVars.take(8192)
        )
        repository.saveGames(games.toMutableList().also {
            it[index] = current.copy(config = validated)
        })
        return true
    }

    private fun isSupportedResolution(value: String): Boolean {
        val match = Regex("^(\\d{3,4})x(\\d{3,4})$").matchEntire(value) ?: return false
        val width = match.groupValues[1].toIntOrNull() ?: return false
        val height = match.groupValues[2].toIntOrNull() ?: return false
        return width in 320..3840 && height in 240..2160
    }
}
