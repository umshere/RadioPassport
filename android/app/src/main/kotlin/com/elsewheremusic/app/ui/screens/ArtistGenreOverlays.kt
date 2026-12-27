package com.elsewheremusic.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.ArtistChipSeed
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.SleeveKind
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.artistGroupLabel
import com.elsewheremusic.app.data.clockMinutes
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.data.skyX
import com.elsewheremusic.app.data.skyY
import com.elsewheremusic.app.data.soundIconPath
import com.elsewheremusic.app.data.spreadLights
import com.elsewheremusic.app.data.tagGenreSlug
import com.elsewheremusic.app.ui.components.AnimatedKeeper
import com.elsewheremusic.app.ui.components.KeeperPose
import com.elsewheremusic.app.ui.components.StationPlate
import com.elsewheremusic.app.ui.art.GENRE_SLEEVE_DRAWABLE_IDS
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily

private const val BASE_URL = "https://elsewheremusic.com"

@Composable
fun HomeArtistStrip(
  artists: List<ArtistChipSeed>,
  playingUuid: String?,
  onSelectArtist: (ArtistChipSeed) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (artists.isEmpty()) return
  val ew = LocalElsewhereColors.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(ew.ink)
      .padding(top = 14.dp, bottom = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "MADE FOR ONE ARTIST",
      style = MaterialTheme.typography.labelSmall,
      color = ew.foil,
      modifier = Modifier.padding(horizontal = 16.dp),
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(artists, key = { it.id }) { artist ->
        val isPlaying = playingUuid != null && playingUuid == artist.station.uuid
        val initial = artist.label.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "·"
        Column(
          modifier = Modifier
            .width(68.dp)
            .clickable { onSelectArtist(artist) },
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier = Modifier
              .size(64.dp)
              .border(
                width = if (isPlaying) 2.dp else 1.dp,
                color = if (isPlaying) ew.lacquer else ew.foilLine,
              )
              .background(ew.hide),
            contentAlignment = Alignment.Center,
          ) {
            SubcomposeAsyncImage(
              model = "$BASE_URL${artist.photoPath}",
              contentDescription = artist.label,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
              error = {
                Text(
                  text = initial,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 24.sp,
                  color = ew.foil,
                )
              },
              loading = {
                Text(
                  text = initial,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 24.sp,
                  color = ew.dust,
                )
              },
            )
          }
          Text(
            text = artist.label,
            style = MaterialTheme.typography.bodySmall,
            color = if (isPlaying) ew.foil else ew.bone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun HomeGenreStrip(
  genres: List<GenreTile>,
  onSelectGenre: (GenreTile) -> Unit,
  title: String = "BY SOUND",
  modifier: Modifier = Modifier,
) {
  if (genres.isEmpty()) return
  val ew = LocalElsewhereColors.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(ew.ink)
      .padding(top = 6.dp, bottom = 14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall,
      color = ew.foil,
      modifier = Modifier.padding(horizontal = 16.dp),
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(genres, key = { it.slug }) { genre ->
        val sleeveKind = genreSleeveKind(genre.slug)
        Column(
          modifier = Modifier
            .width(96.dp)
            .clickable { onSelectGenre(genre) },
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          GenreSleeveArtwork(
            kind = sleeveKind,
            slug = genre.slug,
            liveCount = genre.count,
            modifier = Modifier.size(88.dp),
          )
          Text(
            text = genre.name,
            style = MaterialTheme.typography.bodySmall,
            color = ew.bone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${genre.count} live",
            fontFamily = AzeretMonoFamily,
            fontSize = 10.sp,
            color = ew.dust,
          )
        }
      }
    }
  }
}

/** Illustrated geometric record sleeve per music family + instrument line icon + live ticks. */
@Composable
fun GenreSleeveArtwork(
  kind: SleeveKind,
  slug: String = "",
  liveCount: Int,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  val assetId = remember(slug) { GENRE_SLEEVE_DRAWABLE_IDS[slug] ?: 0 }
  val slInk = Color(0xFF0C0B09)
  val slBone = Color(0xFFE8DFD0)
  val slGold = Color(0xFFC6A56A)
  val slTeal = Color(0xFF7EB8B4)
  val slEmber = Color(0xFFE07840)
  val slRed = Color(0xFFC73A3A)
  val slHoney = Color(0xFFE3B76B)
  val slViolet = Color(0xFFA79BEC)
  val slWine = Color(0xFF783F38)
  val slMoss = Color(0xFF375345)
  val slSand = Color(0xFFE6D8B9)
  val slPlum = Color(0xFF1B1530)
  val slUmber = Color(0xFF241C16)
  val slPink = Color(0xFFE84C8C)
  val iconPath = remember(slug) {
    soundIconPath(slug)?.let { raw ->
      runCatching { PathParser().parsePathString(raw).toPath() }.getOrNull()
    }
  }
  val ticks = liveCount.coerceIn(0, 24)

  Box(
    modifier = modifier
      .background(slInk)
      .border(1.dp, ew.foilLine),
  ) {
    if (assetId != 0) {
      Image(
        painter = painterResource(assetId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w < 4f || h < 4f) return@Canvas
      val c = Offset(w * 0.50f, h * 0.50f)

      clipRect {
        when (kind) {
          SleeveKind.BLOOM -> {
            drawRect(color = slUmber)
            drawCircle(color = slRed.copy(alpha = 0.88f), radius = w * 0.25f, center = Offset(w * 0.28f, h * 0.30f))
            drawCircle(color = slHoney.copy(alpha = 0.82f), radius = w * 0.27f, center = Offset(w * 0.62f, h * 0.42f))
            drawCircle(color = slViolet.copy(alpha = 0.82f), radius = w * 0.23f, center = Offset(w * 0.40f, h * 0.68f))
            drawCircle(color = slTeal.copy(alpha = 0.82f), radius = w * 0.16f, center = Offset(w * 0.76f, h * 0.18f))
          }

          SleeveKind.HALFTONE -> {
            drawRect(color = slRed)
            val step = (w * 0.095f).coerceAtLeast(2f)
            var y = step * 0.5f
            while (y < h) {
              var x = step * 0.5f
              while (x < w) {
                drawCircle(color = slInk, radius = w * 0.026f, center = Offset(x, y))
                x += step
              }
              y += step
            }
            rotate(degrees = -12f, pivot = c) {
              drawRect(
                color = slBone,
                topLeft = Offset(-w * 0.2f, h * 0.48f),
                size = Size(w * 1.4f, h * 0.24f),
              )
            }
          }

          SleeveKind.PULSE -> {
            drawRect(color = slInk)
            val gridStep = (w * 0.105f).coerceAtLeast(2f)
            var gx = 0f
            while (gx < w) {
              drawLine(slTeal.copy(alpha = 0.16f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.dp.toPx())
              gx += gridStep
            }
            listOf(0.45f, 0.31f, 0.17f).forEach { r ->
              drawCircle(
                color = slTeal,
                radius = w * r,
                center = c,
                style = Stroke(width = 1.4.dp.toPx()),
              )
            }
            drawCircle(color = slEmber.copy(alpha = 0.35f), radius = w * 0.10f, center = c)
            drawCircle(color = slEmber, radius = w * 0.055f, center = c)
          }

          SleeveKind.SMOKE -> {
            drawRect(color = Color(0xFF120E0A))
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(slGold.copy(alpha = 0.62f), Color.Transparent),
                center = Offset(w * 0.35f, h * 0.40f),
                radius = w * 0.48f,
              ),
              center = Offset(w * 0.35f, h * 0.40f),
              radius = w * 0.48f,
            )
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(slWine.copy(alpha = 0.78f), Color.Transparent),
                center = Offset(w * 0.66f, h * 0.66f),
                radius = w * 0.52f,
              ),
              center = Offset(w * 0.66f, h * 0.66f),
              radius = w * 0.52f,
            )
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(slBone.copy(alpha = 0.28f), Color.Transparent),
                center = c,
                radius = w * 0.36f,
              ),
              center = c,
              radius = w * 0.36f,
            )
          }

          SleeveKind.BARS -> {
            drawRect(color = slInk)
            val heights = listOf(0.40f, 0.72f, 0.55f, 0.95f, 0.62f, 0.84f, 0.35f)
            val areaW = w * 0.74f
            val areaH = h * 0.64f
            val barW = areaW / 9.5f
            val gap = barW * 0.45f
            val startX = w * 0.13f
            val baseBottom = h * 0.80f
            heights.forEachIndexed { idx, frac ->
              val barH = areaH * frac
              val left = startX + idx * (barW + gap)
              val top = baseBottom - barH
              drawRect(
                brush = Brush.verticalGradient(listOf(slViolet, slEmber), startY = top, endY = baseBottom),
                topLeft = Offset(left, top),
                size = Size(barW, barH),
              )
            }
          }

          SleeveKind.GROOVES -> {
            drawRect(color = slUmber)
            listOf(0.46f, 0.39f, 0.32f, 0.25f).forEach { r ->
              drawCircle(
                color = Color(0xFF1A1410),
                radius = w * r,
                center = c,
                style = Stroke(width = 1.6.dp.toPx()),
              )
            }
            drawCircle(color = slGold, radius = w * 0.19f, center = c)
            drawCircle(color = slInk, radius = w * 0.03f, center = c)
          }

          SleeveKind.STAVES -> {
            drawRect(color = slInk)
            val topY = h * 0.30f
            val lineGap = h * 0.092f
            for (i in 0 until 5) {
              val y = topY + i * lineGap
              drawLine(
                color = slBone.copy(alpha = 0.60f),
                start = Offset(w * 0.11f, y),
                end = Offset(w * 0.89f, y),
                strokeWidth = 1.dp.toPx(),
              )
            }
            val notes = listOf(0.18f to 0.48f, 0.31f to 0.39f, 0.44f to 0.57f, 0.57f to 0.30f, 0.70f to 0.48f, 0.82f to 0.66f)
            notes.forEach { (nx, ny) ->
              drawOval(
                color = slBone,
                topLeft = Offset(w * nx - w * 0.045f, h * ny - h * 0.033f),
                size = Size(w * 0.09f, h * 0.066f),
              )
            }
          }

          SleeveKind.WEAVE -> {
            drawRect(color = slMoss)
            val stripe = (w * 0.10f).coerceAtLeast(1f)
            val stride1 = (stripe * 2.56f).coerceAtLeast(2f)
            val stride2 = (w * 0.16f).coerceAtLeast(2f)
            rotate(degrees = 45f, pivot = c) {
              var x = -w
              while (x < w * 2f) {
                drawRect(color = slMoss, topLeft = Offset(x, -h), size = Size(stripe, h * 3f))
                drawRect(color = slSand, topLeft = Offset(x + stripe, -h), size = Size(stripe * 0.28f, h * 3f))
                drawRect(color = slWine, topLeft = Offset(x + stripe * 1.28f, -h), size = Size(stripe, h * 3f))
                drawRect(color = slSand, topLeft = Offset(x + stripe * 2.28f, -h), size = Size(stripe * 0.28f, h * 3f))
                x += stride1
              }
            }
            rotate(degrees = -45f, pivot = c) {
              var x = -w
              while (x < w * 2f) {
                drawRect(color = slInk.copy(alpha = 0.36f), topLeft = Offset(x, -h), size = Size(w * 0.045f, h * 3f))
                x += stride2
              }
            }
          }

          SleeveKind.MARQUEE -> {
            drawRect(color = slPlum)
            val step = (w * 0.135f).coerceAtLeast(2f)
            var x = w * 0.09f
            while (x < w * 0.94f) {
              listOf(h * 0.11f, h * 0.82f).forEach { y ->
                drawCircle(color = slHoney.copy(alpha = 0.30f), radius = w * 0.048f, center = Offset(x, y))
                drawCircle(color = slHoney, radius = w * 0.023f, center = Offset(x, y))
              }
              x += step
            }
          }

          SleeveKind.MOSAIC -> {
            val cell = w * 0.25f
            val palette = listOf(slRed, slTeal, slHoney, slViolet)
            for (r in 0..3) {
              for (col in 0..3) {
                val color = palette[(r * 2 + col) % palette.size]
                drawRect(
                  color = color,
                  topLeft = Offset(col * cell, r * cell),
                  size = Size(cell, cell),
                )
                if ((r + col) % 2 == 1) {
                  drawRect(
                    color = slInk.copy(alpha = 0.55f),
                    topLeft = Offset(col * cell + cell * 0.5f, r * cell + cell * 0.5f),
                    size = Size(cell * 0.5f, cell * 0.5f),
                  )
                }
              }
            }
          }

          SleeveKind.HORIZON -> {
            val horizonY = h * 0.58f
            drawRect(color = slHoney, topLeft = Offset.Zero, size = Size(w, horizonY))
            drawCircle(color = slEmber, radius = w * 0.19f, center = Offset(w * 0.50f, horizonY))
            drawRect(color = slMoss, topLeft = Offset(0f, horizonY), size = Size(w, h - horizonY))
            drawLine(slUmber, Offset(0f, h * 0.66f), Offset(w, h * 0.66f), strokeWidth = 2.dp.toPx())
            val postStep = (w * 0.16f).coerceAtLeast(2f)
            var px = w * 0.08f
            while (px < w) {
              drawLine(slUmber, Offset(px, h * 0.61f), Offset(px, h * 0.74f), strokeWidth = 2.dp.toPx())
              px += postStep
            }
          }

          SleeveKind.SHARD -> {
            drawRect(color = slInk)
            val facet = Path().apply {
              moveTo(w * 0.42f, 0f)
              lineTo(w * 0.48f, 0f)
              lineTo(0f, h * 0.48f)
              lineTo(0f, h * 0.42f)
              close()
            }
            drawPath(facet, color = Color(0xFF28282C))
            drawLine(slBone, Offset(0f, h * 0.34f), Offset(w * 0.66f, h), strokeWidth = 2.5.dp.toPx())
            drawLine(slBone.copy(alpha = 0.55f), Offset(w * 0.44f, 0f), Offset(w, h * 0.56f), strokeWidth = 2.dp.toPx())
            drawLine(slRed, Offset(w * 0.62f, 0f), Offset(0f, h * 0.68f), strokeWidth = 2.dp.toPx())
          }

          SleeveKind.PAPEL -> {
            drawRect(color = slWine)
            val rows = listOf(
              Triple(h * 0.10f, 0f, slEmber),
              Triple(h * 0.39f, w * 0.125f, slTeal),
              Triple(h * 0.68f, 0f, slHoney),
            )
            val flagW = (w * 0.25f).coerceAtLeast(2f)
            val flagH = h * 0.20f
            rows.forEach { (y, shiftX, color) ->
              var x = -shiftX
              while (x < w + flagW) {
                val tri = Path().apply {
                  moveTo(x, y)
                  lineTo(x + flagW, y)
                  lineTo(x + flagW * 0.5f, y + flagH)
                  close()
                }
                drawPath(tri, color = color)
                x += flagW
              }
            }
          }

          SleeveKind.RANSOM -> {
            drawRect(color = slPink)
            rotate(degrees = -7f, pivot = c) {
              drawRect(color = slInk, topLeft = Offset(w * 0.09f, h * 0.20f), size = Size(w * 0.59f, h * 0.135f))
              drawRect(color = slBone, topLeft = Offset(w * 0.30f, h * 0.50f), size = Size(w * 0.50f, h * 0.16f))
              drawRect(color = slInk, topLeft = Offset(w * 0.16f, h * 0.75f), size = Size(w * 0.34f, h * 0.09f))
            }
          }

          SleeveKind.HALO -> {
            drawRect(color = slPlum)
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(slHoney.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.46f),
                radius = w * 0.52f,
              ),
              center = Offset(w * 0.50f, h * 0.46f),
              radius = w * 0.52f,
            )
            drawLine(slBone.copy(alpha = 0.85f), Offset(w * 0.50f, 0f), Offset(w * 0.50f, h), strokeWidth = 1.dp.toPx())
            drawCircle(
              color = slGold,
              radius = w * 0.225f,
              center = Offset(w * 0.50f, h * 0.46f),
              style = Stroke(width = 2.4.dp.toPx()),
            )
          }

          SleeveKind.AURORA -> {
            drawRect(
              brush = Brush.verticalGradient(listOf(Color(0xFF0A0916), Color(0xFF1C1436))),
            )
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(slTeal.copy(alpha = 0.72f), Color.Transparent),
                center = Offset(w * 0.30f, h * 0.70f),
                radius = w * 0.45f,
              ),
              topLeft = Offset(-w * 0.05f, h * 0.48f),
              size = Size(w * 0.76f, h * 0.42f),
            )
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(slViolet.copy(alpha = 0.68f), Color.Transparent),
                center = Offset(w * 0.70f, h * 0.50f),
                radius = w * 0.40f,
              ),
              topLeft = Offset(w * 0.32f, h * 0.30f),
              size = Size(w * 0.68f, h * 0.38f),
            )
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(slTeal.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.45f, h * 0.30f),
                radius = w * 0.34f,
              ),
              topLeft = Offset(w * 0.16f, h * 0.14f),
              size = Size(w * 0.56f, h * 0.30f),
            )
          }
        }
      }

      // Veil over every cover so the bone instrument drawing reads cleanly
      drawRect(color = slInk.copy(alpha = 0.58f))

      // Centered hand-drawn SoundIcon from viewBox="-24 -24 48 48"
      if (iconPath != null) {
        val iconScale = (w * 0.52f) / 48f
        withTransform({
          translate(left = w * 0.50f, top = h * 0.50f)
          scale(scaleX = iconScale, scaleY = iconScale, pivot = Offset.Zero)
        }) {
          drawPath(
            path = iconPath,
            color = slBone,
            style = Stroke(
              width = 2.25f,
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
            ),
          )
        }
      }

      // Edge ticks: one notch per live station along the lower-left edge (.ew-sleeve-ticks)
      val tickStep = 3.dp.toPx()
      val tickW = 2.dp.toPx()
      val tickH = 5.dp.toPx()
      val baseX = 6.dp.toPx()
      val baseY = h - 6.dp.toPx() - tickH
      for (i in 0 until ticks) {
        val tx = baseX + i * tickStep
        if (tx + tickW <= w - 4.dp.toPx()) {
          drawRect(
            color = slBone,
            topLeft = Offset(tx, baseY),
            size = Size(tickW, tickH),
          )
        }
      }
      }
    }
  }
}

@Composable
fun ArtistOverlay(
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
  val ew = LocalElsewhereColors.current
  val seed = remember(artistId) { ARTIST_CHIPS.firstOrNull { it.id == artistId } }
  val label = artistPage?.route?.label?.takeIf { it.isNotBlank() } ?: seed?.label ?: artistId
  val groupCode = artistPage?.route?.group?.takeIf { it.isNotBlank() } ?: seed?.group.orEmpty()
  val groupName = artistGroupLabel(groupCode)
  val station = artistPage?.route?.stops?.firstOrNull()?.station?.takeIf { it.uuid.isNotBlank() } ?: seed?.station
  val smallPhoto = artistPage?.photo?.small ?: seed?.photoPath
  val largePhoto = artistPage?.photo?.large

  val isOurs = station != null && roomState.station?.uuid == station.uuid
  val isPlaying = isOurs && (roomState.signal == SignalState.LIVE || roomState.signal == SignalState.BUFFERING)
  val isKept = station != null && station.uuid in keptIds
  val solar = station?.solarSky()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = "← BACK TO DEPARTURES",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
      }
      Text(
        text = "MADE FOR ONE ARTIST",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
    }

    // Hero poster
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.leather)
        .border(1.dp, ew.foilLine)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val heroUrl = (smallPhoto ?: largePhoto)?.let {
          if (it.startsWith("http")) it else "$BASE_URL$it"
        }
        val initial = label.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "·"
        Box(
          modifier = Modifier
            .size(96.dp)
            .border(1.dp, ew.foilLine)
            .background(ew.ink),
          contentAlignment = Alignment.Center,
        ) {
          if (heroUrl != null) {
            SubcomposeAsyncImage(
              model = heroUrl,
              contentDescription = label,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
              error = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  Text(
                    text = initial,
                    fontFamily = NewsreaderFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 36.sp,
                    color = ew.foil,
                  )
                }
              },
            )
          } else {
            Text(
              text = initial,
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 36.sp,
              color = ew.foil,
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (groupName.isNotBlank()) {
            Text(
              text = "MADE FOR ONE ARTIST · ${groupName.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
          }
          Text(
            text = label,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 30.sp,
            lineHeight = 32.sp,
            color = ew.bone,
          )
          if (station != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (isPlaying) {
                SignalBarsIndicator()
              }
              Text(
                text = listOfNotNull(
                  solar?.let { "${it.bucket.label} there · ${it.clock}" },
                  station.name,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = ew.dust,
              )
            }
          }
        }
      }

      if (station != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .background(ew.lacquer)
              .clickable {
                if (isOurs) onTogglePlayPause() else onTuneStation(station)
              }
              .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (isPlaying) "PLAYING · PAUSE" else "PLAY THEIR STREAM",
              style = MaterialTheme.typography.labelLarge,
              color = ew.onLacquer,
            )
          }
          Box(
            modifier = Modifier
              .border(1.dp, if (isKept) ew.foil else ew.rule)
              .background(if (isKept) ew.foilWash else ew.ink)
              .clickable { onToggleKeep(station) }
              .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (isKept) "KEPT" else "KEEP",
              style = MaterialTheme.typography.labelLarge,
              color = if (isKept) ew.foil else ew.bone,
            )
          }
        }
      }

      val genuineTrack = if (isOurs) roomState.nowPlayingTitle else null
      if (!genuineTrack.isNullOrBlank()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(ew.ink)
            .border(1.dp, ew.rule)
            .padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "ON AIR NOW",
            style = MaterialTheme.typography.labelSmall,
            color = ew.ether,
          )
          Text(
            text = genuineTrack,
            style = MaterialTheme.typography.bodySmall,
            color = ew.bone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Style word tickets -> Genre Sky
    val tags = station?.resolvedTags?.filter { !it.equals("exclusive", ignoreCase = true) }?.take(6).orEmpty()
    if (tags.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "HOW THE STATION DESCRIBES ITSELF",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          tags.forEach { tag ->
            val slug = tagGenreSlug(tag)
            Box(
              modifier = Modifier
                .border(1.dp, if (slug != null) ew.foilLine else ew.rule)
                .then(if (slug != null) Modifier.clickable { onOpenGenre(slug) } else Modifier)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = if (slug != null) "$tag ↗" else tag,
                style = MaterialTheme.typography.bodySmall,
                color = if (slug != null) ew.foil else ew.dust,
              )
            }
          }
        }
      }
    }

    // Keeper's notebook (explicitly labelled)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.passportPaper)
        .border(1.dp, ew.passportPaperEdge)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AnimatedKeeper(
          pose = KeeperPose.SPEAKING,
          size = 44.dp,
          showPlate = false,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "FROM THE KEEPER’S NOTEBOOK · NOT THE STATION’S WORD",
            fontFamily = AzeretMonoFamily,
            fontSize = 9.sp,
            letterSpacing = 1.1.sp,
            color = ew.passportInk2,
          )
          Text(
            text = "A whole station given to $label. Anything else comes from my notebook.",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 14.sp,
            color = ew.passportInk1,
          )
        }
      }

      if (isLoading && artistPage == null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ew.passportInk1)
          Text(
            text = "Opening the notebook for $label…",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 14.sp,
            color = ew.passportInk0,
          )
        }
      } else if (artistPage?.notebook?.cards?.isNotEmpty() == true) {
        artistPage.notebook.cards.forEach { card ->
          Text(
            text = card,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = ew.passportInk0,
          )
        }
      } else if (!errorMessage.isNullOrBlank()) {
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = ew.passportInk2,
        )
      }

      val creditText = artistPage?.photo?.let { p ->
        if (!p.author.isNullOrBlank() && !p.license.isNullOrBlank()) "Photo: ${p.author} · ${p.license}" else null
      }
      if (creditText != null) {
        Text(
          text = "$creditText · Notebook words from Wikipedia, CC BY-SA 4.0",
          fontFamily = AzeretMonoFamily,
          fontSize = 9.sp,
          color = ew.passportInk1,
        )
      }
    }

    // Related live stations
    val related = artistPage?.sound.orEmpty()
    if (related.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "${(groupName.ifBlank { label }).uppercase()} LIVE RIGHT NOW · ${related.size} STATIONS",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        related.take(12).forEach { rel ->
          val active = roomState.station?.uuid == rel.uuid
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(if (active) ew.hide else ew.leather)
              .border(1.dp, if (active) ew.lacquer else ew.rule)
              .clickable { onTuneStation(rel) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StationPlate(faviconUrl = rel.favicon, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = rel.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (active) ew.lacquerText else ew.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (rel.country.isNotBlank()) {
                Text(
                  text = rel.country,
                  style = MaterialTheme.typography.bodySmall,
                  color = ew.dust,
                )
              }
            }
            Text(
              text = if (active) "LIVE" else "PLAY",
              style = MaterialTheme.typography.labelSmall,
              color = if (active) ew.lacquerText else ew.foil,
            )
          }
        }
      }
    }

    // Same sound, other faces
    val others = artistPage?.others.orEmpty()
    if (others.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "SAME SOUND, OTHER FACES",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(others, key = { it.id }) { other ->
            Row(
              modifier = Modifier
                .border(1.dp, ew.foilLine)
                .background(ew.leather)
                .clickable { onSelectArtist(other.id) }
                .padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = other.label,
                style = MaterialTheme.typography.bodySmall,
                color = ew.bone,
              )
              Text(
                text = "→",
                style = MaterialTheme.typography.labelSmall,
                color = ew.foil,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SignalBarsIndicator() {
  val ew = LocalElsewhereColors.current
  val transition = rememberInfiniteTransition(label = "signalBars")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 700, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "signalPhase",
  )
  Row(
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.Bottom,
    modifier = Modifier.height(12.dp),
  ) {
    listOf(0.4f, 0.9f, 0.55f, 0.8f).forEachIndexed { idx, base ->
      val frac = ((base + (if (idx % 2 == 0) phase * 0.4f else (1f - phase) * 0.4f))).coerceIn(0.25f, 1f)
      Box(
        modifier = Modifier
          .width(2.dp)
          .height((12 * frac).dp)
          .background(ew.ether),
      )
    }
  }
}

@Composable
fun GenreSkyOverlay(
  slug: String,
  genrePage: GenrePageResponse?,
  isLoading: Boolean,
  errorMessage: String?,
  roomState: RoomState,
  onClose: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onOpenGenre: (String) -> Unit,
) {
  val ew = LocalElsewhereColors.current
  var selectedHour by remember(slug) { mutableStateOf<HourBucket?>(null) }
  var selectedSubgenre by remember(slug) { mutableStateOf<String?>(null) }

  val allStations = genrePage?.stations.orEmpty()
  val subgenres = genrePage?.subgenres.orEmpty()
  val activeSub = subgenres.firstOrNull { it.name == selectedSubgenre }
  val subFiltered = remember(allStations, activeSub) {
    if (activeSub == null) allStations
    else {
      val ids = activeSub.stationIds.toSet()
      allStations.filter { it.uuid in ids }
    }
  }
  val hourListed = remember(subFiltered, selectedHour) {
    subFiltered
      .filter { selectedHour == null || it.localHourAndClock()?.first == selectedHour }
      .sortedBy { clockMinutes(it.localHourAndClock()?.second) ?: 9999 }
  }
  val countriesCount = remember(subFiltered) {
    subFiltered.map { it.country.trim().lowercase() }.filter { it.isNotBlank() }.toSet().size
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = "← BACK TO DEPARTURES",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
      }
      Text(
        text = "A SOUND",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
    }

    val title = genrePage?.genre?.name?.takeIf { it.isNotBlank() }
      ?: slug.replace('-', ' ').replaceFirstChar { it.uppercase() }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      GenreSleeveArtwork(
        kind = genreSleeveKind(slug),
        slug = slug,
        liveCount = subFiltered.size,
        modifier = Modifier.size(84.dp),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "A SOUND · ${subFiltered.size} STATIONS · $countriesCount COUNTRIES",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = title,
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 34.sp,
          lineHeight = 36.sp,
          color = ew.bone,
        )
      }
    }

    if (isLoading && genrePage == null) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ew.foil)
        Text(
          text = "Reading the 24-hour sky for $title…",
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          color = ew.dust,
        )
      }
    } else if (!errorMessage.isNullOrBlank() && genrePage == null) {
      Text(
        text = errorMessage,
        style = MaterialTheme.typography.bodyMedium,
        color = ew.lacquerText,
      )
    }

    // Interactive 24h Sky Dial
    if (subFiltered.isNotEmpty()) {
      GenreSkyDial(
        stations = subFiltered,
        selectedHour = selectedHour,
        playingUuid = roomState.station?.uuid,
        onToggleHour = { h -> selectedHour = if (selectedHour == h) null else h },
        onTapStation = onTuneStation,
      )
    }

    // Play / Surprise buttons
    if (hourListed.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .background(ew.lacquer)
            .clickable { onTuneStation(hourListed.first()) }
            .padding(vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "PLAY ONE LIVE NOW",
            style = MaterialTheme.typography.labelLarge,
            color = ew.onLacquer,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.foilLine)
            .clickable { onTuneStation(hourListed.random()) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "SURPRISE ME",
            style = MaterialTheme.typography.labelLarge,
            color = ew.foil,
          )
        }
      }
    }

    // Subgenres
    if (subgenres.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "SUBGENRES",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SubgenreChip(
            label = "All of it · ${allStations.size}",
            selected = selectedSubgenre == null,
            onClick = {
              selectedSubgenre = null
              selectedHour = null
            },
          )
          subgenres.forEach { sg ->
            SubgenreChip(
              label = "${sg.name} · ${sg.stationIds.size}",
              selected = selectedSubgenre == sg.name,
              onClick = {
                selectedSubgenre = if (selectedSubgenre == sg.name) null else sg.name
                selectedHour = null
              },
            )
          }
        }
      }
    }

    // Live now station rows
    if (hourListed.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "LIVE NOW (${hourListed.size})",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        hourListed.take(24).forEach { st ->
          val active = roomState.station?.uuid == st.uuid
          val hc = st.localHourAndClock()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(if (active) ew.hide else ew.leather)
              .border(1.dp, if (active) ew.lacquer else ew.rule)
              .clickable { onTuneStation(st) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StationPlate(faviconUrl = st.favicon, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = st.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (active) ew.lacquerText else ew.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (st.placeLabel.isNotBlank()) {
                Text(
                  text = st.placeLabel,
                  style = MaterialTheme.typography.bodySmall,
                  color = ew.dust,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (hc != null) {
              Text(
                text = hc.second,
                fontFamily = AzeretMonoFamily,
                fontSize = 11.sp,
                color = ew.foil,
              )
            }
          }
        }
      }
    }

    // Other skies
    val others = genrePage?.others.orEmpty()
    if (others.isNotEmpty()) {
      HomeGenreStrip(
        genres = others,
        title = "OTHER SKIES",
        onSelectGenre = { tile -> onOpenGenre(tile.slug) },
      )
    }
  }
}

@Composable
private fun SubgenreChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = Modifier
      .border(1.dp, if (selected) ew.foil else ew.rule)
      .background(if (selected) ew.foilWash else ew.leather)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = if (selected) ew.foil else ew.bone,
    )
  }
}

/**
 * Interactive 24-hour Genre Sky Dial plotting stations with true coordinates by solar hour.
 */
@Composable
fun GenreSkyDial(
  stations: List<Station>,
  selectedHour: HourBucket?,
  playingUuid: String?,
  onToggleHour: (HourBucket) -> Unit,
  onTapStation: (Station) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  val hourCounts = remember(stations) {
    val map = HourBucket.entries.associateWith { 0 }.toMutableMap()
    stations.forEach { st ->
      st.localHourAndClock()?.first?.let { b -> map[b] = (map[b] ?: 0) + 1 }
    }
    map
  }

  val spotted = remember(stations) {
    val raw = stations.mapNotNull { st ->
      if (!st.hasCoordinates) return@mapNotNull null
      val hc = st.localHourAndClock() ?: return@mapNotNull null
      val x = skyX(hc.second) ?: return@mapNotNull null
      val y = skyY(st.uuid)
      Triple(st, hc.first, com.elsewheremusic.app.data.SkyPoint(x, y))
    }
    val adjusted = spreadLights(raw.map { it.third })
    raw.mapIndexed { idx, item -> Triple(item.first, item.second, adjusted[idx]) }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, ew.foilLine)
      .background(ew.leather),
  ) {
    // Hour bucket selector strip across top
    Row(modifier = Modifier.fillMaxWidth()) {
      HourBucket.entries.forEach { bucket ->
        val count = hourCounts[bucket] ?: 0
        val isSelected = selectedHour == bucket
        val tint = when (bucket) {
          HourBucket.DAWN -> ew.hourDawn
          HourBucket.MIDDAY -> ew.hourMidday
          HourBucket.DUSK -> ew.hourDusk
          HourBucket.NIGHT -> ew.hourNight
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .background(if (isSelected) tint.copy(alpha = 0.22f) else Color.Transparent)
            .border(0.5.dp, ew.rule)
            .clickable(enabled = count > 0) { onToggleHour(bucket) }
            .padding(vertical = 7.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${bucket.label.uppercase()} · $count",
            fontFamily = AzeretMonoFamily,
            fontSize = 9.sp,
            color = when {
              isSelected -> tint
              count > 0 -> ew.bone
              else -> ew.dust.copy(alpha = 0.45f)
            },
          )
        }
      }
    }

    // 24h Band Canvas + Clickable Lights
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(142.dp),
    ) {
      val fieldW = maxWidth
      val fieldH = 122.dp

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(fieldH),
      ) {
        val w = size.width
        val h = size.height
        val bands = listOf(
          Triple(0f, 5f / 24f, ew.hourNight),
          Triple(5f / 24f, 9f / 24f, ew.hourDawn),
          Triple(9f / 24f, 17f / 24f, ew.hourMidday),
          Triple(17f / 24f, 21f / 24f, ew.hourDusk),
          Triple(21f / 24f, 1f, ew.hourNight),
        )
        bands.forEach { (from, to, col) ->
          drawRect(
            color = col.copy(alpha = 0.10f),
            topLeft = Offset(w * from, 0f),
            size = Size(w * (to - from), h),
          )
        }
        // Subtle 6h grid dividers
        listOf(0.25f, 0.5f, 0.75f).forEach { gx ->
          drawLine(
            color = ew.rule,
            start = Offset(w * gx, 0f),
            end = Offset(w * gx, h),
            strokeWidth = 1.dp.toPx(),
          )
        }
      }

      // Placed station lights
      spotted.forEach { (st, bucket, pt) ->
        val isActive = st.uuid == playingUuid
        val dimmed = selectedHour != null && bucket != selectedHour
        val dotColor = when {
          isActive -> ew.lacquer
          bucket == HourBucket.DAWN -> ew.hourDawn
          bucket == HourBucket.MIDDAY -> ew.hourMidday
          bucket == HourBucket.DUSK -> ew.hourDusk
          else -> ew.hourNight
        }
        val px = (fieldW.value - 22f) * (pt.x / 100f)
        val py = (fieldH.value - 22f) * (pt.y / 100f)
        Box(
          modifier = Modifier
            .offset(x = px.dp, y = py.dp)
            .size(22.dp)
            .alpha(if (dimmed) 0.25f else 1f)
            .clickable { onTapStation(st) },
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(if (isActive) 11.dp else 7.dp)
              .clip(CircleShape)
              .background(dotColor)
              .then(if (isActive) Modifier.border(1.5.dp, ew.foil, CircleShape) else Modifier),
          )
        }
      }

      // Bottom 00 · 06 · 12 · 18 axis
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(ew.ink.copy(alpha = 0.8f))
          .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        listOf("00", "06", "12", "18").forEach { tick ->
          Text(
            text = tick,
            fontFamily = AzeretMonoFamily,
            fontSize = 9.sp,
            color = ew.dust,
          )
        }
      }
    }
  }
}

@Composable
fun AboutOverlay(
  isDarkAtmosphere: Boolean,
  onToggleAtmosphere: () -> Unit,
  onStartTour: () -> Unit,
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val context = LocalContext.current
  val steps = listOf(
    "Land" to "Tap Listen live, or pick an hour (dawn, midday, dusk or night) and I’ll find a live station where it is that hour right now.",
    "Listen, and get stamped" to "It’s a real station on the air in another city. Stay a minute and I’ll stamp the city in your passport. No streaks, no scores.",
    "Send a ticket" to "Found a good one? Send a friend a ticket. One tap, and they land on the same station you’re hearing.",
    "Ask me things" to "Tap me any time. I’ll tell you the hour there, what you’re hearing, or notes from my notebook. I never invent a song title.",
    "Always free" to "The stations come from open radio directories. Some streams drop out; I skip them and find you another. The radio stays free.",
  )
  val whereItems = listOf(
    "Elsewhere" to "The Departures Hall. Pick an hour, an artist, a sound, or search the live board.",
    "Atlas" to "Browse countries and open local departures by place.",
    "Desk" to "What’s on the air right now: the city clock, tags, and my notebook.",
    "Passport" to "Your stamps: every city where you’ve stayed for sixty seconds. Below them, the stations you’ve kept with the heart.",
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "HOW IT WORKS",
        style = MaterialTheme.typography.labelMedium,
        color = ew.foil,
      )
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = "CLOSE ×",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
    }

    Text(
      text = "Live radio from someone else’s now.",
      fontFamily = NewsreaderFamily,
      fontStyle = FontStyle.Italic,
      fontSize = 32.sp,
      lineHeight = 36.sp,
      color = ew.bone,
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.leather)
        .border(1.dp, ew.foilLine)
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AnimatedKeeper(pose = KeeperPose.IDLE, size = 68.dp, showPlate = true)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Papers, please. Kidding. Come in, you’ve landed.",
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 18.sp,
          color = ew.bone,
        )
        Text(
          text = "I keep the desk at Elsewhere.",
          style = MaterialTheme.typography.bodySmall,
          color = ew.dust,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .background(ew.lacquer)
          .clickable { onStartTour() }
          .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "SHOW ME AROUND →",
          style = MaterialTheme.typography.labelLarge,
          color = ew.onLacquer,
        )
      }
      Box(
        modifier = Modifier
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onToggleAtmosphere)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isDarkAtmosphere) "DAY EDITION" else "NIGHT EDITION",
          style = MaterialTheme.typography.labelLarge,
          color = ew.foil,
        )
      }
    }

    Text(
      text = "WHERE THINGS ARE",
      style = MaterialTheme.typography.labelSmall,
      color = ew.foil,
    )
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.rule),
    ) {
      whereItems.forEachIndexed { idx, (name, desc) ->
        if (idx > 0) HorizontalDivider(thickness = 1.dp, color = ew.rule)
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = name,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 18.sp,
            color = ew.bone,
          )
          Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
      }
    }

    Text(
      text = "FIVE STEPS",
      style = MaterialTheme.typography.labelSmall,
      color = ew.foil,
    )
    steps.forEachIndexed { idx, (heading, body) ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, ew.rule)
          .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = String.format("%02d", idx + 1),
          fontFamily = AzeretMonoFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = ew.foil,
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = heading.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ew.foil,
          )
          Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = ew.bone,
          )
        }
      }
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "A MIRAI SEASONS GROUP LLC RELEASE",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
          "miraiseasonsgroup.com ↗" to "https://miraiseasonsgroup.com/",
          "Privacy ↗" to "https://miraiseasonsgroup.com/privacy/",
          "Terms ↗" to "https://miraiseasonsgroup.com/terms/",
        ).forEach { (text, url) ->
          Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = ew.foil,
            modifier = Modifier
              .border(1.dp, ew.rule)
              .clickable {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
              }
              .padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}
