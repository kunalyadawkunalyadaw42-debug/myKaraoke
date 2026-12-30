/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 * Licensed under GPLv3 (see LICENSE_SIMPMUSIC).
 */

package com.maxrave.common

object ITAG {
    const val AUDIO_OPUS_LOW: Int = 250
    const val AUDIO_OPUS_MEDIUM: Int = 251
    const val AUDIO_OPUS_HIGH: Int = 774
    const val AUDIO_AAC_HIGH: Int = 141
    const val AUDIO_AAC_MEDIUM: Int = 140
    const val AUDIO_AAC_LOW: Int = 139

    const val VIDEO_360P: Int = 134
    const val VIDEO_720P: Int = 136
    const val VIDEO_1080P: Int = 137

    const val MUXED_360P: Int = 18

    val AUDIO: Set<Int> = setOf(AUDIO_OPUS_LOW, AUDIO_OPUS_MEDIUM, AUDIO_OPUS_HIGH, AUDIO_AAC_HIGH)
    val VIDEO: Set<Int> = setOf(VIDEO_1080P, VIDEO_720P, VIDEO_360P)

    fun qualityTwin(itag: Int): Int? = when (itag) {
        AUDIO_OPUS_HIGH -> AUDIO_AAC_HIGH
        AUDIO_AAC_HIGH -> AUDIO_OPUS_HIGH
        else -> null
    }
}
