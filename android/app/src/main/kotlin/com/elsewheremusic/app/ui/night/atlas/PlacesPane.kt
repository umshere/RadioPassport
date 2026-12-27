package com.elsewheremusic.app.ui.night.atlas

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalMorphOriginReporter
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.MorphOrigin
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.normalizedMorphPivot
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant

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
  var region by rememberSaveable { mutableStateOf(PopularChip) }
  val searching = query.isNotBlank()
  // Popular and the regions read by station count, busiest first. Only "All" keeps the A-to-Z continent sections.
  val flat = remember(filtered, region, searching) {
    val byCount = compareByDescending<CountryItem> { it.stationcount }.thenBy { it.shortName() }
    when {
      searching -> filtered.sortedWith(byCount)
      region == PopularChip -> filtered.sortedWith(byCount).take(24)
      region == AllChip -> emptyList()
      else -> filtered.filter { regionOf(it.isoCode) == region }.sortedWith(byCount)
    }
  }
  val sections = remember(filtered, region, searching) {
    if (!searching && region == AllChip) groupPlaces(filtered) else emptyList()
  }

  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().imePadding(),
      contentPadding = PaddingValues(bottom = 28.dp),
    ) {
    item(key = "search", contentType = "search") {
      RegisterSearch(query = query, onQueryChange = { query = it })
    }
    item(key = "regions", contentType = "chips") {
      Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        RegionChips.forEach { chip ->
          AtlasChip(chip, selected = !searching && region == chip, onClick = { region = chip; query = "" })
        }
      }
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
              message = "No countries match this search.",
            )
          }
        } else {
          items(
            items = flat,
            key = { country -> "f-${country.isoCode}-${country.name}" },
            contentType = { "country" },
          ) { country ->
            CountryRegisterRow(
              country = country,
              onOpen = {
                val catalogName = country.name.trim()
                if (catalogName.isNotEmpty()) onSelectCountry(catalogName)
              },
            )
          }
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
}

private const val PopularChip = "Popular"
private const val AllChip = "All"
private val RegionChips = listOf(PopularChip, "Europe", "Americas", "Asia and the Gulf", "Africa", "Oceania", AllChip)

private fun regionOf(isoCode: String): String? = when (continentOf(isoCode)) {
  "Europe" -> "Europe"
  "North America", "South America" -> "Americas"
  "Asia" -> "Asia and the Gulf"
  "Africa" -> "Africa"
  "Australia" -> "Oceania"
  else -> null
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
    SectionLabel(title, Modifier.weight(1f).semantics { heading() })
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
private fun CountryRegisterRow(country: CountryItem, onOpen: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val cue = remember(country.isoCode, now.epochSecond / 60L) { countryHourCue(country.isoCode, now) }
  val name = country.shortName()
  val count = stationCountLabel(country.stationcount)
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScaleState(interaction)
  val reportMorphOrigin = LocalMorphOriginReporter.current
  val originHolder = remember { object { var origin = MorphOrigin() } }
  Column(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .onGloballyPositioned { coords ->
          val rootSize = coords.findRootCoordinates().size
          val bounds = coords.boundsInRoot()
          originHolder.origin = normalizedMorphPivot(
            bounds.center.x,
            bounds.center.y,
            rootSize.width.toFloat(),
            rootSize.height.toFloat(),
          )
        }
        .pressScale(scale)
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClickLabel = "Show stations",
          onClick = {
            reportMorphOrigin?.invoke(originHolder.origin)
            onOpen()
          },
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
          onClick(label = "Show stations") {
            reportMorphOrigin?.invoke(originHolder.origin)
            onOpen()
            true
          }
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
      }
      Text(
        text = count,
        modifier = Modifier.padding(start = 8.dp),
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
