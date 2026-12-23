package com.maabhajan.app.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maabhajan.app.data.model.Bhajan
import com.maabhajan.app.ui.strings.LocalAppStrings
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BhajanMenuSheet(
    bhajan: Bhajan,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    var showRename by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var renameText by remember(bhajan.id) { mutableStateOf(bhajan.title) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = bhajan.title,
                fontSize = (18 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            MenuRow(
                icon = if (bhajan.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                iconTint = if (bhajan.isFavorite) Color(0xFFD32F2F) else TextPrimary,
                label = if (bhajan.isFavorite) s.menuUnfavorite else s.menuFavorite,
                onClick = { onToggleFavorite(); onDismiss() }
            )
            if (canMoveUp) {
                MenuRow(Icons.Rounded.ArrowUpward, TextPrimary, s.menuMoveUp) {
                    onMoveUp(); onDismiss()
                }
            }
            if (canMoveDown) {
                MenuRow(Icons.Rounded.ArrowDownward, TextPrimary, s.menuMoveDown) {
                    onMoveDown(); onDismiss()
                }
            }
            MenuRow(Icons.Rounded.Edit, TextPrimary, s.menuRename) {
                showRename = true
            }
            MenuRow(Icons.Rounded.DeleteOutline, Color(0xFFB3261E), s.menuDelete, textColor = Color(0xFFB3261E)) {
                showDeleteConfirm = true
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = CreamCard,
            title = { Text(s.menuRename, fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(renameText)
                        showRename = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                ) {
                    Text(s.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text(s.cancel) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = CreamCard,
            title = { Text(s.deleteConfirmTitle, fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = { Text(bhajan.title, color = TextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete()
                        showDeleteConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E))
                ) {
                    Text(s.deleteConfirmAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    textColor: Color = TextPrimary,
    onClick: () -> Unit
) {
    val scale = LocalFontScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = iconTint)
        Text(text = label, fontSize = (16 * scale).sp, fontWeight = FontWeight.Medium, color = textColor)
    }
}
