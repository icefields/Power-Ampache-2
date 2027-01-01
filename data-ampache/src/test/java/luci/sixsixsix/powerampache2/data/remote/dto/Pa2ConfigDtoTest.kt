package luci.sixsixsix.powerampache2.data.remote.dto

import com.google.gson.Gson
import luci.sixsixsix.powerampache2.common.ALBUM_HIGHEST_FETCH_LIMIT
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.common.API_RECORD_PLAY_ENABLE
import luci.sixsixsix.powerampache2.common.CLEAR_LIBRARY_ON_CATALOG_CLEAN
import luci.sixsixsix.powerampache2.common.ENABLE_EXT_DIR_DOWNLOADS
import luci.sixsixsix.powerampache2.common.FETCH_ALBUMS_WITH_ARTISTS
import luci.sixsixsix.powerampache2.common.FORCE_SKIP_NETWORK_ERROR
import luci.sixsixsix.powerampache2.common.PLAYBACK_ERRORS_RETRIES
import luci.sixsixsix.powerampache2.common.PLAYLIST_ADD_NEW_ENABLE
import luci.sixsixsix.powerampache2.common.PLAYLIST_FETCH_LIMIT
import luci.sixsixsix.powerampache2.common.PLAYLIST_SONGS_FETCH_LIMIT
import luci.sixsixsix.powerampache2.common.QUEUE_SIZE_LIMIT
import luci.sixsixsix.powerampache2.common.REMOVE_DUPLICATE_ALBUMS
import luci.sixsixsix.powerampache2.common.REMOVE_DUPLICATE_SONGS
import luci.sixsixsix.powerampache2.common.SETTINGS_IS_DOWNLOAD_SDCARD
import luci.sixsixsix.powerampache2.common.SONGS_FLAGGED_LIMIT_FETCH
import luci.sixsixsix.powerampache2.common.SONGS_FREQUENT_LIMIT_FETCH
import luci.sixsixsix.powerampache2.common.SONGS_HIGHEST_LIMIT_FETCH
import luci.sixsixsix.powerampache2.common.SONGS_RECENT_LIMIT_FETCH
import luci.sixsixsix.powerampache2.common.TIMELINE_POLLING_INTERVAL_SECS
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Pa2ConfigDtoTest {
    private val gson = Gson()

    /** the values the application has no default for */
    private val provider = object : ConfigProvider {
        override val USE_INCREMENTAL_LIMIT_ALBUMS = true
        override val RESET_QUEUE_ON_NEW_SESSION = true
        override val PLAYLISTS_USER_FETCH = true
        override val SMARTLISTS_USER_FETCH = false
        override val PLAYLISTS_ADMIN_FETCH = true
        override val SMARTLISTS_ADMIN_FETCH = false
        override val PLAYLISTS_ALL_SERVER_FETCH = true
        override val DOGMAZIC_DEMO_USER = "user of the build"
        override val FORCE_LOGIN_DIALOG_ON_ALL_VERSIONS = true
        override val ENABLE_TOKEN_LOGIN = false
        override val DOGMAZIC_TOKEN = "token of the build"
        override val DOGMAZIC_URL = "https://build.example.com"
        override val ENABLE_ERROR_LOG = false
        override val CONFIG_URL = "https://build.example.com/config.json"
        override val AMPACHE_USER_AGENT = "agent"
        override val API_KEY = "key"
        override val IS_DEBUG = false
        override val URL_ERROR_LOG = "https://build.example.com/log"
        override val SHOW_EMPTY_PLAYLISTS = true
        override val VERSION_CODE = 97
        override fun defaultPa2Config() = Pa2ConfigDto().toPa2Config(this)
    }

    private fun read(text: String) = gson.fromJson(text, Pa2ConfigDto::class.java)

    @Test
    fun everyValueIsReadUnderTheNameTheServerUses() {
        val dto = read(
            """{
            "playlistAddNew_enable": false, "queueResetOnNewSession": false, "dogmazicDemoUser": "demo",
            "playlistSongsFetchLimit": 5, "forceLoginDialogsOnAllVersions": true, "loginWarning": "careful",
            "playbackErrorRetries": 3, "enableTokenLogin": true, "dogmazicDemoToken": "t", "dogmazicDemoUrl": "https://d",
            "playlistFetchLimit": 20, "playlistsUserFetch": false, "smartlistsUserFetch": true, "playlistsAdminFetch": true,
            "smartlistsAdminFetch": true, "playlistsServerAllFetch": true, "clearLibraryOnCatalogClean": false,
            "introMessage": "hello", "isDownloadsSdCardOptionEnabled": false, "isRecordPlayApiEnabled": false,
            "forceSkipOnNetworkError": true, "fetchAlbumsWithArtist": false, "albumHighestFetchLimit": 7,
            "songsHighestFetchLimit": 8, "songsFlaggedFetchLimit": 9, "songsFrequentFetchLimit": 10, "songsRecentFetchLimit": 11,
            "hideAlbumsRatedBelow": 2.5, "queueSizeLimit": 12, "removeDuplicateSongs": true, "removeDuplicateAlbums": true,
            "useIncrementalLimitForAlbums": true, "featureString": "f", "showSettingsExportDbButton": true,
            "enableExternalDirDownloads": false, "performOfflineSongsSanityCheck": false, "forceOfflineSongsSanityCheck": true,
            "timelinePollingIntervalSecs": 45, "forceRadioMenuVisibility": false, "stationTapOpensDetails": true, "timelinePageSize": 25
            }"""
        )
        assertEquals(false, dto.playlistAddNewEnable)
        assertEquals(false, dto.queueResetOnNewSession)
        assertEquals("demo", dto.dogmazicDemoUser)
        assertEquals(5, dto.playlistSongsFetchLimit)
        assertEquals(true, dto.forceLoginDialogsOnAllVersions)
        assertEquals("careful", dto.loginWarning)
        assertEquals(3, dto.playbackErrorRetries)
        assertEquals(true, dto.enableTokenLogin)
        assertEquals("t", dto.dogmazicDemoToken)
        assertEquals("https://d", dto.dogmazicDemoUrl)
        assertEquals(20, dto.playlistFetchLimit)
        assertEquals(false, dto.playlistsUserFetch)
        assertEquals(true, dto.smartlistsUserFetch)
        assertEquals(true, dto.playlistsAdminFetch)
        assertEquals(true, dto.smartlistsAdminFetch)
        assertEquals(true, dto.playlistsServerAllFetch)
        assertEquals(false, dto.clearLibraryOnCatalogClean)
        assertEquals("hello", dto.introMessage)
        assertEquals(false, dto.isDownloadsSdCardOptionEnabled)
        assertEquals(false, dto.isRecordPlayApiEnabled)
        assertEquals(true, dto.forceSkipOnNetworkError)
        assertEquals(false, dto.fetchAlbumsWithArtist)
        assertEquals(7, dto.albumHighestFetchLimit)
        assertEquals(8, dto.songsHighestFetchLimit)
        assertEquals(9, dto.songsFlaggedFetchLimit)
        assertEquals(10, dto.songsFrequentFetchLimit)
        assertEquals(11, dto.songsRecentFetchLimit)
        assertEquals(2.5f, dto.hideAlbumsRatedBelow)
        assertEquals(12, dto.queueSizeLimit)
        assertEquals(true, dto.removeDuplicateSongs)
        assertEquals(true, dto.removeDuplicateAlbums)
        assertEquals(true, dto.useIncrementalLimitForAlbums)
        assertEquals("f", dto.featureString)
        assertEquals(true, dto.showSettingsExportDbButton)
        assertEquals(false, dto.enableExternalDirDownloads)
        assertEquals(false, dto.performOfflineSongsSanityCheck)
        assertEquals(true, dto.forceOfflineSongsSanityCheck)
        assertEquals(45, dto.timelinePollingIntervalSecs)
        assertEquals(false, dto.forceRadioMenuVisibility)
        assertEquals(true, dto.stationTapOpensDetails)
        assertEquals(25, dto.timelinePageSize)
    }

    @Test
    fun aValueTheServerLeavesOutStaysEmpty() {
        val dto = read("{}")
        assertNull(dto.playlistAddNewEnable)
        assertNull(dto.queueResetOnNewSession)
        assertNull(dto.dogmazicDemoUser)
        assertNull(dto.playlistSongsFetchLimit)
        assertNull(dto.forceLoginDialogsOnAllVersions)
        assertNull(dto.loginWarning)
        assertNull(dto.playbackErrorRetries)
        assertNull(dto.enableTokenLogin)
        assertNull(dto.dogmazicDemoToken)
        assertNull(dto.dogmazicDemoUrl)
        assertNull(dto.playlistFetchLimit)
        assertNull(dto.playlistsUserFetch)
        assertNull(dto.smartlistsUserFetch)
        assertNull(dto.playlistsAdminFetch)
        assertNull(dto.smartlistsAdminFetch)
        assertNull(dto.playlistsServerAllFetch)
        assertNull(dto.clearLibraryOnCatalogClean)
        assertNull(dto.introMessage)
        assertNull(dto.isDownloadsSdCardOptionEnabled)
        assertNull(dto.isRecordPlayApiEnabled)
        assertNull(dto.forceSkipOnNetworkError)
        assertNull(dto.fetchAlbumsWithArtist)
        assertNull(dto.albumHighestFetchLimit)
        assertNull(dto.songsHighestFetchLimit)
        assertNull(dto.songsFlaggedFetchLimit)
        assertNull(dto.songsFrequentFetchLimit)
        assertNull(dto.songsRecentFetchLimit)
        assertNull(dto.hideAlbumsRatedBelow)
        assertNull(dto.queueSizeLimit)
        assertNull(dto.removeDuplicateSongs)
        assertNull(dto.removeDuplicateAlbums)
        assertNull(dto.useIncrementalLimitForAlbums)
        assertNull(dto.featureString)
        assertNull(dto.showSettingsExportDbButton)
        assertNull(dto.enableExternalDirDownloads)
        assertNull(dto.performOfflineSongsSanityCheck)
        assertNull(dto.forceOfflineSongsSanityCheck)
        // the one value every server must give even when it is older: the polling of the timeline
        assertEquals(60, dto.timelinePollingIntervalSecs)
        assertEquals(60, Pa2ConfigDto().timelinePollingIntervalSecs)
        assertEquals(true, dto.forceRadioMenuVisibility)
        assertEquals(false, dto.stationTapOpensDetails)
        assertEquals(50, dto.timelinePageSize)
    }

    @Test
    fun aNameTheApplicationDoesNotKnowIsIgnored() {
        val dto = read("""{"aNewValue": 1, "introMessage": "hello"}""")
        assertNull(dto.playlistFetchLimit)
        assertEquals("hello", dto.introMessage)
    }

    @Test
    fun withoutAnyValueTheDefaultsOfTheApplicationApply() {
        val config = read("{}").toPa2Config(provider)
        assertEquals(PLAYLIST_ADD_NEW_ENABLE, config.playlistAddNewEnable)
        assertEquals(true, config.queueResetOnNewSession)
        assertEquals("user of the build", config.dogmazicDemoUser)
        assertEquals(PLAYLIST_SONGS_FETCH_LIMIT, config.playlistSongsFetchLimit)
        assertEquals(true, config.forceLoginDialogsOnAllVersions)
        assertEquals("", config.loginWarning)
        assertEquals(PLAYBACK_ERRORS_RETRIES, config.playbackErrorRetries)
        assertEquals(false, config.enableTokenLogin)
        assertEquals("token of the build", config.dogmazicDemoToken)
        assertEquals("https://build.example.com", config.dogmazicDemoUrl)
        assertEquals(PLAYLIST_FETCH_LIMIT, config.playlistFetchLimit)
        assertEquals(true, config.playlistsUserFetch)
        assertEquals(false, config.smartlistsUserFetch)
        assertEquals(true, config.playlistsAdminFetch)
        assertEquals(false, config.smartlistsAdminFetch)
        assertEquals(true, config.playlistsServerAllFetch)
        assertEquals(CLEAR_LIBRARY_ON_CATALOG_CLEAN, config.clearLibraryOnCatalogClean)
        assertEquals("", config.introMessage)
        assertEquals(SETTINGS_IS_DOWNLOAD_SDCARD, config.isDownloadsSdCardOptionEnabled)
        assertEquals(API_RECORD_PLAY_ENABLE, config.isRecordPlayApiEnabled)
        assertEquals(FORCE_SKIP_NETWORK_ERROR, config.forceSkipOnNetworkError)
        assertEquals(FETCH_ALBUMS_WITH_ARTISTS, config.fetchAlbumsWithArtist)
        assertEquals(ALBUM_HIGHEST_FETCH_LIMIT, config.albumHighestFetchLimit)
        assertEquals(SONGS_HIGHEST_LIMIT_FETCH, config.songsHighestFetchLimit)
        assertEquals(SONGS_FLAGGED_LIMIT_FETCH, config.songsFlaggedFetchLimit)
        assertEquals(SONGS_FREQUENT_LIMIT_FETCH, config.songsFrequentFetchLimit)
        assertEquals(SONGS_RECENT_LIMIT_FETCH, config.songsRecentFetchLimit)
        assertEquals(0.0f, config.hideAlbumsRatedBelow, 0f)
        assertEquals(QUEUE_SIZE_LIMIT, config.queueSizeLimit)
        assertEquals(REMOVE_DUPLICATE_SONGS, config.removeDuplicateSongs)
        assertEquals(REMOVE_DUPLICATE_ALBUMS, config.removeDuplicateAlbums)
        assertEquals(true, config.useIncrementalLimitForAlbums)
        assertEquals("", config.featureString)
        assertEquals(false, config.showSettingsExportDbButton)
        assertEquals(ENABLE_EXT_DIR_DOWNLOADS, config.enableExternalDirDownloads)
        assertEquals(true, config.performOfflineSongsSanityCheck)
        assertEquals(false, config.forceOfflineSongsSanityCheck)
        assertEquals(TIMELINE_POLLING_INTERVAL_SECS, config.timelinePollingIntervalSecs)
        assertEquals(true, config.timelinePollingEnabled)
        assertEquals(true, config.forceRadioMenuVisibility)
        assertEquals(false, config.stationTapOpensDetails)
        assertEquals(50, config.timelinePageSize)
        assertEquals(true, config.showSettingsSyncDownloadsButton)
        assertEquals(true, config.showSettingsSyncLibraryButton)
    }

    @Test
    fun everyValueOfTheServerWinsOverTheDefault() {
        val config = read(
            """{
            "playlistAddNew_enable": false, "queueResetOnNewSession": false, "dogmazicDemoUser": "demo",
            "playlistSongsFetchLimit": 5, "forceLoginDialogsOnAllVersions": false, "loginWarning": "careful",
            "playbackErrorRetries": 3, "enableTokenLogin": true, "playlistFetchLimit": 20, "playlistsUserFetch": false,
            "smartlistsUserFetch": true, "playlistsAdminFetch": false, "smartlistsAdminFetch": true, "playlistsServerAllFetch": false,
            "clearLibraryOnCatalogClean": false, "introMessage": "hello", "isDownloadsSdCardOptionEnabled": false,
            "isRecordPlayApiEnabled": false, "forceSkipOnNetworkError": true, "fetchAlbumsWithArtist": false,
            "albumHighestFetchLimit": 7, "songsHighestFetchLimit": 8, "songsFlaggedFetchLimit": 9, "songsFrequentFetchLimit": 10,
            "songsRecentFetchLimit": 11, "hideAlbumsRatedBelow": 2.5, "queueSizeLimit": 12, "removeDuplicateSongs": true,
            "removeDuplicateAlbums": true, "useIncrementalLimitForAlbums": false, "featureString": "f", "showSettingsExportDbButton": true,
            "enableExternalDirDownloads": false, "performOfflineSongsSanityCheck": false, "forceOfflineSongsSanityCheck": true,
            "timelinePollingIntervalSecs": 45, "forceRadioMenuVisibility": false, "stationTapOpensDetails": true, "timelinePageSize": 25
            }"""
        ).toPa2Config(provider)
        assertEquals(false, config.playlistAddNewEnable)
        assertEquals(false, config.queueResetOnNewSession)
        assertEquals("demo", config.dogmazicDemoUser)
        assertEquals(5, config.playlistSongsFetchLimit)
        assertEquals(false, config.forceLoginDialogsOnAllVersions)
        assertEquals("careful", config.loginWarning)
        assertEquals(3, config.playbackErrorRetries)
        assertEquals(true, config.enableTokenLogin)
        assertEquals(20, config.playlistFetchLimit)
        assertEquals(false, config.playlistsUserFetch)
        assertEquals(true, config.smartlistsUserFetch)
        assertEquals(false, config.playlistsAdminFetch)
        assertEquals(true, config.smartlistsAdminFetch)
        assertEquals(false, config.playlistsServerAllFetch)
        assertEquals(false, config.clearLibraryOnCatalogClean)
        assertEquals("hello", config.introMessage)
        assertEquals(false, config.isDownloadsSdCardOptionEnabled)
        assertEquals(false, config.isRecordPlayApiEnabled)
        assertEquals(true, config.forceSkipOnNetworkError)
        assertEquals(false, config.fetchAlbumsWithArtist)
        assertEquals(7, config.albumHighestFetchLimit)
        assertEquals(8, config.songsHighestFetchLimit)
        assertEquals(9, config.songsFlaggedFetchLimit)
        assertEquals(10, config.songsFrequentFetchLimit)
        assertEquals(11, config.songsRecentFetchLimit)
        assertEquals(2.5f, config.hideAlbumsRatedBelow, 0f)
        assertEquals(12, config.queueSizeLimit)
        assertEquals(true, config.removeDuplicateSongs)
        assertEquals(true, config.removeDuplicateAlbums)
        assertEquals(false, config.useIncrementalLimitForAlbums)
        assertEquals("f", config.featureString)
        assertEquals(true, config.showSettingsExportDbButton)
        assertEquals(false, config.enableExternalDirDownloads)
        assertEquals(false, config.performOfflineSongsSanityCheck)
        assertEquals(true, config.forceOfflineSongsSanityCheck)
        assertEquals(45, config.timelinePollingIntervalSecs)
        assertEquals(true, config.timelinePollingEnabled)
        assertEquals(false, config.forceRadioMenuVisibility)
        assertEquals(true, config.stationTapOpensDetails)
        assertEquals(25, config.timelinePageSize)
    }

    @Test
    fun theValuesTheServerLeavesOutAreFalseForTheOnesThatAreOnlySwitchedOn() {
        val config = read("{}").toPa2Config(provider)
        assertFalse(config.showSettingsExportDbButton)
        assertFalse(config.forceOfflineSongsSanityCheck)
        assertFalse(read("""{"showSettingsExportDbButton": false}""").toPa2Config(provider).showSettingsExportDbButton)
        assertFalse(read("""{"forceOfflineSongsSanityCheck": false}""").toPa2Config(provider).forceOfflineSongsSanityCheck)
    }

    @Test
    fun anIntervalOfZeroOrLessTurnsThePollingOfTheTimelineOff() {
        val off = read("""{"timelinePollingIntervalSecs": 0}""").toPa2Config(provider)
        assertEquals(0, off.timelinePollingIntervalSecs)
        assertFalse(off.timelinePollingEnabled)
        val negative = read("""{"timelinePollingIntervalSecs": -5}""").toPa2Config(provider)
        assertEquals(-5, negative.timelinePollingIntervalSecs)
        assertFalse(negative.timelinePollingEnabled)
    }

    @Test
    fun anIntervalOfTheServerLongerThanZeroIsKeptAndTurnsThePollingOn() {
        val config = read("""{"timelinePollingIntervalSecs": 45}""").toPa2Config(provider)
        assertEquals(45, config.timelinePollingIntervalSecs)
        assertTrue(config.timelinePollingEnabled)
        assertTrue(read("""{"timelinePollingIntervalSecs": 1}""").toPa2Config(provider).timelinePollingEnabled)
    }

    @Test
    fun withoutAnIntervalTheTimelineIsPolledEverySixtySeconds() {
        val config = read("{}").toPa2Config(provider)
        assertEquals(60, config.timelinePollingIntervalSecs)
        assertTrue(config.timelinePollingEnabled)
        // the field itself carries the value, so a data class made by hand has it too
        assertEquals(60, Pa2ConfigDto().toPa2Config(provider).timelinePollingIntervalSecs)
    }

    @Test
    fun anIntroMessageThatAsksForTheVersionBecomesTheAddressOfTheDialog() {
        assertEquals("dialog97.html", read("""{"introMessage": "remote::version"}""").toPa2Config(provider).introMessage)
    }

    @Test
    fun anotherIntroMessageIsKeptAndAnEmptyOneIsEmpty() {
        assertEquals("Welcome", read("""{"introMessage": "Welcome"}""").toPa2Config(provider).introMessage)
        assertEquals("", read("{}").toPa2Config(provider).introMessage)
        assertEquals("", read("""{"introMessage": null}""").toPa2Config(provider).introMessage)
    }

    @Test
    fun theDefaultConfigOfTheBuildIsReadFromAnEmptyAnswer() {
        val config = provider.defaultPa2Config()
        assertEquals(TIMELINE_POLLING_INTERVAL_SECS, config.timelinePollingIntervalSecs)
        assertTrue(config.timelinePollingEnabled)
    }

    @Test
    fun theEntryOfTheStationsIsForcedUnlessTheServerSaysOtherwise() {
        assertTrue(read("{}").toPa2Config(provider).forceRadioMenuVisibility)
        assertTrue(read("""{"forceRadioMenuVisibility": true}""").toPa2Config(provider).forceRadioMenuVisibility)
        assertFalse(read("""{"forceRadioMenuVisibility": false}""").toPa2Config(provider).forceRadioMenuVisibility)
    }

    @Test
    fun aTapOnAStationPlaysItUnlessTheServerSaysOtherwise() {
        assertFalse(read("{}").toPa2Config(provider).stationTapOpensDetails)
        assertFalse(read("""{"stationTapOpensDetails": false}""").toPa2Config(provider).stationTapOpensDetails)
        assertTrue(read("""{"stationTapOpensDetails": true}""").toPa2Config(provider).stationTapOpensDetails)
    }

    @Test
    fun aPageOfTheTimelineHasFiftyEntriesUnlessTheServerSaysOtherwise() {
        assertEquals(50, read("{}").toPa2Config(provider).timelinePageSize)
        assertEquals(50, Pa2ConfigDto().toPa2Config(provider).timelinePageSize)
        assertEquals(25, read("""{"timelinePageSize": 25}""").toPa2Config(provider).timelinePageSize)
        assertEquals(100, read("""{"timelinePageSize": 100}""").toPa2Config(provider).timelinePageSize)
    }

    @Test
    fun aPageSizeOfZeroOrLessWouldLoadNothingSoTheValueOfTheApplicationApplies() {
        assertEquals(50, read("""{"timelinePageSize": 0}""").toPa2Config(provider).timelinePageSize)
        assertEquals(50, read("""{"timelinePageSize": -10}""").toPa2Config(provider).timelinePageSize)
        assertEquals(0, read("""{"timelinePageSize": 0}""").timelinePageSize)
    }

    @Test
    fun theTwoButtonsOfSyncShowUnlessTheServerHidesOne() {
        assertTrue(read("{}").toPa2Config(provider).showSettingsSyncDownloadsButton)
        assertTrue(read("{}").toPa2Config(provider).showSettingsSyncLibraryButton)
        assertFalse(read("""{"showSettingsSyncDownloadsButton": false}""").toPa2Config(provider).showSettingsSyncDownloadsButton)
        assertTrue(read("""{"showSettingsSyncDownloadsButton": false}""").toPa2Config(provider).showSettingsSyncLibraryButton)
        assertFalse(read("""{"showSettingsSyncLibraryButton": false}""").toPa2Config(provider).showSettingsSyncLibraryButton)
        assertTrue(read("""{"showSettingsSyncLibraryButton": false}""").toPa2Config(provider).showSettingsSyncDownloadsButton)
    }
}
