package com.example.fridgerecipeapp.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.ItemFoodBinding
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.ExpiryStatus
import com.example.fridgerecipeapp.util.URGENT_DAYS
import com.example.fridgerecipeapp.util.daysLeft
import com.example.fridgerecipeapp.util.expiryStatus

class FoodAdapter(
    private val listener: Listener
) : ListAdapter<FridgeFood, FoodAdapter.FoodViewHolder>(DIFF) {

    /** 与「我的」页设置保持一致的临期判定天数 */
    var urgentDays: Int = URGENT_DAYS

    interface Listener {
        fun onClick(item: FridgeFood)
        fun onEdit(item: FridgeFood)
        fun onConsume(item: FridgeFood)
        fun onDelete(item: FridgeFood)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodViewHolder {
        val binding = ItemFoodBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return FoodViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class FoodViewHolder(private val binding: ItemFoodBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FridgeFood) {
            val context = binding.root.context
            binding.tvName.text = item.foodName
            binding.tvMeta.text = "${item.category} · ${formatNumber(item.stockNum)} ${item.unit}"
            binding.tvDate.text =
                "入库 ${DateUtils.format(item.inTime)} · 到期 ${DateUtils.format(item.expireTime)}"

            val days = item.daysLeft()
            val status = item.expiryStatus(urgentDays)
            binding.tvStatus.text = when (status) {
                ExpiryStatus.EXPIRED -> "已过期 ${-days} 天"
                ExpiryStatus.URGENT -> if (days == 0) "临期 · 今天到期" else "临期 · 还剩 $days 天"
                ExpiryStatus.FRESH -> "新鲜 · 还剩 $days 天"
            }
            val (background, textColor) = when (status) {
                ExpiryStatus.EXPIRED -> R.drawable.bg_chip_red to R.color.red_600
                ExpiryStatus.URGENT -> R.drawable.bg_chip_orange to R.color.orange_600
                ExpiryStatus.FRESH -> R.drawable.bg_chip_green to R.color.green_700
            }
            binding.tvStatus.setBackgroundResource(background)
            binding.tvStatus.setTextColor(ContextCompat.getColor(context, textColor))

            binding.root.setOnClickListener { listener.onClick(item) }
            binding.btnMore.setOnClickListener { anchor ->
                PopupMenu(context, anchor).apply {
                    menuInflater.inflate(R.menu.menu_food_item, menu)
                    setOnMenuItemClickListener { menuItem ->
                        when (menuItem.itemId) {
                            R.id.action_edit -> listener.onEdit(item)
                            R.id.action_consume -> listener.onConsume(item)
                            R.id.action_delete -> listener.onDelete(item)
                        }
                        true
                    }
                    show()
                }
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FridgeFood>() {
            override fun areItemsTheSame(oldItem: FridgeFood, newItem: FridgeFood) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: FridgeFood, newItem: FridgeFood) =
                oldItem == newItem
        }

        fun formatNumber(value: Double): String =
            if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }
}
