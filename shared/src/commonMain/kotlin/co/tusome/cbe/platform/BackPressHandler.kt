package co.tusome.cbe.platform

import androidx.compose.runtime.Composable

@Composable
expect fun BackPressHandler(enabled: Boolean, onBack: () -> Unit)
