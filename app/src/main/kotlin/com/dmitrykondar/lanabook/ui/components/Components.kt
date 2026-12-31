package com.dmitrykondar.lanabook.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.metaLine
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme
import com.dmitrykondar.lanabook.ui.theme.colors

@Composable
fun LanaIcon(@DrawableRes res: Int, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = Color.Unspecified, size: Dp = 22.dp) {
  Icon(
    painterResource(res),
    contentDescription = contentDescription,
    modifier = modifier.size(size),
    tint = if (tint == Color.Unspecified) LocalContentColor.current else tint,
  )
}

/** The round "search" style button used in screen headers. */
@Composable
fun RoundIconButton(@DrawableRes res: Int, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  IconButton(
    onClick = onClick,
    modifier = modifier.size(44.dp),
    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    LanaIcon(res, contentDescription)
  }
}

/** A knot on the thread: the done-toggle for a task. Open knots are filled with the yarn's pastel. */
@Composable
fun Knot(done: Boolean, yarn: Yarn, title: String, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 26.dp) {
  val c = yarn.colors()
  Box(
    modifier =
      modifier
        .size(44.dp)
        .clip(CircleShape)
        .clickable(role = Role.Checkbox, onClick = onToggle)
        .semantics {
          contentDescription = title
          stateDescription = if (done) "Done" else "Not done"
        },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(size)
          .clip(CircleShape)
          .background(if (done) c.ink else c.fill)
          .border(2.dp, c.ink, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (done) LanaIcon(R.drawable.ic_check, null, tint = if (LanabookTheme.colors.isDark) c.fill else Color.White, size = size * 0.6f)
    }
  }
}

/** A coloured "#tag" label. */
@Composable
fun TagChip(tag: Tag, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
  val c = (tag.yarn ?: Yarn.BLUSH).colors()
  Row(
    modifier =
      modifier
        .clip(CircleShape)
        .background(c.fill)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = 30.dp)
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text("#" + tag.name, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = c.ink)
    trailing?.invoke()
  }
}

/** A small filled pill, e.g. "Today · 12:00" or a folder path. */
@Composable
fun Pill(
  text: String,
  modifier: Modifier = Modifier,
  container: Color = MaterialTheme.colorScheme.primaryContainer,
  content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  @DrawableRes icon: Int? = null,
  dashed: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  Row(
    modifier =
      modifier
        .clip(CircleShape)
        .then(
          if (dashed) Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
          else Modifier.background(container)
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = 32.dp)
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (icon != null) LanaIcon(icon, null, tint = if (dashed) MaterialTheme.colorScheme.onSurfaceVariant else content, size = 15.dp)
    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = if (dashed) MaterialTheme.colorScheme.onSurfaceVariant else content)
  }
}

/** "DAY PAGE" style label. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
  Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(
      text.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    trailing?.invoke()
  }
}

/** The big screen header: a small eyebrow line ("31 December – 6 January") over a rounded title. */
@Composable
fun ScreenHeader(
  title: String,
  subtitle: String?,
  modifier: Modifier = Modifier,
  titleTrailing: (@Composable () -> Unit)? = null,
  below: (@Composable () -> Unit)? = null,
  action: (@Composable () -> Unit)? = null,
) {
  Row(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Top) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall)
        titleTrailing?.invoke()
      }
      below?.invoke()
    }
    action?.invoke()
  }
}

/** A task on the thread: yarn-coloured card with title and meta line. */
@Composable
fun ThreadCard(task: TaskSummary, onClick: () -> Unit, modifier: Modifier = Modifier, extraMeta: String? = null) {
  val c = task.yarn.colors()
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(c.fill)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Text(
      task.title.ifBlank { "Untitled" },
      style = MaterialTheme.typography.titleMedium,
      color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
      textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    val meta = listOfNotNull(extraMeta, task.metaLine().ifBlank { null }).joinToString(" · ")
    if (meta.isNotEmpty()) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (task.subtaskTotal > 0) LanaIcon(R.drawable.ic_subtasks, null, tint = c.ink, size = 14.dp)
        Text(meta, style = MaterialTheme.typography.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/** A task in a plain list (week, folders, inbox, search). */
@Composable
fun TaskListRow(
  task: TaskSummary,
  onToggle: () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  trailing: String? = null,
  showFolder: Boolean = true,
  subtitle: String? = null,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shadowElevation = 1.dp,
    onClick = onClick,
  ) {
    Row(Modifier.heightIn(min = 56.dp).padding(end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Knot(task.isDone, task.yarn, task.title, onToggle, size = if (task.isSubtask) 22.dp else 24.dp)
      Column(Modifier.weight(1f)) {
        Text(
          task.title.ifBlank { "Untitled" },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = MaterialTheme.typography.titleMedium.fontWeight),
          color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
          textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val meta = subtitle ?: task.metaLine(showFolder)
        if (meta.isNotBlank()) {
          Text(meta, style = MaterialTheme.typography.bodySmall, color = task.yarn.colors().ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      if (trailing != null) {
        Spacer(Modifier.width(8.dp))
        Text(
          trailing,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
  }
}

/** A tinted square with an icon, used for folders and note types. */
@Composable
fun YarnTile(@DrawableRes icon: Int, yarn: Yarn?, modifier: Modifier = Modifier, size: Dp = 32.dp) {
  val fill = yarn?.colors()?.fill ?: MaterialTheme.colorScheme.surfaceVariant
  val ink = yarn?.colors()?.ink ?: MaterialTheme.colorScheme.onSurfaceVariant
  Box(modifier.size(size).clip(RoundedCornerShape(size * 0.36f)).background(fill), contentAlignment = Alignment.Center) {
    LanaIcon(icon, null, tint = ink, size = size * 0.56f)
  }
}

/** An empty state, with the yarn-ball mascot keeping it company. */
@Composable
fun EmptyHint(title: String, body: String, modifier: Modifier = Modifier) {
  Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    YarnBall(size = 64.dp, modifier = Modifier.padding(bottom = 6.dp))
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
  }
}

/** Space so the last list item can scroll clear of the capture button. */
val FabClearance = PaddingValues(bottom = 112.dp)

@Composable fun VSpace(h: Dp) = Spacer(Modifier.height(h))

/** The Lanabook mascot: a little ball of wool. Shown only in quiet places (empty states, Inbox, capture). */
@Composable
fun YarnBall(modifier: Modifier = Modifier, size: Dp = 30.dp) {
  androidx.compose.foundation.Image(painterResource(R.drawable.ic_yarn_ball), contentDescription = null, modifier = modifier.size(size))
}

/** Progress as a row of beads: filled for done, hollow for open. */
@Composable
fun Beads(done: Int, total: Int, ink: Color, fill: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
  Row(modifier.semantics { contentDescription = "$done of $total done" }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
    repeat(total.coerceAtMost(10)) { i -> Box(Modifier.size(size).clip(CircleShape).background(if (i < done) ink else fill).border(1.5.dp, ink, CircleShape)) }
  }
}

/** The rounded back button used at the top of detail screens: "‹ Today". */
@Composable
fun BackPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier.padding(start = 12.dp)) {
    Row(Modifier.heightIn(min = 44.dp).padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
      LanaIcon(R.drawable.ic_back, null, size = 22.dp)
      Text(label, style = MaterialTheme.typography.titleSmall)
    }
  }
}
