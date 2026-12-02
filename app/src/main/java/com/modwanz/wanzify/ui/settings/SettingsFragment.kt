package com.modwanz.wanzify.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.PrefsManager
import com.modwanz.wanzify.databinding.FragmentSettingsBinding
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateStorageText()
        updateBatteryStatus()

        if (viewModel.prefs.downloadLocationMode == PrefsManager.MODE_EXTERNAL_MUSIC) {
            binding.rbAppMusic.isChecked = true
        } else {
            binding.rbInternalFiles.isChecked = true
        }

        binding.btnBatteryOptimization.setOnClickListener {
            requestIgnoreBatteryOptimizations()
        }

        binding.rgStorageLocation.setOnCheckedChangeListener { _, checkedId ->
            viewModel.prefs.downloadLocationMode = if (checkedId == R.id.rbAppMusic) {
                PrefsManager.MODE_EXTERNAL_MUSIC
            } else {
                PrefsManager.MODE_INTERNAL_FILES
            }
            updateStorageText()
        }

        binding.btnClearCache.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    Glide.get(requireContext()).clearDiskCache()
                    requireContext().cacheDir.deleteRecursively()
                }
                Glide.get(requireContext()).clearMemory()
                Toast.makeText(requireContext(), "Cache cleared", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateBatteryStatus()
    }

    private fun updateBatteryStatus() {
        val pm = requireContext().getSystemService(Context.POWER_SERVICE) as PowerManager
        val isIgnoring = pm.isIgnoringBatteryOptimizations(requireContext().packageName)
        if (isIgnoring) {
            binding.tvBatteryStatus.text = "Status: Unrestricted. Background music playback is fully enabled."
            binding.btnBatteryOptimization.text = "Background Playback Unrestricted"
            binding.btnBatteryOptimization.isEnabled = false
        } else {
            binding.tvBatteryStatus.text = "Status: Optimized by system. Allow unrestricted battery usage so Android does not stop music in the background."
            binding.btnBatteryOptimization.text = "Allow Unrestricted Background Playback"
            binding.btnBatteryOptimization.isEnabled = true
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${requireContext().packageName}")
            }
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    private fun updateStorageText() {
        binding.tvCurrentStorage.text = "Active folder: ${viewModel.prefs.getDownloadDirectory().absolutePath}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
