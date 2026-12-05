package com.onestankin.smartWH.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.onestankin.smartWH.BuildConfig
import com.onestankin.smartWH.R
import com.onestankin.smartWH.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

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

        binding.versionValue.text = BuildConfig.VERSION_NAME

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
            ThemeSettings.apply(mode)
        }
    }

    private fun buttonForMode(mode: String): Int = when (mode) {
        ThemeSettings.MODE_DARK -> R.id.themeDark
        ThemeSettings.MODE_SYSTEM -> R.id.themeSystem
        else -> R.id.themeLight
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
