package com.notahtv.online.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.notahtv.online.R
import com.notahtv.online.config.DnsConfig
import com.notahtv.online.data.CatalogCache
import com.notahtv.online.data.DeviceIdentity
import com.notahtv.online.data.M3uParser
import com.notahtv.online.data.PanelApi
import com.notahtv.online.data.RemotePlaylist
import com.notahtv.online.data.SessionManager
import com.notahtv.online.data.XtreamApi
import com.notahtv.online.databinding.ActivityHomeBinding
import com.notahtv.online.databinding.ItemRecentPosterBinding
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FeaturedMedia(
    val id: Int,
    val title: String,
    val imageUrl: String,
    val isSeries: Boolean,
    val extension: String? = "mp4",
    val plot: String? = null
)

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var session: SessionManager
    private lateinit var recentAdapter: RecentAdapter

    private var featuredList: List<FeaturedMedia> = emptyList()
    private var currentHeroIndex: Int = 0
    private var currentHeroItem: FeaturedMedia? = null

    private val uiHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            binding.tvClock.text = SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())
            uiHandler.postDelayed(this, 30_000)
        }
    }
    private val backdropSlideRunnable = object : Runnable {
        override fun run() {
            if (featuredList.isNotEmpty()) {
                currentHeroIndex = (currentHeroIndex + 1) % featuredList.size
                showFeaturedHero(featuredList[currentHeroIndex], currentHeroIndex + 1, featuredList.size)
            }
            uiHandler.postDelayed(this, 6000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        session = SessionManager(this)
        if (!session.isLoggedIn()) {
            goToLogin()
            return
        }

        if (session.isM3uMode()) {
            val extracted = M3uParser.extractXtreamCredentials(session.getM3uUrl().orEmpty())
            if (extracted != null) {
                session.saveXtreamSession(
                    dns = extracted.dns,
                    username = extracted.username,
                    password = extracted.password,
                    expDateUnix = "",
                    status = "Active",
                    playlistName = session.getPlaylistName()
                )
            }
        }

        applyRemoteBranding()
        updateHeaderInfo()

        FocusAnimator.attach(
            binding.cardLiveTv, binding.cardMovies, binding.cardSeries,
            binding.cardKids, binding.cardSports, binding.cardContinue,
            binding.btnStreamNetflix, binding.btnStreamPrime, binding.btnStreamDisney,
            binding.btnStreamMax, binding.btnStreamGloboplay, binding.btnStreamApple,
            binding.btnSwitchList, binding.btnLogout, binding.btnHeroWatch,
            scale = 1.05f
        )

        recentAdapter = RecentAdapter(
            onFocus = { item, pos -> showFeaturedHero(item, pos + 1, featuredList.size) },
            onClick = { item -> openFeaturedMedia(item) }
        )
        binding.rvRecent.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecent.adapter = recentAdapter

        binding.btnHeroWatch.setOnClickListener {
            currentHeroItem?.let { openFeaturedMedia(it) }
        }

        binding.cardLiveTv.requestFocus()

        binding.cardLiveTv.setOnClickListener {
            if (session.isM3uMode()) openM3u("TV AO VIVO", null, false)
            else startActivity(Intent(this, LiveTvActivity::class.java))
        }

        binding.cardMovies.setOnClickListener {
            if (session.isM3uMode()) openM3u("FILMES", arrayListOf("filme", "vod", "cinema", "lanç", "lanc"), false)
            else startActivity(Intent(this, VodActivity::class.java))
        }

        binding.cardSeries.setOnClickListener {
            if (session.isM3uMode()) openM3u("SÉRIES", arrayListOf("serie", "série", "temporada"), false)
            else startActivity(Intent(this, SeriesActivity::class.java))
        }

        binding.cardKids.setOnClickListener {
            if (session.isM3uMode()) openM3u("ÁREA KIDS", null, true)
            else startActivity(Intent(this, KidsHubActivity::class.java))
        }

        binding.cardSports.setOnClickListener {
            startActivity(Intent(this, SportsActivity::class.java))
        }

        binding.cardContinue.setOnClickListener {
            startActivity(Intent(this, ContinueWatchingActivity::class.java))
        }

        binding.btnSwitchList.setOnClickListener { openMultiListSwitcher() }

        binding.btnLogout.setOnClickListener {
            CatalogCache.clear()
            session.clear()
            goToLogin()
        }

        binding.btnStreamNetflix.setOnClickListener {
            openStreamingVod("NETFLIX", "#E50914", arrayListOf("netflix"))
        }
        binding.btnStreamPrime.setOnClickListener {
            openStreamingVod("PRIME VIDEO", "#00A8E1", arrayListOf("prime", "amazon"))
        }
        binding.btnStreamDisney.setOnClickListener {
            openStreamingVod("DISNEY+", "#3B82F6", arrayListOf("disney", "star+", "star plus"))
        }
        binding.btnStreamMax.setOnClickListener {
            openStreamingVod("MAX / HBO", "#9B6DFF", arrayListOf("max", "hbo"))
        }
        binding.btnStreamGloboplay.setOnClickListener {
            openStreamingVod("GLOBOPLAY", "#FF5722", arrayListOf("globoplay", "globo"))
        }
        binding.btnStreamApple.setOnClickListener {
            openStreamingVod("APPLE TV+", "#D1D5DB", arrayListOf("apple", "paramount"))
        }

        loadRecentSlideshow()
    }

    override fun onStart() {
        super.onStart()
        uiHandler.post(clockRunnable)
        uiHandler.postDelayed(backdropSlideRunnable, 6000)
    }

    override fun onStop() {
        super.onStop()
        uiHandler.removeCallbacks(clockRunnable)
        uiHandler.removeCallbacks(backdropSlideRunnable)
    }

    private fun openM3u(title: String, keywords: ArrayList<String>?, kidsOnly: Boolean) {
        startActivity(Intent(this, M3uActivity::class.java).apply {
            putExtra(M3uActivity.EXTRA_SCREEN_TITLE, title)
            putExtra(M3uActivity.EXTRA_KIDS_ONLY, kidsOnly)
            if (keywords != null) putStringArrayListExtra(M3uActivity.EXTRA_KEYWORDS, keywords)
        })
    }

    private fun loadRecentSlideshow() {
        if (session.isM3uMode()) {
            binding.tvHeroBadge.text = "LISTA M3U CONECTADA"
            binding.tvHeroTitle.text = session.getPlaylistName()
            return
        }
        val dns = session.getDns() ?: return
        val user = session.getUsername() ?: return
        val pass = session.getPassword() ?: return

        lifecycleScope.launch {
            val vodCatsDef = async { XtreamApi.getVodCategories(dns, user, pass) }
            val seriesCatsDef = async { XtreamApi.getSeriesCategories(dns, user, pass) }

            val vodCats = vodCatsDef.await()
            val seriesCats = seriesCatsDef.await()

            val targetVodCat = vodCats.firstOrNull {
                val n = it.categoryName.lowercase()
                n.contains("lanç") || n.contains("lanc") || n.contains("novidad") || n.contains("2026") || n.contains("2025")
            } ?: vodCats.firstOrNull()

            val targetSeriesCat = seriesCats.firstOrNull {
                val n = it.categoryName.lowercase()
                n.contains("lanç") || n.contains("lanc") || n.contains("novidad") || n.contains("netflix") || n.contains("2026")
            } ?: seriesCats.firstOrNull()

            val moviesDef = async {
                targetVodCat?.let { XtreamApi.getVodStreams(dns, user, pass, it.categoryId) } ?: emptyList()
            }
            val seriesDef = async {
                targetSeriesCat?.let { XtreamApi.getSeries(dns, user, pass, it.categoryId) } ?: emptyList()
            }

            val latestMovies = moviesDef.await()
                .filter { !it.streamIcon.isNullOrBlank() }
                .sortedByDescending { it.streamId }
                .take(10)
                .map { FeaturedMedia(it.streamId, it.name, it.streamIcon.orEmpty(), false, it.containerExtension) }

            val latestSeries = seriesDef.await()
                .filter { !it.cover.isNullOrBlank() }
                .sortedByDescending { it.seriesId }
                .take(10)
                .map { FeaturedMedia(it.seriesId, it.name, it.cover.orEmpty(), true, plot = it.plot) }

            val mixed = ArrayList<FeaturedMedia>()
            val maxSize = maxOf(latestMovies.size, latestSeries.size)
            for (i in 0 until maxSize) {
                if (i < latestMovies.size) mixed.add(latestMovies[i])
                if (i < latestSeries.size) mixed.add(latestSeries[i])
            }

            featuredList = mixed
            recentAdapter.submitList(mixed)
            if (mixed.isNotEmpty()) {
                currentHeroIndex = 0
                showFeaturedHero(mixed[0], 1, mixed.size)
            } else {
                binding.tvHeroTitle.text = "NOTAH TV ONLINE"
            }
        }
    }

    private fun showFeaturedHero(item: FeaturedMedia, pos: Int, total: Int) {
        currentHeroItem = item
        binding.tvHeroBadge.text = if (item.isSeries) "SÉRIE ADICIONADA RECENTEMENTE" else "FILME ADICIONADO RECENTEMENTE"
        binding.tvHeroTitle.text = item.title
        binding.tvSlideCounter.text = if (total > 0) "$pos / $total" else ""
        binding.btnHeroWatch.visibility = View.VISIBLE

        if (item.imageUrl.isNotBlank()) {
            Glide.with(this)
                .load(item.imageUrl)
                .transition(DrawableTransitionOptions.withCrossFade(600))
                .centerCrop()
                .into(binding.ivHomeBackground)
        }
    }

    private fun openFeaturedMedia(item: FeaturedMedia) {
        val dns = session.getDns().orEmpty()
        val user = session.getUsername().orEmpty()
        val pass = session.getPassword().orEmpty()

        if (item.isSeries) {
            startActivity(Intent(this, SeriesDetailActivity::class.java).apply {
                putExtra(SeriesDetailActivity.EXTRA_SERIES_ID, item.id)
                putExtra(SeriesDetailActivity.EXTRA_SERIES_TITLE, item.title)
                putExtra(SeriesDetailActivity.EXTRA_SERIES_COVER, item.imageUrl)
                putExtra(SeriesDetailActivity.EXTRA_SERIES_PLOT, item.plot)
            })
        } else {
            val url = XtreamApi.buildVodStreamUrl(dns, user, pass, item.id, item.extension)
            startActivity(Intent(this, PlayerActivity::class.java).apply {
                putExtra(PlayerActivity.EXTRA_URL, url)
                putExtra(PlayerActivity.EXTRA_TITLE, item.title)
                putExtra(PlayerActivity.EXTRA_POSTER, item.imageUrl)
                putExtra(PlayerActivity.EXTRA_IS_LIVE, false)
            })
        }
    }

    private fun openStreamingVod(name: String, accentHex: String, keywords: ArrayList<String>) {
        if (session.isM3uMode()) {
            openM3u(name, keywords, false)
            return
        }
        startActivity(Intent(this, StreamingHubActivity::class.java).apply {
            putExtra(StreamingHubActivity.EXTRA_PLATFORM_NAME, name)
            putExtra(StreamingHubActivity.EXTRA_ACCENT_COLOR, accentHex)
            putStringArrayListExtra(StreamingHubActivity.EXTRA_KEYWORDS, keywords)
        })
    }

    private fun applyRemoteBranding() {
        val cfg = DnsConfig.cachedConfig
        if (cfg.logoUrl.isNotBlank()) {
            Glide.with(this)
                .load(cfg.logoUrl)
                .placeholder(R.drawable.logo_notah)
                .error(R.drawable.logo_notah)
                .into(binding.ivHomeLogo)
        }
        if (cfg.backgroundUrl.isNotBlank()) {
            Glide.with(this)
                .load(cfg.backgroundUrl)
                .centerCrop()
                .into(binding.ivHomeBackground)
        }
    }

    private fun updateHeaderInfo() {
        val listName = session.getPlaylistName()
        val mac = DeviceIdentity.getMac(this)
        val exp = session.getFormattedExpDate()
        binding.tvAccountInfo.text = "$listName  •  $exp  •  MAC: $mac"
    }

    private fun openMultiListSwitcher() {
        val mac = DeviceIdentity.getMac(this)
        Toast.makeText(this, "Buscando listas do MAC...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            val resp = PanelApi.fetchPlaylistsByMac(mac)
            val list = if (resp.ok && resp.playlists.isNotEmpty()) {
                session.savePlaylistsCache(resp.playlists)
                resp.playlists
            } else {
                session.getPlaylistsCache()
            }

            if (list.isEmpty()) {
                Toast.makeText(this@HomeActivity, "Nenhuma lista vinculada ao MAC $mac.", Toast.LENGTH_LONG).show()
                return@launch
            }

            val names = list.map { "${it.nomeLista} (${it.tipo})" }.toTypedArray()
            AlertDialog.Builder(this@HomeActivity)
                .setTitle("Multi-listas (MAC: $mac)")
                .setItems(names) { _, which -> switchToPlaylist(list[which]) }
                .show()
        }
    }

    private fun switchToPlaylist(pl: RemotePlaylist) {
        CatalogCache.clear()
        if (pl.tipo.equals("M3U", ignoreCase = true) && pl.m3uUrl.isNotBlank()) {
            val extracted = M3uParser.extractXtreamCredentials(pl.m3uUrl)
            if (extracted != null) {
                loginXtreamAndReload(extracted.username, extracted.password, extracted.dns, pl.nomeLista)
            } else {
                session.saveM3uSession(pl.m3uUrl, pl.nomeLista)
                updateHeaderInfo()
                Toast.makeText(this, "Lista ativada: ${pl.nomeLista}", Toast.LENGTH_SHORT).show()
            }
            return
        }
        loginXtreamAndReload(pl.usuario, pl.senha, pl.dns, pl.nomeLista)
    }

    private fun loginXtreamAndReload(user: String, pass: String, dns: String, name: String) {
        lifecycleScope.launch {
            val res = XtreamApi.loginWithFailover(user, pass, dns)
            if (res.success) {
                val info = res.authResponse?.userInfo
                session.saveXtreamSession(
                    dns = res.activeDns,
                    username = user,
                    password = pass,
                    expDateUnix = info?.expDate,
                    status = info?.status,
                    playlistName = name
                )
                updateHeaderInfo()
                loadRecentSlideshow()
                Toast.makeText(this@HomeActivity, "Lista ativada: $name", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@HomeActivity, res.errorMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private class RecentAdapter(
        private val onFocus: (FeaturedMedia, Int) -> Unit,
        private val onClick: (FeaturedMedia) -> Unit
    ) : RecyclerView.Adapter<RecentAdapter.VH>() {

        private var items: List<FeaturedMedia> = emptyList()

        fun submitList(list: List<FeaturedMedia>) {
            items = list
            notifyDataSetChanged()
        }

        inner class VH(val binding: ItemRecentPosterBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemRecentPosterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.binding.tvRecentTitle.text = item.title
            Glide.with(holder.itemView.context)
                .load(item.imageUrl)
                .placeholder(R.drawable.logo_notah)
                .error(R.drawable.logo_notah)
                .centerCrop()
                .into(holder.binding.ivRecentPoster)

            holder.binding.root.setOnFocusChangeListener { v, hasFocus ->
                val s = if (hasFocus) 1.07f else 1.0f
                v.animate().scaleX(s).scaleY(s).setDuration(130).start()
                if (hasFocus) onFocus(item, position)
            }
            holder.binding.root.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}
