package com.qingmiao.jxau.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.provider.Settings
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * 零新增依赖的相机扫码弹窗（Camera2 + ImageReader YUV_420_888 + ZXing 本地解码，纯离线不上传）。
 * - 自动申请 CAMERA 权限；拒绝后提供系统设置入口与相册识码兜底；
 * - 相机帧只在 Y 亮度平面解码，约 260ms 节流，识别到任意二维码内容后回调一次并关闭；
 * - 退出组合时释放相机、Session、ImageReader 与后台线程。
 */
@Composable
fun QrCameraScannerDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    title: String = "相机扫码导入",
) {
    val ctx = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) permLauncher.launch(Manifest.permission.CAMERA)
    }

    val resultRef by rememberUpdatedState(onResult)
    val previewView = remember { TextureView(ctx) }
    val found = remember { AtomicBoolean(false) }
    val holder = remember { CameraScanHolder() }
    DisposableEffect(hasPermission) {
        onDispose { holder.close() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (hasPermission) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize(),
                )
                LaunchedEffect(hasPermission) {
                    holder.open(ctx, previewView) { text ->
                        if (found.compareAndSet(false, true)) {
                            resultRef(text)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (permissionDenied) "需要相机权限才能扫码" else "正在申请相机权限…",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "相机仅在本机识别二维码，不会保存或上传画面；也可以直接使用相册识码。",
                        color = Color(0xFFBDBDBD),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("授予相机权限") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", ctx.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { ctx.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("去系统设置开启", color = Color.White) }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDismiss) { Text("关闭", color = Color.White) }
            }

            if (hasPermission) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)).padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("将课表二维码对准取景框，识别后自动进入导入预览", color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                holder.close()
                                onPickGallery()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp),
                        ) { Text("相册识码", color = Color.White) }
                    }
                }
            } else {
                Spacer(Modifier.height(1.dp))
            }
        }
    }
}

/** 管理 Camera2 生命周期与 Y 平面二维码解码，全部在独立 HandlerThread 上执行。 */
private class CameraScanHolder {
    @Volatile private var active = false
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var previewSurface: Surface? = null
    private var lastScanAt = 0L

    @SuppressLint("MissingPermission")
    fun open(ctx: Context, view: TextureView, onDecoded: (String) -> Unit) {
        if (active) return
        val mgr = ctx.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = runCatching {
            mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: mgr.cameraIdList.firstOrNull()
        }.getOrNull() ?: return
        val chars = runCatching { mgr.getCameraCharacteristics(cameraId) }.getOrNull() ?: return
        val map: StreamConfigurationMap? = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSize = chooseSize(map?.getOutputSizes(SurfaceTexture::class.java), 1280, 720)
        val analyzeSize = chooseAnalyzeSize(map?.getOutputSizes(ImageFormat.YUV_420_888))

        val thread = HandlerThread("jxau_qr_scan").also { it.start() }
        val handler = Handler(thread.looper)
        val imageReader = ImageReader.newInstance(analyzeSize.width, analyzeSize.height, ImageFormat.YUV_420_888, 2)
        val preview = Surface(view.surfaceTexture)
        active = true
        bgThread = thread
        bgHandler = handler
        reader = imageReader
        previewSurface = preview

        imageReader.setOnImageAvailableListener({ r ->
            val img = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastScanAt < 260) return@setOnImageAvailableListener
                lastScanAt = now
                val plane = img.planes[0]
                val buffer = plane.buffer
                val w = img.width
                val h = img.height
                val stride = plane.rowStride
                val need = stride * h
                if (stride < w || need <= 0 || buffer.remaining() < need) return@setOnImageAvailableListener
                val bytes = ByteArray(need)
                buffer.position(0)
                buffer.get(bytes, 0, need)
                val text = QrShareHelper.decodeYPlane(bytes, w, h, stride)
                if (!text.isNullOrBlank() && active) {
                    val main = Handler(ctx.applicationContext.mainLooper)
                    main.post { if (active) onDecoded(text) }
                }
            } catch (_: Throwable) {
                // 单帧解码失败忽略，等下一帧
            } finally {
                runCatching { img.close() }
            }
        }, handler)

        val appCtx = ctx.applicationContext
        @SuppressLint("MissingPermission")
        fun openCamera() {
            if (!active) return
            runCatching {
                mgr.openCamera(cameraId, object : CameraDevice.StateCallback() {
                    override fun onOpened(cam: CameraDevice) {
                        if (!active) {
                            runCatching { cam.close() }
                            return
                        }
                        device = cam
                        startSession(cam, appCtx, onDecoded)
                    }
                    override fun onDisconnected(cam: CameraDevice) {
                        runCatching { cam.close() }
                        device = null
                    }
                    override fun onError(cam: CameraDevice, error: Int) {
                        runCatching { cam.close() }
                        device = null
                    }
                }, handler)
            }
        }

        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) { openCamera() }
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        if (view.isAvailable) openCamera()
    }

    private fun startSession(cam: CameraDevice, ctx: Context, onDecoded: (String) -> Unit) {
        val preview = previewSurface ?: return
        val imageReader = reader ?: return
        val handler = bgHandler ?: return
        val surfaces = listOf(preview, imageReader.surface)
        cam.createCaptureSession(surfaces, object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(s: CameraCaptureSession) {
                if (!active) {
                    runCatching { s.close() }
                    return
                }
                session = s
                val req = runCatching {
                    cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(preview)
                        addTarget(imageReader.surface)
                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    }.build()
                }.getOrNull() ?: return
                runCatching { s.setRepeatingRequest(req, null, handler) }
            }
            override fun onConfigureFailed(s: CameraCaptureSession) {
                runCatching { s.close() }
            }
        }, handler)
    }

    fun close() {
        active = false
        runCatching { session?.close() }
        session = null
        runCatching { device?.close() }
        device = null
        runCatching { reader?.close() }
        reader = null
        runCatching { previewSurface?.release() }
        previewSurface = null
        runCatching { bgThread?.quitSafely() }
        bgThread = null
        bgHandler = null
    }

    private fun chooseSize(sizes: Array<Size>?, targetW: Int, targetH: Int): Size {
        val list = sizes?.toList().orEmpty().filter { it.width > 0 && it.height > 0 }
        if (list.isEmpty()) return Size(1280, 720)
        return list.minByOrNull { abs(it.width * it.height - targetW * targetH) } ?: Size(1280, 720)
    }

    private fun chooseAnalyzeSize(sizes: Array<Size>?): Size {
        val list = sizes?.toList().orEmpty().filter { it.width in 320..1280 && it.height in 240..1280 }
        if (list.isEmpty()) return Size(640, 480)
        return list.minByOrNull { abs(it.width * it.height - 960 * 720) } ?: Size(640, 480)
    }
}
