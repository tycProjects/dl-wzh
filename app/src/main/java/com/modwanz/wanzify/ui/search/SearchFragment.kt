package com.modwanz.wanzify.ui.search

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.modwanz.wanzify.R
import com.modwanz.wanzify.databinding.FragmentSearchBinding
import com.modwanz.wanzify.ui.common.DownloadOptionsBottomSheet
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var adapter: TrackAdapter
    private var debounceJob: Job? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = TrackAdapter(
            onTrackClick = { track, index ->
                hideKeyboard()
                val list = viewModel.searchResults.value
                val safeIndex = list.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: index
                (activity as? MainActivity)?.handleTrackSelection(list, safeIndex)
            },
            onDownloadClick = { track ->
                hideKeyboard()
                DownloadOptionsBottomSheet.show(
                    context = requireContext(),
                    lifecycleScope = viewLifecycleOwner.lifecycleScope,
                    track = track,
                    viewModel = viewModel
                )
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(requireContext(), anchor, track, viewModel)
            }
        )

        binding.rvSearchResults.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchResults.itemAnimator = null
        binding.rvSearchResults.adapter = adapter

        // Real-time debounced autocomplete suggestions as user types (no need to press Search)
        binding.etSearch.doAfterTextChanged { editable ->
            if (_binding == null) return@doAfterTextChanged
            val text = editable?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE

            debounceJob?.cancel()
            debounceJob = viewLifecycleOwner.lifecycleScope.launch {
                delay(320L)
                if (_binding != null) {
                    triggerSearch()
                }
            }
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.text.clear()
        }

        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                debounceJob?.cancel()
                hideKeyboard()
                triggerSearch()
                true
            } else false
        }

        binding.chipGroupSource.setOnCheckedStateChangeListener { _, _ ->
            if (_binding != null) {
                debounceJob?.cancel()
                triggerSearch()
            }
        }

        arguments?.getString("preset_query")?.takeIf { it.isNotBlank() }?.let { preset ->
            binding.etSearch.setText(preset)
        } ?: run {
            // Load initial trending downloadable recommendations right away
            if (viewModel.searchResults.value.isEmpty()) {
                triggerSearch()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.searchLoading.collect { loading ->
                        binding.shimmerSearch.visibility = if (loading) View.VISIBLE else View.GONE
                        runCatching {
                            if (loading) binding.shimmerSearch.startShimmer()
                            else binding.shimmerSearch.stopShimmer()
                        }
                    }
                }
                launch {
                    viewModel.searchResults.collect { list ->
                        adapter.submitList(list.toList())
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

    private fun hideKeyboard() {
        runCatching {
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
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
        debounceJob?.cancel()
        runCatching { binding.shimmerSearch.stopShimmer() }
        super.onDestroyView()
        _binding = null
    }
}
