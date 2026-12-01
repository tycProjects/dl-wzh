package com.modwanz.wanzify.ui.downloads

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.databinding.FragmentDownloadManagerBinding
import com.modwanz.wanzify.databinding.ItemDownloadBinding
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.launch

class DownloadManagerFragment : Fragment() {

    private var _binding: FragmentDownloadManagerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDownloadManagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvStoragePath.text = "Storage: ${viewModel.prefs.getDownloadDirectory().absolutePath}"

        val adapter = DownloadAdapter(
            onPlayCompleted = { item ->
                val completed = viewModel.downloads.value.filter { it.status == DownloadEntity.STATUS_COMPLETED }
                val tracks = completed.map { it.toTrack() }
                val idx = completed.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                (activity as? MainActivity)?.handleTrackSelection(tracks, idx)
            },
            onPauseResume = { item -> viewModel.togglePauseResumeDownload(item) },
            onDelete = { item -> viewModel.deleteDownload(item) }
        )

        binding.rvDownloads.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDownloads.adapter = adapter

        binding.fabAddDownload.setOnClickListener { showAddUrlDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.downloads.collect { list ->
                    adapter.submit(list)
                    binding.tvEmptyDownloads.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showAddUrlDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 16)
        }
        val etTitle = EditText(requireContext()).apply { hint = "Track Title" }
        val etArtist = EditText(requireContext()).apply { hint = "Artist Name" }
        val etUrl = EditText(requireContext()).apply { hint = "Direct permitted audio URL (.mp3/.m4a/.flac)" }
        layout.addView(etTitle)
        layout.addView(etArtist)
        layout.addView(etUrl)

        AlertDialog.Builder(requireContext())
            .setTitle("Download Permitted Audio")
            .setView(layout)
            .setPositiveButton("Download") { _, _ ->
                val url = etUrl.text.toString().trim()
                if (!url.startsWith("http")) {
                    Toast.makeText(requireContext(), "Enter a valid HTTPS audio URL", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.startDirectUrlDownload(
                        title = etTitle.text.toString(),
                        artist = etArtist.text.toString(),
                        url = url
                    )
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class DownloadAdapter(
        private val onPlayCompleted: (DownloadEntity) -> Unit,
        private val onPauseResume: (DownloadEntity) -> Unit,
        private val onDelete: (DownloadEntity) -> Unit
    ) : RecyclerView.Adapter<DownloadAdapter.VH>() {

        private var items: List<DownloadEntity> = emptyList()

        fun submit(list: List<DownloadEntity>) {
            items = list
            notifyDataSetChanged()
        }

        class VH(val b: ItemDownloadBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemDownloadBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.b.tvDownloadTitle.text = item.title
            val sizeInfo = if (item.totalBytes > 0) {
                "${FormatUtils.formatFileSize(item.downloadedBytes)} / ${FormatUtils.formatFileSize(item.totalBytes)}"
            } else {
                FormatUtils.formatFileSize(item.downloadedBytes)
            }
            holder.b.tvDownloadMeta.text = "${item.status} • ${item.progress}% • $sizeInfo"
            holder.b.progressDownload.progress = item.progress

            val iconRes = when (item.status) {
                DownloadEntity.STATUS_COMPLETED -> R.drawable.ic_play
                DownloadEntity.STATUS_DOWNLOADING, DownloadEntity.STATUS_QUEUED -> R.drawable.ic_pause
                else -> R.drawable.ic_download
            }
            holder.b.btnDownloadAction.setImageResource(iconRes)

            holder.b.btnDownloadAction.setOnClickListener {
                if (item.status == DownloadEntity.STATUS_COMPLETED) {
                    onPlayCompleted(item)
                } else {
                    onPauseResume(item)
                }
            }
            holder.b.root.setOnClickListener {
                if (item.status == DownloadEntity.STATUS_COMPLETED) onPlayCompleted(item)
            }
            holder.b.btnDownloadDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = items.size
    }
}
