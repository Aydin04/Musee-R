package com.ldjx.accountmanager

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import kotlin.concurrent.thread

object QrScannerBridge {
    @Volatile
    private var pendingCallback: ((String?, Boolean, String?) -> Unit)? = null

    fun setCallback(cb: (String?, Boolean, String?) -> Unit) {
        pendingCallback?.invoke(null, true, null)
        pendingCallback = cb
    }

    fun complete(content: String?, cancelled: Boolean, error: String?) {
        val cb = pendingCallback
        pendingCallback = null
        cb?.invoke(content, cancelled, error)
    }
}

class QrScannerActivity : AppCompatActivity() {
    private var barcodeView: DecoratedBarcodeView? = null
    private var torchBtn: TextView? = null
    private var torchOn = false
    private var finished = false

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startScanner()
            } else {
                Toast.makeText(
                    this,
                    AccountSessionLanguage.text(
                        "未授予相机权限，可直接点击下方「相册选图」识别二维码",
                        "Camera denied. You can still pick a QR image from your gallery below.",
                    ),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                decodeQrFromGalleryUri(uri)
            }
        }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    private fun buildPillButton(label: String, minWidthDp: Int = 48): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            minWidth = dp(minWidthDp)
            minHeight = dp(48)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.argb(165, 18, 24, 38))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.argb(72, 255, 255, 255))
            }
            isClickable = true
            isFocusable = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AccountSessionLanguage.init(this)
        runCatching { enableEdgeToEdge() }
        super.onCreate(savedInstanceState)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finishWith(null, true, null)
                }
            },
        )

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        val scanner = DecoratedBarcodeView(this).apply {
            setStatusText(
                AccountSessionLanguage.text(
                    "将另一台设备的同步二维码放入框内",
                    "Place the other device’s sync QR code in the frame",
                ),
            )
            setTorchListener(object : DecoratedBarcodeView.TorchListener {
                override fun onTorchOn() {
                    torchOn = true
                    updateTorchLabel()
                }

                override fun onTorchOff() {
                    torchOn = false
                    updateTorchLabel()
                }
            })
        }
        barcodeView = scanner
        root.addView(
            scanner,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        val cancelBtn = buildPillButton(
            AccountSessionLanguage.text("← 返回", "← Back"),
            minWidthDp = 48,
        ).apply {
            contentDescription = AccountSessionLanguage.text("取消扫码", "Cancel scan")
            setOnClickListener {
                finishWith(null, true, null)
            }
        }

        val titleView = TextView(this).apply {
            text = AccountSessionLanguage.text("扫码同步", "QR Sync")
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val spacer = TextView(this).apply {
            minWidth = dp(48)
            minHeight = dp(48)
        }

        topBar.addView(cancelBtn)
        topBar.addView(titleView)
        topBar.addView(spacer)
        root.addView(
            topBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            ),
        )

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(14), dp(20), dp(20))
        }

        val hasFlash = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (hasFlash) {
            val flashBtn = buildPillButton(
                AccountSessionLanguage.text("手电筒", "Flash"),
                minWidthDp = 112,
            ).apply {
                contentDescription = AccountSessionLanguage.text("开关手电筒", "Toggle flashlight")
                setOnClickListener {
                    if (torchOn) {
                        barcodeView?.setTorchOff()
                    } else {
                        barcodeView?.setTorchOn()
                    }
                }
            }
            torchBtn = flashBtn
            bottomBar.addView(
                flashBtn,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    marginEnd = dp(12)
                },
            )
        }

        val galleryBtn = buildPillButton(
            AccountSessionLanguage.text("相册选图", "From Gallery"),
            minWidthDp = 128,
        ).apply {
            contentDescription = AccountSessionLanguage.text("从相册选择二维码图片", "Pick QR code from gallery")
            setOnClickListener {
                pickImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }
        }
        bottomBar.addView(galleryBtn)

        root.addView(
            bottomBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ),
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            topBar.setPadding(dp(16) + bars.left, dp(12) + bars.top, dp(16) + bars.right, dp(12))
            bottomBar.setPadding(dp(20) + bars.left, dp(14), dp(20) + bars.right, dp(20) + bars.bottom)
            insets
        }

        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startScanner()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun updateTorchLabel() {
        val btn = torchBtn ?: return
        btn.text = if (torchOn) {
            AccountSessionLanguage.text("关闭手电", "Flash On")
        } else {
            AccountSessionLanguage.text("手电筒", "Flash")
        }
        (btn.background as? GradientDrawable)?.setColor(
            if (torchOn) Color.argb(210, 0, 100, 224) else Color.argb(165, 18, 24, 38),
        )
    }

    private fun decodeQrFromGalleryUri(uri: Uri) {
        thread(name = "maam-qr-gallery-decode") {
            val decoded = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sampleSize = 1
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxDim / sampleSize > 1600) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bmp = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching null
                try {
                    val w = bmp.width
                    val h = bmp.height
                    val pixels = IntArray(w * h)
                    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                    val source = RGBLuminanceSource(w, h, pixels)
                    val bitmap = BinaryBitmap(HybridBinarizer(source))
                    MultiFormatReader().decode(bitmap)?.text?.trim()?.takeIf { it.isNotEmpty() }
                } finally {
                    bmp.recycle()
                }
            }.getOrNull()

            runOnUiThread {
                if (finished) return@runOnUiThread
                if (decoded != null) {
                    finishWith(decoded, false, null)
                } else {
                    Toast.makeText(
                        this,
                        AccountSessionLanguage.text(
                            "未在所选图片中识别到有效二维码",
                            "No valid QR code found in the selected image",
                        ),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    private fun startScanner() {
        val view = barcodeView ?: return
        view.resume()
        view.decodeSingle(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult?) {
                val text = result?.text?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    finishWith(text, false, null)
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            barcodeView?.resume()
        }
    }

    override fun onPause() {
        if (torchOn) {
            runCatching { barcodeView?.setTorchOff() }
        }
        barcodeView?.pause()
        super.onPause()
    }

    private fun finishWith(content: String?, cancelled: Boolean, error: String?) {
        if (finished) return
        finished = true
        QrScannerBridge.complete(content, cancelled, error)
        finish()
    }
}
