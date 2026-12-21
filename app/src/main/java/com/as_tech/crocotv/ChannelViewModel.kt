package com.as_tech.crocotv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class ChannelViewModel(private val repository: ChannelRepository) : ViewModel() {
    val catalog = repository.catalog
    val favorites = repository.favorites
    val recents = repository.recents

    fun channel(id: String) = repository.channel(id)
    fun refresh() = repository.refresh()
    fun setFavorite(id: String, favorite: Boolean) = repository.setFavorite(id, favorite)
    fun markWatched(id: String) = repository.markWatched(id)

    class Factory(private val repository: ChannelRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ChannelViewModel(repository) as T
    }
}
