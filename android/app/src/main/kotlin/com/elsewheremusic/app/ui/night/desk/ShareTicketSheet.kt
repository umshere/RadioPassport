package com.elsewheremusic.app.ui.night.desk

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.ListenRoomRole
import com.elsewheremusic.app.data.ListenRoomStatus
import com.elsewheremusic.app.data.ListenRoomUiState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.components.CopyMomentButton
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.glideBorderBrush
import com.elsewheremusic.app.ui.theme.glideFillBrush
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.floor
import kotlinx.coroutines.delay

enum class ShareSheetTab { TICKET, LIVE_ROOM }

internal class TicketQrMatrix(val size: Int, val modules: BooleanArray) {
  fun isDark(x: Int, y: Int): Boolean = modules[y * size + x]
}

internal fun encodeTicketQrMatrix(url: String): TicketQrMatrix? {
  val trimmed = url.trim()
  if (trimmed.isEmpty()) return null
  return runCatching {
    val matrix = Encoder.encode(trimmed, ErrorCorrectionLevel.M).matrix ?: return null
    val width = matrix.width
    val height = matrix.height
    if (width <= 0 || width != height) return null
    val modules = BooleanArray(width * width) { idx ->
      matrix.get(idx % width, idx / width).toInt() != 0
    }
    TicketQrMatrix(width, modules)
  }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareTicketSheet(
  station: Station,
  listenRoom: ListenRoomUiState = ListenRoomUiState(),
  initialTab: ShareSheetTab = ShareSheetTab.TICKET,
  onSendSystemShare: () -> Unit,
  onStartHostRoom: (Station) -> Unit = {},
  onShareRoomInvite: (String, Station) -> Unit = { _, _ -> },
  onLeaveListenRoom: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  var activeTab by remember(initialTab, station.uuid) { mutableStateOf(initialTab) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RectangleShape,
    containerColor = colors.leather,
    contentColor = colors.bone,
    scrimColor = colors.ink.copy(alpha = 0.66f),
    modifier = Modifier.semantics { paneTitle = if (activeTab == ShareSheetTab.LIVE_ROOM) "Live room pass" else "Share ticket" },
    dragHandle = {
      Box(Modifier.fillMaxWidth().padding(end = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.width(40.dp).height(3.dp).background(colors.dust.copy(alpha = 0.5f)))
        IconButton(onDismiss, Modifier.align(Alignment.CenterEnd).size(48.dp)) {
          Icon(Icons.Default.Close, "Close share sheet", tint = colors.bone)
        }
      }
    },
  ) {
    ShareTicketSheetContent(
      station = station,
      listenRoom = listenRoom,
      activeTab = activeTab,
      onTabChange = { activeTab = it },
      onSendSystemShare = onSendSystemShare,
      onStartHostRoom = onStartHostRoom,
      onShareRoomInvite = onShareRoomInvite,
      onLeaveListenRoom = onLeaveListenRoom,
      onDismiss = onDismiss,
    )
  }
}

@Composable
internal fun ShareTicketSheetContent(
  station: Station,
  listenRoom: ListenRoomUiState = ListenRoomUiState(),
  activeTab: ShareSheetTab = ShareSheetTab.TICKET,
  onTabChange: (ShareSheetTab) -> Unit = {},
  onSendSystemShare: () -> Unit = {},
  onStartHostRoom: (Station) -> Unit = {},
  onShareRoomInvite: (String, Station) -> Unit = { _, _ -> },
  onLeaveListenRoom: () -> Unit = {},
  onDismiss: () -> Unit = {},
) {
  val colors = LocalElsewhereColors.current
  val context = LocalContext.current
  val reduced = LocalReducedMotion.current
  var sendTick by remember { mutableIntStateOf(0) }
  var inviteTick by remember { mutableIntStateOf(0) }
  var copiedTicketTick by remember(station.uuid) { mutableIntStateOf(0) }
  var copiedRoomTick by remember(listenRoom.code) { mutableIntStateOf(0) }
  var ticketCopiedHint by remember(station.uuid) { mutableStateOf(false) }

  LaunchedEffect(copiedTicketTick) {
    if (copiedTicketTick > 0) {
      ticketCopiedHint = true
      delay(2000L)
      ticketCopiedHint = false
    }
  }

  val ticketUrl = remember(station.uuid) { station.ticketShareUrl() }
  val ticketQr = remember(ticketUrl) { encodeTicketQrMatrix(ticketUrl) }
  val roomUrl = listenRoom.shareUrl
  val roomQr = remember(roomUrl) { roomUrl?.let(::encodeTicketQrMatrix) }

  fun copyToClipboard(label: String, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, url))
  }

  BoxWithConstraints(Modifier.fillMaxWidth().background(colors.leather)) {
    val compact = maxWidth <= 380.dp
    Column(Modifier.fillMaxWidth()) {
      Box(Modifier.fillMaxWidth().height(1.dp).background(colors.foilLine))
      // Single-row equal-width square tab bar with red-to-gold active frame.
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ShareTabButton(
          label = "TICKET",
          selected = activeTab == ShareSheetTab.TICKET,
          compactVertical = compact,
          icon = { tint -> CardFrameIcon(tint = tint, size = 17.dp) },
          onClick = { onTabChange(ShareSheetTab.TICKET) },
          modifier = Modifier.weight(1f),
        )
        ShareTabButton(
          label = "LIVE ROOM",
          selected = activeTab == ShareSheetTab.LIVE_ROOM,
          compactVertical = compact,
          icon = { tint -> SignalTableIcon(tint = tint, size = 17.dp, live = listenRoom.isActive) },
          onClick = { onTabChange(ShareSheetTab.LIVE_ROOM) },
          modifier = Modifier.weight(1f),
        )
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (activeTab == ShareSheetTab.TICKET) {
          Text(
            text = "Your ticket",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.bone,
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            text = "Scan to land in ${station.primaryCity} together, or send the link.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.dust,
            modifier = Modifier.fillMaxWidth(),
          )
          StationSummaryCard(station)
          if (ticketQr != null) {
            QrStampCard(
              matrix = ticketQr,
              description = "QR code for ${station.name}",
            )
          }
          Text(
            text = ticketUrl,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            letterSpacing = 0.2.sp,
            color = colors.dust,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Button(
            onClick = {
              sendTick++
              onSendSystemShare()
            },
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = colors.lacquer,
              contentColor = colors.onLacquer,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PaperPlaneGlyph(
                tint = colors.onLacquer,
                size = 18.dp,
                triggerTick = sendTick,
                reducedMotion = reduced,
              )
              Text("SEND TICKET", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CopyMomentButton(
              label = "COPY LINK",
              copiedLabel = "COPIED",
              compactVertical = compact,
              icon = { tint -> LinkChainIcon(tint = tint, size = 17.dp) },
              onClick = {
                copyToClipboard("Elsewhere ticket", ticketUrl)
                copiedTicketTick++
              },
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = {
                onTabChange(ShareSheetTab.LIVE_ROOM)
                onStartHostRoom(station)
              },
              shape = RectangleShape,
              border = BorderStroke(1.dp, colors.foil),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.foilText),
              modifier = Modifier.weight(1f).heightIn(min = if (compact) 56.dp else 48.dp),
            ) {
              if (compact) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  SignalTableIcon(tint = colors.foilText, size = 17.dp, live = listenRoom.isActive)
                  Text(
                    "LIVE LINE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                    color = colors.foilText,
                    maxLines = 1,
                  )
                }
              } else {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  SignalTableIcon(tint = colors.foilText, size = 17.dp, live = listenRoom.isActive)
                  Text("LIVE LINE", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
              }
            }
          }
          Text(
            text = if (ticketCopiedHint) {
              "Link copied. Opens straight in Elsewhere on Android, or in any browser."
            } else {
              "Opens straight in Elsewhere on Android, or in any browser."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (ticketCopiedHint) colors.foilText else colors.dust,
            textAlign = TextAlign.Center,
          )
        } else {
          val roomActive = listenRoom.isActive && listenRoom.code != null
          val roomStation = listenRoom.station ?: station
          if (!roomActive || listenRoom.status == ListenRoomStatus.CREATING || listenRoom.status == ListenRoomStatus.ERROR) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SignalTableIcon(
                tint = if (listenRoom.status == ListenRoomStatus.ERROR) colors.lacquerText else colors.foilText,
                size = 24.dp,
                live = listenRoom.status == ListenRoomStatus.CREATING,
              )
              Text(
                text = "Pull up a second chair.",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.bone,
              )
            }
            Text(
              text = when (listenRoom.status) {
                ListenRoomStatus.CREATING -> "Opening your live line in ${station.primaryCity}…"
                ListenRoomStatus.ERROR -> listenRoom.error ?: "Could not open a live line right now."
                else -> "Open a quiet line from ${station.primaryCity}. Anyone with the link or Room Pass hears what you tune in to, live on Android or the web."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = if (listenRoom.status == ListenRoomStatus.ERROR) colors.lacquerText else colors.dust,
              modifier = Modifier.fillMaxWidth(),
            )
            StationSummaryCard(station)
            Button(
              onClick = { onStartHostRoom(station) },
              enabled = listenRoom.status != ListenRoomStatus.CREATING,
              shape = RectangleShape,
              colors = ButtonDefaults.buttonColors(
                containerColor = colors.lacquer,
                contentColor = colors.onLacquer,
              ),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SignalTableIcon(tint = colors.onLacquer, size = 18.dp, live = true)
                Text(
                  if (listenRoom.status == ListenRoomStatus.CREATING) "OPENING LINE…" else "OPEN A LIVE LINE",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                )
              }
            }
            Text(
              text = "Same rooms as elsewheremusic.com. Free, no account needed.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.dust,
              textAlign = TextAlign.Center,
            )
          } else {
            val code = listenRoom.code
            val shareUrl = listenRoom.shareUrl.orEmpty()
            val shortUrl = listenRoom.shortUrl.orEmpty()
            val roleLabel = if (listenRoom.role == ListenRoomRole.HOST) "HOSTING" else "LISTENING TOGETHER"
            Text(
              text = "ROOM PASS",
              style = MaterialTheme.typography.labelSmall,
              letterSpacing = 2.sp,
              color = colors.foilText,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = if (listenRoom.listeners <= 1) {
                "$roleLabel · 1 seat taken"
              } else {
                "$roleLabel · ${listenRoom.listeners} listening"
              },
              style = MaterialTheme.typography.bodyMedium,
              color = colors.dust,
              modifier = Modifier.fillMaxWidth(),
            )
            StationSummaryCard(roomStation)
            if (roomQr != null) {
              QrStampCard(
                matrix = roomQr,
                description = "Room Pass QR code for ${roomStation.name}",
              )
            }
            Text(
              text = shortUrl,
              style = MaterialTheme.typography.labelMedium,
              letterSpacing = 0.4.sp,
              color = colors.bone,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = "Copy room link") {
                  copyToClipboard("Elsewhere room", shareUrl)
                  copiedRoomTick++
                }
                .padding(horizontal = 8.dp, vertical = 12.dp),
            )
            Button(
              onClick = {
                inviteTick++
                onShareRoomInvite(code, roomStation)
              },
              shape = RectangleShape,
              colors = ButtonDefaults.buttonColors(
                containerColor = colors.lacquer,
                contentColor = colors.onLacquer,
              ),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                PaperPlaneGlyph(
                  tint = colors.onLacquer,
                  size = 18.dp,
                  triggerTick = inviteTick,
                  reducedMotion = reduced,
                )
                Text("SEND THE INVITE", style = MaterialTheme.typography.labelLarge, maxLines = 1)
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CopyMomentButton(
                label = "COPY LINK",
                copiedLabel = "COPIED",
                compactVertical = compact,
                icon = { tint -> LinkChainIcon(tint = tint, size = 17.dp) },
                onClick = {
                  copyToClipboard("Elsewhere room", shareUrl)
                  copiedRoomTick++
                },
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = {
                  onLeaveListenRoom()
                  onDismiss()
                },
                shape = RectangleShape,
                border = BorderStroke(1.dp, colors.rule),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dust),
                modifier = Modifier.weight(1f).heightIn(min = if (compact) 56.dp else 48.dp),
              ) {
                if (compact) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    StepOutIcon(tint = colors.dust, size = 17.dp)
                    Text(
                      "STEP OUT",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                      color = colors.dust,
                      maxLines = 1,
                    )
                  }
                } else {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    StepOutIcon(tint = colors.dust, size = 17.dp)
                    Text("STEP OUT", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                  }
                }
              }
            }
            Text(
              text = "Stepping out keeps your radio playing. Rooms close on their own after 12 hours.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.dust,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ShareTabButton(
  label: String,
  selected: Boolean,
  compactVertical: Boolean,
  icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val tint = if (selected) colors.bone else colors.dust
  val frameModifier = if (selected) {
    Modifier
      .background(colors.glideFillBrush())
      .border(1.dp, colors.glideBorderBrush(), RectangleShape)
  } else {
    Modifier
      .background(colors.ink)
      .border(1.dp, colors.rule, RectangleShape)
  }
  Box(
    modifier = modifier
      .heightIn(min = if (compactVertical) 52.dp else 48.dp)
      .then(frameModifier)
      .clickable(role = Role.Tab, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (compactVertical) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        icon(if (selected) colors.foilText else colors.dust)
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 1.sp),
          color = tint,
          maxLines = 1,
        )
      }
    } else {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        icon(if (selected) colors.foilText else colors.dust)
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          letterSpacing = 1.2.sp,
          color = tint,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun StationSummaryCard(station: Station) {
  val colors = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, colors.foilLine, RectangleShape)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = station.name,
      style = MaterialTheme.typography.titleMedium,
      color = colors.bone,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = station.placeLabel,
      style = MaterialTheme.typography.bodySmall,
      color = colors.dust,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun QrStampCard(
  matrix: TicketQrMatrix,
  description: String,
) {
  val colors = LocalElsewhereColors.current
  val darkColor = if (colors.isDark) colors.ink else colors.bone
  val lightColor = if (colors.isDark) colors.bone else colors.ink
  Box(
    modifier = Modifier
      .size(196.dp)
      .background(lightColor, RectangleShape)
      .border(1.dp, colors.foilLine, RectangleShape)
      .padding(1.dp)
      .semantics { contentDescription = description },
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val quietZoneModules = 4
      val cell = floor(minOf(size.width, size.height) / (matrix.size + 2 * quietZoneModules))
      if (cell < 1f) return@Canvas
      val left = floor((size.width - matrix.size * cell) / 2f)
      val top = floor((size.height - matrix.size * cell) / 2f)
      for (y in 0 until matrix.size) {
        for (x in 0 until matrix.size) {
          if (matrix.isDark(x, y)) {
            drawRect(
              color = darkColor,
              topLeft = Offset(left + x * cell, top + y * cell),
              size = Size(cell, cell),
            )
          }
        }
      }
    }
  }
}
