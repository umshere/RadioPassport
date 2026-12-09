package com.elsewheremusic.app.ui.night.atlas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.LocalRoomGestures
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.ReportRoomGesture
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.predictiveTravel
import com.elsewheremusic.app.ui.night.rememberPredictiveTravel
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import kotlinx.coroutines.launch
import java.util.Locale

private val AtlasTabs = listOf("Places", "Sounds", "Artists")

/** Reads pager scroll in this leaf so the Atlas screen does not recompose on every fling edge. */
@Composable
private fun AtlasPagerMotion(pagerState: PagerState) {
  ReportRoomGesture(pagerState.isScrollInProgress)
}

@Composable
fun AtlasScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val pagerState = rememberPagerState(pageCount = { AtlasTabs.size })
  val scope = rememberCoroutineScope()
  val country = uiState.selectedCountry
  val snapSpec: AnimationSpec<Float> = if (reduced) snap() else tween(420, easing = SettleEasing)
  val fling = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = snapSpec)
  val liveCountry = country?.let { name ->
    OpenCountry(
      name = name,
      stations = uiState.countryVisibleStations,
      languages = uiState.availableCountryLanguages,
      selectedLanguage = uiState.selectedLanguage,
      regions = uiState.availableCountryStates,
      selectedRegion = uiState.selectedState,
      isLoading = uiState.isLoadingCountry || uiState.isLoadingLanguage || uiState.isLoadingState,
      errorMessage = uiState.countryError,
    )
  }
  var retainedCountry by remember { mutableStateOf<OpenCountry?>(null) }
  // Stays set through the dismiss so the exit spec does not flip back to a slide.
  var gestureDismiss by remember { mutableStateOf(false) }
  var countryWasOpen by remember { mutableStateOf(false) }
  SideEffect {
    if (liveCountry != null) retainedCountry = liveCountry
    val open = country != null
    if (open && !countryWasOpen) gestureDismiss = false
    countryWasOpen = open
  }
  val shownCountry = liveCountry ?: retainedCountry
  val countryTravel = rememberPredictiveTravel(
    enabled = country != null && !reduced,
    gestures = LocalRoomGestures.current,
  ) {
    gestureDismiss = true
    actions.onSelectCountry(null)
  }
  BackHandler(enabled = country != null && reduced) {
    actions.onSelectCountry(null)
  }

  Box(modifier.fillMaxSize()) {
    AtlasPagerMotion(pagerState)
    Column(
      Modifier
        .fillMaxSize()
        .then(if (country != null) Modifier.semantics { hideFromAccessibility() } else Modifier),
    ) {
      AtlasHeader()
      AtlasTabRow(pagerState) { page ->
        scope.launch {
          if (reduced) pagerState.scrollToPage(page) else pagerState.animateScrollToPage(page, animationSpec = snapSpec)
        }
      }
      HorizontalPager(
        state = pagerState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        beyondViewportPageCount = 1,
        flingBehavior = fling,
        userScrollEnabled = country == null,
        key = { it },
      ) { page ->
        when (page) {
          0 -> PlacesPane(
            countries = uiState.countries,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onSelectCountry = { actions.onSelectCountry(it) },
            onRetry = actions.onRefresh,
            modifier = Modifier.fillMaxSize(),
          )
          1 -> SoundsPane(
            genres = uiState.genres,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onOpenGenre = actions.onOpenGenre,
            onRetry = actions.onRefresh,
            modifier = Modifier.fillMaxSize(),
          )
          else -> ArtistsPane(
            playingId = roomState.station?.uuid,
            onOpenArtist = actions.onOpenArtist,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    val enter = if (reduced) EnterTransition.None else slideInHorizontally(tween(400, easing = SettleEasing)) { it }
    val exit = if (reduced || gestureDismiss) {
      ExitTransition.None
    } else {
      slideOutHorizontally(tween(400, easing = SettleEasing)) { it }
    }
    AnimatedVisibility(
      visible = liveCountry != null,
      modifier = Modifier.fillMaxSize().predictiveTravel(countryTravel),
      enter = enter,
      exit = exit,
    ) {
      val open = shownCountry
      if (open != null) {
        CountryRegister(
          countryName = open.name,
          countries = uiState.countries,
          stations = open.stations,
          languages = open.languages,
          selectedLanguage = open.selectedLanguage,
          regions = open.regions,
          selectedRegion = open.selectedRegion,
          isLoading = open.isLoading,
          errorMessage = open.errorMessage,
          keptIds = uiState.keptIds,
          playingId = roomState.station?.uuid,
          isLive = roomState.signal == SignalState.LIVE,
          onBack = { actions.onSelectCountry(null) },
          onSelectLanguage = actions.onSelectCountryLanguage,
          onSelectRegion = actions.onSelectCountryState,
          onTune = actions.onTuneStation,
          onPeek = onPeek,
          onRetry = { actions.onSelectCountry(open.name) },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

private data class OpenCountry(
  val name: String,
  val stations: List<Station>,
  val languages: List<Pair<String, Int>>,
  val selectedLanguage: String?,
  val regions: List<Pair<String, Int>>,
  val selectedRegion: String?,
  val isLoading: Boolean,
  val errorMessage: String?,
)

@Composable
private fun AtlasHeader() {
  val colors = LocalElsewhereColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 16.dp, end = 16.dp, top = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom,
  ) {
    Text(
      text = "Atlas",
      color = colors.bone,
      style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 42.sp),
      modifier = Modifier.semantics { heading() },
    )
    Text(
      text = "PLACES · SOUNDS · ARTISTS",
      color = colors.dust,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = com.elsewheremusic.app.ui.theme.AzeretMonoFamily,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
      ),
      modifier = Modifier.padding(bottom = 8.dp).semantics { hideFromAccessibility() },
    )
  }
}

@Composable
private fun AtlasTabRow(pagerState: PagerState, onSelect: (Int) -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .selectableGroup(),
    ) {
      AtlasTabs.forEachIndexed { index, label ->
        val selected = pagerState.currentPage == index
        Box(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .selectable(
              selected = selected,
              onClick = { onSelect(index) },
              role = Role.Tab,
            ),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            color = if (selected) colors.bone else colors.dust,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
          )
        }
      }
    }
    Box(
      Modifier
        .align(Alignment.BottomStart)
        .fillMaxWidth()
        .height(1.dp)
        .background(colors.rule),
    )
    TabIndicator(pagerState, Modifier.align(Alignment.BottomStart))
  }
}

@Composable
private fun TabIndicator(pagerState: PagerState, modifier: Modifier = Modifier) {
  Box(
    modifier
      .fillMaxWidth(1f / AtlasTabs.size)
      .height(2.dp)
      .graphicsLayer {
        val fraction = pagerState.currentPage + pagerState.currentPageOffsetFraction
        translationX = fraction * size.width
      }
      .background(LocalElsewhereColors.current.foil),
  )
}
