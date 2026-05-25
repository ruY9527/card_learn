package com.card.learn.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.card.learn.android.screens.MainScreen
import com.card.learn.android.screens.components.PrivacyDialog
import com.card.learn.android.screens.components.PrivacyManager
import com.card.learn.android.ui.theme.CardLearnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CardLearnTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showPrivacy by remember { mutableStateOf(!PrivacyManager.hasAgreed(this)) }

                    if (showPrivacy) {
                        PrivacyDialog(
                            onAgree = {
                                PrivacyManager.setAgreed(this)
                                showPrivacy = false
                            },
                            onDisagree = {
                                finish() // 用户不同意则退出应用
                            }
                        )
                    } else {
                        MainScreen()
                    }
                }
            }
        }
    }
}
