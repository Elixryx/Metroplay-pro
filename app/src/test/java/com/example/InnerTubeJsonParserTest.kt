package com.example

import com.example.data.innertube.InnerTubeJsonParser
import com.example.data.innertube.RedactingInnerTubeLogger
import com.example.domain.model.HomeFilter
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.ShelfKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeJsonParserTest {

    @Test
    fun parseHomeBrowse_extractsChipsAndShelves_andFiltersUnavailableTracks() {
        val sampleJson = """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "header": {
                          "chipCloudRenderer": {
                            "chips": [
                              {
                                "chipCloudChipRenderer": {
                                  "text": { "runs": [ { "text": "Relax" } ] },
                                  "navigationEndpoint": {
                                    "browseEndpoint": { "browseId": "FEmusic_home", "params": "chip_relax" }
                                  }
                                }
                              },
                              {
                                "chipCloudChipRenderer": {
                                  "text": { "runs": [ { "text": "Podcasts" } ] },
                                  "navigationEndpoint": {
                                    "browseEndpoint": { "browseId": "FEmusic_home", "params": "chip_pod" }
                                  }
                                }
                              }
                            ]
                          }
                        },
                        "contents": [
                          {
                            "musicCarouselShelfRenderer": {
                              "header": {
                                "musicCarouselShelfBasicHeaderRenderer": {
                                  "title": { "runs": [ { "text": "Quick picks" } ] },
                                  "strapline": { "runs": [ { "text": "Start radio from a song" } ] }
                                }
                              },
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "vid_available_1" },
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://lh3.googleusercontent.com/art=w120-h120-l90-rj" }
                                          ]
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Midnight City" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              {
                                                "text": "M83",
                                                "navigationEndpoint": {
                                                  "browseEndpoint": { "browseId": "UCm83" }
                                                }
                                              },
                                              { "text": " • " },
                                              { "text": "4:03" }
                                            ]
                                          }
                                        }
                                      }
                                    ]
                                  }
                                },
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "musicItemRendererDisplayPolicy": "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT",
                                    "playlistItemData": { "videoId": "vid_unavailable" },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Removed Track" } ] }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()

        val result = InnerTubeJsonParser.parseHomeBrowse(sampleJson, likedIds = setOf("vid_available_1"))

        assertEquals(2, result.chips.size)
        assertEquals("Relax", result.chips[0].label)
        assertEquals(HomeFilter.MUSIC, result.chips[0].filter)
        assertEquals(HomeFilter.PODCASTS, result.chips[1].filter)

        assertEquals(1, result.shelves.size)
        val shelf = result.shelves.first()
        assertEquals(ShelfKind.QUICK_PICKS, shelf.kind)
        assertEquals(1, shelf.items.size)

        val track = (shelf.items.first() as MetroShelfItem.TrackItem).track
        assertEquals("vid_available_1", track.id)
        assertEquals("Midnight City", track.title)
        assertEquals("M83", track.artist)
        assertEquals(243, track.durationSec)
        assertTrue(track.isLiked)
        assertTrue(track.artworkUrl?.contains("w544-h544-l90-rj") == true)
    }

    @Test
    fun parseNextAndLyrics_filtersUnplayableItems_andParsesSyncedLyrics() {
        val nextJson = """
        {
          "contents": {
            "singleColumnMusicWatchNextResultsRenderer": {
              "tabbedRenderer": {
                "watchNextTabbedResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "title": "Up next",
                        "content": {
                          "musicQueueRenderer": {
                            "content": {
                              "playlistPanelRenderer": {
                                "contents": [
                                  {
                                    "playlistPanelVideoRenderer": {
                                      "videoId": "ok_1",
                                      "title": { "runs": [ { "text": "Starlight" } ] },
                                      "shortBylineText": { "runs": [ { "text": "Muse" } ] },
                                      "lengthText": { "runs": [ { "text": "4:00" } ] }
                                    }
                                  },
                                  {
                                    "playlistPanelVideoRenderer": {
                                      "videoId": "blocked_2",
                                      "unplayableText": { "runs": [ { "text": "Video unavailable" } ] },
                                      "title": { "runs": [ { "text": "Blocked" } ] }
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        }
                      }
                    },
                    {
                      "tabRenderer": {
                        "title": "Lyrics",
                        "endpoint": {
                          "browseEndpoint": { "browseId": "MPLYt_12345" }
                        }
                      }
                    }
                  ]
                }
              }
            }
          }
        }
        """.trimIndent()

        val parsedNext = InnerTubeJsonParser.parseNextResponse(nextJson, emptySet())
        assertEquals("MPLYt_12345", parsedNext.lyricsBrowseId)
        assertEquals(1, parsedNext.queue.size)
        assertEquals("ok_1", parsedNext.queue.first().id)

        val lyricsJson = """
        {
          "contents": {
            "sectionListRenderer": {
              "contents": [
                {
                  "timedLyricsRenderer": {
                    "timedLyricsData": {
                      "timedLyrics": [
                        {
                          "lyricLine": "Hold you in my arms",
                          "cueRange": { "startTimeMilliseconds": "12000", "endTimeMilliseconds": "16500" }
                        }
                      ]
                    }
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()

        val lyricsState = InnerTubeJsonParser.parseLyricsBrowse(lyricsJson)
        assertTrue(lyricsState is LyricsState.Synced)
        val synced = lyricsState as LyricsState.Synced
        assertEquals(1, synced.lines.size)
        assertEquals(12_000L, synced.lines.first().startMs)
        assertEquals("Hold you in my arms", synced.lines.first().text)
    }

    @Test
    fun redactingLogger_scrubsStreamUrlsCookiesSapisidAndPoTokens() {
        val raw = "Failed stream https://rr3---sn.googlevideo.com/videoplayback?pot=xyz123&sig=abc999 SAPISID=secret123 cookie=sid=99"
        val scrubbed = RedactingInnerTubeLogger.scrubSensitive(raw)

        assertFalse(scrubbed.contains("googlevideo.com"))
        assertFalse(scrubbed.contains("xyz123"))
        assertFalse(scrubbed.contains("abc999"))
        assertFalse(scrubbed.contains("secret123"))
        assertFalse(scrubbed.contains("sid=99"))
        assertTrue(scrubbed.contains("[URL_REDACTED]"))
        assertTrue(scrubbed.contains("[REDACTED]"))
    }

    @Test
    fun parseCollectionBrowse_extractsHeaderGridSubCollectionsAndTracks() {
        val collectionJson = """
        {
          "header": {
            "musicEditablePlaylistDetailHeaderRenderer": {
              "header": {
                "musicDetailHeaderRenderer": {
                  "title": { "runs": [ { "text": "Chill Vibes" } ] },
                  "subtitle": { "runs": [ { "text": "Playlist • Curated" } ] },
                  "description": { "runs": [ { "text": "Warm ambient and downtempo tracks." } ] },
                  "thumbnail": {
                    "croppedSquareThumbnailRenderer": {
                      "thumbnail": {
                        "thumbnails": [
                          { "url": "https://lh3.googleusercontent.com/cover=w120-h120-l90-rj" }
                        ]
                      }
                    }
                  }
                }
              }
            }
          },
          "contents": {
            "twoColumnBrowseResultsRenderer": {
              "secondaryContents": {
                "sectionListRenderer": {
                  "contents": [
                    {
                      "gridRenderer": {
                        "items": [
                          {
                            "musicTwoRowItemRenderer": {
                              "title": { "runs": [ { "text": "Chill Mix" } ] },
                              "subtitle": { "runs": [ { "text": "YouTube Music" } ] },
                              "navigationEndpoint": {
                                "browseEndpoint": { "browseId": "VLPL12345" }
                              }
                            }
                          }
                        ]
                      }
                    },
                    {
                      "musicPlaylistShelfRenderer": {
                        "contents": [
                          {
                            "musicResponsiveListItemRenderer": {
                              "playlistItemData": { "videoId": "track_99" },
                              "flexColumns": [
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": { "runs": [ { "text": "Sunset Loop" } ] }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": { "runs": [ { "text": "Tycho" }, { "text": " • " }, { "text": "3:45" } ] }
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
          }
        }
        """.trimIndent()

        val detail = InnerTubeJsonParser.parseCollectionBrowse(
            rawJson = collectionJson,
            collectionId = "FEmusic_moods_and_genres_category",
            fallbackTitle = "Mood",
            fallbackSubtitle = "Sub",
            fallbackArt = null,
            likedIds = setOf("track_99")
        )

        assertEquals("Chill Vibes", detail.title)
        assertEquals("Playlist • Curated", detail.subtitle)
        assertEquals("Warm ambient and downtempo tracks.", detail.description)
        assertTrue(detail.artworkUrl?.contains("w544-h544-l90-rj") == true)
        assertEquals(1, detail.subCollections.size)
        assertEquals("Chill Mix", detail.subCollections.first().title)
        assertEquals("VLPL12345", detail.subCollections.first().browseId)
        assertEquals(1, detail.tracks.size)
        assertEquals("track_99", detail.tracks.first().id)
        assertTrue(detail.tracks.first().isLiked)
    }

    @Test
    fun parseSearchResults_extractsItemSectionAndCardShelfSubItems() {
        val searchJson = """
        {
          "contents": {
            "tabbedSearchResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicCardShelfRenderer": {
                              "title": { "runs": [ { "text": "Blinding Lights" } ] },
                              "subtitle": { "runs": [ { "text": "Song • The Weeknd" } ] },
                              "onTap": { "watchEndpoint": { "videoId": "top_vid_1" } },
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "sub_vid_2" },
                                    "flexColumns": [
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Save Your Tears" } ] } } },
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "The Weeknd" }, { "text": " • " }, { "text": "3:35" } ] } } }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "sec_vid_3" },
                                    "flexColumns": [
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Starboy" } ] } } },
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "The Weeknd" }, { "text": " • " }, { "text": "3:50" } ] } } }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_afterhours" } },
                                    "flexColumns": [
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "After Hours" } ] } } },
                                      { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Album • The Weeknd" } ] } } }
                                    ]
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()

        val (tracks, cards) = InnerTubeJsonParser.parseSearchResults(searchJson, likedIds = setOf("sec_vid_3"))
        assertEquals(listOf("top_vid_1", "sub_vid_2", "sec_vid_3"), tracks.map { it.id })
        assertTrue(tracks.last().isLiked)
        assertEquals(1, cards.size)
        assertEquals("MPREb_afterhours", cards.first().browseId)
        assertEquals("Album", cards.first().badgeText)
    }
}
