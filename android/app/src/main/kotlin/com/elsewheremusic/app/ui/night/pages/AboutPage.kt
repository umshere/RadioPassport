package com.elsewheremusic.app.ui.night.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.ui.night.SectionLabel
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
  val where = listOf(
    "Elsewhere" to "The Departures Hall. Pick an hour, an artist, a sound, or search the live board.",
    "Atlas" to "Browse countries and open local departures by place.",
    "Desk" to "What’s on the air now: the city clock, tags and the Keeper’s notebook.",
    "Passport" to "Your stamps: cities where you’ve stayed for sixty seconds, then stations you’ve kept.",
  )
  val steps = listOf(
    "Land" to "Tap Listen live, or pick an hour. I’ll find a live station where it is that hour now.",
    "Listen, and get stamped" to "Stay a minute and I’ll stamp the city in your passport. No streaks, no scores.",
    "Send a ticket" to "Share a station with a friend so they can land on the same broadcast.",
    "Ask the Keeper" to "Ask about the hour, the station, or notes from my notebook. I never invent a song title.",
    "Always free" to "Stations come from open radio directories. Some streams drop out; the radio stays free.",
  )
  Column(Modifier.fillMaxSize().background(colors.ink).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
    PageHeader("HOW IT WORKS", "BACK", onClose)
    Text("Live radio from someone else’s now.", style = MaterialTheme.typography.displaySmall.copy(fontStyle = FontStyle.Italic), color = colors.bone)
    Column(Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.foilLine).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SectionLabel("YOU ARE HERE", color = colors.foilText)
      Text("Papers, please. Kidding. Come in, you’ve landed.", style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic), color = colors.bone)
      Text("I keep the desk at Elsewhere.", style = MaterialTheme.typography.bodyMedium, color = colors.dust)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton("SHOW ME AROUND →", true, Modifier.weight(1f), onStartTour)
        ActionButton(if (isDarkAtmosphere) "DAY EDITION" else "NIGHT EDITION", false, Modifier.weight(1f), onToggleAtmosphere)
      }
      Text("The light changes the room’s atmosphere. It does not change the stations.", style = MaterialTheme.typography.bodySmall, color = colors.dust)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      SectionLabel("WHERE THINGS ARE")
      where.forEachIndexed { i, (title, body) -> InfoBlock(title, body, i) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      SectionLabel("FIVE STEPS")
      steps.forEachIndexed { index, (title, body) ->
        Row(Modifier.fillMaxWidth().background(if (index % 2 == 0) colors.leather else colors.hide).border(1.dp, colors.rule).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("%02d".format(index + 1), style = MaterialTheme.typography.labelLarge, color = colors.foilText)
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { SectionLabel(title); Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.bone) }
        }
      }
    }
    Column(Modifier.fillMaxWidth().border(1.dp, colors.rule).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionLabel("A MIRAI SEASONS GROUP LLC RELEASE", color = colors.dust)
      listOf("miraiseasonsgroup.com" to "https://miraiseasonsgroup.com/", "Privacy" to "https://miraiseasonsgroup.com/privacy/", "Terms" to "https://miraiseasonsgroup.com/terms/").forEach { (label, url) ->
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).border(1.dp, colors.foilLine).clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { Text("$label ↗", style = MaterialTheme.typography.bodyMedium, color = colors.foilText) }
      }
    }
  }
}

@Composable
private fun ActionButton(text: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(modifier.heightIn(min = 52.dp).background(if (primary) colors.lacquer else colors.leather).border(if (primary) 0.dp else 1.dp, if (primary) colors.lacquer else colors.foilLine).clickable(onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) colors.onLacquer else colors.foilText)
  }
}

@Composable
private fun InfoBlock(title: String, body: String, index: Int) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth().background(if (index % 2 == 0) colors.leather else colors.hide).border(1.dp, colors.rule).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic), color = colors.bone)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.dust)
  }
}
