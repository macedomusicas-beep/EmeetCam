package com.emeetcam

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.jiangdg.ausbc.CameraClient
import com.jiangdg.ausbc.base.CameraFragment
import com.jiangdg.ausbc.callback.ICaptureCallBack
import com.jiangdg.ausbc.camera.CameraUvcStrategy
import com.jiangdg.ausbc.camera.bean.CameraRequest
import com.jiangdg.ausbc.render.env.RotateType
import com.jiangdg.ausbc.widget.AspectRatioTextureView
import com.jiangdg.ausbc.widget.IAspectRatio

class CamFragment : CameraFragment() {

    private var previewContainer: FrameLayout? = null

    override fun getRootView(inflater: LayoutInflater, container: ViewGroup?): View? {
        val v = inflater.inflate(R.layout.fragment_cam, container, false)
        previewContainer = v.findViewById(R.id.preview_container)
        return v
    }

    override fun getCameraView(): IAspectRatio? = AspectRatioTextureView(requireContext())

    override fun getCameraViewContainer(): ViewGroup? = previewContainer

    override fun getCameraClient(): CameraClient? {
        return CameraClient.newBuilder(requireContext())
            .setEnableGLES(true)
            .setRawImage(true)
            .setCameraStrategy(CameraUvcStrategy(requireContext()))
            .setCameraRequest(
                CameraRequest.Builder()
                    .setFrontCamera(false)
                    .setPreviewWidth(1920)
                    .setPreviewHeight(1080)
                    .create()
            )
            .setDefaultRotateType(RotateType.ANGLE_0)
            .openDebug(false)
            .build()
    }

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
