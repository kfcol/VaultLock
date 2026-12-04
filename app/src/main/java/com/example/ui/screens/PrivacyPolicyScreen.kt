package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.StatusPill

@Composable
fun PrivacyPolicyScreen(
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(contentType = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("privacy_policy_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Privacy & Legal",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Icon(
                imageVector = Icons.Filled.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
            }
            Text(
              text = "Privacy Policy, permission disclosures, and terms of use.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(contentType = "offline_commitment_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("privacy_commitment_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "100% On-Device Privacy",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              StatusPill(
                text = "OFFLINE",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                dotColor = MaterialTheme.colorScheme.secondary,
              )
            }
            Text(
              text =
                "Allagí operates strictly locally on your device. It has no user accounts, no cloud backend, no analytics, no ad networks, and no third-party tracking. Nothing about your app lists, schedules, or usage ever leaves your phone.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      item(contentType = "local_data_card") {
        LegalSectionCard(
          icon = Icons.Filled.Lock,
          iconTint = MaterialTheme.colorScheme.primary,
          title = "Privacy Policy — Local Data Stored",
          subtitle = "What Allagí stores privately on your phone to work reliably.",
          bullets =
            listOf(
              LegalBullet(
                heading = "App Lists, Schedules & Preferences",
                body =
                  "Your allowlists, blocklists, repeating schedules, drawer folders, and theme/rule settings are saved locally in Android's encrypted-at-rest app sandbox.",
              ),
              LegalBullet(
                heading = "Deactivation Password Security",
                body =
                  "If you set a deactivation password, Allagí stores only a random cryptographic salt and one-way SHA-256/PBKDF2 hash locally — never your plaintext password.",
              ),
              LegalBullet(
                heading = "Lock Event Log (Capped at 10 Sessions)",
                body =
                  "Records only local timestamps, active rule names, and trigger app/action labels for your 10 most recent lock sessions to help troubleshoot unintended locks. Older sessions are pruned automatically.",
              ),
              LegalBullet(
                heading = "Optional JSON Backups",
                body =
                  "Backup files are generated only when you tap Export in Settings and saved directly to the location you choose via Android's document picker.",
              ),
            ),
        )
      }

      item(contentType = "permissions_disclosure_card") {
        LegalSectionCard(
          icon = Icons.Filled.Security,
          iconTint = MaterialTheme.colorScheme.secondary,
          title = "Permissions & Data Use Disclosure",
          subtitle = "Exact purpose and strict boundaries for each Android permission.",
          bullets =
            listOf(
              LegalBullet(
                heading = "Accessibility Service (Required for Locking)",
                body =
                  "Detects foreground app launches, Home screen navigation, and window transitions during active sessions so Allagí can enforce Allowlists (returning Home & locking) or Specific App Blocking. Allagí never reads, collects, logs, or shares screen content, keystrokes, passwords, messages, or personal data.",
              ),
              LegalBullet(
                heading = "Usage Access (Optional — Focus Stats)",
                body =
                  "Reads Android's local system UsageStats history purely on-device to render Stats charts and usage-sorted app lists. Never transmitted off your phone.",
              ),
              LegalBullet(
                heading = "Device Administrator (Optional — Biometric & Screen Guard)",
                body =
                  "Used only when enabled to pause Face Unlock auto-bypass during locks and lock the screen via DevicePolicyManager (required on Android 8 and below). Can be turned off anytime in Device Setup or Android Security Settings when unlocked.",
              ),
              LegalBullet(
                heading = "Installed Launcher Apps (Query All Packages)",
                body =
                  "Used strictly on-device so you can browse and choose which installed apps belong in your Allowlists, Blocklists, and Allowed Apps Drawer.",
              ),
              LegalBullet(
                heading = "Notifications & Exact Alarms",
                body =
                  "Used to fire scheduled lock windows accurately and display the active lock session drawer shortcut and optional pre-schedule reminders.",
              ),
            ),
        )
      }

      item(contentType = "user_control_card") {
        LegalSectionCard(
          icon = Icons.Filled.DeleteOutline,
          iconTint = MaterialTheme.colorScheme.tertiary,
          title = "Your Control & Data Deletion",
          subtitle = "How to manage or erase your local data at any time.",
          bullets =
            listOf(
              LegalBullet(
                heading = "Clear Logs & Stats Anytime",
                body =
                  "Clear your Lock Event Log in Advanced Settings or reset tracked usage progress in Stats whenever you like.",
              ),
              LegalBullet(
                heading = "Revoke Permissions or Uninstall",
                body =
                  "You can revoke any permission in Device Setup or Android Settings, and uninstalling Allagí permanently deletes all local databases, logs, and preferences from your phone.",
              ),
            ),
        )
      }

      item(contentType = "terms_card") {
        LegalSectionCard(
          icon = Icons.Filled.Gavel,
          iconTint = MaterialTheme.colorScheme.primary,
          title = "Terms of Use & Safety Notice",
          subtitle = "Important expectations for voluntary focus locks.",
          bullets =
            listOf(
              LegalBullet(
                heading = "Responsible Self-Lock Configuration",
                body =
                  "Allagí is a voluntary focus and digital wellbeing tool. Always verify your selected allowlist, emergency exemptions, and schedules, and store your Deactivation Password safely if you enable one.",
              ),
              LegalBullet(
                heading = "Emergency Access",
                body =
                  "With Pre-Allowed Exemptions enabled (default on), your system phone dialer and active keyboards remain permitted during locks so emergency calls stay reachable.",
              ),
              LegalBullet(
                heading = "Warranty Disclaimer",
                body =
                  "Allagí is provided \"as is\" without warranties of any kind. To the maximum extent permitted by applicable law, the developer is not liable for missed alerts, device-OEM battery restrictions, or self-configured lockouts.",
              ),
            ),
        )
      }

      item(contentType = "about_legal_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("privacy_about_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Legal & App Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Text(
              text = "Allagí v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "Effective Date: December 2026 • Built with Kotlin, Android Jetpack (Room, DataStore, Navigation), and Material Design 3.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(contentType = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
    }
  }
}

private data class LegalBullet(
  val heading: String,
  val body: String,
)

@Composable
private fun LegalSectionCard(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  bullets: List<LegalBullet>,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
        )
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        bullets.forEach { bullet ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Box(
              modifier =
                Modifier.padding(top = 7.dp)
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(iconTint)
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = bullet.heading,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = bullet.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
