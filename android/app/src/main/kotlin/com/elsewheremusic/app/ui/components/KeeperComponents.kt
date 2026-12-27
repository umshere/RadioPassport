package com.elsewheremusic.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ArtistChipSeed
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.ui.KeeperExchange
import com.elsewheremusic.app.ui.KeeperMurmur
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import java.time.LocalTime
import kotlinx.coroutines.delay

enum class KeeperPose(val drawableRes: Int, val plateCode: String) {
  IDLE(R.drawable.keeper_idle, "ON "),
  LISTENING(R.drawable.keeper_listening, "EAR"),
  THINKING(R.drawable.keeper_searching, "CHK"),
  SPEAKING(R.drawable.keeper_speaking, "SAY"),
  SLEEPING(R.drawable.keeper_chill, "ZZZ"),
  DELIGHT(R.drawable.keeper_found, "IN!"),
  TRAVEL(R.drawable.keeper_travel, "GO!"),
  ATLAS(R.drawable.keeper_atlas, "MAP"),
  PASSPORT(R.drawable.keeper_passport, "INK"),
  NEXTSTOP(R.drawable.keeper_nextstop, "NXT"),
}

fun resolveKeeperPose(
  isSeeking: Boolean,
  isAsking: Boolean,
  isPlaying: Boolean,
  hasMurmur: Boolean,
  isDelight: Boolean,
  localHour: Int = LocalTime.now().hour,
): KeeperPose = when {
  isDelight -> KeeperPose.DELIGHT
  isAsking || isSeeking -> KeeperPose.THINKING
  hasMurmur -> KeeperPose.SPEAKING
  isPlaying -> KeeperPose.LISTENING
  localHour in 0..4 -> KeeperPose.SLEEPING
  else -> KeeperPose.IDLE
}

/**
 * The Keeper of the Passport with stepped Solari-board animations:
 * - Mechanical 4-step flap-in on pose change
 * - Two-step idle/speaking bob
 * - Quick mechanical hop on poke/stamp
 * - 3-cell desk plate indicating state
 */
@Composable
fun AnimatedKeeper(
  pose: KeeperPose,
  size: Dp = 64.dp,
  pokeTick: Int = 0,
  showPlate: Boolean = true,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  var flapScaleY by remember { mutableFloatStateOf(1f) }
  var hopDp by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(pose) {
    val steps = floatArrayOf(0.12f, 0.42f, 0.76f, 1f)
    for (s in steps) {
      flapScaleY = s
      delay(60L)
    }
  }

  LaunchedEffect(pokeTick) {
    if (pokeTick > 0) {
      hopDp = -6f
      delay(90L)
      hopDp = -2f
      delay(70L)
      hopDp = 0f
    }
  }

  val bobTransition = rememberInfiniteTransition(label = "keeperBob")
  val bobPhase by bobTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = if (pose == KeeperPose.SPEAKING) 600 else 2600,
        easing = LinearEasing,
      ),
      repeatMode = RepeatMode.Restart,
    ),
    label = "keeperBobPhase",
  )
  val bobOffsetDp = when (pose) {
    KeeperPose.IDLE, KeeperPose.SPEAKING -> if (bobPhase < 0.5f) 0f else -2f
    else -> 0f
  }

  val clickMod = if (onClick != null) {
    Modifier.clickable(onClick = onClick)
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .size(size)
      .then(clickMod)
      .semantics { contentDescription = "The Keeper of the Passport" },
  ) {
    Image(
      painter = painterResource(pose.drawableRes),
      contentDescription = null,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleY = flapScaleY
          transformOrigin = TransformOrigin(0.5f, 1f)
          translationY = (bobOffsetDp + hopDp).dp.toPx()
        },
      contentScale = ContentScale.Fit,
    )

    if (showPlate && size >= 52.dp) {
      val cellW = (size.value * 0.105f).coerceIn(6f, 10f).dp
      val cellH = (size.value * 0.145f).coerceIn(9f, 14f).dp
      Box(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 2.dp, bottom = 2.dp)
          .background(ew.ink)
          .border(1.dp, ew.foilLine)
          .padding(horizontal = 2.dp, vertical = 1.dp),
      ) {
        FlipBoard(
          text = pose.plateCode,
          cellWidth = cellW,
          cellHeight = cellH,
          fontSize = (size.value * 0.095f).coerceIn(6.5f, 9f).sp,
          textColor = ew.foil,
          borderColor = ew.rule,
          tileBg = ew.ink,
          maxChars = 3,
          animate = true,
        )
      }
    }
  }
}

/** Smooth 2dp foil passage bar sweeping beneath the SiteBar during network loads. */
@Composable
fun PassageBar(
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  if (!visible) return
  val transition = rememberInfiniteTransition(label = "passageSweep")
  val progress by transition.animateFloat(
    initialValue = -0.35f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1250, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "passageProgress",
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(2.dp)
      .background(ew.rule),
  ) {
    val barWidth = maxWidth * 0.35f
    val xOffset = maxWidth * progress
    Box(
      modifier = Modifier
        .offset(x = xOffset)
        .width(barWidth)
        .height(2.dp)
        .background(ew.foil),
    )
  }
}

/** First-impression cold-start view when catalog has not yet cached. */
@Composable
fun InitialBoardingView(
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  var flipPhase by remember { mutableIntStateOf(0) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(2200L)
      flipPhase = (flipPhase + 1) % 2
    }
  }
  val titleText = if (flipPhase == 0) "TUNING ELSEWHERE" else "READING THE BOARD"

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          0.0f to lerp(ew.ink, ew.hourDusk, 0.14f),
          0.55f to ew.ink,
          1.0f to ew.ink,
        ),
      )
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      AnimatedKeeper(
        pose = KeeperPose.TRAVEL,
        size = 88.dp,
        showPlate = true,
      )
      FlipBoard(
        text = titleText,
        cellWidth = 15.dp,
        cellHeight = 24.dp,
        fontSize = 13.sp,
        textColor = ew.foil,
        borderColor = ew.rule,
        maxChars = 17,
        animate = true,
      )
      Text(
        text = "Checking the frequencies around the world…",
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 16.sp,
        color = ew.dust,
      )
    }
  }
}

/**
 * Interactive 5-step Departures Hall tour led by the Keeper.
 * Strictly avoids banned marketing words.
 */
@Composable
fun TourCard(
  step: Int,
  artistPick: ArtistChipSeed?,
  genrePick: GenreTile?,
  onBoardArtist: (ArtistChipSeed) -> Unit,
  onOpenGenre: (GenreTile) -> Unit,
  onStartListening: () -> Unit,
  onNext: () -> Unit,
  onPrev: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  val clamped = step.coerceIn(0, 4)
  val pose = when (clamped) {
    0 -> KeeperPose.SPEAKING
    1 -> KeeperPose.DELIGHT
    2 -> KeeperPose.TRAVEL
    3 -> KeeperPose.ATLAS
    else -> KeeperPose.PASSPORT
  }
  val title = when (clamped) {
    0 -> "The Arrival Sky"
    1 -> "Made for one artist"
    2 -> "By sound"
    3 -> "Hours & the Atlas"
    else -> "Sixty seconds for a stamp"
  }
  val line = when (clamped) {
    0 -> "Every city on the board keeps its own sun, moon, and split-flap clock. Tap Listen live whenever you’re ready."
    1 -> artistPick?.let {
      "A stream dedicated to one musician — ${it.label} is live right now. Tap any face to open their poster and hear them."
    } ?: "Tap any square portrait to open a musician’s poster, notebook cards, and live stream."
    2 -> genrePick?.let {
      "Each record sleeve opens a 24-hour sound sky. ${it.name} has ${it.count} live right now, lit at their local hour."
    } ?: "Each record sleeve opens a 24-hour sound sky, with stations placed by local hour."
    3 -> "Choose Dawn, Midday, Dusk, or Night to filter by local clock, or open Atlas to travel country by country."
    else -> "Stay a full minute on any station and I’ll stamp its city in your passport. Free always — no streaks, no scores."
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 10.dp)
      .background(ew.leather)
      .border(1.dp, ew.foilLine),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.dp)
        .background(ew.foil),
    )
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${String.format("%02d", clamped + 1)} / 05 · THE KEEPER’S TOUR",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          letterSpacing = 1.4.sp,
          color = ew.foil,
        )
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(
            text = "SKIP",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AnimatedKeeper(
          pose = pose,
          size = 64.dp,
          showPlate = true,
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = title,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 20.sp,
            color = ew.bone,
          )
          Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (clamped == 0) {
            Box(
              modifier = Modifier
                .background(ew.lacquer)
                .clickable {
                  onDismiss()
                  onStartListening()
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = "Listen live →",
                style = MaterialTheme.typography.labelSmall,
                color = ew.onLacquer,
              )
            }
          } else if (clamped == 1 && artistPick != null) {
            Box(
              modifier = Modifier
                .border(1.dp, ew.foilLine)
                .clickable {
                  onDismiss()
                  onBoardArtist(artistPick)
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = "BOARD IT",
                style = MaterialTheme.typography.labelSmall,
                color = ew.foil,
              )
            }
          } else if (clamped == 2 && genrePick != null) {
            Box(
              modifier = Modifier
                .border(1.dp, ew.foilLine)
                .clickable {
                  onDismiss()
                  onOpenGenre(genrePick)
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = "OPEN SKY",
                style = MaterialTheme.typography.labelSmall,
                color = ew.foil,
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (clamped > 0) {
            Box(
              modifier = Modifier
                .border(1.dp, ew.rule)
                .clickable(onClick = onPrev)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = "BACK",
                style = MaterialTheme.typography.labelSmall,
                color = ew.dust,
              )
            }
          }
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLineStrong)
              .background(ew.foilWash)
              .clickable(onClick = onNext)
              .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = if (clamped >= 4) "FINISH" else "NEXT →",
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
          }
        }
      }
    }
  }
}

/**
 * Free-floating edge Keeper with unasked murmur speech bubble.
 */
@Composable
fun FloatingKeeperOverlay(
  pose: KeeperPose,
  pokeTick: Int,
  murmur: KeeperMurmur?,
  onTapKeeper: () -> Unit,
  onTapMurmur: () -> Unit,
  onDismissMurmur: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (murmur != null) {
      Column(
        modifier = Modifier
          .widthIn(min = 170.dp, max = 236.dp)
          .background(ew.leather)
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onTapMurmur)
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (murmur.fromNotebook) "OUT OF MY NOTEBOOK" else "THE KEEPER",
            fontFamily = AzeretMonoFamily,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            color = ew.foil,
          )
          Text(
            text = "×",
            fontFamily = AzeretMonoFamily,
            fontSize = 13.sp,
            color = ew.dust,
            modifier = Modifier
              .clickable(onClick = onDismissMurmur)
              .padding(horizontal = 4.dp),
          )
        }
        Text(
          text = murmur.text,
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 14.sp,
          lineHeight = 18.sp,
          color = ew.bone,
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Box(
      modifier = Modifier
        .background(ew.ink.copy(alpha = 0.85f))
        .border(1.dp, ew.foilLine)
        .padding(3.dp),
    ) {
      AnimatedKeeper(
        pose = pose,
        size = 56.dp,
        pokeTick = pokeTick,
        showPlate = true,
        onClick = onTapKeeper,
      )
    }
  }
}

/**
 * Full-screen Keeper's Counter sheet (`ActiveOverlay.KEEPER_SHEET`), mirroring KeeperCounter.tsx.
 */
@Composable
fun KeeperCounterSheet(
  roomState: RoomState,
  fallbackStation: com.elsewheremusic.app.data.Station?,
  keeperPose: KeeperPose,
  keeperHushed: Boolean,
  keeperHistory: List<KeeperExchange>,
  isAskingKeeper: Boolean,
  onAskKeeper: (String) -> Unit,
  onPokeKeeper: () -> Unit,
  onToggleHush: () -> Unit,
  onOpenDesk: () -> Unit,
  onShareTicket: (com.elsewheremusic.app.data.Station) -> Unit,
  onSurpriseMe: () -> Unit,
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val station = roomState.station ?: fallbackStation
  val solar = station?.solarSky()
  var draft by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.leather)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AnimatedKeeper(
          pose = keeperPose,
          size = 52.dp,
          showPlate = true,
          onClick = onPokeKeeper,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "THE KEEPER",
            style = MaterialTheme.typography.labelMedium,
            color = ew.foil,
          )
          Text(
            text = if (station != null) {
              listOfNotNull(station.primaryCity, solar?.clock).joinToString(" · ")
            } else {
              "At the counter"
            },
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (roomState.station != null) {
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable(onClick = onOpenDesk)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = "THE DESK →",
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
          }
        }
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
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    // Current line or lead
    val leadLine = when {
      keeperHistory.isNotEmpty() -> keeperHistory.first().answer
      keeperHushed -> "I’m keeping quiet, as asked. Ask, and I’ll answer."
      roomState.station != null -> "Where, when, who. I’ll tell you what I know and say when I don’t."
      else -> "Pick a city and press play — or ask me how Elsewhere works."
    }
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.ink)
        .border(1.dp, ew.foilLine)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val fromNotebook = keeperHistory.firstOrNull()?.fromNotebook ?: false
      Text(
        text = if (fromNotebook) "OUT OF MY NOTEBOOK · NOT THE STATION’S WORD" else "THE KEEPER’S COUNTER",
        fontFamily = AzeretMonoFamily,
        fontSize = 9.sp,
        letterSpacing = 1.3.sp,
        color = if (fromNotebook) ew.foil else ew.ether,
      )
      Text(
        text = if (isAskingKeeper) "Let me check the board…" else leadLine,
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = ew.bone,
      )
    }

    // Moves strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .border(1.dp, ew.foilLine)
          .clickable(enabled = !isAskingKeeper) { onAskKeeper("What’s playing?") }
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text(
          text = "What’s this song?",
          style = MaterialTheme.typography.bodySmall,
          color = ew.foil,
        )
      }
      Box(
        modifier = Modifier
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onSurpriseMe)
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text(
          text = "More like this",
          style = MaterialTheme.typography.bodySmall,
          color = ew.foil,
        )
      }
      if (station != null) {
        Box(
          modifier = Modifier
            .border(1.dp, ew.foilLine)
            .clickable { onShareTicket(station) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Text(
            text = "Send a friend a ticket ↗",
            style = MaterialTheme.typography.bodySmall,
            color = ew.bone,
          )
        }
      }
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onToggleHush)
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text(
          text = if (keeperHushed) "Speak up again" else "Quiet, please",
          style = MaterialTheme.typography.bodySmall,
          color = ew.dust,
        )
      }
    }

    // Question box
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .background(ew.ink)
          .border(1.dp, ew.rule)
          .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (draft.isEmpty()) {
          Text(
            text = "Ask me: where, when, who…",
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
        BasicTextField(
          value = draft,
          onValueChange = { draft = it },
          singleLine = true,
          textStyle = TextStyle(color = ew.bone, fontSize = 14.sp),
          cursorBrush = SolidColor(ew.foil),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      Box(
        modifier = Modifier
          .height(44.dp)
          .background(ew.lacquer)
          .clickable(enabled = draft.isNotBlank() && !isAskingKeeper) {
            val q = draft.trim()
            draft = ""
            onAskKeeper(q)
          }
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isAskingKeeper) "…" else "ASK",
          style = MaterialTheme.typography.labelLarge,
          color = ew.onLacquer,
        )
      }
    }

    // Recent notebook history
    if (keeperHistory.size > 1) {
      Text(
        text = "EARLIER AT THE DESK",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
      keeperHistory.drop(1).forEach { entry ->
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ew.rule)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = entry.question,
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
          Text(
            text = entry.answer,
            style = MaterialTheme.typography.bodySmall,
            color = ew.bone,
          )
        }
      }
    }
  }
}
