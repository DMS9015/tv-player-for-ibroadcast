package com.ibroadcast.firetv.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.ibroadcast.firetv.R

@Composable
fun LoginScreen(
    authState: AuthState,
    onStartLogin: (String) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .background(SurfaceDark, RoundedCornerShape(18.dp))
                .border(1.dp, SurfaceElevated, RoundedCornerShape(18.dp))
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Unmodified official Powered by iBroadcast logo (exact 338.7 : 79.5 aspect ratio)
            Image(
                painter = painterResource(id = R.drawable.ic_powered_by_ibroadcast),
                contentDescription = "Powered by iBroadcast",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(240.dp)
                    .aspectRatio(338.7f / 79.5f),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Third-Party Music Library Player for Fire TV",
                fontSize = 14.sp,
                color = TextSecondary,
            )

            Spacer(modifier = Modifier.height(26.dp))

            when (authState) {
                is AuthState.SignedOut -> {
                    var clientIdText by remember(authState.clientId) {
                        mutableStateOf(authState.clientId)
                    }
                    var showAdvanced by remember(authState.clientId) {
                        mutableStateOf(authState.clientId.isBlank())
                    }

                    if (showAdvanced) {
                        Text(
                            text = "Developer OAuth Client ID (media.ibroadcast.com → Apps → Developer):",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = clientIdText,
                            onValueChange = { clientIdText = it },
                            singleLine = true,
                            label = { Text("OAuth Client ID") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrandAccent,
                                unfocusedBorderColor = TextSecondary,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = BrandAccent,
                                unfocusedLabelColor = TextSecondary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        Text(
                            text = "Sign in with your iBroadcast account using your phone or computer browser.",
                            fontSize = 16.sp,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                    }

                    if (!authState.error.isNullOrBlank()) {
                        Text(
                            text = authState.error,
                            color = AccentRed,
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Button(
                        onClick = { onStartLogin(clientIdText) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(
                            text = "Sign in with iBroadcast",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }

                    if (!showAdvanced) {
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = { showAdvanced = true }) {
                            Text(
                                text = "Advanced: Change OAuth Client ID",
                                color = TextSecondary,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                is AuthState.RequestingCode -> {
                    CircularProgressIndicator(color = BrandAccent)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Requesting device activation code…",
                        color = TextSecondary,
                        fontSize = 16.sp,
                    )
                }

                is AuthState.WaitingForApproval -> {
                    val dc = authState.deviceCode
                    val qrTarget = dc.verificationUriComplete
                        ?: if (dc.verificationUri.startsWith("http")) dc.verificationUri else "https://${dc.verificationUri}"
                    val qrBitmap = remember(qrTarget) { generateQrBitmap(qrTarget, 360) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        if (qrBitmap != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(184.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Scan QR code to sign in",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Scan with your phone",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Or visit on your phone / computer:",
                                fontSize = 15.sp,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = dc.verificationUri,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandAccent,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "And enter code:",
                                fontSize = 15.sp,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(BgDark, RoundedCornerShape(12.dp))
                                    .border(2.dp, BrandAccent, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 28.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = dc.userCode,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 5.sp,
                                    color = Color.White,
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = BrandAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Waiting for authorization…",
                                    color = TextSecondary,
                                    fontSize = 14.sp,
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(onClick = onCancel) {
                                Text("Cancel", color = TextPrimary)
                            }
                        }
                    }
                }

                is AuthState.Authenticated -> Unit
            }
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val rowOffset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[rowOffset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }.getOrNull()
}
