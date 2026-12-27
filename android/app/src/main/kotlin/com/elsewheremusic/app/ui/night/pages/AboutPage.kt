package com.elsewheremusic.app.ui.night.pages

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Composable
fun AboutPage(
  isDarkAtmosphere: Boolean,
  onToggleAtmosphere: () -> Unit,
  onStartTour: () -> Unit,
  onClose: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val context = LocalContext.current
  Box(
    Modifier.fillMaxSize().background(colors.ink),
    contentAlignment = Alignment.TopCenter,
  ) {
  Column(
    Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    PageHeader("How it works", onClose)
    Text("Live radio from someone else’s now.", style = MaterialTheme.typography.headlineMedium, color = colors.bone)
    Text("Pick a station in the Hall or browse by country in the Atlas. Listen for a minute to stamp your passport.",
      style = MaterialTheme.typography.bodyLarge, color = colors.bone)
    Text("At the Desk, keep a station, send a ticket to a friend, or ask the Keeper about the place.",
      style = MaterialTheme.typography.bodyLarge, color = colors.bone)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.weight(1f).heightIn(min = 48.dp).background(colors.hide)
        .clickable(role = Role.Button, onClick = onStartTour).padding(8.dp), contentAlignment = Alignment.Center) {
        Text("Show me around", style = MaterialTheme.typography.titleSmall, color = colors.foilText)
      }
      Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onToggleAtmosphere),
        contentAlignment = Alignment.Center) {
        Text(if (isDarkAtmosphere) "Day edition" else "Night edition", style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
      }
    }
    Text("Radio is always free.", style = MaterialTheme.typography.bodyMedium, color = colors.dust)
    Column {
      listOf(
        "Mirai Seasons Group LLC" to "https://miraiseasonsgroup.com/",
        "Privacy" to "https://miraiseasonsgroup.com/privacy/",
        "Terms" to "https://miraiseasonsgroup.com/terms/",
      ).forEach { (label, url) ->
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) {
          try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
          } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.about_link_unavailable, Toast.LENGTH_SHORT).show()
          }
        }, contentAlignment = Alignment.CenterStart) {
          Text("$label ↗", style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
        }
      }
    }
  }
  }
}
