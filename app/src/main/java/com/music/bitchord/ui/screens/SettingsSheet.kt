package com.music.bitchord.ui.screens

import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.wear.WatchInstaller
import android.content.Context
import androidx.annotation.StringRes
import android.content.Intent
import android.media.AudioFormat
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WebAssetOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Wifi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.music.bitchord.data.lyrics.translationLanguageName
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.IosAlertDialog
import com.music.bitchord.ui.components.IosAlertHeader
import com.music.bitchord.ui.components.IosAlertButton
import com.music.bitchord.ui.components.PillTextField
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.components.iosMenuColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import com.music.bitchord.ui.haptics.HapticsSettings
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.lockscreen.LockScreenAccess
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.music.bitchord.ui.components.PillSegmentedControl
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.languageDisplayNameRes
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.supportedPerformanceRefreshRates
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LockScreenClockMode
import com.music.bitchord.data.settings.LockScreenStyle
import com.music.bitchord.data.settings.UiStyle
import com.music.bitchord.data.settings.PopularMarkerMode
import com.music.bitchord.data.settings.MaterialYouColors
import com.music.bitchord.data.model.LockShortcut
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.R
import com.music.bitchord.widget.MediaWidgetSnapshot
import com.music.bitchord.AppIcon
import com.music.bitchord.AppIconChoice
import com.music.bitchord.data.sources.DeviceCodecs
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.stats.Backup
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.ui.player.fullBleedArtworkAvailable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAccountScrobbling: () -> Unit,
    onEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    /** Opens [DriveBackupScreen], under Backup and Restore. */
    onDriveBackup: () -> Unit,
    onLyricsSources: () -> Unit,
    /** Opens the Home order and visibility editor. */
    onCustomizeHome: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onSources: () -> Unit,
    onListenTogether: () -> Unit,
    onWearOs: () -> Unit,
    /** Opens [ConnectScreen]: the BitChord desktop app on the same network. */
    onConnect: () -> Unit = {},
    onSpotifyCanvasAuth: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    /** Opens the app-wide proxy editor, under Network. */
    onEditProxy: () -> Unit = {},
    /**
     * Asks before [mode] is turned on: it hands volume to the DAC at full
     * scale. Shown in the app's frosted alert, which needs the app's blur.
     */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /**
     * The category this page is, or null for the main page — which lists the
     * categories rather than their rows, until something is typed into its
     * search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
) {
    val context = LocalContext.current

    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val hapticFeedback by AppSettings.hapticFeedbackEnabled.collectAsStateWithLifecycle()
    val automixModels by AutomixModels.state.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val automixSameAlbum by AppSettings.automixSameAlbum.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val smartTrackBuffering by AppSettings.smartTrackBuffering.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    // A property of the hardware, so it is read once rather than remembered
    // against a key that can never change — see [DeviceCodecs.playsDolbyAtmos],
    // which caches the codec-list walk for the life of the process.
    val dolbyAtmosSupported = DeviceCodecs.playsDolbyAtmos
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val bestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val listenTogetherButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val keepScreenOn by AppSettings.keepScreenOn.collectAsStateWithLifecycle()
    val lockScreenPlayer by AppSettings.lockScreenPlayer.collectAsStateWithLifecycle()
    val lockScreenWhenPaused by AppSettings.lockScreenWhenPaused.collectAsStateWithLifecycle()
    val lockScreenClockMode by AppSettings.lockScreenClockMode.collectAsStateWithLifecycle()
    val lockScreenAnimatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val lockScreenTallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val lockScreenQuickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val lockScreenKeepAwake by AppSettings.lockScreenKeepAwake.collectAsStateWithLifecycle()
    val lockScreenStyle by AppSettings.lockScreenStyle.collectAsStateWithLifecycle()
    val lockShortcutLeft by AppSettings.lockShortcutLeft.collectAsStateWithLifecycle()
    val lockShortcutRight by AppSettings.lockShortcutRight.collectAsStateWithLifecycle()
    val lockShortcutBottomLeft by AppSettings.lockShortcutBottomLeft.collectAsStateWithLifecycle()
    val lockShortcutBottomRight by AppSettings.lockShortcutBottomRight.collectAsStateWithLifecycle()
    val lockScreenKeepAwakeLyrics by AppSettings.lockScreenKeepAwakeLyrics.collectAsStateWithLifecycle()
    val materialYouColors by AppSettings.materialYouColors.collectAsStateWithLifecycle()
    val uiStyle by AppSettings.uiStyle.collectAsStateWithLifecycle()
    val lockHideKaraoke by AppSettings.lockHideKaraoke.collectAsStateWithLifecycle()
    val likeHeart by AppSettings.likeHeart.collectAsStateWithLifecycle()
            val castIconGoogle by AppSettings.castIconGoogle.collectAsStateWithLifecycle()
    val exploreSpotify by AppSettings.exploreSpotify.collectAsStateWithLifecycle()
    val hideNavLabels by AppSettings.hideNavLabels.collectAsStateWithLifecycle()
    val hideVideoBadge by AppSettings.hideVideoBadge.collectAsStateWithLifecycle()
    val hideExplicitBadge by AppSettings.hideExplicitBadge.collectAsStateWithLifecycle()
    val popularMarkerMode by AppSettings.popularMarkerMode.collectAsStateWithLifecycle()
    val showAlbumExtraInfo by AppSettings.showAlbumExtraInfo.collectAsStateWithLifecycle()
    val miniSongTint by AppSettings.miniPlayerSongTint.collectAsStateWithLifecycle()
    val lockGlassOpacity by AppSettings.lockGlassOpacity.collectAsStateWithLifecycle()
    val lockGlassBlurDp by AppSettings.lockGlassBlurDp.collectAsStateWithLifecycle()
    val lockEdgeBlur by AppSettings.lockEdgeBlur.collectAsStateWithLifecycle()
    val spotifyInFeed by AppSettings.spotifyInFeed.collectAsStateWithLifecycle()
    val lockSlotApps by AppSettings.lockSlotApps.collectAsStateWithLifecycle()
    var pickingAppForSlot by remember { mutableStateOf<Int?>(null) }
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val glassOpacity by AppSettings.glassOpacity.collectAsStateWithLifecycle()
    val materialOpacity by AppSettings.materialOpacity.collectAsStateWithLifecycle()
    val materialTint by AppSettings.materialTint.collectAsStateWithLifecycle()
    val materialTone by AppSettings.materialTone.collectAsStateWithLifecycle()
    val lockMaterialOpacity by AppSettings.lockMaterialOpacity.collectAsStateWithLifecycle()
    val lockMaterialTint by AppSettings.lockMaterialTint.collectAsStateWithLifecycle()
    val lockMaterialTone by AppSettings.lockMaterialTone.collectAsStateWithLifecycle()
    val widgetStyle by AppSettings.widgetStyle.collectAsStateWithLifecycle()
    val widgetGlassOpacity by AppSettings.widgetGlassOpacity.collectAsStateWithLifecycle()
    val widgetGlassBlurDp by AppSettings.widgetGlassBlurDp.collectAsStateWithLifecycle()
    val widgetMaterialOpacity by AppSettings.widgetMaterialOpacity.collectAsStateWithLifecycle()
    val widgetMaterialTint by AppSettings.widgetMaterialTint.collectAsStateWithLifecycle()
    val widgetMaterialTone by AppSettings.widgetMaterialTone.collectAsStateWithLifecycle()
    val widgetShowQueue by AppSettings.widgetShowQueue.collectAsStateWithLifecycle()
    val widgetShowLike by AppSettings.widgetShowLike.collectAsStateWithLifecycle()
    val widgetShowShuffle by AppSettings.widgetShowShuffle.collectAsStateWithLifecycle()
    val widgetCanvasBg by AppSettings.widgetCanvasBg.collectAsStateWithLifecycle()
    val widgetAnimatedArtBg by AppSettings.widgetAnimatedArtBg.collectAsStateWithLifecycle()
    val widgetPillSongTint by AppSettings.widgetPillSongTint.collectAsStateWithLifecycle()
    val lockPillSongTint by AppSettings.lockPillSongTint.collectAsStateWithLifecycle()
    val widgetPillCoverBg by AppSettings.widgetPillCoverBg.collectAsStateWithLifecycle()
    val glassBlurDp by AppSettings.glassBlurDp.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val globeOpensLyricsSources by AppSettings.globeOpensLyricsSources.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val disableArtistVideo by AppSettings.disableArtistVideo.collectAsStateWithLifecycle()
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val proxyEnabled by AppSettings.proxyEnabled.collectAsStateWithLifecycle()
    val proxyProtocol by AppSettings.proxyProtocol.collectAsStateWithLifecycle()
    val proxyHost by AppSettings.proxyHost.collectAsStateWithLifecycle()
    val proxyPort by AppSettings.proxyPort.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val portraitCoverArt by AppSettings.portraitCoverArt.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val hideLyricsPreview by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val sessionId by AppSettings.audioSessionId.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val playingDolbyAtmos = playingFormat?.isDolbyAtmos == true
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val exportDownloads by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    val syncDownloadedPlaylists by AppSettings.syncDownloadedPlaylists.collectAsStateWithLifecycle()
    val downloadLikedSongs by AppSettings.downloadLikedSongs.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hidePlayerHandle by AppSettings.hidePlayerHandle.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val autoPlayOnBluetoothConnection by AppSettings.autoPlayOnBluetoothConnection.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val homeSpeedDial by AppSettings.homeSpeedDial.collectAsStateWithLifecycle()
    val hideHomeChips by AppSettings.hideHomeChips.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideHomePodcasts by AppSettings.hideHomePodcasts.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    // Scrobbling states
    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val smartUnified by AppSettings.smartSearchUnified.collectAsStateWithLifecycle()
    val geminiApiKey by AppSettings.geminiApiKey.collectAsStateWithLifecycle()
    val geminiEnabled by AppSettings.geminiEnabled.collectAsStateWithLifecycle()

    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()

    // Read here so the row can say "In a party · ABC123" rather than making
    // somebody open the screen to find out whether they are still in one.
    val party by ListenTogether.state.collectAsStateWithLifecycle()

    // Filters the rows below — see [SettingsSearch]. Blank shows everything,
    // exactly as if the field weren't there.
    // Saveable so a search survives a trip into one of the pages it found.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var confirmDeleteAutomixModel by remember { mutableStateOf(false) }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    val backupScope = rememberCoroutineScope()

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }
    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        AppSettings.setLocalMusicFolderUri(folder.toString())
    }

    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it — Drive, Files, a folder they already back up — and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            exportStatus = Backup.exportTo(context, target).fold(
                onSuccess = { months ->
                    context.getString(R.string.export_succeeded, context.countOfMonths(months))
                },
                onFailure = {
                    context.getString(R.string.export_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            importStatus = Backup.importFrom(context, source).fold(
                onSuccess = {
                    context.getString(R.string.import_succeeded, context.countOfMonths(it.months), it.from)
                },
                onFailure = {
                    context.getString(R.string.import_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    var showListenBrainzTokenDialog by remember { mutableStateOf(false) }
    var showGeminiKeyDialog by remember { mutableStateOf(false) }

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    // Made fresh on every pass rather than remembered: it tallies the rows
    // that answered to the query, and that tally has to start from zero each
    // time the query changes.
    //
    // A category page shows all of its rows, so it searches for nothing. The
    // main page searches every category at once: typed into, it lays out the
    // rows that answer from all of them, as the single page Settings once was.
    val search = SettingsSearch(if (section == null) searchQuery else "", inPage = section != null)
    val searching = section == null && searchQuery.isNotBlank()
    fun shows(category: SettingsCategory) = section == category || searching
    val watchAvailable = remember { WatchInstaller.available(context) }

    // What is left after a keystroke is a different list, and the offset the
    // last one was scrolled to means nothing in it.
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            // Skip the initial composition — on Activity recreation, and on
            // coming back from a page opened here: rememberSaveable already
            // restored the scroll position and the query it belongs to.
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings))
        if (section == null) {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = {},
                placeholder = stringResource(R.string.settings_search_hint),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )

            SearchableSettingsGroup(search) {
                val accountTitle = stringResource(R.string.account_integrations)
                // What the row opens is the scrobbling screen, so the services it
                // signs into are worth typing at this field even though none of
                // them is named on the row itself.
                row(accountTitle, "scrobbling", "last.fm", "listenbrainz") {
                    val avatarUrl = account?.thumbnailUrl?.takeIf { signedIn }
                    SettingsRow(
                        icon = SfIcons.Person,
                        iconContent = avatarUrl?.let { url ->
                            {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(ICON_SIZE).clip(CircleShape),
                                )
                            }
                        },
                        title = accountTitle,
                        subtitle = account?.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        onClick = onAccountScrobbling,
                    )
                }
                // Sits with the account rather than with Playback: a party is up to
                // five signed-in people, and being signed in is the whole of what
                // the row needs before it will do anything.
                val listenTogetherTitle = stringResource(R.string.listen_together)
                row(listenTogetherTitle, "jam", "party", "sync", "friends") {
                    SettingsRow(
                        icon = SfIcons.Groups,
                        title = listenTogetherTitle,
                        subtitle = party.code?.let {
                            stringResource(R.string.listen_together_in_party, it)
                        } ?: stringResource(R.string.listen_together_subtitle),
                        badge = party.members.size.takeIf { party.inParty && it > 1 }?.toString(),
                        onClick = onListenTogether,
                    )
                }
                // The other way to play with another device: your own PC, on
                // the same network, as Spotify Connect does it.
                val connectTitle = stringResource(R.string.connect_to_pc)
                row(connectTitle, "pc", "desktop", "computer", "laptop", "devices", "connect", "transfer") {
                    ConnectSettingsRow(onClick = onConnect)
                }
            }

            // The row that used to sit at the top of this group was called
            // "Lossless / HQ Audio" and toggled `SourceRegistry.setModuleEnabled` —
            // it switched the *module source* on and off, not lossless. Sources
            // above lists that as the module's own row now. Lossless itself is no
            // longer a setting at all — see
            // [SourceResolver.requestForNow][com.music.bitchord.data.sources.SourceResolver.requestForNow].
            SearchableSettingsGroup(search, header = stringResource(R.string.audio_quality)) {
                val sourceTitle = stringResource(R.string.source)
                val sourceSubtitle = stringResource(R.string.sources_subtitle)
                row(sourceTitle, sourceSubtitle, "addon", "lossless") {
                    SettingsRow(
                        icon = SfIcons.Extension,
                        title = sourceTitle,
                        subtitle = sourceSubtitle,
                        onClick = onSources,
                    )
                }
                // One line on purpose: it qualifies the row above rather than
                // being a setting of its own, so it reads as part of Sources.
                val directSourceTitle = stringResource(R.string.direct_source_stream)
                // Drawn like the animated-cover cellular line: no icon, no divider.
                row(directSourceTitle, "addon", "direct", "prefetch", "read-ahead", divided = false) {
                    // Off for the length of a party: holding every fetch until a
                    // track is about to play would leave this phone behind the
                    // others at each sync — see [DirectSourceGate.isActive].
                    SettingsSubRow(
                        title = directSourceTitle,
                        checked = directSourceStream && !party.inParty,
                        onCheckedChange = AppSettings::setDirectSourceStream,
                        subtitle = stringResource(R.string.direct_source_stream_in_party).takeIf { party.inParty },
                        enabled = !party.inParty,
                    )
                }
                val onWifiTitle = stringResource(R.string.on_wifi)
                row(onWifiTitle, "wi-fi", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.Wifi,
                        title = onWifiTitle,
                        subtitle = stringResource(R.string.on_wifi_subtitle),
                        badge = stringResource(R.string.in_use).takeIf { metered == false },
                        value = wifiQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_WIFI) },
                    )
                }
                val onMobileDataTitle = stringResource(R.string.on_mobile_data)
                row(onMobileDataTitle, "cellular", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.SignalCellularAlt,
                        title = onMobileDataTitle,
                        subtitle = stringResource(R.string.on_mobile_data_subtitle),
                        badge = stringResource(R.string.in_use).takeIf { metered == true },
                        value = cellularQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_CELLULAR) },
                    )
                }
                // Sits with the quality ceilings rather than with Playback: it
                // decides which version of a track gets fetched, the same question
                // the two rows above answer, and not how one is played back.
                //
                // Greyed rather than hidden where the device can't decode E-AC-3.
                // A missing row reads as a feature the app doesn't have; a disabled
                // one with a reason under it is the difference between "BitChord
                // has no Atmos" and "this phone has no Dolby decoder", and only the
                // second is true. The stored preference is left untouched either
                // way — see [AppSettings.dolbyAtmos].
                val dolbyAtmosTitle = stringResource(R.string.dolby_atmos)
                row(dolbyAtmosTitle, "surround", "e-ac-3") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            iconPainter = painterResource(R.drawable.ic_dolby_atmos),
                            title = dolbyAtmosTitle,
                            subtitle = stringResource(
                                if (dolbyAtmosSupported) {
                                    R.string.dolby_atmos_subtitle
                                } else {
                                    R.string.dolby_atmos_unavailable
                                },
                            ),
                            enabled = dolbyAtmosSupported,
                            trailing = {
                                IosSwitch(
                                    checked = dolbyAtmos && dolbyAtmosSupported,
                                    onCheckedChange = AppSettings::setDolbyAtmos,
                                    enabled = dolbyAtmosSupported,
                                )
                            },
                            onClick = { AppSettings.setDolbyAtmos(!dolbyAtmos) },
                        )
                    }
                }
            }

            // The categories, each a page of its own — until there is a query,
            // when their rows answer here instead (below).
            if (!searching) {
                SettingsCategoryList(onOpen = onOpenSection)
                if (watchAvailable) {
                    SettingsGroup {
                        WearOsSettingsRow(onClick = onWearOs)
                    }
                }
            }
        }

        // Its own group rather than rows bolted onto the two above, because a
        // download is not a third kind of connection. The ceilings answer "what
        // does this minute cost"; these answer "what am I keeping, and when may
        // it be fetched" — and those two questions only make sense read
        // together, which is what puts them side by side here.
        if (shows(SettingsCategory.DOWNLOADS)) SearchableSettingsGroup(search, header = stringResource(R.string.downloads)) {
            val downloadQualityTitle = stringResource(R.string.download_quality)
            row(downloadQualityTitle, "offline", "lossless") {
                SettingsRow(
                    icon = SfIcons.Download,
                    title = downloadQualityTitle,
                    subtitle = stringResource(R.string.download_quality_subtitle, downloadQuality.perTrack),
                    value = downloadQuality.localizedLabel(),
                    onClick = { onOpenChoice(SettingsChoiceKind.DOWNLOAD_QUALITY) },
                )
            }
            // Reads as part of Download quality above it, not as a setting
            // of its own — same treatment as Play animated cover over
            // cellular gets under Animated cover art.
            val downloadWifiOnlyTitle = stringResource(R.string.download_wifi_only)
            row(downloadWifiOnlyTitle, "wi-fi", "cellular", divided = false) {
                SettingsSubRow(
                    title = downloadWifiOnlyTitle,
                    subtitle = stringResource(R.string.download_wifi_only_subtitle),
                    checked = wifiOnlyDownloads,
                    onCheckedChange = AppSettings::setWifiOnlyDownloads,
                    badge = stringResource(R.string.blocking).takeIf { wifiOnlyDownloads && metered == true },
                )
            }
            val exportDownloadsTitle = stringResource(R.string.export_compatible_downloads)
            row(exportDownloadsTitle, "music folder") {
                SettingsSubRow(
                    title = exportDownloadsTitle,
                    checked = exportDownloads,
                    onCheckedChange = AppSettings::setExportDownloads,
                    subtitle = "Music/BitChord".takeIf { exportDownloads },
                )
            }
            val importOriginalTitle = stringResource(R.string.import_original_downloads)
            row(importOriginalTitle, "import", "original", "music folder") {
                SettingsRow(
                    icon = SfIcons.Download,
                    title = importOriginalTitle,
                    subtitle = stringResource(R.string.import_original_downloads_subtitle),
                    onClick = { AppSettings.setExportDownloads(true) },
                )
            }
            val syncPlaylistsTitle = stringResource(R.string.sync_downloaded_playlists)
            row(syncPlaylistsTitle, "playlist", "new songs", "background", "automatic") {
                SettingsSubRow(
                    title = syncPlaylistsTitle,
                    checked = syncDownloadedPlaylists,
                    onCheckedChange = AppSettings::setSyncDownloadedPlaylists,
                    subtitle = stringResource(R.string.sync_downloaded_playlists_subtitle),
                )
            }
            val downloadLikedTitle = stringResource(R.string.download_liked_songs)
            row(downloadLikedTitle, "liked", "favorites", "offline", "automatic") {
                SettingsSubRow(
                    title = downloadLikedTitle,
                    checked = downloadLikedSongs,
                    onCheckedChange = AppSettings::setDownloadLikedSongs,
                    subtitle = stringResource(R.string.download_liked_songs_subtitle),
                )
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.playback),
            footer = stringResource(R.string.bit_perfect_bypassed_footer).takeIf { bitPerfectReady },
        ) {
            val outputPrecisionTitle = stringResource(R.string.output_precision)
            row(outputPrecisionTitle, "pcm", "bit depth", "sample rate", "dac") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = outputPrecisionTitle,
                    subtitle = buildString {
                        append(outputStatus.sink)
                        append(" · ")
                        append(outputStatus.deviceName)
                        (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                            ?.let { append(" · ${it / 1000.0} kHz") }
                        append(" · ")
                        append(AudioOutputStatus.encodingLabel(outputStatus))
                    },
                )
                SegmentedControl(
                    options = OutputPcmMode.entries.map { it.localizedLabel() },
                    selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                    onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val preferUsbDacTitle = stringResource(R.string.prefer_usb_dac)
            row(preferUsbDacTitle, "headphone", "output") {
                SettingsSubRow(
                    title = preferUsbDacTitle,
                    subtitle = stringResource(R.string.prefer_usb_dac_subtitle),
                    checked = preferUsbDac,
                    onCheckedChange = AppSettings::setPreferUsbDac,
                    badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
                )
            }
            val bitPerfectTitle = stringResource(R.string.bit_perfect_output)
            row(bitPerfectTitle, "usb", "dac", "exclusive", "hi-res", "bitperfect") {
                // The mode and the device it names can both be long, so they
                // go under the title rather than beside it, where they left
                // the title and status no room.
                SettingsRow(
                    icon = SfIcons.Usb,
                    title = bitPerfectTitle,
                    subtitleContent = {
                        Column {
                            Text(
                                text = bitPerfectSubtitle(bitPerfectMode, bitPerfectStatus),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = bitPerfectMode.localizedLabel(),
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = { onOpenChoice(SettingsChoiceKind.BIT_PERFECT) },
                )
            }
            // The DAC's own attenuator: the only volume direct USB has, since
            // nothing upstream may scale a sample. It and the row after it
            // belong to Bit-perfect output, so neither is divided from it.
            dacVolume?.let { volume ->
                val dacVolumeTitle = stringResource(R.string.dac_volume)
                row(dacVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SliderRow(
                        icon = SfIcons.VolumeUp,
                        title = dacVolumeTitle,
                        subtitle = stringResource(R.string.dac_volume_subtitle),
                        value = "%.1f dB".format(volume.currentDb),
                        sliderValue = volume.currentDb.toFloat(),
                        onSliderValue = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                        valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                        steps = 0,
                    )
                }
            }
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                val fixedVolumeTitle = stringResource(R.string.usb_allow_fixed_volume)
                row(fixedVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SettingsSubRow(
                        title = fixedVolumeTitle,
                        subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                        checked = usbAllowFixedVolume,
                        onCheckedChange = { on ->
                            if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                        },
                    )
                }
            }
            if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupported) {
                val convertTitle = stringResource(R.string.convert_for_limited_dac)
                row(convertTitle, "convert", "resample", "usb", "dac", "bitperfect", divided = false) {
                    SettingsSubRow(
                        title = convertTitle,
                        subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                        checked = convertForLimitedDac,
                        onCheckedChange = AppSettings::setConvertForLimitedDac,
                    )
                }
            }
            val loudnessTitle = stringResource(R.string.loudness_normalization)
            row(loudnessTitle, "loudness", "volume", "normalize", "replaygain", "lufs") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = null,
                        title = loudnessTitle,
                        subtitle = stringResource(R.string.loudness_normalization_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = loudnessNormalization,
                                onCheckedChange = AppSettings::setLoudnessNormalization,
                            )
                        },
                        onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
                    )
                }
            }
            val loudnessSpeakerTitle = stringResource(R.string.loudness_off_on_speaker)
            row(loudnessSpeakerTitle, "loudness", "speaker", "normalize") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsSubRow(
                        title = loudnessSpeakerTitle,
                        subtitle = stringResource(R.string.loudness_off_on_speaker_subtitle),
                        checked = loudnessOffOnSpeaker,
                        onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                    )
                }
            }
            // Automix decides its own length from each pair of tracks —
            // tempo, key, structure — so it replaces the manual slider rather
            // than needing it set to anything first.
            if (!smartFade) {
                val crossfadeTitle = stringResource(R.string.crossfade)
                row(crossfadeTitle, "fade", "gapless") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SliderRow(
                            icon = SfIcons.Waves,
                            title = crossfadeTitle,
                            subtitle = stringResource(R.string.crossfade_subtitle),
                            value = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                            sliderValue = crossfade.toFloat(),
                            onSliderValue = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                        )
                    }
                }
            }
            val automixTitle = stringResource(R.string.automix)
            val artTransitionTitle = stringResource(R.string.automix_art_transition)
            val miniArtTransitionTitle = stringResource(R.string.automix_mini_art_transition)
            val automixSameAlbumTitle = stringResource(R.string.automix_same_album)
            row(
                automixTitle, "crossfade", "smart fade", "mix", "beta",
                automixSameAlbumTitle.takeIf { smartFade }, "album".takeIf { smartFade }, "gapless".takeIf { smartFade },
                artTransitionTitle.takeIf { smartFade }, miniArtTransitionTitle.takeIf { smartFade },
            ) {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = automixTitle,
                        badge = stringResource(R.string.beta),
                        subtitle = stringResource(
                            if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle,
                        ),
                        trailing = {
                            IosSwitch(
                                checked = smartFade,
                                onCheckedChange = AppSettings::setSmartFadeEnabled,
                            )
                        },
                        onClick = { AppSettings.setSmartFadeEnabled(!smartFade) },
                    )
                    if (smartFade) {
                        val artwork by AppSettings.autoMixArtwork.collectAsStateWithLifecycle()
                        SettingsSubRow(
                            title = automixSameAlbumTitle,
                            subtitle = stringResource(R.string.automix_same_album_subtitle),
                            checked = automixSameAlbum,
                            onCheckedChange = AppSettings::setAutomixSameAlbum,
                            enabled = !bitPerfectReady,
                            subtitleEndPadding = 12.dp,
                        )
                        SettingsSubRow(
                            title = artTransitionTitle,
                            subtitle = stringResource(R.string.automix_art_transition_subtitle),
                            checked = artwork.artTransition,
                            onCheckedChange = AppSettings::setAutoMixArtTransition,
                            enabled = !bitPerfectReady,
                            subtitleEndPadding = 12.dp,
                        )
                        SettingsSubRow(
                            title = miniArtTransitionTitle,
                            subtitle = stringResource(R.string.automix_mini_art_transition_subtitle),
                            checked = artwork.miniPlayerTransition,
                            onCheckedChange = AppSettings::setAutoMixMiniPlayerTransition,
                            enabled = !bitPerfectReady,
                            titleMaxLines = 2,
                            subtitleEndPadding = 12.dp,
                        )
                    }
                }
            }
            // Karaoke is opt-in while in beta: it works every song out on the phone as it
            // plays, which only a fast one keeps up with for all four stems (a slower one
            // finds the vocals alone), and it runs hot doing it. Turning it on says so
            // first; turning it off needs no warning.
            val karaokeTitle = stringResource(R.string.karaoke_setting)
            row(karaokeTitle, "karaoke", "sing", "stems", "vocals", "beta") {
                val karaokeFeature by AppSettings.karaokeFeature.collectAsStateWithLifecycle()
                val karaokeUnsupported by com.music.bitchord.playback.karaoke.KaraokeDevice.unsupported
                    .collectAsStateWithLifecycle()
                val karaokeVocalsOnly by com.music.bitchord.playback.karaoke.KaraokeDevice.vocalsOnly
                    .collectAsStateWithLifecycle()
                val karaokeShortfalls by com.music.bitchord.playback.karaoke.KaraokeDevice.shortfalls
                    .collectAsStateWithLifecycle()
                val setKaraoke = { on: Boolean ->
                    if (on) KaraokeAlert.asking = true else AppSettings.setKaraokeFeature(false)
                }
                SettingsRow(
                    icon = SfIcons.MusicMicrophone,
                    title = karaokeTitle,
                    badge = stringResource(R.string.beta),
                    subtitle = stringResource(
                        when {
                            karaokeUnsupported -> R.string.karaoke_setting_unsupported
                            karaokeVocalsOnly -> R.string.karaoke_setting_vocals_only
                            else -> R.string.karaoke_setting_subtitle
                        },
                    ),
                    // On the vocals alone, every check the phone failed for the stems, with
                    // what it measured, under the line that says so.
                    subtitleContent = if (!karaokeUnsupported && karaokeVocalsOnly && karaokeShortfalls.isNotEmpty()) {
                        {
                            Column {
                                Text(
                                    text = stringResource(R.string.karaoke_setting_vocals_only),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                for (shortfall in karaokeShortfalls) {
                                    Text(
                                        text = "• " + karaokeShortfallText(shortfall),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    trailing = { IosSwitch(checked = karaokeFeature, onCheckedChange = setKaraoke) },
                    onClick = { setKaraoke(!karaokeFeature) },
                )
            }
            // Fork v7: stems separated in earlier sessions, kept so repeats
            // skip the buffer wait. Lives in the app cache (Android may clear
            // it under storage pressure); this row shows and clears it.
            val stemCacheTitle = stringResource(R.string.karaoke_stem_cache)
            row(stemCacheTitle, "karaoke", "cache", "stems", "storage", "free space") {
                val context = LocalContext.current
                val stemCache = remember(context) {
                    com.music.bitchord.playback.karaoke.StemCache(context)
                }
                var stemCacheMb by remember {
                    mutableStateOf((stemCache.totalBytes() / 1_000_000).toInt())
                }
                var stemCacheSongs by remember { mutableStateOf(stemCache.songCount()) }
                SettingsRow(
                    icon = Icons.Rounded.Cached,
                    title = stemCacheTitle,
                    subtitle = stringResource(
                        R.string.karaoke_stem_cache_subtitle,
                        stemCacheMb,
                        stemCacheSongs,
                    ),
                    onClick = {
                        stemCache.clear()
                        stemCacheMb = 0
                        stemCacheSongs = 0
                    },
                )
            }
            // The weights Automix and Karaoke run live outside the APK (see
            // AutomixModels): switching either on fetches its own, and this row
            // lets them be fetched ahead of time, retried after a failure, or
            // removed to free the space.
            val automixModelTitle = stringResource(R.string.automix_model)
            row(automixModelTitle, "automix", "karaoke", "model", "download", "storage", "free space") {
                val modelMb = (AutomixModels.totalBytes / 1_000_000).toInt()
                when (val model = automixModels) {
                    is AutomixModels.State.Downloading -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitle = stringResource(
                            R.string.automix_models_downloading,
                            modelMb,
                            (model.fraction * 100).toInt(),
                        ),
                    )
                    // The action sits under the description rather than on the
                    // right, where it squeezed the title and the text.
                    AutomixModels.State.Failed -> SettingsRow(
                        icon = null,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_models_failed),
                                stringResource(R.string.retry),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                    AutomixModels.State.Ready -> SettingsRow(
                        icon = SfIcons.Downloaded,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_ready, (AutomixModels.presentBytes / 1_000_000).toInt()),
                                stringResource(R.string.delete),
                                actionColor = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = { confirmDeleteAutomixModel = true },
                        trailing = {},
                    )
                    AutomixModels.State.Missing -> SettingsRow(
                        icon = null,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_missing),
                                stringResource(R.string.automix_model_download, (AutomixModels.missingBytes / 1_000_000).toInt()),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                }
            }
            val automixPerformanceTitle = stringResource(R.string.automix_performance)
            row(automixPerformanceTitle, "cpu", "battery") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = automixPerformanceTitle,
                        subtitle = stringResource(R.string.automix_performance_subtitle),
                        value = automixPerformance.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUTOMIX_PERFORMANCE) },
                    )
                }
            }
            val skipSilenceTitle = stringResource(R.string.skip_silence)
            row(skipSilenceTitle, "silence") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.VolumeOff,
                        title = skipSilenceTitle,
                        // Silence skipping is Media3's own processor, and
                        // `DefaultAudioSink.configure` appends that processor list
                        // only on its 16-bit branch — the float branch gets the
                        // format converter and nothing else. So on a float track
                        // this switch really does nothing, and the row says so
                        // rather than letting someone toggle it and wonder. The
                        // equaliser is unaffected: it runs upstream of that sink.
                        subtitle = if (outputStatus.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            stringResource(R.string.skip_silence_float_subtitle)
                        } else {
                            stringResource(R.string.skip_silence_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = skipSilence,
                                onCheckedChange = AppSettings::setSkipSilence,
                            )
                        },
                        onClick = { AppSettings.setSkipSilence(!skipSilence) },
                    )
                }
            }
            val smartTrackBufferingTitle = stringResource(R.string.smart_track_buffering)
            row(smartTrackBufferingTitle, "buffer", "buffering", "offline", "download", "network", "storage") {
                SettingsRow(
                    icon = null,
                    title = smartTrackBufferingTitle,
                    subtitle = stringResource(R.string.smart_track_buffering_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartTrackBuffering,
                            onCheckedChange = AppSettings::setSmartTrackBuffering,
                        )
                    },
                    onClick = { AppSettings.setSmartTrackBuffering(!smartTrackBuffering) },
                )
            }
            val hapticFeedbackTitle = stringResource(R.string.haptic_feedback)
            row(hapticFeedbackTitle, "haptic", "vibration", "feedback", "touch", "watch") {
                SettingsRow(
                    icon = SfIcons.SmartButton,
                    title = hapticFeedbackTitle,
                    subtitle = stringResource(R.string.haptic_feedback_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hapticFeedback,
                            onCheckedChange = AppSettings::setHapticFeedbackEnabled,
                        )
                    },
                    onClick = { AppSettings.setHapticFeedbackEnabled(!hapticFeedback) },
                )
            }
            val sleepTimerFadeOutTitle = stringResource(R.string.sleep_timer_fade_out)
            row(sleepTimerFadeOutTitle, "sleep", "timer", "fade") {
                SettingsRow(
                    icon = SfIcons.SleepTimer,
                    title = sleepTimerFadeOutTitle,
                    subtitle = stringResource(R.string.sleep_timer_fade_out_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = sleepTimerFadeOut,
                            onCheckedChange = AppSettings::setSleepTimerFadeOut,
                        )
                    },
                    onClick = { AppSettings.setSleepTimerFadeOut(!sleepTimerFadeOut) },
                )
            }
            val autoPlayOnBluetoothConnectionTitle = stringResource(R.string.auto_play_on_bluetooth_connection)
            row(autoPlayOnBluetoothConnectionTitle, "bluetooth", "auto", "play") {
                SettingsRow(
                    icon = BitChordIcons.BluetoothBroadcast,
                    title = autoPlayOnBluetoothConnectionTitle,
                    subtitle = stringResource(R.string.auto_play_on_bluetooth_connection_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = autoPlayOnBluetoothConnection,
                            onCheckedChange = AppSettings::setAutoPlayOnBluetoothConnection,
                        )
                    },
                    onClick = { AppSettings.setAutoPlayOnBluetoothConnection(!autoPlayOnBluetoothConnection) },
                )
            }
            val spatialAudioTitle = stringResource(R.string.spatial_audio)
            row(spatialAudioTitle, "surround", "3d") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.SurroundSound,
                        title = spatialAudioTitle,
                        // Widening a JOC stream would fight the object-based mix
                        // Dolby has already spatialized, so the service holds this
                        // off for the duration of an Atmos track — see
                        // `PlaybackService.applySpatialAudioEnabled`. Said on the
                        // row because the switch stays where the listener left it,
                        // and a switch reading "on" over an effect that is not
                        // running is the same silent lie the equaliser screen used
                        // to tell.
                        subtitle = if (playingDolbyAtmos) {
                            stringResource(R.string.spatial_audio_atmos_subtitle)
                        } else {
                            stringResource(R.string.spatial_audio_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = spatialAudio,
                                onCheckedChange = AppSettings::setSpatialAudio,
                            )
                        },
                        onClick = { AppSettings.setSpatialAudio(!spatialAudio) },
                    )
                }
            }
            // Fork v11.5: lyrics behaviour belongs to Playback.
            if (syncedLyrics) {
            val globeButtonTitle = stringResource(R.string.globe_button_function)
            row(globeButtonTitle, "globe", "lyrics", "romanization", "source") {
                SettingsRow(
                    icon = SfIcons.Language,
                    title = globeButtonTitle,
                    subtitle = stringResource(R.string.globe_button_function_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.globe_opens_sources),
                        stringResource(R.string.globe_romanizes),
                    ),
                    selectedIndex = if (globeOpensLyricsSources) 0 else 1,
                    onSelect = { AppSettings.setGlobeOpensLyricsSources(it == 0) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val lyricsSourcesTitle = stringResource(R.string.lyrics_sources)
            row(lyricsSourcesTitle, "lyrics", "lrclib") {
                SettingsRow(
                    icon = null,
                    title = lyricsSourcesTitle,
                    subtitle = lyricsSources
                        .sortedBy { it.ordinal }
                        .joinToString(", ") { it.label }
                        .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                    trailing = { Chevron() },
                    onClick = onLyricsSources,
                )
            }
            val translationLanguageTitle = stringResource(R.string.translation_language)
            row(translationLanguageTitle, "lyrics", "translate") {
                SettingsRow(
                    icon = SfIcons.Translate,
                    title = translationLanguageTitle,
                    subtitle = if (translationLanguage.isBlank()) {
                        stringResource(R.string.translation_language_subtitle)
                    } else {
                        translationLanguageName(
                            translationLanguage,
                            AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                        )
                    },
                    trailing = { Chevron() },
                    onClick = onTranslationLanguage,
                )
            }
            }
            // The system panel is not listed here as well. A device with a
            // Dolby or Dirac panel has something BitChord cannot reproduce and
            // keeps its row — but one level in, at the foot of the equaliser
            // screen, rather than as a second equaliser entry alongside ours.
            val equalizerTitle = stringResource(R.string.equalizer)
            row(equalizerTitle, "eq", "bass", "treble") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = null,
                        title = equalizerTitle,
                        subtitle = stringResource(R.string.equalizer_subtitle),
                        onClick = onEqualizer,
                    )
                }
            }
        }

        if (shows(SettingsCategory.CONTENT_PREFERENCES)) SearchableSettingsGroup(search, header = stringResource(R.string.content_preferences)) {
            val customizeHomeTitle = stringResource(R.string.customize_home)
            row(customizeHomeTitle, "home", "feed", "sections", "reorder", "layout") {
                SettingsRow(
                    icon = SfIcons.Apps,
                    title = customizeHomeTitle,
                    subtitle = stringResource(R.string.customize_home_subtitle),
                    onClick = onCustomizeHome,
                )
            }
            // Fork v11.5: Spotify playlists live with content, not appearance.
            // Fork v11: Spotify playlists in Home and search, opt-in.
            val spotifyInFeedTitle = stringResource(R.string.spotify_in_feed)
            row(spotifyInFeedTitle, "spotify", "playlists", "home", "search") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = spotifyInFeedTitle,
                    subtitle = if (AppSettings.spotifySpdcToken.collectAsStateWithLifecycle().value.isBlank()) {
                        stringResource(R.string.spotify_in_feed_needs_login)
                    } else {
                        stringResource(R.string.spotify_in_feed_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = spotifyInFeed,
                            onCheckedChange = { on ->
                            AppSettings.setSpotifyInFeed(on)
                            if (on && AppSettings.spotifySpdcToken.value.isBlank()) {
                                onSpotifyCanvasAuth()
                            }
                        },
                        )
                    },
                    onClick = {
                        AppSettings.setSpotifyInFeed(!spotifyInFeed)
                        if (!spotifyInFeed && AppSettings.spotifySpdcToken.value.isBlank()) {
                            onSpotifyCanvasAuth()
                        }
                    },
                )
            }
            val speedDialTitle = stringResource(R.string.speed_dial)
            row(speedDialTitle, "speed dial", "listen again", "most played", "grid", "home", "feed") {
                SettingsRow(
                    icon = null,
                    title = speedDialTitle,
                    subtitle = stringResource(R.string.speed_dial_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = homeSpeedDial,
                            onCheckedChange = AppSettings::setHomeSpeedDial,
                        )
                    },
                    onClick = { AppSettings.setHomeSpeedDial(!homeSpeedDial) },
                )
            }
            val replaceVideosTitle = stringResource(R.string.prefer_music_only)
            row(replaceVideosTitle, "video", "audio", "music video", "convert", "song", "replace", "track") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = replaceVideosTitle,
                    subtitle = stringResource(R.string.prefer_music_only_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = preferMusicOnly,
                            onCheckedChange = AppSettings::setPreferMusicOnly,
                        )
                    },
                    onClick = { AppSettings.setPreferMusicOnly(!preferMusicOnly) },
                )
            }
            val hideRecentsTitle = stringResource(R.string.hide_recents)
            row(hideRecentsTitle, "recents", "recent", "history", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideRecentsTitle,
                    subtitle = stringResource(R.string.hide_recents_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideRecents,
                            onCheckedChange = AppSettings::setHideRecents,
                        )
                    },
                    onClick = { AppSettings.setHideRecents(!hideRecents) },
                )
            }
            val hideHomeVideosTitle = stringResource(R.string.hide_home_videos)
            row(hideHomeVideosTitle, "video", "music video", "feed", "home") {
                SettingsRow(
                    icon = null,
                    title = hideHomeVideosTitle,
                    subtitle = stringResource(R.string.hide_home_videos_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeVideos,
                            onCheckedChange = AppSettings::setHideHomeVideos,
                        )
                    },
                    onClick = { AppSettings.setHideHomeVideos(!hideHomeVideos) },
                )
            }
            val hideTopPicksTitle = stringResource(R.string.hide_top_picks)
            row(hideTopPicksTitle, "top picks", "recommendations", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = hideTopPicksTitle,
                    subtitle = stringResource(R.string.hide_top_picks_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideTopPicks,
                            onCheckedChange = AppSettings::setHideTopPicks,
                        )
                    },
                    onClick = { AppSettings.setHideTopPicks(!hideTopPicks) },
                )
            }
            val hideHomeMoodsTitle = stringResource(R.string.hide_home_moods)
            row(hideHomeMoodsTitle, "mood", "moods", "find your mood", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.Star,
                    title = hideHomeMoodsTitle,
                    subtitle = stringResource(R.string.hide_home_moods_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeMoods,
                            onCheckedChange = AppSettings::setHideHomeMoods,
                        )
                    },
                    onClick = { AppSettings.setHideHomeMoods(!hideHomeMoods) },
                )
            }
            val hideHomePodcastsTitle = stringResource(R.string.hide_home_podcasts)
            row(hideHomePodcastsTitle, "podcast", "podcasts", "feed", "home") {
                SettingsRow(
                    icon = null,
                    title = hideHomePodcastsTitle,
                    subtitle = stringResource(R.string.hide_home_podcasts_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomePodcasts,
                            onCheckedChange = AppSettings::setHideHomePodcasts,
                        )
                    },
                    onClick = { AppSettings.setHideHomePodcasts(!hideHomePodcasts) },
                )
            }
            val hideHomeChipsTitle = stringResource(R.string.hide_home_chips)
            row(hideHomeChipsTitle, "chips", "categories", "tabs", "podcasts", "relax", "feed", "home") {
                SettingsRow(
                    icon = null,
                    title = hideHomeChipsTitle,
                    subtitle = stringResource(R.string.hide_home_chips_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeChips,
                            onCheckedChange = AppSettings::setHideHomeChips,
                        )
                    },
                    onClick = { AppSettings.setHideHomeChips(!hideHomeChips) },
                )
            }
            val squareVideoThumbnailsTitle = stringResource(R.string.square_video_thumbnails)
            row(squareVideoThumbnailsTitle, "video", "thumbnail", "cover", "artwork", "player") {
                SettingsRow(
                    icon = null,
                    title = squareVideoThumbnailsTitle,
                    subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = squareVideoThumbnails,
                            onCheckedChange = AppSettings::setSquareVideoThumbnails,
                        )
                    },
                    onClick = { AppSettings.setSquareVideoThumbnails(!squareVideoThumbnails) },
                )
            }
        }

        if (shows(SettingsCategory.APPEARANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.appearance)) {
            // Fork v12.3.1: the glass settings at the very top of
            // Appearance, tuning rows only while Liquid Glass is on.
            val liquidGlassTitle = stringResource(R.string.liquid_glass)
            row(liquidGlassTitle, "glass", "blur") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = liquidGlassTitle,
                    subtitle = stringResource(
                        if (liquidGlassSupported) {
                            R.string.liquid_glass_subtitle
                        } else {
                            R.string.liquid_glass_unavailable
                        },
                    ),
                    enabled = liquidGlassSupported,
                    trailing = {
                        IosSwitch(
                            checked = liquidGlass,
                            onCheckedChange = AppSettings::setLiquidGlass,
                            enabled = liquidGlassSupported,
                        )
                    },
                    onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
                )
            }
            // Fork v12.3.7: Estilo de interfaz second, right after
            // Menus transparentes; the glass tuning sits below it.
            // Fork v11: global style — Liquid Glass everywhere, or
            // Material You frosted. Changing it moves the lock screen
            // too; its dedicated setting can diverge afterwards.
            val uiStyleTitle = stringResource(R.string.ui_style)
            row(uiStyleTitle, "style", "material you", "liquid glass", "theme") {
                SettingsRow(
                    icon = SfIcons.Appearance,
                    title = uiStyleTitle,
                    subtitle = stringResource(R.string.ui_style_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.lock_screen_style_liquid),
                        stringResource(R.string.lock_screen_style_material),
                    ),
                    selectedIndex = uiStyle.ordinal,
                    onSelect = { AppSettings.setUiStyle(UiStyle.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            // One line each, like Direct Source Stream under Sources, and only
            // while Liquid Glass is on: they qualify the glass rather than standing
            // on their own. Progressive Blur has its own switch because it costs
            // frames of its own. Reduce dynamic blur turns it off.
            if (liquidGlass && liquidGlassSupported && uiStyle == UiStyle.LIQUID_GLASS) {
                val glassPerformanceTitle = stringResource(R.string.glass_performance)
                row(glassPerformanceTitle, "glass", "performance", "refraction", "frosted", "lag", divided = false) {
                    SettingsSubRow(
                        title = glassPerformanceTitle,
                        subtitle = stringResource(R.string.glass_performance_subtitle),
                        checked = glassPerformance,
                        onCheckedChange = AppSettings::setGlassPerformance,
                    )
                }
                // Fork v7: the user tunes the glass himself — transparency and
                // frost, applied live to bars, menus and frosted dialogs,
                // with a preview pill over a colour wash and a factory reset.
                val glassTransparencyTitle = stringResource(R.string.glass_transparency)
                row(glassTransparencyTitle, "glass", "transparency", "opacity", divided = false) {
                    SliderRow(
                        icon = null,
                        title = glassTransparencyTitle,
                        subtitle = stringResource(R.string.glass_transparency_subtitle),
                        // Fork v9: the slider is transparency, so right is
                        // more see-through and the % says so. The stored
                        // value stays opacity (alpha) — the fork's chosen look
                        // is unchanged, only the direction he drags in.
                        value = "${((1f - glassOpacity) * 100).roundToInt()}%",
                        sliderValue = 1f - glassOpacity,
                        onSliderValue = { AppSettings.setGlassOpacity(1f - it) },
                        valueRange = (1f - AppSettings.GLASS_OPACITY_MAX)..(1f - AppSettings.GLASS_OPACITY_MIN),
                        steps = 0,
                    )
                }
                val glassFrostTitle = stringResource(R.string.glass_frost)
                row(glassFrostTitle, "glass", "frost", "blur", divided = false) {
                    SliderRow(
                        icon = null,
                        title = glassFrostTitle,
                        subtitle = stringResource(R.string.glass_frost_subtitle),
                        value = "${glassBlurDp.roundToInt()} dp",
                        sliderValue = glassBlurDp,
                        onSliderValue = AppSettings::setGlassBlurDp,
                        valueRange = 0f..AppSettings.GLASS_BLUR_MAX_DP,
                        steps = 0,
                    )
                }
                // Fork v12.3.1: no big Liquid Glass preview here —
                // presented like Material You (sliders only).
                if (glassOpacity != AppSettings.GLASS_OPACITY_DEFAULT ||
                    glassBlurDp != AppSettings.GLASS_BLUR_DEFAULT_DP
                ) {
                    val glassResetTitle = stringResource(R.string.glass_reset)
                    row(glassResetTitle, "glass", "reset", "factory", divided = false) {
                        SettingsSubRow(
                            title = glassResetTitle,
                            subtitle = stringResource(R.string.glass_reset_subtitle),
                            checked = false,
                            onCheckedChange = { AppSettings.resetGlassTuning() },
                        )
                    }
                }
                val progressiveBlurTitle = stringResource(R.string.progressive_blur)
                row(progressiveBlurTitle, "blur", "status bar", "top", divided = false) {
                    SettingsSubRow(
                        title = progressiveBlurTitle,
                        subtitle = stringResource(R.string.progressive_blur_subtitle),
                        checked = progressiveBlur,
                        onCheckedChange = AppSettings::setProgressiveBlur,
                    )
                }
            }
            // Fork v12.5.3 : Material You tuned like the glass is,
            // but in Material 3 terms — opacity, tint (the song's
            // colour in the player, the system's in menus) and tonal
            // contrast. Equal presence, different effect.
            if (uiStyle == UiStyle.MATERIAL_YOU) {
                val materialOpacityTitle = stringResource(R.string.material_opacity)
                row(materialOpacityTitle, "material you", "opacity", "transparency", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialOpacityTitle,
                        subtitle = stringResource(R.string.material_opacity_subtitle),
                        value = "${(materialOpacity * 100).roundToInt()}%",
                        sliderValue = materialOpacity,
                        onSliderValue = AppSettings::setMaterialOpacity,
                        valueRange = AppSettings.MATERIAL_OPACITY_MIN..AppSettings.MATERIAL_OPACITY_MAX,
                        steps = 0,
                    )
                }
                val materialTintTitle = stringResource(R.string.material_tint)
                row(materialTintTitle, "material you", "tint", "colour", "color", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialTintTitle,
                        subtitle = stringResource(R.string.material_tint_subtitle),
                        value = "${(materialTint * 100).roundToInt()}%",
                        sliderValue = materialTint,
                        onSliderValue = AppSettings::setMaterialTint,
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                val materialToneTitle = stringResource(R.string.material_tone)
                row(materialToneTitle, "material you", "tone", "contrast", "tonal", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialToneTitle,
                        subtitle = stringResource(R.string.material_tone_subtitle),
                        value = "${(materialTone * 100).roundToInt()}%",
                        sliderValue = materialTone,
                        onSliderValue = AppSettings::setMaterialTone,
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                if (materialOpacity != AppSettings.MATERIAL_OPACITY_DEFAULT || materialTint != AppSettings.MATERIAL_TINT_DEFAULT || materialTone != AppSettings.MATERIAL_TONE_DEFAULT) {
                    val materialResetTitle = stringResource(R.string.glass_reset)
                    row(materialResetTitle, "material you", "reset", "factory", divided = false) {
                        SettingsSubRow(
                            title = materialResetTitle,
                            subtitle = stringResource(R.string.glass_reset_subtitle),
                            checked = false,
                            onCheckedChange = { AppSettings.resetMaterialTuning() },
                        )
                    }
                }
            }
            // Fork v12.5.2 : nav bar icons only, labels hidden.
            val navLabelsTitle = stringResource(R.string.hide_nav_labels_toggle)
            row(navLabelsTitle, "navigation", "labels", "tabs", "bar") {
                SettingsRow(
                    icon = null,
                    title = navLabelsTitle,
                    subtitle = stringResource(R.string.hide_nav_labels_toggle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideNavLabels,
                            onCheckedChange = AppSettings::setHideNavLabels,
                        )
                    },
                    onClick = { AppSettings.setHideNavLabels(!hideNavLabels) },
                )
            }
            val videoBadgeTitle = stringResource(R.string.hide_video_badge_toggle)
            row(videoBadgeTitle, "video", "badge", "hide") {
                SettingsRow(
                    icon = null,
                    title = videoBadgeTitle,
                    subtitle = stringResource(R.string.hide_video_badge_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideVideoBadge,
                            onCheckedChange = AppSettings::setHideVideoBadge,
                        )
                    },
                    onClick = { AppSettings.setHideVideoBadge(!hideVideoBadge) },
                )
            }
            val explicitBadgeTitle = stringResource(R.string.hide_explicit_badge_toggle)
            row(explicitBadgeTitle, "explicit", "badge", "hide") {
                SettingsRow(
                    icon = null,
                    title = explicitBadgeTitle,
                    subtitle = stringResource(R.string.hide_explicit_badge_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideExplicitBadge,
                            onCheckedChange = AppSettings::setHideExplicitBadge,
                        )
                    },
                    onClick = { AppSettings.setHideExplicitBadge(!hideExplicitBadge) },
                )
            }
            // Fork: how popular album tracks are marked — dot by
            // default, star, or nothing. The selector wears the
            // interface style in force: Liquid Glass pill, or
            // Material You segmented buttons.
            val popularMarkerTitle = stringResource(R.string.popular_marker)
            row(popularMarkerTitle, "popular", "dot", "star", "album", "marker") {
                SettingsRow(
                    icon = SfIcons.Star,
                    title = popularMarkerTitle,
                    subtitle = stringResource(R.string.popular_marker_subtitle),
                )
                val popularMarkerOptions = listOf(
                    stringResource(R.string.popular_marker_dot),
                    stringResource(R.string.popular_marker_star),
                    stringResource(R.string.popular_marker_none),
                )
                if (uiStyle == UiStyle.MATERIAL_YOU) {
                    Row(
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        popularMarkerOptions.forEachIndexed { index, label ->
                            val selected = popularMarkerMode.ordinal == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(50),
                                    )
                                    .clickable {
                                        AppSettings.setPopularMarkerMode(PopularMarkerMode.entries[index])
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val labelColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    when (index) {
                                        0 -> Box(
                                            Modifier.size(7.dp).clip(CircleShape)
                                                .background(labelColor),
                                        )
                                        1 -> Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = labelColor,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    if (index < 2) Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = labelColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    SegmentedControl(
                        options = listOf(
                            "●  " + popularMarkerOptions[0],
                            "★  " + popularMarkerOptions[1],
                            popularMarkerOptions[2],
                        ),
                        selectedIndex = popularMarkerMode.ordinal,
                        onSelect = { AppSettings.setPopularMarkerMode(PopularMarkerMode.entries[it]) },
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
            }
            // Fork: the album footer's extra information (date, tracks,
            // label), its switch beside the badge and star switches.
            val albumExtraInfoTitle = stringResource(R.string.show_album_extra_info_toggle)
            row(albumExtraInfoTitle, "album", "extra", "information", "date", "label", "footer") {
                SettingsRow(
                    icon = null,
                    title = albumExtraInfoTitle,
                    subtitle = stringResource(R.string.show_album_extra_info_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showAlbumExtraInfo,
                            onCheckedChange = AppSettings::setShowAlbumExtraInfo,
                        )
                    },
                    onClick = { AppSettings.setShowAlbumExtraInfo(!showAlbumExtraInfo) },
                )
            }
            val miniTintTitle = stringResource(R.string.mini_player_song_tint_toggle)
            row(miniTintTitle, "mini", "player", "colour", "color", "tint") {
                SettingsRow(
                    icon = null,
                    title = miniTintTitle,
                    subtitle = stringResource(R.string.mini_player_song_tint_toggle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = miniSongTint,
                            onCheckedChange = AppSettings::setMiniPlayerSongTint,
                        )
                    },
                    onClick = { AppSettings.setMiniPlayerSongTint(!miniSongTint) },
                )
            }
            val themeTitle = stringResource(R.string.theme)
            row(themeTitle, "dark mode", "light mode") {
                SettingsRow(
                        icon = Icons.Rounded.Brightness4,
                        title = themeTitle,
                        subtitle = stringResource(R.string.theme_subtitle),
                    )
                SegmentedControl(
                    options = ThemeMode.entries.map { it.localizedLabel() },
                    selectedIndex = ThemeMode.entries.indexOf(theme),
                    onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val materialYouTitle = stringResource(R.string.material_you_colors)
            row(materialYouTitle, "material you", "dynamic color", "system colors", "palette") {
                SettingsRow(
                    icon = null,
                    title = materialYouTitle,
                    subtitle = stringResource(R.string.material_you_colors_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.material_you_off),
                        stringResource(R.string.material_you_text_icons),
                        stringResource(R.string.material_you_full),
                    ),
                    selectedIndex = materialYouColors.ordinal,
                    onSelect = { AppSettings.setMaterialYouColors(MaterialYouColors.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val fontTitle = stringResource(R.string.font)
            row(fontTitle, "typeface", "sf pro", "legacy") {
                SettingsRow(
                    icon = SfIcons.Font,
                    title = fontTitle,
                    subtitle = appFont.description(),
                    value = appFont.localizedLabel(),
                    onClick = { onOpenChoice(SettingsChoiceKind.FONT) },
                )
            }
            // Left out where the player won't honour it: a window too wide for
            // the player to fill and too narrow to stand a page beside it keeps
            // the sleeve either way. A docked pane is a phone's width, so it does
            // honour it — see [fullBleedArtworkAvailable].
            if (fullBleedArtworkAvailable(windowWidth)) {
                val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
                row(fullScreenCoverArtTitle, "artwork", "player") {
                    SettingsRow(
                        icon = SfIcons.Fullscreen,
                        title = fullScreenCoverArtTitle,
                        subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = fullBleedArtwork,
                                onCheckedChange = AppSettings::setFullBleedArtwork,
                            )
                        },
                        onClick = { AppSettings.setFullBleedArtwork(!fullBleedArtwork) },
                    )
                }
                // Qualifies the full-screen cover rather than standing on its
                // own, so one line under it and only while it is on: a card
                // sleeve has no banner to reshape.
                if (fullBleedArtwork) {
                    val portraitCoverArtTitle = stringResource(R.string.portrait_cover_art)
                    row(portraitCoverArtTitle, "4:3", "3:4", "portrait", "artwork", "cover", divided = false) {
                        SettingsSubRow(
                            title = portraitCoverArtTitle,
                            subtitle = stringResource(R.string.portrait_cover_art_subtitle),
                            checked = portraitCoverArt,
                            onCheckedChange = AppSettings::setPortraitCoverArt,
                        )
                    }
                }
            }
            // Listed at every width: the page itself keeps the framed sleeve
            // wherever a square the window's width wouldn't fit — see
            // [ReleaseHeader].
            val fullScreenDetailCoverTitle = stringResource(R.string.full_screen_detail_cover)
            row(fullScreenDetailCoverTitle, "artwork", "album", "playlist", "cover") {
                SettingsRow(
                    icon = null,
                    title = fullScreenDetailCoverTitle,
                    subtitle = stringResource(R.string.full_screen_detail_cover_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = fullBleedDetailArtwork,
                            onCheckedChange = AppSettings::setFullBleedDetailArtwork,
                        )
                    },
                    onClick = { AppSettings.setFullBleedDetailArtwork(!fullBleedDetailArtwork) },
                )
            }
            val showTotalDurationTitle = stringResource(R.string.show_total_duration)
            row(showTotalDurationTitle, "seek bar", "remaining time", "duration", "song length") {
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = showTotalDurationTitle,
                    subtitle = stringResource(R.string.show_total_duration_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showTotalDuration,
                            onCheckedChange = AppSettings::setShowTotalDuration,
                        )
                    },
                    onClick = { AppSettings.setShowTotalDuration(!showTotalDuration) },
                )
            }
            val playerThemeTitle = stringResource(R.string.player_theme)
            row(playerThemeTitle, "background", "player", "mesh", "gradient", "legacy", "simple", "blur") {
                SettingsRow(
                    icon = SfIcons.Gradient,
                    title = playerThemeTitle,
                    subtitle = playerTheme.description(),
                )
                SegmentedControl(
                    options = PlayerTheme.entries.map { it.localizedLabel() },
                    selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
                    onSelect = { AppSettings.setPlayerTheme(PlayerTheme.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val animatedCoverArtTitle = stringResource(R.string.animated_cover_art)
            // Carries the keywords of the rows that only appear once it is on,
            // so searching "spotify" with animated covers switched off turns up
            // the switch that brings the Spotify row back rather than nothing.
            row(animatedCoverArtTitle, "canvas", "video", "spotify") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = animatedCoverArtTitle,
                    subtitle = stringResource(R.string.animated_cover_art_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = animatedCanvas,
                            onCheckedChange = AppSettings::setAnimatedCanvas,
                        )
                    },
                    onClick = { AppSettings.setAnimatedCanvas(!animatedCanvas) },
                )
            }
            val disableArtistVideoTitle = stringResource(R.string.disable_artist_video)
            row(disableArtistVideoTitle, "artist", "video", "motion") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = disableArtistVideoTitle,
                    subtitle = stringResource(R.string.disable_artist_video_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = disableArtistVideo,
                            onCheckedChange = AppSettings::setDisableArtistVideo,
                        )
                    },
                    onClick = { AppSettings.setDisableArtistVideo(!disableArtistVideo) },
                )
            }
            // Reads as part of the Animated cover art option above it, not
            // as a separate setting. Nothing to narrow while the clip itself
            // is off. Defaults to off: a clip loops for as long as its track
            // plays, so on cellular this is not a one-time video cost but
            // that cost repeated on every loop — see AppSettings.canvasOverCellular.
            if (animatedCanvas) {
                val coverCellularTitle = stringResource(R.string.animated_cover_cellular)
                row(coverCellularTitle, "canvas", "cellular", divided = false) {
                    SettingsSubRow(
                        title = coverCellularTitle,
                        subtitle = stringResource(R.string.animated_cover_cellular_subtitle),
                        checked = canvasOverCellular,
                        onCheckedChange = AppSettings::setCanvasOverCellular,
                    )
                }
            }
            if (animatedCanvas) {
                val spotifyCanvasTitle = stringResource(R.string.integrate_spotify_canvas)
                row(spotifyCanvasTitle, "spotify", "canvas", divided = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSpotifyCanvasAuth)
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = spotifyCanvasTitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Chevron()
                    }
                }
            }
            val artistSignaturesTitle = stringResource(R.string.artist_signatures)
            row(artistSignaturesTitle, "signature", "artist", "logo") {
                SettingsRow(
                    icon = SfIcons.Draw,
                    title = artistSignaturesTitle,
                    subtitle = stringResource(R.string.artist_signatures_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = signatureApiEnabled,
                            onCheckedChange = AppSettings::setSignatureApiEnabled,
                        )
                    },
                    onClick = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
                )
            }
            if (signatureApiEnabled) {
                val signatureUrlTitle = stringResource(R.string.artist_signatures_url)
                row(signatureUrlTitle, "signature", "api", "url", divided = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onEditSignatureApi)
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = signatureApiUrl.ifBlank {
                                stringResource(R.string.artist_signatures_unconfigured)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Chevron()
                    }
                }
            }
            // Fork v11.5: performance-flavoured appearance switches sit last.
            val reduceAnimationTitle = stringResource(R.string.reduce_animation)
            row(reduceAnimationTitle, "motion") {
                SettingsRow(
                    icon = SfIcons.MotionPhotosOff,
                    title = reduceAnimationTitle,
                    subtitle = stringResource(R.string.reduce_animation_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceAnimation,
                            onCheckedChange = AppSettings::setReduceAnimation,
                        )
                    },
                    onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
                )
            }
            val reduceDynamicBlurTitle = stringResource(R.string.reduce_dynamic_blur)
            row(reduceDynamicBlurTitle, "blur", "performance") {
                SettingsRow(
                    icon = SfIcons.BlurOff,
                    title = reduceDynamicBlurTitle,
                    subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceDynamicBlur,
                            onCheckedChange = AppSettings::setReduceDynamicBlur,
                        )
                    },
                    onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
                )
            }
            val disableBlendEffectsTitle = stringResource(R.string.disable_blend_effects)
            row(disableBlendEffectsTitle, "blend", "blending", "colour", "color", "tint", "player", "menu") {
                SettingsRow(
                    icon = null,
                    title = disableBlendEffectsTitle,
                    subtitle = stringResource(R.string.disable_blend_effects_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = disableBlendEffects,
                            onCheckedChange = AppSettings::setDisableBlendEffects,
                        )
                    },
                    onClick = { AppSettings.setDisableBlendEffects(!disableBlendEffects) },
                )
            }
            // Fork v11: app icon selector, back after v10 removed it.
            // Manifest defaults are the BitChord + logo; switching only
            // happens here, on tap (see AppIcon.kt for why that is safe).
            // This row replaced the old "Synced lyrics" switch, which is still
            // the setting that turns the lookup itself off. Someone who switched
            // that off before the change would be left without lyrics and no
            // row to bring them back, so the line counts as hidden while
            // either is set, and showing it turns lyrics back on too.
            val lyricsHidden = hideLyricsPreview || !syncedLyrics
            val setLyricsHidden: (Boolean) -> Unit = { hide ->
                AppSettings.setHideLyricsPreview(hide)
                if (!hide && !syncedLyrics) AppSettings.setSyncedLyrics(true)
            }
            val hideLyricsTitle = stringResource(R.string.hide_lyrics_preview)
            row(hideLyricsTitle, "lyrics", "hide", "preview", "synced", "translation", "lrclib") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideLyricsTitle,
                    subtitle = stringResource(R.string.hide_lyrics_preview_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lyricsHidden,
                            onCheckedChange = setLyricsHidden,
                        )
                    },
                    onClick = { setLyricsHidden(!lyricsHidden) },
                )
            }
            // Nothing to choose between while the feature is off, and the
            // sources are third-party services being reached on the user's
            // connection — which is the part worth being able to narrow.
            if (syncedLyrics) {
                val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
                row(lyricsBlurTitle, "lyrics", "blur") {
                    SettingsRow(
                        icon = SfIcons.BlurOn,
                        title = lyricsBlurTitle,
                        subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricsBlur,
                                onCheckedChange = AppSettings::setLyricsBlur,
                            )
                        },
                        onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                    )
                }
            }
        }

        if (shows(SettingsCategory.LOCK_SCREEN)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.lock_screen),
            footer = stringResource(R.string.lock_screen_footer),
        ) {
            val lockScreenPlayerTitle = stringResource(R.string.lock_screen_player)
            row(lockScreenPlayerTitle, "lock screen", "lockscreen", "keyguard", "player") {
                val context = LocalContext.current
                // Read again on every return to the app: the switch it needs is
                // turned on in the system's settings, not here.
                var lockAccess by remember { mutableStateOf(LockScreenAccess.granted(context)) }
                // Turning it on without the access sends the user to the system's page for
                // it, and the switch only goes on once they come back with it granted: back
                // without it (or by accident) leaves it off. Saveable, since that page can
                // outlive this activity's configuration.
                var enableOnReturn by rememberSaveable { mutableStateOf(false) }
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    lockAccess = LockScreenAccess.granted(context)
                    if (enableOnReturn) {
                        enableOnReturn = false
                        if (lockAccess) AppSettings.setLockScreenPlayer(true)
                    }
                }
                val setLockScreenPlayer: (Boolean) -> Unit = { on ->
                    when {
                        !on -> AppSettings.setLockScreenPlayer(false)
                        lockAccess -> AppSettings.setLockScreenPlayer(true)
                        else -> {
                            // One switch at a time (MIUI has two after the overlay): each
                            // tap opens the next one still off.
                            enableOnReturn = true
                            LockScreenAccess.openNextMissing(context)
                        }
                    }
                }
                SettingsRow(
                    icon = SfIcons.Lock,
                    title = lockScreenPlayerTitle,
                    subtitle = stringResource(R.string.lock_screen_player_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenPlayer,
                            onCheckedChange = setLockScreenPlayer,
                        )
                    },
                    onClick = { setLockScreenPlayer(!lockScreenPlayer) },
                )
                if (lockScreenPlayer && !lockAccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { LockScreenAccess.openNextMissing(context) }
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.lock_screen_player_permission),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.lock_screen_player_permission_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Chevron()
                    }
                }
            }
            val lockScreenWhenPausedTitle = stringResource(R.string.lock_screen_when_paused)
            row(lockScreenWhenPausedTitle, "paused", "lock screen") {
                SettingsRow(
                    icon = SfIcons.PlayCircle,
                    title = lockScreenWhenPausedTitle,
                    subtitle = stringResource(R.string.lock_screen_when_paused_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenWhenPaused,
                            onCheckedChange = AppSettings::setLockScreenWhenPaused,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenWhenPaused(!lockScreenWhenPaused) },
                )
            }
            val lockScreenClockTitle = stringResource(R.string.lock_screen_clock)
            row(lockScreenClockTitle, "clock", "time", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = lockScreenClockTitle,
                    subtitle = stringResource(R.string.lock_screen_clock_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.lock_screen_clock_large),
                        stringResource(R.string.lock_screen_clock_compact),
                        stringResource(R.string.lock_screen_clock_hidden),
                    ),
                    selectedIndex = lockScreenClockMode.ordinal,
                    onSelect = { AppSettings.setLockScreenClockMode(LockScreenClockMode.entries[it]) },
                    enabled = lockScreenPlayer,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val lockScreenAnimatedArtworkTitle = stringResource(R.string.lock_screen_animated_artwork)
            row(lockScreenAnimatedArtworkTitle, "canvas", "animated", "video", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = lockScreenAnimatedArtworkTitle,
                    subtitle = stringResource(R.string.lock_screen_animated_artwork_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenAnimatedArtwork,
                            onCheckedChange = AppSettings::setLockScreenAnimatedArtwork,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenAnimatedArtwork(!lockScreenAnimatedArtwork) },
                )
            }
            val lockScreenTallArtworkTitle = stringResource(R.string.lock_screen_tall_artwork)
            row(lockScreenTallArtworkTitle, "artwork", "portrait", "cover", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = lockScreenTallArtworkTitle,
                    subtitle = stringResource(R.string.lock_screen_tall_artwork_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenTallArtwork,
                            onCheckedChange = AppSettings::setLockScreenTallArtwork,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenTallArtwork(!lockScreenTallArtwork) },
                )
            }
            val lockScreenQuickActionsTitle = stringResource(R.string.lock_screen_quick_actions)
            row(lockScreenQuickActionsTitle, "flashlight", "torch", "camera", "lock screen") {
                SettingsRow(
                    icon = SfIcons.SmartButton,
                    title = lockScreenQuickActionsTitle,
                    subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenQuickActions,
                            onCheckedChange = AppSettings::setLockScreenQuickActions,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenQuickActions(!lockScreenQuickActions) },
                )
            }
            val lockScreenKeepAwakeTitle = stringResource(R.string.lock_screen_keep_awake)
            row(lockScreenKeepAwakeTitle, "awake", "screen on", "timeout", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = lockScreenKeepAwakeTitle,
                    subtitle = stringResource(R.string.lock_screen_keep_awake_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenKeepAwake,
                            onCheckedChange = AppSettings::setLockScreenKeepAwake,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenKeepAwake(!lockScreenKeepAwake) },
                )
            }
            val lockKeepAwakeLyricsTitle = stringResource(R.string.lock_screen_keep_awake_lyrics)
            row(lockKeepAwakeLyricsTitle, "lyrics", "awake", "screen on", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Notes,
                    title = lockKeepAwakeLyricsTitle,
                    subtitle = stringResource(R.string.lock_screen_keep_awake_lyrics_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenKeepAwakeLyrics,
                            onCheckedChange = AppSettings::setLockScreenKeepAwakeLyrics,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = {
                        if (lockScreenPlayer) {
                            AppSettings.setLockScreenKeepAwakeLyrics(!lockScreenKeepAwakeLyrics)
                        }
                    },
                )
            }
            val lockStyleTitle = stringResource(R.string.lock_screen_style)
            row(lockStyleTitle, "material you", "liquid glass", "style", "lock screen") {
                SettingsRow(
                    icon = SfIcons.Appearance,
                    title = lockStyleTitle,
                    subtitle = stringResource(R.string.lock_screen_style_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.lock_screen_style_liquid),
                        stringResource(R.string.lock_screen_style_material),
                    ),
                    selectedIndex = lockScreenStyle.ordinal,
                    onSelect = { AppSettings.setLockScreenStyle(LockScreenStyle.entries[it]) },
                    enabled = lockScreenPlayer,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
// Fork v12.5.3 : Material You tuned like the glass is,
            // but in Material 3 terms — opacity, tint (the song's
            // colour in the player, the system's in menus) and tonal
            // contrast. Equal presence, different effect.
            if (lockScreenStyle == LockScreenStyle.MATERIAL_YOU) {
                val materialOpacityTitle = stringResource(R.string.material_opacity)
                row(materialOpacityTitle, "material you", "opacity", "transparency", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialOpacityTitle,
                        subtitle = stringResource(R.string.material_opacity_subtitle),
                        value = "${(lockMaterialOpacity * 100).roundToInt()}%",
                        sliderValue = lockMaterialOpacity,
                        onSliderValue = AppSettings::setLockMaterialOpacity,
                        valueRange = AppSettings.MATERIAL_OPACITY_MIN..AppSettings.MATERIAL_OPACITY_MAX,
                        steps = 0,
                    )
                }
                val materialTintTitle = stringResource(R.string.material_tint)
                row(materialTintTitle, "material you", "tint", "colour", "color", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialTintTitle,
                        subtitle = stringResource(R.string.material_tint_subtitle),
                        value = "${(lockMaterialTint * 100).roundToInt()}%",
                        sliderValue = lockMaterialTint,
                        onSliderValue = AppSettings::setLockMaterialTint,
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                val materialToneTitle = stringResource(R.string.material_tone)
                row(materialToneTitle, "material you", "tone", "contrast", "tonal", divided = false) {
                    SliderRow(
                        icon = null,
                        title = materialToneTitle,
                        subtitle = stringResource(R.string.material_tone_subtitle),
                        value = "${(lockMaterialTone * 100).roundToInt()}%",
                        sliderValue = lockMaterialTone,
                        onSliderValue = AppSettings::setLockMaterialTone,
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                if (lockMaterialOpacity != AppSettings.LOCK_MATERIAL_OPACITY_DEFAULT || lockMaterialTint != AppSettings.LOCK_MATERIAL_TINT_DEFAULT || lockMaterialTone != AppSettings.MATERIAL_TONE_DEFAULT) {
                    val materialResetTitle = stringResource(R.string.glass_reset)
                    row(materialResetTitle, "material you", "reset", "factory", divided = false) {
                        SettingsSubRow(
                            title = materialResetTitle,
                            subtitle = stringResource(R.string.glass_reset_subtitle),
                            checked = false,
                            onCheckedChange = { AppSettings.resetLockMaterialTuning() },
                        )
                    }
                }
            }
            // Fork v11.2: Liquid Glass lock screen gets its own glass
            // sliders, like the nav bar's — own values, separate from
            // the app glass, applied live to card, buttons and the
            // karaoke panel. Material You has no glass to tune.
            if (lockScreenStyle == LockScreenStyle.LIQUID_GLASS) {
                val lockGlassTransparencyTitle = stringResource(R.string.glass_transparency)
                row(lockGlassTransparencyTitle, "glass", "transparency", "lock screen", divided = false) {
                    SliderRow(
                        icon = SfIcons.AutoAwesome,
                        title = lockGlassTransparencyTitle,
                        subtitle = stringResource(R.string.glass_transparency_subtitle),
                        value = "${((1f - lockGlassOpacity) * 100).roundToInt()}%",
                        sliderValue = 1f - lockGlassOpacity,
                        onSliderValue = { AppSettings.setLockGlassOpacity(1f - it) },
                        valueRange = (1f - AppSettings.GLASS_OPACITY_MAX)..(1f - AppSettings.GLASS_OPACITY_MIN),
                        steps = 0,
                    )
                }
                // Fork 1.0.0 (87): Dani — «añade el slider de tinte de
                // la caratula del album en la pantalla bloqueo liquid
                // glass, exactamente como en los widgets» and «elimina
                // esta linea y dejalo como en widgets, el icono de las
                // estrellitas en transparencia, no en cristal del
                // bloqueo» — no header row, sparkles on Transparencia,
                // «Tinte» second, exactly the widgets' arrangement.
                val lockPillTintTitle = stringResource(R.string.material_tint)
                row(lockPillTintTitle, "lock screen", "glass", "tint", "song", "colour", "color", divided = false) {
                    SliderRow(
                        icon = null,
                        title = lockPillTintTitle,
                        subtitle = stringResource(R.string.widget_pill_song_tint_subtitle),
                        value = "${(lockPillSongTint * 100).roundToInt()}%",
                        sliderValue = lockPillSongTint,
                        onSliderValue = AppSettings::setLockPillSongTint,
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                val lockGlassFrostTitle = stringResource(R.string.glass_frost)
                row(lockGlassFrostTitle, "glass", "frost", "blur", "lock screen", divided = false) {
                    SliderRow(
                        icon = null,
                        title = lockGlassFrostTitle,
                        subtitle = stringResource(R.string.glass_frost_subtitle),
                        value = "${lockGlassBlurDp.roundToInt()} dp",
                        sliderValue = lockGlassBlurDp,
                        onSliderValue = AppSettings::setLockGlassBlurDp,
                        valueRange = 0f..AppSettings.LOCK_GLASS_BLUR_MAX_DP,
                        steps = 0,
                    )
                }
                val lockEdgeBlurTitle = stringResource(R.string.lock_edge_blur)
                row(lockEdgeBlurTitle, "bokeh", "edge blur", "lock screen", divided = false) {
                    SettingsRow(
                        icon = null,
                        title = lockEdgeBlurTitle,
                        subtitle = stringResource(R.string.lock_edge_blur_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lockEdgeBlur,
                                onCheckedChange = AppSettings::setLockEdgeBlur,
                                enabled = lockScreenPlayer,
                            )
                        },
                        onClick = {
                            if (lockScreenPlayer) {
                                AppSettings.setLockEdgeBlur(!lockEdgeBlur)
                            }
                        },
                    )
                }
                row(stringResource(R.string.glass_preview), "glass", "preview", "lock screen", divided = false) {
                    GlassPreview(
                        opacity = lockGlassOpacity,
                        blurDp = lockGlassBlurDp,
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                    )
                }
                if (lockGlassOpacity != AppSettings.GLASS_OPACITY_DEFAULT ||
                    lockGlassBlurDp != AppSettings.LOCK_GLASS_BLUR_DEFAULT_DP ||
                    lockPillSongTint != 0f
                ) {
                    val lockGlassResetTitle = stringResource(R.string.glass_reset)
                    row(lockGlassResetTitle, "glass", "reset", "lock screen", divided = false) {
                        SettingsSubRow(
                            title = lockGlassResetTitle,
                            subtitle = stringResource(R.string.glass_reset_subtitle),
                            checked = false,
                            onCheckedChange = { AppSettings.resetLockGlassTuning() },
                        )
                    }
                }
            }
            val lockHideKaraokeTitle = stringResource(R.string.lock_hide_karaoke)
            row(lockHideKaraokeTitle, "karaoke", "hide", "lock screen") {
                SettingsRow(
                    icon = SfIcons.MusicMicrophone,
                    title = lockHideKaraokeTitle,
                    subtitle = stringResource(R.string.lock_hide_karaoke_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockHideKaraoke,
                            onCheckedChange = AppSettings::setLockHideKaraoke,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = {
                        if (lockScreenPlayer) {
                            AppSettings.setLockHideKaraoke(!lockHideKaraoke)
                        }
                    },
                )
            }
            // Fork v9: the four customisable slots. Tapping one opens the
            // catalogue; picking an action another slot holds swaps them.
            var pickingLockSlot by remember { mutableStateOf<Int?>(null) }
            val lockSlots = listOf(
                Triple(
                    stringResource(R.string.lock_shortcut_left),
                    lockShortcutLeft,
                    stringResource(R.string.lock_shortcut_left_subtitle),
                ),
                Triple(
                    stringResource(R.string.lock_shortcut_right),
                    lockShortcutRight,
                    stringResource(R.string.lock_shortcut_right_subtitle),
                ),
                Triple(
                    stringResource(R.string.lock_shortcut_bottom_left),
                    lockShortcutBottomLeft,
                    stringResource(R.string.lock_shortcut_bottom_left_subtitle),
                ),
                Triple(
                    stringResource(R.string.lock_shortcut_bottom_right),
                    lockShortcutBottomRight,
                    stringResource(R.string.lock_shortcut_bottom_right_subtitle),
                ),
            )
            lockSlots.forEachIndexed { slot, (title, current, subtitle) ->
                row(title, "shortcut", "button", "lock screen") {
                    SettingsRow(
                        icon = null,
                        title = title,
                        subtitle = subtitle,
                        value = lockShortcutLabel(current),
                        trailing = { Chevron() },
                        onClick = { if (lockScreenPlayer) pickingLockSlot = slot },
                    )
                }
            }
            pickingLockSlot?.let { slot ->
                val current = lockSlots[slot].second
                GlassMenuDialog(
                    title = lockSlots[slot].first,
                    onDismiss = { pickingLockSlot = null },
                ) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            LockShortcut.entries.filter { it != LockShortcut.NOW_PLAYING }.forEach { action ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (action == LockShortcut.CUSTOM_APP) {
                                                pickingAppForSlot = slot
                                            } else {
                                                AppSettings.setLockShortcut(slot, action)
                                            }
                                            pickingLockSlot = null
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Fork v11: each option wears the icon
                                    // it will show on the lock screen.
                                    Box(
                                        Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (action == LockShortcut.OPEN_APP) {
                                            // Fork: the BitChord + logo at one
                                            // tint, monochrome like every other
                                            // icon in this menu — not the red
                                            // colour logo, not an arrow.
                                            val logoContext = LocalContext.current
                                            val logo = com.music.bitchord.ui.lockscreen
                                                .rememberAppIconMaskBitmap(logoContext.packageName)
                                            if (logo != null) {
                                                Image(
                                                    bitmap = logo,
                                                    contentDescription = null,
                                                    colorFilter = androidx.compose.ui.graphics
                                                        .ColorFilter.tint(
                                                            MaterialTheme.colorScheme.onSurface,
                                                        ),
                                                    modifier = Modifier.size(26.dp),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = lockShortcutIcon(action, likeHeart, castIconGoogle),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        } else if (action == LockShortcut.CUSTOM_APP &&
                                            lockSlotApps.getOrElse(slot) { "" }.isNotBlank()
                                        ) {
                                            val chosenIcon =
                                                com.music.bitchord.ui.lockscreen
                                                    .rememberAppIconBitmap(
                                                        lockSlotApps[slot],
                                                    )
                                            if (chosenIcon != null) {
                                                Image(
                                                    bitmap = chosenIcon,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = lockShortcutIcon(action, likeHeart, castIconGoogle),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = lockShortcutIcon(action, likeHeart, castIconGoogle),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = lockShortcutLabel(action),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (action == current) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(R.string.lock_shortcut_swap_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                }
            }
        }
            pickingAppForSlot?.let { slot ->
                AppChooserDialog(
                    onDismiss = { pickingAppForSlot = null },
                    onPick = { packageName ->
                        AppSettings.setLockSlotApp(slot, packageName)
                        AppSettings.setLockShortcut(slot, LockShortcut.CUSTOM_APP)
                        pickingAppForSlot = null
                    },
                )
            }
        // Fork v12.3 : Widget category, like the lock screen's —
        // style, its own sliders per style, and its shortcuts.
        if (shows(SettingsCategory.WIDGET)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.widget_category),
            footer = stringResource(R.string.widget_category_footer),
        ) {
            val widgetContext = androidx.compose.ui.platform.LocalContext.current
            fun refreshWidgets() =
                com.music.bitchord.widget.MediaWidget.refresh(widgetContext)
            val widgetStyleTitle = stringResource(R.string.widget_style)
            row(widgetStyleTitle, "widget", "material you", "liquid glass", "style") {
                SettingsRow(
                    icon = SfIcons.Appearance,
                    title = widgetStyleTitle,
                    subtitle = stringResource(R.string.widget_style_subtitle),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.lock_screen_style_liquid),
                        stringResource(R.string.lock_screen_style_material),
                    ),
                    selectedIndex = widgetStyle.ordinal,
                    onSelect = {
                        AppSettings.setWidgetStyle(LockScreenStyle.entries[it])
                        refreshWidgets()
                    },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            if (widgetStyle == LockScreenStyle.LIQUID_GLASS) {
                val title = stringResource(R.string.glass_transparency)
                row(title, "widget", "glass", "transparency", divided = false) {
                    SliderRow(
                        icon = SfIcons.AutoAwesome,
                        title = title,
                        subtitle = stringResource(R.string.glass_transparency_subtitle),
                        value = "${((1f - widgetGlassOpacity) * 100).roundToInt()}%",
                        sliderValue = 1f - widgetGlassOpacity,
                        onSliderValue = {
                            AppSettings.setWidgetGlassOpacity(1f - it)
                            refreshWidgets()
                        },
                        valueRange = (1f - AppSettings.GLASS_OPACITY_MAX)..(1f - AppSettings.GLASS_OPACITY_MIN),
                        steps = 0,
                    )
                }
                // Fork v12.3.19: «ponlo exactamente como esta en
                // material you, mismo nombre y posicion, ten
                // coherencia con los ajustes» — «Tinte», second
                // slider, exactly like Material You's; the
                // description keeps saying what it tints here.
                val pillTintTitle = stringResource(R.string.material_tint)
                row(pillTintTitle, "widget", "glass", "tint", "song", "colour", "color", "small", "pill", divided = false) {
                    SliderRow(
                        icon = null,
                        title = pillTintTitle,
                        subtitle = stringResource(R.string.widget_pill_song_tint_subtitle),
                        value = "${(widgetPillSongTint * 100).roundToInt()}%",
                        sliderValue = widgetPillSongTint,
                        onSliderValue = {
                            AppSettings.setWidgetPillSongTint(it)
                            refreshWidgets()
                        },
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                val frostTitle = stringResource(R.string.glass_frost)
                row(frostTitle, "widget", "glass", "frost", "blur", divided = false) {
                    SliderRow(
                        icon = null,
                        title = frostTitle,
                        subtitle = stringResource(R.string.glass_frost_subtitle),
                        value = "${widgetGlassBlurDp.roundToInt()} dp",
                        sliderValue = widgetGlassBlurDp,
                        onSliderValue = {
                            AppSettings.setWidgetGlassBlurDp(it)
                            refreshWidgets()
                        },
                        valueRange = 0f..AppSettings.GLASS_BLUR_MAX_DP,
                        steps = 0,
                    )
                }
            } else {
                val opacityTitle = stringResource(R.string.material_opacity)
                row(opacityTitle, "widget", "material you", "opacity", divided = false) {
                    SliderRow(
                        icon = null,
                        title = opacityTitle,
                        subtitle = stringResource(R.string.material_opacity_subtitle),
                        value = "${(widgetMaterialOpacity * 100).roundToInt()}%",
                        sliderValue = widgetMaterialOpacity,
                        onSliderValue = {
                            AppSettings.setWidgetMaterialOpacity(it)
                            refreshWidgets()
                        },
                        valueRange = AppSettings.MATERIAL_OPACITY_MIN..AppSettings.MATERIAL_OPACITY_MAX,
                        steps = 0,
                    )
                }
                val tintTitle = stringResource(R.string.material_tint)
                row(tintTitle, "widget", "material you", "tint", divided = false) {
                    SliderRow(
                        icon = null,
                        title = tintTitle,
                        subtitle = stringResource(R.string.material_tint_subtitle),
                        value = "${(widgetMaterialTint * 100).roundToInt()}%",
                        sliderValue = widgetMaterialTint,
                        onSliderValue = {
                            AppSettings.setWidgetMaterialTint(it)
                            refreshWidgets()
                        },
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
                val toneTitle = stringResource(R.string.material_tone)
                row(toneTitle, "widget", "material you", "tone", "contrast", divided = false) {
                    SliderRow(
                        icon = null,
                        title = toneTitle,
                        subtitle = stringResource(R.string.material_tone_subtitle),
                        value = "${(widgetMaterialTone * 100).roundToInt()}%",
                        sliderValue = widgetMaterialTone,
                        onSliderValue = {
                            AppSettings.setWidgetMaterialTone(it)
                            refreshWidgets()
                        },
                        valueRange = 0f..1f,
                        steps = 0,
                    )
                }
            }
            // Fork v12.3.1: a live sample of the widget, reacting to
            // style and sliders as he drags them.
            row(stringResource(R.string.glass_preview), "widget", "preview", divided = false) {
                WidgetPreview(
                    materialYou = widgetStyle == LockScreenStyle.MATERIAL_YOU,
                    glassOpacity = widgetGlassOpacity,
                    glassBlurDp = widgetGlassBlurDp,
                    materialOpacity = widgetMaterialOpacity,
                    materialTint = widgetMaterialTint,
                    materialTone = widgetMaterialTone,
                    showQueue = widgetShowQueue,
                    showLike = widgetShowLike,
                    showShuffle = widgetShowShuffle,
                    canvasBg = widgetCanvasBg,
                    animatedBg = widgetAnimatedArtBg,
                    pillSongTint = widgetPillSongTint,
                    pillCoverBg = widgetPillCoverBg,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                )
            }
            // Fork v12.3.7 : «un boton para restablecer de
            // fabrica los sliders del widget» — same reset row as
            // Apariencia and the lock screen, shown once a slider
            // has moved off its factory value.
            if (widgetGlassOpacity != AppSettings.GLASS_OPACITY_DEFAULT ||
                widgetGlassBlurDp != AppSettings.GLASS_BLUR_DEFAULT_DP ||
                widgetMaterialOpacity != AppSettings.MATERIAL_OPACITY_DEFAULT ||
                widgetMaterialTint != AppSettings.MATERIAL_TINT_DEFAULT ||
                widgetMaterialTone != AppSettings.MATERIAL_TONE_DEFAULT ||
                widgetPillSongTint != 0f
            ) {
                val widgetResetTitle = stringResource(R.string.glass_reset)
                row(widgetResetTitle, "widget", "reset", "factory", "sliders", divided = false) {
                    SettingsSubRow(
                        title = widgetResetTitle,
                        subtitle = stringResource(R.string.glass_reset_subtitle),
                        checked = false,
                        onCheckedChange = {
                            AppSettings.resetWidgetTuning()
                            refreshWidgets()
                        },
                    )
                }
            }
            val canvasBgTitle = stringResource(R.string.widget_canvas_bg)
            row(canvasBgTitle, "widget", "canvas", "spotify", "background", divided = false) {
                SettingsRow(
                    icon = null,
                    title = canvasBgTitle,
                    subtitle = stringResource(R.string.widget_canvas_bg_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetCanvasBg,
                            onCheckedChange = {
                                AppSettings.setWidgetCanvasBg(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetCanvasBg(!widgetCanvasBg)
                        refreshWidgets()
                    },
                )
            }
            val animatedBgTitle = stringResource(R.string.widget_animated_art_bg)
            row(animatedBgTitle, "widget", "apple", "animated", "artwork", "background", divided = false) {
                SettingsRow(
                    icon = null,
                    title = animatedBgTitle,
                    subtitle = stringResource(R.string.widget_animated_art_bg_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetAnimatedArtBg,
                            onCheckedChange = {
                                AppSettings.setWidgetAnimatedArtBg(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetAnimatedArtBg(!widgetAnimatedArtBg)
                        refreshWidgets()
                    },
                )
            }
            val pillCoverTitle = stringResource(R.string.widget_pill_cover_bg)
            row(pillCoverTitle, "widget", "cover", "background", "small", "pill", "glass", "wallpaper", divided = false) {
                SettingsRow(
                    icon = null,
                    title = pillCoverTitle,
                    subtitle = stringResource(R.string.widget_pill_cover_bg_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetPillCoverBg,
                            onCheckedChange = {
                                AppSettings.setWidgetPillCoverBg(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetPillCoverBg(!widgetPillCoverBg)
                        refreshWidgets()
                    },
                )
            }
            val queueTitle = stringResource(R.string.widget_show_queue)
            row(queueTitle, "widget", "queue", "next", divided = false) {
                SettingsRow(
                    icon = SfIcons.LibraryMusic,
                    title = queueTitle,
                    subtitle = stringResource(R.string.widget_show_queue_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetShowQueue,
                            onCheckedChange = {
                                AppSettings.setWidgetShowQueue(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetShowQueue(!widgetShowQueue)
                        refreshWidgets()
                    },
                )
            }
            val likeTitle = stringResource(R.string.widget_show_like)
            row(likeTitle, "widget", "like", "star", "heart", divided = false) {
                SettingsRow(
                    icon = SfIcons.Star,
                    title = likeTitle,
                    subtitle = stringResource(R.string.widget_show_like_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetShowLike,
                            onCheckedChange = {
                                AppSettings.setWidgetShowLike(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetShowLike(!widgetShowLike)
                        refreshWidgets()
                    },
                )
            }
            val shuffleTitle = stringResource(R.string.widget_show_shuffle)
            row(shuffleTitle, "widget", "shuffle", divided = false) {
                SettingsRow(
                    icon = SfIcons.Shuffle,
                    title = shuffleTitle,
                    subtitle = stringResource(R.string.widget_show_shuffle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = widgetShowShuffle,
                            onCheckedChange = {
                                AppSettings.setWidgetShowShuffle(it)
                                refreshWidgets()
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setWidgetShowShuffle(!widgetShowShuffle)
                        refreshWidgets()
                    },
                )
            }
        }

        if (shows(SettingsCategory.PERFORMANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.performance)) {
            val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
            row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
                SettingsRow(
                    icon = SfIcons.Performance,
                    title = highPerformanceModeTitle,
                    subtitle = if (highPerformanceMode) {
                        stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                    } else {
                        stringResource(R.string.high_performance_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = highPerformanceMode,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    showPerformanceWarning = true
                                } else {
                                    AppSettings.setHighPerformanceMode(false)
                                }
                            },
                        )
                    },
                    onClick = {
                        if (highPerformanceMode) {
                            AppSettings.setHighPerformanceMode(false)
                        } else {
                            showPerformanceWarning = true
                        }
                    },
                )
            }
            if (highPerformanceMode) {
                val refreshRateTitle = stringResource(R.string.refresh_rate)
                row(refreshRateTitle, "hz", "frame rate") {
                    SettingsRow(
                        icon = SfIcons.FrameRate,
                        title = refreshRateTitle,
                        subtitle = stringResource(R.string.refresh_rate_subtitle),
                    )
                    SegmentedControl(
                        options = supportedRefreshRates.map { "$it Hz" },
                        selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                        onSelect = { index ->
                            AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                        },
                        modifier = Modifier.padding(
                            start = TEXT_INSET,
                            end = ROW_INSET,
                            bottom = 14.dp,
                        ),
                    )
                }
            }
        }

        if (shows(SettingsCategory.LOCAL_MUSIC)) SearchableSettingsGroup(search, header = stringResource(R.string.local_music)) {
            val localMusicFolderTitle = stringResource(R.string.local_music_folder)
            row(localMusicFolderTitle, "folder", "offline", "files") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = localMusicFolderTitle,
                    subtitle = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                        ?: stringResource(R.string.all_audio_folders),
                    onClick = { localMusicFolderPicker.launch(null) },
                )
            }
            if (localMusicFolderUri.isNotBlank()) {
                val useAllAudioFoldersTitle = stringResource(R.string.use_all_audio_folders)
                row(useAllAudioFoldersTitle, "folder") {
                    SettingsRow(
                        icon = SfIcons.LibraryMusic,
                        title = useAllAudioFoldersTitle,
                        subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                        onClick = { AppSettings.setLocalMusicFolderUri("") },
                    )
                }
            }
            val filterNonMusicAudioTitle = stringResource(R.string.filter_non_music_audio)
            row(filterNonMusicAudioTitle, "podcast", "recording") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = filterNonMusicAudioTitle,
                    subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = filterNonMusicAudio,
                            onCheckedChange = AppSettings::setFilterNonMusicAudio,
                        )
                    },
                    onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
                )
            }
        }

        val cacheUnlimited = cacheLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
        // The slider's last stop, one step past the largest fixed size, is
        // "Unlimited" — see [AppSettings.setAudioCacheLimitBytes].
        val cacheLimitMb = if (cacheUnlimited) CACHE_UNLIMITED_STOP_MB else (cacheLimitBytes / (1024 * 1024)).toInt()
        val unlimitedLabel = stringResource(R.string.song_cache_unlimited)
        val cacheLimitLabel = if (cacheUnlimited) unlimitedLabel else formatCacheSize(cacheLimitMb)
        if (shows(SettingsCategory.STORAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.storage)) {
            val showCacheFolderTitle = stringResource(R.string.show_cache_folder)
            row(showCacheFolderTitle, "cache", "cached songs", "library", "folder") {
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = showCacheFolderTitle,
                    subtitle = stringResource(R.string.show_cache_folder_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showCacheFolder,
                            onCheckedChange = AppSettings::setShowCacheFolder,
                        )
                    },
                    onClick = { AppSettings.setShowCacheFolder(!showCacheFolder) },
                )
            }
            val songCacheLimitTitle = stringResource(R.string.song_cache_limit)
            row(songCacheLimitTitle, "cache", "space", "unlimited") {
                SliderRow(
                    icon = SfIcons.Storage,
                    title = songCacheLimitTitle,
                    subtitle = when {
                        cacheUnlimited -> stringResource(R.string.song_cache_unlimited_subtitle)
                        cacheLimitMb > CACHE_WARNING_MB ->
                            stringResource(R.string.song_cache_large_subtitle, cacheLimitLabel)
                        else -> stringResource(R.string.song_cache_limit_subtitle)
                    },
                    value = cacheLimitLabel,
                    sliderValue = cacheLimitMb.toFloat(),
                    onSliderValue = {
                        AppSettings.setAudioCacheLimitBytes(it.roundToInt().toLong() * 1024 * 1024)
                    },
                    valueRange = (AppSettings.DEFAULT_CACHE_LIMIT_BYTES / (1024 * 1024)).toFloat()..
                        CACHE_UNLIMITED_STOP_MB.toFloat(),
                    steps = 19,
                )
            }
            val clearSongCacheTitle = stringResource(R.string.clear_song_cache)
            row(clearSongCacheTitle, "cache", "free space") {
                SettingsRow(
                    icon = SfIcons.DeleteSweep,
                    title = clearSongCacheTitle,
                    subtitle = stringResource(R.string.clear_song_cache_subtitle),
                    onClick = { confirmClearSongCache = true },
                )
            }
            val clearImageCacheTitle = stringResource(R.string.clear_image_cache)
            row(clearImageCacheTitle, "cache", "artwork", "free space") {
                SettingsRow(
                    icon = null,
                    title = clearImageCacheTitle,
                    subtitle = stringResource(R.string.clear_image_cache_subtitle),
                    onClick = {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        Toast.makeText(context, context.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }

        // Only in a build that carries the watch app — see app/build.gradle.kts.
        // On the main page it is listed with the categories; here it answers
        // a search.
        if (searching && watchAvailable) {
            SearchableSettingsGroup(search) {
                row(stringResource(R.string.wear_os_section), "watch", "wear os", "galaxy watch", "pixel watch", "install") {
                    WearOsSettingsRow(onClick = onWearOs)
                }
            }
        }

        if (shows(SettingsCategory.NETWORK)) SearchableSettingsGroup(search, header = stringResource(R.string.network)) {
            val proxyTitle = stringResource(R.string.proxy)
            row(proxyTitle, "proxy", "http", "https", "socks5", "network", "connection") {
                SettingsRow(
                    icon = SfIcons.Dns,
                    title = proxyTitle,
                    subtitle = when {
                        !proxyEnabled -> stringResource(R.string.proxy_off)
                        proxyHost.isBlank() || proxyPort == 0 -> stringResource(R.string.proxy_not_configured)
                        else -> {
                            val host = if (proxyHost.contains(':')) "[$proxyHost]" else proxyHost
                            "${proxyProtocol.name} · $host:$proxyPort"
                        }
                    },
                    value = stringResource(if (proxyEnabled) R.string.proxy_on else R.string.off),
                    onClick = onEditProxy,
                )
            }
        }

        if (shows(SettingsCategory.YOUR_DATA)) SearchableSettingsGroup(search, header = stringResource(R.string.your_data)) {
            val replayTitle = stringResource(R.string.replay)
            row(replayTitle, "stats", "history", "wrapped") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = replayTitle,
                    subtitle = stringResource(R.string.replay_subtitle),
                    onClick = onOpenReplay,
                )
            }
            val workOutGenresTitle = stringResource(R.string.work_out_genres)
            row(workOutGenresTitle, "genre", "replay") {
                SettingsRow(
                    icon = SfIcons.LocalOffer,
                    title = workOutGenresTitle,
                    subtitle = if (replayGenres) {
                        stringResource(R.string.replay_genres_enabled_subtitle)
                    } else {
                        stringResource(R.string.replay_genres_disabled_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = replayGenres,
                            onCheckedChange = AppSettings::setReplayGenres,
                        )
                    },
                    onClick = { AppSettings.setReplayGenres(!replayGenres) },
                )
            }
            val exportDataTitle = stringResource(R.string.export_data)
            row(exportDataTitle, "backup") {
                SettingsRow(
                    icon = SfIcons.FileUpload,
                    title = exportDataTitle,
                    subtitle = exportStatus ?: stringResource(R.string.export_data_subtitle),
                    onClick = { exportPicker.launch(Backup.suggestedName()) },
                )
            }
            val importDataTitle = stringResource(R.string.import_data)
            row(importDataTitle, "backup", "restore") {
                SettingsRow(
                    icon = SfIcons.FileDownload,
                    title = importDataTitle,
                    subtitle = importStatus ?: stringResource(R.string.import_data_subtitle),
                    onClick = { confirmImport = true },
                )
            }
            val driveBackupTitle = stringResource(R.string.drive_backup_title)
            row(driveBackupTitle, "backup", "restore", "google", "drive", "cloud") {
                DriveBackupSettingsRow(title = driveBackupTitle, onClick = onDriveBackup)
            }
        }

        // No footer: it only restated the stop-on-close row's own subtitle,
        // which sits four rows above it and says the same thing in fewer words.
        if (shows(SettingsCategory.MISCELLANEOUS)) SearchableSettingsGroup(search, header = stringResource(R.string.miscellaneous)) {
            // Fork v12.3.7: moved from Apariencia to Varios, with
            // the Spotify heart and Explore switches below.
            // in the player, lock screen and shortcut picker.
            val castIconTitle = stringResource(R.string.cast_icon_google_toggle)
            row(castIconTitle, "cast", "airplay", "google") {
                SettingsRow(
                    icon = if (castIconGoogle) Icons.Rounded.Cast else BitChordIcons.AirPlay,
                    title = castIconTitle,
                    subtitle = stringResource(R.string.cast_icon_google_toggle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = castIconGoogle,
                            onCheckedChange = AppSettings::setCastIconGoogle,
                        )
                    },
                    onClick = { AppSettings.setCastIconGoogle(!castIconGoogle) },
                )
            }
            // Fork v11.2: like buttons as the star (default) or a
            // Spotify-style heart, everywhere — player, menus, lock
            // screen and its shortcut picker. Live, no restart.
            val likeStyleTitle = stringResource(R.string.like_heart_toggle)
            row(likeStyleTitle, "like", "heart", "star", "favourite", "favorite") {
                SettingsRow(
                    icon = if (likeHeart) SfIcons.HeartFill else SfIcons.Star,
                    title = likeStyleTitle,
                    subtitle = stringResource(R.string.like_heart_toggle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = likeHeart,
                            onCheckedChange = AppSettings::setLikeHeart,
                        )
                    },
                    onClick = { AppSettings.setLikeHeart(!likeHeart) },
                )
            }
            // Fork v11.5: Explore card style, BitChord duotone (default)
            // or Spotify tilted-photo, live.
            val exploreStyleTitle = stringResource(R.string.explore_spotify_toggle)
            row(exploreStyleTitle, "explore", "spotify", "cards") {
                SettingsRow(
                    icon = SfIcons.LibraryMusic,
                    title = exploreStyleTitle,
                    subtitle = stringResource(R.string.explore_spotify_toggle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = exploreSpotify,
                            onCheckedChange = AppSettings::setExploreSpotify,
                        )
                    },
                    onClick = { AppSettings.setExploreSpotify(!exploreSpotify) },
                )
            }
            // Fork v12.1: no Smart Search header row .
            val unifiedTitle = stringResource(R.string.unified_search)
            row(unifiedTitle, "unified", "youtube", "library", "addons") {
                SettingsRow(
                    // Fork v12.3.8: not LibraryMusic — Explorar estilo
                    // Spotify above already wears it. A magnifier is what
                    // a unified search is.
                    icon = SfIcons.Search,
                    title = unifiedTitle,
                    subtitle = stringResource(R.string.unified_search_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartUnified,
                            onCheckedChange = AppSettings::setSmartSearchUnified,
                        )
                    },
                    onClick = { AppSettings.setSmartSearchUnified(!smartUnified) },
                )
            }
            val geminiTitle = stringResource(R.string.gemini_search)
            row(geminiTitle, "gemini", "ai", "key", "smart") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = geminiTitle,
                    subtitle = if (geminiApiKey.isBlank()) {
                        stringResource(R.string.gemini_search_subtitle)
                    } else {
                        stringResource(R.string.gemini_key_saved)
                    },
                    trailing = {
                        IosSwitch(
                            checked = geminiEnabled && geminiApiKey.isNotBlank(),
                            onCheckedChange = { on ->
                                if (geminiApiKey.isBlank()) {
                                    showGeminiKeyDialog = true
                                } else {
                                    AppSettings.setGeminiEnabled(on)
                                }
                            },
                        )
                    },
                    onClick = { showGeminiKeyDialog = true },
                )
            }
            val playNextOnSwipeTitle = stringResource(R.string.play_next_on_swipe)
            row(playNextOnSwipeTitle, "swipe", "queue") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = playNextOnSwipeTitle,
                    subtitle = if (swipeToPlayNext) {
                        stringResource(R.string.swipe_plays_next)
                    } else {
                        stringResource(R.string.swipe_adds_to_queue)
                    },
                    trailing = {
                        IosSwitch(
                            checked = swipeToPlayNext,
                            onCheckedChange = AppSettings::setSwipeToPlayNext,
                        )
                    },
                    onClick = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
                )
            }
            val dontRepeatSongsTitle = stringResource(R.string.dont_repeat_songs)
            row(dontRepeatSongsTitle, "radio", "suggestions") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = dontRepeatSongsTitle,
                    subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = dontRepeatSuggestions,
                            onCheckedChange = AppSettings::setDontRepeatSuggestions,
                        )
                    },
                    onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
                )
            }
            val stopMusicOnCloseTitle = stringResource(R.string.stop_music_on_close)
            row(stopMusicOnCloseTitle, "notification", "background") {
                SettingsRow(
                    icon = SfIcons.MusicOff,
                    title = stopMusicOnCloseTitle,
                    subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = stopOnTaskRemoved,
                            onCheckedChange = AppSettings::setStopOnTaskRemoved,
                        )
                    },
                    onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
                )
            }
            val hideVolumeBarTitle = stringResource(R.string.hide_volume_bar)
            row(hideVolumeBarTitle, "volume", "player") {
                SettingsRow(
                    icon = SfIcons.VolumeOff,
                    title = hideVolumeBarTitle,
                    subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideVolumeBar,
                            onCheckedChange = AppSettings::setHideVolumeBar,
                        )
                    },
                    onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
                )
            }
            val hidePlayerHandleTitle = stringResource(R.string.hide_player_handle)
            row(hidePlayerHandleTitle, "handle", "dash", "pill", "grabber", "player") {
                SettingsRow(
                    icon = SfIcons.DragHandle,
                    title = hidePlayerHandleTitle,
                    subtitle = stringResource(R.string.hide_player_handle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hidePlayerHandle,
                            onCheckedChange = AppSettings::setHidePlayerHandle,
                        )
                    },
                    onClick = { AppSettings.setHidePlayerHandle(!hidePlayerHandle) },
                )
            }
            val listenTogetherButtonTitle = stringResource(R.string.show_listen_together_button)
            row(listenTogetherButtonTitle, "party", "jam", "output", "headphones", "player") {
                SettingsRow(
                    icon = SfIcons.Groups,
                    title = listenTogetherButtonTitle,
                    subtitle = stringResource(R.string.show_listen_together_button_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = listenTogetherButton,
                            onCheckedChange = AppSettings::setShowListenTogetherButton,
                        )
                    },
                    onClick = { AppSettings.setShowListenTogetherButton(!listenTogetherButton) },
                )
            }
            val keepScreenOnTitle = stringResource(R.string.keep_screen_on)
            row(keepScreenOnTitle, "screen", "awake", "display", "timeout", "player") {
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = keepScreenOnTitle,
                    subtitle = stringResource(R.string.keep_screen_on_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = keepScreenOn,
                            onCheckedChange = AppSettings::setKeepScreenOn,
                        )
                    },
                    onClick = { AppSettings.setKeepScreenOn(!keepScreenOn) },
                )
            }
            val hideStatusBarTitle = stringResource(R.string.hide_status_bar_in_player)
            row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
                SettingsRow(
                    icon = SfIcons.WebAssetOff,
                    title = hideStatusBarTitle,
                    subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideStatusBarInPlayer,
                            onCheckedChange = AppSettings::setHideStatusBarInPlayer,
                        )
                    },
                    onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
                )
            }
            val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
            row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
                SettingsRow(
                    icon = null,
                    title = showQueueHistoryTitle,
                    subtitle = stringResource(R.string.show_queue_history_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showQueueHistory,
                            onCheckedChange = AppSettings::setShowQueueHistory,
                        )
                    },
                    onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
                )
            }
            val hideSongStatusTitle = stringResource(R.string.hide_song_status)
            row(hideSongStatusTitle, "player", "playing from", "played by") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideSongStatusTitle,
                    subtitle = stringResource(R.string.hide_song_status_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideSongStatus,
                            onCheckedChange = AppSettings::setHideSongStatus,
                        )
                    },
                    onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
                )
            }
            val smartAlignmentTitle = stringResource(R.string.smart_version_alignment)
            row(smartAlignmentTitle, "alignment", "sync", "waveform", "video", "audio", "skit", "intro") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = smartAlignmentTitle,
                    subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartVersionAlignment,
                            onCheckedChange = AppSettings::setSmartVersionAlignment,
                        )
                    },
                    onClick = { AppSettings.setSmartVersionAlignment(!smartVersionAlignment) },
                )
            }
            val bestPartTitle = stringResource(R.string.show_best_part)
            row(bestPartTitle, "best part", "chorus", "skip", "replayed", "highlight") {
                SettingsRow(
                    icon = SfIcons.MusicNote,
                    title = bestPartTitle,
                    subtitle = stringResource(R.string.show_best_part_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = bestPart,
                            onCheckedChange = AppSettings::setShowBestPart,
                        )
                    },
                    onClick = { AppSettings.setShowBestPart(!bestPart) },
                )
            }
            val showNerdStatsTitle = stringResource(R.string.show_nerd_stats)
            row(showNerdStatsTitle, "debug", "bitrate", "codec") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = showNerdStatsTitle,
                    subtitle = stringResource(R.string.show_nerd_stats_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = nerdStats,
                            onCheckedChange = AppSettings::setShowNerdStats,
                        )
                    },
                    onClick = { AppSettings.setShowNerdStats(!nerdStats) },
                )
            }
            // Fork: app icon only here in Miscellaneous (Varios),
            // unified, in the base BitChord format — Apps row,
            // 84dp tiles, 68dp rounded icons, bold label when chosen.
            // It sat in the Language group until v12.3.6, which is
            // where the user kept finding it («los iconos de la app
            // siguen en ajustes de idioma en vez de varios»).
            val appIconTitle = stringResource(R.string.app_icon)
            row(appIconTitle, "icon", "launcher", "logo") {
                val iconContext = LocalContext.current
                var selectedIcon by remember { mutableStateOf(AppIcon.current(iconContext)) }
                SettingsRow(
                    icon = SfIcons.Apps,
                    title = appIconTitle,
                    subtitle = stringResource(R.string.app_icon_subtitle),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    listOf(
                        AppIconChoice.PLUS to (R.mipmap.ic_launcher to R.string.app_icon_plus),
                        AppIconChoice.ORIGINAL to (R.mipmap.ic_launcher_original to R.string.app_icon_original),
                        AppIconChoice.PLUS_BLACK to (R.mipmap.ic_launcher_plus_black to R.string.app_icon_plus_black),
                        AppIconChoice.PLUS_WHITE to (R.mipmap.ic_launcher_plus_white to R.string.app_icon_plus_white),
                        AppIconChoice.ORIGINAL_BLACK to (R.mipmap.ic_launcher_original_black to R.string.app_icon_original_black),
                        AppIconChoice.ORIGINAL_WHITE to (R.mipmap.ic_launcher_original_white to R.string.app_icon_original_white),
                        // Fork: all the original BitChord icons too,
                        // names in the app language. Glass/neon
                        // previews use the foreground artwork, as
                        // upstream did, so each shows its own shape.
                        AppIconChoice.MONOCHROME to (R.mipmap.ic_monochrome to R.string.app_icon_monochrome),
                        AppIconChoice.LIQUID_GLASS to (R.mipmap.ic_liquid_glass_foreground to R.string.app_icon_liquid_glass),
                        AppIconChoice.LIQUID_GLASS_DARK to (R.mipmap.ic_liquid_glass_dark_foreground to R.string.app_icon_liquid_glass_dark),
                        AppIconChoice.LIQUID_GLASS_CLEAR to (R.mipmap.ic_liquid_glass_clear_foreground to R.string.app_icon_liquid_glass_clear),
                        AppIconChoice.LIQUID_GLASS_CLEAR_DARK to (R.mipmap.ic_liquid_glass_clear_dark_foreground to R.string.app_icon_liquid_glass_clear_dark),
                        AppIconChoice.SAMSUNG_GLASS to (R.mipmap.ic_samsung_glass_foreground to R.string.app_icon_samsung_glass),
                        AppIconChoice.SAMSUNG_GLASS_DARK to (R.mipmap.ic_samsung_glass_dark_foreground to R.string.app_icon_samsung_glass_dark),
                        AppIconChoice.SAMSUNG_GLASS_CLEAR to (R.mipmap.ic_samsung_glass_clear_foreground to R.string.app_icon_samsung_glass_clear),
                        AppIconChoice.SAMSUNG_GLASS_CLEAR_DARK to (R.mipmap.ic_samsung_glass_clear_dark_foreground to R.string.app_icon_samsung_glass_clear_dark),
                        AppIconChoice.PIXEL_GLASS to (R.mipmap.ic_pixel_glass_foreground to R.string.app_icon_pixel_glass),
                        AppIconChoice.PIXEL_GLASS_DARK to (R.mipmap.ic_pixel_glass_dark_foreground to R.string.app_icon_pixel_glass_dark),
                        AppIconChoice.PIXEL_GLASS_CLEAR to (R.mipmap.ic_pixel_glass_clear_foreground to R.string.app_icon_pixel_glass_clear),
                        AppIconChoice.PIXEL_GLASS_CLEAR_DARK to (R.mipmap.ic_pixel_glass_clear_dark_foreground to R.string.app_icon_pixel_glass_clear_dark),
                        AppIconChoice.NEON_SILVER to (R.mipmap.ic_neon_silver_foreground to R.string.app_icon_neon_silver),
                        AppIconChoice.NEON_CYAN to (R.mipmap.ic_neon_cyan_foreground to R.string.app_icon_neon_cyan),
                        AppIconChoice.NEON_VIOLET to (R.mipmap.ic_neon_violet_foreground to R.string.app_icon_neon_violet),
                        AppIconChoice.SAMSUNG_NEON_SILVER to (R.mipmap.ic_samsung_neon_silver_foreground to R.string.app_icon_samsung_neon_silver),
                        AppIconChoice.SAMSUNG_NEON_CYAN to (R.mipmap.ic_samsung_neon_cyan_foreground to R.string.app_icon_samsung_neon_cyan),
                        AppIconChoice.SAMSUNG_NEON_VIOLET to (R.mipmap.ic_samsung_neon_violet_foreground to R.string.app_icon_samsung_neon_violet),
                        AppIconChoice.PIXEL_NEON_SILVER to (R.mipmap.ic_pixel_neon_silver_foreground to R.string.app_icon_pixel_neon_silver),
                        AppIconChoice.PIXEL_NEON_CYAN to (R.mipmap.ic_pixel_neon_cyan_foreground to R.string.app_icon_pixel_neon_cyan),
                        AppIconChoice.PIXEL_NEON_VIOLET to (R.mipmap.ic_pixel_neon_violet_foreground to R.string.app_icon_pixel_neon_violet),
                    ).forEach { (choice, resAndLabel) ->
                        val (res, labelRes) = resAndLabel
                        val selected = choice == selectedIcon
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedIcon = choice
                                    AppIcon.select(iconContext, choice)
                                }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val previewIcon = rememberLauncherIconBitmap(res)
                            if (previewIcon != null) Image(
                                bitmap = previewIcon,
                                contentDescription = stringResource(labelRes),
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(22.dp)),
                            )
                            Text(
                                text = stringResource(labelRes),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (shows(SettingsCategory.LANGUAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.language)) {
            val appLanguageTitle = stringResource(R.string.app_language)
            row(appLanguageTitle, "locale", "translate") {
                val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                    ?: Locale.getDefault().toLanguageTag()
                SettingsRow(
                    icon = SfIcons.Language,
                    title = appLanguageTitle,
                    subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                    onClick = onAppLanguage,
                )
            }
        }

        // Read after every group above has had its turn at the query, which is
        // what makes this an accurate "nothing here" rather than a guess.
        if (searching && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
        }

        // The version line is the page's colophon, not a setting: it belongs to
        // the whole list, so it goes when the list is narrowed to a few rows.
        if (section == null && searchQuery.isBlank()) {
        // Fork v11: two labelled link blocks — BitChord + (this fork:
        // GitHub, Discord and Reddit pills, see ForkLinks.kt) and the
        // original BitChord, credited and linked untouched.
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                // Fork v12.3.6: «quiero que haya mas espacio debajo
                // de nuestro logo y el resto de letra, mas aire
                // para nuestra marca» — generous air under the
                // whole footer block, not the old cramped 10dp.
                .padding(start = 20.dp, end = 20.dp, top = 36.dp, bottom = 64.dp),
        ) {
            // the user (12.5.3): the approved transparent logo here too,
            // replacing the old footer mark he did not like.
            // Fork v12.3.1: much smaller, wordmark translucent as
            // agreed for the wordmark, the red + opaque (footer
            // variant of the approved asset; story card unchanged).
            // Fork v12.3.9: in light mode the white wordmark was
            // invisible — same logo in transparent grey, red +
            // opaque, as the sample he approved. Keyed on the
            // theme background, so it flips with the whole
            // interface the moment the mode changes.
            Image(
                painter = androidx.compose.ui.res.painterResource(
                    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                        R.drawable.logo_bitchord_plus_footer
                    } else {
                        R.drawable.logo_bitchord_plus_footer_light
                    },
                ),
                contentDescription = "BitChord +",
                modifier = Modifier
                    .fillMaxWidth(0.30f)
                    .padding(bottom = 12.dp),
            )
            Text(
                text = stringResource(R.string.fork_unofficial, version),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 12.dp),
            ) {
                listOf(
                    "GitHub" to com.music.bitchord.ForkLinks.GITHUB,
                    "Discord" to com.music.bitchord.ForkLinks.DISCORD,
                    "Reddit" to com.music.bitchord.ForkLinks.REDDIT,
                ).forEach { (label, url) ->
                    val enabled = url != null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (enabled) {
                                    // Same red as the + in BitChord +.
                                    Color(0xFFFF2D4F)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            )
                            .then(
                                if (enabled) {
                                    Modifier.clickable { uriHandler.openUri(url!!) }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        if (label == "GitHub" && enabled) {
                            // Monochrome GitHub mark, tinted like the pill text.
                            val githubMarkColor = Color.White
                            Canvas(Modifier.size(16.dp)) {
                                val s = size.minDimension / 24f
                                val p = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(12f * s, 0.5f * s)
                                    cubicTo(5.65f * s, 0.5f * s, 0.5f * s, 5.65f * s, 0.5f * s, 12f * s)
                                    cubicTo(0.5f * s, 17.08f * s, 3.8f * s, 21.39f * s, 8.36f * s, 22.9f * s)
                                    cubicTo(8.93f * s, 23f * s, 9.14f * s, 22.65f * s, 9.14f * s, 22.35f * s)
                                    cubicTo(9.14f * s, 22.08f * s, 9.13f * s, 21.36f * s, 9.12f * s, 20.39f * s)
                                    cubicTo(5.73f * s, 21.13f * s, 5.01f * s, 18.76f * s, 5.01f * s, 18.76f * s)
                                    cubicTo(4.46f * s, 17.36f * s, 3.66f * s, 16.98f * s, 3.66f * s, 16.98f * s)
                                    cubicTo(2.56f * s, 16.23f * s, 3.74f * s, 16.24f * s, 3.74f * s, 16.24f * s)
                                    cubicTo(4.96f * s, 16.33f * s, 5.6f * s, 17.5f * s, 5.6f * s, 17.5f * s)
                                    cubicTo(6.68f * s, 19.35f * s, 8.44f * s, 18.82f * s, 9.13f * s, 18.51f * s)
                                    cubicTo(9.24f * s, 17.73f * s, 9.55f * s, 17.2f * s, 9.9f * s, 16.9f * s)
                                    cubicTo(7.22f * s, 16.6f * s, 4.4f * s, 15.56f * s, 4.4f * s, 10.92f * s)
                                    cubicTo(4.4f * s, 9.6f * s, 4.87f * s, 8.52f * s, 5.64f * s, 7.67f * s)
                                    cubicTo(5.52f * s, 7.37f * s, 5.1f * s, 6.14f * s, 5.76f * s, 4.47f * s)
                                    cubicTo(5.76f * s, 4.47f * s, 6.77f * s, 4.15f * s, 9.07f * s, 5.71f * s)
                                    cubicTo(10.03f * s, 5.44f * s, 11.05f * s, 5.31f * s, 12.07f * s, 5.31f * s)
                                    cubicTo(13.09f * s, 5.31f * s, 14.11f * s, 5.44f * s, 15.07f * s, 5.71f * s)
                                    cubicTo(17.37f * s, 4.15f * s, 18.38f * s, 4.47f * s, 18.38f * s, 4.47f * s)
                                    cubicTo(19.04f * s, 6.14f * s, 18.62f * s, 7.37f * s, 18.5f * s, 7.67f * s)
                                    cubicTo(19.27f * s, 8.52f * s, 19.74f * s, 9.6f * s, 19.74f * s, 10.92f * s)
                                    cubicTo(19.74f * s, 15.58f * s, 16.91f * s, 16.59f * s, 14.22f * s, 16.89f * s)
                                    cubicTo(14.65f * s, 17.26f * s, 15.03f * s, 17.99f * s, 15.03f * s, 19.11f * s)
                                    cubicTo(15.03f * s, 20.71f * s, 15.02f * s, 22f * s, 15.02f * s, 22.35f * s)
                                    cubicTo(15.02f * s, 22.66f * s, 15.23f * s, 23.02f * s, 15.82f * s, 22.9f * s)
                                    cubicTo(20.37f * s, 21.38f * s, 23.5f * s, 17.08f * s, 23.5f * s, 12f * s)
                                    cubicTo(23.5f * s, 5.65f * s, 18.35f * s, 0.5f * s, 12f * s, 0.5f * s)
                                    close()
                                }
                                drawPath(p, color = githubMarkColor)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (label == "Discord" && enabled) {
                            Icon(
                                painter = painterResource(R.drawable.ic_discord),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        if (label == "Reddit" && enabled) {
                            // Reddit alien mark, white on the red pill.
                            Canvas(Modifier.size(16.dp)) {
                                val u = size.minDimension / 24f
                                val white = Color.White
                                val red = Color(0xFFFF2D4F)
                                // Antenna
                                drawLine(white, androidx.compose.ui.geometry.Offset(13f*u, 7f*u), androidx.compose.ui.geometry.Offset(17f*u, 3.5f*u), strokeWidth = 1.6f*u)
                                drawCircle(white, 1.9f*u, androidx.compose.ui.geometry.Offset(18.2f*u, 3.2f*u))
                                // Ears
                                drawCircle(white, 2.6f*u, androidx.compose.ui.geometry.Offset(3.4f*u, 13f*u))
                                drawCircle(white, 2.6f*u, androidx.compose.ui.geometry.Offset(20.6f*u, 13f*u))
                                // Head
                                drawOval(white, topLeft = androidx.compose.ui.geometry.Offset(3.8f*u, 7.2f*u), size = androidx.compose.ui.geometry.Size(16.4f*u, 12.6f*u))
                                // Eyes and smile in pill red
                                drawCircle(red, 1.5f*u, androidx.compose.ui.geometry.Offset(8.6f*u, 13.2f*u))
                                drawCircle(red, 1.5f*u, androidx.compose.ui.geometry.Offset(15.4f*u, 13.2f*u))
                                drawArc(red, 20f, 140f, false, topLeft = androidx.compose.ui.geometry.Offset(8f*u, 13.4f*u), size = androidx.compose.ui.geometry.Size(8f*u, 5f*u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4f*u))
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = if (enabled) {
                                label
                            } else {
                                label + " · " + stringResource(R.string.coming_soon)
                            },
                            // Fork v12.3.2: Reddit pill on one line.
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (enabled) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                        )
                      }
                    }
                }
            }
            // Fork: donation button at the very end of Settings,
            // PayPal mark + «Apoyar BitChord +», opening his
            // PayPal.Me link.
            // Fork v12.3.11: the pill was fixed white, so in light
            // mode it vanished into the background, and the mark
            // was two italic P letters, not the real logo. Now the
            // pill follows the theme (container colour + outline,
            // clearly visible in light and dark) and the mark is
            // PayPal's official overlapping double P, drawn from
            // its vector outline in its two blues — lifted a step
            // in dark mode so the navy P still reads.
            val paypalDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            Box(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(50),
                    )
                    .clickable { uriHandler.openUri(com.music.bitchord.ForkLinks.PAYPAL) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // PayPal's official double-P monogram (384×512
                    // outline): front P in PayPal navy, back P in
                    // PayPal light blue.
                    val paypalFront = androidx.compose.ui.graphics.Color(
                        if (paypalDark) 0xFF0070E0 else 0xFF003087,
                    )
                    val paypalBack = androidx.compose.ui.graphics.Color(
                        if (paypalDark) 0xFF00A8EA else 0xFF009CDE,
                    )
                    Canvas(
                        Modifier
                            .width(19.dp)
                            .height(25.dp),
                    ) {
                        val s = size.height / 512f
                        val front = androidx.compose.ui.graphics.Path().apply {
                            moveTo(111.4f * s, 295.9f * s)
                            cubicTo(107.9f * s, 315.1f * s, 94.0f * s, 404.6f * s, 89.9f * s, 429.9f * s)
                            cubicTo(89.6f * s, 431.7f * s, 88.9f * s, 432.4f * s, 86.9f * s, 432.4f * s)
                            lineTo(12.3f * s, 432.4f * s)
                            cubicTo(4.7f * s, 432.4f * s, -0.8f * s, 425.8f * s, 0.2f * s, 418.5f * s)
                            lineTo(58.8f * s, 46.6f * s)
                            cubicTo(60.3f * s, 37.0f * s, 68.9f * s, 29.7f * s, 78.8f * s, 29.7f * s)
                            cubicTo(231.1f * s, 29.7f * s, 243.9f * s, 26.0f * s, 282.8f * s, 41.1f * s)
                            cubicTo(342.9f * s, 64.4f * s, 348.4f * s, 120.6f * s, 326.8f * s, 181.4f * s)
                            cubicTo(305.3f * s, 244.0f * s, 254.3f * s, 270.9f * s, 186.7f * s, 271.7f * s)
                            cubicTo(143.3f * s, 272.4f * s, 117.2f * s, 264.7f * s, 111.4f * s, 295.9f * s)
                            close()
                        }
                        val back = androidx.compose.ui.graphics.Path().apply {
                            moveTo(357.1f * s, 152.0f * s)
                            cubicTo(355.3f * s, 150.7f * s, 354.6f * s, 150.2f * s, 354.1f * s, 153.3f * s)
                            cubicTo(352.1f * s, 164.7f * s, 349.0f * s, 175.8f * s, 345.3f * s, 186.9f * s)
                            cubicTo(305.4f * s, 300.7f * s, 194.8f * s, 290.8f * s, 140.8f * s, 290.8f * s)
                            cubicTo(134.7f * s, 290.8f * s, 130.7f * s, 294.1f * s, 129.9f * s, 300.2f * s)
                            cubicTo(107.3f * s, 440.6f * s, 102.8f * s, 469.9f * s, 102.8f * s, 469.9f * s)
                            cubicTo(101.8f * s, 477.0f * s, 106.3f * s, 482.8f * s, 113.4f * s, 482.8f * s)
                            lineTo(176.9f * s, 482.8f * s)
                            cubicTo(185.5f * s, 482.8f * s, 192.6f * s, 476.5f * s, 194.3f * s, 467.9f * s)
                            cubicTo(195.0f * s, 462.5f * s, 193.2f * s, 474.0f * s, 208.7f * s, 376.6f * s)
                            cubicTo(213.3f * s, 354.6f * s, 223.0f * s, 356.9f * s, 238.0f * s, 356.9f * s)
                            cubicTo(309.0f * s, 356.9f * s, 364.4f * s, 328.1f * s, 380.9f * s, 244.6f * s)
                            cubicTo(387.4f * s, 209.8f * s, 385.5f * s, 173.2f * s, 357.1f * s, 152.0f * s)
                            close()
                        }
                        drawPath(front, color = paypalFront)
                        drawPath(back, color = paypalBack)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.support_bitchord_plus),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = stringResource(R.string.original_bitchord),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 22.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                listOf(
                    "GitHub" to com.music.bitchord.ForkLinks.ORIGINAL_GITHUB,
                    stringResource(R.string.credits_developer) to
                        com.music.bitchord.ForkLinks.ORIGINAL_DEVELOPER,
                    "Discord" to com.music.bitchord.ForkLinks.ORIGINAL_DISCORD,
                    stringResource(R.string.credits_website) to
                        com.music.bitchord.ForkLinks.ORIGINAL_WEBSITE,
                ).forEach { (label, url) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { uriHandler.openUri(url) },
                    )
                }
            }
            Text(
                text = "GPLv3",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clickable {
                        uriHandler.openUri(com.music.bitchord.ForkLinks.LICENSE)
                    },
            )
            Text(
                text = "~YouTube Music & Listen Together Backend",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        }
    }

    // Everything in the Cached songs folder goes with it, so say so first.
    // All of these wear the original iOS alert , not Material dialogs.
    if (confirmClearSongCache) {
        IosAlertDialog(onDismiss = { confirmClearSongCache = false }) {
            IosAlertHeader(
                title = stringResource(R.string.clear_song_cache_title),
                message = stringResource(R.string.clear_song_cache_warning),
            )
            IosAlertButton(
                label = stringResource(R.string.clear),
                emphasised = true,
                destructive = true,
                onClick = {
                    confirmClearSongCache = false
                    AudioCache.clear {
                        Toast.makeText(context, context.getString(R.string.song_cache_cleared), Toast.LENGTH_SHORT).show()
                    }
                },
            )
            IosAlertButton(label = stringResource(R.string.cancel), onClick = { confirmClearSongCache = false })
        }
    }
    if (confirmDeleteAutomixModel) {
        IosAlertDialog(onDismiss = { confirmDeleteAutomixModel = false }) {
            IosAlertHeader(
                title = stringResource(R.string.automix_model_delete_title),
                message = stringResource(R.string.automix_model_delete_warning, (AutomixModels.presentBytes / 1_000_000).toInt()),
            )
            IosAlertButton(
                label = stringResource(R.string.delete),
                emphasised = true,
                destructive = true,
                onClick = {
                    confirmDeleteAutomixModel = false
                    AppSettings.setSmartFadeEnabled(false)
                    AppSettings.karaokeEnabled.value = false
                    AutomixModels.delete()
                },
            )
            IosAlertButton(label = stringResource(R.string.cancel), onClick = { confirmDeleteAutomixModel = false })
        }
    }
    if (confirmImport) {
        IosAlertDialog(onDismiss = { confirmImport = false }) {
            IosAlertHeader(
                title = stringResource(R.string.import_backup_title),
                message = stringResource(R.string.import_backup_warning),
            )
            IosAlertButton(
                label = stringResource(R.string.choose_file),
                emphasised = true,
                onClick = {
                    confirmImport = false
                    importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
            )
            IosAlertButton(label = stringResource(R.string.cancel), onClick = { confirmImport = false })
        }
    }
    if (showPerformanceWarning) {
        IosAlertDialog(onDismiss = { showPerformanceWarning = false }) {
            IosAlertHeader(
                title = stringResource(R.string.high_performance_before_enabling),
                message = stringResource(R.string.high_performance_battery_warning),
            )
            IosAlertButton(
                label = stringResource(R.string.open_battery_settings),
                emphasised = true,
                onClick = {
                    showPerformanceWarning = false
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    val settingsIntent = intent.takeIf {
                        it.resolveActivity(context.packageManager) != null
                    } ?: Intent(Settings.ACTION_SETTINGS)
                    batterySettingsLauncher.launch(settingsIntent)
                },
            )
            IosAlertButton(label = stringResource(R.string.cancel), onClick = { showPerformanceWarning = false })
        }
    }
    if (showPerformanceConfirmation) {
        IosAlertDialog(onDismiss = { showPerformanceConfirmation = false }) {
            IosAlertHeader(
                title = stringResource(R.string.enable_high_performance_title),
                message = stringResource(R.string.enable_high_performance_confirmation),
            )
            IosAlertButton(
                label = stringResource(R.string.enable),
                emphasised = true,
                onClick = {
                    showPerformanceConfirmation = false
                    AppSettings.setHighPerformanceMode(true)
                },
            )
            IosAlertButton(label = stringResource(R.string.not_yet), onClick = { showPerformanceConfirmation = false })
        }
    }
    if (showGeminiKeyDialog) {
        var keyInput by remember { mutableStateOf(geminiApiKey) }
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        IosAlertDialog(onDismiss = { showGeminiKeyDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.gemini_search),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.W600,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.gemini_explain),
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                PillTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    placeholder = stringResource(R.string.gemini_key),
                )
            }
            IosAlertButton(
                label = stringResource(R.string.gemini_get_key),
                onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") },
            )
            if (geminiApiKey.isNotBlank()) {
                IosAlertButton(
                    label = stringResource(R.string.gemini_delete_key),
                    destructive = true,
                    onClick = {
                        AppSettings.setGeminiApiKey("")
                        keyInput = ""
                    },
                )
            }
            IosAlertButton(
                label = stringResource(R.string.save),
                emphasised = true,
                onClick = {
                    AppSettings.setGeminiApiKey(keyInput.trim())
                    showGeminiKeyDialog = false
                },
            )
            IosAlertButton(
                label = stringResource(R.string.cancel),
                onClick = { showGeminiKeyDialog = false },
            )
        }
    }
    if (showListenBrainzTokenDialog) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        IosAlertDialog(onDismiss = { showListenBrainzTokenDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.listenbrainz_token),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.W600),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.listenbrainz_token_description),
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                PillTextField(value = tokenInput, onValueChange = { tokenInput = it }, placeholder = stringResource(R.string.api_token))
            }
            IosAlertButton(
                label = stringResource(R.string.save),
                emphasised = true,
                onClick = {
                    AppSettings.setListenBrainzToken(tokenInput.trim())
                    showListenBrainzTokenDialog = false
                },
            )
            IosAlertButton(label = stringResource(R.string.cancel), onClick = { showListenBrainzTokenDialog = false })
        }
    }

}

/** "3 months of listening" — the unit a backup is actually measured in. */
internal fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun AudioQuality.localizedDetail(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.audio_quality_low_detail
        AudioQuality.MEDIUM -> R.string.audio_quality_medium_detail
        AudioQuality.HIGH -> R.string.audio_quality_high_detail
        AudioQuality.LOSSLESS -> R.string.audio_quality_lossless_detail
    },
)

@Composable
private fun DownloadQuality.localizedDetail(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.download_quality_standard_detail
        DownloadQuality.HIGH -> R.string.download_quality_high_detail
        DownloadQuality.LOSSLESS -> R.string.download_quality_lossless_detail
    },
)

@Composable
private fun OutputPcmMode.localizedLabel(): String = stringResource(
    when (this) {
        OutputPcmMode.PCM_16 -> R.string.output_pcm_16
        OutputPcmMode.FLOAT_32 -> R.string.output_pcm_float
    },
)

@Composable
private fun DownloadQuality.localizedLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
private fun PlayerTheme.localizedLabel(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default
        PlayerTheme.LEGACY -> R.string.player_theme_legacy
        PlayerTheme.SIMPLE -> R.string.player_theme_simple
    },
)

@Composable
private fun PlayerTheme.description(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default_subtitle
        PlayerTheme.LEGACY -> R.string.player_theme_legacy_subtitle
        PlayerTheme.SIMPLE -> R.string.player_theme_simple_subtitle
    },
)

@Composable
private fun AppFont.localizedLabel(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default
        AppFont.LEGACY -> R.string.font_legacy
    },
)

/** The typeface each [AppFont] sets, named under its label. */
@Composable
private fun AppFont.description(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default_subtitle
        AppFont.LEGACY -> R.string.font_legacy_subtitle
    },
)

@Composable
private fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
private const val CACHE_WARNING_MB = 2048

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
private const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" — whichever reads more naturally at that size. */
private fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

/** Who you're signed in as, straight from YouTube Music's account menu. */
@Composable
internal fun AccountCard(
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Sits inside a [SettingsGroup] that already supplies the card, so draws none of its own. */
    grouped: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = GROUP_INSET)
                        .clip(GroupShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                },
            )
            .then(
                when {
                    signedIn && onClick != null -> Modifier.clickable(onClick = onClick)
                    !signedIn -> Modifier.clickable(onClick = onSignIn)
                    else -> Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account?.thumbnailUrl != null) {
            AsyncImage(
                model = account.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account?.name
                    ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 *
 * Only the touches that would change something are taken, so the page still
 * scrolls when a swipe starts on one of these rows: the press and the
 * release (no ripple, no click, no switch flip) and a sideways drag (no
 * slider). A vertical drag is left alone, and the list's scrolling still
 * starts from a press that was taken, so it scrolls as from any other row.
 */
@Composable
private fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (bypassed) 0.38f else 1f, label = "bypassed")
    // A Column, not a Box: a row can be several stacked pieces (a title row
    // and its control), and a Box would draw them over one another.
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
private val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
private fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
private fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

// ---- Building blocks --------------------------------------------------------

internal val GroupShape = RoundedCornerShape(14.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_GAP = 14.dp

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * What is typed into the field under the Settings title, and whether anything
 * on the screen has answered to it.
 *
 * A blank query matches everything, so the screen with the field untouched is
 * the screen as it was before there was a field. Rows ask [matches] as they
 * are composed; the empty state at the foot of the list reads [anyMatch] after
 * every group has had its turn, which is why this is made fresh on each pass
 * rather than remembered.
 */
private class SettingsSearch(
    query: String,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
) {
    // Trimmed, because a trailing space is a typo rather than a search for
    // something ending in one — and on a phone keyboard it is one keystroke
    // away from every word typed.
    private val needle = query.trim()

    var anyMatch = false
        private set

    fun matches(vararg keywords: String?): Boolean {
        val hit = needle.isEmpty() ||
            keywords.any { it?.contains(needle, ignoreCase = true) == true }
        if (hit) anyMatch = true
        return hit
    }
}

/** Collects the rows of one group that survived the search. */
private class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
) {
    class Entry(val divided: Boolean, val content: @Composable () -> Unit)

    val entries = mutableListOf<Entry>()

    /**
     * One searchable setting. [keywords] is everything somebody might type
     * looking for it: its title at least, plus whatever its subtitle or the
     * controls under it say that the title doesn't — "Spotify", say, for the
     * canvas link that lives under Animated cover art.
     *
     * [divided] is false for the rows drawn as part of the row above them
     * rather than as settings in their own right, so they keep hugging their
     * parent when both survive the filter.
     */
    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        // The header counts for every row beneath it: searching "playback"
        // should turn up the playback group entire, not nothing at all.
        if (search.matches(header, *keywords)) entries += Entry(divided, content)
    }
}

/**
 * A [SettingsGroup] whose rows are filtered by the search field, and which
 * takes itself off the screen when none of them are left. Dividers fall
 * between the rows that survived rather than around the gaps left by the ones
 * that didn't, so a filtered card is indistinguishable from a hand-written one.
 *
 * Inline so [content] is not a restartable lambda of its own. It only collects
 * rows into [SettingsGroupScope.entries], and drawing them happens here: as its
 * own recompose scope, a setting it reads — Automix hiding the crossfade
 * slider, say — re-ran it alone, filling a list nothing redrew, and the row
 * only came or went whenever something else recomposed the screen.
 */
@Composable
private inline fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 26.dp,
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val scope = SettingsGroupScope(search, header)
    scope.content()
    if (scope.entries.isEmpty()) return
    // A category's page is titled by its large heading; the header over its
    // first card would only say the same word again. The card takes the
    // header's place, straight under the heading, as on Account's page.
    val inPageHeader = header != null && search.inPage
    SettingsGroup(
        header = header.takeUnless { inPageHeader },
        footer = footer,
        topSpacing = if (inPageHeader) 0.dp else topSpacing,
    ) {
        scope.entries.forEachIndexed { index, entry ->
            when {
                index > 0 && entry.divided -> RowDivider()
                // An undivided row is drawn tight to the top because something
                // it belongs to is usually above it. Filtered down to itself it
                // has nothing to sit under, so it is given that room back.
                index == 0 && !entry.divided -> Spacer(Modifier.height(10.dp))
            }
            CompositionLocalProvider(LocalSubRowStandalone provides entry.divided) {
                entry.content()
            }
        }
    }
}

/**
 * The large heading a Settings page leads with, under the bar's own small one —
 * the main page's "Settings", and every page opened from it.
 */
@Composable
internal fun SettingsPageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
    )
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

/**
 * A row's description with what tapping the row does set under it in
 * [actionColor] — for rows whose action is too long to sit on the right.
 */
@Composable
private fun SubtitleWithAction(
    subtitle: String,
    action: String,
    actionColor: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 5,
    )
    Text(
        text = action,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = actionColor,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon — the Dolby double-D, which is a mark and not something
 * to approximate with the nearest speaker outline. Exactly one of it and [icon]
 * is expected; the painter wins where both are given.
 *
 * [iconContent] takes the glyph's place outright — the account row's avatar —
 * and wins over both.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

/**
 * Whether the [SettingsSubRow] being drawn is a row of its own, under a
 * divider or at the top of its card, rather than hanging off the row above.
 * Set per row by [SearchableSettingsGroup], which knows which rows are divided.
 */
private val LocalSubRowStandalone = staticCompositionLocalOf { false }

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 *
 * Also drawn as a plain toggle row of its own, under a divider. There it gets
 * the same gap above its title as below it, or the title sits on the line.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    indent: Dp = 0.dp,
    titleMaxLines: Int = 1,
    subtitleEndPadding: Dp = 0.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(
                start = ROW_INSET + indent,
                end = ROW_INSET,
                top = if (LocalSubRowStandalone.current) 10.dp else 0.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(end = subtitleEndPadding),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    // Fork v12.3.1: null where the same icon already heads the group
    // above — no repeated icons under one category.
    icon: ImageVector?,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
    )
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(ICON_SIZE),
                )
            } else {
                Spacer(Modifier.size(ICON_SIZE))
            }
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            colors = colors,
            // Bare track: the step ticks and the end-stop dot are noise when the
            // value is already spelled out on the line above.
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph — the shape of a real one. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states —
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) {
    PillSegmentedControl(options, selectedIndex, onSelect, modifier, enabled, disabled)
}

// ---- Pages ------------------------------------------------------------------

/**
 * The groups of Settings that are pages of their own, in the order the main
 * page lists them. Account, Listen Together and Audio quality aren't here:
 * they stay on the main page, where they always were.
 */
enum class SettingsCategory(@param:StringRes val title: Int) {
    DOWNLOADS(R.string.downloads),
    PLAYBACK(R.string.playback),
    CONTENT_PREFERENCES(R.string.content_preferences),
    APPEARANCE(R.string.appearance),
    LOCK_SCREEN(R.string.lock_screen),
    WIDGET(R.string.widget_category),
    PERFORMANCE(R.string.performance),
    LOCAL_MUSIC(R.string.local_music),
    STORAGE(R.string.storage),
    NETWORK(R.string.network),
    YOUR_DATA(R.string.your_data),
    MISCELLANEOUS(R.string.miscellaneous),
    LANGUAGE(R.string.language),
    ;

    val icon: ImageVector
        get() = when (this) {
            DOWNLOADS -> SfIcons.Download
            PLAYBACK -> SfIcons.PlayCircle
            CONTENT_PREFERENCES -> SfIcons.Video
            APPEARANCE -> SfIcons.Appearance
            LOCK_SCREEN -> SfIcons.Lock
            WIDGET -> SfIcons.Apps
            PERFORMANCE -> SfIcons.Performance
            LOCAL_MUSIC -> SfIcons.LibraryMusic
            STORAGE -> SfIcons.Storage
            NETWORK -> SfIcons.Dns
            YOUR_DATA -> SfIcons.YourData
            MISCELLANEOUS -> SfIcons.Miscellaneous
            LANGUAGE -> SfIcons.Language
        }
}

/** The settings whose options are a page of their own — see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    DOWNLOAD_QUALITY(R.string.download_quality),
    AUTOMIX_PERFORMANCE(R.string.automix_performance),
    BIT_PERFECT(R.string.bit_perfect_output),
    FONT(R.string.font),
}

/** The main page's list of categories: a glyph and a name each, and a chevron into it. */
@Composable
private fun SettingsCategoryList(onOpen: (SettingsCategory) -> Unit) {
    SettingsGroup {
        SettingsCategory.entries.forEachIndexed { index, category ->
            if (index > 0) RowDivider()
            SettingsRow(
                icon = category.icon,
                title = stringResource(category.title),
                // Fork v12.3.2: Widget is still being tested — Beta
                // pill beside it in the main Settings menu.
                badge = if (category == SettingsCategory.WIDGET) {
                    stringResource(R.string.beta)
                } else {
                    null
                },
                onClick = { onOpen(category) },
            )
        }
    }
}

/**
 * One of [SettingsChoiceKind]'s settings as a page: its options in a card,
 * the one in force ticked, and what the choice is about in the footer. A pick
 * is saved at once and [onChosen] then leaves the page, as the drawer this
 * replaces closed on one.
 */
@Composable
fun SettingsChoicePage(
    choice: SettingsChoiceKind,
    onChosen: () -> Unit,
    /** Asks before a bit-perfect mode is turned on — see [SettingsScreen]. */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(choice.title))
        when (choice) {
            SettingsChoiceKind.AUDIO_QUALITY_WIFI, SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> {
                val wifi = choice == SettingsChoiceKind.AUDIO_QUALITY_WIFI
                val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
                val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
                ChoiceGroup(
                    // Best first — the option most people want shouldn't be last.
                    options = AudioQuality.entries.reversed(),
                    selected = if (wifi) wifiQuality else cellularQuality,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_hourly, it.localizedDetail(), it.hourly) },
                    footer = stringResource(
                        R.string.audio_quality_connection,
                        stringResource(if (wifi) R.string.wifi else R.string.mobile_data).lowercase(Locale.getDefault()),
                    ),
                ) { quality ->
                    // Writes the one ceiling being edited and nothing else —
                    // which sources a rung consults is read per stream off the
                    // connection in force; see [AudioQuality.permits].
                    if (wifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                    onChosen()
                }
            }

            // Priced per track rather than per hour, unlike the streaming
            // ceilings: a stream is paid for again on every replay, a download
            // once. Same list, different question.
            SettingsChoiceKind.DOWNLOAD_QUALITY -> {
                val selected by AppSettings.downloadQuality.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = DownloadQuality.entries.reversed(),
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_per_track, it.localizedDetail(), it.perTrack) },
                    footer = stringResource(R.string.download_quality_dialog_subtitle),
                ) { quality ->
                    AppSettings.setDownloadQuality(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.AUTOMIX_PERFORMANCE -> {
                val selected by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AutomixPerformanceMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = {
                        stringResource(
                            when (it) {
                                AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient_subtitle
                                AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced_subtitle
                                AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance_subtitle
                            },
                        )
                    },
                    footer = stringResource(R.string.automix_performance_warning),
                ) { mode ->
                    AppSettings.setAutomixPerformanceMode(mode)
                    onChosen()
                }
            }

            SettingsChoiceKind.BIT_PERFECT -> {
                val selected by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = BitPerfectMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.bit_perfect_sheet_warning),
                    enabled = { it.isSupported },
                ) { mode ->
                    onChosen()
                    // Leaving the mode needs no warning; entering it hands
                    // volume to the DAC, at full scale.
                    if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode) else onConfirmBitPerfect(mode)
                }
            }

            SettingsChoiceKind.FONT -> {
                val selected by AppSettings.appFont.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AppFont.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.font_footer),
                ) { font ->
                    AppSettings.setAppFont(font)
                    onChosen()
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * A card of options, one of them ticked: the body of every choice page. A
 * label and a dimmer line under it per option; [enabled] greys out the ones
 * this device can't take.
 */
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    footer: String?,
    detail: (@Composable (T) -> String)? = null,
    enabled: (T) -> Boolean = { true },
    /** Set where the card is one of several on its page rather than the whole of it. */
    header: String? = null,
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Every page it is the body of leads with its large heading — see
    // [SettingsPageTitle], whose own bottom padding is all the room it needs.
    SettingsGroup(header = header, footer = footer, topSpacing = 0.dp) {
        options.forEachIndexed { index, option ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = ROW_INSET),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            val available = enabled(option)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = available) {
                        if (HapticsSettings.enabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect(option)
                    }
                    .alpha(if (available) 1f else 0.45f)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = ROW_INSET, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    detail?.let {
                        Text(
                            text = it(option),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (option == selected) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        SfIcons.Check,
                        contentDescription = stringResource(R.string.selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** One check this phone failed for Karaoke's stems, with what it measured and what it needs. */
@Composable
private fun karaokeShortfallText(shortfall: com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall): String {
    val device = com.music.bitchord.playback.karaoke.KaraokeDevice
    return when (shortfall) {
        com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall.LowRamDevice ->
            stringResource(R.string.karaoke_reason_low_ram)
        is com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall.Memory ->
            stringResource(R.string.karaoke_reason_memory, "%.1f".format(shortfall.bytes / 1e9), device.REQUIRED_MEMORY_GB)
        is com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall.Cores ->
            stringResource(R.string.karaoke_reason_cores, shortfall.count, device.REQUIRED_CORES)
        com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall.Not64Bit ->
            stringResource(R.string.karaoke_reason_32bit)
        is com.music.bitchord.playback.karaoke.KaraokeDevice.Shortfall.TooSlow -> shortfall.speed?.let {
            stringResource(R.string.karaoke_reason_too_slow, "%.2f".format(it), shortfall.threads, "%.1f".format(device.REQUIRED_SPEED))
        } ?: stringResource(R.string.karaoke_reason_too_slow_untimed)
    }
}

/** Fork v9: catalogue names for the lock screen slots. */
@Composable
private fun lockShortcutLabel(action: LockShortcut): String = stringResource(
    when (action) {
        LockShortcut.NONE -> R.string.lock_shortcut_none
        LockShortcut.LIKE -> R.string.like
        LockShortcut.SHUFFLE -> R.string.shuffle
        LockShortcut.REPEAT -> R.string.lock_shortcut_repeat
        LockShortcut.LYRICS -> R.string.lock_shortcut_lyrics
        LockShortcut.KARAOKE -> R.string.karaoke_setting
        LockShortcut.FLASHLIGHT -> R.string.lock_screen_flashlight
        LockShortcut.OPEN_APP -> R.string.lock_screen_open_app
        LockShortcut.SLEEP_TIMER -> R.string.sleep_timer
        LockShortcut.QUEUE -> R.string.queue
        LockShortcut.NOW_PLAYING -> R.string.lock_now_playing
        LockShortcut.CUSTOM_APP -> R.string.lock_open_app_ellipsis
        LockShortcut.CAST -> R.string.cast_dialog_title
    },
)

/**
 * Fork v12.3.2 : the widget as it really looks, live — same
 * layout, panel recipe, glyphs and toggles as the home-screen
 * widget, so every slider and switch moves exactly what he will
 * see there. A mock cover stands in for the song.
 */
@Composable
private fun WidgetPreview(
    materialYou: Boolean,
    glassOpacity: Float,
    glassBlurDp: Float,
    materialOpacity: Float,
    materialTint: Float,
    materialTone: Float,
    showQueue: Boolean,
    showLike: Boolean,
    showShuffle: Boolean,
    canvasBg: Boolean,
    animatedBg: Boolean,
    pillSongTint: Float,
    pillCoverBg: Boolean,
    modifier: Modifier = Modifier,
) {
    // Fork v12.3.2: both widget sizes, largo y grande, with his
    // current song — so he sees exactly how each will look.
    Column(modifier) {
        WidgetPreviewCard(
            materialYou, glassOpacity, glassBlurDp, materialOpacity,
            materialTint, materialTone, showQueue, showLike, showShuffle,
            canvasBg, animatedBg, height = 150.dp,
        )
        Spacer(Modifier.height(12.dp))
        WidgetPreviewCard(
            materialYou, glassOpacity, glassBlurDp, materialOpacity,
            materialTint, materialTone, showQueue, showLike, showShuffle,
            canvasBg, animatedBg, height = 252.dp,
        )
        Spacer(Modifier.height(12.dp))
        // Fork v12.3.7: «en la muestra deberia mostrarse tambien
        // el widget mas pequeño» — the 4×1 capsule joins the sample.
        WidgetPreviewPill(
            materialYou, glassOpacity, glassBlurDp, materialOpacity,
            materialTint, materialTone, showLike, showShuffle, pillSongTint, pillCoverBg,
        )
    }
}

/**
 * The 4×1 capsule as it really looks (widget_media_pill): round
 * cover, one-line title - artist over like/prev/play/next/shuffle,
 * body washed by the same style + sliders recipe as
 * MediaWidgetPill.styledBody, one capsule border — the roundest.
 */
@Composable
private fun WidgetPreviewPill(
    materialYou: Boolean,
    glassOpacity: Float,
    glassBlurDp: Float,
    materialOpacity: Float,
    materialTint: Float,
    materialTone: Float,
    showLike: Boolean,
    showShuffle: Boolean,
    pillSongTint: Float,
    pillCoverBg: Boolean,
) {
    val previewContext = LocalContext.current
    var snapshot by remember { mutableStateOf(MediaWidgetSnapshot.load(previewContext)) }
    LaunchedEffect(Unit) {
        while (true) {
            snapshot = MediaWidgetSnapshot.load(previewContext)
            kotlinx.coroutines.delay(1000L)
        }
    }
    val bodyAlpha = ((120f + (if (materialYou) materialOpacity else glassOpacity) * 135f) / 255f)
        .coerceIn(0f, 1f)
    val wash = if (materialYou) {
        val base = (34 + materialTone * 96)
        Color(
            (base * (1f - materialTint * 0.25f)).toInt().coerceIn(0, 255),
            (base * 0.82f).toInt().coerceIn(0, 255),
            (base * (1.1f + materialTint * 0.45f)).toInt().coerceAtMost(255),
            ((0.25f + 0.55f * materialOpacity) * 255).toInt().coerceIn(0, 255),
        )
    } else {
        Color.White.copy(
            alpha = (glassOpacity * 0.35f + (glassBlurDp - 8f) / 24f * 0.50f +
                if (pillCoverBg) 0f else 0.08f).coerceIn(0f, 1f),
        )
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(50))
            .then(
                if (materialYou) Modifier else Modifier.border(
                    1.dp,
Color.White.copy(alpha = 0.6f),
                    RoundedCornerShape(50),
                ),
            ),
    ) {
        GlassPreviewScene(Modifier.fillMaxSize())
        // Fork v12.3.16: cover background off = glass only over
        // the wallpaper (the preview scene stands in for it).
        if (pillCoverBg) {
            Box(Modifier.fillMaxSize().background(Color(0xFF141619).copy(alpha = bodyAlpha)))
        }
        if (pillCoverBg) snapshot.artworkUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alpha = bodyAlpha,
                // Fork v12.3.8: the blur slider frosts the capsule's cover
                // for real, in the sample and on the home screen alike.
                modifier = Modifier.fillMaxSize()
                    .then(if (materialYou) Modifier else Modifier.blur(glassBlurDp.dp)),
            )
        }
        if (pillCoverBg) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f * bodyAlpha)))
        Box(Modifier.fillMaxSize().background(wash))
        // Fork v12.3.9/v12.3.18: song-colour tint on the small
        // widget, strength from the Liquid Glass slider (0 = off;
        // Material You has its own tint slider).
        if (!materialYou && pillSongTint > 0f) {
            val palette = com.music.bitchord.ui.theme.rememberArtworkPalette(snapshot.artworkUrl)
            if (palette != null) {
                Box(Modifier.fillMaxSize().background(palette.accent.copy(alpha = pillSongTint)))
            }
        }
        // Fork v12.3.17: cover off, the capsule edge carries the
        // glass (refraction band, aberration fringe, specular rim —
        // MediaWidgetArt.glassRimOnly on the home screen). The
        // sample shows the same rim over its scene.
        if (!pillCoverBg && !materialYou) {
            Box(
                Modifier.fillMaxSize().border(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF40E0FF).copy(alpha = 0.46f),
                            Color.White.copy(alpha = 0.10f),
                            Color(0xFFFF40A0).copy(alpha = 0.46f),
                        ),
                    ),
                    RoundedCornerShape(50),
                ),
            )
            Box(
                Modifier.padding(2.dp).fillMaxSize().border(
                    2.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.80f),
                            Color.White.copy(alpha = 0.11f),
                            Color.Black.copy(alpha = 0.38f),
                        ),
                    ),
                    RoundedCornerShape(50),
                ),
            )
            Box(
                Modifier.padding(5.dp).fillMaxSize().border(
                    1.5.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.32f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.16f),
                        ),
                    ),
                    RoundedCornerShape(50),
                ),
            )
        }
        Row(
            Modifier.fillMaxSize().padding(start = 7.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(64.dp).clip(CircleShape)
                    .background(Color(0xFF2A2A2E)),
            ) {
                snapshot.artworkUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(start = 6.dp, top = 4.dp)) {
                Text(
                    text = when {
                        !snapshot.hasTrack -> stringResource(R.string.widget_nothing_played)
                        snapshot.artist.isBlank() -> snapshot.title
                        else -> "${snapshot.title} - ${snapshot.artist}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp),
                )
                Row(
                    Modifier.fillMaxWidth().height(38.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (showLike) {
                        WidgetPreviewButton(
                            if (snapshot.isLiked) R.drawable.ic_widget_star_filled
                            else R.drawable.ic_widget_star,
                            materialYou, glassOpacity, materialOpacity,
                            materialTint, materialTone, play = false,
                            small = true, iconOnly = true,
                        )
                    } else Spacer(Modifier.width(36.dp))
                    WidgetPreviewButton(R.drawable.ic_widget_previous, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false, small = true, iconOnly = true)
                    WidgetPreviewButton(
                        if (snapshot.isPlaying) R.drawable.ic_widget_pause
                        else R.drawable.ic_widget_play,
                        materialYou, glassOpacity, materialOpacity,
                        materialTint, materialTone, play = true,
                        small = true, iconOnly = true,
                    )
                    WidgetPreviewButton(R.drawable.ic_widget_next, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false, small = true, iconOnly = true)
                    if (showShuffle) {
                        WidgetPreviewButton(R.drawable.ic_widget_shuffle, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false, small = true, iconOnly = true)
                    } else Spacer(Modifier.width(36.dp))
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    materialYou: Boolean,
    glassOpacity: Float,
    glassBlurDp: Float,
    materialOpacity: Float,
    materialTint: Float,
    materialTone: Float,
    showQueue: Boolean,
    showLike: Boolean,
    showShuffle: Boolean,
    canvasBg: Boolean,
    animatedBg: Boolean,
    height: androidx.compose.ui.unit.Dp,
) {
    // Fork v12.3.2: the sample must represent the real widget.
    // Same structure as widget_media_wide: full-bleed cover, the
    // bottom panel fading in continuously (same formulas as
    // MediaWidget.styledArt), title/artist left, the widget's own
    // prev/play/next glyphs in baked-style discs right, queue
    // lines and like/shuffle only when their switches are on.
    // Fork v12.3.2: the sample is the real widget with the song
    // currently in BitChord — snapshot polled every second so
    // title, cover, queue and progress are his actual ones.
    val previewContext = LocalContext.current
    var snapshot by remember { mutableStateOf(MediaWidgetSnapshot.load(previewContext)) }
    LaunchedEffect(Unit) {
        while (true) {
            snapshot = MediaWidgetSnapshot.load(previewContext)
            kotlinx.coroutines.delay(1000L)
        }
    }
    val panelHeight = 60.dp +
        (if (showQueue) 52.dp else 0.dp) +
        (if (showLike || showShuffle) 44.dp else 0.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .then(
                if (materialYou) Modifier else Modifier.border(
                    1.dp,
Color.White.copy(alpha = 0.6f),
                    RoundedCornerShape(24.dp),
                ),
            ),
    ) {
        // Full-bleed cover: the current song's artwork, exactly
        // as the home-screen widget draws it.
        GlassPreviewScene(Modifier.fillMaxSize())
        snapshot.artworkUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (canvasBg || animatedBg) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(
                        if (canvasBg) R.string.widget_canvas_bg
                        else R.string.widget_animated_art_bg,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
        // The panel: continuous fade, no square, no seam line —
        // exactly the styledArt recipe.
        val fadeHeight = panelHeight + 44.dp
        val panelBrush = if (materialYou) {
            val base = (34 + materialTone * 96)
            val rC = (base * (1f - materialTint * 0.25f)).toInt().coerceIn(0, 255)
            val gC = (base * 0.82f).toInt().coerceIn(0, 255)
            val bC = (base * (1.1f + materialTint * 0.45f)).toInt().coerceIn(0, 255)
            val alpha = (0.55f + materialOpacity * 0.45f).coerceIn(0f, 1f)
            Brush.verticalGradient(
                0f to Color(rC, gC, bC, 0),
                0.55f to Color(rC, gC, bC, (alpha * 128).toInt()),
                1f to Color(rC, gC, bC, (alpha * 255).toInt()),
            )
        } else {
            val wash = (glassOpacity * 0.42f + (glassBlurDp - 8f) / 24f * 0.50f).coerceIn(0f, 1f)
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0f),
                0.45f to Color.White.copy(alpha = wash),
                1f to Color(10, 10, 16, (wash * 85).toInt()),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(fadeHeight)
                .background(panelBrush),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(panelHeight)
                .padding(start = 14.dp, end = 4.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (snapshot.hasTrack) snapshot.title else "BitChord +",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = if (snapshot.hasTrack) snapshot.artist
                        else stringResource(R.string.glass_preview),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
                WidgetPreviewButton(R.drawable.ic_widget_previous, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false)
                WidgetPreviewButton(if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = true)
                WidgetPreviewButton(R.drawable.ic_widget_next, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false)
            }
            // Live progress, same bar as the real widget.
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier.fillMaxWidth().padding(end = 10.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    Modifier.fillMaxWidth(snapshot.liveProgress()).height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White),
                )
            }
            if (showQueue) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.widget_next_up, snapshot.nextTitle.ifBlank { "BitChord +" }),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 10.dp),
                )
                Text(
                    text = snapshot.afterTitle.ifBlank { "BitChord +" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 10.dp, top = 3.dp),
                )
            }
            if (showLike || showShuffle) {
                Row(
                    Modifier.fillMaxWidth().padding(end = 6.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    // Fork: like/shuffle icon only, no round button —
                    // the sample matches the real widget.
                    if (showLike) {
                        WidgetPreviewButton(R.drawable.ic_widget_star, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false, small = true, iconOnly = true)
                    }
                    if (showShuffle) {
                        WidgetPreviewButton(R.drawable.ic_widget_shuffle, materialYou, glassOpacity, materialOpacity, materialTint, materialTone, play = false, small = true, iconOnly = true)
                    }
                }
            }
        }
    }
}

/** One baked widget disc, same recipe as MediaWidget.bakedButton. */
@Composable
private fun WidgetPreviewButton(
    iconRes: Int,
    materialYou: Boolean,
    glassOpacity: Float,
    materialOpacity: Float,
    materialTint: Float,
    materialTone: Float,
    play: Boolean,
    small: Boolean = false,
    iconOnly: Boolean = false,
) {
    val size = if (small) 36.dp else 44.dp
    val fill = if (materialYou) {
        val base = if (play) 245 else (70 + materialTone * 110 + materialTint * 40).toInt().coerceIn(0, 255)
        Color(base, base, (base + 12).coerceAtMost(255),
            ((0.35f + 0.65f * materialOpacity) * 255).toInt().coerceIn(0, 255))
    } else {
        Color.White.copy(alpha = glassOpacity.coerceIn(0f, 1f))
    }
    Box(
        Modifier.size(size).then(
            if (iconOnly) Modifier
            else Modifier.clip(CircleShape).background(fill).then(
                if (materialYou) Modifier
                else Modifier.border(
                    0.8.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.75f),
                            Color.White.copy(alpha = 0.15f),
                            Color.White.copy(alpha = 0.60f),
                        ),
                    ),
                    CircleShape,
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                if (materialYou && play) Color(32, 24, 44) else Color.White,
            ),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

/**
 * Fork v9: the glass sample, rebuilt so both sliders read at a glance.
 *
 * A vivid backdrop — gradient, soft colour orbs, a big note and lines of
 * text — sits behind a miniature nav bar. The bar is the same recipe as the
 * real glass: a blurred copy of exactly what is behind it (aligned by
 * offsetting the duplicate backdrop), the theme tint at [opacity] alpha,
 * a hairline rim and a top highlight. Dragging transparency fades the tint;
 * dragging frost blurs the copy. Settings-only, one small surface.
 */
@Composable
private fun GlassPreview(opacity: Float, blurDp: Float, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val tint = if (dark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val content = if (dark) Color.White else Color.Black
    val barHeight = 58.dp
    val barInset = 22.dp
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(138.dp)
            .clip(RoundedCornerShape(22.dp)),
    ) {
        val sceneWidth = maxWidth
        val sceneHeight = maxHeight
        GlassPreviewScene(Modifier.fillMaxSize())
        // The miniature bar, centred low like the real one floats.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = barInset, end = barInset, bottom = 16.dp)
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(29.dp)),
        ) {
            // Blurred copy of the backdrop, shifted so it lines up with the
            // scene behind the bar: this is the frost slider, live.
            Box(
                Modifier
                    .offset(x = -barInset, y = -(sceneHeight - 16.dp - barHeight))
                    .size(sceneWidth, sceneHeight)
                    .blur(blurDp.dp),
            ) {
                GlassPreviewScene(Modifier.fillMaxSize())
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = opacity)),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                            endY = 90f,
                        ),
                    )
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.12f),
                            ),
                        ),
                        RoundedCornerShape(29.dp),
                    ),
            )
            Row(
                Modifier.fillMaxSize().padding(horizontal = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(SfIcons.MusicNote, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
                Text(
                    text = stringResource(R.string.liquid_glass),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                )
                Icon(SfIcons.Person, contentDescription = null, tint = content.copy(alpha = 0.75f), modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** The colourful scene behind the glass sample: gradient, orbs, note, text. */
@Composable
private fun GlassPreviewScene(modifier: Modifier = Modifier) {
    Box(
        modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF6D3BD1), Color(0xFF2563EB), Color(0xFF0EA5A4), Color(0xFF22C55E)),
            ),
        ),
    ) {
        Box(
            Modifier.offset(x = (-30).dp, y = (-46).dp).size(150.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF7AC6).copy(alpha = 0.55f)),
        )
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 36.dp, y = (-30).dp).size(130.dp)
                .clip(CircleShape)
                .background(Color(0xFFFFC24B).copy(alpha = 0.60f)),
        )
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = 52.dp, y = 42.dp).size(110.dp)
                .clip(CircleShape)
                .background(Color(0xFF38BDF8).copy(alpha = 0.55f)),
        )
        Icon(
            SfIcons.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.30f),
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-14).dp, y = (-16).dp).size(92.dp),
        )
        Column(
            Modifier.padding(start = 20.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = stringResource(R.string.liquid_glass),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = stringResource(R.string.glass_preview),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(5) { i ->
                    Box(
                        Modifier.height(7.dp).width((34 - i * 4).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.75f - i * 0.11f)),
                    )
                }
            }
        }
    }
}

/** Fork v11: the icon each lock-slot option wears in the picker. */
private fun lockShortcutIcon(
    action: LockShortcut,
    likeHeart: Boolean = false,
    castGoogle: Boolean = false,
): androidx.compose.ui.graphics.vector.ImageVector = when (action) {
    LockShortcut.NONE -> Icons.Rounded.Block
    LockShortcut.LIKE -> if (likeHeart) Icons.Rounded.Favorite else Icons.Rounded.Star
    LockShortcut.SHUFFLE -> Icons.Rounded.Shuffle
    LockShortcut.REPEAT -> Icons.Rounded.Repeat
    LockShortcut.LYRICS -> Icons.Rounded.Lyrics
    // Fork: the mic with the cable, same as everywhere else.
    LockShortcut.KARAOKE -> SfIcons.MusicMicrophone
    LockShortcut.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    LockShortcut.OPEN_APP -> Icons.Rounded.OpenInNew
    LockShortcut.SLEEP_TIMER -> Icons.Rounded.Bedtime
    LockShortcut.QUEUE -> Icons.Rounded.QueueMusic
    LockShortcut.NOW_PLAYING -> Icons.Rounded.GraphicEq
    LockShortcut.CUSTOM_APP -> Icons.Rounded.Apps
    LockShortcut.CAST -> if (castGoogle) Icons.Rounded.Cast else BitChordIcons.AirPlay
}


/**
 * Fork v11.1: launcher icons are adaptive-icon XML, which
 * painterResource cannot load (it only accepts vector XML and raster
 * assets, and throws on adaptive icons — that crash closed Settings
 * on entry in v11). Rasterise the drawable ourselves, guarded: if
 * anything fails the caller draws a plain placeholder instead.
 */
@Composable
private fun rememberLauncherIconBitmap(
    res: Int,
): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(res) {
        runCatching {
            val drawable = androidx.appcompat.content.res.AppCompatResources
                .getDrawable(context, res) ?: return@runCatching null
            val size = 192
            val bitmap = android.graphics.Bitmap.createBitmap(
                size, size, android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}

/** Fork v11: pick any installed app for a lock slot, searchable. */
@Composable
private fun AppChooserDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps = remember {
        runCatching {
            val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            context.packageManager
                .queryIntentActivities(intent, 0)
                .map {
                    it.activityInfo.packageName to
                        runCatching {
                            it.loadLabel(context.packageManager).toString()
                        }.getOrDefault(it.activityInfo.packageName)
                }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }.getOrDefault(emptyList())
    }
    val shown = apps.filter { it.second.contains(query, ignoreCase = true) }
    GlassMenuDialog(
        title = stringResource(R.string.lock_choose_app),
        onDismiss = onDismiss,
    ) {
            Column {
                PillTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.lock_search_apps),
                )
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                ) {
                    shown.forEach { (packageName, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(packageName) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val icon = com.music.bitchord.ui.lockscreen
                                .rememberAppIconBitmap(packageName)
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(36.dp).clip(CircleShape),
                                )
                            } else {
                                Spacer(Modifier.size(36.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
    }
}

/**
 * Fork v11.5: the lock-shortcut pickers wear the original BitChord
 * glass menu — same frosted panel, corners and type as the app's
 * contextual menus — instead of a stock Material dialog, so the
 * fork's settings read as part of the app.
 */
@Composable
private fun GlassMenuDialog(
    title: String,
    onDismiss: () -> Unit,
    showCancel: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Fork: every settings menu in the original iOS alert style —
    // centred title, hairlines, stacked blue actions — exactly like
    // the base app's alerts, not a Material dialog.
    IosAlertDialog(onDismiss = onDismiss) {
        IosAlertHeader(title = title)
        Column(Modifier.padding(horizontal = 16.dp)) {
            content()
        }
        if (showCancel) {
            IosAlertButton(
                label = stringResource(R.string.cancel),
                onClick = onDismiss,
            )
        }
    }
}
