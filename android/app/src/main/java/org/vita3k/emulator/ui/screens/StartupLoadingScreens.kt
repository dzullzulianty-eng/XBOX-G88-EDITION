package org.vita3k.emulator.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.vita3k.emulator.R

@Composable
fun FirmwareBootstrapScreen(
    progressPercent: Int,
    statusMessage: String,
    failed: Boolean,
    errorMessage: String,
    onRetry: () -> Unit,
    onContinue: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressPercent.coerceIn(0, 100) / 100f,
        animationSpec = tween(durationMillis = 320),
        label = "firmware-bootstrap-progress"
    )

    StartupScreenBackdrop {
        if (failed) {
            Text(
                text = stringResource(R.string.startup_firmware_failed_title),
                color = Color(0xFFFFD166),
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.startup_firmware_failed_body),
                color = Color(0xFFB8C7D6),
                fontSize = 17.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center
            )
        } else {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFF62E8FF))) {
                        append("HARAP ")
                    }
                    withStyle(SpanStyle(color = Color(0xFFFFD166))) {
                        append("TUNGGU")
                    }
                },
                fontSize = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Unduhan firmware sedang berlangsung.",
                color = Color(0xFFFF82C8),
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "Please wait while the firmware is downloading.",
                color = Color(0xFF8ED7FF),
                fontSize = 18.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Pastikan koneksi internet aktif. Siapkan kuota sekitar",
                color = Color(0xFFFFD166),
                fontSize = 16.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "ABOUT 400 MB",
                color = Color(0xFF75F0B5),
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "agar game dapat berjalan.",
                color = Color(0xFFFF82C8),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "Keep your internet connection active. Allow about 400 MB of mobile data so the game can run.",
                color = Color(0xFF8ED7FF),
                fontSize = 16.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Surface(
            color = Color.White.copy(alpha = 0.08f),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!failed) {
                    LinearProgressIndicator(
                        progress = animatedProgress,
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF64B5F6),
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                    Text(
                        text = statusMessage.ifBlank {
                            stringResource(R.string.private_firmware_initializing)
                        },
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "$progressPercent%",
                        color = Color(0xFF9DCBFA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = errorMessage.ifBlank {
                            stringResource(R.string.startup_firmware_failed_body)
                        },
                        color = Color(0xFFFFC1C1),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        if (failed) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.startup_firmware_retry))
            }
            TextButton(onClick = onContinue) {
                Text(
                    text = stringResource(R.string.startup_firmware_continue),
                    color = Color(0xFFB8D7F8)
                )
            }
        }
    }
}

@Composable
fun GameLaunchLoadingScreen(
    title: String = stringResource(R.string.startup_game_title),
    message: String = stringResource(R.string.startup_game_body)
) {
    StartupScreenBackdrop {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(96.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = message,
            color = Color(0xFFB8C7D6),
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(30.dp))
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(0.72f),
            color = Color(0xFF64B5F6),
            trackColor = Color.White.copy(alpha = 0.14f)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.app_name).uppercase(),
            color = Color(0xFF7290A9),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun StartupScreenBackdrop(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF07111D),
                        Color(0xFF10283B),
                        Color(0xFF070C13)
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 8.dp)
                .size(220.dp)
                .background(Color(0xFF256D9B).copy(alpha = 0.14f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 18.dp)
                .size(180.dp)
                .background(Color(0xFF375D8A).copy(alpha = 0.12f), CircleShape)
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}
