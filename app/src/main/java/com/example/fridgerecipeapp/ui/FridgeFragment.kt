package com.example.fridgerecipeapp.ui

import android.app.DatePickerDialog
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.DialogFoodBinding
import com.example.fridgerecipeapp.databinding.DialogShoppingListBinding
import com.example.fridgerecipeapp.databinding.FragmentFridgeBinding
import com.example.fridgerecipeapp.databinding.ItemShoppingBinding
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.ShoppingItem
import com.example.fridgerecipeapp.ui.adapter.FoodAdapter
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.ShelfLife
import com.example.fridgerecipeapp.viewmodel.AppViewModelFactory
import com.example.fridgerecipeapp.viewmodel.FoodFilter
import com.example.fridgerecipeapp.viewmodel.FridgeViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Calendar

class FridgeFragment : Fragment() {

    private var _binding: FragmentFridgeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FridgeViewModel by viewModels {
        AppViewModelFactory(requireActivity().application)
    }

    private lateinit var adapter: FoodAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFridgeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = FoodAdapter(object : FoodAdapter.Listener {
            override fun onClick(item: FridgeFood) = showFoodDialog(item)
            override fun onEdit(item: FridgeFood) = showFoodDialog(item)
            override fun onConsume(item: FridgeFood) = showConsumeDialog(item)
            override fun onDelete(item: FridgeFood) = confirmDelete(item)
        })

        binding.recyclerFoods.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerFoods.adapter = adapter

        binding.etSearch.doOnTextChanged { text, _, _, _ ->
            viewModel.setQuery(text?.toString().orEmpty())
        }

        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chipUrgent -> FoodFilter.URGENT
                R.id.chipExpired -> FoodFilter.EXPIRED
                R.id.chipFresh -> FoodFilter.FRESH
                else -> FoodFilter.ALL
            }
            viewModel.setFilter(filter)
        }

        binding.fabAdd.setOnClickListener { showFoodDialog(null) }
        binding.btnShopping.setOnClickListener { showShoppingDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.foods.collect { foods ->
                        adapter.submitList(foods)
                        binding.tvEmpty.visibility = if (foods.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.summary.collect { summary ->
                        binding.tvTotal.text = summary.total.toString()
                        binding.tvUrgent.text = summary.urgent.toString()
                        binding.tvExpired.text = summary.expired.toString()
                    }
                }
                launch {
                    viewModel.shoppingItems.collect { items ->
                        val pending = items.count { !it.done }
                        binding.tvShoppingCount.text =
                            if (pending > 0) "清单 $pending" else "清单"
                    }
                }
                launch {
                    viewModel.message.collect { message ->
                        if (message != null) {
                            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                            viewModel.consumeMessage()
                        }
                    }
                }
            }
        }
    }

    private fun showFoodDialog(food: FridgeFood?) {
        val dialogBinding = DialogFoodBinding.inflate(layoutInflater)
        var inTime = food?.inTime ?: DateUtils.todayStart()
        var shelfDays = food?.let { DateUtils.shelfDaysBetween(it.inTime, it.expireTime) } ?: 7

        dialogBinding.etName.setText(food?.foodName.orEmpty())
        dialogBinding.etCategory.setText(food?.category ?: "蔬菜")
        dialogBinding.etQty.setText(FoodAdapter.formatNumber(food?.stockNum ?: 1.0))
        dialogBinding.etUnit.setText(food?.unit ?: "份")
        dialogBinding.etInTime.setText(DateUtils.format(inTime))
        dialogBinding.etShelf.setText(shelfDays.toString())
        dialogBinding.etRemark.setText(food?.remark.orEmpty())

        fun updatePreview() {
            val days = dialogBinding.etShelf.text?.toString()?.toIntOrNull() ?: shelfDays
            val expire = DateUtils.expireFromShelves(inTime, days)
            dialogBinding.tvExpirePreview.text = "预计过期日期：${DateUtils.format(expire)}"
        }
        updatePreview()

        dialogBinding.etInTime.setOnClickListener {
            val calendar = Calendar.getInstance().apply { timeInMillis = inTime }
            DatePickerDialog(
                requireContext(),
                { _, year, month, day ->
                    val picked = Calendar.getInstance().apply {
                        set(year, month, day, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    inTime = picked.timeInMillis
                    dialogBinding.etInTime.setText(DateUtils.format(inTime))
                    updatePreview()
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        dialogBinding.etShelf.doAfterTextChanged { updatePreview() }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (food == null) "添加食材" else "编辑食材")
            .setView(dialogBinding.root)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val name = dialogBinding.etName.text?.toString()?.trim().orEmpty()
                    if (name.isBlank()) {
                        dialogBinding.tilName.error = "请填写食材名称"
                        return@setOnClickListener
                    }
                    dialogBinding.tilName.error = null

                    val quantity = dialogBinding.etQty.text?.toString()?.toDoubleOrNull() ?: 1.0
                    val days = dialogBinding.etShelf.text?.toString()?.toIntOrNull() ?: shelfDays
                    shelfDays = days

                    val entity = FridgeFood(
                        id = food?.id ?: 0,
                        foodName = name,
                        category = dialogBinding.etCategory.text?.toString()?.trim()
                            .orEmpty().ifBlank { "其他" },
                        stockNum = quantity.coerceAtLeast(0.1),
                        unit = dialogBinding.etUnit.text?.toString()?.trim()
                            .orEmpty().ifBlank { "份" },
                        inTime = inTime,
                        expireTime = DateUtils.expireFromShelves(inTime, days),
                        remark = dialogBinding.etRemark.text?.toString()?.trim().orEmpty(),
                        addedTime = food?.addedTime ?: System.currentTimeMillis()
                    )
                    viewModel.save(entity, food != null)
                    dialog.dismiss()
                }
        }
        dialog.show()
    }

    private fun showConsumeDialog(food: FridgeFood) {
        val options = arrayOf(
            "用掉 1 ${food.unit}",
            "全部用完（${FoodAdapter.formatNumber(food.stockNum)} ${food.unit}）"
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("记录使用：${food.foodName}")
            .setItems(options) { _, which ->
                val amount = if (which == 0) 1.0 else food.stockNum
                viewModel.consume(food, amount)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /** 买菜清单弹窗：手输添加、勾选已买、一键入库 */
    private fun showShoppingDialog() {
        val dialogBinding = DialogShoppingListBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("买菜清单")
            .setView(dialogBinding.root)
            .setNegativeButton("关闭", null)
            .create()

        fun submitInput() {
            val name = dialogBinding.etShoppingName.text?.toString()?.trim().orEmpty()
            if (name.isBlank()) {
                dialogBinding.tilShoppingName.error = "请填写食材名称"
                return
            }
            dialogBinding.tilShoppingName.error = null
            viewModel.addToShopping(listOf(name))
            dialogBinding.etShoppingName.setText("")
        }

        dialogBinding.btnAddShopping.setOnClickListener { submitInput() }
        dialogBinding.etShoppingName.setOnEditorActionListener { _, _, _ ->
            submitInput()
            true
        }
        dialogBinding.btnMoveBought.setOnClickListener { viewModel.moveBoughtToFridge() }
        dialogBinding.btnClearBought.setOnClickListener { viewModel.clearBought() }

        var job: Job? = null
        dialog.setOnDismissListener { job?.cancel() }
        dialog.show()

        // 必须等弹窗显示后再收集，否则首帧会被 isShowing 挡掉
        job = viewLifecycleOwner.lifecycleScope.launch {
            viewModel.shoppingItems.collect { items ->
                if (dialog.isShowing) renderShopping(dialogBinding, items)
            }
        }
    }

    private fun renderShopping(
        dialogBinding: DialogShoppingListBinding,
        items: List<ShoppingItem>
    ) {
        val pending = items.count { !it.done }
        val bought = items.size - pending
        dialogBinding.tvShoppingSummary.text = "待买 $pending 项 · 已买到 $bought 项"
        dialogBinding.tvShoppingEmpty.visibility =
            if (items.isEmpty()) View.VISIBLE else View.GONE
        dialogBinding.btnMoveBought.isEnabled = bought > 0
        dialogBinding.llShoppingItems.removeAllViews()

        items.forEach { item ->
            val row = ItemShoppingBinding.inflate(
                layoutInflater, dialogBinding.llShoppingItems, false
            )
            row.tvShoppingName.text = item.name
            row.tvShoppingName.paintFlags = if (item.done) {
                row.tvShoppingName.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                row.tvShoppingName.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            val days = ShelfLife.defaultDays(item.name)
            row.tvShoppingSource.text =
                "${item.source} · ${ShelfLife.guessCategory(item.name)}，约 $days 天"
            row.cbShopping.isChecked = item.done
            row.cbShopping.setOnCheckedChangeListener { _, checked ->
                if (checked != item.done) viewModel.toggleShopping(item)
            }
            row.btnDeleteShopping.setOnClickListener { viewModel.deleteShopping(item) }
            dialogBinding.llShoppingItems.addView(row.root)
        }
    }

    private fun confirmDelete(food: FridgeFood) {        MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除食材")
            .setMessage("确定要从冰箱中删除「${food.foodName}」吗？")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ -> viewModel.delete(food) }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerFoods.adapter = null
        _binding = null
    }
}
