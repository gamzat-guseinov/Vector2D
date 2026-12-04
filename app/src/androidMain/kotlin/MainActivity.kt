package vector2d.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import vector2d.compose.VectorAndroid

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VectorAndroid.context = applicationContext
        setContent { App(onQuit = { finish() }) }
    }
}
