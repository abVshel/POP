package com.pop.notes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.theme.PopTheme

@Composable
fun PopDataBackupDialog(
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    val colors = PopTheme.colors
    val shape = RoundedCornerShape(PopTheme.radii.subtle)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PopTheme.spacing.lg)
                .background(colors.surfaceElevated, shape)
                .border(1.dp, colors.borderStrong, shape)
                .padding(PopTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Data & Cadangan",
                    style = PopTheme.typography.noteTitle,
                    color = colors.textPrimary
                )
                Text(
                    text = "Simpan seluruh catatan dan pengingat ke file lokal, atau pulihkan dari cadangan sebelumnya.",
                    style = PopTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            PopDivider()

            Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)) {
                PopButton(
                    text = "Ekspor Backup (.json)",
                    variant = PopButtonVariant.Primary,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onDismiss()
                        onExportJson()
                    }
                )
                PopButton(
                    text = "Pulihkan Backup (.json)",
                    variant = PopButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onDismiss()
                        onImportJson()
                    }
                )
            }

            Text(
                text = "◈ 100% lokal di perangkat · data lama tidak akan ditimpa.",
                style = PopTheme.typography.caption,
                color = colors.textMuted
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PopButton(
                    text = "Tutup",
                    variant = PopButtonVariant.Ghost,
                    compact = true,
                    onClick = onDismiss
                )
            }
        }
    }
}
