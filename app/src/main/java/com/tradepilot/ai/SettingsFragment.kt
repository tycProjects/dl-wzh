package com.tradepilot.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var swNotif: MaterialSwitch? = null
    private val ui = { renderAccount() }

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Paper.prefs.notifications = ok
        swNotif?.isChecked = ok
    }

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        val prefs = Paper.prefs

        v.findViewById<MaterialSwitch>(R.id.sw_dark).apply {
            isChecked = prefs.darkMode
            setOnCheckedChangeListener { _, on ->
                prefs.darkMode = on
                AppCompatDelegate.setDefaultNightMode(if (on) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
            }
        }

        val tg = v.findViewById<MaterialButtonToggleGroup>(R.id.tg_lang)
        tg.check(if (prefs.language == "es") R.id.btn_es else R.id.btn_en)
        tg.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                val tag = if (id == R.id.btn_es) "es" else "en"
                if (tag != prefs.language) {
                    prefs.language = tag
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                }
            }
        }

        val sw = v.findViewById<MaterialSwitch>(R.id.sw_notif)
        swNotif = sw
        sw.isChecked = prefs.notifications
        sw.setOnCheckedChangeListener { _, on ->
            val needsPermission = on && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                prefs.notifications = on
            }
        }

        val etBal = v.findViewById<EditText>(R.id.et_balance)
        etBal.setText(prefs.startBalance.toLong().toString())
        v.findViewById<Button>(R.id.btn_reset).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reset_account)
                .setMessage(R.string.reset_msg)
                .setPositiveButton(R.string.reset) { _, _ ->
                    val b = etBal.text.toString().toDoubleOrNull()
                    if (b == null || b < 100 || b > 10_000_000) {
                        toast(getString(R.string.toast_invalid_balance))
                    } else {
                        TradingBot.stop()
                        prefs.startBalance = b
                        Paper.reset()
                        toast(getString(R.string.toast_reset))
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        val etUrl = v.findViewById<EditText>(R.id.et_url)
        etUrl.setText(prefs.backendUrl)
        v.findViewById<Button>(R.id.btn_save_url).setOnClickListener {
            val u = etUrl.text.toString().trim()
            if (u.startsWith("http://") || u.startsWith("https://")) {
                prefs.backendUrl = u
                toast(getString(R.string.toast_saved))
            } else {
                toast(getString(R.string.err_bad_url))
            }
        }
        v.findViewById<Button>(R.id.btn_test).setOnClickListener {
            val u = etUrl.text.toString().trim()
            if (u.startsWith("http://") || u.startsWith("https://")) prefs.backendUrl = u
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val configured = AiClient.health()
                    toast(getString(if (configured) R.string.test_ok else R.string.test_no_key))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast(e.message ?: getString(R.string.err_bad_url))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Bus.add(ui)
        renderAccount()
    }

    override fun onStop() {
        Bus.remove(ui)
        super.onStop()
    }

    private fun renderAccount() {
        val v = view ?: return
        v.findViewById<TextView>(R.id.tv_account).text =
            getString(R.string.account_info, Paper.equity().usd(), Paper.prefs.cash.usd())
    }
}
