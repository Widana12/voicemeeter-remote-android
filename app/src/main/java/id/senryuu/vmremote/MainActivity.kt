package id.senryuu.vmremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import id.senryuu.vmremote.data.VmPrefs
import id.senryuu.vmremote.ui.VmRemoteApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class MainActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = VmState(scope, applicationContext, VmPrefs(applicationContext))
        setContent {
            VmRemoteApp(state)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
