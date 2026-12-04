package com.modwanz.wanzify.ui.downloads

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.tabs.TabLayout
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.databinding.FragmentDownloadManagerBinding
import com.modwanz.wanzify.databinding.ItemDownloadBinding
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.launch
import java.io.File

class DownloadManagerFragment : Fragment() {

    private var _binding: FragmentDownloadManagerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private var selectedFilterTab = 0 // 0=All, 1=Audio, 2=Video
    private var searchQuery: String = ""
    private var completedList: List<DownloadEntity> = emptyList()
    private var activeDownloadItem: DownloadEntity? = null
    private lateinit var adapter: CompletedDownloadAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDownloadManagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = CompletedDownloadAdapter(
            onPlay = { item ->
                if (item.mediaType == DownloadEntity.TYPE_VIDEO) {
                    val videos = completedList.filter { it.mediaType == DownloadEntity.TYPE_VIDEO }
                    val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                    LocalVideoPlayerDialog.show(requireContext(), videos, idx) { toDelete ->
                        viewModel.deleteDownload(toDelete)
                        Toast.makeText(requireContext(), "Deleted ${toDelete.title}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val audios = completedList.filter { it.mediaType != DownloadEntity.TYPE_VIDEO }
                    val tracks = audios.map { it.toTrack() }
                    val idx = audios.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                    (activity as? MainActivity)?.handleTrackSelection(tracks, idx)
                }
            },
            onShareOrOpenWith = { item, anchor -> showExternalActionsMenu(item, anchor) },
            onDelete = { item ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Delete Downloaded File")
                    .setMessage("Delete \"${item.title}\" permanently from your device?")
                    .setPositiveButton("Delete") { _, _ ->
                        viewModel.deleteDownload(item)
                        Toast.makeText(requireContext(), "Deleted ${item.title}", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        )

        binding.rvDownloads.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDownloads.adapter = adapter

        binding.etDownloadSearch.doAfterTextChanged { editable ->
            searchQuery = editable?.toString().orEmpty().trim()
            binding.btnClearDlSearch.visibility = if (searchQuery.isEmpty()) View.GONE else View.VISIBLE
            applyFilter()
        }

        binding.btnClearDlSearch.setOnClickListener {
            binding.etDownloadSearch.text.clear()
        }

        binding.tabLayoutDownloads.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedFilterTab = tab?.position ?: 0
                applyFilter()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        binding.btnActiveDlPauseResume.setOnClickListener {
            activeDownloadItem?.let { viewModel.togglePauseResumeDownload(it) }
        }

        binding.btnActiveDlCancel.setOnClickListener {
            activeDownloadItem?.let { viewModel.deleteDownload(it) }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.downloads.collect { allDownloads ->
                    // Strictly separate completed offline files from active/in-progress downloads
                    completedList = allDownloads.filter { item ->
                        item.status == DownloadEntity.STATUS_COMPLETED &&
                            (File(item.localFilePath).exists() || item.mediaStoreUri.isNotBlank())
                    }

                    val active = allDownloads.firstOrNull {
                        it.status == DownloadEntity.STATUS_DOWNLOADING ||
                            it.status == DownloadEntity.STATUS_QUEUED ||
                            it.status == DownloadEntity.STATUS_PAUSED ||
                            it.status == DownloadEntity.STATUS_FAILED
                    }
                    activeDownloadItem = active
                    renderActiveBanner(active)
                    applyFilter()
                }
            }
        }
    }

    private fun renderActiveBanner(item: DownloadEntity?) {
        if (item == null) {
            binding.layoutActiveDownloadBanner.visibility = View.GONE
            return
        }
        binding.layoutActiveDownloadBanner.visibility = View.VISIBLE
        binding.tvActiveDlTitle.text = item.title
        val sizeStr = if (item.totalBytes > 0L) {
            "${FormatUtils.formatFileSize(item.downloadedBytes)} / ${FormatUtils.formatFileSize(item.totalBytes)}"
        } else {
            FormatUtils.formatFileSize(item.downloadedBytes)
        }
        if (item.status == DownloadEntity.STATUS_FAILED) {
            binding.tvActiveDlStatus.text = item.errorMessage.ifBlank { "Unduhan gagal. Tekan tombol ulang atau hapus." }
            binding.progressActiveDl.progress = 0
            binding.btnActiveDlPauseResume.setImageResource(R.drawable.ic_refresh)
        } else {
            binding.tvActiveDlStatus.text = "${item.formatLabel} • ${item.status} (${item.progress}%) • $sizeStr"
            binding.progressActiveDl.progress = item.progress
            binding.btnActiveDlPauseResume.setImageResource(
                if (item.status == DownloadEntity.STATUS_PAUSED) R.drawable.ic_download else R.drawable.ic_pause
            )
        }
    }

    private fun applyFilter() {
        var filtered = when (selectedFilterTab) {
            1 -> completedList.filter { it.mediaType != DownloadEntity.TYPE_VIDEO }
            2 -> completedList.filter { it.mediaType == DownloadEntity.TYPE_VIDEO }
            else -> completedList
        }
        if (searchQuery.isNotEmpty()) {
            val q = searchQuery.lowercase()
            filtered = filtered.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.formatLabel.lowercase().contains(q)
            }
        }
        adapter.submit(filtered)
        binding.tvEmptyDownloads.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun resolveShareableUri(item: DownloadEntity): Pair<Uri?, String> {
        val mime = if (item.mediaType == DownloadEntity.TYPE_VIDEO) "video/*" else "audio/*"
        val localFile = File(item.localFilePath)
        val uri = when {
            localFile.exists() -> runCatching {
                FileProvider.getUriForFile(
                    requireContext(),
                    "${requireContext().packageName}.fileprovider",
                    localFile
                )
            }.getOrNull()
            item.mediaStoreUri.isNotBlank() -> Uri.parse(item.mediaStoreUri)
            else -> null
        }
        return uri to mime
    }

    private fun showExternalActionsMenu(item: DownloadEntity, anchor: View) {
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(0, 1, 0, "Open With External App")
        popup.menu.add(0, 2, 1, "Share File")
        popup.setOnMenuItemClickListener { menuItem ->
            val (uri, mime) = resolveShareableUri(item)
            if (uri == null) {
                Toast.makeText(requireContext(), "Local file not found on device", Toast.LENGTH_SHORT).show()
                return@setOnMenuItemClickListener true
            }
            when (menuItem.itemId) {
                1 -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        startActivity(Intent.createChooser(intent, "Open with"))
                    }.onFailure {
                        Toast.makeText(requireContext(), "No compatible external player found", Toast.LENGTH_SHORT).show()
                    }
                }
                2 -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, item.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        startActivity(Intent.createChooser(intent, "Share ${item.title}"))
                    }
                }
            }
            true
        }
        popup.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class CompletedDownloadAdapter(
        private val onPlay: (DownloadEntity) -> Unit,
        private val onShareOrOpenWith: (DownloadEntity, View) -> Unit,
        private val onDelete: (DownloadEntity) -> Unit
    ) : RecyclerView.Adapter<CompletedDownloadAdapter.VH>() {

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
            holder.b.tvDownloadArtist.text = item.artist
            val bytes = if (item.totalBytes > 0L) item.totalBytes else File(item.localFilePath).length()
            val sizeInfo = if (bytes > 0L) FormatUtils.formatFileSize(bytes) else "Offline"
            holder.b.tvDownloadMeta.text = "${item.formatLabel} • ${item.qualityLabel} • $sizeInfo"

            if (item.artworkUrl.isNotBlank()) {
                Glide.with(holder.b.ivDownloadThumb)
                    .load(item.artworkUrl)
                    .placeholder(R.drawable.ic_music_note)
                    .centerCrop()
                    .into(holder.b.ivDownloadThumb)
            } else {
                holder.b.ivDownloadThumb.setImageResource(R.drawable.ic_music_note)
            }

            holder.b.btnDownloadAction.setOnClickListener { onPlay(item) }
            holder.b.root.setOnClickListener { onPlay(item) }
            holder.b.btnDownloadShare.setOnClickListener { onShareOrOpenWith(item, it) }
            holder.b.btnDownloadDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = items.size
    }
}
