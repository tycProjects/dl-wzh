package com.modwanz.wanzify.ui.onlineplayer

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.modwanz.wanzify.R
import com.modwanz.wanzify.databinding.FragmentOnlinePlayerBinding
import com.modwanz.wanzify.player.OnlineBackgroundService
import com.modwanz.wanzify.ui.common.LyricsBottomSheetHelper
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.launch

class OnlinePlayerFragment : Fragment() {

    private var _binding: FragmentOnlinePlayerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOnlinePlayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        val track = viewModel.activeYoutubeTrack.value
        if (track == null || track.youtubeVideoId.isNullOrBlank()) {
            Toast.makeText(requireContext(), "No YouTube track selected", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
            return
        }

        binding.tvOnlineTitle.text = track.title
        binding.tvOnlineArtist.text = track.artist

        // Start foreground service so YouTube audio stays alive in background & PiP
        OnlineBackgroundService.start(requireContext(), track.title, track.artist)

        viewLifecycleOwner.lifecycleScope.launch {
            val fav = viewModel.repository.isFavorite(track.id)
            binding.btnFavoriteOnline.setImageResource(
                if (fav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
            )
        }

        binding.btnFavoriteOnline.setOnClickListener {
            viewModel.toggleFavorite(track) { isFav ->
                binding.btnFavoriteOnline.setImageResource(
                    if (isFav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
                )
            }
        }

        // Spotify-style Lyrics button
        binding.btnLyricsOnline.setOnClickListener {
            LyricsBottomSheetHelper.show(requireContext(), viewLifecycleOwner.lifecycleScope, track)
        }

        // Picture-in-Picture (Mini Popup) triggers
        val openPip = { (activity as? MainActivity)?.enterYoutubePipMode() }
        binding.btnPipPopup.setOnClickListener { openPip() }
        binding.btnOpenPipAction.setOnClickListener { openPip() }

        // Observe PiP mode to adapt layout cleanly into a crisp 16:9 mini popup
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.isInPipMode.collect { inPip ->
                    applyPipLayout(inPip)
                }
            }
        }

        val appOrigin = "https://com.modwanz.wanzify"

        binding.webViewYoutube.apply {
            keepPlayingInBackground = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    if (url.startsWith("https://www.youtube.com/watch") || url.startsWith("https://youtu.be/")) {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                        return true
                    }
                    return false
                }
            }

            val html = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <style>
                        body, html { margin: 0; padding: 0; background: #000; height: 100%; width: 100%; overflow: hidden; }
                        iframe { width: 100%; height: 100%; border: 0; display: block; }
                    </style>
                </head>
                <body>
                    <iframe
                        src="https://www.youtube.com/embed/${track.youtubeVideoId}?autoplay=1&playsinline=1&rel=0&enablejsapi=1&origin=$appOrigin"
                        referrerpolicy="strict-origin-when-cross-origin"
                        allow="autoplay; encrypted-media; picture-in-picture"
                        allowfullscreen>
                    </iframe>
                </body>
                </html>
            """.trimIndent()
            loadDataWithBaseURL(appOrigin, html, "text/html", "utf-8", null)
        }
    }

    private fun applyPipLayout(inPip: Boolean) {
        binding.layoutOnlineHeader.visibility = if (inPip) View.GONE else View.VISIBLE
        binding.layoutOnlineDetails.visibility = if (inPip) View.GONE else View.VISIBLE

        val pad = if (inPip) 0 else (16 * resources.displayMetrics.density).toInt()
        binding.rootOnlinePlayer.setPadding(pad, pad, pad, pad)

        val lp = binding.webViewYoutube.layoutParams as LinearLayout.LayoutParams
        if (inPip) {
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            lp.topMargin = 0
        } else {
            lp.height = (230 * resources.displayMetrics.density).toInt()
            lp.topMargin = (14 * resources.displayMetrics.density).toInt()
        }
        binding.webViewYoutube.layoutParams = lp
    }

    override fun onDestroyView() {
        OnlineBackgroundService.stop(requireContext())
        binding.webViewYoutube.keepPlayingInBackground = false
        binding.webViewYoutube.destroy()
        super.onDestroyView()
        _binding = null
    }
}
