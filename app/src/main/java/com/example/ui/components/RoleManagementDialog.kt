package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.i18n.appStr

@Composable
fun RoleManagementDialog(
    memberName: String,
    memberNumber: String = "",
    currentRole: String,
    isBlocked: Boolean = false,
    onDismiss: () -> Unit,
    onUpdateRole: (newRole: String) -> Unit,
    onBlockUser: () -> Unit,
) {
    val roles = listOf(
        Triple("OWNER", appStr(R.string.role_owner), "Full group control & role assignments"),
        Triple("ADMIN", appStr(R.string.role_admin), "Edit description, manage VIP/Members & blocks"),
        Triple("VIP", appStr(R.string.role_vip), "Highlighted room prestige status"),
        Triple("MEMBER", appStr(R.string.role_member), "Standard encrypted room participant"),
    )
    var selectedRole by remember { mutableStateOf(currentRole.ifBlank { "MEMBER" }) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("role_management_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = appStr(R.string.assign_role_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                        }
                    }

                    Text(
                        text = buildString {
                            append("Manage role & group access for $memberName")
                            if (memberNumber.isNotBlank()) append(" (#$memberNumber)")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    roles.forEach { (roleId, title, desc) ->
                        val isSelected = selectedRole == roleId
                        val roleColor = when (roleId) {
                            "OWNER" -> Color(0xFFF59E0B)
                            "ADMIN" -> Color(0xFF3B82F6)
                            "VIP" -> Color(0xFF8B5CF6)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val roleIcon = when (roleId) {
                            "OWNER" -> Icons.Filled.Star
                            "ADMIN" -> Icons.Filled.Security
                            "VIP" -> Icons.Filled.AutoAwesome
                            else -> Icons.Filled.Person
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) roleColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = if (isSelected) BorderStroke(2.dp, roleColor) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedRole = roleId }
                                .testTag("role_option_$roleId"),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(roleIcon, contentDescription = null, tint = roleColor, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) roleColor else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = roleColor)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = onBlockUser,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("role_block_button"),
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isBlocked) appStr(R.string.unblock_user_btn) else appStr(R.string.block_user_btn),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text(appStr(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onUpdateRole(selectedRole) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("role_save_button"),
                    ) {
                        Text(appStr(R.string.action_done))
                    }
                }
            }
        }
    }
}
