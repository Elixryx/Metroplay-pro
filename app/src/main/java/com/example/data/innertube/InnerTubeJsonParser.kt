package com.example.data.innertube

import com.example.domain.model.AccountSession
import com.example.domain.model.BrowseCollectionDetail
import com.example.domain.model.HomeChip
import com.example.domain.model.HomeFilter
import com.example.domain.model.LyricLine
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroShelf
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.MoodGenreTile
import com.example.domain.model.ShelfKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object InnerTubeJsonParser {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    data class ParsedHomeResult(
        val chips: List<HomeChip>,
        val shelves: List<MetroShelf>,
        val continuation: String? = null
    )

    fun parseHomeBrowse(rawJson: String, likedIds: Set<String>): ParsedHomeResult {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return ParsedHomeResult(emptyList(), emptyList(), null)

        val singleCol = root.obj("contents")?.obj("singleColumnBrowseResultsRenderer")
        val firstTab = singleCol?.arr("tabs")?.firstOrNull()?.jsonObject?.obj("tabRenderer")
        val sectionList = firstTab?.obj("content")?.obj("sectionListRenderer")
            ?: root.obj("continuationContents")?.obj("sectionListContinuation")
            ?: root.obj("contents")?.obj("sectionListRenderer")

        val chips = parseHomeChips(sectionList?.obj("header")?.obj("chipCloudRenderer"))
        val continuation = sectionList?.arr("continuations")?.firstOrNull()?.asObj()
            ?.obj("nextContinuationData")?.str("continuation")
        val shelves = mutableListOf<MetroShelf>()

        val sections = sectionList?.arr("contents") ?: JsonArray(emptyList())
        sections.forEachIndexed { idx, el ->
            val obj = el.asObj() ?: return@forEachIndexed
            obj.obj("musicCarouselShelfRenderer")?.let { carousel ->
                parseMusicCarouselShelf(carousel, idx, likedIds)?.let(shelves::add)
            }
            obj.obj("musicShelfRenderer")?.let { shelf ->
                parseMusicShelf(shelf, idx, likedIds)?.let(shelves::add)
            }
            obj.obj("gridRenderer")?.let { grid ->
                parseGridShelf(grid, idx, likedIds)?.let(shelves::add)
            }
            obj.obj("itemSectionRenderer")?.arr("contents")?.forEach { inner ->
                val innerObj = inner.asObj() ?: return@forEach
                innerObj.obj("musicCarouselShelfRenderer")?.let { carousel ->
                    parseMusicCarouselShelf(carousel, idx, likedIds)?.let(shelves::add)
                }
                innerObj.obj("musicShelfRenderer")?.let { shelf ->
                    parseMusicShelf(shelf, idx, likedIds)?.let(shelves::add)
                }
                innerObj.obj("gridRenderer")?.let { grid ->
                    parseGridShelf(grid, idx, likedIds)?.let(shelves::add)
                }
            }
        }

        return ParsedHomeResult(chips = chips, shelves = shelves, continuation = continuation)
    }

    private fun parseHomeChips(chipCloud: JsonObject?): List<HomeChip> {
        if (chipCloud == null) return emptyList()
        val chips = chipCloud.arr("chips") ?: return emptyList()
        return chips.mapNotNull { el ->
            val chipRenderer = el.asObj()?.obj("chipCloudChipRenderer") ?: return@mapNotNull null
            val label = chipRenderer.runsText("text").ifBlank { return@mapNotNull null }
            val browseEp = chipRenderer.obj("navigationEndpoint")?.obj("browseEndpoint")
            val params = browseEp?.str("params")
            val filter = when {
                label.contains("Podcast", ignoreCase = true) -> HomeFilter.PODCASTS
                label.contains("Radio", ignoreCase = true) || label.contains("Live", ignoreCase = true) -> HomeFilter.LIVE_RADIO
                label.contains("Energize", ignoreCase = true) || label.contains("Relax", ignoreCase = true) ||
                    label.contains("Workout", ignoreCase = true) || label.contains("Focus", ignoreCase = true) ||
                    label.contains("Commute", ignoreCase = true) -> HomeFilter.MUSIC
                else -> HomeFilter.MUSIC
            }
            HomeChip(label = label, filter = filter, params = params)
        }
    }

    private fun parseMusicCarouselShelf(
        carousel: JsonObject,
        index: Int,
        likedIds: Set<String>
    ): MetroShelf? {
        val header = carousel.obj("header")?.obj("musicCarouselShelfBasicHeaderRenderer")
        val title = header?.runsText("title")?.ifBlank { null } ?: return null
        val subtitle = header.runsText("strapline").ifBlank { null }
        val contents = carousel.arr("contents") ?: return null

        val items = mutableListOf<MetroShelfItem>()
        contents.forEach { entry ->
            val obj = entry.asObj() ?: return@forEach
            obj.obj("musicResponsiveListItemRenderer")?.let { listItem ->
                parseResponsiveTrack(listItem, likedIds)?.let {
                    if (it.isAvailable) items.add(MetroShelfItem.TrackItem(it))
                }
            }
            obj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                parseTwoRowItem(twoRow, likedIds)?.let { item ->
                    items.add(item)
                }
            }
        }

        if (items.isEmpty()) return null

        val kind = when {
            title.contains("Quick picks", ignoreCase = true) -> ShelfKind.QUICK_PICKS
            title.contains("Live", ignoreCase = true) || title.contains("Radio", ignoreCase = true) -> ShelfKind.LIVE
            title.contains("Podcast", ignoreCase = true) || title.contains("Episode", ignoreCase = true) -> ShelfKind.PODCASTS
            title.contains("Mixed for", ignoreCase = true) || title.contains("Made for", ignoreCase = true) -> ShelfKind.MIXES
            else -> ShelfKind.CAROUSEL
        }

        return MetroShelf(
            id = "shelf_${index}_${title.hashCode()}",
            title = title,
            subtitle = subtitle,
            kind = kind,
            items = items
        )
    }

    private fun parseMusicShelf(
        shelf: JsonObject,
        index: Int,
        likedIds: Set<String>
    ): MetroShelf? {
        val title = shelf.runsText("title").ifBlank { "Library" }
        val contents = shelf.arr("contents") ?: return null
        val items = contents.mapNotNull { entry ->
            entry.asObj()?.obj("musicResponsiveListItemRenderer")?.let { item ->
                val track = parseResponsiveTrack(item, likedIds)?.takeIf { it.isAvailable }
                if (track != null) {
                    MetroShelfItem.TrackItem(track)
                } else {
                    parseResponsiveCard(item, title)?.let { MetroShelfItem.CardItem(it) }
                }
            }
        }
        if (items.isEmpty()) return null
        return MetroShelf(
            id = "mshelf_${index}_${title.hashCode()}",
            title = title,
            kind = ShelfKind.CAROUSEL,
            items = items
        )
    }

    private fun parseGridShelf(
        grid: JsonObject,
        index: Int,
        likedIds: Set<String>
    ): MetroShelf? {
        val title = grid.obj("header")?.obj("gridHeaderRenderer")?.runsText("title")
            ?.ifBlank { null } ?: "Collection"
        val items = grid.arr("items")?.mapNotNull { entry ->
            val obj = entry.asObj() ?: return@mapNotNull null
            obj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                parseTwoRowItem(twoRow, likedIds)
            }
        }.orEmpty()
        if (items.isEmpty()) return null
        return MetroShelf(
            id = "grid_${index}_${title.hashCode()}",
            title = title,
            kind = ShelfKind.CAROUSEL,
            items = items
        )
    }

    fun parseSearchSuggestions(rawJson: String): List<String> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList()
        val contents = root.arr("contents") ?: return emptyList()
        val suggestions = mutableListOf<String>()
        contents.forEach { section ->
            val renderer = section.asObj()?.obj("searchSuggestionsSectionRenderer") ?: return@forEach
            renderer.arr("contents")?.forEach { entry ->
                val suggestion = entry.asObj()?.obj("searchSuggestionRenderer")
                val text = suggestion?.runsText("suggestion")
                    ?: suggestion?.obj("navigationEndpoint")?.obj("searchEndpoint")?.str("query")
                if (!text.isNullOrBlank()) suggestions.add(text)
            }
        }
        return suggestions.distinct().take(10)
    }

    fun parseSearchResults(
        rawJson: String,
        likedIds: Set<String>
    ): Pair<List<MetroTrack>, List<MetroCardItem>> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList<MetroTrack>() to emptyList()

        val tracks = mutableListOf<MetroTrack>()
        val cards = mutableListOf<MetroCardItem>()

        val sectionList = root.obj("contents")
            ?.obj("tabbedSearchResultsRenderer")
            ?.arr("tabs")?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")?.obj("content")?.obj("sectionListRenderer")
            ?: root.obj("contents")?.obj("sectionListRenderer")
            ?: root.obj("continuationContents")?.obj("musicShelfContinuation")

        val sections = sectionList?.arr("contents") ?: JsonArray(emptyList())
        sections.forEach { sectionEl ->
            val sectionObj = sectionEl.asObj() ?: return@forEach
            sectionObj.obj("musicCardShelfRenderer")?.let { cardShelf ->
                val title = cardShelf.runsText("title")
                val subtitle = cardShelf.runsText("subtitle")
                val art = extractThumbnail(cardShelf.obj("thumbnail"))
                val onTap = cardShelf.obj("onTap")
                val videoId = onTap?.obj("watchEndpoint")?.str("videoId")
                val browseId = onTap?.obj("browseEndpoint")?.str("browseId")
                val playlistId = onTap?.obj("watchEndpoint")?.str("playlistId")
                if (title.isNotBlank() && (videoId != null || browseId != null)) {
                    if (videoId != null) {
                        tracks.add(
                            MetroTrack(
                                id = videoId,
                                title = title,
                                artist = subtitle.ifBlank { "Top Result" },
                                artworkUrl = art,
                                isLiked = videoId in likedIds,
                                watchPlaylistId = playlistId,
                                badgeText = "Top Result"
                            )
                        )
                    } else {
                        cards.add(
                            MetroCardItem(
                                id = browseId!!,
                                title = title,
                                subtitle = subtitle,
                                artworkUrl = art,
                                browseId = browseId,
                                isRoundAvatar = browseId.startsWith("UC"),
                                badgeText = "Top Result"
                            )
                        )
                    }
                }
                cardShelf.arr("contents")?.forEach { entry ->
                    val renderer = entry.asObj()?.obj("musicResponsiveListItemRenderer") ?: return@forEach
                    val parsedTrack = parseResponsiveTrack(renderer, likedIds)
                    if (parsedTrack != null && parsedTrack.isAvailable) {
                        tracks.add(parsedTrack)
                    } else {
                        parseResponsiveCard(renderer, "Top Result")?.let(cards::add)
                    }
                }
            }

            sectionObj.obj("musicShelfRenderer")?.let { shelf ->
                val shelfTitle = shelf.runsText("title")
                val isPodcastShelf = shelfTitle.contains("Podcast", ignoreCase = true) ||
                    shelfTitle.contains("Episode", ignoreCase = true)
                shelf.arr("contents")?.forEach { entry ->
                    val renderer = entry.asObj()?.obj("musicResponsiveListItemRenderer") ?: return@forEach
                    val parsedTrack = parseResponsiveTrack(renderer, likedIds)
                    if (parsedTrack != null && parsedTrack.isAvailable) {
                        tracks.add(parsedTrack.copy(isPodcast = parsedTrack.isPodcast || isPodcastShelf))
                    } else {
                        parseResponsiveCard(renderer, shelfTitle)?.let(cards::add)
                    }
                }
            }

            sectionObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                itemObj.obj("musicShelfRenderer")?.let { shelf ->
                    val shelfTitle = shelf.runsText("title")
                    val isPodcastShelf = shelfTitle.contains("Podcast", ignoreCase = true) ||
                        shelfTitle.contains("Episode", ignoreCase = true)
                    shelf.arr("contents")?.forEach { entry ->
                        val renderer = entry.asObj()?.obj("musicResponsiveListItemRenderer") ?: return@forEach
                        val parsedTrack = parseResponsiveTrack(renderer, likedIds)
                        if (parsedTrack != null && parsedTrack.isAvailable) {
                            tracks.add(parsedTrack.copy(isPodcast = parsedTrack.isPodcast || isPodcastShelf))
                        } else {
                            parseResponsiveCard(renderer, shelfTitle)?.let(cards::add)
                        }
                    }
                }
                itemObj.obj("musicResponsiveListItemRenderer")?.let { renderer ->
                    val parsedTrack = parseResponsiveTrack(renderer, likedIds)
                    if (parsedTrack != null && parsedTrack.isAvailable) {
                        tracks.add(parsedTrack)
                    } else {
                        parseResponsiveCard(renderer, "")?.let(cards::add)
                    }
                }
            }
        }

        return tracks.distinctBy { it.id } to cards.distinctBy { it.id }
    }

    fun parseMoodsAndGenres(rawJson: String): List<MoodGenreTile> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList()

        val tabs = root.obj("contents")?.obj("singleColumnBrowseResultsRenderer")?.arr("tabs")
        val sectionList = tabs?.firstOrNull()?.asObj()?.obj("tabRenderer")?.obj("content")
            ?.obj("sectionListRenderer") ?: return emptyList()

        val tiles = mutableListOf<MoodGenreTile>()
        sectionList.arr("contents")?.forEach { sec ->
            val grid = sec.asObj()?.obj("gridRenderer") ?: return@forEach
            grid.arr("items")?.forEachIndexed { idx, itemEl ->
                val btn = itemEl.asObj()?.obj("musicNavigationButtonRenderer") ?: return@forEachIndexed
                val title = btn.runsText("buttonText").ifBlank { return@forEachIndexed }
                val browseEp = btn.obj("clickCommand")?.obj("browseEndpoint") ?: return@forEachIndexed
                val browseId = browseEp.str("browseId") ?: return@forEachIndexed
                val params = browseEp.str("params")
                val stripeColor = btn.obj("solid")?.get("leftStripeColor")?.jsonPrimitive?.longOrNull
                    ?: DEFAULT_MOOD_COLORS[idx % DEFAULT_MOOD_COLORS.size]
                tiles.add(
                    MoodGenreTile(
                        id = "${browseId}_${params ?: idx}",
                        title = title,
                        browseId = browseId,
                        params = params,
                        accentHex = stripeColor
                    )
                )
            }
        }
        return tiles
    }

    fun parseCollectionBrowse(
        rawJson: String,
        collectionId: String,
        fallbackTitle: String,
        fallbackSubtitle: String,
        fallbackArt: String?,
        likedIds: Set<String>
    ): BrowseCollectionDetail {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return BrowseCollectionDetail(
                id = collectionId,
                title = fallbackTitle,
                subtitle = fallbackSubtitle,
                artworkUrl = fallbackArt
            )

        val twoCol = root.obj("contents")?.obj("twoColumnBrowseResultsRenderer")
        val singleCol = root.obj("contents")?.obj("singleColumnBrowseResultsRenderer")

        val headerObj = root.obj("header")?.obj("musicDetailHeaderRenderer")
            ?: root.obj("header")?.obj("musicImmersiveHeaderRenderer")
            ?: root.obj("header")?.obj("musicHeaderRenderer")
            ?: root.obj("header")?.obj("musicEditablePlaylistDetailHeaderRenderer")
                ?.obj("header")?.obj("musicDetailHeaderRenderer")
            ?: root.obj("header")?.obj("musicEditablePlaylistDetailHeaderRenderer")
                ?.obj("header")?.obj("musicResponsiveHeaderRenderer")
            ?: twoCol?.arr("tabs")?.firstOrNull()?.asObj()?.obj("tabRenderer")?.obj("content")
                ?.obj("sectionListRenderer")?.arr("contents")?.firstOrNull()?.asObj()
                ?.obj("musicResponsiveHeaderRenderer")

        val title = headerObj?.runsText("title")?.ifBlank { null } ?: fallbackTitle
        val subtitle = headerObj?.runsText("subtitle")?.ifBlank { null } ?: fallbackSubtitle
        val description = headerObj?.runsText("description")?.ifBlank { null }
        val art = extractThumbnail(headerObj?.obj("thumbnail")) ?: fallbackArt

        val sectionContents = twoCol?.obj("secondaryContents")?.obj("sectionListRenderer")?.arr("contents")
            ?: singleCol?.arr("tabs")?.firstOrNull()?.asObj()?.obj("tabRenderer")?.obj("content")
                ?.obj("sectionListRenderer")?.arr("contents")
            ?: JsonArray(emptyList())

        val tracks = mutableListOf<MetroTrack>()
        val subCollections = mutableListOf<MetroCardItem>()

        sectionContents.forEach { sec ->
            val secObj = sec.asObj() ?: return@forEach
            val shelf = secObj.obj("musicShelfRenderer")
                ?: secObj.obj("musicPlaylistShelfRenderer")
            val shelfTitle = shelf?.runsText("title").orEmpty()
            shelf?.arr("contents")?.forEach { entry ->
                val item = entry.asObj()?.obj("musicResponsiveListItemRenderer") ?: return@forEach
                val parsedTrack = parseResponsiveTrack(item, likedIds)?.takeIf { it.isAvailable }
                if (parsedTrack != null) {
                    tracks.add(
                        if (parsedTrack.artworkUrl == null && art != null) parsedTrack.copy(artworkUrl = art) else parsedTrack
                    )
                } else {
                    parseResponsiveCard(item, shelfTitle)?.let(subCollections::add)
                }
            }
            secObj.obj("musicCarouselShelfRenderer")?.arr("contents")?.forEach { entry ->
                val obj = entry.asObj() ?: return@forEach
                obj.obj("musicResponsiveListItemRenderer")?.let { item ->
                    parseResponsiveTrack(item, likedIds)?.takeIf { it.isAvailable }?.let(tracks::add)
                }
                obj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                    when (val parsedItem = parseTwoRowItem(twoRow, likedIds)) {
                        is MetroShelfItem.TrackItem -> if (parsedItem.track.isAvailable) tracks.add(parsedItem.track)
                        is MetroShelfItem.CardItem -> subCollections.add(parsedItem.card)
                        null -> Unit
                    }
                }
            }
            secObj.obj("gridRenderer")?.arr("items")?.forEach { entry ->
                val obj = entry.asObj() ?: return@forEach
                obj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                    when (val parsedItem = parseTwoRowItem(twoRow, likedIds)) {
                        is MetroShelfItem.TrackItem -> if (parsedItem.track.isAvailable) tracks.add(parsedItem.track)
                        is MetroShelfItem.CardItem -> subCollections.add(parsedItem.card)
                        null -> Unit
                    }
                }
            }
        }

        return BrowseCollectionDetail(
            id = collectionId,
            title = title,
            subtitle = subtitle,
            description = description,
            artworkUrl = art,
            tracks = tracks.distinctBy { it.id },
            subCollections = subCollections.distinctBy { it.id }
        )
    }

    data class ParsedNextResult(
        val queue: List<MetroTrack>,
        val lyricsBrowseId: String?
    )

    fun parseNextResponse(rawJson: String, likedIds: Set<String>): ParsedNextResult {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return ParsedNextResult(emptyList(), null)

        val watchNext = root.obj("contents")?.obj("singleColumnMusicWatchNextResultsRenderer")
        val tabbed = watchNext?.obj("tabbedRenderer")?.obj("watchNextTabbedResultsRenderer")
        val tabs = tabbed?.arr("tabs") ?: JsonArray(emptyList())

        val queue = mutableListOf<MetroTrack>()
        var lyricsBrowseId: String? = null

        tabs.forEach { tabEl ->
            val tab = tabEl.asObj()?.obj("tabRenderer") ?: return@forEach
            val title = tab.str("title").orEmpty()
            val browseId = tab.obj("endpoint")?.obj("browseEndpoint")?.str("browseId")
            if (title.contains("Lyrics", ignoreCase = true) && !browseId.isNullOrBlank()) {
                lyricsBrowseId = browseId
            }

            val playlistPanel = tab.obj("content")?.obj("musicQueueRenderer")
                ?.obj("content")?.obj("playlistPanelRenderer")
            playlistPanel?.arr("contents")?.forEach { itemEl ->
                val renderer = itemEl.asObj()?.obj("playlistPanelVideoRenderer") ?: return@forEach
                parsePlaylistPanelVideo(renderer, likedIds)?.let(queue::add)
            }
        }

        return ParsedNextResult(
            queue = queue.distinctBy { it.id },
            lyricsBrowseId = lyricsBrowseId
        )
    }

    fun parseLyricsBrowse(rawJson: String): LyricsState {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return LyricsState.Unavailable("Lyrics unavailable for this track")

        val sectionList = root.obj("contents")?.obj("sectionListRenderer")
            ?: root.obj("contents")?.obj("singleColumnBrowseResultsRenderer")
                ?.arr("tabs")?.firstOrNull()?.asObj()?.obj("tabRenderer")
                ?.obj("content")?.obj("sectionListRenderer")

        sectionList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            obj.obj("musicDescriptionShelfRenderer")?.let { desc ->
                val text = desc.runsText("description")
                val footer = desc.runsText("footer").ifBlank { "YouTube Music" }
                if (text.isNotBlank()) {
                    return LyricsState.Plain(text = text, source = footer)
                }
            }
            obj.obj("timedLyricsRenderer")?.obj("timedLyricsData")?.let { timed ->
                val lines = timed.arr("timedLyrics")?.mapNotNull { lineEl ->
                    val lineObj = lineEl.asObj() ?: return@mapNotNull null
                    val lyric = lineObj.str("lyricLine")?.trim().orEmpty()
                    val start = lineObj.obj("cueRange")?.str("startTimeMilliseconds")?.toLongOrNull()
                        ?: return@mapNotNull null
                    val end = lineObj.obj("cueRange")?.str("endTimeMilliseconds")?.toLongOrNull()
                        ?: (start + 4000L)
                    if (lyric.isBlank()) null else LyricLine(start, end, lyric)
                }.orEmpty()
                if (lines.isNotEmpty()) {
                    return LyricsState.Synced(lines = lines, source = "Synced Lyrics")
                }
            }
        }

        return LyricsState.Unavailable("No lyrics published for this track")
    }

    fun parseAccountMenu(rawJson: String): AccountSession? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val header = root.arr("actions")
            ?.firstOrNull()?.asObj()
            ?.obj("openPopupAction")?.obj("popup")
            ?.obj("multiPageMenuRenderer")?.obj("header")
            ?.obj("activeAccountHeaderRenderer") ?: return null

        val name = header.runsText("accountName").ifBlank { "YouTube Music User" }
        val handle = header.runsText("channelHandle").ifBlank {
            header.runsText("email").ifBlank { "@youtube.music" }
        }
        val avatar = extractThumbnail(header.obj("accountPhoto"))
        return AccountSession(
            isSignedIn = true,
            accountName = name,
            accountHandle = handle,
            avatarUrl = avatar,
            hasSapisid = true,
            visitorDataPresent = true
        )
    }

    fun parseAccountsList(rawJson: String): AccountSession? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        fun findAccountItem(el: JsonElement): JsonObject? {
            when (el) {
                is JsonObject -> {
                    el.obj("accountItemRenderer")?.let { return it }
                    el.values.forEach { child ->
                        findAccountItem(child)?.let { return it }
                    }
                }
                is JsonArray -> {
                    el.forEach { child ->
                        findAccountItem(child)?.let { return it }
                    }
                }
                else -> Unit
            }
            return null
        }
        val item = findAccountItem(root) ?: return null
        val name = item.runsText("accountName").ifBlank { return null }
        val handle = item.runsText("accountByline")
            .ifBlank { item.runsText("channelHandle") }
            .ifBlank { "@youtube.music" }
        val avatar = extractThumbnail(item.obj("accountPhoto"))
        return AccountSession(
            isSignedIn = true,
            accountName = name,
            accountHandle = handle,
            avatarUrl = avatar,
            hasSapisid = true,
            visitorDataPresent = true
        )
    }

    fun parseCreatedPlaylistId(rawJson: String): String? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        return root.str("playlistId")?.takeIf { it.isNotBlank() }
    }

    fun parseResponsiveTrack(
        renderer: JsonObject,
        likedIds: Set<String>
    ): MetroTrack? {
        val displayPolicy = renderer.str("musicItemRendererDisplayPolicy")
        if (displayPolicy == "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT") {
            return null
        }

        val flexColumns = renderer.arr("flexColumns") ?: return null
        val titleCol = flexColumns.getOrNull(0)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
        val title = titleCol?.runsText("text").orEmpty()
        if (title.isBlank()) return null

        val watchEp = renderer.obj("overlay")?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")?.obj("watchEndpoint")
            ?: titleCol?.obj("text")?.arr("runs")?.firstOrNull()?.asObj()
                ?.obj("navigationEndpoint")?.obj("watchEndpoint")
            ?: renderer.obj("navigationEndpoint")?.obj("watchEndpoint")

        val videoId = renderer.obj("playlistItemData")?.str("videoId")
            ?: watchEp?.str("videoId")
            ?: return null
        val setVideoId = renderer.obj("playlistItemData")?.str("playlistSetVideoId")

        val secondaryCol = flexColumns.getOrNull(1)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
        val secondaryRuns = secondaryCol?.obj("text")?.arr("runs") ?: JsonArray(emptyList())

        val artistBuilder = mutableListOf<String>()
        var artistId: String? = null
        var album: String? = null
        var albumId: String? = null
        var durationText = ""
        var isLive = false

        secondaryRuns.forEach { runEl ->
            val run = runEl.asObj() ?: return@forEach
            val txt = run.str("text")?.trim().orEmpty()
            if (txt.isBlank() || txt == "•" || txt == "·" || txt == ",") return@forEach
            val browseEp = run.obj("navigationEndpoint")?.obj("browseEndpoint")
            val browseId = browseEp?.str("browseId")
            when {
                browseId != null && (browseId.startsWith("UC") || browseId.startsWith("FEmusic_artist")) -> {
                    artistBuilder.add(txt)
                    if (artistId == null) artistId = browseId
                }
                browseId != null && browseId.startsWith("MPRE") -> {
                    album = txt
                    albumId = browseId
                }
                DURATION_REGEX.matches(txt) -> durationText = txt
                txt.equals("LIVE", ignoreCase = true) || txt.contains("watching", ignoreCase = true) -> {
                    isLive = true
                }
                !txt.equals("Song", ignoreCase = true) && !txt.equals("Video", ignoreCase = true) -> {
                    if (artistBuilder.isEmpty()) artistBuilder.add(txt)
                }
            }
        }

        val fixedDuration = renderer.arr("fixedColumns")?.firstOrNull()?.asObj()
            ?.obj("musicResponsiveListItemFixedColumnRenderer")?.runsText("text")
        if (durationText.isBlank() && !fixedDuration.isNullOrBlank() && DURATION_REGEX.matches(fixedDuration.trim())) {
            durationText = fixedDuration.trim()
        }

        val badges = renderer.arr("badges")
        val isExplicit = badges?.any {
            it.asObj()?.obj("musicInlineBadgeRenderer")?.obj("icon")?.str("iconType") == "MUSIC_EXPLICIT_BADGE"
        } == true

        val art = extractThumbnail(renderer.obj("thumbnail"))
        return MetroTrack(
            id = videoId,
            title = title,
            artist = artistBuilder.joinToString(", ").ifBlank { "YouTube Music" },
            artistId = artistId,
            album = album,
            albumId = albumId,
            durationSec = parseDurationToSeconds(durationText),
            durationText = if (isLive) "LIVE" else durationText,
            artworkUrl = art,
            isLive = isLive,
            isExplicit = isExplicit,
            isAvailable = true,
            isLiked = videoId in likedIds,
            watchPlaylistId = watchEp?.str("playlistId"),
            watchParams = watchEp?.str("params"),
            setVideoId = setVideoId
        )
    }

    private fun parseResponsiveCard(renderer: JsonObject, shelfTitle: String): MetroCardItem? {
        val flexColumns = renderer.arr("flexColumns") ?: return null
        val titleCol = flexColumns.getOrNull(0)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
        val title = titleCol?.runsText("text").orEmpty()
        if (title.isBlank()) return null

        val subtitle = flexColumns.getOrNull(1)?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.runsText("text").orEmpty()
        val navEp = renderer.obj("navigationEndpoint")
            ?: titleCol?.obj("text")?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
        val browseEp = navEp?.obj("browseEndpoint")
        val watchPlaylistEp = navEp?.obj("watchPlaylistEndpoint")
            ?: renderer.obj("overlay")?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")?.obj("watchPlaylistEndpoint")
        val browseId = browseEp?.str("browseId")
        val playlistId = watchPlaylistEp?.str("playlistId")
        val cardId = browseId ?: playlistId ?: return null
        val art = extractThumbnail(renderer.obj("thumbnail"))
        val isArtist = browseId?.startsWith("UC") == true ||
            shelfTitle.contains("Artist", ignoreCase = true) ||
            subtitle.startsWith("Artist", ignoreCase = true)
        val isPodcast = browseId?.startsWith("MPSPP") == true ||
            subtitle.contains("Podcast", ignoreCase = true)
        return MetroCardItem(
            id = cardId,
            title = title,
            subtitle = subtitle.ifBlank { shelfTitle },
            artworkUrl = art,
            browseId = browseId,
            playlistId = playlistId,
            params = browseEp?.str("params") ?: watchPlaylistEp?.str("params"),
            isPodcast = isPodcast,
            isRoundAvatar = isArtist,
            badgeText = when {
                isArtist -> "Artist"
                isPodcast -> "Podcast"
                browseId?.startsWith("MPRE") == true || subtitle.startsWith("Album", ignoreCase = true) -> "Album"
                browseId?.startsWith("VL") == true || playlistId != null || subtitle.contains("Playlist", ignoreCase = true) -> "Playlist"
                else -> null
            }
        )
    }

    private fun parseTwoRowItem(
        twoRow: JsonObject,
        likedIds: Set<String>
    ): MetroShelfItem? {
        val title = twoRow.runsText("title")
        if (title.isBlank()) return null
        val subtitle = twoRow.runsText("subtitle")
        val art = extractThumbnail(twoRow.obj("thumbnailRenderer"))
        val nav = twoRow.obj("navigationEndpoint")
        val watchEp = nav?.obj("watchEndpoint")
        val watchPlaylistEp = nav?.obj("watchPlaylistEndpoint")
        val browseEp = nav?.obj("browseEndpoint")

        val videoId = watchEp?.str("videoId")
        val playlistId = watchEp?.str("playlistId") ?: watchPlaylistEp?.str("playlistId")
        val browseId = browseEp?.str("browseId")

        val isLive = subtitle.contains("LIVE", ignoreCase = true) ||
            subtitle.contains("watching", ignoreCase = true)
        val isPodcast = browseId?.startsWith("MPSPP") == true ||
            subtitle.contains("Podcast", ignoreCase = true) ||
            subtitle.contains("Episode", ignoreCase = true)

        return if (videoId != null && browseId == null) {
            MetroShelfItem.TrackItem(
                MetroTrack(
                    id = videoId,
                    title = title,
                    artist = subtitle.ifBlank { "YouTube Music" },
                    artworkUrl = art,
                    isLive = isLive,
                    isPodcast = isPodcast,
                    isLiked = videoId in likedIds,
                    watchPlaylistId = playlistId,
                    watchParams = watchEp.str("params"),
                    durationText = if (isLive) "LIVE" else ""
                )
            )
        } else if (browseId != null || playlistId != null) {
            MetroShelfItem.CardItem(
                MetroCardItem(
                    id = browseId ?: playlistId!!,
                    title = title,
                    subtitle = subtitle.ifBlank { "Mix" },
                    artworkUrl = art,
                    browseId = browseId,
                    playlistId = playlistId,
                    videoId = videoId,
                    params = browseEp?.str("params") ?: watchPlaylistEp?.str("params"),
                    isLive = isLive,
                    isPodcast = isPodcast,
                    isRoundAvatar = browseId?.startsWith("UC") == true,
                    badgeText = when {
                        isLive -> "LIVE"
                        isPodcast -> "Podcast"
                        playlistId != null -> "Mix"
                        browseId?.startsWith("MPRE") == true -> "Album"
                        browseId?.startsWith("UC") == true -> "Artist"
                        else -> "Playlist"
                    }
                )
            )
        } else {
            null
        }
    }

    private fun parsePlaylistPanelVideo(
        renderer: JsonObject,
        likedIds: Set<String>
    ): MetroTrack? {
        if (renderer.obj("unplayableText") != null) return null
        val videoId = renderer.str("videoId") ?: return null
        val title = renderer.runsText("title").ifBlank { return null }
        val artist = renderer.runsText("shortBylineText")
            .ifBlank { renderer.runsText("longBylineText") }
            .ifBlank { "YouTube Music" }
        val durationText = renderer.runsText("lengthText")
        val art = extractThumbnail(renderer.obj("thumbnail"))
        val playlistId = renderer.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("playlistId")
        val isLive = durationText.equals("LIVE", ignoreCase = true) ||
            renderer.arr("badges")?.any {
                it.asObj()?.obj("liveBadgeRenderer") != null
            } == true

        return MetroTrack(
            id = videoId,
            title = title,
            artist = artist,
            durationSec = parseDurationToSeconds(durationText),
            durationText = if (isLive) "LIVE" else durationText,
            artworkUrl = art,
            isLive = isLive,
            isLiked = videoId in likedIds,
            watchPlaylistId = playlistId
        )
    }

    private fun extractThumbnail(container: JsonObject?): String? {
        if (container == null) return null
        val thumbnails = container.obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")
            ?: container.obj("croppedSquareThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")
            ?: container.arr("thumbnails")
            ?: return null
        val rawUrl = thumbnails.lastOrNull()?.asObj()?.str("url") ?: return null
        return upgradeThumbnailQuality(rawUrl)
    }

    fun upgradeThumbnailQuality(url: String): String {
        val normalized = if (url.startsWith("//")) "https:$url" else url
        return if (normalized.contains("lh3.googleusercontent.com") || normalized.contains("yt3.ggpht.com")) {
            normalized.replace(Regex("=w\\d+-h\\d+[^\\s]*"), "=w544-h544-l90-rj")
        } else {
            normalized
        }
    }

    fun parseDurationToSeconds(text: String): Int {
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.runsText(key: String): String {
        val obj = this.obj(key) ?: return ""
        val runs = obj.arr("runs")
        if (runs != null) {
            return runs.joinToString("") { it.asObj()?.str("text").orEmpty() }.trim()
        }
        return obj.str("simpleText")?.trim().orEmpty()
    }

    private val DURATION_REGEX = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")
    private val DEFAULT_MOOD_COLORS = listOf(
        0xFF53E076,
        0xFF1DB954,
        0xFF3E8EED,
        0xFFE86A58,
        0xFFB56CE2,
        0xFFE5A93B
    )
}
