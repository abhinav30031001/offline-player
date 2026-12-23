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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maabhajan.app.ui.strings.LocalAppStrings
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Int?,
    atEndOfTrack: Boolean,
    onSelectMinutes: (Int?) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    val presets = listOf(15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.timerTitle,
                fontSize = (20 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.take(2).forEach { mins ->
                    OutlinedButton(
                        onClick = { onSelectMinutes(mins); onDismiss() },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Text("$mins ${s.minutesShort}", fontSize = (15 * scale).sp, color = TextPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.drop(2).forEach { mins ->
                    OutlinedButton(
                        onClick = { onSelectMinutes(mins); onDismiss() },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Text("$mins ${s.minutesShort}", fontSize = (15 * scale).sp, color = TextPrimary)
                    }
                }
            }

            Button(
                onClick = { onSelectEndOfTrack(); onDismiss() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (atEndOfTrack) SaffronPrimary else Color(0xFFF6E7CC),
                    contentColor = if (atEndOfTrack) Color.White else TextPrimary
                )
            ) {
                Text(s.timerEndOfTrack, fontSize = (15 * scale).sp, fontWeight = FontWeight.SemiBold)
            }

            if (remainingSec != null || atEndOfTrack) {
                OutlinedButton(
                    onClick = { onSelectMinutes(null); onDismiss() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(s.timerOff, fontSize = (14 * scale).sp, color = Color(0xFFB3261E))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
