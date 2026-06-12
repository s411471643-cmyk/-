package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = BaseballGreen,
    onPrimary = Color.White,
    secondary = BaseballClay,
    onSecondary = Color.White,
    tertiary = BallCream,
    onTertiary = Color(0xFF3E2723),
    background = DarkSlateBg,
    onBackground = TextLight,
    surface = CardBgDark,
    onSurface = TextLight,
    surfaceVariant = Color(0xFF242F28),
    onSurfaceVariant = TextMuted,
    error = ScoreboardRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2E7D32), // 稍微亮的綠色，增進強光下可讀性
    onPrimary = Color.White,
    secondary = Color(0xFFE64A19), // 稍微亮的紅土色
    onSecondary = Color.White,
    tertiary = Color(0xFFFFFAF0), // 奶白/象牙色
    onTertiary = Color(0xFF4E342E),
    background = Color(0xFFF1F6F2), // 淺灰綠背景
    onBackground = Color(0xFF1B231E),
    surface = Color.White,
    onSurface = Color(0xFF1B231E),
    surfaceVariant = Color(0xFFE8ECE9),
    onSurfaceVariant = Color(0xFF4E5A52),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 棒球 App 設計風格強烈，禁用系統動態配色以維持一致的主題沉浸感
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
