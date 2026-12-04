package com.modwanz.wanzify.ui.library

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.model.LibraryGroup
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.databinding.FragmentOfflineLibraryBinding
import com.modwanz.wanzify.databinding.ItemGroupBinding
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.PermissionHelper
import kotlinx.coroutines.launch

class OfflineLibraryFragment : Fragment() {

    private var _binding: FragmentOfflineLibraryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var trackAdapter: TrackAdapter
    private var selectedTab = 0

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            binding.layoutPermissionPrompt.visibility = View.GONE
            viewModel.scanLocalMusic()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOfflineLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        trackAdapter = TrackAdapter(
            onTrackClick = { _, index ->
                (activity as? MainActivity)?.handleTrackSelection(mergedOfflineTracks(), index)
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        binding.rvOfflineContent.layoutManager = LinearLayoutManager(requireContext())
        binding.btnOpenPlaylistsLib.setOnClickListener { findNavController().navigate(R.id.playlistFragment) }
        binding.btnScanMusic.setOnClickListener { viewModel.scanLocalMusic() }
        binding.btnRequestAudioPermission.setOnClickListener {
            audioPermLauncher.launch(PermissionHelper.audioPermission())
        }

        binding.tabLayoutLibrary.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedTab = tab?.position ?: 0
                renderTab()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.localTracks.collect {
                        renderTab()
                    }
                }
                launch {
                    viewModel.downloads.collect {
                        renderTab()
                    }
                }
            }
        }
    }

    private fun mergedOfflineTracks(): List<Track> {
        val local = viewModel.localTracks.value
        val downloaded = viewModel.downloads.value
            .filter { it.status == DownloadEntity.STATUS_COMPLETED }
            .map { it.toTrack() }
        val seenUris = local.map { it.mediaUri }.toHashSet()
        return local + downloaded.filter { it.mediaUri !in seenUris }
    }

    private fun renderTab() {
        val hasPerm = PermissionHelper.hasAudioPermission(requireContext())
        val tracks = mergedOfflineTracks()

        if (tracks.isEmpty()) {
            binding.layoutPermissionPrompt.visibility = View.VISIBLE
            binding.btnRequestAudioPermission.visibility = if (hasPerm) View.GONE else View.VISIBLE
            binding.rvOfflineContent.visibility = View.GONE
            return
        }

        binding.layoutPermissionPrompt.visibility = View.GONE
        binding.rvOfflineContent.visibility = View.VISIBLE

        when (selectedTab) {
            0 -> {
                binding.rvOfflineContent.adapter = trackAdapter
                trackAdapter.submitList(tracks)
            }
            1 -> showGroups(viewModel.getArtistsGroups())
            2 -> showGroups(viewModel.getAlbumsGroups())
            3 -> showGroups(viewModel.getFolderGroups())
        }
    }

    private fun showGroups(groups: List<LibraryGroup>) {
        binding.rvOfflineContent.adapter = GroupAdapter(groups) { group ->
            viewModel.openDetailCollection(group.title, group.subtitle, group.tracks)
            findNavController().navigate(R.id.detailFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class GroupAdapter(
        private val items: List<LibraryGroup>,
        private val onClick: (LibraryGroup) -> Unit
    ) : RecyclerView.Adapter<GroupAdapter.VH>() {

        class VH(val b: ItemGroupBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val g = items[position]
            holder.b.tvGroupTitle.text = g.title
            holder.b.tvGroupSubtitle.text = g.subtitle
            holder.b.ivGroupIcon.setImageResource(
                when (g.type) {
                    "ALBUM" -> R.drawable.ic_album
                    "FOLDER" -> R.drawable.ic_folder
                    else -> R.drawable.ic_music_note
                }
            )
            holder.b.root.setOnClickListener { onClick(g) }
        }

        override fun getItemCount() = items.size
    }
}
