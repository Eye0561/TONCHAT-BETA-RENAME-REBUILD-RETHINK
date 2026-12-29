package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.repository.ChatRepository
import com.example.media.CallMediaEngine
import com.example.ui.i18n.appStr
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun CallScreenDialog(
    callState: ChatRepository.ActiveCallState,
    onAccept: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onLocalVideoFrame: (String) -> Unit,
    onPermissionsGranted: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isVideoCall = callState.callType == "VIDEO"
    val isIncoming = callState.status == ChatRepository.CallSessionStatus.RINGING_INCOMING
    val isConnected = callState.status == ChatRepository.CallSessionStatus.CONNECTED

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingAcceptAfterPerms by remember(callState.callId) { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            hasAudioPerm = results[Manifest.permission.RECORD_AUDIO] ?: hasAudioPerm
            hasCameraPerm = results[Manifest.permission.CAMERA] ?: hasCameraPerm
            if (pendingAcceptAfterPerms) {
                pendingAcceptAfterPerms = false
                onAccept()
            } else if (hasAudioPerm) {
                onPermissionsGranted()
            }
        },
    )

    LaunchedEffect(callState.callId, isVideoCall) {
        val needed = buildList {
            if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
            if (isVideoCall && !hasCameraPerm) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    var secondsElapsed by remember(callState.callId, callState.connectedAtMs) { mutableIntStateOf(0) }
    LaunchedEffect(isConnected, callState.connectedAtMs) {
        if (isConnected) {
            while (true) {
                val baseMs = if (callState.connectedAtMs > 0L) callState.connectedAtMs else System.currentTimeMillis()
                secondsElapsed = ((System.currentTimeMillis() - baseMs) / 1000L).toInt().coerceAtLeast(0)
                delay(1000L)
            }
        }
    }

    val timerFormatted = String.format(Locale.US, "%02d:%02d", secondsElapsed / 60, secondsElapsed % 60)
    val remoteVideoBitmap = remember(callState.remoteVideoFrameBase64) {
        callState.remoteVideoFrameBase64?.let { CallMediaEngine.decodeVideoFrameBitmap(it) }
    }

    Dialog(
        onDismissRequest = onDeclineOrEnd,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("call_screen_dialog"),
            color = Color(0xFF090D16),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F172A), Color(0xFF090D16))
                        )
                    ),
            ) {
                if (isVideoCall && remoteVideoBitmap != null) {
                    Image(
                        bitmap = remoteVideoBitmap.asImageBitmap(),
                        contentDescription = appStr(R.string.call_title_video),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f)),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                ) {
                    // Top header & security status
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isVideoCall) appStr(R.string.call_title_video) else appStr(R.string.call_title_voice),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF34D399),
                                )
                            }
                        }

                        if (!hasAudioPerm || (isVideoCall && !hasCameraPerm)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.18f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = appStr(R.string.call_permission_needed),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFDE68A),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(
                                        onClick = {
                                            val needed = buildList {
                                                if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
                                                if (isVideoCall && !hasCameraPerm) add(Manifest.permission.CAMERA)
                                            }
                                            if (needed.isNotEmpty()) {
                                                permLauncher.launch(needed.toTypedArray())
                                            }
                                        },
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }
                    }

                    // Center peer stage + optional PiP self camera
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (remoteVideoBitmap == null) {
                                PeerAvatar(
                                    displayName = callState.peerName,
                                    colorIndex = callState.peerColorIndex,
                                    size = 128.dp,
                                    borderId = callState.peerBorderId,
                                    thumbnailBase64 = callState.peerAvatarBase64,
                                    isOnline = isConnected,
                                )
                                Spacer(Modifier.height(22.dp))
                            }
                            Text(
                                text = callState.peerName,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = when {
                                    isConnected -> "$timerFormatted · ${appStr(R.string.call_status_connected)}"
                                    isIncoming && isVideoCall -> appStr(R.string.call_incoming_video)
                                    isIncoming -> appStr(R.string.call_incoming_voice)
                                    else -> appStr(R.string.call_status_ringing)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isConnected) Color(0xFF38BDF8) else Color(0xFFFBBF24),
                                textAlign = TextAlign.Center,
                            )
                        }

                        if (!isIncoming && isVideoCall && callState.isCameraEnabled && hasCameraPerm) {
                            val maxFrameBytes = if (callState.transportMode == com.example.data.local.TransportMode.NEARBY) {
                                13_000
                            } else {
                                44_000
                            }
                            CameraSelfPreviewPip(
                                useFrontCamera = callState.useFrontCamera,
                                maxRawBytes = maxFrameBytes,
                                lifecycleOwner = lifecycleOwner,
                                onLocalVideoFrame = onLocalVideoFrame,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = 12.dp)
                                    .size(width = 112.dp, height = 156.dp),
                            )
                        }
                    }

                    // Bottom call controls
                    if (isIncoming) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onDeclineOrEnd,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("call_decline_button"),
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.call_decline), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val needed = buildList {
                                        if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
                                        if (isVideoCall && !hasCameraPerm) add(Manifest.permission.CAMERA)
                                    }
                                    if (needed.isNotEmpty()) {
                                        pendingAcceptAfterPerms = true
                                        permLauncher.launch(needed.toTypedArray())
                                    } else {
                                        onAccept()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("call_accept_button"),
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.call_accept), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (callState.isMuted) Color(0xFFEF4444) else Color(0xFF334155))
                                    .testTag("call_mute_button"),
                            ) {
                                Icon(
                                    imageVector = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = appStr(R.string.action_mute),
                                    tint = Color.White,
                                )
                            }

                            IconButton(
                                onClick = onToggleSpeaker,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (callState.isSpeakerOn) Color(0xFF3B82F6) else Color(0xFF334155))
                                    .testTag("call_speaker_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VolumeUp,
                                    contentDescription = appStr(R.string.action_speaker),
                                    tint = Color.White,
                                )
                            }

                            if (isVideoCall) {
                                IconButton(
                                    onClick = onToggleCamera,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(if (callState.isCameraEnabled) Color(0xFF3B82F6) else Color(0xFF334155))
                                        .testTag("call_camera_button"),
                                ) {
                                    Icon(
                                        imageVector = if (callState.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                        contentDescription = appStr(R.string.action_camera),
                                        tint = Color.White,
                                    )
                                }

                                IconButton(
                                    onClick = onFlipCamera,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF334155))
                                        .testTag("call_flip_camera_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FlipCameraAndroid,
                                        contentDescription = appStr(R.string.call_flip_camera),
                                        tint = Color.White,
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDeclineOrEnd,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .testTag("call_end_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = appStr(R.string.action_end_call),
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraSelfPreviewPip(
    useFrontCamera: Boolean,
    maxRawBytes: Int,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onLocalVideoFrame: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    DisposableEffect(useFrontCamera, maxRawBytes, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null
        val listener = Runnable {
            runCatching {
                val cameraProvider = providerFuture.get()
                boundProvider = cameraProvider
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            try {
                                val encoded = CallMediaEngine.encodeVideoFrameBase64(
                                    imageProxy = imageProxy,
                                    mirrorHorizontal = useFrontCamera,
                                    maxRawBytes = maxRawBytes,
                                )
                                if (encoded != null) {
                                    onLocalVideoFrame(encoded)
                                }
                            } finally {
                                imageProxy.close()
                            }
                        }
                    }

                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis,
                )
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { boundProvider?.unbindAll() }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Black,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
