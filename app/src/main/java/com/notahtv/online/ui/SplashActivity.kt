package com.notahtv.online.ui

import android.content.Intent
import android.os.Bundle
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.notahtv.online.config.DnsConfig
import com.notahtv.online.data.SessionManager
import com.notahtv.online.databinding.ActivitySplashBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        DnsConfig.restoreLocalCache(this)
        GlobalScope.launch(Dispatchers.IO) {
            DnsConfig.loadPanelConfig(context = applicationContext, forceRefresh = true)
        }

        // Animação de entrada cinematográfica da logo NOTAH TV ONLINE
        binding.ivLogo.scaleX = 0.72f
        binding.ivLogo.scaleY = 0.72f
        binding.ivLogo.animate()
            .alpha(1f)
            .scaleX(1.04f)
            .scaleY(1.04f)
            .setDuration(750)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                binding.ivLogo.animate().scaleX(1.0f).scaleY(1.0f).setDuration(250).start()
            }
            .start()

        binding.tvSplashStatus.animate()
            .alpha(1f)
            .setStartDelay(350)
            .setDuration(550)
            .start()

        val session = SessionManager(this)
        lifecycleScope.launch {
            delay(1300)
            val next = if (session.isLoggedIn()) HomeActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@SplashActivity, next))
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }
    }
}
