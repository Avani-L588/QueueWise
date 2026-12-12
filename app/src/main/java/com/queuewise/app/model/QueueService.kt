package com.queuewise.app.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Science
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Represents one of the three college services supported by QueueWise.
 * Each service maintains its own independent queue.
 */
enum class QueueService(
    val id: String,
    val displayName: String,
    val shortDescription: String,
    val tokenPrefix: String,
    val icon: ImageVector
) {
    CANTEEN(
        id = "canteen",
        displayName = "Canteen",
        shortDescription = "Food counter & order pickup queue",
        tokenPrefix = "C",
        icon = Icons.Rounded.Restaurant
    ),
    LABORATORY(
        id = "laboratory",
        displayName = "Laboratory",
        shortDescription = "Lab equipment & practical check-in",
        tokenPrefix = "L",
        icon = Icons.Rounded.Science
    ),
    COLLEGE_OFFICE(
        id = "college_office",
        displayName = "College Office",
        shortDescription = "Certificates, fees & admin desk",
        tokenPrefix = "O",
        icon = Icons.Rounded.AccountBalance
    );

    companion object {
        fun fromId(id: String?): QueueService {
            return entries.firstOrNull { it.id == id } ?: CANTEEN
        }
    }
}
