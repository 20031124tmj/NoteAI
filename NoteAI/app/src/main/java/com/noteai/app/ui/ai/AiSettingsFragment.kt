package com.noteai.app.ui.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.noteai.app.R
import com.noteai.app.data.ai.AiService
import com.noteai.app.data.ai.OpenAiCompatibleService
import com.noteai.app.data.preferences.AiPreferences
import com.noteai.app.databinding.FragmentAiSettingsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AiSettingsFragment : Fragment() {

    private var _binding: FragmentAiSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupProviderSpinner()
        loadConfig()
        setupButtons()
    }

    private fun setupProviderSpinner() {
        val providerNames = AiPreferences.PRESETS.map { it.name }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, providerNames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerProvider.adapter = adapter

        binding.spinnerProvider.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val preset = AiPreferences.PRESETS[position]
                if (preset.name != "自定义") {
                    binding.editBaseUrl.setText(preset.baseUrl)
                    binding.editModel.setText(preset.defaultModel)
                }
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
    }

    private fun loadConfig() {
        val context = requireContext()
        binding.editApiKey.setText(AiPreferences.getApiKey(context))
        binding.editBaseUrl.setText(AiPreferences.getBaseUrl(context))
        binding.editModel.setText(AiPreferences.getModel(context))

        // 匹配当前 Base URL 到预设
        val currentUrl = AiPreferences.getBaseUrl(context)
        val presetIndex = AiPreferences.PRESETS.indexOfFirst { it.baseUrl == currentUrl }
        if (presetIndex >= 0) {
            binding.spinnerProvider.setSelection(presetIndex)
        } else {
            binding.spinnerProvider.setSelection(AiPreferences.PRESETS.size - 1) // 自定义
        }
    }

    private fun setupButtons() {
        binding.btnSaveAiConfig.setOnClickListener {
            saveConfig()
        }

        binding.btnTestConnection.setOnClickListener {
            testConnection()
        }
    }

    private fun saveConfig() {
        val context = requireContext()
        AiPreferences.setApiKey(context, binding.editApiKey.text.toString().trim())
        AiPreferences.setBaseUrl(context, binding.editBaseUrl.text.toString().trim())
        AiPreferences.setModel(context, binding.editModel.text.toString().trim())

        binding.textTestResult.text = getString(R.string.ai_config_saved)
        binding.textTestResult.setTextColor(getColorAttr(android.R.attr.textColorPrimary))
        binding.textTestResult.visibility = View.VISIBLE
    }

    private fun testConnection() {
        val apiKey = binding.editApiKey.text.toString().trim()
        val baseUrl = binding.editBaseUrl.text.toString().trim()
        val model = binding.editModel.text.toString().trim()

        if (apiKey.isBlank() || baseUrl.isBlank() || model.isBlank()) {
            showTestResult(false, getString(R.string.ai_config_incomplete))
            return
        }

        binding.btnTestConnection.isEnabled = false
        binding.textTestResult.text = getString(R.string.ai_testing)
        binding.textTestResult.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            val service = OpenAiCompatibleService(apiKey, baseUrl, model)
            val result = service.execute(AiService.ActionType.SUMMARIZE, "测试连接")

            withContext(Dispatchers.Main) {
                binding.btnTestConnection.isEnabled = true
                result.fold(
                    onSuccess = {
                        showTestResult(true, getString(R.string.ai_test_success))
                    },
                    onFailure = { e ->
                        showTestResult(false, "${getString(R.string.ai_test_failed)}: ${e.message}")
                    }
                )
            }
        }
    }

    private fun showTestResult(success: Boolean, message: String) {
        binding.textTestResult.text = message
        binding.textTestResult.setTextColor(
            if (success) getColorAttr(com.google.android.material.R.attr.colorPrimary)
            else getColorAttr(android.R.attr.colorError)
        )
        binding.textTestResult.visibility = View.VISIBLE
    }

    private fun getColorAttr(attr: Int): Int {
        val typedValue = android.util.TypedValue()
        requireContext().theme.resolveAttribute(attr, typedValue, true)
        return typedValue.data
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
