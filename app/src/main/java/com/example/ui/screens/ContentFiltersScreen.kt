package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayDisabled
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppListEntity
import com.example.data.ContentFilterRuleEntity
import com.example.data.ContentFilterRuleType
import com.example.data.ContentFilterScopeMode
import com.example.domain.PermissionStatusHelper
import com.example.service.ContentFilterInspector
import com.example.ui.ExpansionUiState
import com.example.ui.VaultLockUiState
import com.example.ui.components.BackToTopButton
import com.example.ui.components.PermissionRequirementDialog
import com.example.ui.components.PermissionRequirementKind
import com.example.ui.components.PermissionRequirementRequest
import com.example.ui.components.SingleLineFitText
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentFiltersScreen(
  uiState: VaultLockUiState,
  expansionState: ExpansionUiState,
  onBack: () -> Unit,
  onOpenSetup: () -> Unit,
  onSaveRule: (ContentFilterRuleEntity) -> Unit,
  onToggleRule: (Long, Boolean) -> Unit,
  onDeleteRule: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val rules = expansionState.contentFilterRules
  val feedRules = rules.filter { it.ruleType == ContentFilterRuleType.FEED_BLOCK }
  val webAndKeywordRules = rules.filter { it.ruleType != ContentFilterRuleType.FEED_BLOCK }

  var showAddRuleDialog by remember { mutableStateOf(false) }
  var editingRule by remember { mutableStateOf<ContentFilterRuleEntity?>(null) }
  var addRuleScope by remember { mutableStateOf(ContentFilterScopeMode.DURING_LOCK) }
  var websitePresetScope by remember { mutableStateOf(ContentFilterScopeMode.DURING_LOCK) }
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequirementRequest?>(null) }

  fun requireAccessibilityForFilter(featureName: String): Boolean {
    if (PermissionStatusHelper.isAccessibilityServiceEnabled(context)) return true
    pendingPermissionRequest =
      PermissionRequirementRequest(
        kind = PermissionRequirementKind.ACCESSIBILITY,
        featureName = featureName,
        detail =
          "Allagí's Accessibility Service must be enabled to inspect browser URLs, page keywords, and short-form video feeds.",
      )
    return false
  }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

  BackHandler(onBack = onBack)

  val feedPresets =
    remember {
      listOf(
        ContentFilterInspector.FEED_YOUTUBE_SHORTS to "YouTube Shorts",
        ContentFilterInspector.FEED_INSTAGRAM_REELS to "Instagram Reels",
        ContentFilterInspector.FEED_TIKTOK to "TikTok Feeds",
        ContentFilterInspector.FEED_FACEBOOK_REELS to "Facebook Reels",
        ContentFilterInspector.FEED_SNAPCHAT_SPOTLIGHT to "Snapchat Spotlight",
      )
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      state = listState,
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("content_filters_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            SingleLineFitText(
              text = "Content & Feed Filters",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              minFontSizeRatio = 0.65f,
            )
            Text(
              text = "100% offline feed, domain & keyword blocking.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = {
              editingRule = null
              showAddRuleDialog = true
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("add_content_filter_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            SingleLineFitText("Add")
          }
        }
      }

      if (!uiState.systemStatus.isAccessibilityEnabled) {
        item(key = "a11y_banner") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = "Accessibility Service Required",
                  style = MaterialTheme.typography.titleSmall,
                )
              }
              Text(
                text =
                  "Content and short-form feed blocking inspects visible app titles and browser address bars locally via Android Accessibility — no VPN or cloud proxy required.",
                style = MaterialTheme.typography.bodySmall,
              )
              OutlinedButton(onClick = onOpenSetup, shape = RoundedCornerShape(10.dp)) {
                Text("Open Device Setup")
              }
            }
          }
        }
      }

      // Short-Form Feed Blockers (#17)
      item(key = "feed_blockers") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("short_form_feed_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayDisabled,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Short-Form Video Feed Blockers",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                "Block addictive Shorts/Reels/Spotlight tabs while keeping search, messaging, or long-form video accessible.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
              text = "Active Scope for Feed Toggles",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(
                ContentFilterScopeMode.DURING_LOCK to "During Active Lock",
                ContentFilterScopeMode.ALWAYS to "Always On",
              ).forEach { (scopeKey, label) ->
                FilterChip(
                  selected = addRuleScope == scopeKey,
                  onClick = { addRuleScope = scopeKey },
                  label = { Text(label) },
                )
              }
            }

            feedPresets.forEach { (presetKey, displayName) ->
              val existing = feedRules.firstOrNull { it.pattern.equals(presetKey, ignoreCase = true) }
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  Text(text = displayName, style = MaterialTheme.typography.titleSmall)
                  if (existing != null && existing.enabled) {
                    Text(
                      text =
                        if (existing.scopeMode == ContentFilterScopeMode.ALWAYS) "Always active"
                        else "During active lock / schedule",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                Switch(
                  checked = existing?.enabled == true,
                  onCheckedChange = { checked ->
                    if (checked && !requireAccessibilityForFilter(displayName)) return@Switch
                    if (existing != null) {
                      onSaveRule(existing.copy(enabled = checked, scopeMode = addRuleScope))
                    } else {
                      onSaveRule(
                        ContentFilterRuleEntity(
                          ruleType = ContentFilterRuleType.FEED_BLOCK,
                          pattern = presetKey,
                          scopeMode = addRuleScope,
                          enabled = checked,
                        )
                      )
                    }
                  },
                  modifier = Modifier.testTag("feed_toggle_${presetKey.lowercase()}"),
                )
              }
            }
          }
        }
      }

      // Quick Website Presets
      item(key = "website_presets_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("website_presets_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PublicOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Quick Distracting Site Presets",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                "Tap any popular site below to block or toggle it immediately without typing URLs manually.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(
                ContentFilterScopeMode.DURING_LOCK to "Preset Scope: During Lock",
                ContentFilterScopeMode.ALWAYS to "Preset Scope: Always",
              ).forEach { (scopeKey, label) ->
                FilterChip(
                  selected = websitePresetScope == scopeKey,
                  onClick = { websitePresetScope = scopeKey },
                  label = { Text(label) },
                )
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ContentFilterInspector.DISTRACTING_WEBSITE_PRESETS.forEach { preset ->
                val normalizedDomain = ContentFilterInspector.normalizeWebsitePattern(preset.domain)
                val existing =
                  webAndKeywordRules.firstOrNull { rule ->
                    rule.ruleType == ContentFilterRuleType.WEBSITE_BLOCK &&
                      ContentFilterInspector.normalizeWebsitePattern(rule.pattern) == normalizedDomain
                  }
                val active = existing?.enabled == true
                FilterChip(
                  selected = active,
                  onClick = {
                    if (!active && !requireAccessibilityForFilter("Block ${preset.label}")) {
                      return@FilterChip
                    }
                    if (existing != null) {
                      onSaveRule(existing.copy(enabled = !active, scopeMode = websitePresetScope))
                    } else {
                      onSaveRule(
                        ContentFilterRuleEntity(
                          ruleType = ContentFilterRuleType.WEBSITE_BLOCK,
                          pattern = normalizedDomain,
                          scopeMode = websitePresetScope,
                          enabled = true,
                        )
                      )
                    }
                  },
                  leadingIcon =
                    if (active) {
                      {
                        Icon(
                          imageVector = Icons.Filled.Check,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    } else {
                      null
                    },
                  label = { Text(preset.label) },
                  modifier =
                    Modifier.testTag(
                      "website_preset_${normalizedDomain.replace('.', '_').replace('/', '_')}"
                    ),
                )
              }
            }
          }
        }
      }

      // Website & Keyword Filters (#18)
      item(key = "web_keyword_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Website & Keyword Rules (${webAndKeywordRules.size})",
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }

      if (webAndKeywordRules.isEmpty()) {
        item(key = "empty_rules") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "No Website or Keyword Rules Yet",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text =
                  "Tap a preset above or tap Add to block custom domains (like reddit.com), allow specific study sites, or filter browser page keywords offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(webAndKeywordRules, key = { "rule_${it.id}" }) { rule ->
          val linkedListName =
            rule.linkedListId?.let { id -> uiState.appLists.firstOrNull { it.id == id }?.name }
          ContentFilterRuleCard(
            rule = rule,
            linkedListName = linkedListName,
            onEdit = {
              editingRule = rule
              showAddRuleDialog = true
            },
            onToggle = { enabled ->
              if (enabled && !requireAccessibilityForFilter(rule.pattern)) return@ContentFilterRuleCard
              onToggleRule(rule.id, enabled)
            },
            onDelete = { onDeleteRule(rule.id) },
          )
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(48.dp)) }
    }

    BackToTopButton(
      visible = showBackToTop,
      onClick = { scope.launch { listState.animateScrollToItem(0) } },
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
    )
  }

  if (showAddRuleDialog) {
    AddOrEditContentFilterRuleDialog(
      existingRule = editingRule,
      appLists = uiState.appLists,
      onDismiss = {
        showAddRuleDialog = false
        editingRule = null
      },
      onSave = { rule ->
        if (rule.enabled && !requireAccessibilityForFilter(rule.pattern)) return@AddOrEditContentFilterRuleDialog
        showAddRuleDialog = false
        editingRule = null
        onSaveRule(rule)
      },
    )
  }

  PermissionRequirementDialog(
    request = pendingPermissionRequest,
    onDismiss = { pendingPermissionRequest = null },
    onOpenSetup = onOpenSetup,
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContentFilterRuleCard(
  rule: ContentFilterRuleEntity,
  linkedListName: String?,
  onEdit: () -> Unit,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
) {
  val (typeLabel, isException) =
    when (rule.ruleType) {
      ContentFilterRuleType.WEBSITE_BLOCK -> "Block Domain" to false
      ContentFilterRuleType.WEBSITE_ALLOW -> "Allow Domain" to true
      ContentFilterRuleType.KEYWORD_BLOCK -> "Block Keyword" to false
      else -> "Filter" to false
    }
  val scopeLabel =
    when (rule.scopeMode) {
      ContentFilterScopeMode.ALWAYS -> "Always On"
      ContentFilterScopeMode.LIST_ONLY ->
        "List: ${linkedListName ?: "Selected List"}"
      else -> "During Active Lock"
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onEdit)
        .testTag("content_rule_${rule.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StatusPill(
            text = typeLabel,
            containerColor =
              if (isException) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.errorContainer,
            contentColor =
              if (isException) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onErrorContainer,
          )
          StatusPill(
            text = scopeLabel,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = rule.pattern,
          style = MaterialTheme.typography.titleMedium,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = rule.enabled, onCheckedChange = onToggle)
        IconButton(
          onClick = onEdit,
          modifier = Modifier.testTag("edit_content_rule_${rule.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Edit rule",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete rule",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditContentFilterRuleDialog(
  existingRule: ContentFilterRuleEntity?,
  appLists: List<AppListEntity>,
  onDismiss: () -> Unit,
  onSave: (ContentFilterRuleEntity) -> Unit,
) {
  var ruleType by remember(existingRule) {
    mutableStateOf(existingRule?.ruleType ?: ContentFilterRuleType.WEBSITE_BLOCK)
  }
  var pattern by remember(existingRule) { mutableStateOf(existingRule?.pattern.orEmpty()) }
  var scopeMode by remember(existingRule) {
    mutableStateOf(existingRule?.scopeMode ?: ContentFilterScopeMode.DURING_LOCK)
  }
  var selectedListId by remember(existingRule) {
    mutableStateOf(existingRule?.linkedListId ?: appLists.firstOrNull()?.id)
  }

  val isEditing = existingRule != null

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.FilterAlt,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(if (isEditing) "Edit Content Filter" else "Add Content Filter") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Rule Type", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            ContentFilterRuleType.WEBSITE_BLOCK to "Block Website",
            ContentFilterRuleType.WEBSITE_ALLOW to "Allow Website",
            ContentFilterRuleType.KEYWORD_BLOCK to "Block Keyword",
          ).forEach { (type, label) ->
            FilterChip(
              selected = ruleType == type,
              onClick = { ruleType = type },
              label = { Text(label) },
            )
          }
        }

        OutlinedTextField(
          value = pattern,
          onValueChange = { pattern = it },
          label = {
            Text(
              if (ruleType == ContentFilterRuleType.KEYWORD_BLOCK) "Keyword (e.g., shorts)"
              else "Domain or Path (e.g., reddit.com)"
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("content_filter_pattern_input"),
        )

        if (ruleType != ContentFilterRuleType.KEYWORD_BLOCK) {
          Text(
            text = "Common Site Presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ContentFilterInspector.DISTRACTING_WEBSITE_PRESETS.take(8).forEach { preset ->
              val selected =
                ContentFilterInspector.normalizeWebsitePattern(pattern) == preset.domain
              FilterChip(
                selected = selected,
                onClick = { pattern = preset.domain },
                label = { Text(preset.label) },
              )
            }
          }
        }

        Text("When Active", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            ContentFilterScopeMode.DURING_LOCK to "During Lock",
            ContentFilterScopeMode.ALWAYS to "Always",
            ContentFilterScopeMode.LIST_ONLY to "Specific List",
          ).forEach { (mode, label) ->
            if (mode != ContentFilterScopeMode.LIST_ONLY || appLists.isNotEmpty()) {
              FilterChip(
                selected = scopeMode == mode,
                onClick = { scopeMode = mode },
                label = { Text(label) },
              )
            }
          }
        }

        if (scopeMode == ContentFilterScopeMode.LIST_ONLY && appLists.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            appLists.forEach { list ->
              FilterChip(
                selected = selectedListId == list.id,
                onClick = { selectedListId = list.id },
                label = { Text(list.name) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      val cleanedPattern =
        if (ruleType == ContentFilterRuleType.KEYWORD_BLOCK) {
          pattern.trim().lowercase()
        } else {
          ContentFilterInspector.normalizeWebsitePattern(pattern)
        }
      Button(
        onClick = {
          onSave(
            ContentFilterRuleEntity(
              id = existingRule?.id ?: 0L,
              ruleType = ruleType,
              pattern = cleanedPattern,
              scopeMode = scopeMode,
              linkedListId =
                if (scopeMode == ContentFilterScopeMode.LIST_ONLY) selectedListId else null,
              enabled = existingRule?.enabled ?: true,
            )
          )
        },
        enabled = cleanedPattern.isNotEmpty(),
        modifier = Modifier.testTag("save_content_filter_button"),
      ) {
        Text(if (isEditing) "Update Rule" else "Save Rule")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
