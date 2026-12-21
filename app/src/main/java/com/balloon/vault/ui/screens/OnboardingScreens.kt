package com.balloon.vault.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balloon.vault.data.remote.TokenValidationResult
import com.balloon.vault.ui.components.BalloonBrandIcon
import com.balloon.vault.ui.components.OnboardingHeroArtwork
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import com.balloon.vault.ui.viewmodel.OnboardingViewModel

@Composable
fun OnboardingFlowScreen(
    viewModel: OnboardingViewModel,
    onOnboardingFinished: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            if (targetState > initialState) {
                slideInHorizontally(tween(240)) { it } togetherWith slideOutHorizontally(tween(240)) { -it / 3 }
            } else {
                slideInHorizontally(tween(240)) { -it } togetherWith slideOutHorizontally(tween(240)) { it / 3 }
            }
        },
        label = "onboarding_step"
    ) { currentStep ->
        if (currentStep == 0) {
            WelcomeGetApiKeyScreen(
                onContinue = { step = 1 }
            )
        } else {
            InsertConnectTokenScreen(
                viewModel = viewModel,
                onBack = { step = 0 },
                onConnected = onOnboardingFinished
            )
        }
    }
}

@Composable
private fun WelcomeGetApiKeyScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top-left brand header matching Screen 1A
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BalloonColors.SurfaceElevated)
                    .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                BalloonBrandIcon(size = 24.dp)
            }
            Column {
                Text(
                    text = "Balloon",
                    color = BalloonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Your inflated AI knowledge vault",
                    color = BalloonColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Center frosted folder + key + balloon hero illustration
        OnboardingHeroArtwork()

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Connect Gemini API Key",
            color = BalloonColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Bring your own token from Google AI Studio to unlock Balloon with Gemini Helium. It takes 1 minute and works completely free.",
            color = BalloonColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 3-Step Guide Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BalloonColors.SurfaceDark)
                .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "How to get your API Key:",
                color = BalloonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            GuideStepLine("1.", "Go to Google AI Studio")
            GuideStepLine("2.", "Click 'Create API key' (Free Tier)")
            GuideStepLine("3.", "Copy your key and paste it on the next screen")

            Spacer(modifier = Modifier.height(4.dp))

            // Open Google AI Studio ↗ pill button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(BalloonShapes.PillInput)
                    .background(BalloonColors.SurfaceButtonSubtle)
                    .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                    .clickable {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://aistudio.google.com/app/apikey")
                        )
                        runCatching { context.startActivity(intent) }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open Google AI Studio",
                    color = BalloonColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.Outlined.NorthEast,
                    contentDescription = "Open external browser",
                    tint = BalloonColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        // Primary Blue Pill Button: Continue to Insert Key
        Button(
            onClick = onContinue,
            shape = BalloonShapes.PillInput,
            colors = ButtonDefaults.buttonColors(
                containerColor = BalloonColors.AccentBlue,
                contentColor = BalloonColors.TextPrimary
            ),
            contentPadding = PaddingValues(vertical = 15.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Continue to Insert Key",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2-dot page indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(BalloonColors.TextPrimary)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(BalloonColors.TextMuted.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun GuideStepLine(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = number,
            color = BalloonColors.TextSecondary,
            fontSize = 13.sp
        )
        Text(
            text = text,
            color = BalloonColors.TextPrimary.copy(alpha = 0.88f),
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun InsertConnectTokenScreen(
    viewModel: OnboardingViewModel,
    onBack: () -> Unit,
    onConnected: () -> Unit
) {
    val apiKey by viewModel.apiKeyInput.collectAsState()
    val validation by viewModel.validationState.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Top-left back chevron
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                tint = BalloonColors.TextPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Insert API Key",
            color = BalloonColors.TextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Paste your Gemini API token from Google AI Studio to initialize Balloon.",
            color = BalloonColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Google AI Studio API Key",
            color = BalloonColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Extra-rounded pill API key input field with visibility toggle + Paste button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(BalloonShapes.PillInput)
                .background(BalloonColors.SurfaceInput)
                .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.VpnKey,
                contentDescription = null,
                tint = BalloonColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (apiKey.isEmpty()) {
                    Text(
                        text = "AIzaSy... or AQ...",
                        color = BalloonColors.TextMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = apiKey,
                    onValueChange = { viewModel.onKeyChanged(it, immediateValidate = false) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = BalloonColors.TextPrimary,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(BalloonColors.AccentBlue),
                    visualTransformation = if (keyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            IconButton(
                onClick = { keyVisible = !keyVisible },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (keyVisible) "Hide key" else "Show key",
                    tint = BalloonColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(BalloonColors.SurfaceButtonSubtle)
                    .border(1.dp, BalloonColors.BorderHairline, CircleShape)
                    .clickable {
                        val clipText = clipboard.getText()?.text?.trim().orEmpty()
                        if (clipText.isNotEmpty()) {
                            viewModel.onKeyChanged(clipText, immediateValidate = true)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Paste",
                    color = BalloonColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Live Validation Card matching Screen 1B
        TokenValidationCard(validation = validation)

        Spacer(modifier = Modifier.height(16.dp))

        // Local Android Keystore privacy note
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = BalloonColors.TextSecondary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(15.dp)
            )
            Text(
                text = "Stored locally in secure Keystore. Your API key is never shared or sent to third-party servers.",
                color = BalloonColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        // Connect & Start Saving button
        Button(
            onClick = { viewModel.connectAndSave(onConnected) },
            enabled = apiKey.trim().length >= 12 && !isSaving,
            shape = BalloonShapes.PillInput,
            colors = ButtonDefaults.buttonColors(
                containerColor = BalloonColors.AccentBlue,
                contentColor = BalloonColors.TextPrimary,
                disabledContainerColor = BalloonColors.AccentBlue.copy(alpha = 0.38f),
                disabledContentColor = BalloonColors.TextPrimary.copy(alpha = 0.55f)
            ),
            contentPadding = PaddingValues(vertical = 15.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = BalloonColors.TextPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = "Connect & Start Saving",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://ai.google.dev/gemini-api/docs/api-key")
                    )
                    runCatching { context.startActivity(intent) }
                },
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Need help getting a key? ",
                color = BalloonColors.TextMuted,
                fontSize = 12.sp
            )
            Text(
                text = "FAQ",
                color = BalloonColors.AccentBlueLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun TokenValidationCard(validation: TokenValidationResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(BalloonColors.SurfaceDark)
            .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (validation) {
            is TokenValidationResult.Idle -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VpnKey,
                        contentDescription = null,
                        tint = BalloonColors.TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Awaiting Token",
                        color = BalloonColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Model:", "Gemini Helium (Default)")
                ValidationRow("Tier:", "Google AI Studio Free Tier\n(No credit card needed)")
                ValidationRow("Status:", "Paste key above to validate")
            }

            is TokenValidationResult.Validating -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = BalloonColors.AccentBlueLight,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Validating Token...",
                        color = BalloonColors.AccentBlueLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Model:", "Gemini Helium (Default)")
                ValidationRow("Tier:", "Checking Google AI Studio endpoint...")
                ValidationRow("Status:", "Pinging generativelanguage API...")
            }

            is TokenValidationResult.Valid -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = BalloonColors.ValidatedGreen,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Token Validated",
                        color = BalloonColors.ValidatedGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Model:", validation.modelDisplayName)
                ValidationRow("Tier:", validation.tierDescription)
                ValidationRow("Status:", "Ready • ${validation.pingMs}ms ping")
            }

            is TokenValidationResult.RateLimited -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = BalloonColors.WarningAmber,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Token Recognized (Rate Limited)",
                        color = BalloonColors.WarningAmber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Model:", "Gemini Helium (Default)")
                ValidationRow("Status:", validation.message)
            }

            is TokenValidationResult.Invalid -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = BalloonColors.ErrorRed,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Invalid API Token",
                        color = BalloonColors.ErrorRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Model:", "Gemini Helium (Default)")
                ValidationRow("Status:", validation.reason)
            }

            is TokenValidationResult.NetworkError -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = BalloonColors.WarningAmber,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Connection Issue",
                        color = BalloonColors.WarningAmber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ValidationRow("Status:", validation.message)
            }
        }
    }
}

@Composable
private fun ValidationRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = BalloonColors.TextMuted,
            fontSize = 12.5.sp,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            color = BalloonColors.TextPrimary.copy(alpha = 0.90f),
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
