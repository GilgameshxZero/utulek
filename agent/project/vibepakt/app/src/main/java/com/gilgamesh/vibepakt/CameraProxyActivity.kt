package com.gilgamesh.vibepakt

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle

class CameraProxyActivity : Activity() {
    private var forwarded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            finish()
            return
        }
        val src = intent ?: run {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val target = Intent(src).apply {
            component = ComponentName(CAMERA_PACKAGE, CAMERA_ACTIVITY)
            selector = null
        }
        val uriFlags = src.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if (uriFlags != 0) {
            src.data?.let { grantUriPermission(CAMERA_PACKAGE, it, uriFlags) }
            src.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let {
                        grantUriPermission(CAMERA_PACKAGE, it, uriFlags)
                    }
                }
            }
        }
        try {
            startActivityForResult(target, REQUEST_CAMERA)
            forwarded = true
        } catch (_: Throwable) {
            setResult(RESULT_CANCELED)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CAMERA) {
            setResult(resultCode, data)
            finish()
        }
    }

    override fun onDestroy() {
        if (!forwarded && !isFinishing) {
            setResult(RESULT_CANCELED)
            finish()
        }
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_CAMERA = 1001
        private const val CAMERA_PACKAGE = "org.fossify.camera"
        private const val CAMERA_ACTIVITY = "org.fossify.camera.activities.MainActivity"
    }
}
