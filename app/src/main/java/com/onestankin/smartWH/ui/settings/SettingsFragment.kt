package com.onestankin.smartWH.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.onestankin.smartWH.BuildConfig
import com.onestankin.smartWH.MainActivity
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.remote.ServerConfig
import com.onestankin.smartWH.databinding.FragmentSettingsBinding
import com.onestankin.smartWH.ui.common.SegmentSwitchAnimator

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private var themeSwitchAnimator: SegmentSwitchAnimator? = null
    private var pendingThemeApply: Runnable? = null

    private val accountLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == AccountActivity.RESULT_CONFIGURE_SERVER) {
            _binding?.serverUrlInput?.let { input ->
                input.requestFocus()
                input.selectAll()
            }
        }
    }

    private val buttonModes = mapOf(
        R.id.themeLight to ThemeSettings.MODE_LIGHT,
        R.id.themeDark to ThemeSettings.MODE_DARK,
        R.id.themeSystem to ThemeSettings.MODE_SYSTEM,
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        binding.versionValue.text = getString(R.string.settings_version_format, BuildConfig.VERSION_NAME)

        binding.openAccount.setOnClickListener {
            accountLauncher.launch(Intent(requireContext(), AccountActivity::class.java))
        }

        val firstConnection = ServerConfig.needsSetup
        binding.serverUrlInput.setText(ServerConfig.baseUrl.takeUnless { ServerConfig.isDemo })
        binding.demoButton.setOnClickListener {
            ServerConfig.baseUrl = ServerConfig.DEMO_URL
            (requireActivity() as MainActivity).openConfiguredWarehouse()
        }

        binding.saveServerButton.setOnClickListener {
            val raw = binding.serverUrlInput.text?.toString().orEmpty().trim()

            if (!ServerConfig.isValid(raw)) {
                binding.serverUrlLayout.error = getString(R.string.settings_server_invalid)
                return@setOnClickListener
            }

            binding.serverUrlLayout.error = null
            ServerConfig.baseUrl = raw
            binding.serverUrlInput.setText(ServerConfig.baseUrl)

            Toast.makeText(
                requireContext(),
                R.string.settings_server_saved,
                Toast.LENGTH_SHORT
            ).show()
            if (firstConnection) (requireActivity() as MainActivity).openConfiguredWarehouse()
        }

        themeSwitchAnimator = SegmentSwitchAnimator(
            binding.themeIndicator,
            binding.themeGroup
        )

        binding.themeGroup.check(
            buttonForMode(ThemeSettings.currentMode(requireContext()))
        )

        binding.themeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener

            val mode = buttonModes[checkedId] ?: return@addOnButtonCheckedListener
            val context = context ?: return@addOnButtonCheckedListener

            if (mode == ThemeSettings.currentMode(context)) {
                return@addOnButtonCheckedListener
            }

            ThemeSettings.save(context, mode)
            scheduleThemeApply(mode)
        }
    }

    /**
     * Ждёт завершения анимации сегмента, снимает текущий экран
     * и только затем переключает тему — с кроссфейдом.
     */
    private fun scheduleThemeApply(mode: String) {
        val host = activity as? MainActivity

        if (host == null) {
            ThemeSettings.apply(mode)
            return
        }

        val decorView = host.window.decorView
        pendingThemeApply?.let { decorView.removeCallbacks(it) }

        val action = Runnable {
            pendingThemeApply = null

            if (host.isFinishing || host.isDestroyed) return@Runnable

            ThemeTransition.capture(host)
            ThemeSettings.apply(mode)
        }

        pendingThemeApply = action
        decorView.postDelayed(action, THEME_APPLY_DELAY_MS)
    }

    private fun buttonForMode(mode: String): Int = when (mode) {
        ThemeSettings.MODE_DARK -> R.id.themeDark
        ThemeSettings.MODE_SYSTEM -> R.id.themeSystem
        else -> R.id.themeLight
    }

    override fun onDestroyView() {
        super.onDestroyView()
        themeSwitchAnimator = null
        _binding = null
    }

    private companion object {
        const val THEME_APPLY_DELAY_MS = 250L
    }
}
