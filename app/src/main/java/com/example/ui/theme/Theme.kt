package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ChatExtendedColors(
    val userBubbleContainer: Color,
    val onUserBubbleContainer: Color,
    val assistantBubbleContainer: Color,
    val assistantBubbleBorder: Color,
    val thinkingCardContainer: Color,
    val thinkingCardBorder: Color,
    val thinkingAccent: Color,
    val inlineCodeContainer: Color,
    val inlineCodeText: Color,
    val tableHeaderContainer: Color,
    val previewBannerContainer: Color,
    val previewBannerText: Color,
    val composerContainer: Color
)

private val LightChatColors = ChatExtendedColors(
    userBubbleContainer = DeepForestJade,
    onUserBubbleContainer = WarmIvoryBackground,
    assistantBubbleContainer = CrispPaperSurface,
    assistantBubbleBorder = WarmHairline,
    thinkingCardContainer = SoftTerracottaContainer.copy(alpha = 0.55f),
    thinkingCardBorder = WarmTerracotta.copy(alpha = 0.30f),
    thinkingAccent = WarmTerracotta,
    inlineCodeContainer = ElevatedLinenSurface,
    inlineCodeText = DeepForestJadeDark,
    tableHeaderContainer = SoftLinenSurface,
    previewBannerContainer = SoftLinenSurface,
    previewBannerText = MutedStone,
    composerContainer = CrispPaperSurface
)

private val DarkChatColors = ChatExtendedColors(
    userBubbleContainer = DarkJadeContainer,
    onUserBubbleContainer = OnDarkJadeContainer,
    assistantBubbleContainer = SlateMossSurface,
    assistantBubbleBorder = DarkHairline,
    thinkingCardContainer = DarkTerracottaContainer.copy(alpha = 0.55f),
    thinkingCardBorder = SoftTerracottaGlow.copy(alpha = 0.35f),
    thinkingAccent = SoftTerracottaGlow,
    inlineCodeContainer = HighMossSurface,
    inlineCodeText = LuminousSageJade,
    tableHeaderContainer = ElevatedMossSurface,
    previewBannerContainer = SlateMossSurface,
    previewBannerText = WarmAsh,
    composerContainer = SlateMossSurface
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }

private val LightColorScheme = lightColorScheme(
    primary = DeepForestJade,
    onPrimary = WarmIvoryBackground,
    primaryContainer = SoftJadeContainer,
    onPrimaryContainer = OnSoftJadeContainer,
    secondary = WarmTerracotta,
    onSecondary = WarmIvoryBackground,
    secondaryContainer = SoftTerracottaContainer,
    onSecondaryContainer = OnSoftTerracottaContainer,
    tertiary = DeepForestJadeDark,
    onTertiary = WarmIvoryBackground,
    background = WarmIvoryBackground,
    onBackground = InkCharcoal,
    surface = WarmIvoryBackground,
    onSurface = InkCharcoal,
    surfaceVariant = SoftLinenSurface,
    onSurfaceVariant = MutedStone,
    surfaceContainerLowest = CrispPaperSurface,
    surfaceContainerLow = SoftLinenSurface,
    surfaceContainer = SoftLinenSurface,
    surfaceContainerHigh = ElevatedLinenSurface,
    outline = WarmHairline,
    outlineVariant = SubtleDivider,
    error = LightErrorRed,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = OnLightErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousSageJade,
    onPrimary = OnLuminousSageJade,
    primaryContainer = DarkJadeContainer,
    onPrimaryContainer = OnDarkJadeContainer,
    secondary = SoftTerracottaGlow,
    onSecondary = OnTerracottaGlow,
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = OnDarkTerracottaContainer,
    tertiary = LuminousSageJade,
    onTertiary = OnLuminousSageJade,
    background = ObsidianBackground,
    onBackground = WarmAlabaster,
    surface = ObsidianBackground,
    onSurface = WarmAlabaster,
    surfaceVariant = SlateMossSurface,
    onSurfaceVariant = WarmAsh,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = SlateMossSurface,
    surfaceContainer = SlateMossSurface,
    surfaceContainerHigh = ElevatedMossSurface,
    outline = DarkHairline,
    outlineVariant = ElevatedMossSurface,
    error = DarkErrorRed,
    onError = Color(0xFF410002),
    errorContainer = DarkErrorContainer,
    onErrorContainer = OnDarkErrorContainer
)

@Composable
fun MinhTriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val chatColors = if (darkTheme) DarkChatColors else LightChatColors

    CompositionLocalProvider(LocalChatColors provides chatColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
