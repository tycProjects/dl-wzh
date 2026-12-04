package com.modwanz.wanzify.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.modwanz.wanzify.R
import com.modwanz.wanzify.databinding.FragmentHomeBinding
import com.modwanz.wanzify.ui.common.DownloadOptionsBottomSheet
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var featuredAdapter: TrackAdapter
    private lateinit var youtubeAdapter: TrackAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        featuredAdapter = TrackAdapter(
            onTrackClick = { _, index ->
                (activity as? MainActivity)?.handleTrackSelection(viewModel.featuredTracks.value, index)
            },
            onDownloadClick = { track ->
                DownloadOptionsBottomSheet.show(
                    context = requireContext(),
                    lifecycleScope = viewLifecycleOwner.lifecycleScope,
                    track = track,
                    viewModel = viewModel,
                    onOpenDownloadManager = { findNavController().navigate(R.id.downloadManagerFragment) }
                )
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        youtubeAdapter = TrackAdapter(
            onTrackClick = { _, index ->
                (activity as? MainActivity)?.handleTrackSelection(viewModel.trendingYoutube.value, index)
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        binding.rvFeatured.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFeatured.setHasFixedSize(true)
        binding.rvFeatured.adapter = featuredAdapter

        binding.rvTrendingYoutube.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTrendingYoutube.setHasFixedSize(true)
        binding.rvTrendingYoutube.adapter = youtubeAdapter

        binding.btnOpenFavorites.setOnClickListener { findNavController().navigate(R.id.favoritesFragment) }
        binding.btnOpenPlaylists.setOnClickListener { findNavController().navigate(R.id.playlistFragment) }
        binding.btnOpenSettings.setOnClickListener { findNavController().navigate(R.id.settingsFragment) }
        binding.btnQuickCategories.setOnClickListener { findNavController().navigate(R.id.categoriesFragment) }
        binding.btnQuickSearch.setOnClickListener { findNavController().navigate(R.id.searchFragment) }

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadHomeData()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.homeLoading.collect { loading ->
                        binding.swipeRefresh.isRefreshing = false
                        binding.shimmerLayout.visibility = if (loading) View.VISIBLE else View.GONE
                        if (loading) binding.shimmerLayout.startShimmer() else binding.shimmerLayout.stopShimmer()
                    }
                }
                launch {
                    viewModel.featuredTracks.collect { featuredAdapter.submitList(it) }
                }
                launch {
                    viewModel.trendingYoutube.collect { youtubeAdapter.submitList(it) }
                }
                launch {
                    viewModel.youtubeError.collect { err ->
                        binding.tvYoutubeNotice.visibility = if (err != null) View.VISIBLE else View.GONE
                        if (err != null) binding.tvYoutubeNotice.text = err
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
