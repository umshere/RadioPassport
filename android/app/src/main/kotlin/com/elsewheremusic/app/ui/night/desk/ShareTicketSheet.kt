package com.elsewheremusic.app.ui.night.desk

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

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
  onSendSystemShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val context = LocalContext.current
  val url = remember(station.uuid) { station.ticketShareUrl() }
  val qrMatrix = remember(url) { encodeTicketQrMatrix(url) }
  var copied by remember(station.uuid) { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RectangleShape,
    containerColor = colors.leather,
    contentColor = colors.bone,
    scrimColor = colors.ink.copy(alpha = 0.66f),
    modifier = Modifier.semantics { paneTitle = "Share ticket" },
    dragHandle = {
      Box(Modifier.fillMaxWidth().padding(end = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.width(40.dp).height(3.dp).background(colors.dust.copy(alpha = 0.5f)))
        IconButton(onDismiss, Modifier.align(Alignment.CenterEnd).size(48.dp)) {
          Icon(Icons.Default.Close, "Close share ticket", tint = colors.bone)
        }
      }
    },
  ) {
    Column(Modifier.fillMaxWidth()) {
      Box(Modifier.fillMaxWidth().height(1.dp).background(colors.foilLine))
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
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
        if (qrMatrix != null) {
          val darkColor = colors.ink
          val lightColor = colors.bone
          Box(
            modifier = Modifier
              .size(196.dp)
              .background(lightColor, RectangleShape)
              .border(1.dp, colors.foilLine, RectangleShape)
              .padding(14.dp)
              .semantics { contentDescription = "QR code for ${station.name}" },
          ) {
            Canvas(Modifier.fillMaxSize().aspectRatio(1f)) {
              val cellW = size.width / qrMatrix.size
              val cellH = size.height / qrMatrix.size
              for (y in 0 until qrMatrix.size) {
                for (x in 0 until qrMatrix.size) {
                  if (qrMatrix.isDark(x, y)) {
                    drawRect(
                      color = darkColor,
                      topLeft = Offset(x * cellW, y * cellH),
                      size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                  }
                }
              }
            }
          }
        }
        Text(
          text = url,
          style = MaterialTheme.typography.labelSmall,
          fontSize = 11.sp,
          letterSpacing = 0.2.sp,
          color = colors.dust,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Button(
          onClick = onSendSystemShare,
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
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("SEND TICKET", style = MaterialTheme.typography.labelLarge)
          }
        }
        OutlinedButton(
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Elsewhere ticket", url))
            copied = true
          },
          shape = RectangleShape,
          border = BorderStroke(1.dp, colors.foilLine),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.bone),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
              if (copied) "LINK COPIED" else "COPY LINK",
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
        Text(
          text = if (copied) {
            "Link copied. Opens straight in Elsewhere on Android, or in any browser."
          } else {
            "Opens straight in Elsewhere on Android, or in any browser."
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (copied) colors.foilText else colors.dust,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
