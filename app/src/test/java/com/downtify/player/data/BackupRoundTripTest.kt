package com.downtify.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BackupRoundTripTest {

    @Test
    fun backupJsonRoundTripPreservesLikesAndPlaylists() {
        val original = BackupData(
            version = 1,
            exportedAt = 123456789L,
            likes = listOf(
                BackupLike("Agam/Album1/Agam - Song1.mp3", 1000L),
                BackupLike("Vivek - Mervin/Guleba/Vivek - Mervin - Guleba.mp3", 2000L)
            ),
            playlists = listOf(
                BackupPlaylist(
                    id = "user:1",
                    name = "Road Trip",
                    createdAt = 3000L,
                    songIds = listOf(
                        "Agam/Album1/Agam - Song1.mp3",
                        "Vivek - Mervin/Guleba/Vivek - Mervin - Guleba.mp3"
                    )
                )
            )
        )

        val encoded = BackupSerializer.encode(original)
        val decoded = BackupSerializer.decode(encoded)
        assertNotNull(decoded)
        assertEquals(original.likes, decoded?.likes)
        assertEquals(original.playlists, decoded?.playlists)
    }
}
