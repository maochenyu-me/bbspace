package com.naaammme.bbspace.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class PopularVideo(
    val aid: Long,
    val bvid: String,
    val cid: Long,
    val title: String,
    val cover: String,
    val duration: Int,
    val pubdate: Long,
    val ownerMid: Long,
    val ownerName: String,
    val ownerFace: String,
    val viewCount: Long,
    val danmakuCount: Long,
    val tid: Int,
    val tname: String
)
