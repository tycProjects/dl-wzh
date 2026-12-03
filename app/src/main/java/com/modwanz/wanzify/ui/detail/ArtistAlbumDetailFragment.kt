package com.modwanz.wanzify.ui.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.modwanz.wanzify.databinding.FragmentDetailBinding
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.launch

class ArtistAlbumDetailFragment : Fragment() {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        val adapter = TrackAdapter(
            onTrackClick = { _, index ->
                (activity as? MainActivity)?.handleTrackSelection(viewModel.detailTracks.value, index)
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        binding.rvDetailTracks.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDetailTracks.adapter = adapter

        binding.btnPlayAll.setOnClickListener {
            val list = viewModel.detailTracks.value
            if (list.isNotEmpty()) {
                (activity as? MainActivity)?.handleTrackSelection(list, 0)
            }
        }

        binding.btnShuffleAll.setOnClickListener {
            val list = viewModel.detailTracks.value.shuffled()
            if (list.isNotEmpty()) {
                (activity as? MainActivity)?.handleTrackSelection(list, 0)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.detailTitle.collect { binding.tvDetailTitle.text = it } }
                launch { viewModel.detailSubtitle.collect { binding.tvDetailSubtitle.text = it } }
                launch { viewModel.detailTracks.collect { adapter.submitList(it) } }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
