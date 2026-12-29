package com.music.bitchord.data

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.AccountChannel
import com.music.bitchord.data.model.isNonVideoUploadTitle
import com.music.bitchord.data.model.isSelfBadgingOfficialVideo
import com.music.bitchord.data.model.isOfficialVideoChannel
import com.music.bitchord.data.model.officialVideoVerdict
import com.music.bitchord.data.model.isExactArtistMatch
import com.music.bitchord.data.model.normalizedArtistName
import com.music.bitchord.data.model.ArtistPage
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.HomeFeed
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.playlistMoves
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.SongMenu
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.VersionTimeMap
import com.music.bitchord.data.model.WatchTarget
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Suspend API over Innertube. Every call returns a Result so the UI can show a real error. */
object YtMusicRepository {

    private const val TAG = "BitChord"
    private val moodGenreShelfCache = ConcurrentHashMap<String, List<HomeShelf>>()
    // Includes unchanged video fallbacks as well as successful matches. The
    // queue prefetcher asks before a track becomes current; remembering its
    // answer makes the eventual player switch use the exact rendition whose
    // bytes were warmed, without repeating a 10–30 second catalogue search.
    private val audioVersionCache = ConcurrentHashMap<String, Song>()
    // Cache for video version lookups from audio tracks (null means no video found).
    private val videoVersionCache = ConcurrentHashMap<String, Song?>()
    // Spotify-style video badge answers, by audio track id, with when
    // each was settled. Fork: these used to live only in memory — a
    // "no" for five minutes, a "yes" for the process — so every cold
    // start re-asked YouTube about every track on screen, two requests
    // apiece, and an album's badges took minutes to land. Answers are
    // now kept on disk too ([officialVideoCacheFile]): a yes for half
    // a year (an official video does not un-happen), a settled no for
    // a day (long enough that reopening an album asks nothing, short
    // enough that a video released this week still badges soon). A
    // no that never settled — the search failed — is still never
    // remembered at all.
    private val officialVideoCache = ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private const val OFFICIAL_VIDEO_YES_TTL_MS = 180L * 24 * 60 * 60 * 1000
    private const val OFFICIAL_VIDEO_NO_TTL_MS = 6L * 60 * 60 * 1000
    private const val OFFICIAL_VIDEO_CACHE_MAX = 5_000

    /**
     * Where badge answers are kept between runs — the phone's files
     * directory, set by the app at startup (the same arrangement as
     * [com.music.bitchord.data.lyrics.LyricsTranslation.cacheDir]).
     * Null keeps them in memory only.
     */
    @Volatile
    var officialVideoCacheFile: File? = null

    @Volatile
    private var officialVideoCacheLoaded = false
    private val officialVideoCacheLock = Any()

    // One resolution per track, shared by everyone who asks while it
    // runs: an album page prefetches its whole track list and each
    // visible row asks for itself, and without this the same track
    // was resolved twice at once, doubling the requests competing
    // for the same answer. The scope is the repository's own, so a
    // row scrolling away cancels its wait, never the shared work.
    private val officialVideoInFlight = ConcurrentHashMap<String, Deferred<Boolean>>()
    private val officialVideoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // How many tracks resolve at once, whoever asked. One gate here
    // replaces the separate per-screen ones, which stacked: the album
    // prefetch's four and the rows' six ran side by side.
    // Four, not sixteen: an album prefetch at sixteen simultaneous
    // resolutions (two searches apiece) throttled itself — «solo
    // marca uno de cada tantos», MAYHEM's Disease and Abracadabra
    // among the missing.
    private val officialVideoGate = Semaphore(4)

    // Play counts by track id, for Apple Music's popular-track star
    // on album pages; counts only grow, so a process-lifetime cache
    // is plenty and reopening an album asks nothing again.
    private val viewCountCache = ConcurrentHashMap<String, Long>()

    // (from, to) -> YouTube's own alignment between two versions, kept for
    // both directions so switching back lines up without asking again.
    private val versionTimeMaps = ConcurrentHashMap<Pair<String, String>, VersionTimeMap>()

    fun cachedAudioVersion(videoId: String): Song? = audioVersionCache[videoId]
    fun cachedVideoVersion(videoId: String): Song? = videoVersionCache[videoId]

    /**
     * Records the audio row chosen for [videoId] by a caller that did not find
     * it through [resolveAudio] — currently an addon match from the setting
     * that replaces music videos with their tracks. Caching it here keeps the
     * next queue conversion, and a manual switch back to audio, from searching
     * again for a row that has already been picked.
     */
    fun rememberAudioVersion(videoId: String, audio: Song) {
        audioVersionCache[videoId] = audio
    }

    /** Switching [audioId] back to video returns to [video], the row it was converted from. */
    fun rememberVideoVersion(audioId: String, video: Song) {
        videoVersionCache[audioId] = video
    }

    /**
     * How a position in [fromId] maps into [toId], when YouTube Music paired
     * the two itself and said how they line up. Null for a pair found by
     * search, which still has to be measured.
     */
    fun versionTimeMap(fromId: String, toId: String): VersionTimeMap? = versionTimeMaps[fromId to toId]

    /**
     * The core personalised feed. It stays deliberately independent from the
     * optional shelves below: callers can paint this response immediately,
     * rather than making the Play page wait for every supplementary endpoint.
     *
     * FEmusic_home's own continuation token comes back, for [moreHome] —
     * signed in, it keeps paging into mood mixes and more personalised
     * shelves the same way the official app does as you scroll; signed out
     * it's empty and there's nothing more to fetch.
     *
     * [chipParams] narrows it to one of the chips across the top (Energize,
     * Workout, Relax…), as the official app does; [moreHome] pages a chip's
     * feed the same way.
     */
    suspend fun home(chipParams: String? = null): Result<HomeFeed> =
        call(if (chipParams == null) "home" else "home:chip") {
            val home = Innertube.browse("FEmusic_home", chipParams)
            HomeFeed(
                shelves = InnertubeParser.parseHome(home),
                continuation = InnertubeParser.continuationToken(home),
                chips = InnertubeParser.parseHomeChips(home),
            )
        }

    /** Recently played is rendered independently, at the top of the Play page. */
    suspend fun homeRecentlyPlayed(): Result<HomeShelf?> = call("home:recent") { recentlyPlayed() }

    /** Extra Play shelves are independently fetchable so each can appear as soon as it arrives. */
    suspend fun homeSupplement(browseId: String): Result<List<HomeShelf>> = call("home:$browseId") {
        shelvesOf(browseId)
    }

    val HOME_SUPPLEMENT_BROWSE_IDS = listOf(
        "FEmusic_new_releases",
        "FEmusic_explore",
    )

    /**
     * More Home shelves past [home]'s first page, following FEmusic_home's
     * own continuation — the lever the official app pulls as you scroll
     * rather than a fixed one-shot page. "Recently played" and
     * FEmusic_new_releases are one-shot and don't participate.
     */
    suspend fun moreHome(token: String): Result<HomeFeed> = call("home:more") {
        val response = Innertube.browseContinuation(token)
        HomeFeed(
            shelves = InnertubeParser.parseHomeContinuation(response),
            continuation = InnertubeParser.continuationToken(response),
        )
    }

    /**
     * The lead shelf: the account's listening history, newest first.
     *
     * YouTube's home already carries a "Listen again", but it ranks by how
     * *often* something has been played rather than how recently — so it keeps
     * leading with last month's favourites for days after a change of mood,
     * which reads as the feed being broken. The history feed reflects a play
     * the moment it's registered, so it's what the top of the page is built
     * from. YouTube's own shelf stays below, where its ranking is a feature.
     *
     * Signed-in only; there is no history to read as a guest.
     */
    private suspend fun recentlyPlayed(): HomeShelf? {
        val ytSongs = if (Innertube.cookie != null) {
            runCatching { fetchHistory() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val allSongs = ytSongs.distinctBy { it.videoId }.take(RECENT_LIMIT)
        if (allSongs.isEmpty()) return null
        return HomeShelf(
            title = RECENT_TITLE,
            items = allSongs.map {
                ShelfItem(
                    title = it.title,
                    subtitle = it.artist,
                    thumbnailUrl = it.thumbnailUrl,
                    videoId = it.videoId,
                    browseId = null,
                )
            },
        )
    }

    /**
     * The raw fetch behind both [recentlyPlayed] and [history]: the account's
     * listening history, newest first, one row per play collapsed to one row
     * per track.
     *
     * A track played three times today is three rows in the feed — what that
     * dedupe costs is the times, which is fine for "what you have been
     * listening to" but would matter for a log. YouTube's own page groups them
     * under Today and Yesterday headings that the shelf parser doesn't carry
     * through either.
     */
    private suspend fun fetchHistory(): List<Song> = historyLock.withLock {
        val cookie = Innertube.cookie
        // Recents and Top Picks both want the history the moment Home opens;
        // whichever asks second waits for the first and shares its answer
        // instead of sending the same request again.
        historyMemo?.takeIf { it.cookie == cookie && System.currentTimeMillis() - it.at < HISTORY_SHARE_MS }
            ?.let { return@withLock it.songs }
        InnertubeParser.collectSongsDeep(Innertube.browse(HISTORY)).distinctBy { it.videoId }
            .also { historyMemo = HistoryMemo(cookie, System.currentTimeMillis(), it) }
    }

    private val historyLock = Mutex()

    /** Two requests for the history this close together are the same request. */
    private const val HISTORY_SHARE_MS = 5_000L

    /**
     * The account's listening history, in the order YouTube Music keeps it.
     *
     * The same feed [recentlyPlayed] reads, without the truncation: that one is
     * a shelf on the home page and stops at [RECENT_LIMIT] so it stays a shelf,
     * whereas this is the page you open when twenty is not enough.
     */
    suspend fun history(): Result<List<Song>> = call("history") { fetchHistory() }

    /** Account listening history for the Recents feed. */
    suspend fun recents(): Result<List<Song>> = call("recents") {
        if (Innertube.cookie != null) {
            val history = runCatching { fetchHistory() }.getOrDefault(emptyList())
            if (history.isNotEmpty()) return@call history
        }
        emptyList()
    }

    /** Removes a track from the account's listening history via its feedback token. */
    suspend fun removeFromHistory(token: String): Result<Unit> = call("removeFromHistory") {
        Innertube.sendFeedback(token)
    }

    /** Invalidates the in-memory history cache so the next load fetches fresh data. */
    fun invalidateHistoryCache() {
        historyMemo = null
    }

    /**
     * Steps 1 and 2 of [quickPicks], off a home feed already fetched: a "Quick picks"
     * style shelf when it is a list worth playing, and every other shelf's songs after it
     * otherwise. A "Top Picks for You" shelf can be mostly album and artist cards: one
     * playable card was the car's whole Quick picks tab.
     */
    internal fun quickPicksFromHome(shelves: List<HomeShelf>, excludeSongIds: Set<String>): List<Song> {
        // 1. Direct "Quick picks" or "Mix" or "Recommendations" shelf
        val qpShelf = shelves.firstOrNull {
            it.title.contains("quick", ignoreCase = true) ||
                it.title.contains("pick", ignoreCase = true) ||
                it.title.contains("mix", ignoreCase = true) ||
                it.title.contains("recommend", ignoreCase = true)
        }
        val qpSongs = qpShelf?.items?.mapNotNull { item ->
            item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                Song(
                    videoId = vid,
                    title = item.title,
                    artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                    thumbnailUrl = item.thumbnailUrl,
                )
            }
        }.orEmpty()
        if (qpSongs.size >= MIN_QUICK_PICKS) return qpSongs

        // 2. All shelves on Home (excluding shelves mentioning recent/history, and skipping top shelf if multiple exist)
        val candidateShelves = if (shelves.size > 1) {
            shelves.drop(1).filterNot {
                it.title.contains("recent", ignoreCase = true) ||
                    it.title.contains("history", ignoreCase = true) ||
                    it.title.contains("listen again", ignoreCase = true)
            }
        } else shelves

        val homeShelfSongs = qpSongs + candidateShelves.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            }
        }

        return homeShelfSongs.distinctBy { it.videoId }
    }

    private const val MIN_QUICK_PICKS = 5

    /**
     * Recommended discovery tracks for Quick Picks, strictly excluding listening history and recents.
     * [shelves] is a home feed the caller already has; only without one is FEmusic_home fetched.
     */
    suspend fun quickPicks(
        excludeSongIds: Set<String> = emptySet(),
        shelves: List<HomeShelf>? = null,
    ): Result<List<Song>> = call("quickPicks") {
        val home = shelves ?: runCatching { InnertubeParser.parseHome(Innertube.browse("FEmusic_home")) }.getOrDefault(emptyList())

        // Each step below tops the list up rather than replacing it: a home feed of mostly
        // album and artist cards can hold a single song, and one card is no list to drive with.
        val fromHome = quickPicksFromHome(home, excludeSongIds)
        if (fromHome.size >= MIN_QUICK_PICKS) return@call fromHome

        // 3. Any shelf items on Home that have videoId
        val allHomeTrackSongs = home.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                item.videoId?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            }
        }.distinctBy { it.videoId }

        val uniqueAllHome = (fromHome + allHomeTrackSongs.filterNot { it.videoId in excludeSongIds }).distinctBy { it.videoId }
        if (uniqueAllHome.size >= MIN_QUICK_PICKS) return@call uniqueAllHome

        // 4. Explore / New releases
        val explore = runCatching { shelvesOf("FEmusic_new_releases") }.getOrDefault(emptyList())
        val exploreSongs = explore.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            }
        }.distinctBy { it.videoId }

        val topped = (uniqueAllHome + exploreSongs).distinctBy { it.videoId }
        if (topped.isNotEmpty()) return@call topped

        // 5. Fallback if everything was filtered out
        allHomeTrackSongs.ifEmpty { exploreSongs }
    }

    private const val HISTORY = "FEmusic_history"
    const val RECENT_TITLE = "Recents"

    /** Enough to scroll through, short of turning the shelf into the history page. */
    private const val RECENT_LIMIT = 20

    private suspend fun shelvesOf(browseId: String): List<HomeShelf> =
        InnertubeParser.parseHome(Innertube.browse(browseId))

    /** The server-defined mood and genre categories used by Explore. */
    suspend fun moodAndGenres(): Result<List<MoodGenreSection>> = call("moods-and-genres") {
        InnertubeParser.parseMoodAndGenres(Innertube.browse("FEmusic_moods_and_genres"))
    }

    /**
     * The playlist shelves behind one mood/genre category, cached so
     * reopening a category in the same session is instant.
     */
    suspend fun moodGenreShelves(browseId: String, params: String?): Result<List<HomeShelf>> {
        val key = "$browseId:${params.orEmpty()}"
        moodGenreShelfCache[key]?.let { return Result.success(it) }
        return call("mood-genre:$browseId") {
            InnertubeParser.parseHome(Innertube.browse(browseId, params))
        }.also { result -> result.getOrNull()?.let { moodGenreShelfCache.putIfAbsent(key, it) } }
    }

    /** One page of a search response, with the token for its next page if present. */
    data class SearchPage(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    /**
     * Fetches only the first search page. Publishing it immediately keeps the
     * search responsive; the UI asks [searchContinuation] for later pages as
     * the listener reaches the end of the list.
     */
    suspend fun searchPage(query: String, filter: SearchFilter, anonymous: Boolean = true): Result<SearchPage> =
        call("search:${filter.name}") {
            InnertubeParser.parseSearchPage(
                Innertube.search(query, filter.params, anonymous),
                includeVideos = filter == SearchFilter.VIDEOS,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    /** Fetches the next page of a search only when the result list needs it. */
    suspend fun searchContinuation(token: String, filter: SearchFilter): Result<SearchPage> = call("search:continuation") {
        InnertubeParser.parseSearchPage(
            Innertube.searchContinuation(token),
            includeVideos = filter == SearchFilter.VIDEOS,
        ).let { page ->
            SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
        }
    }

    /**
     * Compatibility helper for callers that need candidates but not a scrolling
     * result screen. Those callers need the first, most relevant page only.
     */
    suspend fun search(query: String, filter: SearchFilter): Result<List<SearchResult>> =
        searchPage(query, filter).map { it.rows }

    private fun SearchResult.identityKey(): String = when (this) {
        is SearchResult.TopTrack -> "v:${song.videoId}"
        is SearchResult.Track -> "v:${song.videoId}"
        is SearchResult.Browse -> "b:${item.browseId}"
    }

    /**
     * What YouTube Music would suggest completing [input] to, for the search
     * field's typeahead. Unfiltered on purpose: a suggestion is a query, and
     * which tab it is then run against is the user's to pick afterwards.
     */
    suspend fun searchSuggestions(input: String): Result<List<String>> =
        call("suggest") {
            InnertubeParser.parseSearchSuggestions(Innertube.searchSuggestions(input))
        }

    /**
     * Live media results for the typeahead phase: tracks, artists and albums
     * so the dropdown can show playable cards alongside text completions.
     *
     * Read from the suggestions endpoint first, signed in, the way YouTube
     * Music's own search box does it. That is the only way to get cards
     * ranked by the account's listening without filing every debounced
     * keystroke in its search history: a signed-in `search` records the
     * query, and an anonymous one answers with what is popular rather than
     * what this listener plays — which is how the cards came to be full of
     * songs the user never listens to.
     *
     * Only when the suggestions carry no cards (some short or odd prefixes)
     * does it fall back to [Innertube.searchTypeahead], the anonymous search,
     * so the dropdown still has something to play.
     */
    suspend fun searchTypeahead(input: String): Result<SearchPage> =
        call("typeahead:$input") {
            val cards = InnertubeParser.parseSearchSuggestionEntities(Innertube.searchSuggestions(input))
                .distinctBy { it.identityKey() }
            if (cards.isNotEmpty()) return@call SearchPage(cards, continuation = null)
            InnertubeParser.parseSearchPage(
                Innertube.searchTypeahead(input),
                includeVideos = false,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    /**
     * The catalogue (audio-only) release of a music-video upload: YouTube
     * Music's own pairing when it has one (see [officialVersion]), otherwise
     * a search on the title and artist, taking the closest song match.
     * Called before a video-tagged [Song] ever reaches the queue, so
     * playback, the mini player/notification, and YouTube's own history all
     * see the audio track — never the video upload's title, art or id.
     *
     * Matched through [TrackMatcher] rather than a bare title compare, for
     * the same reason [SourceResolver][com.music.bitchord.data.sources.SourceResolver]
     * does: a query for a niche title can come back with nothing that is
     * really the recording, and taking the first row regardless was landing
     * on a same-language, wrong-song hit — a Telugu folk video resolving to
     * an unrelated devotional track was reported from exactly this path.
     * [TrackMatcher.best] returning null is a normal answer, not a failure to
     * work around.
     *
     * Returns [song] unchanged when it isn't a video, or when nothing better
     * turns up — playing the video's own audio track beats guessing at a
     * substitute. It only runs when asked for: the player's switch, or the
     * video-to-track setting, never otherwise as part of queueing or playback.
     *
     * "Nothing turned up" is only remembered when the searches actually
     * answered. A search that failed says nothing about the song, and caching
     * it left the track on its video for the rest of the session.
     *
     * [search] already drops video rows from its results (see
     * [InnertubeParser.parseSearch]), so every candidate here is audio-only
     * without a second check.
     */
    suspend fun resolveAudio(song: Song): Song {
        if (!song.isVideo) return song
        audioVersionCache[song.videoId]?.let { return it }
        officialVersion(song, wantAudio = true)?.let { audio ->
            audioVersionCache[song.videoId] = audio
            return audio
        }
        val target = TrackMatcher.targetOf(song)
        var searchFailed = false
        for (query in TrackMatcher.queries(target)) {
            val candidates = search(query, SearchFilter.SONGS)
                .onFailure { searchFailed = true }
                .getOrNull()
                ?.filterIsInstance<SearchResult.Track>()
                ?.map { it.song }
                .orEmpty()
            TrackMatcher.best(candidates, target)?.let { match ->
                Log.d(TAG, "audio switch: '${song.title}' -> '${match.title}' ($query)")
                audioVersionCache[song.videoId] = match
                return match
            }
            // Music-video timing is visual timing, not the audio release's
            // timing. The manual switch may therefore use the exact official
            // song/artist match even when the video has a long intro or outro.
            TrackMatcher.bestOfficialAudioForVideo(candidates, target)?.let { match ->
                Log.d(TAG, "audio switch: accepted video/runtime drift '${song.title}' -> '${match.title}' ($query)")
                audioVersionCache[song.videoId] = match
                return match
            }
        }
        Log.w(TAG, "audio switch: no official song match for '${song.title}' by '${song.artist}'")
        if (!searchFailed) audioVersionCache[song.videoId] = song
        return song
    }

    /**
     * The inverse of [resolveAudio]: finds the video/music-video version of an
     * audio-only track, used when switching back from audio to video.
     * Resolves an audio-only track to its video version.
     *
     * This is the inverse of [resolveAudio] - it finds the music video
     * for a catalogue track. Returns null when no video version is found.
     */
    /**
     * Whether this catalogue track has an official music video — the
     * Spotify-style badge on album rows, whose tracks are audio
     * uploads and so never say so themselves. Asked of the video
     * search and YouTube's own pairing (see [resolveOfficialVideo]),
     * under the strict official-video title filter either way.
     * Answers are remembered on disk, so reopening an album — or the
     * app — asks nothing again.
     */
    suspend fun hasOfficialVideo(song: Song): Boolean {
        // Fork: «no todas las canciones tienen video oficial, solo
        // deberia haber el distintivo en las que tienen video
        // oficial de youtube». OMV typing alone badged nearly every
        // song — YouTube types official-audio uploads OMV too, and
        // strips the «(Official Audio)» that would give them away —
        // so a row badges itself only when its title says official
        // (music) video. A plain-titled video upload is judged on
        // its raw YouTube title ([hasOfficialVideoUpload]); a
        // catalogue track on its paired/searched candidate, judged
        // the same way below. MAYHEM is the standing test: Disease,
        // Abracadabra and Die With A Smile badge, the other eleven
        // — official audio, every one — do not.
        if (isSelfBadgingOfficialVideo(
                song.isOfficialMusicVideo, song.isVideo, song.title,
            )
        ) {
            rememberOfficialVideo(song.videoId, true)
            return true
        }
        if (song.isPodcast) return false
        if (song.isVideo) {
            return hasOfficialVideoUpload(song.videoId, song.title, song.artist)
        }
        return hasOfficialVideo(song.videoId, song)
    }

    /**
     * Whether this upload itself is the official music video, judged
     * on its raw YouTube title and channel ([officialVideoVerdict]) —
     * for a video row whose cleaned title says nothing either way.
     * An unanswered lookup badges nothing and remembers nothing, so
     * the row asks again next time rather than wearing a settled no.
     */
    suspend fun hasOfficialVideoUpload(
        videoId: String,
        title: String = "",
        artist: String = "",
    ): Boolean {
        if (videoId.isBlank()) return false
        cachedOfficialVideo(videoId)?.let { return it }
        val verdict = officialVideoGate.withPermit {
            verifyOfficialVideoCandidate(
                Song(videoId, title, artist, null, isVideo = true),
                artist,
            )
        } ?: return false
        rememberOfficialVideo(videoId, verdict)
        return verdict
    }

    /**
     * Judges one candidate upload by its raw YouTube title and
     * channel. Null when YouTube does not answer — unknown, which
     * the caller must not remember as a no.
     *
     * [artist] is the credit the candidate has to belong to: a fan
     * upload titled «… (Official Music Video)» states the right kind
     * and is still not the official video, so the channel (or the
     * credit YouTube Music itself gave the row, which maps a label
     * channel like HYBE LABELS back to the artist) has to name them.
     */
    private suspend fun verifyOfficialVideoCandidate(
        candidate: Song,
        artist: String,
    ): Boolean? {
        val (rawTitle, author) = Innertube.oEmbed(candidate.videoId) ?: return null
        if (!officialVideoVerdict(
                rawTitle, author, artist, candidate.isOfficialMusicVideo,
            )
        ) {
            return false
        }
        // Kind is not authority: a fan upload can title itself
        // «(Official Music Video)» too. The upload badges only
        // when YouTube Music types it OMV — its own statement that
        // this is the official video — or the channel is the
        // artist's, their label's or VEVO. The credit YouTube
        // Music gave the search row no longer vouches on its own:
        // it maps fan uploads to the artist just the same.
        return candidate.isOfficialMusicVideo ||
            isOfficialVideoChannel(author, artist)
    }

    /** [hasOfficialVideo] by id, with the row's credit for the fallback. */
    suspend fun hasOfficialVideo(
        videoId: String,
        title: String = "",
        artist: String = "",
    ): Boolean = hasOfficialVideo(
        videoId,
        Song(videoId, title, artist, null).takeIf { title.isNotBlank() },
    )

    /**
     * The badge answer already known for [videoId], without asking the
     * network — null when nothing fresh is remembered. Rows read this
     * synchronously so a known badge is on screen in the first frame
     * instead of arriving whenever a lookup lands.
     */
    fun cachedOfficialVideo(videoId: String): Boolean? {
        if (videoId.isBlank()) return null
        loadOfficialVideoCache()
        val (has, at) = officialVideoCache[videoId] ?: return null
        val ttl = if (has) OFFICIAL_VIDEO_YES_TTL_MS else OFFICIAL_VIDEO_NO_TTL_MS
        return has.takeIf { System.currentTimeMillis() - at < ttl }
    }

    /** Reads the on-disk badge answers in, ahead of the first row asking. */
    fun warmOfficialVideoCache() = loadOfficialVideoCache()

    private fun loadOfficialVideoCache() {
        if (officialVideoCacheLoaded) return
        val file = officialVideoCacheFile ?: return
        synchronized(officialVideoCacheLock) {
            if (officialVideoCacheLoaded) return
            val lines = runCatching { if (file.isFile) file.readLines() else emptyList() }
                .getOrDefault(emptyList())
            val now = System.currentTimeMillis()
            for (line in lines) {
                val parts = line.split('\t')
                if (parts.size != 3) continue
                val at = parts[2].toLongOrNull() ?: continue
                val has = parts[1] == "1"
                val ttl = if (has) OFFICIAL_VIDEO_YES_TTL_MS else OFFICIAL_VIDEO_NO_TTL_MS
                if (now - at < ttl) officialVideoCache[parts[0]] = has to at
            }
            // Answers are appended as they settle, so the file grows
            // duplicates and stale entries between runs; rewrite it
            // compacted whenever it has clearly outgrown the answers
            // it holds.
            if (lines.size > officialVideoCache.size * 2 + 64) {
                writeOfficialVideoCache(file)
            }
            // Only once the answers are actually in: a caller that
            // checks the flag before taking the lock must never see
            // a half-read cache and ask the network instead.
            officialVideoCacheLoaded = true
        }
    }

    /** Caller holds [officialVideoCacheLock]. */
    private fun writeOfficialVideoCache(file: File) {
        val entries = officialVideoCache.entries
            .sortedByDescending { it.value.second }
            .take(OFFICIAL_VIDEO_CACHE_MAX)
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(
                entries.joinToString("\n") { (id, answer) ->
                    "$id\t${if (answer.first) 1 else 0}\t${answer.second}"
                } + if (entries.isEmpty()) "" else "\n",
            )
        }
    }

    /** Remembers a settled badge answer in memory and on disk. */
    private fun rememberOfficialVideo(videoId: String, has: Boolean) {
        val at = System.currentTimeMillis()
        officialVideoCache[videoId] = has to at
        val file = officialVideoCacheFile ?: return
        synchronized(officialVideoCacheLock) {
            // Appended, not rewritten: an album settling eleven
            // answers at once should not rewrite the whole file
            // eleven times. Load-time compaction keeps it bounded.
            runCatching {
                file.parentFile?.mkdirs()
                file.appendText("$videoId\t${if (has) 1 else 0}\t$at\n")
            }
        }
    }

    private suspend fun hasOfficialVideo(videoId: String, song: Song?): Boolean {
        if (videoId.isBlank()) return false
        cachedOfficialVideo(videoId)?.let { return it }
        // A cached video version badges only once its raw title has
        // been judged an official music video; the version the
        // player's Song/Video switch found is very often the
        // official audio, which is not a badge.
        cachedVideoVersion(videoId)?.takeIf { it.isVideo }?.let { cached ->
            if (verifyOfficialVideoCandidate(cached, song?.artist.orEmpty()) == true) {
                rememberOfficialVideo(videoId, true)
                return true
            }
        }
        // Shared with every other asker for this track — see
        // [officialVideoInFlight]. The first asker's credit is the
        // one resolved with; rows and pages alike ask with the
        // track's own title and artist.
        val probe = song ?: Song(videoId, "", "", null)
        val deferred = officialVideoInFlight.computeIfAbsent(videoId) { id ->
            officialVideoScope.async {
                officialVideoGate.withPermit { kotlinx.coroutines.withTimeoutOrNull(45_000L) { resolveOfficialVideo(id, probe) } ?: false }
            }.also { running ->
                running.invokeOnCompletion { officialVideoInFlight.remove(id, running) }
            }
        }
        return deferred.await()
    }

    /**
     * Asks YouTube whether [probe] has an official music video.
     *
     * Candidates come from YouTube's own Song/Video pairing first —
     * the exact relationship the badge claims — and then from the
     * video search, exact core title and shared artist only. Neither
     * source badges on its own any more: the pairing points at the
     * official audio for most album tracks, and search types that
     * same audio OMV, so both badged nearly a whole album (MAYHEM:
     * eleven official audios wearing the badge beside the three
     * real videos). Every candidate is judged on its raw YouTube
     * title and channel instead ([verifyOfficialVideoCandidate]),
     * where «(Official Audio)» and «(Official Music Video)» are
     * still written out. A vetoed candidate does not settle the
     * track — the search may still surface the real video behind
     * the audio — and an unanswered judgement settles nothing.
     */
    private suspend fun resolveOfficialVideo(videoId: String, probe: Song): Boolean {
        var unknown = false
        // One judgement per candidate, however many routes surface
        // it: the paired upload and both searches routinely return
        // the same official audio, and judging it three times —
        // three oEmbed asks — is how an album of mostly audio-only
        // tracks throttled itself into missing badges.
        val judged = HashSet<String>()
        if (Innertube.cookie != null) {
            val paired = officialVersion(probe, wantAudio = false)
            if (paired != null) {
                videoVersionCache[videoId] = paired
                if (paired.isVideo && !isNonVideoUploadTitle(paired.title) &&
                    judged.add(paired.videoId)
                ) {
                    when (verifyOfficialVideoCandidate(paired, probe.artist)) {
                        true -> {
                            rememberOfficialVideo(videoId, true)
                            return true
                        }
                        null -> unknown = true
                        false -> Unit // Official audio, most likely; search on.
                    }
                }
            }
        }
        var searchSettled = false
        if (probe.title.isNotBlank() && probe.artist.isNotBlank()) {
            val target = TrackMatcher.targetOf(probe)
            // Ask for the official video by name first: a plain
            // title+artist video search surfaces lyric/audio uploads
            // ahead of it.
            val badgeQueries = buildList {
                val base = TrackMatcher.queries(target).firstOrNull()
                if (base != null) {
                    add("$base official video")
                    add(base)
                }
            }
            searchSettled = badgeQueries.isNotEmpty()
            for (query in badgeQueries) {
                var searchFailed = false
                var result = search(query, SearchFilter.VIDEOS)
                if (result.isFailure) {
                    // One retry: a throttled first ask is not a "no".
                    delay(800)
                    result = search(query, SearchFilter.VIDEOS)
                }
                val candidates = result
                    .onFailure { searchFailed = true }
                    .getOrNull()
                    ?.filterIsInstance<SearchResult.Track>()
                    ?.map { it.song }
                    ?.filter {
                        // No title gate here any more: YouTube Music
                        // cleans the packaging off, so a neutrally
                        // titled real video («bad guy») reads exactly
                        // like the official audio beside it, and the
                        // old gate threw it away before its raw
                        // title could be judged. Identity below and
                        // the raw-title verdict do the judging.
                        it.videoId != videoId && (it.isVideo || it.isOfficialMusicVideo)
                    }
                    .orEmpty()
                if (searchFailed) searchSettled = false
                // A candidate is only ever judged when its core title
                // is exactly this song's and the artist is shared; a
                // title that itself says official video may carry
                // packaging around that core.
                val exactCandidates = candidates.filter { candidate ->
                    val wanted = TrackMatcher.searchableTitle(probe.title, probe.artist)
                    val got = TrackMatcher.searchableTitle(candidate.title, candidate.artist)
                    // The matcher's own identity judgement as well
                    // as exact core title: it knows the packaging,
                    // version markers and script bridges a plain
                    // string equality misses, which is where other
                    // albums' videos were being lost.
                    val sameSong = wanted.isNotBlank() &&
                        (got == wanted || (got.contains(wanted) &&
                            com.music.bitchord.data.model.hasOfficialVideoTitle(candidate.title)) ||
                            TrackMatcher.score(candidate, target) != null)
                    sameSong &&
                        (TrackMatcher.sharesArtist(probe.artist, candidate.artist) ||
                            got.contains(TrackMatcher.primaryArtist(probe.artist)) ||
                            // Channel credits run together: LadyGagaVEVO
                            // is Lady Gaga, compacted.
                            candidate.artist.lowercase().filter { it.isLetterOrDigit() }
                                .contains(
                                    TrackMatcher.primaryArtist(probe.artist)
                                        .filter { it.isLetterOrDigit() },
                                ))
                }
                // Best first, then the rest: the top exact match is
                // often the official audio, with the real video a
                // row or two below it, so a veto moves on instead of
                // settling the track. Bounded, so a search full of
                // exact-titled uploads costs a handful of judgements.
                // A candidate whose cleaned title already states
                // lyric/audio/visualiser/live is vetoed on sight —
                // no oEmbed ask spent on it. Six judgements bound
                // the rest: the real video, when there is one,
                // sits among the first exact matches, behind the
                // audio and the lyric upload at worst.
                val ordered = (TrackMatcher.ranked(exactCandidates, target) +
                    exactCandidates).distinctBy { it.videoId }
                    .filter { !isNonVideoUploadTitle(it.title) && it.videoId !in judged }
                    .take(6)
                for (match in ordered) {
                    judged.add(match.videoId)
                    when (verifyOfficialVideoCandidate(match, probe.artist)) {
                        true -> {
                            videoVersionCache[videoId] = match
                            rememberOfficialVideo(videoId, true)
                            return true
                        }
                        null -> unknown = true
                        false -> Unit
                    }
                }
            }
        }
        // No Apple witness here, however tempting: Apple's
        // music-video catalogue lists album visualisers as music
        // videos — «Garden Of Eden», «WILDFLOWER» and «bye» all sit
        // in it with no official video behind them — so asking it
        // badged whole albums again (vc92, cache v8). YouTube's raw
        // title and channel are the only witness that states what
        // kind of upload a candidate actually is.
        // A search that failed, a judgement YouTube did not answer,
        // and a row with no credit to search with all say nothing
        // about the song; only a settled "no" is remembered.
        if (searchSettled && !unknown) rememberOfficialVideo(videoId, false)
        return false
    }

    /**
     * The album tracks Apple Music would star: the most played few,
     * by each upload's own play count. Three or four on a full
     * album, fewer on a short one, none when the counts do not come
     * back for at least half the tracks — a star guessed from a
     * partial answer would mark the wrong songs. Cached per track,
     * so reopening the album asks nothing again.
     */
    suspend fun popularTrackIds(songs: List<Song>): Set<String> {
        val tracks = songs.filter { !it.isPodcast && it.videoId.isNotBlank() }
        if (tracks.size < 4) return emptySet()
        val gate = kotlinx.coroutines.sync.Semaphore(4)
        val counts = coroutineScope {
            tracks.map { song ->
                async {
                    val cached = viewCountCache[song.videoId]
                    val count = cached ?: gate.withPermit {
                        Innertube.viewCount(song.videoId)
                    }?.also { viewCountCache[song.videoId] = it }
                    song.videoId to count
                }
            }.awaitAll()
        }.mapNotNull { (id, count) -> count?.let { id to it } }
        if (counts.size < tracks.size / 2) return emptySet()
        val starCount = when {
            tracks.size >= 12 -> 4
            tracks.size >= 7 -> 3
            else -> 2
        }
        return counts.sortedByDescending { it.second }
            .take(starCount)
            .filter { it.second > 0 }
            .map { it.first }
            .toSet()
    }

    suspend fun resolveVideo(song: Song): Song? {
        if (song.isVideo) return null
        videoVersionCache[song.videoId]?.let { return it }
        officialVersion(song, wantAudio = false)?.let { video ->
            videoVersionCache[song.videoId] = video
            return video
        }
        val target = TrackMatcher.targetOf(song)
        for (query in TrackMatcher.queries(target)) {
            val candidates = search(query, SearchFilter.VIDEOS)
                .getOrNull()
                ?.filterIsInstance<SearchResult.Track>()
                ?.map { it.song }
                .orEmpty()
            TrackMatcher.best(candidates, target)?.let { match ->
                Log.d(TAG, "video switch: '${song.title}' -> '${match.title}' ($query)")
                videoVersionCache[song.videoId] = match
                return match
            }
        }
        Log.w(TAG, "video switch: no video match for '${song.title}' by '${song.artist}'")
        videoVersionCache[song.videoId] = null
        return null
    }

    /**
     * The other version of [song] as YouTube Music pairs it — the pairing
     * behind its own Song/Video switch — or null when it offers none. Asked
     * before any search, because this is an answer rather than a guess: the
     * search can land on a same-titled cover or a different release, this
     * cannot. Its time map, when there is one, is kept for the service, so
     * the swap seeks straight to the matching moment instead of measuring it.
     *
     * Signed out, YouTube pairs nothing, so the request is not made at all.
     */
    private suspend fun officialVersion(song: Song, wantAudio: Boolean): Song? {
        if (Innertube.cookie == null) return null
        val pair = try {
            InnertubeParser.parseVersionPair(Innertube.next(song.videoId), song.videoId, wantAudio)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "version pair lookup failed for '${song.title}': ${e.message}")
            null
        } ?: run {
            Log.d(TAG, "version pair: YouTube pairs nothing with '${song.title}'")
            return null
        }
        pair.timeMap?.let { map ->
            versionTimeMaps[song.videoId to pair.song.videoId] = map
            versionTimeMaps[pair.song.videoId to song.videoId] = map.inverted()
        }
        Log.d(
            TAG,
            "version pair: '${song.title}' -> '${pair.song.title}' (${pair.song.videoId}), " +
                "segments=${pair.timeMap?.segments?.size ?: 0}",
        )
        return pair.song
    }

    /** Signed-in profile for the settings header. Null when signed out. */
    suspend fun account(): Result<Account> = call("account") {
        InnertubeParser.parseAccount(Innertube.accountMenu())
            ?: error("No account details")
    }

    /**
     * The channels this login can act as — its own, plus any brand channels.
     *
     * Two endpoints are asked in turn because either can come back with an
     * envelope holding no `accountItem` at all, and the two do not fail
     * together: `accounts_list` is the first-party route and the switcher is
     * what youtube.com's own avatar menu uses. An empty list from the first is
     * not an answer, it is a shape this parser didn't recognise, so it is
     * treated the same as a failure and the other route is tried.
     */
    suspend fun accountChannels(): Result<List<AccountChannel>> = call("channels") {
        val viaInnertube = runCatching {
            InnertubeParser.parseAccountChannels(Innertube.accountsList())
        }.onFailure { Log.w(TAG, "accounts_list unavailable: ${it.message}") }
            .getOrNull()
            .orEmpty()
        if (viaInnertube.isNotEmpty()) return@call viaInnertube
        InnertubeParser.parseAccountChannels(Innertube.accountSwitcher())
    }

    /**
     * The whole library in one shot — requires a signed-in session.
     *
     * YouTube Music has no single "my library" feed: Liked Music is the `LM`
     * auto-playlist, the songs added to the library are a separate feed, and
     * every saved collection has its own browse id. They're fetched in
     * parallel and a feed that fails or is simply empty (a fresh account has
     * no saved albums) is dropped rather than failing the whole page.
     */
    suspend fun library(): Result<LibraryPage> = call("library") {
        coroutineScope {
            // Liked Music is read one page at a time. The first page is what
            // the Library tab needs to fill and is published straight away;
            // the rest of the collection is synced into LikeState in the
            // background, so a liked track past the first page still reads as
            // liked without holding this page open behind the whole list —
            // see [syncLikedMusic] and MainViewModel's fetchLibrary.
            val liked = async { browseSongs(LIKED_MUSIC).getOrNull() }
            val added = async { runCatching { songsPaged(LIBRARY_SONGS) }.getOrDefault(emptyList()) }
            val shelves = LIBRARY_FEEDS
                .map { (title, browseId) ->
                    async {
                        HomeShelf(title, runCatching { libraryItemsPaged(browseId) }.getOrDefault(emptyList()))
                    }
                }
                .awaitAll()
                .filter { it.items.isNotEmpty() }

            val likedPage = liked.await()
            val likedSongs = likedPage?.songs.orEmpty()
            val likedIds = likedSongs.mapTo(HashSet()) { it.videoId }
            LikeState.seedLiked(likedIds)
            LibraryPage(
                likedSongs = likedSongs,
                // Thumbs-up'd tracks are also in the library feed; only what
                // the "Liked Music" list doesn't already cover is worth a
                // second section.
                librarySongs = added.await().filterNot { it.videoId in likedIds },
                shelves = shelves,
                likedContinuation = likedPage?.continuation,
            )
        }
    }

    /**
     * Finishes syncing the liked collection into [LikeState], following
     * [firstToken] page by page until the feed runs dry.
     *
     * Unlike [songsPaged]'s [MAX_PAGES], this is deliberately unbounded: it
     * seeds only video ids (not the full [Song]s), so syncing a long Liked
     * Music library stays cheap, and stopping at a page cap would leave every
     * liked track past that page reading as "not liked" — the very symptom
     * #219 reported.
     *
     * [loadNext] is injectable so the pagination loop is unit-testable; the
     * default reads through [moreSongs] and stops on a failed page rather
     * than surfacing an error for a background sync. Cancellation is
     * cooperative and the caller (a ViewModel scope in the app) decides when
     * this outlives its usefulness.
     *
     * Guards only against a token repeating — a page pointing back at one
     * already read, which would otherwise spin forever — rather than a page
     * count, since a genuinely large library is exactly what this exists to
     * keep reading.
     */
    suspend fun syncLikedMusic(
        firstToken: String?,
        loadNext: suspend (String) -> SongPage? = { moreSongs(it).getOrNull() },
    ) {
        if (firstToken == null) return
        val seen = HashSet<String>()
        var next: String? = firstToken
        while (next != null && seen.add(next)) {
            val page = loadNext(next) ?: return
            LikeState.seedLiked(page.songs.mapTo(HashSet()) { it.videoId })
            next = page.continuation
        }
    }

    /**
     * What YouTube Music would play on after [videoId]. Feeds AutoPlay; the
     * seed track itself comes back first, so callers filter what they have.
     * [preferVideo] takes each song YouTube pairs with its music video as the
     * video — a station played on from a video stays videos.
     */
    suspend fun radio(videoId: String, preferVideo: Boolean = false): Result<List<Song>> =
        call("radio:$videoId:$preferVideo") {
            InnertubeParser.parseWatchQueue(Innertube.next(videoId), preferVideo = preferVideo)
        }

    /**
     * The page of the artist called exactly [name], or null when there is none.
     *
     * YouTube does not link every credited artist. On a real two-artist track
     * the byline and even the album header linked only the first name, so
     * there is no channel behind the second name anywhere in the response. A
     * name is all that is left, and the first search hit for one is not it: ask
     * for `2115` and the results are White 2115, Bedoes 2115, Blacha 2115 and
     * Kuqe 2115, four different people.
     *
     * So a hit is accepted only when its own title is the name asked for. That
     * one rule is the whole of the safety here: `Monday Waxie` finds its page,
     * and `2115` finds nothing and opens nothing rather than somebody else.
     * Asking for `Mate` can land on either of two artists of that name, which
     * is the honest answer to an ambiguous question rather than a wrong one.
     */
    suspend fun findArtistPageId(name: String): Result<String?> = call("artistByName:$name") {
        if (normalizedArtistName(name).isEmpty()) return@call null
        val filter = SearchFilter.ARTISTS
        InnertubeParser.parseSearchPage(Innertube.search(name, filter.params)).rows
            .filterIsInstance<SearchResult.Browse>()
            .map { it.item }
            .firstOrNull { it.type == BrowseType.ARTIST && isExactArtistMatch(it.title, name) }
            ?.browseId
    }

    /**
     * The artist and album pages a track links out to.
     *
     * Search rows carry them, but home cards and anything already sitting in a
     * queue often don't — and the credits in the player have to lead somewhere
     * either way. A track's own watch queue entry always names both.
     */
    /**
     * Fork v9: resolved album/artist links per track, kept for the session.
     * The song menu used to pay a full watch-queue request every time it
     * opened — "Open album" and "Open artist" sat greyed with a spinner
     * while it landed, and reopening the same song's menu paid again. A
     * track's album and artist do not change, so successes are cached and
     * concurrent asks for the same track share one request; failures are
     * not kept, so they retry.
     */
    private val trackLinksCache = ConcurrentHashMap<String, Song>()
    private val trackLinksInFlight = ConcurrentHashMap<String, Deferred<Result<Song>>>()
    private val trackLinksScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The cached links for [videoId], synchronously, or null if unresolved. */
    fun cachedTrackLinks(videoId: String): Song? = trackLinksCache[videoId]

    suspend fun trackLinks(videoId: String): Result<Song> {
        trackLinksCache[videoId]?.let { return Result.success(it) }
        val deferred = trackLinksInFlight.computeIfAbsent(videoId) {
            trackLinksScope.async {
                call("links:$videoId") {
                    InnertubeParser.parseWatchQueue(Innertube.next(videoId))
                        .firstOrNull { it.videoId == videoId }
                        ?: error("no watch entry for $videoId")
                }.also { result ->
                    result.getOrNull()?.let { song ->
                        if (trackLinksCache.size > 512) trackLinksCache.clear()
                        trackLinksCache[videoId] = song
                    }
                    trackLinksInFlight.remove(videoId)
                }
            }
        }
        return deferred.await()
    }

    /**
     * One page of a browse feed's tracks, and the token for the page after
     * it — null once there is nothing more. [suggested] is only ever
     * non-empty for a playlist page — see [InnertubeParser.parsePlaylistShelf].
     */
    data class SongPage(
        val songs: List<Song>,
        val continuation: String?,
        val suggested: List<Song> = emptyList(),
        /**
         * Whether the release this page describes is in the library. Only the
         * first page can answer — a continuation carries rows and nothing else
         * — so it is null from [moreSongs] and must not overwrite what
         * [browseSongs] already established.
         */
        val library: LibraryState? = null,
        /**
         * Whether this page's playlist is one the account made rather than one
         * it saved — see [InnertubeParser.parsePlaylistOwned]. Null for an
         * album, a continuation, or a page that doesn't say.
         */
        val owned: Boolean? = null,
        /**
         * What the page calls itself — only needed by callers that opened it
         * with nothing but a browse id, i.e. a tapped link. Null on a
         * continuation, which carries rows and no header.
         */
        val header: InnertubeParser.BrowseHeader? = null,
        /**
         * The editorial blurb YouTube Music writes for the release, when it
         * has one — see [InnertubeParser.parseDescription]. Null from a
         * continuation, same as [header].
         */
        val description: String? = null,
    )

    /**
     * The first page of an album/playlist's tracks, and nothing more.
     *
     * Deliberately not the whole list. Following every continuation before
     * returning meant a long playlist spent up to ten round trips showing a
     * spinner, when every row needed to fill the first screenful was in the
     * first response. The rest arrives behind a page that is by then already
     * being read — see [moreSongs].
     */
    suspend fun browseSongs(browseId: String): Result<SongPage> = call("browse:$browseId") {
        val response = Innertube.browse(browseId)
        val page = if (browseId.startsWith("MPREb")) {
            albumPageOf(response)
        } else {
            pageOf(response)
        }
        // Only a playlist has an owner in the sense that matters — see
        // parsePlaylistOwned — and only its own first response can be asked.
        if (!browseId.startsWith("VL")) page
        else page.copy(owned = InnertubeParser.parsePlaylistOwned(response))
    }

    /**
     * Joins an album's metadata page to its authoritative track listing.
     *
     * Catalogue album pages sometimes carry only a handful of preview rows.
     * Their header play action names a backing playlist containing every track,
     * so read songs and pagination from there while retaining the richer album
     * header and controls from the original response.
     *
     * Only when that playlist is actually the better listing — see
     * [albumPlaylistOf]. Otherwise the album's own rows stand.
     */
    private suspend fun albumPageOf(albumResponse: JsonObject): SongPage {
        val metadata = pageOf(albumResponse)
        val playlist = albumPlaylistOf(albumResponse, metadata.songs.size) ?: return metadata
        return pageOf(playlist).copy(
            library = metadata.library,
            header = metadata.header,
            description = metadata.description,
        )
    }

    /**
     * The first response of the playlist backing an album, or null when the
     * album page's own rows are the better listing.
     *
     * Not every backing playlist can be browsed. Drake's "Views"
     * (`MPREb_g9nBVaaauTA`) names `OLAK5uy_mmdeq…` in its play button, and
     * browsing that answers 200 with no `contents` at all — only a `noindex`
     * microformat — while the album page itself lists all twenty tracks.
     * Swapping the playlist in unconditionally showed such an album empty.
     *
     * Row counts alone can't decide it, though: an album page stops at 200
     * rows with no continuation, while its playlist pages 100 at a time —
     * `MPREb_pCTElvzIlpy` is 200 rows on the album, 100 + a token on the
     * playlist, and 233 once that is followed. So the album's rows win only
     * when the playlist has fewer *and* nothing more to page.
     */
    private suspend fun albumPlaylistOf(albumResponse: JsonObject, albumRows: Int): JsonObject? {
        val playlistId = InnertubeParser.parseAlbumPlaylistId(albumResponse) ?: return null
        val response = try {
            Innertube.browse("VL${playlistId.removePrefix("VL")}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "album playlist $playlistId failed, keeping album rows: ${e.message}")
            return null
        }
        val shelf = InnertubeParser.parsePlaylistShelf(response)
        val rows = (shelf?.songs ?: InnertubeParser.collectSongsDeep(response)).size
        val more = (shelf?.continuation ?: InnertubeParser.continuationToken(response)) != null
        if (rows < albumRows && !more) {
            Log.w(TAG, "album playlist $playlistId has $rows rows vs album's $albumRows, keeping album rows")
            return null
        }
        return response
    }

    /** The page [SongPage.continuation] points at. */
    suspend fun moreSongs(token: String): Result<SongPage> = call("browse:more") {
        pageOf(Innertube.browseContinuation(token), showByToken[token])
    }

    /**
     * The podcast each continuation token pages through — see
     * [InnertubeParser.podcastShow].
     *
     * Kept here rather than handed back with the token, because a token goes
     * on to places that know nothing about podcasts — the detail page's
     * fill-in, the playback service's own paging — and each of them only ever
     * calls [moreSongs] with it.
     */
    private val showByToken = ConcurrentHashMap<String, String>()

    /**
     * Whether [browseId] is a playlist the account made — see
     * [InnertubeParser.parsePlaylistOwned].
     *
     * The same question [browseSongs] answers on the way past, asked on its own
     * by whatever needs it without a page open: holding a playlist card offers
     * Rename and Delete, and the card itself cannot say whether either applies.
     * The rows it fetches are thrown away, which is the price of one request for
     * a menu that would otherwise have to guess.
     */
    suspend fun playlistOwned(browseId: String): Result<Boolean?> = call("owner:$browseId") {
        InnertubeParser.parsePlaylistOwned(Innertube.browse(browseId))
    }

    /** [show] is the podcast a continuation [response] pages through, if any — see [showByToken]. */
    private fun pageOf(response: JsonObject, show: String? = null): SongPage {
        val library = InnertubeParser.parseLibraryState(response)
        val header = InnertubeParser.parseBrowseHeader(response)
        // A playlist page is scoped to its own shelf so its "Suggested
        // tracks" never read as songs the user added — see
        // parsePlaylistShelf. Anything else (album, library, history,
        // podcast) has no such shelf, and falls back to the layout-agnostic walk.
        InnertubeParser.parsePlaylistShelf(response)?.let { shelf ->
            return SongPage(shelf.songs, shelf.continuation, shelf.suggested, library, header = header)
        }
        val podcast = InnertubeParser.podcastShow(response) ?: show
        val continuation = InnertubeParser.continuationToken(response)
        if (podcast != null && continuation != null) showByToken[continuation] = podcast
        return SongPage(
            // One response can name the same track twice — an album page that
            // also carries a "you might also like" shelf, say. Collecting into a
            // map used to take care of that; paging by hand means saying so.
            songs = InnertubeParser.collectSongsDeep(response, podcast).distinctBy { it.videoId },
            continuation = continuation,
            library = library,
            header = header,
            description = InnertubeParser.parseDescription(response),
        )
    }

    /**
     * The complete track listing behind an album or playlist browse id.
     *
     * The whole list rather than [browseSongs]' first page, because the callers
     * are the ones that act on all of it at once — "Add to queue" on a card
     * whose page was never opened. Queueing the first hundred rows of a
     * three-hundred-track playlist and calling it the playlist would be a
     * quieter kind of wrong than failing outright.
     *
     * Takes as long as the list is long — see [songsPaged].
     */
    suspend fun allSongs(browseId: String): Result<List<Song>> = call("all:$browseId") {
        songsPaged(browseId).ifEmpty { error("No tracks here") }
    }

    /**
     * Every track behind a browse id, following continuations.
     *
     * A playlist page returns its first ~100 rows and a token for the rest, so
     * a long list otherwise arrives silently truncated. Capped at
     * [MAX_PAGES] so a runaway feed can't hold the UI open forever, and a
     * failed page keeps whatever was already collected.
     *
     * Holds its caller until the last page lands, so it belongs behind things
     * nobody is watching — the library sync, an artist's back catalogue. For
     * anything a screen is waiting on, use [browseSongs] and [moreSongs].
     */
    private suspend fun songsPaged(browseId: String): List<Song> {
        val out = LinkedHashMap<String, Song>()
        var response = Innertube.browse(browseId)
        if (browseId.startsWith("MPREb")) {
            val albumRows = InnertubeParser.collectSongsDeep(response).size
            albumPlaylistOf(response, albumRows)?.let { response = it }
        }
        var page = 1
        // Named by the first page alone; see [InnertubeParser.podcastShow].
        val show = InnertubeParser.podcastShow(response)
        while (true) {
            // Same shelf-scoping as pageOf: a playlist (Liked Music and the
            // Library Songs auto-playlist included) is read from its own
            // shelf so a trailing "Suggested tracks" shelf never joins in.
            val shelf = InnertubeParser.parsePlaylistShelf(response)
            (shelf?.songs ?: InnertubeParser.collectSongsDeep(response, show)).forEach { out[it.videoId] = it }
            val token = shelf?.continuation ?: InnertubeParser.continuationToken(response)
            if (token == null || page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    /**
     * Every saved library card behind a feed browse id, following continuations.
     *
     * The library shelves are capped by YouTube's first page just like search:
     * playlists, albums and artists often stop at about twenty-five rows unless
     * their feed continuation is followed. These are background library loads,
     * so collecting the full bounded set before publishing is preferable to a
     * shelf that looks complete and silently is not.
     */
    private suspend fun itemsPaged(browseId: String, params: String? = null): List<ShelfItem> {
        val out = LinkedHashMap<String, ShelfItem>()
        var response = Innertube.browse(browseId, params)
        var page = 1
        while (true) {
            val parsed = InnertubeParser.parseLibraryItemPage(response)
            parsed.items.forEach { item ->
                val key = item.browseId ?: item.videoId ?: "${item.title}\n${item.subtitle}"
                out.putIfAbsent(key, item)
            }
            val token = parsed.continuation ?: break
            if (page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    private suspend fun libraryItemsPaged(browseId: String): List<ShelfItem> = itemsPaged(browseId, null)

    const val MAX_PAGES = 10

    /**
     * Liked Music: the `LM` auto-playlist, addressed as a playlist browse id.
     * Public because it is also the page a track has to disappear from the
     * moment it stops being liked — see MainViewModel's `dropFromLikedLists`.
     */
    const val LIKED_MUSIC = "VLLM"

    /** Songs explicitly added to the library — distinct from Liked Music. */
    private const val LIBRARY_SONGS = "FEmusic_liked_videos"

    /** Saved and own playlists; also what the "add to playlist" picker lists. */
    private const val LIBRARY_PLAYLISTS = "FEmusic_liked_playlists"

    /**
     * What the playlists shelf is called in a [LibraryPage].
     *
     * Coined here, and named here rather than spelt out at each use, because it
     * is the only shelf in the library anything else looks for by name: it is
     * the one the create tile leads (see LibraryScreen) and the one a rename or
     * a delete has to reach into (see MainViewModel's `editPlaylistShelf`).
     * Three copies of a bare "Playlists" is three places a retitling silently
     * turns those features off.
     */
    const val PLAYLISTS_SHELF = "Playlists"

    private val LIBRARY_FEEDS = listOf(
        PLAYLISTS_SHELF to LIBRARY_PLAYLISTS,
        "Albums" to "FEmusic_liked_albums",
        "Artists" to "FEmusic_library_corpus_track_artists",
        "Subscriptions" to "FEmusic_library_corpus_artists",
        "Podcasts" to "FEmusic_library_non_music_audio_list",
    )

    // ---- Writes -------------------------------------------------------------

    /**
     * The account's own state for one track — rating and library membership.
     *
     * Deliberately a lookup rather than something cached with the [Song]: a
     * track reaching the player through the queue has been round-tripped
     * through a MediaItem, which carries an id and little else, and the
     * feedback tokens are per-row anyway. Fetched when a menu is opened, which
     * is the only moment the answer is looked at.
     */
    suspend fun songMenu(videoId: String): Result<SongMenu> = call("menu:$videoId") {
        InnertubeParser.parseSongMenu(Innertube.next(videoId), videoId)
            ?: error("no menu for $videoId")
    }

    suspend fun rate(videoId: String, status: LikeStatus): Result<Unit> =
        call("rate:$videoId") { Innertube.rate(videoId, status) }

    /** Adds or removes a track from the library; [token] says which. */
    suspend fun setLibraryStatus(token: String): Result<Unit> =
        call("library:feedback") { Innertube.sendFeedback(token) }

    /**
     * Saves an album or playlist to the library, or removes it. [playlistId] is
     * the one the page named — see [LibraryState].
     */
    /**
     * Whether the release at [browseId] is in the library, and the playlist that
     * saving it acts on — read off the release's own page, since a card that
     * only knows the browse id has neither. Null where the page offers no save
     * button (a signed-out response, or a release YouTube marks unsaveable).
     */
    suspend fun releaseLibraryState(browseId: String): Result<LibraryState?> =
        call("library-state:$browseId") { InnertubeParser.parseLibraryState(Innertube.browse(browseId)) }

    suspend fun setSaved(playlistId: String, saved: Boolean): Result<Unit> =
        call("library:$playlistId") { Innertube.ratePlaylist(playlistId, saved) }

    /**
     * Subscribes to an artist's channel, or unsubscribes. [channelId] is the one
     * the page's own subscribe button named — see
     * [com.music.bitchord.data.model.SubscriptionState].
     */
    suspend fun setSubscribed(channelId: String, subscribed: Boolean): Result<Unit> =
        call("subscription:$channelId") { Innertube.setSubscribed(channelId, subscribed) }

    /**
     * The playlists a track can be added to. Paged because accounts with long
     * playlist collections otherwise lose everything past YouTube's first
     * library-feed response.
     */
    suspend fun userPlaylists(): Result<List<UserPlaylist>> = call("playlists") {
        InnertubeParser.parseUserPlaylists(libraryItemsPaged(LIBRARY_PLAYLISTS))
    }

    /**
     * All playlists in user library (including Liked Music and saved playlists).
     */
    suspend fun libraryPlaylists(): Result<List<ShelfItem>> = call("libraryPlaylists") {
        InnertubeParser.parseLibraryItems(Innertube.browse(LIBRARY_PLAYLISTS))
    }

    /** Creates a playlist, optionally seeded with [videoIds]; returns its id. */
    suspend fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String> = emptyList(),
    ): Result<String> = call("playlist:create") {
        Innertube.createPlaylist(title, privacy, videoIds = videoIds)
    }

    /**
     * Adds tracks to a playlist. Succeeds with the per-entry ids YouTube minted
     * for them — see [Innertube.addToPlaylist]. A caller with nothing on screen
     * to update can ignore the map; one splicing the row into a playlist it is
     * looking at needs it for the row's "remove".
     */
    suspend fun addToPlaylist(
        playlistId: String,
        videoIds: List<String>,
    ): Result<Map<String, String>> =
        call("playlist:add") { Innertube.addToPlaylist(playlistId, videoIds) }

    /** [entries] are (setVideoId, videoId) pairs — see [Song.setVideoId]. */
    suspend fun removeFromPlaylist(
        playlistId: String,
        entries: List<Pair<String, String>>,
    ): Result<Unit> = call("playlist:remove") {
        Innertube.removeFromPlaylist(playlistId, entries)
    }

    /**
     * A playlist's entries in their current order, every page of them, for
     * rearranging.
     *
     * Fetched fresh rather than read off the open page, because a reorder is
     * sent as moves relative to neighbours (see [playlistMoves]) and a list
     * that stops short of the end — the open page while it is still filling
     * in — would send the last row it has "to the end" past rows it never saw.
     * Fails when an entry comes back without the set-video-id a move has to
     * name, rather than offering to reorder something it can't.
     */
    suspend fun playlistEntries(browseId: String): Result<List<Song>> = call("entries:$browseId") {
        val out = LinkedHashMap<String, Song>()
        var response = Innertube.browse(browseId)
        var page = 1
        while (true) {
            val shelf = InnertubeParser.parsePlaylistShelf(response) ?: break
            shelf.songs.forEach { song ->
                val setVideoId = song.setVideoId ?: error("playlist entry without an id")
                out.putIfAbsent(setVideoId, song)
            }
            val token = shelf.continuation ?: break
            // Same cap as [songsPaged] — a playlist past it can't be listed
            // whole, and a partial list can't be reordered safely.
            if (page++ >= MAX_PAGES) error("playlist too long to reorder")
            response = Innertube.browseContinuation(token)
        }
        out.values.toList()
    }

    /**
     * Rearranges a playlist from [current] to [target], both its entries'
     * set-video-ids — see [playlistMoves]. Sent in batches so a large
     * rearrangement doesn't become one oversized request.
     */
    suspend fun reorderPlaylist(
        playlistId: String,
        current: List<String>,
        target: List<String>,
    ): Result<Unit> = call("playlist:reorder") {
        playlistMoves(current, target).chunked(MOVE_BATCH).forEach { batch ->
            Innertube.movePlaylistItems(playlistId, batch)
        }
    }

    private const val MOVE_BATCH = 50

    suspend fun renamePlaylist(playlistId: String, title: String): Result<Unit> =
        call("playlist:rename") { Innertube.renamePlaylist(playlistId, title) }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        call("playlist:delete") { Innertube.deletePlaylist(playlistId) }

    /**
     * Artist page. The landing page only lists ~5 songs, so the linked
     * "Top songs" playlist is fetched to fill the list out, and any linked
     * full release shelves (Albums, Singles & EPs) are fetched to populate
     * their complete discography.
     */
    suspend fun artistPage(browseId: String): Result<ArtistPage> = call("artist:$browseId") {
        val page = InnertubeParser.parseArtistPage(Innertube.browse(browseId))
        coroutineScope {
            val fullSongsDeferred = async {
                page.moreSongsBrowseId?.let { playlistId ->
                    runCatching { songsPaged(playlistId) }.getOrNull()
                }
            }
            val shelvesDeferred = page.sections.map { shelf ->
                async {
                    val moreBrowseId = shelf.moreBrowseId
                    if (moreBrowseId != null) {
                        val fullItems = runCatching {
                            itemsPaged(moreBrowseId, shelf.moreParams)
                        }.getOrNull()
                        if (!fullItems.isNullOrEmpty()) {
                            shelf.copy(items = fullItems)
                        } else {
                            shelf
                        }
                    } else {
                        shelf
                    }
                }
            }
            val fullSongs = fullSongsDeferred.await()
            val fullShelves = shelvesDeferred.awaitAll()
            val resolvedSongs = if (!fullSongs.isNullOrEmpty()) fullSongs else page.songs
            page.copy(songs = resolvedSongs, sections = fullShelves)
        }
    }

    /**
     * The artist's landing page alone — one request. [artistPage] goes on to
     * page out every song and release, which a Top Picks card has no use for:
     * it needs the header (photo, Mix and Shuffle) and the first card of each
     * shelf.
     */
    suspend fun artistLanding(browseId: String): Result<ArtistPage> = call("artistLanding:$browseId") {
        InnertubeParser.parseArtistPage(Innertube.browse(browseId))
    }

    /**
     * The queue a watch target starts — a mix, a playlist radio, or an artist's
     * Mix or Shuffle button. Music videos are dropped, as everywhere a queue is
     * built for the listener rather than picked by them.
     */
    suspend fun watchQueue(target: WatchTarget): Result<List<Song>> = call("watch:${target.playlistId}") {
        InnertubeParser.parseWatchQueue(
            Innertube.nextPlaylist(target.playlistId, target.videoId, target.params),
        ).filterNot { it.isVideo }
    }

    /**
     * A playlist's tracks as a watch queue, each one as audio where YouTube
     * can say what the audio version is. Editorial playlists list mostly
     * official videos; signed in, `next` pairs each with the song it's a
     * video of, so the song is taken directly instead of being searched for
     * when it comes to play. A row with no pair stays the video — the player's
     * own video-to-audio step still covers it.
     */
    suspend fun playlistAsAudio(playlistId: String): Result<List<Song>> = call("watchAudio:$playlistId") {
        val response = Innertube.nextPlaylist(playlistId)
        val songs = InnertubeParser.parseWatchQueue(response, preferAudio = true)
        val (pairs, audioPairs) = InnertubeParser.watchQueuePairs(response)
        Log.d(TAG, "watchAudio $playlistId rows=${songs.size} pairs=$pairs audioPairs=$audioPairs videosLeft=${songs.count { it.isVideo }}")
        songs
    }

    /**
     * The cards of the signed-in "Mixed for you" page — My Supermix, Discover
     * Mix, New Release Mix and the numbered My Mixes. Home carries the same
     * cards as a shelf, but not always on its first page; this is the page
     * that shelf's More opens, and it answers in one request.
     */
    suspend fun mixedForYou(): Result<List<ShelfItem>> = call("mixedForYou") {
        if (Innertube.cookie == null) return@call emptyList()
        InnertubeParser.parseTwoRowItemsDeep(Innertube.browse("FEmusic_mixed_for_you"))
    }

    /**
     * [mixedForYou], each card beside its English title.
     *
     * The page says what kind of mix a card is only in its title ("Discover
     * Mix", "Chill Mix 2"), and YouTube translates those titles. So the page is
     * read twice when the app is in another language: once in that language,
     * to show, and once in English, to sort by — the two matched up by the
     * mix's playlist id, which is the same in both. In English the one request
     * serves for both. If the English read fails, or a card is missing from
     * it, that card's own title stands in.
     */
    suspend fun mixedForYouKeyed(): Result<List<KeyedMix>> = call("mixedForYouKeyed") {
        if (Innertube.cookie == null) return@call emptyList()
        coroutineScope {
            val shown = async {
                InnertubeParser.parseTwoRowItemsDeep(Innertube.browse("FEmusic_mixed_for_you"))
            }
            val english = if (Innertube.currentLanguage.startsWith("en")) {
                null
            } else {
                async {
                    try {
                        InnertubeParser.parseTwoRowItemsDeep(
                            Innertube.browse("FEmusic_mixed_for_you", language = "en"),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "mixedForYou in English failed; sorting by shown titles: ${e.message}")
                        null
                    }
                }
            }
            val items = shown.await()
            val englishTitles = english?.await().orEmpty()
                .associate { (it.browseId ?: it.title) to it.title }
            items.map { KeyedMix(it, englishTitles[it.browseId ?: it.title] ?: it.title) }
                .also { mixes -> Log.d(TAG, "mixedForYou: ${mixes.joinToString { it.englishTitle }}") }
        }
    }

    /**
     * Listening history for a caller that can live with it being a minute or
     * two old — Top Picks, built right after Recents fetched the same feed.
     * Every real fetch refreshes the memo, so nothing reading [history] or
     * [recentlyPlayed] ever sees a stale copy.
     */
    suspend fun recentHistory(): Result<List<Song>> = call("history:recent") {
        if (Innertube.cookie == null) return@call emptyList()
        val memo = historyMemo
        if (memo != null && memo.cookie == Innertube.cookie &&
            System.currentTimeMillis() - memo.at < HISTORY_MEMO_MS
        ) {
            memo.songs
        } else {
            fetchHistory()
        }
    }

    private class HistoryMemo(val cookie: String?, val at: Long, val songs: List<Song>)

    @Volatile
    private var historyMemo: HistoryMemo? = null

    private const val HISTORY_MEMO_MS = 120_000L

    private suspend fun <T> call(label: String, block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching { block() }.recoverCatching { failure ->
                // Context cookies can rotate while a process is alive. Refresh
                // once and retry; never loop or silently sign the listener out.
                val rejected = failure.message?.contains("401") == true ||
                    failure.message?.contains("403") == true ||
                    failure.message?.contains("rejected", true) == true
                if (!rejected || Innertube.cookie == null) throw failure
                Log.w(TAG, "$label rejected; refreshing active session context once")
                Innertube.refreshSessionScope()
                block()
            }
                // runCatching catches Throwable, cancellation included, which
                // would turn "the user typed another letter" into a failed
                // Result and put the abandoned request's error on screen.
                // Cancellation isn't this call's to answer for.
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { Log.d(TAG, "$label ok") }
                .onFailure { Log.w(TAG, "$label failed: ${it.message}") }
        }
}
