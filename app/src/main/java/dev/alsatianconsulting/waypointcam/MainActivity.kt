package dev.alsatianconsulting.waypointcam

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.alsatianconsulting.waypointcam.ui.WaypointBlack
import dev.alsatianconsulting.waypointcam.ui.WaypointCamRoot
import dev.alsatianconsulting.waypointcam.ui.WaypointOrange
import dev.alsatianconsulting.waypointcam.ui.WaypointPanelBlack
import dev.alsatianconsulting.waypointcam.ui.WaypointCamViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: WaypointCamViewModel by viewModels()

    private val requiredPermissions = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = WaypointPanelBlack
                ) {
                    PermissionGate(
                        requiredPermissions = requiredPermissions,
                        onLocationPermissionChange = viewModel::onPermissionsUpdated
                    ) {
                        WaypointCamRoot(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (event.repeatCount == 0) {
                    viewModel.onVolumeUpPressed()
                }
                true
            }

            else -> super.onKeyDown(keyCode, event)
        }
    }
}

@Composable
private fun PermissionGate(
    requiredPermissions: Array<String>,
    onLocationPermissionChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasPermissions(context, requiredPermissions)) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        granted = hasPermissions(context, requiredPermissions)
        onLocationPermissionChange(hasLocationPermission(context))
    }

    LaunchedEffect(Unit) {
        granted = hasPermissions(context, requiredPermissions)
        onLocationPermissionChange(hasLocationPermission(context))
    }

    if (granted) {
        content()
    } else {
        PermissionScreen(
            onRequest = { launcher.launch(requiredPermissions) }
        )
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "WaypointCam requires camera, location, and media permissions.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
        Button(
            onClick = onRequest,
            modifier = Modifier.padding(top = 16.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, WaypointBlack),
            colors = ButtonDefaults.buttonColors(
                containerColor = WaypointOrange,
                contentColor = WaypointBlack
            )
        ) {
            Text("Grant Permissions")
        }
    }
}

private fun hasPermissions(context: Context, requiredPermissions: Array<String>): Boolean {
    return requiredPermissions.all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}
