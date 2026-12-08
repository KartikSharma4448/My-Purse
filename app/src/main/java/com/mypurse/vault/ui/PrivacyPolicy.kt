package com.mypurse.vault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun PrivacyPolicyButton() {
    var visible by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { visible = true },
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PrivacyTip,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Privacy policy")
    }
    if (visible) {
        val context = LocalContext.current
        val policy = remember(context) {
            context.assets.open("privacy-policy.txt").bufferedReader().use { it.readText() }
        }
        val colors = MaterialTheme.colorScheme
        Dialog(
            onDismissRequest = { visible = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SecureDialogWindow()
            Surface(
                modifier = Modifier
                    .padding(16.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 720.dp),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = colors.primary
                        )
                        Text(
                            text = "Privacy policy",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = policy,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    )
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { visible = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
