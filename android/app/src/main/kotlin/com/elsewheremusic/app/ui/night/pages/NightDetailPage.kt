package com.elsewheremusic.app.ui.night.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.LocalSoundDetailState
import com.elsewheremusic.app.ui.components.AuroraBackdrop
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.atlas.hourBucketFor
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneId
import com.elsewheremusic.app.ui.night.atlas.CountryRegister

internal enum class DetailKind { ARTIST, GENRE, LOCAL_SOUND, COUNTRY }

internal data class NightDetail(val kind: DetailKind, val id: String) {
  val saveKey: String get() = "${kind.name}:$id"
}

internal fun HallUiState.overlayDetail(): NightDetail? = when (activeOverlay) {
  ActiveOverlay.ATLAS -> selectedCountry?.let { NightDetail(DetailKind.COUNTRY, it) }
  ActiveOverlay.ARTIST -> (selectedArtistId ?: artistPage?.route?.id)?.let { NightDetail(DetailKind.ARTIST, it) }
  ActiveOverlay.GENRE -> (selectedGenreSlug ?: genrePage?.genre?.slug)?.let { NightDetail(DetailKind.GENRE, it) }
  ActiveOverlay.LOCAL_SOUND -> localSoundDetail?.sound?.id?.let { NightDetail(DetailKind.LOCAL_SOUND, it) }
  else -> null
}

internal sealed interface DetailContent {
  data class Artist(val response: ArtistPageResponse?, val loading: Boolean, val error: String?) : DetailContent
  data class Genre(val response: GenrePageResponse?, val loading: Boolean, val error: String?) : DetailContent
  data class LocalSound(val detail: LocalSoundDetailState) : DetailContent
  data class Country(
    val stations: List<Station>,
    val languages: List<Pair<String, Int>>,
    val language: String?,
    val regions: List<Pair<String, Int>>,
    val region: String?,
    val loading: Boolean,
    val error: String?,
  ) : DetailContent
}

internal fun HallUiState.detailContent(page: NightDetail): DetailContent? = when (page.kind) {
  DetailKind.ARTIST -> if (selectedArtistId == page.id) {
    DetailContent.Artist(artistPage, isLoadingArtist, artistError)
  } else null
  DetailKind.GENRE -> if (selectedGenreSlug == page.id) {
    DetailContent.Genre(genrePage, isLoadingGenre, genreError)
  } else null
  DetailKind.LOCAL_SOUND -> localSoundDetail?.takeIf { it.sound.id == page.id }?.let { DetailContent.LocalSound(it) }
  DetailKind.COUNTRY -> if (selectedCountry == page.id) {
    DetailContent.Country(
      countryVisibleStations, availableCountryLanguages, selectedLanguage, availableCountryStates,
      selectedState, isLoadingCountry || isLoadingLanguage || isLoadingState, countryError,
    )
  } else null
}

@Composable
internal fun NightDetailPage(
  page: NightDetail,
  content: DetailContent?,
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onClose: () -> Unit,
  onPeek: (Station) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val bucket = hourBucketFor(ZoneId.systemDefault(), LocalNightClock.current ?: Instant.now())
  // Sound and artist pages sit on the room's own aurora, like the Hall, not on flat ink.
  Box(Modifier.fillMaxSize().background(colors.ink)) {
    if (page.kind == DetailKind.LOCAL_SOUND) {
      AuroraBackdrop(
        bucket = bucket,
        isPlaying = roomState.signal == SignalState.LIVE,
        reducedMotion = LocalReducedMotion.current,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (page.kind != DetailKind.COUNTRY) {
      AuroraBackdrop(bucket = bucket, isPlaying = roomState.station != null, reducedMotion = false, modifier = Modifier.fillMaxSize())
    }
    DetailBody(page, content, uiState, roomState, actions, onClose, onPeek)
  }
}

@Composable
private fun DetailBody(
  page: NightDetail,
  content: DetailContent?,
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onClose: () -> Unit,
  onPeek: (Station) -> Unit,
) {
  when (page.kind) {
    DetailKind.ARTIST -> {
      val artist = content as? DetailContent.Artist
      ArtistPage(
        artistId = page.id,
        artistPage = artist?.response,
        isLoading = artist?.loading ?: true,
        errorMessage = artist?.error,
        roomState = roomState,
        keptIds = uiState.keptIds,
        onClose = onClose,
        onTuneStation = { station ->
          val stop = artist?.response?.route?.stops?.firstOrNull()?.station
          actions.onTuneFrom(station, listOfNotNull(stop) + artist?.response?.sound.orEmpty())
        },
        onTogglePlayPause = actions.onTogglePlayPause,
        onToggleKeep = actions.onToggleKeep,
        onOpenGenre = actions.onOpenGenre,
        onSelectArtist = actions.onOpenArtist,
      )
    }
    DetailKind.GENRE -> {
      val genre = content as? DetailContent.Genre
      GenrePage(
        slug = page.id,
        genrePage = genre?.response,
        isLoading = genre?.loading ?: true,
        errorMessage = genre?.error,
        roomState = roomState,
        onClose = onClose,
        onTuneStation = { actions.onTuneFrom(it, genre?.response?.stations.orEmpty()) },
        onOpenGenre = actions.onOpenGenre,
        onPeek = onPeek,
      )
    }
    DetailKind.LOCAL_SOUND -> {
      val sound = (content as? DetailContent.LocalSound)?.detail ?: return
      LocalSoundDetailOverlay(
        detail = sound,
        keptIds = uiState.keptIds,
        activeId = roomState.station?.uuid,
        onClose = onClose,
        onTune = { actions.onTuneFrom(it, sound.stations.orEmpty()) },
        onPeek = onPeek,
        onOpenSound = actions.onOpenLocalSound,
      )
    }
    DetailKind.COUNTRY -> {
      val country = content as? DetailContent.Country
      CountryRegister(
        countryName = page.id,
        countries = uiState.countries,
        stations = country?.stations.orEmpty(),
        languages = country?.languages.orEmpty(),
        selectedLanguage = country?.language,
        regions = country?.regions.orEmpty(),
        selectedRegion = country?.region,
        isLoading = country?.loading ?: true,
        errorMessage = country?.error,
        keptIds = uiState.keptIds,
        playingId = roomState.station?.uuid,
        isLive = roomState.signal == SignalState.LIVE,
        onBack = onClose,
        onSelectLanguage = actions.onSelectCountryLanguage,
        onSelectRegion = actions.onSelectCountryState,
        onTune = { actions.onTuneFrom(it, country?.stations.orEmpty()) },
        onPeek = onPeek,
        onRetry = { actions.onSelectCountry(page.id) },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
