package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Small, unobtrusive question-mark button with a full 48dp accessible touch target.
 */
@Composable
fun ListTypesHelpIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "list_types_help_button",
) {
  IconButton(
    onClick = onClick,
    modifier = modifier.testTag(testTag),
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.size(30.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
          contentDescription = "Explain Allowlist vs Blocklist",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(17.dp),
        )
      }
    }
  }
}

/**
 * Simple, plain-language explanation comparing Allowlists and Blocklists.
 */
@Composable
fun ListTypesHelpDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("list_types_help_dialog"),
    icon = {
      Icon(
        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "Allowlist vs Blocklist",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Both list types help you stay focused — they just work in opposite ways:",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ListTypeComparisonCard(
          title = "Allowlist",
          badge = "STRICT MODE",
          summary = "Locks everything on your phone except the apps you pick.",
          details =
            "Going Home or opening any unapproved app locks your screen. Open your allowed apps from the Allowed Apps drawer.",
          example = "Example: Only allow Phone, Maps, and Spotify for deep work or sleep.",
          icon = Icons.Filled.CheckCircle,
          accentColor = MaterialTheme.colorScheme.secondary,
          badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
          badgeContent = MaterialTheme.colorScheme.onSecondaryContainer,
        )

        ListTypeComparisonCard(
          title = "Blocklist",
          badge = "FLEXIBLE MODE",
          summary = "Keeps your whole phone open except the apps you pick to block.",
          details =
            "Use your Home Screen and all other apps normally. Opening a blocked app shows a block screen or sends you Home.",
          example = "Example: Only block TikTok, Instagram, and YouTube during the day.",
          icon = Icons.Filled.Block,
          accentColor = MaterialTheme.colorScheme.error,
          badgeContainer = MaterialTheme.colorScheme.errorContainer,
          badgeContent = MaterialTheme.colorScheme.onErrorContainer,
        )

        Text(
          text = "Tip: Emergency calls and keyboards stay usable automatically.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("list_types_help_dismiss_button"),
      ) {
        Text("Got it")
      }
    },
  )
}

@Composable
private fun ListTypeComparisonCard(
  title: String,
  badge: String,
  summary: String,
  details: String,
  example: String,
  icon: ImageVector,
  accentColor: Color,
  badgeContainer: Color,
  badgeContent: Color,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        StatusPill(
          text = badge,
          containerColor = badgeContainer,
          contentColor = badgeContent,
        )
      }
      Text(
        text = summary,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = details,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = example,
        style = MaterialTheme.typography.labelSmall,
        color = accentColor,
      )
    }
  }
}
