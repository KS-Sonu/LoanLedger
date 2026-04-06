package com.loanledger.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LoanLedgerColorScheme = lightColorScheme(
    primary = ActionBlue,
    onPrimary = CardSurface,
    primaryContainer = ActionBlueVariant,
    onPrimaryContainer = CardSurface,
    secondary = SecondaryBlue,
    onSecondary = CardSurface,
    tertiary = PrimaryDeepNavy,
    onTertiary = CardSurface,
    background = BackgroundGray,
    onBackground = PrimaryDeepNavy,
    surface = CardSurface,
    onSurface = PrimaryDeepNavy,
    error = ErrorRed,
    onError = CardSurface,
    errorContainer = ErrorRedLight,
    onErrorContainer = ErrorRed
)

@Composable
fun LoanLedgerTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = PrimaryDeepNavy.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = LoanLedgerColorScheme,
        typography = Typography,
        content = content
    )
}
