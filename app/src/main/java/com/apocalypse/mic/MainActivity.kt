package com.apocalypse.mic

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.max

class MainActivity : Activity() {
    private val requestMic = 41
    private val running = AtomicBoolean(false)
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var audioTrack: AudioTrack? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var outputVolume = 0.85f

    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var volumeLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(34), dp(24), dp(24))
            setBackgroundColor(0xFF10111A.toInt())
        }

        val brand = TextView(this).apply {
            text = "APOCALYPSE MIC"
            textSize = 23f
            letterSpacing = 0.12f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(brand, matchWrap())

        val subtitle = TextView(this).apply {
            text = "YOUR PHONE. YOUR VOICE. YOUR SPEAKER."
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(0xFF9CA3B8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(9), 0, dp(34))
        }
        root.addView(subtitle, matchWrap())

        status = TextView(this).apply {
            text = "READY"
            textSize = 29f
            letterSpacing = 0.08f
            setTextColor(0xFFB9B2FF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        }
        root.addView(status, matchWrap())

        val help = TextView(this).apply {
            text = "Connect your Bluetooth speaker in Android settings, then start the mic."
            textSize = 14f
            setTextColor(0xFFB8BDCC.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), dp(28))
        }
        root.addView(help, matchWrap())

        startButton = Button(this).apply {
            text = "START MICROPHONE"
            isAllCaps = false
            textSize = 16f
            setOnClickListener { requestOrStart() }
        }
        root.addView(startButton, LinearLayout.LayoutParams(-1, dp(58)))

        stopButton = Button(this).apply {
            text = "STOP"
            isAllCaps = false
            textSize = 15f
            isEnabled = false
            setOnClickListener { stopMicrophone() }
        }
        val stopParams = LinearLayout.LayoutParams(-1, dp(52))
        stopParams.topMargin = dp(12)
        root.addView(stopButton, stopParams)

        volumeLabel = TextView(this).apply {
            text = "SPEAKER VOLUME   85%"
            textSize = 13f
            setTextColor(0xFFE5E7EF.toInt())
            setPadding(0, dp(34), 0, dp(8))
        }
        root.addView(volumeLabel, matchWrap())

        val volume = SeekBar(this).apply {
            max = 100
            progress = 85
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    outputVolume = progress / 100f
                    audioTrack?.setVolume(outputVolume)
                    volumeLabel.text = "SPEAKER VOLUME   $progress%"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        root.addView(volume, matchWrap())

        val warning = TextView(this).apply {
            text = "TIP: Keep the phone away from the speaker to reduce echo and feedback. Bluetooth may introduce a slight delay."
            textSize = 12f
            setTextColor(0xFF8F96AA.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(28), dp(4), 0)
        }
        root.addView(warning, matchWrap())
        setContentView(root)
    }

    private fun requestOrStart() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startMicrophone()
        } else {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestMic)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestMic) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startMicrophone()
            else Toast.makeText(this, "Microphone permission is required.", Toast.LENGTH_LONG).show()
        }
    }

    private fun startMicrophone() {
        if (running.get()) return
        val sampleRate = 48000
        val inputMin = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val outputMin = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (inputMin <= 0 || outputMin <= 0) {
            Toast.makeText(this, "This device does not support the required audio format.", Toast.LENGTH_LONG).show()
            return
        }
        val bufferSize = max(max(inputMin, outputMin) * 2, sampleRate)
        try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            val player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (recorder.state != AudioRecord.STATE_INITIALIZED || player.state != AudioTrack.STATE_INITIALIZED) {
                recorder.release(); player.release()
                Toast.makeText(this, "Could not initialize audio on this phone.", Toast.LENGTH_LONG).show()
                return
            }
            audioRecord = recorder
            audioTrack = player
            player.setVolume(outputVolume)
            recorder.startRecording()
            player.play()
            running.set(true)
            status.text = "LIVE"
            status.setTextColor(0xFF67E8A5.toInt())
            startButton.isEnabled = false
            stopButton.isEnabled = true

            worker = thread(name = "ApocalypseMic-Audio") {
                val buffer = ShortArray(bufferSize / 2)
                try {
                    while (running.get()) {
                        val count = recorder.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                        if (count > 0 && running.get()) {
                            var offset = 0
                            while (offset < count && running.get()) {
                                val written = player.write(buffer, offset, count - offset, AudioTrack.WRITE_BLOCKING)
                                if (written <= 0) break
                                offset += written
                            }
                        } else if (count < 0) {
                            break
                        }
                    }
                } catch (_: Exception) {
                    // The user may disconnect the output device or revoke permission while live.
                } finally {
                    runOnUiThread { if (running.get()) stopMicrophone() }
                }
            }
        } catch (e: SecurityException) {
            Toast.makeText(this, "Allow microphone access and try again.", Toast.LENGTH_LONG).show()
            stopMicrophone()
        } catch (e: Exception) {
            Toast.makeText(this, "Audio could not start: ${e.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
            stopMicrophone()
        }
    }

    private fun stopMicrophone() {
        running.set(false)
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioTrack?.pause(); audioTrack?.flush(); audioTrack?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        try { audioTrack?.release() } catch (_: Exception) {}
        audioRecord = null
        audioTrack = null
        worker = null
        if (::status.isInitialized) {
            status.text = "READY"
            status.setTextColor(0xFFB9B2FF.toInt())
            startButton.isEnabled = true
            stopButton.isEnabled = false
        }
    }

    override fun onDestroy() {
        stopMicrophone()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
}
