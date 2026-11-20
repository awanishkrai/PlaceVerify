package com.placeverify

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.placeverify.domain.repository.UserRepository
import com.placeverify.notifications.PlaceVerifyFcmService
import com.placeverify.ocr.MlKitOcrHelper
import com.placeverify.ui.navigation.NavGraph
import com.placeverify.ui.theme.PlaceVerifyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userRepository: UserRepository

    private var sharedTextState by mutableStateOf<String?>(null)
    private var deepLinkPostIdState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            val userPrefs by userRepository.getPreferences().collectAsState(initial = null)
            val isDark = when (userPrefs?.isDarkTheme) {
                true -> true
                false -> false
                null -> isSystemInDarkTheme()
            }

            PlaceVerifyTheme(darkTheme = isDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    NavGraph(
                        navController = navController,
                        sharedText = sharedTextState,
                        deepLinkPostId = deepLinkPostIdState,
                        onDeepLinkConsumed = { deepLinkPostIdState = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val postIdExtra = intent.getStringExtra(PlaceVerifyFcmService.EXTRA_POST_ID)
        if (!postIdExtra.isNullOrBlank()) {
            deepLinkPostIdState = postIdExtra
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!text.isNullOrBlank()) {
                        sharedTextState = text
                    }
                } else if (intent.type?.startsWith("image/") == true) {
                    val imageUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    }

                    if (imageUri != null) {
                        MlKitOcrHelper.extractTextFromUri(
                            context = this,
                            imageUri = imageUri,
                            onSuccess = { extracted ->
                                sharedTextState = extracted
                            },
                            onError = { /* fallback */ }
                        )
                    }
                }
            }
        }
    }
}

