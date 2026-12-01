package com.modwanz.wanzify.ui.categories

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.MusicCategory
import com.modwanz.wanzify.data.remote.PermittedAudioCatalog
import com.modwanz.wanzify.databinding.FragmentCategoriesBinding
import com.modwanz.wanzify.databinding.ItemCategoryBinding

class CategoriesFragment : Fragment() {

    private var _binding: FragmentCategoriesBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCategoriesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.rvCategories.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvCategories.adapter = CategoryAdapter(PermittedAudioCatalog.categories) { cat ->
            findNavController().navigate(
                R.id.searchFragment,
                bundleOf("preset_query" to cat.query)
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class CategoryAdapter(
        private val items: List<MusicCategory>,
        private val onClick: (MusicCategory) -> Unit
    ) : RecyclerView.Adapter<CategoryAdapter.VH>() {

        class VH(val b: ItemCategoryBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.b.tvCategoryName.text = item.name
            holder.b.tvCategorySub.text = item.subtitle
            val grad = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(item.colorStart), Color.parseColor(item.colorEnd))
            )
            holder.b.llCategoryBg.background = grad
            holder.b.root.setOnClickListener { onClick(item) }
        }

        override fun getItemCount() = items.size
    }
}
