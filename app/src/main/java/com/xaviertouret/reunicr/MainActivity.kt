package com.xaviertouret.reunicr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.xaviertouret.reunicr.ui.AppNav
import com.xaviertouret.reunicr.ui.theme.ReunionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppState.init(applicationContext)
        setContent {
            ReunionTheme {
                AppNav()
            }
        }
    }
}
