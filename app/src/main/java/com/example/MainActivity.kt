package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SmartLinkViewModel
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.SmartLinkTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SmartLinkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            SmartLinkTheme(darkTheme = isDarkMode) {
                AppNavigation(viewModel = viewModel)
            }
        }
    }
}
