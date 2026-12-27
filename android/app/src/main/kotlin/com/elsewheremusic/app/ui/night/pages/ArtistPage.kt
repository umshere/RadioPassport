package com.elsewheremusic.app.ui.night.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.HorizontalDivider
import coil.compose.SubcomposeAsyncImage
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.artistGroupLabel
import com.elsewheremusic.app.data.tagGenreSlug
import com.elsewheremusic.app.ui.night.CollapsingHeaderState
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.collapsingLayoutHeight
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.paperMuted
import com.elsewheremusic.app.ui.night.rememberCollapsingHeaderState
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

private const val BASE_URL = "https://elsewheremusic.com"

@Composable
fun ArtistPage(
  artistId: String,
  artistPage: ArtistPageResponse?,
  isLoading: Boolean,
  errorMessage: String?,
  roomState: RoomState,
  keptIds: Set<String>,
  onClose: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onTogglePlayPause: () -> Unit,
  onToggleKeep: (Station) -> Unit,
  onOpenGenre: (String) -> Unit,
  onSelectArtist: (String) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val bodyArrival = remember(artistId, reduced) { Animatable(if (reduced) 1f else 0f) }
  LaunchedEffect(artistId, reduced) {
    if (!reduced) {
      bodyArrival.snapTo(0f)
      bodyArrival.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 320f))
    }
  }
  val seed = remember(artistId) { ARTIST_CHIPS.firstOrNull { it.id == artistId } }
  val label = artistPage?.route?.label?.takeIf(String::isNotBlank) ?: seed?.label ?: artistId
  val groupName = artistGroupLabel(artistPage?.route?.group?.takeIf(String::isNotBlank) ?: seed?.group.orEmpty())
  val station = artistPage?.route?.stops?.firstOrNull()?.station?.takeIf { it.uuid.isNotBlank() } ?: seed?.station
  val isOurs = station != null && roomState.station?.uuid == station.uuid
  val playing = isOurs && roomState.signal in setOf(SignalState.LIVE, SignalState.BUFFERING)
  val kept = station != null && station.uuid in keptIds
  val photo = (artistPage?.photo?.large ?: artistPage?.photo?.small ?: seed?.photoPath)?.let {
    if (it.startsWith("http")) it else "$BASE_URL$it"
  }
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val heroHeight = paneHeroHeight(maxWidth, maxHeight)
    val collapseState = rememberCollapsingHeaderState(expandedHeight = heroHeight, collapsedHeight = 56.dp)
    Column(
      Modifier.widthIn(max = 760.dp).fillMaxSize().nestedScroll(collapseState.connection),
    ) {
      CollapsingPageHero(
        title = label,
        eyebrow = groupName.takeIf(String::isNotBlank),
        onClose = onClose,
        state = collapseState,
        media = {
          if (photo != null) {
            SubcomposeAsyncImage(
              model = photo, contentDescription = "Photo of $label", contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(), error = {
                val backup = (artistPage?.photo?.small ?: seed?.photoPath)?.let { if (it.startsWith("http")) it else "$BASE_URL$it" }
                if (backup != null && backup != photo) {
                  SubcomposeAsyncImage(model = backup, contentDescription = "Photo of $label", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(), error = { Box(Modifier.fillMaxSize().background(colors.hide), contentAlignment = Alignment.Center) { ArtistInitial(label) } })
                } else Box(Modifier.fillMaxSize().background(colors.hide), contentAlignment = Alignment.Center) { ArtistInitial(label) }
              },
            )
          } else Box(Modifier.fillMaxSize().background(colors.hide), contentAlignment = Alignment.Center) { ArtistInitial(label) }
        },
        collapsedAction = {
          if (station != null) {
            CompactHeroAction(
              label = if (playing) "Pause" else "Listen live",
              onClick = { if (isOurs) onTogglePlayPause() else onTuneStation(station) },
            )
          }
        },
      )
      Column(
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .graphicsLayer {
            val a = bodyArrival.value
            alpha = 0.70f + 0.30f * a
            translationY = (1f - a) * 14.dp.toPx()
          }
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
    if (station != null) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          station.name,
          style = MaterialTheme.typography.titleMedium,
          color = colors.bone,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          CountryFlag(station.countryCode)
          Text(station.placeLabel, style = MaterialTheme.typography.bodySmall, color = colors.dust)
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(Modifier.weight(1f).heightIn(min = 48.dp).background(colors.lacquer)
            .clickable(role = Role.Button) { if (isOurs) onTogglePlayPause() else onTuneStation(station) },
            contentAlignment = Alignment.Center) {
            Text(if (playing) "Pause" else "Listen live", style = MaterialTheme.typography.titleSmall, color = colors.onLacquer)
          }
          Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onToggleKeep(station) }
            .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(if (kept) "Kept" else "Keep", style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
          }
        }
      }
      if (isOurs && roomState.signal == SignalState.LIVE && !roomState.nowPlayingTitle.isNullOrBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          SectionLabel("ON AIR NOW", color = colors.ether)
          Text(roomState.nowPlayingTitle, style = MaterialTheme.typography.bodyMedium, color = colors.bone)
        }
      }
    } else if (!isLoading) {
      EmptyNote("Dedicated station unavailable.")
    }
    val related = artistPage?.sound.orEmpty()
    if (related.isNotEmpty()) {
      Column {
        SectionLabel(listOfNotNull(groupName.takeIf(String::isNotBlank), "Live now · ${related.size}").joinToString(" · "))
        related.forEach { st ->
          val active = roomState.station?.uuid == st.uuid
          val pauses = active && roomState.signal in setOf(SignalState.LIVE, SignalState.BUFFERING)
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 64.dp)
              .clickable(role = Role.Button, onClickLabel = if (pauses) "Pause station" else "Tune to station") {
                if (active) onTogglePlayPause() else onTuneStation(st)
              }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
              StationPlate(st, 40.dp)
              Column(Modifier.weight(1f)) {
                Text(st.name, style = MaterialTheme.typography.titleSmall, color = colors.bone)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  CountryFlag(st.countryCode)
                  Text(st.placeLabel, style = MaterialTheme.typography.bodySmall, color = colors.dust)
                }
              }
              if (pauses) SectionLabel("Pause")
            }
            IconButton(onClick = { onToggleKeep(st) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Filled.Bookmark,
                if (st.uuid in keptIds) "Remove ${st.name} from kept stations" else "Keep ${st.name}",
                tint = if (st.uuid in keptIds) colors.foilText else colors.dust)
            }
          }
        }
      }
    } else if (artistPage != null) EmptyNote("No related stations listed.")
    val tags = station?.resolvedTags.orEmpty().filterNot { it.equals("exclusive", true) }.take(6)
    if (tags.isNotEmpty()) {
      Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        tags.forEach { tag ->
          val slug = tagGenreSlug(tag)
          if (slug == null) Text(tag, style = MaterialTheme.typography.bodySmall, color = colors.dust)
          else Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Button) { onOpenGenre(slug) }, contentAlignment = Alignment.Center) {
            Text("$tag ↗", style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
          }
        }
      }
    }
    val cards = artistPage?.notebook?.cards.orEmpty()
    if (cards.isNotEmpty()) {
      Column(Modifier.fillMaxWidth().background(colors.passportPaper).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Keeper’s notebook", color = colors.paperMuted)
        cards.forEach { Text(it, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp, lineHeight = 23.sp), color = colors.passportInk0) }
        Text("Wikipedia · CC BY-SA 4.0", style = MaterialTheme.typography.bodySmall, color = colors.passportInk2)
      }
    } else if (artistPage == null) {
      if (!errorMessage.isNullOrBlank()) EmptyNote(errorMessage)
      else if (isLoading) EmptyNote("Loading artist…")
    }
    artistPage?.others?.forEach { other ->
      Text(other.label, Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = Role.Button, onClickLabel = "Open artist") { onSelectArtist(other.id) }.padding(vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
    }
    artistPage?.photo?.let { p ->
      val credit = listOfNotNull(p.author, p.license).filter(String::isNotBlank).joinToString(" · ")
      if (credit.isNotEmpty()) Text("Photo · $credit", style = MaterialTheme.typography.bodySmall, color = colors.dust)
    }
      }
    }
  }
}

internal fun paneHeroHeight(paneWidth: Dp, paneHeight: Dp): Dp = when {
  paneHeight < PaneShortHeightThreshold -> 220.dp
  paneWidth >= PaneWideWidthThreshold -> 300.dp
  else -> 380.dp
}

private val PaneShortHeightThreshold = 560.dp
private val PaneWideWidthThreshold = 640.dp

@Composable
private fun ArtistInitial(label: String) {
  Text(label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "·",
    style = MaterialTheme.typography.headlineMedium, color = LocalElsewhereColors.current.foilText)
}

@Composable
internal fun PageHeader(title: String, onClose: () -> Unit, art: @Composable () -> Unit = {}) {
  val colors = LocalElsewhereColors.current
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
      Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close page", tint = colors.bone)
    }
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = colors.bone)
    art()
  }
}

@Composable
internal fun EmptyNote(text: String) {
  Text(text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium,
    color = LocalElsewhereColors.current.dust)
}

@Composable
internal fun CompactHeroAction(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .heightIn(min = 36.dp)
      .background(colors.lacquer)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = colors.onLacquer,
      maxLines = 1,
    )
  }
}

/** Collapsing full-bleed hero that shrinks on scroll into a pinned 56dp bar with Back, Title, and primary action. */
@Composable
internal fun CollapsingPageHero(
  title: String,
  eyebrow: String?,
  onClose: () -> Unit,
  state: CollapsingHeaderState,
  media: @Composable () -> Unit,
  expandedAction: @Composable () -> Unit = {},
  collapsedAction: @Composable () -> Unit = {},
) {
  val colors = LocalElsewhereColors.current
  val reducedMotion = LocalReducedMotion.current
  Box(
    Modifier
      .fillMaxWidth()
      .collapsingLayoutHeight { state.currentHeightPx }
      .clipToBounds(),
  ) {
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer {
          val p = state.progress
          alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
          if (!reducedMotion) {
            val s = 1f + 0.06f * p
            scaleX = s
            scaleY = s
            translationY = -size.height * 0.12f * p
          }
        },
    ) {
      media()
      Box(
        Modifier.fillMaxSize().background(
          Brush.verticalGradient(
            0f to colors.ink.copy(alpha = 0.55f),
            0.30f to Color.Transparent,
            0.55f to colors.ink.copy(alpha = 0.25f),
            1f to colors.ink.copy(alpha = 0.94f),
          ),
        ),
      )
    }
    Column(
      Modifier
        .align(Alignment.BottomStart)
        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        .graphicsLayer {
          val p = state.progress
          alpha = (1f - p * 1.6f).coerceIn(0f, 1f)
          if (!reducedMotion) {
            translationY = -12.dp.toPx() * p
          }
        },
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!eyebrow.isNullOrBlank()) {
        Text(
          eyebrow.uppercase(java.util.Locale.ROOT),
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 10f),
          ),
          color = colors.bone,
        )
      }
      Text(
        title,
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, lineHeight = 50.sp),
        color = colors.bone,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      expandedAction()
    }
    Box(
      Modifier
        .align(Alignment.TopStart)
        .fillMaxWidth()
        .height(56.dp),
    ) {
      Box(
        Modifier
          .matchParentSize()
          .graphicsLayer { alpha = ((state.progress - 0.45f) / 0.40f).coerceIn(0f, 1f) }
          .background(colors.ink.copy(alpha = 0.98f)),
      ) {
        HorizontalDivider(
          color = colors.rule,
          modifier = Modifier.align(Alignment.BottomStart),
        )
      }
      Row(
        Modifier
          .fillMaxSize()
          .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          Modifier
            .size(48.dp)
            .padding(4.dp)
            .background(colors.ink.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close page", tint = colors.bone)
          }
        }
        Text(
          text = title,
          color = colors.bone,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .graphicsLayer { alpha = ((state.progress - 0.55f) / 0.35f).coerceIn(0f, 1f) },
        )
        Box(
          Modifier.graphicsLayer { alpha = ((state.progress - 0.55f) / 0.35f).coerceIn(0f, 1f) },
        ) {
          collapsedAction()
        }
      }
    }
  }
}

/** A full-bleed celebration of the page's subject: its picture fills the top, the name sits large over it. */
@Composable
internal fun PageHero(
  title: String,
  eyebrow: String?,
  onClose: () -> Unit,
  heroHeight: Dp = 380.dp,
  media: @Composable () -> Unit,
  actions: @Composable () -> Unit = {},
) {
  val colors = LocalElsewhereColors.current
  Box(
    Modifier.fullBleed(16.dp).fillMaxWidth().height(heroHeight),
  ) {
    Box(Modifier.fillMaxSize()) { media() }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
      0f to colors.ink.copy(alpha = 0.55f), 0.30f to Color.Transparent,
      0.55f to colors.ink.copy(alpha = 0.25f), 1f to colors.ink.copy(alpha = 0.94f))))
    IconButton(onClick = onClose, modifier = Modifier.padding(start = 8.dp, top = 8.dp).size(48.dp)) {
      Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close page", tint = colors.bone)
    }
    Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (!eyebrow.isNullOrBlank()) Text(eyebrow.uppercase(java.util.Locale.ROOT),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold,
          shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 10f)), color = colors.bone)
      Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall.copy(fontSize = 52.sp, lineHeight = 54.sp), color = colors.bone)
      actions()
    }
  }
}

private fun Modifier.fullBleed(pad: Dp): Modifier = layout { measurable, constraints ->
  val extra = pad.roundToPx() * 2
  val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
  layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
