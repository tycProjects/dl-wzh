package com.modwanz.wanzify.ui.playlist

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.PlaylistEntity
import com.modwanz.wanzify.databinding.FragmentPlaylistBinding
import com.modwanz.wanzify.databinding.ItemPlaylistBinding
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.launch

class PlaylistFragment : Fragment() {

    private var _binding: FragmentPlaylistBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaylistBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        val adapter = PlaylistAdapter(
            onClick = { playlist ->
                viewModel.openPlaylistDetail(playlist) {
                    findNavController().navigate(R.id.detailFragment)
                }
            },
            onDelete = { playlist ->
                viewModel.deletePlaylist(playlist)
            }
        )

        binding.rvPlaylists.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlaylists.adapter = adapter

        binding.fabCreatePlaylist.setOnClickListener { showCreateDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.playlists.collect { list ->
                    adapter.submit(list)
                    binding.tvEmptyPlaylists.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showCreateDialog() {
        val input = EditText(requireContext()).apply {
            hint = "Playlist name"
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Create New Playlist")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                viewModel.createPlaylist(input.text.toString())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class PlaylistAdapter(
        private val onClick: (PlaylistEntity) -> Unit,
        private val onDelete: (PlaylistEntity) -> Unit
    ) : RecyclerView.Adapter<PlaylistAdapter.VH>() {

        private var items: List<PlaylistEntity> = emptyList()

        fun submit(list: List<PlaylistEntity>) {
            items = list
            notifyDataSetChanged()
        }

        class VH(val b: ItemPlaylistBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemPlaylistBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.b.tvPlaylistName.text = item.name
            holder.b.tvPlaylistCount.text = "Tap to open playlist"
            holder.b.root.setOnClickListener { onClick(item) }
            holder.b.btnDeletePlaylist.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = items.size
    }
}
