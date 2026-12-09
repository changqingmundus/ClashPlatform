
package com.reid.clash

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.main.MainPage

@Composable
@Preview
fun App(
    onSystemProxyToggle: ((targetEnabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null
) {
    MaterialTheme {
        // 👇 把参数传给 MainPage
        MainPage(onSystemProxyToggle = onSystemProxyToggle)
    }
}