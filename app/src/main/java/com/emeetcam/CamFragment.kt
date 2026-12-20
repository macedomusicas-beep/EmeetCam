package com.emeetcam

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.jiangdongguo.ausbc.base.CameraFragment
import com.jiangdongguo.ausbc.callback.ICaptureCallBack
import com.jiangdongguo.ausbc.camera.bean.CameraRequest
import com.jiangdongguo.ausbc.widget.AspectRatioTextureView
import com.jiangdongguo.ausbc.widget.IAspectRatio

class CamFragment : CameraFragment() {

    private var previewContainer: FrameLayout? = null

    override fun getRootView(inflater: LayoutInflater, container: ViewGroup?): View? {
        val v = inflater.inflate(R.layout.fragment_cam, container, false)
        previewContainer = v.findViewById(R.id.preview_container)
        return v
    }

    override fun getCameraView(): IAspectRatio? = AspectRatioTextureView(requireContext())

    override fun getCameraViewContainer(): ViewGroup? = previewContainer

    override fun getCameraRequest(): CameraRequest {
        return CameraRequest.Builder()
            .setPreviewWidth(1920)
            .setPreviewHeight(1080)
            .setRenderMode(CameraRequest.RenderMode.OPENGL)
            .setAspectRatioShow(true)
            .setAudioSource(CameraRequest.AudioSource.SOURCE_AUTO)
            .create()
    }

    // Funções públicas que o app usa
    fun ready(): Boolean = isCameraOpened()

    fun startRec(cb: ICaptureCallBack, path: String) {
        captureVideoStart(cb, path)
    }

    fun stopRec() {
        captureVideoStop()
    }

    fun takePhoto(cb: ICaptureCallBack, path: String) {
        captureImage(cb, path)
    }

    fun hasSize(w: Int, h: Int): Boolean {
        val list = getAllPreviewSizes() ?: return false
        return list.any { it.width == w && it.height == h }
    }

    fun setRes(w: Int, h: Int) {
        updateResolution(w, h)
    }
}
