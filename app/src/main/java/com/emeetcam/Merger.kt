package com.emeetcam

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Junta vários trechos MP4 (gravados entre pausas) em um único arquivo, sem recodificar. */
object Merger {
    fun merge(files: List<File>, out: File) {
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoIdx = -1
        var audioIdx = -1

        // Formatos de vídeo e áudio vêm do primeiro trecho
        val first = MediaExtractor()
        first.setDataSource(files[0].absolutePath)
        for (i in 0 until first.trackCount) {
            val f = first.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/") && videoIdx < 0) videoIdx = muxer.addTrack(f)
            if (mime.startsWith("audio/") && audioIdx < 0) audioIdx = muxer.addTrack(f)
        }
        first.release()
        muxer.start()

        var offsetV = 0L
        var offsetA = 0L
        val buffer = ByteBuffer.allocate(4 * 1024 * 1024)
        val info = MediaCodec.BufferInfo()
        val gap = 30000L // 30 ms entre trechos

        for (file in files) {
            val ex = MediaExtractor()
            ex.setDataSource(file.absolutePath)
            var endV = offsetV
            var endA = offsetA
            for (i in 0 until ex.trackCount) {
                val mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                val isVideo = mime.startsWith("video/")
                val isAudio = mime.startsWith("audio/")
                val target = if (isVideo) videoIdx else if (isAudio) audioIdx else -1
                if (target < 0) continue
                val offset = if (isVideo) offsetV else offsetA

                ex.selectTrack(i)
                ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                var maxPts = 0L
                while (true) {
                    buffer.clear()
                    val size = ex.readSampleData(buffer, 0)
                    if (size < 0) break
                    val pts = ex.sampleTime
                    info.set(0, size, pts + offset, ex.sampleFlags)
                    muxer.writeSampleData(target, buffer, info)
                    if (pts > maxPts) maxPts = pts
                    ex.advance()
                }
                ex.unselectTrack(i)
                if (isVideo) endV = offset + maxPts + gap else endA = offset + maxPts + gap
            }
            ex.release()
            offsetV = endV
            offsetA = endA
        }
        muxer.stop()
        muxer.release()
    }
}
