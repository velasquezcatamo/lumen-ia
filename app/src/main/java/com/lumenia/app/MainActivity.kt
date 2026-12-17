package com.lumenia.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.lumenia.app.ui.ChatViewModel
import com.lumenia.app.ui.screens.ChatScreen
import com.lumenia.app.ui.theme.LumenIATheme

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LumenIATheme(
                darkModeSetting = viewModel.preferences.darkMode
            ) {
                ChatScreen(viewModel = viewModel)
            }
        }
    }
}
