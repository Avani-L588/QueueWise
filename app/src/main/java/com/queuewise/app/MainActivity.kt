package com.queuewise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.queuewise.app.ui.navigation.QueueWiseNavGraph
import com.queuewise.app.ui.theme.QueueWiseTheme

/**
 * Single Activity host for QueueWise. All screens are rendered in Jetpack Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QueueWiseTheme {
                QueueWiseNavGraph()
            }
        }
    }
}
