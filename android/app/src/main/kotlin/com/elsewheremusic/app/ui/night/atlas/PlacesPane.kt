package com.elsewheremusic.app.ui.night.atlas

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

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
            message = errorMessage ?: "The register has not arrived.",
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
            AtlasMessage(message = "No country by that name in this register yet.")
          }
        } else {
          items(
            items = filtered,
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

@Composable
private fun CountryRegisterRow(country: CountryItem, onOpen: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val name = country.shortName()
  val count = stationCountLabel(country.stationcount)
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction)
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
        contentDescription = "$name, $count"
        onClick(label = "Show stations") { onOpen(); true }
      }
      .padding(start = 16.dp, end = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(Modifier.size(width = 34.dp, height = 24.dp), contentAlignment = Alignment.Center) {
      CountryFlag(country.isoCode)
    }
    Text(
      text = name,
      modifier = Modifier.weight(1f),
      color = colors.bone,
      style = MaterialTheme.typography.titleMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = count,
      color = colors.dust,
      style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
      ),
      maxLines = 1,
    )
    Icon(
      Icons.AutoMirrored.Outlined.KeyboardArrowRight,
      contentDescription = null,
      tint = colors.dust,
      modifier = Modifier.size(18.dp),
    )
  }
  Box(
    Modifier
      .padding(start = 16.dp)
      .fillMaxWidth()
      .height(1.dp)
      .background(colors.rule),
  )
  }
}
