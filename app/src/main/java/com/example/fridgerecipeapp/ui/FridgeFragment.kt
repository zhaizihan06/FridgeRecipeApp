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
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.DialogFoodBinding
import com.example.fridgerecipeapp.databinding.DialogShoppingListBinding
import com.example.fridgerecipeapp.databinding.FragmentFridgeBinding
import com.example.fridgerecipeapp.databinding.ItemShoppingBinding
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.ShoppingItem
import com.example.fridgerecipeapp.ui.adapter.FoodAdapter
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.FridgeHealth
import com.example.fridgerecipeapp.util.ShelfLife
import com.example.fridgerecipeapp.viewmodel.AppViewModelFactory
import com.example.fridgerecipeapp.viewmodel.FoodFilter
import com.example.fridgerecipeapp.viewmodel.FridgeSummary
import com.example.fridgerecipeapp.viewmodel.FridgeViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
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

        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val food = adapter.currentList.getOrNull(position) ?: return
                viewModel.delete(food)
                showUndoDelete(food)
            }
        }).attachToRecyclerView(binding.recyclerFoods)

        binding.etSearch.doOnTextChanged { text, _, _, _ ->
            viewModel.setQuery(text?.toString().orEmpty())
            binding.btnClearSearch.visibility =
                if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
            // 结果一直为空时列表不会重新发射，空态文案要自己跟着关键词刷新
            if (adapter.currentList.isEmpty()) renderEmptyState(true, lastSummary.total)
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
            binding.etSearch.clearFocus()
            hideKeyboard()
        }

        binding.btnSort.setOnClickListener {
            val next = viewModel.cycleSort()
            Toast.makeText(requireContext(), "排序：${next.label}", Toast.LENGTH_SHORT).show()
        }

        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chipUrgent -> FoodFilter.URGENT
                R.id.chipExpired -> FoodFilter.EXPIRED
                R.id.chipFresh -> FoodFilter.FRESH
                else -> FoodFilter.ALL
            }
            applyFilter(filter)
            scrollChipIntoView(checkedIds.firstOrNull() ?: R.id.chipAll)
        }

        // 顶部统计卡也能点：点「在库食材」看全部，点「临期 / 已过期」直接筛出这一类
        binding.statTotal.setOnClickListener { pickFilter(R.id.chipAll) }
        binding.statUrgent.setOnClickListener { pickFilter(R.id.chipUrgent) }
        binding.statExpired.setOnClickListener { pickFilter(R.id.chipExpired) }

        binding.fabAdd.setOnClickListener { showFoodDialog(null) }
        binding.btnShopping.setOnClickListener { showShoppingDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    // 列表、统计卡、临期阈值来自同一次发射，避免“有数据却显示空态”的时序问题
                    combine(
                        viewModel.foods,
                        viewModel.summary,
                        viewModel.urgentDays
                    ) { foods, summary, days -> Triple(foods, summary, days) }
                        .collect { (foods, summary, days) ->
                            lastSummary = summary
                            // 阈值变了但数据没变时，DiffUtil 不会重绑，需要手动刷一次
                            val daysChanged = adapter.urgentDays != days
                            adapter.urgentDays = days
                            adapter.submitList(foods) {
                                if (daysChanged) adapter.notifyDataSetChanged()
                            }
                            binding.tvTotal.text = summary.total.toString()
                            binding.tvUrgent.text = summary.urgent.toString()
                            binding.tvExpired.text = summary.expired.toString()
                            renderHealth(summary)
                            renderChipCounts(summary)
                            renderEmptyState(foods.isEmpty(), summary.total)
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

    private var currentFilter = FoodFilter.ALL
    private var lastSummary = FridgeSummary()

    /** 统一处理筛选：同步 ViewModel、顶部统计卡高亮、列表空态 */
    private fun applyFilter(filter: FoodFilter) {
        currentFilter = filter
        viewModel.setFilter(filter)
        val active = R.drawable.bg_stat_active
        val normal = R.drawable.bg_stat
        binding.statTotal.setBackgroundResource(
            if (filter == FoodFilter.ALL) active else normal
        )
        binding.statUrgent.setBackgroundResource(
            if (filter == FoodFilter.URGENT) active else normal
        )
        binding.statExpired.setBackgroundResource(
            if (filter == FoodFilter.EXPIRED) active else normal
        )
    }

    /** 点统计卡时把对应 chip 选中（复用 chip 的监听逻辑） */
    private fun pickFilter(chipId: Int) {
        if (binding.chipGroup.checkedChipId == chipId) {
            scrollChipIntoView(chipId)
            return
        }
        binding.chipGroup.check(chipId)
    }

    private fun scrollChipIntoView(chipId: Int) {
        val chip = binding.chipGroup.findViewById<View>(chipId) ?: return
        binding.filterScroll.post {
            binding.filterScroll.smoothScrollTo((chip.left - 32).coerceAtLeast(0), 0)
        }
    }

    /** 冰箱健康度：分数 + 进度条 + 一句建议，点一下直接跳到有问题的那些食材 */
    private fun renderHealth(summary: FridgeSummary) {
        val health = FridgeHealth.of(summary.total, summary.urgent, summary.expired)
        binding.tvHealthScore.text = health.score.toString()
        binding.pbHealth.progress = health.score
        binding.tvHealthLabel.text = "冰箱健康度 · ${health.label}"
        binding.tvHealthTip.text = health.tip
        binding.cardHealth.setOnClickListener {
            when {
                summary.total == 0 -> pickFilter(R.id.chipAll)
                summary.expired > 0 -> pickFilter(R.id.chipExpired)
                summary.urgent > 0 -> pickFilter(R.id.chipUrgent)
                else -> pickFilter(R.id.chipAll)
            }
        }
    }

    /** 筛选标签上带数量，一眼能看出每类有多少样 */
    private fun renderChipCounts(summary: FridgeSummary) {
        binding.chipAll.text = "全部 ${summary.total}"
        binding.chipUrgent.text = "临期 ${summary.urgent}"
        binding.chipExpired.text = "已过期 ${summary.expired}"
        binding.chipFresh.text = "新鲜 ${summary.fresh}"
    }

    /** 空态区分：冰箱真空 / 筛选无结果 / 搜索无结果 */
    private fun renderEmptyState(isEmpty: Boolean, total: Int) {
        binding.tvEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        if (!isEmpty) return

        val keyword = binding.etSearch.text?.toString()?.trim().orEmpty()
        binding.tvEmpty.text = when {
            keyword.isNotEmpty() -> "没有找到与「$keyword」相关的食材\n换个关键词试试"
            total == 0 -> "冰箱还是空的\n点右下角 + 添加第一样食材吧"
            currentFilter == FoodFilter.URGENT -> "没有临期食材\n冰箱里的东西都还新鲜"
            currentFilter == FoodFilter.EXPIRED -> "没有过期食材\n保存得不错"
            currentFilter == FoodFilter.FRESH -> "暂时没有新鲜食材"
            else -> "没有符合条件的食材"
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

        // 手动改过保质期后就不再被分类建议覆盖
        var shelfTouched = food != null
        var settingShelf = false

        fun updatePreview() {
            val days = dialogBinding.etShelf.text?.toString()?.toIntOrNull() ?: shelfDays
            val expire = DateUtils.expireFromShelves(inTime, days)
            dialogBinding.tvExpirePreview.text = "预计过期日期：${DateUtils.format(expire)}"
        }

        fun setShelf(days: Int) {
            settingShelf = true
            dialogBinding.etShelf.setText(days.toString())
            settingShelf = false
            shelfDays = days
            updatePreview()
        }

        /** 分类 → 建议保质期：给出可点的建议，新增且未手改时直接填入 */
        fun refreshShelfHint() {
            val category = dialogBinding.etCategory.text?.toString()?.trim().orEmpty()
            val suggest = ShelfLife.daysForCategory(category)
            if (suggest == null) {
                dialogBinding.tvShelfHint.text =
                    "填写分类后这里会给出建议（蔬菜 5 / 肉类 3 / 蛋奶 7）"
                dialogBinding.tvShelfHint.isClickable = false
                dialogBinding.tvShelfHint.setOnClickListener(null)
                return
            }
            dialogBinding.tvShelfHint.text = "「$category」通常可存 $suggest 天 · 点这里填入"
            dialogBinding.tvShelfHint.isClickable = true
            dialogBinding.tvShelfHint.setOnClickListener { setShelf(suggest) }
            if (!shelfTouched) setShelf(suggest)
        }

        updatePreview()
        refreshShelfHint()

        dialogBinding.etCategory.doAfterTextChanged { refreshShelfHint() }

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

        dialogBinding.etShelf.doAfterTextChanged {
            if (!settingShelf) shelfTouched = true
            updatePreview()
        }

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
                    if (food != null) {
                        viewModel.save(entity, true)
                        dialog.dismiss()
                        return@setOnClickListener
                    }

                    // 新增时查重：同名且同单位才提示合并（单位不同视为不同规格）
                    viewLifecycleOwner.lifecycleScope.launch {
                        val duplicate = viewModel.findDuplicate(entity.foodName)
                        if (duplicate != null && duplicate.unit == entity.unit) {
                            dialog.dismiss()
                            confirmMerge(duplicate, entity)
                        } else {
                            viewModel.save(entity, false)
                            dialog.dismiss()
                        }
                    }
                }
        }
        dialog.show()
    }

    /** 同名食材二次确认：合并数量 / 分开保存 */
    private fun confirmMerge(existing: FridgeFood, adding: FridgeFood) {
        val existNum = FoodAdapter.formatNumber(existing.stockNum)
        val addNum = FoodAdapter.formatNumber(adding.stockNum)
        val total = FoodAdapter.formatNumber(existing.stockNum + adding.stockNum)
        val earlier = if (existing.expireTime <= adding.expireTime) existing else adding
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("冰箱里已有「${existing.foodName}」")
            .setMessage(
                "现在有 $existNum ${existing.unit}，到期 ${DateUtils.format(existing.expireTime)}\n" +
                    "本次要加 $addNum ${adding.unit}，到期 ${DateUtils.format(adding.expireTime)}\n\n" +
                    "合并后为 $total ${existing.unit}，到期按较早的 ${DateUtils.format(earlier.expireTime)} 计算。"
            )
            .setPositiveButton("合并数量") { _, _ -> viewModel.mergeInto(existing, adding) }
            .setNeutralButton("分开保存") { _, _ -> viewModel.save(adding, false) }
            .setNegativeButton("取消", null)
            .show()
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

    private fun confirmDelete(food: FridgeFood) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除食材")
            .setMessage("确定要从冰箱中删除「${food.foodName}」吗？")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                viewModel.delete(food)
                showUndoDelete(food)
            }
            .show()
    }

    /** 删除后给一个撤销入口，误删不用重新录入 */
    private fun showUndoDelete(food: FridgeFood) {
        Snackbar.make(
            binding.root,
            "已删除「${food.foodName}」",
            Snackbar.LENGTH_LONG
        ).setAction("撤销") { viewModel.restore(food) }
            .setAnchorView(binding.fabAdd)
            .show()
    }

    private fun hideKeyboard() {
        val imm = requireContext()
            .getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerFoods.adapter = null
        _binding = null
    }
}
