package com.music.stream.neptune.data.entity

data class ArtistsModel(
    val name : String,
    val coverUri : String,
    val id: String = ""
){
    constructor() : this("", "", "")
}
