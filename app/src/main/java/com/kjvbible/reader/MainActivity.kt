package com.kjvbible.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kjvbible.reader.ui.BibleApp
import com.kjvbible.reader.ui.theme.KjvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KjvTheme { BibleApp() }
        }
    }
}
