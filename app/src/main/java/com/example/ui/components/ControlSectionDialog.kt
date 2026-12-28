package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.remote.BannedUserDoc
import com.example.data.remote.DirectoryUser
import com.example.data.remote.UserReportDoc
import com.example.ui.i18n.appStr
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BanDurationOptions: List<Pair<Long, Int>> = listOf(
    3_600_000L to R.string.ban_duration_1h,
    86_400_000L to R.string.ban_duration_24h,
    7L * 86_400_000L to R.string.ban_duration_7d,
    30L * 86_400_000L to R.string.ban_duration_30d,
    0L to R.string.ban_duration_perm,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlSectionDialog(
    reportLogs: List<UserReportDoc>,
    bannedUsers: List<BannedUserDoc> = emptyList(),
    onGrantBorder: (userNumber: String, borderId: String) -> Unit,
    onGrantBadge: (userNumber: String, badgeId: String) -> Unit,
    onBanUser: (
        targetId: String,
        reason: String,
        durationMs: Long,
        adminNotes: String,
        bannedUserNumber: String,
    ) -> Unit = { _, _, _, _, _ -> },
    onUnbanUser: (banId: String) -> Unit = {},
    onSearchUsers: suspend (String) -> Result<List<DirectoryUser>> = { Result.success(emptyList()) },
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var targetUserNumber by remember { mutableStateOf("") }

    var banSearchQuery by remember { mutableStateOf("") }
    var banSearchResults by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isSearchingBanUsers by remember { mutableStateOf(false) }

    var banTargetInput by remember { mutableStateOf("") }
    var banUserNumberInput by remember { mutableStateOf("") }
    var banReasonInput by remember { mutableStateOf("") }
    var banNotesInput by remember { mutableStateOf("") }
    var selectedBanDurationMs by remember { mutableLongStateOf(86_400_000L) }

    var selectedBorderId by remember { mutableStateOf(AvatarBordersCatalog.allBorders.first().id) }
    var selectedBadgeId by remember { mutableStateOf(AvatarBordersCatalog.allBadges.first().id) }
    var borderExpanded by remember { mutableStateOf(false) }
    var badgeExpanded by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Grants, 1 = Reports, 2 = Bans

    val selectedBorderSpec = AvatarBordersCatalog.borderById(selectedBorderId)
    val selectedBadgeSpec = AvatarBordersCatalog.badgeById(selectedBadgeId) ?: AvatarBordersCatalog.allBadges.first()
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("control_section_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = appStr(R.string.control_section_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Exclusive access · eyediamond89 & akujeramitambahjordan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("control_section_close_button"),
                    ) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Grants", maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("control_tab_grants"),
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Reports (${reportLogs.size})", maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("control_tab_reports"),
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text("Bans (${bannedUsers.size})", maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("control_tab_bans"),
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (activeTab == 0) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Target User #",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                OutlinedTextField(
                                    value = targetUserNumber,
                                    onValueChange = { input ->
                                        targetUserNumber = input.filter { it.isDigit() }.take(6)
                                    },
                                    label = { Text("Enter 6-digit User Number") },
                                    placeholder = { Text("123456") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("control_target_user_input"),
                                )
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = appStr(R.string.grant_border_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                ExposedDropdownMenuBox(
                                    expanded = borderExpanded,
                                    onExpandedChange = { borderExpanded = !borderExpanded },
                                ) {
                                    OutlinedTextField(
                                        value = appStr(selectedBorderSpec.nameRes),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Border (${AvatarBordersCatalog.allBorders.size} total)") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = borderExpanded) },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth(),
                                    )
                                    ExposedDropdownMenu(
                                        expanded = borderExpanded,
                                        onDismissRequest = { borderExpanded = false },
                                    ) {
                                        AvatarBordersCatalog.allBorders.forEach { spec ->
                                            DropdownMenuItem(
                                                text = { Text(appStr(spec.nameRes)) },
                                                onClick = {
                                                    selectedBorderId = spec.id
                                                    borderExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (targetUserNumber.length == 6) {
                                            onGrantBorder(targetUserNumber, selectedBorderId)
                                        }
                                    },
                                    enabled = targetUserNumber.length == 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("control_grant_border_button"),
                                ) {
                                    Text("Grant Border to #${targetUserNumber.ifBlank { "------" }}")
                                }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = appStr(R.string.grant_badge_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                ExposedDropdownMenuBox(
                                    expanded = badgeExpanded,
                                    onExpandedChange = { badgeExpanded = !badgeExpanded },
                                ) {
                                    OutlinedTextField(
                                        value = appStr(selectedBadgeSpec.nameRes),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Badge (${AvatarBordersCatalog.allBadges.size} total)") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = badgeExpanded) },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth(),
                                    )
                                    ExposedDropdownMenu(
                                        expanded = badgeExpanded,
                                        onDismissRequest = { badgeExpanded = false },
                                    ) {
                                        AvatarBordersCatalog.allBadges.forEach { badge ->
                                            DropdownMenuItem(
                                                text = { Text(appStr(badge.nameRes)) },
                                                onClick = {
                                                    selectedBadgeId = badge.id
                                                    badgeExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (targetUserNumber.length == 6) {
                                            onGrantBadge(targetUserNumber, selectedBadgeId)
                                        }
                                    },
                                    enabled = targetUserNumber.length == 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("control_grant_badge_button"),
                                ) {
                                    Text("Grant Badge to #${targetUserNumber.ifBlank { "------" }}")
                                }
                            }
                        }
                    }
                } else if (activeTab == 1) {
                    if (reportLogs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Report,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "No community report logs yet.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Reports submitted by users with reasons will appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            items(reportLogs, key = { it.id }) { log ->
                                val timeFormatted = remember(log.timestampLong) {
                                    dateFmt.format(Date(log.timestampLong))
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Target: ${log.targetName} (${log.targetUid.take(10)})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = timeFormatted,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "Reason: ${log.reason}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        if (!log.messageSnippet.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                            ) {
                                                Text(
                                                    text = "\"${log.messageSnippet}\"",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(10.dp),
                                                )
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Reported by: ${log.reporterName} (${log.reporterUid.take(8)}…)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f),
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    onBanUser(
                                                        log.targetUid,
                                                        "Report: ${log.reason}",
                                                        selectedBanDurationMs,
                                                        "Quick-banned from report #${log.id.take(8)}",
                                                        "",
                                                    )
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error,
                                                ),
                                                modifier = Modifier.testTag("quick_ban_button_${log.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Block,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Ban User")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Ban User",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error,
                                    )

                                    // Directory Search Picker
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        OutlinedTextField(
                                            value = banSearchQuery,
                                            onValueChange = { banSearchQuery = it.take(80) },
                                            placeholder = { Text(appStr(R.string.ban_search_placeholder)) },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("ban_search_input"),
                                        )
                                        OutlinedButton(
                                            enabled = banSearchQuery.trim().isNotEmpty() && !isSearchingBanUsers,
                                            onClick = {
                                                scope.launch {
                                                    isSearchingBanUsers = true
                                                    val res = onSearchUsers(banSearchQuery.trim())
                                                    banSearchResults = res.getOrDefault(emptyList())
                                                    isSearchingBanUsers = false
                                                }
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("ban_search_button"),
                                        ) {
                                            if (isSearchingBanUsers) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Text(appStr(R.string.add_person_find_btn))
                                            }
                                        }
                                    }

                                    if (banSearchResults.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            banSearchResults.take(5).forEach { user ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            banTargetInput = user.uid
                                                            banUserNumberInput = user.userNumber
                                                            banSearchResults = emptyList()
                                                            banSearchQuery = ""
                                                        }
                                                        .testTag("ban_picker_user_${user.uid}"),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(10.dp),
                                                    ) {
                                                        PeerAvatar(
                                                            displayName = user.nickname,
                                                            colorIndex = user.avatarColorIndex,
                                                            size = 34.dp,
                                                            borderId = user.avatarBorderId,
                                                            thumbnailBase64 = user.avatarThumbnailBase64,
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = user.nickname,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                            )
                                                            Text(
                                                                text = "#${user.userNumber} · ${user.uid.take(12)}…",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                        Text(
                                                            text = "Select",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = banTargetInput,
                                        onValueChange = { banTargetInput = it.take(120) },
                                        label = { Text("User #, Email, or UID") },
                                        placeholder = { Text("123456 or user@gmail.com") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("control_ban_target_input"),
                                    )

                                    OutlinedTextField(
                                        value = banUserNumberInput,
                                        onValueChange = { banUserNumberInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                        label = { Text(appStr(R.string.ban_user_number_hint)) },
                                        placeholder = { Text("654321") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("control_ban_user_number_input"),
                                    )

                                    // Duration Chips
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        BanDurationOptions.forEach { (durationMs, labelRes) ->
                                            FilterChip(
                                                selected = selectedBanDurationMs == durationMs,
                                                onClick = { selectedBanDurationMs = durationMs },
                                                label = { Text(appStr(labelRes)) },
                                                modifier = Modifier.testTag("ban_duration_$durationMs"),
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = banReasonInput,
                                        onValueChange = { banReasonInput = it.take(240) },
                                        label = { Text("Reason (shown to user)") },
                                        placeholder = { Text("Abuse / spam / policy violation") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("control_ban_reason_input"),
                                    )

                                    OutlinedTextField(
                                        value = banNotesInput,
                                        onValueChange = { banNotesInput = it.take(240) },
                                        label = { Text(appStr(R.string.ban_notes_hint)) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("control_ban_notes_input"),
                                    )

                                    Button(
                                        onClick = {
                                            val target = banTargetInput.trim()
                                            if (target.isNotEmpty()) {
                                                onBanUser(
                                                    target,
                                                    banReasonInput.trim(),
                                                    selectedBanDurationMs,
                                                    banNotesInput.trim(),
                                                    banUserNumberInput.trim(),
                                                )
                                                banTargetInput = ""
                                                banUserNumberInput = ""
                                                banReasonInput = ""
                                                banNotesInput = ""
                                            }
                                        },
                                        enabled = banTargetInput.trim().isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("control_ban_submit_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Ban User")
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Active Bans (${bannedUsers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (bannedUsers.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Block,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "No banned users.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(bannedUsers, key = { it.id }) { ban ->
                                val timeFormatted = remember(ban.bannedAtLong) {
                                    dateFmt.format(Date(ban.bannedAtLong))
                                }
                                val expiryLabel = remember(ban.expiresAtLong) {
                                    if (ban.expiresAtLong <= 0L) "Permanent"
                                    else "Expires ${dateFmt.format(Date(ban.expiresAtLong))}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = ban.targetId + if (ban.bannedUserNumber.isNotBlank()) " · #${ban.bannedUserNumber}" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                            if (ban.reason.isNotBlank()) {
                                                Text(
                                                    text = ban.reason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                            if (ban.adminNotes.isNotBlank()) {
                                                Text(
                                                    text = "Note: ${ban.adminNotes}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            Text(
                                                text = "Banned $timeFormatted · $expiryLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { onUnbanUser(ban.id) },
                                            modifier = Modifier.testTag("control_unban_button_${ban.id}"),
                                        ) {
                                            Text("Unban")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
