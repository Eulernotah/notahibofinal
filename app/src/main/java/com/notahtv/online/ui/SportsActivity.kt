package com.notahtv.online.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import com.notahtv.online.databinding.ActivitySportsBinding

/**
 * Abre o portal de Jogos de Hoje (https://jogos.pulsepp.com) diretamente dentro do app,
 * com suporte a rolagem pelo controle remoto (setas Cima/Baixo).
 */
class SportsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySportsBinding

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySportsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        FocusAnimator.attach(binding.btnBack, binding.btnReload, scale = 1.05f)

        binding.btnBack.setOnClickListener {
            if (binding.webSports.canGoBack()) binding.webSports.goBack()
            else finish()
        }

        binding.btnReload.setOnClickListener {
            binding.webSports.reload()
        }

        val settings = binding.webSports.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

        binding.webSports.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                binding.progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                binding.progressBar.visibility = View.GONE
            }
        }

        binding.webSports.loadUrl(SPORTS_URL)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                binding.webSports.scrollBy(0, 220)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (binding.webSports.scrollY > 0) {
                    binding.webSports.scrollBy(0, -220)
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            KeyEvent.KEYCODE_BACK -> {
                if (binding.webSports.canGoBack()) {
                    binding.webSports.goBack()
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    companion object {
        private const val SPORTS_URL = "https://jogos.pulsepp.com"
    }
}
