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
import com.google.android.material.tabs.TabLayout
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
    private var selectedFilterTab = 0 // 0=All, 1=Audio, 2=Video
    private var fullList: List<DownloadEntity> = emptyList()
    private lateinit var adapter: DownloadAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDownloadManagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvStoragePath.text = "Saved to: Music/WANZIFY & Movies/WANZIFY (Scoped Storage)"

        adapter = DownloadAdapter(
            onPlayCompleted = { item ->
                if (item.mediaType == DownloadEntity.TYPE_VIDEO) {
                    val videos = fullList.filter {
                        it.status == DownloadEntity.STATUS_COMPLETED && it.mediaType == DownloadEntity.TYPE_VIDEO
                    }
                    val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                    LocalVideoPlayerDialog.show(requireContext(), videos, idx)
                } else {
                    val audios = fullList.filter {
                        it.status == DownloadEntity.STATUS_COMPLETED && it.mediaType != DownloadEntity.TYPE_VIDEO
                    }
                    val tracks = audios.map { it.toTrack() }
                    val idx = audios.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                    (activity as? MainActivity)?.handleTrackSelection(tracks, idx)
                }
            },
            onPauseResume = { item -> viewModel.togglePauseResumeDownload(item) },
            onDelete = { item -> viewModel.deleteDownload(item) }
        )

        binding.rvDownloads.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDownloads.adapter = adapter

        binding.tabLayoutDownloads.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedFilterTab = tab?.position ?: 0
                applyFilter()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        binding.fabAddDownload.setOnClickListener { showAddUrlDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.downloads.collect { list ->
                    fullList = list
                    applyFilter()
                }
            }
        }
    }

    private fun applyFilter() {
        val filtered = when (selectedFilterTab) {
            1 -> fullList.filter { it.mediaType != DownloadEntity.TYPE_VIDEO }
            2 -> fullList.filter { it.mediaType == DownloadEntity.TYPE_VIDEO }
            else -> fullList
        }
        adapter.submit(filtered)
        binding.tvEmptyDownloads.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showAddUrlDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 16)
        }
        val etTitle = EditText(requireContext()).apply { hint = "Title" }
        val etArtist = EditText(requireContext()).apply { hint = "Artist / Creator" }
        val etUrl = EditText(requireContext()).apply { hint = "Direct permitted URL (.mp3/.m4a/.mp4)" }
        layout.addView(etTitle)
        layout.addView(etArtist)
        layout.addView(etUrl)

        AlertDialog.Builder(requireContext())
            .setTitle("Download Permitted Audio / Video")
            .setView(layout)
            .setPositiveButton("Download") { _, _ ->
                val url = etUrl.text.toString().trim()
                if (!url.startsWith("http")) {
                    Toast.makeText(requireContext(), "Enter a valid HTTPS URL", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.startDirectUrlDownload(
                        title = etTitle.text.toString(),
                        artist = etArtist.text.toString(),
                        url = url
                    ) { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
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
            val typeBadge = "${item.formatLabel} • ${item.qualityLabel}"
            holder.b.tvDownloadMeta.text = "$typeBadge • ${item.status} (${item.progress}%) • $sizeInfo"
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
