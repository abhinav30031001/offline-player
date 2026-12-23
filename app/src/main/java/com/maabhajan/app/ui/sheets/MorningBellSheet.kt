package com.maabhajan.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maabhajan.app.data.model.AppLanguage
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary
import com.maabhajan.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorningBellSheet(
    language: AppLanguage,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onUpdate: (Boolean, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val scale = LocalFontScale.current
    val isHindi = language == AppLanguage.HINDI
    val presets = listOf(
        Triple(5, 30, "5:30 AM"),
        Triple(6, 0, "6:00 AM"),
        Triple(6, 30, "6:30 AM"),
        Triple(7, 0, "7:00 AM"),
        Triple(7, 30, "7:30 AM"),
        Triple(8, 0, "8:00 AM")
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CreamCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "सुबह की भजन घंटी" else "Morning Bhajan Bell",
                        fontSize = (19 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isHindi) "रोज़ तय समय पर याद दिलाएं" else "Gentle daily reminder",
                        fontSize = (13 * scale).sp,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { onUpdate(it, hour, minute) },
                    colors = SwitchDefaults.colors(checkedTrackColor = SaffronPrimary)
                )
            }

            presets.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (h, m, label) ->
                        val selected = enabled && hour == h && minute == m
                        if (selected) {
                            Button(
                                onClick = { onUpdate(true, h, m) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                            ) {
                                Text(label, fontSize = (15 * scale).sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onUpdate(true, h, m) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CreamBorder)
                            ) {
                                Text(label, fontSize = (15 * scale).sp, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
