package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import java.time.Instant
import kotlin.math.sqrt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlacesPane(
  countries: List<CountryItem>,
  isLoading: Boolean,
  errorMessage: String?,
  onSelectCountry: (String) -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var query by rememberSaveable { mutableStateOf("") }
  val filtered = remember(countries, query) {
    val needle = query.trim()
    if (needle.isEmpty()) {
      countries
    } else {
      countries.filter { country ->
        country.shortName().contains(needle, ignoreCase = true) ||
          country.name.contains(needle, ignoreCase = true) ||
          country.isoCode.contains(needle, ignoreCase = true)
      }
    }
  }
  val sections = remember(filtered) { groupPlaces(filtered) }
  val peak = remember(filtered) { filtered.maxOfOrNull { it.stationcount.coerceAtLeast(0) } ?: 0 }

  LazyColumn(
    modifier = modifier.fillMaxSize().imePadding(),
    contentPadding = PaddingValues(bottom = 28.dp),
  ) {
    item(key = "search", contentType = "search") {
      RegisterSearch(query = query, onQueryChange = { query = it })
    }
    when {
      countries.isEmpty() && isLoading -> {
        item(key = "loading", contentType = "loading") { RegisterSkeleton(rows = 8, plate = false) }
      }
      countries.isEmpty() -> {
        item(key = "empty", contentType = "message") {
          AtlasMessage(
            message = errorMessage ?: "No countries in this register.",
            actionLabel = "Try again",
            onAction = onRetry,
            kicker = "Register",
          )
        }
      }
      else -> {
        if (!errorMessage.isNullOrBlank()) {
          item(key = "error", contentType = "message") {
            AtlasMessage(message = errorMessage, actionLabel = "Try again", onAction = onRetry)
          }
        }
        if (filtered.isEmpty()) {
          item(key = "no-match", contentType = "message") {
            AtlasMessage(
              message = "No country by that name in this register yet.",
              kicker = "No match",
            )
          }
        } else {
          sections.forEach { section ->
            stickyHeader(key = "head-${section.key}", contentType = "heading") {
              PlaceHeading(section.title, section.countries.size)
            }
            items(
              items = section.countries,
              key = { country -> "${country.isoCode}-${country.name}" },
              contentType = { "country" },
            ) { country ->
              CountryRegisterRow(
                country = country,
                peak = peak,
                onOpen = {
                  val catalogName = country.name.trim()
                  if (catalogName.isNotEmpty()) onSelectCountry(catalogName)
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlaceHeading(title: String, count: Int) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier
      .fillMaxWidth()
      .background(colors.ink)
      .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom,
  ) {
    Column(Modifier.weight(1f)) {
      Box(Modifier.size(width = 22.dp, height = 1.dp).background(colors.foil))
      SectionLabel(
        title,
        Modifier
          .padding(top = 6.dp)
          .semantics { heading() },
      )
    }
    Text(
      text = stationCountNumber(count),
      color = colors.dust,
      style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
      ),
      modifier = Modifier.padding(start = 12.dp).semantics {
        contentDescription = if (count == 1) "1 country" else "$count countries"
      },
    )
  }
}

@Composable
private fun CountryRegisterRow(country: CountryItem, peak: Int, onOpen: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val cue = remember(country.isoCode, now.epochSecond / 60L) { countryHourCue(country.isoCode, now) }
  val name = country.shortName()
  val count = stationCountLabel(country.stationcount)
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScaleState(interaction)
  val hourTint = cue?.let { colors.hourColor(it.bucket) }
  Column(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .pressScale(scale)
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClickLabel = "Show stations",
          onClick = onOpen,
        )
        .clearAndSetSemantics {
          role = Role.Button
          contentDescription = buildString {
            append(name)
            append(", ")
            append(count)
            if (cue != null) {
              append(", ")
              append(cue.bucket.word)
              if (!cue.wholeCountry) append(" in part of the country")
            }
          }
          onClick(label = "Show stations") { onOpen(); true }
        }
        .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(Modifier.size(width = 34.dp, height = 24.dp), contentAlignment = Alignment.Center) {
        CountryFlag(country.isoCode)
      }
      Column(
        Modifier
          .weight(1f)
          .padding(start = 14.dp, end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = name,
          color = colors.bone,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (cue != null && hourTint != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Canvas(Modifier.size(8.dp)) { drawCircle(hourTint) }
            Text(
              text = cue.bucket.word,
              color = hourTint,
              style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = NewsreaderFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 14.sp,
                lineHeight = 16.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        // Square root keeps a small country visible beside the busiest one. The number is exact.
        CountBar(
          share = sqrt(countShare(country.stationcount, peak)),
          tint = hourTint ?: colors.dust,
        )
      }
      Text(
        text = stationCountNumber(country.stationcount),
        modifier = Modifier.width(72.dp),
        color = colors.dust,
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodySmall.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          letterSpacing = 0.sp,
          fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
        overflow = TextOverflow.Clip,
      )
      Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = colors.dust,
        modifier = Modifier
          .padding(start = 2.dp)
          .size(18.dp),
      )
    }
    RegisterDivider()
  }
}
