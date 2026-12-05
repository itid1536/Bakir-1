package com.bakir.adhan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bakir.adhan.ui.BakirApp
import com.bakir.adhan.ui.BakirTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        setContent {
            BakirTheme {
                BakirApp(store)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-arm the next adhan whenever the app is opened.
        AdhanScheduler.schedule(this)
    }
}
