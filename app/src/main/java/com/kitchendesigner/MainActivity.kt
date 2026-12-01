package com.kitchendesigner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kitchendesigner.data.ProjectStore
import com.kitchendesigner.ui.KitchenDesignerApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KitchenDesignerApp(ProjectStore(applicationContext))
        }
    }
}
