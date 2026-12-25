package com.novahub.emulator.modules

import com.novahub.emulator.data.GameLibraryRepository
import com.novahub.emulator.model.GameEntry

/** Application-facing operations for the persisted game library. */
class GameLibraryModule(private val repository: GameLibraryRepository) {
    fun all(): List<GameEntry> = repository.loadGames()

    fun search(query: String): List<GameEntry> {
        val needle = query.trim()
        if (needle.isEmpty()) return all()
        return all().filter {
            it.title.contains(needle, ignoreCase = true) ||
                it.genre.contains(needle, ignoreCase = true) ||
                it.executablePath.contains(needle, ignoreCase = true)
        }
    }

    fun favorites(): List<GameEntry> = all().filter { it.isFavorite }

    fun upsert(game: GameEntry) {
        val current = all()
        repository.saveGames(
            if (current.any { it.id == game.id }) {
                current.map { if (it.id == game.id) game else it }
            } else listOf(game) + current
        )
    }

    fun remove(gameId: String) {
        repository.saveGames(all().filterNot { it.id == gameId })
    }

    fun setFavorite(gameId: String, favorite: Boolean) {
        repository.saveGames(all().map {
            if (it.id == gameId) it.copy(isFavorite = favorite) else it
        })
    }
}
