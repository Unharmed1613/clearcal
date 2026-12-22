package eu.clearcal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.clearcal.app.ui.theme.ClearCalTheme
import eu.clearcal.app.ui.theme.LocalClearColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ClearCalTheme {
                Box(Modifier.fillMaxSize().background(LocalClearColors.current.page), Alignment.Center) {
                    Text(stringResource(R.string.app_name), color = LocalClearColors.current.heading)
                }
            }
        }
    }
}
