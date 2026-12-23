package luci.sixsixsix.powerampache2.common

import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Pa2ConfigTest {
    /** the values the application has no default for come from the build */
    private fun config(introMessage: String = "", pollingIntervalSecs: Int = TIMELINE_POLLING_INTERVAL_SECS) = Pa2Config(
        queueResetOnNewSession = true,
        dogmazicDemoUser = "demo",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = true,
        dogmazicDemoToken = "token",
        dogmazicDemoUrl = "https://demo.example.com",
        playlistsUserFetch = true,
        smartlistsUserFetch = true,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false,
        introMessage = introMessage,
        timelinePollingIntervalSecs = pollingIntervalSecs
    )

    @Test
    fun theTimelineIsPolledEverySixtySecondsByDefault() {
        val config = config()
        assertEquals(TIMELINE_POLLING_INTERVAL_SECS, config.timelinePollingIntervalSecs)
        assertEquals(60, TIMELINE_POLLING_INTERVAL_SECS)
        assertTrue(config.timelinePollingEnabled)
    }

    @Test
    fun anIntervalOfZeroOrLessTurnsThePollingOff() {
        assertFalse(config(pollingIntervalSecs = 0).timelinePollingEnabled)
        assertFalse(config(pollingIntervalSecs = -1).timelinePollingEnabled)
        assertEquals(0, config(pollingIntervalSecs = 0).timelinePollingIntervalSecs)
        assertEquals(-30, config(pollingIntervalSecs = -30).timelinePollingIntervalSecs)
    }

    @Test
    fun anyPositiveIntervalKeepsThePollingOn() {
        assertTrue(config(pollingIntervalSecs = 1).timelinePollingEnabled)
        assertTrue(config(pollingIntervalSecs = 300).timelinePollingEnabled)
        assertEquals(300, config(pollingIntervalSecs = 300).timelinePollingIntervalSecs)
    }

    @Test
    fun theValuesOfTheOtherFieldsByDefault() {
        val config = config()
        assertTrue(config.playlistAddNewEnable)
        assertEquals(PLAYLIST_FETCH_LIMIT, config.playlistFetchLimit)
        assertEquals(0, config.playlistFetchLimit)
        assertEquals(PLAYLIST_SONGS_FETCH_LIMIT, config.playlistSongsFetchLimit)
        assertEquals(100, config.playlistSongsFetchLimit)
        assertEquals(PLAYBACK_ERRORS_RETRIES, config.playbackErrorRetries)
        assertEquals(16, config.playbackErrorRetries)
        assertEquals("", config.loginWarning)
        assertEquals(CLEAR_LIBRARY_ON_CATALOG_CLEAN, config.clearLibraryOnCatalogClean)
        assertTrue(config.clearLibraryOnCatalogClean)
        assertEquals(FETCH_ALBUMS_WITH_ARTISTS, config.fetchAlbumsWithArtist)
        assertTrue(config.fetchAlbumsWithArtist)
        assertEquals(ALBUM_HIGHEST_FETCH_LIMIT, config.albumHighestFetchLimit)
        assertEquals(500, config.albumHighestFetchLimit)
        assertEquals(SONGS_HIGHEST_LIMIT_FETCH, config.songsHighestFetchLimit)
        assertEquals(5000, config.songsHighestFetchLimit)
        assertEquals(SONGS_FLAGGED_LIMIT_FETCH, config.songsFlaggedFetchLimit)
        assertEquals(5000, config.songsFlaggedFetchLimit)
        assertEquals(SONGS_FREQUENT_LIMIT_FETCH, config.songsFrequentFetchLimit)
        assertEquals(5000, config.songsFrequentFetchLimit)
        assertEquals(SONGS_RECENT_LIMIT_FETCH, config.songsRecentFetchLimit)
        assertEquals(666, config.songsRecentFetchLimit)
        assertEquals(QUEUE_SIZE_LIMIT, config.queueSizeLimit)
        assertEquals(6666, config.queueSizeLimit)
        assertEquals(REMOVE_DUPLICATE_SONGS, config.removeDuplicateSongs)
        assertFalse(config.removeDuplicateSongs)
        assertEquals(REMOVE_DUPLICATE_ALBUMS, config.removeDuplicateAlbums)
        assertFalse(config.removeDuplicateAlbums)
        assertEquals(0.0f, config.hideAlbumsRatedBelow, 0f)
        assertEquals("", config.featureString)
        assertFalse(config.showSettingsExportDbButton)
        assertEquals(ENABLE_EXT_DIR_DOWNLOADS, config.enableExternalDirDownloads)
        assertTrue(config.enableExternalDirDownloads)
        assertTrue(config.performOfflineSongsSanityCheck)
        assertFalse(config.forceOfflineSongsSanityCheck)
        assertEquals(SETTINGS_IS_DOWNLOAD_SDCARD, config.isDownloadsSdCardOptionEnabled)
        assertTrue(config.isDownloadsSdCardOptionEnabled)
        assertEquals(API_RECORD_PLAY_ENABLE, config.isRecordPlayApiEnabled)
        assertTrue(config.isRecordPlayApiEnabled)
        assertEquals(FORCE_SKIP_NETWORK_ERROR, config.forceSkipOnNetworkError)
        assertFalse(config.forceSkipOnNetworkError)
    }

    @Test
    fun theMenuTheStationsAndTheTimelineHaveTheirValuesByDefault() {
        val config = config()
        assertTrue(config.forceRadioMenuVisibility)
        assertFalse(config.stationTapOpensDetails)
        assertEquals(TIMELINE_PAGE_SIZE, config.timelinePageSize)
        assertEquals(50, config.timelinePageSize)
        assertTrue(FORCE_RADIO_MENU_VISIBILITY)
        assertFalse(STATION_TAP_OPENS_DETAILS)
    }

    @Test
    fun theTwoButtonsOfSyncShowByDefault() {
        val config = config()
        assertTrue(config.showSettingsSyncDownloadsButton)
        assertTrue(config.showSettingsSyncLibraryButton)
        assertTrue(SHOW_SETTINGS_SYNC_DOWNLOADS_BUTTON)
        assertTrue(SHOW_SETTINGS_SYNC_LIBRARY_BUTTON)
    }

    @Test
    fun aServerCanHideEachButtonApart() {
        assertFalse(config().copy(showSettingsSyncDownloadsButton = false).showSettingsSyncDownloadsButton)
        assertTrue(config().copy(showSettingsSyncDownloadsButton = false).showSettingsSyncLibraryButton)
        assertFalse(config().copy(showSettingsSyncLibraryButton = false).showSettingsSyncLibraryButton)
        assertTrue(config().copy(showSettingsSyncLibraryButton = false).showSettingsSyncDownloadsButton)
    }

    @Test
    fun theValuesOfTheMenuTheStationsAndTheTimelineGivenAreKept() {
        assertFalse(config().copy(forceRadioMenuVisibility = false).forceRadioMenuVisibility)
        assertTrue(config().copy(stationTapOpensDetails = true).stationTapOpensDetails)
        assertEquals(25, config().copy(timelinePageSize = 25).timelinePageSize)
        assertEquals(0, config().copy(timelinePageSize = 0).timelinePageSize)
    }

    @Test
    fun anEmptyIntroMessageIsNotShown() {
        val config = config()
        assertEquals(INTRO_MESSAGE_DEFAULT, config.introMessage)
        assertFalse(config.shouldShowIntroMessage)
        assertFalse(config.isIntroMessageLocal)
        assertFalse(config.isIntroMessageUserString())
    }

    @Test
    fun anIntroMessageWrittenByTheServerIsShownAsAText() {
        val config = config(introMessage = "Welcome to this server")
        assertTrue(config.shouldShowIntroMessage)
        assertFalse(config.isIntroMessageLocal)
        assertTrue(config.isIntroMessageUserString())
    }

    @Test
    fun anIntroMessageThatIsAnAddressOrAFileIsNotShownAsAText() {
        assertFalse(config(introMessage = INTRO_MESSAGE_REMOTE_VERSION).isIntroMessageUserString())
        assertFalse(config(introMessage = "dialog97.html").isIntroMessageUserString())
        assertFalse(config(introMessage = "page.htm").isIntroMessageUserString())
        assertFalse(config(introMessage = "notes.txt").isIntroMessageUserString())
    }

    @Test
    fun anIntroMessageKeptInTheApplicationIsNotShownAsAText() {
        val config = config(introMessage = INTRO_MESSAGE_LOCAL_ASSET)
        assertTrue(config.isIntroMessageLocal)
        assertFalse(config.isIntroMessageUserString())
    }

    @Test
    fun theFlagsOfTheIntroMessageFollowTheMessageOfACopy() {
        val shown = config(introMessage = "Welcome").copy(introMessage = "")
        assertFalse(shown.shouldShowIntroMessage)
        assertFalse(shown.isIntroMessageUserString())
        val remote = config().copy(introMessage = INTRO_MESSAGE_REMOTE_VERSION)
        assertTrue(remote.shouldShowIntroMessage)
        assertFalse(remote.isIntroMessageUserString())
        val local = config().copy(introMessage = INTRO_MESSAGE_LOCAL_ASSET)
        assertTrue(local.isIntroMessageLocal)
        assertFalse(local.isIntroMessageUserString())
    }

    @Test
    fun theFixedValuesOfTheConstants() {
        assertEquals("remote::version", INTRO_MESSAGE_REMOTE_VERSION)
        assertEquals("local::asset", INTRO_MESSAGE_LOCAL_ASSET)
        assertEquals("", INTRO_MESSAGE_DEFAULT)
        assertEquals(5000, SONGS_DEFAULT_LIMIT_FETCH)
        assertTrue(PLAYLIST_ADD_NEW_ENABLE)
        assertTrue(API_RECORD_PLAY_ENABLE)
        assertTrue(SETTINGS_IS_DOWNLOAD_SDCARD)
        assertFalse(FORCE_SKIP_NETWORK_ERROR)
        assertTrue(ENABLE_EXT_DIR_DOWNLOADS)
        assertTrue(CLEAR_LIBRARY_ON_CATALOG_CLEAN)
        assertTrue(FETCH_ALBUMS_WITH_ARTISTS)
    }
}
