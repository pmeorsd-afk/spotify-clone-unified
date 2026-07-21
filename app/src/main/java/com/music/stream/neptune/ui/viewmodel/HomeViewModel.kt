package com.music.stream.neptune.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.stream.neptune.data.api.Response
import com.music.stream.neptune.data.entity.AlbumsModel
import com.music.stream.neptune.data.entity.ArtistsModel
import com.music.stream.neptune.ui.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(private val repository: AppRepository)  : ViewModel() {


    private val _albums : MutableStateFlow<Response<List<AlbumsModel>>> = MutableStateFlow(Response.Loading())
    val albums : StateFlow<Response<List<AlbumsModel>>> = _albums

    private val _artists : MutableStateFlow<Response<List<ArtistsModel>>> = MutableStateFlow(Response.Loading())
    val artists : StateFlow<Response<List<ArtistsModel>>> = _artists


    init {
        fetchArtists()
        fetchAlbums()
    }

    private fun fetchAlbums() = viewModelScope.launch(Dispatchers.IO) {
        try {
            repository.provideAlbums().collect { album ->
                _albums.value = album
            }
        } catch (e: Exception) {
            _albums.value = Response.Error(e.message ?: "Failed to load albums")
        }
    }

    private fun fetchArtists() = viewModelScope.launch(Dispatchers.IO) {
        try {
            repository.provideArtists().collect { artist ->
                _artists.value = artist
            }
        } catch (e: Exception) {
            _artists.value = Response.Error(e.message ?: "Failed to load artists")
        }
    }



}