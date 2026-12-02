package com.modwanz.wanzify.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.modwanz.wanzify.R
import com.modwanz.wanzify.databinding.FragmentSearchBinding
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.launch

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var adapter: TrackAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = TrackAdapter(
            onTrackClick = { _, index ->
                (activity as? MainActivity)?.handleTrackSelection(viewModel.searchResults.value, index)
            },
            onDownloadClick = { track ->
                viewModel.startPermittedDownload(track)
                Toast.makeText(requireContext(), "Downloading ${track.title}", Toast.LENGTH_SHORT).show()
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        binding.rvSearchResults.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchResults.adapter = adapter

        binding.etSearch.doAfterTextChanged {
            binding.btnClearSearch.visibility = if (it.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.text.clear()
        }

        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch()
                true
            } else false
        }

        binding.chipGroupSource.setOnCheckedStateChangeListener { _, _ ->
            triggerSearch()
        }

        // Check if navigated from Categories with a preset query
        arguments?.getString("preset_query")?.takeIf { it.isNotBlank() }?.let { preset ->
            binding.etSearch.setText(preset)
            triggerSearch()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.searchLoading.collect { loading ->
                        binding.shimmerSearch.visibility = if (loading) View.VISIBLE else View.GONE
                        if (loading) binding.shimmerSearch.startShimmer() else binding.shimmerSearch.stopShimmer()
                    }
                }
                launch {
                    viewModel.searchResults.collect { list ->
                        adapter.submitList(list)
                        binding.tvSearchState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.searchMessage.collect { msg ->
                        if (msg != null) binding.tvSearchState.text = msg
                    }
                }
            }
        }
    }

    private fun triggerSearch() {
        val query = binding.etSearch.text?.toString().orEmpty()
        val mode = when (binding.chipGroupSource.checkedChipId) {
            R.id.chipFreeCatalog -> MainViewModel.SearchMode.FREE_CATALOG
            R.id.chipLocal -> MainViewModel.SearchMode.LOCAL
            else -> MainViewModel.SearchMode.YOUTUBE
        }
        viewModel.search(query, mode)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
