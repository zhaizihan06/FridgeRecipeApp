package com.example.fridgerecipeapp.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.DialogAiPreferenceBinding
import com.example.fridgerecipeapp.databinding.DialogRecipeDetailBinding
import com.example.fridgerecipeapp.databinding.FragmentRecipeBinding
import com.example.fridgerecipeapp.entity.Recipe
import com.example.fridgerecipeapp.repository.RecipeMatch
import com.example.fridgerecipeapp.ui.adapter.RecipeAdapter
import com.example.fridgerecipeapp.util.IngredientMatcher
import com.example.fridgerecipeapp.util.Prefs
import com.example.fridgerecipeapp.viewmodel.AiState
import com.example.fridgerecipeapp.viewmodel.AppViewModelFactory
import com.example.fridgerecipeapp.viewmodel.FridgeViewModel
import com.example.fridgerecipeapp.viewmodel.RecipeViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class RecipeFragment : Fragment() {

    private var _binding: FragmentRecipeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RecipeViewModel by viewModels {
        AppViewModelFactory(requireActivity().application)
    }

    /** 只用来把缺失主料写进买菜清单 */
    private val fridgeViewModel: FridgeViewModel by viewModels {
        AppViewModelFactory(requireActivity().application)
    }

    private lateinit var adapter: RecipeAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecipeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = RecipeAdapter(
            onStarClick = { recipe -> viewModel.toggleFavorite(recipe) },
            onItemClick = { recipe -> showRecipeDetail(recipe) }
        )
        binding.recyclerRecipes.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerRecipes.adapter = adapter

        binding.btnAi.setOnClickListener {
            val apiKey = Prefs.apiKey(requireContext())
            if (apiKey.isBlank()) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("还没有配置 DeepSeek API Key")
                    .setMessage("请先在「我的」页填写 API Key；不配置也可以继续使用本地匹配算法。")
                    .setNegativeButton("知道了", null)
                    .setPositiveButton("去填写") { _, _ ->
                        (requireActivity() as? MainActivity)?.openSettings()
                    }
                    .show()
            } else {
                showAiPreferenceDialog(apiKey)
            }
        }

        binding.switchOnlyCookable.setOnCheckedChangeListener { _, checked ->
            viewModel.setOnlyCookable(checked)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.matches.collect { matches ->
                        adapter.submitList(matches)
                        binding.tvEmpty.isVisible = matches.isEmpty()
                        val cookable = matches.count { it.canCook }
                        binding.tvCount.text = "共 ${matches.size} 道菜谱，其中 $cookable 道现在就能做"
                    }
                }
                launch {
                    viewModel.aiState.collect { state -> renderAiState(state) }
                }
            }
        }
    }

    private fun renderAiState(state: AiState) {
        when (state) {
            is AiState.Idle -> {
                binding.aiProgress.isVisible = false
                binding.btnAi.isEnabled = true
            }

            is AiState.Loading -> {
                binding.aiProgress.isVisible = true
                binding.btnAi.isEnabled = false
                binding.tvAiStatus.text = "正在请求 DeepSeek，请稍候…"
                binding.tvAiStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.gray_600)
                )
            }

            is AiState.Success -> {
                binding.aiProgress.isVisible = false
                binding.btnAi.isEnabled = true
                binding.tvAiStatus.text = "已生成 ${state.count} 道菜谱，已加入下方列表"
                binding.tvAiStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.green_700)
                )
                Toast.makeText(requireContext(), "AI 已生成 ${state.count} 道菜谱", Toast.LENGTH_SHORT)
                    .show()
                viewModel.resetAiState()
            }

            is AiState.Error -> {
                binding.aiProgress.isVisible = false
                binding.btnAi.isEnabled = true
                binding.tvAiStatus.text = "生成失败：${state.message}"
                binding.tvAiStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.red_600)
                )
                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                viewModel.resetAiState()
            }
        }
    }

    private fun showAiPreferenceDialog(apiKey: String) {
        val dialogBinding = DialogAiPreferenceBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("DeepSeek AI 生成菜谱")
            .setView(dialogBinding.root)
            .setNegativeButton("取消", null)
            .setPositiveButton("开始生成") { _, _ ->
                val preference = dialogBinding.etPreference.text?.toString()?.trim().orEmpty()
                viewModel.requestAiRecommendation(apiKey, preference)
            }
            .show()
    }

    private fun showRecipeDetail(recipe: Recipe) {
        val current: RecipeMatch? = viewModel.matches.value.firstOrNull { it.recipe.id == recipe.id }
        val isFavorite = current?.isFavorite ?: false

        val dialogBinding = DialogRecipeDetailBinding.inflate(layoutInflater)
        dialogBinding.tvDetailName.text = recipe.name
        dialogBinding.tvDetailMeta.text =
            "${recipe.minutes} 分钟 · ${recipe.difficulty} · ${recipe.category}"
        dialogBinding.tvDetailReason.isVisible = recipe.aiReason.isNotBlank()
        dialogBinding.tvDetailReason.text = "AI 推荐理由：${recipe.aiReason}"
        dialogBinding.tvDetailSteps.text = recipe.steps.mapIndexed { index, step ->
            "${index + 1}. $step"
        }.joinToString("\n")

        // 与列表卡片用同一份匹配结果，保证详情页和卡片口径一致
        val check = if (current != null) {
            IngredientMatcher.CheckResult(current.matched, current.missing)
        } else {
            IngredientMatcher.check(recipe.ingredients, fridgeViewModel.allFoods.value)
        }
        val have = check.available
        val missing = check.missing
        val canCook = missing.isEmpty()

        dialogBinding.tvDetailMatch.text = if (canCook) {
            "食材齐全，现在就能做"
        } else {
            "已有 ${have.size}/${recipe.ingredients.size} 样主料，还差 ${missing.size} 样"
        }
        dialogBinding.tvDetailMatch.setTextColor(
            ContextCompat.getColor(requireContext(), if (canCook) R.color.green_700 else R.color.orange_600)
        )
        dialogBinding.tvDetailMatch.setBackgroundResource(
            if (canCook) R.drawable.bg_chip_green else R.drawable.bg_chip_orange
        )

        dialogBinding.tvDetailHave.isVisible = have.isNotEmpty()
        dialogBinding.tvDetailHave.text = "家里已有：${have.joinToString("、")}"

        dialogBinding.tvDetailMissing.isVisible = !canCook
        dialogBinding.tvDetailMissing.text = "还差：${missing.joinToString("、")}"

        dialogBinding.tvDetailAmounts.isVisible = recipe.amounts.isNotBlank()
        dialogBinding.tvDetailAmounts.text = "用量：${recipe.amounts}"

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogBinding.root)
            .setNegativeButton("关闭", null)
            .setPositiveButton(if (isFavorite) "取消收藏" else "收藏") { _, _ ->
                viewModel.toggleFavorite(recipe)
            }

        if (missing.isNotEmpty()) {
            builder.setNeutralButton("把 ${missing.size} 样缺料加清单") { _, _ ->
                fridgeViewModel.addToShopping(missing, "来自菜谱")
            }
        }
        builder.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerRecipes.adapter = null
        _binding = null
    }
}
