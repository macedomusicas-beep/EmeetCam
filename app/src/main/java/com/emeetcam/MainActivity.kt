package com.emeetcam

import android.Manifest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.jiangdg.ausbc.callback.ICaptureCallBack
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private enum class St { IDLE, RECORDING, PAUSED }

    private var st = St.IDLE
    private var cam: CamFragment? = null
    private val segments = mutableListOf<File>()
    private var afterSegment: (() -> Unit)? = null
    private var accumulated = 0L
    private var segStart = 0L
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var txtTimer: TextView
    private lateinit var txtStatus: TextView
    private lateinit var btnRec: Button
    private lateinit var btnPause: Button
    private lateinit var btnStop: Button
    private lateinit var btnPhoto: Button
    private lateinit var btnFhd: Button
    private lateinit var btn4k: Button

    private val ticker = object : Runnable {
        override fun run() {
            updateTimer()
            handler.postDelayed(this, 500)
        }
    }

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            startCamera()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        txtTimer = findViewById(R.id.txtTimer)
        txtStatus = findViewById(R.id.txtStatus)
        btnRec = findViewById(R.id.btnRec)
        btnPause = findViewById(R.id.btnPause)
        btnStop = findViewById(R.id.btnStop)
        btnPhoto = findViewById(R.id.btnPhoto)
        btnFhd = findViewById(R.id.btnFhd)
        btn4k = findViewById(R.id.btn4k)

        btnRec.setOnClickListener { onRecord() }
        btnPause.setOnClickListener { onPauseResume() }
        btnStop.setOnClickListener { stopClick() }
        btnPhoto.setOnClickListener { onPhoto() }
        btnFhd.setOnClickListener { setResolution(1920, 1080, "Full HD") }
        btn4k.setOnClickListener { setResolution(3840, 2160, "4K") }

        updateUi()
        permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
    }

    private fun startCamera() {
        if (cam != null) return
        val f = CamFragment()
        supportFragmentManager.beginTransaction().replace(R.id.fragment_container, f).commit()
        cam = f
        txtStatus.text = "Conecte a câmera e autorize o USB"
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun segDir(): File {
        val d = getExternalFilesDir("segments") ?: filesDir
        d.mkdirs()
        return d
    }

    private fun setResolution(w: Int, h: Int, label: String) {
        val c = cam
        if (c == null || !c.ready()) {
            toast("Câmera ainda não está pronta")
            return
        }
        if (st != St.IDLE) {
            toast("Pare a gravação antes de trocar a resolução")
            return
        }
        if (!c.hasSize(w, h)) {
            toast("$label não está disponível nesta câmera/celular")
            return
        }
        c.setRes(w, h)
        txtStatus.text = "Resolução: $label"
    }

    private fun onRecord() {
        val c = cam
        if (c == null || !c.ready()) {
            toast("Câmera ainda não está pronta")
            return
        }
        segments.clear()
        accumulated = 0L
        startSegment()
        st = St.RECORDING
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        updateUi()
    }

    private fun startSegment() {
        val file = File(segDir(), "seg_${System.currentTimeMillis()}.mp4")
        segStart = System.currentTimeMillis()
        cam?.startRec(object : ICaptureCallBack {
            override fun onBegin() {}
            override fun onError(error: String?) {
                runOnUiThread { toast("Erro na gravação: $error") }
            }
            override fun onComplete(path: String?) {
                runOnUiThread {
                    if (path != null) segments.add(File(path))
                    val next = afterSegment
                    afterSegment = null
                    next?.invoke()
                }
            }
        }, file.absolutePath)
    }

    private fun onPauseResume() {
        when (st) {
            St.RECORDING -> {
                accumulated += System.currentTimeMillis() - segStart
                st = St.PAUSED
                afterSegment = null
                cam?.stopRec()
                updateUi()
            }
            St.PAUSED -> {
                startSegment()
                st = St.RECORDING
                updateUi()
            }
            else -> {}
        }
    }

    private fun stopClick() {
        when (st) {
            St.RECORDING -> {
                accumulated += System.currentTimeMillis() - segStart
                afterSegment = { finishRecording() }
                txtStatus.text = "Finalizando..."
                cam?.stopRec()
            }
            St.PAUSED -> finishRecording()
            else -> {}
        }
    }

    private fun finishRecording() {
        val files = segments.toList()
        segments.clear()
        st = St.IDLE
        handler.removeCallbacks(ticker)
        updateUi()
        if (files.isEmpty()) {
            toast("Nada foi gravado")
            return
        }
        txtStatus.text = "Salvando vídeo..."
        Thread {
            try {
                val out = File(segDir(), "final_${System.currentTimeMillis()}.mp4")
                if (files.size == 1) files[0].copyTo(out, true) else Merger.merge(files, out)
                val name = "EMEET_" + stamp() + ".mp4"
                Gallery.save(this, out, name, true)
                files.forEach { it.delete() }
                out.delete()
                runOnUiThread {
                    txtStatus.text = "Vídeo salvo na galeria"
                    toast("Salvo na galeria (pasta Movies/EmeetCam)")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    txtStatus.text = "Erro ao salvar"
                    toast("Erro ao salvar: ${e.message}")
                }
            }
        }.start()
    }

    private fun onPhoto() {
        val c = cam
        if (c == null || !c.ready()) {
            toast("Câmera ainda não está pronta")
            return
        }
        val file = File(segDir(), "photo_${System.currentTimeMillis()}.jpg")
        c.takePhoto(object : ICaptureCallBack {
            override fun onBegin() {}
            override fun onError(error: String?) {
                runOnUiThread { toast("Erro na foto: $error") }
            }
            override fun onComplete(path: String?) {
                Thread {
                    try {
                        val src = File(path ?: file.absolutePath)
                        Gallery.save(this@MainActivity, src, "EMEET_" + stamp() + ".jpg", false)
                        src.delete()
                        runOnUiThread { toast("Foto salva na galeria") }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Erro ao salvar foto: ${e.message}") }
                    }
                }.start()
            }
        }, file.absolutePath)
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun updateTimer() {
        var total = accumulated
        if (st == St.RECORDING) total += System.currentTimeMillis() - segStart
        val s = total / 1000
        txtTimer.text = String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }

    private fun updateUi() {
        btnRec.isEnabled = st == St.IDLE
        btnPause.isEnabled = st != St.IDLE
        btnStop.isEnabled = st != St.IDLE
        btnFhd.isEnabled = st == St.IDLE
        btn4k.isEnabled = st == St.IDLE
        btnPause.text = if (st == St.PAUSED) "▶ Continuar" else "⏸ Pausar"
        when (st) {
            St.RECORDING -> txtStatus.text = "Gravando..."
            St.PAUSED -> txtStatus.text = "Pausado"
            St.IDLE -> {}
        }
        updateTimer()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }
}
