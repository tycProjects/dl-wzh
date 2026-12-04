package com.modwanz.wanzify.data.remote

import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.MusicCategory
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource

/**
 * Curated Creative Commons / Public Domain / Royalty-Free Audio & Video tracks
 * hosted on open archives that explicitly permit direct streaming and offline downloading.
 */
object PermittedAudioCatalog {

    val featuredTracks: List<Track> = listOf(
        Track(
            id = "cc_soundhelix_1",
            title = "Midnight Synthwave Drive",
            artist = "SoundHelix (CC Audio)",
            album = "Electronic Horizons",
            durationMs = 372_000L,
            artworkUrl = "https://images.unsplash.com/photo-1614149162883-504ce4d13909?w=400",
            mediaUri = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP3", "320 kbps (Original)", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3")
            )
        ),
        Track(
            id = "cc_soundhelix_2",
            title = "Neon Skyline Pulse",
            artist = "SoundHelix (CC Audio)",
            album = "Electronic Horizons",
            durationMs = 425_000L,
            artworkUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400",
            mediaUri = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP3", "320 kbps (Original)", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3")
            )
        ),
        Track(
            id = "cc_soundhelix_3",
            title = "Electric Purple Echoes",
            artist = "SoundHelix (CC Audio)",
            album = "Late Night Sessions",
            durationMs = 344_000L,
            artworkUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=400",
            mediaUri = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP3", "320 kbps (Original)", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3")
            )
        ),
        Track(
            id = "cc_soundhelix_4",
            title = "Lo-Fi Rain & Chill",
            artist = "SoundHelix (CC Audio)",
            album = "Late Night Sessions",
            durationMs = 302_000L,
            artworkUrl = "https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?w=400",
            mediaUri = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP3", "320 kbps (Original)", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3")
            )
        ),
        Track(
            id = "cc_soundhelix_5",
            title = "Deep Focus Ambient",
            artist = "SoundHelix (CC Audio)",
            album = "Focus & Study",
            durationMs = 325_000L,
            artworkUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=400",
            mediaUri = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP3", "320 kbps (Original)", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3")
            )
        ),
        Track(
            id = "cc_video_bunny",
            title = "Big Buck Bunny (Open Music Video)",
            artist = "Blender Foundation (CC)",
            album = "Permitted Video Archive",
            durationMs = 596_000L,
            artworkUrl = "https://images.unsplash.com/photo-1508700115892-45ecd05ae2ad?w=400",
            mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.VIDEO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP4", "720p HD", MediaType.VIDEO, "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"),
                DownloadOption("MP3", "Audio Soundtrack", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3")
            )
        ),
        Track(
            id = "cc_video_elephants",
            title = "Elephants Dream (Open Cinema)",
            artist = "Blender Foundation (CC)",
            album = "Permitted Video Archive",
            durationMs = 653_000L,
            artworkUrl = "https://images.unsplash.com/photo-1518609878373-06d740f60d8b?w=400",
            mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.VIDEO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption("MP4", "720p HD", MediaType.VIDEO, "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"),
                DownloadOption("MP3", "Audio Soundtrack", MediaType.AUDIO, "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3")
            )
        )
    )

    val categories: List<MusicCategory> = listOf(
        MusicCategory("pop", "Pop Hits", "Top charts & global hits", "pop music official audio", "#8B5CF6", "#6366F1"),
        MusicCategory("lofi", "Lo-Fi & Chill", "Study & late night beats", "lofi hip hop beats", "#3B82F6", "#06B6D4"),
        MusicCategory("edm", "Electronic & EDM", "Synthwave, house & bass", "electronic dance music", "#EC4899", "#8B5CF6"),
        MusicCategory("indie", "Indonesian Indie", "Local acoustic & indie gems", "lagu indie indonesia", "#10B981", "#059669"),
        MusicCategory("rock", "Rock & Alternative", "Classic & modern guitars", "rock music hits", "#F59E0B", "#EF4444"),
        MusicCategory("jazz", "Jazz & Acoustic", "Warm coffeehouse vibes", "smooth jazz instrumental", "#6366F1", "#1D4ED8")
    )
}
