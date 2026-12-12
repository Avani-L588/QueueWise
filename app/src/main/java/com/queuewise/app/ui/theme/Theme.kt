package com.queuewise.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val QueueWiseLightColorScheme = lightColorScheme(
    primary = QueueBluePrimary,
    onPrimary = QueueBlueOnPrimary,
    primaryContainer = QueueBlueContainer,
    onPrimaryContainer = QueueBlueOnContainer,
    secondary = QueueTealSecondary,
    onSecondary = QueueTealOnSecondary,
    secondaryContainer = QueueTealContainer,
    onSecondaryContainer = QueueTealOnContainer,
    background = QueueBackground,
    onBackground = QueueOnSurface,
    surface = QueueSurface,
    onSurface = QueueOnSurface,
    surfaceVariant = QueueSurfaceVariant,
    onSurfaceVariant = QueueOnSurfaceVariant,
    outline = QueueOutline
)

private val QueueWiseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun QueueWiseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QueueWiseLightColorScheme,
        typography = QueueWiseTypography,
        shapes = QueueWiseShapes,
        content = content
    )
}
