package com.music.stream.neptune.data.entity

data class SongsModel(
    val id : Int,
    val title : String,
    val album : String,
    val singer : String,
    val coverUri : String,
    val url : String,
    val spotifyTrackId: String = "",
    val explicit: Boolean = false,
    val durationMs: Long = 0L
){
    constructor() : this(-1 ,"" ,"" ,"" ,"" ,"", "", false, 0L)
}
