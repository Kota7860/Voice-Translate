package com.voicetranslate

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var spinnerSource: Spinner
    private lateinit var spinnerTarget: Spinner
    private lateinit var btnStartStop: Button

    private var isRunning = false

    // Sorted list of (mlKitCode, displayName) pairs
    private val languages: List<Pair<String, String>> by lazy {
        TranslateLanguage.getAllLanguages()
            .map { code -> code to Locale.forLanguageTag(code).getDisplayName(Locale.ENGLISH).ifEmpty { code } }
            .sortedBy { it.second }
    }

    private val requestAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) checkOverlayPermission()
        else Toast.makeText(this, "Microphone permission is required", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        spinnerSource = findViewById(R.id.spinner_source)
        spinnerTarget = findViewById(R.id.spinner_target)
        btnStartStop = findViewById(R.id.btn_start_stop)

        val names = languages.map { it.second }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerSource.adapter = adapter
        spinnerTarget.adapter = adapter

        // Default: English → Japanese
        spinnerSource.setSelection(languages.indexOfFirst { it.first == "en" }.coerceAtLeast(0))
        spinnerTarget.setSelection(languages.indexOfFirst { it.first == "ja" }.coerceAtLeast(0))

        btnStartStop.setOnClickListener {
            if (isRunning) stopTranslation() else checkPermissionsAndStart()
        }
    }

    override fun onResume() {
        super.onResume()
        // If returning from overlay permission screen, retry start if button was pressed
    }

    private fun checkPermissionsAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            checkOverlayPermission()
        }
    }

    private fun checkOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Grant the 'Display over other apps' permission, then tap Start again",
                Toast.LENGTH_LONG
            ).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        } else {
            startTranslation()
        }
    }

    private fun startTranslation() {
        val sourceLang = languages[spinnerSource.selectedItemPosition].first
        val targetLang = languages[spinnerTarget.selectedItemPosition].first

        if (sourceLang == targetLang) {
            Toast.makeText(this, "Source and target language must differ", Toast.LENGTH_SHORT).show()
            return
        }

        startForegroundService(
            Intent(this, OverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_SOURCE_LANG, sourceLang)
                putExtra(OverlayService.EXTRA_TARGET_LANG, targetLang)
            }
        )
        isRunning = true
        btnStartStop.text = getString(R.string.stop)
    }

    private fun stopTranslation() {
        stopService(Intent(this, OverlayService::class.java))
        isRunning = false
        btnStartStop.text = getString(R.string.start)
    }
}
