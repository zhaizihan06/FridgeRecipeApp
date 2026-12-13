package com.example.fridgerecipeapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.DialogUsageRecordBinding
import com.example.fridgerecipeapp.databinding.FragmentSettingsBinding
import com.example.fridgerecipeapp.databinding.ItemUsageRecordBinding
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.Prefs
import com.example.fridgerecipeapp.util.UrgentDays
import com.example.fridgerecipeapp.util.usageStats
import com.example.fridgerecipeapp.viewmodel.AppViewModelFactory
import com.example.fridgerecipeapp.viewmodel.FridgeViewModel
import com.example.module_reminder.ReminderScheduler
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val fridgeViewModel: FridgeViewModel by viewModels {
        AppViewModelFactory(requireActivity().application)
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                runTestReminder()
            } else {
                toast("没有通知权限，请到系统设置里为「冰箱小管家」开启通知")
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val currentKey = Prefs.apiKey(requireContext())
        binding.etApiKey.setText(currentKey)
        updateKeyState(currentKey)

        binding.btnSaveKey.setOnClickListener {
            val key = binding.etApiKey.text?.toString()?.trim().orEmpty()
            Prefs.saveApiKey(requireContext(), key)
            updateKeyState(key)
            toast(if (key.isBlank()) "已清空 API Key，将只使用本地推荐" else "API Key 已保存")
        }

        binding.switchReminder.isChecked = Prefs.reminderEnabled(requireContext())
        binding.switchReminder.setOnCheckedChangeListener { _, checked ->
            Prefs.setReminderEnabled(requireContext(), checked)
            if (checked) {
                ReminderScheduler.scheduleDaily(requireContext(), Prefs.reminderHour(requireContext()))
                toast("已开启：每天 ${Prefs.reminderHour(requireContext())}:00 巡检一次")
            } else {
                ReminderScheduler.cancel(requireContext())
                toast("已关闭每日提醒")
            }
        }

        binding.btnTestNotify.setOnClickListener { requestNotificationAndTest() }

        updateUrgentDaysLabel(Prefs.urgentDays(requireContext()))
        binding.btnUrgentDays.setOnClickListener { showUrgentDaysPicker() }

        binding.btnUsageRecord.setOnClickListener { showUsageRecords() }

        binding.btnClearExpired.setOnClickListener {
            val expired = fridgeViewModel.summary.value.expired
            if (expired <= 0) {
                toast("当前没有过期食材，冰箱很干净")
                return@setOnClickListener
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("清理过期食材")
                .setMessage("将删除 $expired 项已过期食材（菜谱、收藏和使用记录不受影响），确定吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清理") { _, _ -> fridgeViewModel.clearExpired() }
                .show()
        }

        binding.btnClearData.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("清空冰箱数据")
                .setMessage("将删除所有食材记录（菜谱和收藏不受影响），确定吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空") { _, _ -> fridgeViewModel.clearAll() }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    fridgeViewModel.summary.collect { summary ->
                        binding.tvDataInfo.text =
                            "当前在库 ${summary.total} 项食材（临期 ${summary.urgent}，过期 ${summary.expired}）"
                        binding.btnClearExpired.isEnabled = summary.expired > 0
                        binding.btnClearExpired.alpha = if (summary.expired > 0) 1f else 0.4f
                        binding.btnClearExpired.text = if (summary.expired > 0) {
                            "清理过期食材（${summary.expired} 项）"
                        } else {
                            "清理过期食材（暂无过期）"
                        }
                    }
                }
                launch {
                    fridgeViewModel.message.collect { message ->
                        if (message != null) {
                            toast(message)
                            fridgeViewModel.consumeMessage()
                        }
                    }
                }
            }
        }
    }

    private fun updateUrgentDaysLabel(days: Int) {
        binding.btnUrgentDays.text = "临期判定：$days 天内（点这里修改）"
    }

    /** 选择「还剩几天算临期」，冰箱页统计/筛选/通知会一起跟着变 */
    private fun showUrgentDaysPicker() {
        val options = URGENT_DAY_OPTIONS.map { "$it 天内算临期" }.toTypedArray()
        val current = Prefs.urgentDays(requireContext())
        val checked = URGENT_DAY_OPTIONS.indexOf(current).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("临期判定天数")
            .setSingleChoiceItems(options, checked) { dialog, which ->
                val days = URGENT_DAY_OPTIONS[which]
                UrgentDays.set(requireContext(), days)
                updateUrgentDaysLabel(days)
                if (Prefs.reminderEnabled(requireContext())) {
                    ReminderScheduler.scheduleDaily(requireContext(), Prefs.reminderHour(requireContext()))
                }
                toast("已改为：$days 天内算临期")
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showUsageRecords() {
        val dialogBinding = DialogUsageRecordBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("使用记录")
            .setView(dialogBinding.root)
            .setNegativeButton("关闭", null)
            .show()

        viewLifecycleOwner.lifecycleScope.launch {
            val records = fridgeViewModel.loadRecords()
            val stats = records.usageStats()

            dialogBinding.tvUsageSummary.text =
                "今天 ${stats.todayCount} 次 · 本周 ${stats.weekCount} 次"
            dialogBinding.tvUsageTop.text = stats.topFood?.let {
                "最常消耗：$it（${stats.topFoodCount} 次）"
            } ?: "最常消耗：暂无"

            dialogBinding.tvUsageEmpty.isVisible = records.isEmpty()
            dialogBinding.tvUsageCount.text =
                if (records.isEmpty()) "最近消耗" else "最近消耗（共 ${records.size} 条）"

            val context = requireContext()
            records.take(MAX_SHOW).forEach { record ->
                val item = ItemUsageRecordBinding.inflate(
                    layoutInflater, dialogBinding.llRecords, false
                )
                item.tvRecordName.text = record.foodName
                item.tvRecordTime.text = buildString {
                    append(DateUtils.format(record.useTime, "MM-dd HH:mm"))
                    if (record.remark.isNotBlank()) append(" · ").append(record.remark)
                }
                item.tvRecordAmount.text = "−${formatNumber(record.useNum)}"
                item.tvRecordAmount.setTextColor(
                    ContextCompat.getColor(context, R.color.green_700)
                )
                dialogBinding.llRecords.addView(item.root)
            }
        }
    }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

    private fun updateKeyState(key: String) {
        binding.tvKeyState.text = if (key.isBlank()) {
            "当前：未配置 Key（仅本地推荐）"
        } else {
            "当前：已配置 Key（…${key.takeLast(6)}）"
        }
    }

    private fun requestNotificationAndTest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runTestReminder()
        }
    }

    private fun runTestReminder() {
        ReminderScheduler.runOnceNow(requireContext())
        toast("已提交一次巡检，通知会在几秒内出现（模拟器同样可用）")
    }

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MAX_SHOW = 20
        val URGENT_DAY_OPTIONS = listOf(1, 3, 5, 7)
    }
}
