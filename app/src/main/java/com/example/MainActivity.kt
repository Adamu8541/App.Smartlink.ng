package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.ProvideSafeTextToolbar
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.SmartLinkTheme
import com.example.util.configureAppCheck

class MainActivity : FragmentActivity() {

    private val viewModel: SmartLinkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            SmartLinkTheme(darkTheme = isDarkMode) {
                ProvideSafeTextToolbar {
                    AppNavigation(viewModel = viewModel)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.checkSessionTimeout()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForegroundResume()
    }

    override fun onStop() {
        viewModel.persistActivityOnBackground()
        super.onStop()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        viewModel.recordUserActivity()
    }
}
