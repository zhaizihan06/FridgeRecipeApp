package com.example.fridgerecipeapp.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.ItemRecipeBinding
import com.example.fridgerecipeapp.entity.Recipe
import com.example.fridgerecipeapp.repository.RecipeMatch

class RecipeAdapter(
    private val onStarClick: (Recipe) -> Unit,
    private val onItemClick: (Recipe) -> Unit
) : ListAdapter<RecipeMatch, RecipeAdapter.RecipeViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipeViewHolder {
        val binding = ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RecipeViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RecipeViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RecipeViewHolder(private val binding: ItemRecipeBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RecipeMatch) {
            val context = binding.root.context
            val recipe = item.recipe

            binding.tvRecipeName.text = recipe.name
            binding.tvBadge.isVisible = recipe.fromAi
            binding.tvRecipeMeta.text = "${recipe.minutes} 分钟 · ${recipe.difficulty} · ${recipe.category}"

            if (item.canCook) {
                binding.tvMatch.text = "主料齐全，现在就能做"
                binding.tvMatch.setTextColor(ContextCompat.getColor(context, R.color.green_700))
            } else {
                binding.tvMatch.text =
                    "已有 ${item.matched.size}/${recipe.ingredients.size} 种主料，还缺：${item.missing.joinToString("、")}"
                binding.tvMatch.setTextColor(ContextCompat.getColor(context, R.color.orange_600))
            }

            binding.progressMatch.setProgressCompat(item.score, false)

            binding.tvReason.isVisible = recipe.aiReason.isNotBlank()
            binding.tvReason.text = "AI 推荐理由：${recipe.aiReason}"

            binding.btnStar.setImageResource(
                if (item.isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star_border
            )
            binding.btnStar.setColorFilter(
                ContextCompat.getColor(
                    context,
                    if (item.isFavorite) R.color.orange_600 else R.color.gray_400
                )
            )
            binding.btnStar.setOnClickListener { onStarClick(recipe) }
            binding.root.setOnClickListener { onItemClick(recipe) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<RecipeMatch>() {
            override fun areItemsTheSame(oldItem: RecipeMatch, newItem: RecipeMatch) =
                oldItem.recipe.id == newItem.recipe.id

            override fun areContentsTheSame(oldItem: RecipeMatch, newItem: RecipeMatch) =
                oldItem == newItem
        }
    }
}
