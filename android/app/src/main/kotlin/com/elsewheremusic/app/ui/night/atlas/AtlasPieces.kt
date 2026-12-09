package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily

internal val AtlasCorner = RoundedCornerShape(2.dp)

/** Same inset for every register rule, from the screen edge to the right. */
internal val RegisterDividerInset = 16.dp

@Composable
internal fun rememberPressScaleState(interaction: MutableInteractionSource): State<Float> {
  val pressed by interaction.collectIsPressedAsState()
  val reduced = LocalReducedMotion.current
  return animateFloatAsState(
    targetValue = if (pressed && !reduced) 0.97f else 1f,
    animationSpec = if (reduced) snap() else tween(180, easing = SettleEasing),
    label = "press",
  )
}

@Composable
internal fun rememberPressScale(interaction: MutableInteractionSource): Float =
  rememberPressScaleState(interaction).value

internal fun Modifier.pressScale(scale: Float): Modifier = graphicsLayer {
  scaleX = scale
  scaleY = scale
}

/** Reads the animated scale in draw, so the press does not recompose the row. */
internal fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer {
  val value = scale.value
  scaleX = value
  scaleY = value
}

@Composable
internal fun RegisterDivider(modifier: Modifier = Modifier) {
  Box(
    modifier
      .padding(start = RegisterDividerInset)
      .fillMaxWidth()
      .height(1.dp)
      .background(LocalElsewhereColors.current.rule),
  )
}

@Composable
internal fun CountBar(
  share: Float,
  modifier: Modifier = Modifier,
  tint: Color = LocalElsewhereColors.current.dust,
) {
  val fraction = share.coerceIn(0f, 1f)
  Box(
    modifier
      .fillMaxWidth()
      .height(3.dp)
      .background(LocalElsewhereColors.current.rule),
  ) {
    if (fraction > 0f) {
      Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(tint))
    }
  }
}

@Composable
internal fun RegisterSearch(
  query: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val focus = LocalFocusManager.current
  var focused by remember { mutableStateOf(false) }
  BasicTextField(
    value = query,
    onValueChange = onQueryChange,
    modifier = modifier
      .fillMaxWidth()
      .padding(start = 16.dp, top = 14.dp, end = 16.dp)
      .background(colors.hide)
      .border(1.dp, if (focused) colors.foil else colors.rule)
      .onFocusChanged { focused = it.isFocused }
      .semantics { contentDescription = "Search countries" },
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.bone),
    cursorBrush = SolidColor(colors.foil),
    singleLine = true,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    decorationBox = { inner ->
      Column(Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = if (focused) colors.foilText else colors.dust,
            modifier = Modifier.size(20.dp),
          )
          Box(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (query.isEmpty()) {
              Text(
                text = "A country or its code",
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontFamily = NewsreaderFamily,
                  fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                ),
                color = colors.dust,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            inner()
          }
          if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = colors.dust)
            }
          }
        }
      }
    },
  )
}

@Composable
internal fun AtlasChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScaleState(interaction)
  Box(
    modifier = modifier
      .heightIn(min = 48.dp)
      .pressScale(scale)
      .border(1.dp, if (selected) colors.foil else colors.rule, AtlasCorner)
      .background(if (selected) colors.foil else colors.ink, AtlasCorner)
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .semantics { stateDescription = if (selected) "Selected" else "Not selected" }
      .padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) colors.ink else colors.dust,
      style = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun AtlasMessage(
  message: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  kicker: String? = null,
) {
  val colors = LocalElsewhereColors.current
  Column(
    modifier = modifier.padding(horizontal = 16.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (kicker != null) {
      Box(Modifier.size(width = 22.dp, height = 1.dp).background(colors.foil))
      SectionLabel(kicker)
    }
    Text(
      text = message,
      color = if (kicker != null) colors.bone else colors.dust,
      style = MaterialTheme.typography.headlineSmall.copy(fontSize = 16.sp, lineHeight = 22.sp),
    )
    if (actionLabel != null && onAction != null) {
      Box(
        modifier = Modifier
          .heightIn(min = 48.dp)
          .border(1.dp, colors.foilLine, AtlasCorner)
          .clickable(onClick = onAction, role = Role.Button)
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(text = actionLabel, color = colors.foilText, style = MaterialTheme.typography.titleSmall)
      }
    }
  }
}

@Composable
internal fun RegisterSkeleton(rows: Int, plate: Boolean, modifier: Modifier = Modifier) {
  val colors = LocalElsewhereColors.current
  val rowHeight = if (plate) 72.dp else 64.dp
  val mark = if (plate) 48.dp else 28.dp
  val markHeight = if (plate) 48.dp else 18.dp
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = 8.dp)
      .semantics { contentDescription = "Loading the register" },
  ) {
    repeat(rows) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = rowHeight)
          .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(Modifier.size(mark, markHeight).background(colors.hide))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(Modifier.fillMaxWidth(0.62f).height(12.dp).background(colors.hide))
          if (!plate) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(colors.rule))
          }
        }
        Box(Modifier.size(width = 48.dp, height = 12.dp).background(colors.leather))
      }
      RegisterDivider()
    }
  }
}
