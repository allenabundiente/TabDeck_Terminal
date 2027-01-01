package com.tabdeck.omarchy

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.tabdeck.omarchy.ui.OmarchyTabRoot
import com.tabdeck.omarchy.viewmodel.DeckViewModel

class MainActivity : ComponentActivity() {

    private val deckViewModel: DeckViewModel by lazy {
        ViewModelProvider(this)[DeckViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OmarchyTabRoot(deckViewModel = deckViewModel)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (deckViewModel.handleKeyEvent(
                keyCode = event.keyCode,
                action = event.action,
                metaState = event.metaState,
                repeatCount = event.repeatCount,
            )
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
