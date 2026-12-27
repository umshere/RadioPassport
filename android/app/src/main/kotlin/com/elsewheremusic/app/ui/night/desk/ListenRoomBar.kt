package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.ListenRoomRole
import com.elsewheremusic.app.data.ListenRoomStatus
import com.elsewheremusic.app.data.ListenRoomUiState
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Composable
fun ListenRoomBar(
  room: ListenRoomUiState,
  onInvite: () -> Unit,
  onOpenQr: () -> Unit,
  onLeave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!room.isActive) return
  val colors = LocalElsewhereColors.current
  val isHost = room.role == ListenRoomRole.HOST
  val isLive = room.status == ListenRoomStatus.CONNECTED
  val accent = when {
    room.status == ListenRoomStatus.ERROR -> colors.lacquerText
    isLive -> colors.foilText
    else -> colors.dust
  }
  val heading = if (isHost) "OPEN LINE · HOSTING" else "LISTENING TOGETHER"
  val subtitle = when {
    room.error != null -> room.error
    room.status == ListenRoomStatus.CREATING -> "Opening your line…"
    room.status == ListenRoomStatus.RECONNECTING -> "Reconnecting to the line…"
    room.listeners <= 1 -> "Holding a seat · 1 listening"
    else -> "${room.listeners} listening together"
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(colors.leather)
      .border(1.dp, if (isLive) colors.foilLine else colors.rule)
      .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
      .semantics { liveRegion = LiveRegionMode.Polite },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SignalTableIcon(tint = accent, size = 18.dp, live = isLive)
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = heading,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = colors.dust,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box(
      modifier = Modifier
        .heightIn(min = 48.dp)
        .border(1.dp, colors.foilLine)
        .clickable(role = Role.Button, onClickLabel = "Send room invite", onClick = onInvite)
        .padding(horizontal = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "INVITE",
        style = MaterialTheme.typography.labelSmall,
        color = colors.bone,
      )
    }
    Box(
      modifier = Modifier
        .size(48.dp)
        .border(1.dp, colors.rule)
        .clickable(role = Role.Button, onClickLabel = "Show Room Pass QR", onClick = onOpenQr)
        .semantics { contentDescription = "Show Room Pass QR" },
      contentAlignment = Alignment.Center,
    ) {
      QrStampIcon(tint = colors.foilText, size = 18.dp)
    }
    Box(
      modifier = Modifier
        .size(48.dp)
        .clickable(role = Role.Button, onClickLabel = "Step out of the room", onClick = onLeave)
        .semantics { contentDescription = "Step out of the room" },
      contentAlignment = Alignment.Center,
    ) {
      StepOutIcon(tint = colors.dust, size = 18.dp)
    }
  }
}
