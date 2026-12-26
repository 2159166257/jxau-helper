package com.qingmiao.jxau

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.ui.AppViewModel
import com.qingmiao.jxau.ui.QingmiaoApp

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute.value = intent?.getStringExtra(NotificationCenter.EXTRA_ROUTE)
        enableEdgeToEdge()
        setContent {
            QingmiaoApp(
                vm = viewModel,
                route = pendingRoute.value,
                onRouteConsumed = { pendingRoute.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute.value = intent.getStringExtra(NotificationCenter.EXTRA_ROUTE)
    }
}
