package com.modwanz.wanzify.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.modwanz.wanzify.WanzifyApp
import com.modwanz.wanzify.R
import com.modwanz.wanzify.databinding.ActivityOnboardingBinding
import com.modwanz.wanzify.databinding.ItemOnboardingBinding
import com.modwanz.wanzify.ui.main.MainActivity

class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    private data class Slide(val icon: Int, val title: String, val desc: String)

    private val slides = listOf(
        Slide(
            R.drawable.ic_youtube,
            "Official YouTube Discovery",
            "Search and stream music from YouTube via official APIs with rich metadata, thumbnails, and categories."
        ),
        Slide(
            R.drawable.ic_library,
            "Hi-Fi Offline Player",
            "Play MP3, M4A, AAC, WAV, and FLAC files from your device with background playback and lockscreen controls."
        ),
        Slide(
            R.drawable.ic_download,
            "Smart Download Manager",
            "Save Creative Commons and permitted audio for offline listening with pause, resume, and storage control."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.viewPager.adapter = object : RecyclerView.Adapter<SlideVH>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SlideVH {
                val itemBinding = ItemOnboardingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                return SlideVH(itemBinding)
            }

            override fun onBindViewHolder(holder: SlideVH, position: Int) {
                val s = slides[position]
                holder.binding.ivIcon.setImageResource(s.icon)
                holder.binding.tvTitle.text = s.title
                holder.binding.tvDesc.text = s.desc
            }

            override fun getItemCount() = slides.size
        }

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.btnNext.text = if (position == slides.lastIndex) {
                    getString(R.string.btn_get_started)
                } else {
                    getString(R.string.btn_next)
                }
            }
        })

        binding.btnSkip.setOnClickListener { completeOnboarding() }
        binding.btnNext.setOnClickListener {
            val current = binding.viewPager.currentItem
            if (current < slides.lastIndex) {
                binding.viewPager.currentItem = current + 1
            } else {
                completeOnboarding()
            }
        }
    }

    private fun completeOnboarding() {
        (application as WanzifyApp).prefs.isOnboardingDone = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private class SlideVH(val binding: ItemOnboardingBinding) : RecyclerView.ViewHolder(binding.root)
}
