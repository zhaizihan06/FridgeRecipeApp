package com.example.fridgerecipeapp.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.fridgerecipeapp.databinding.DialogRecipeDetailBinding
import com.example.fridgerecipeapp.databinding.FragmentFavoriteBinding
import com.example.fridgerecipeapp.entity.Recipe
import com.example.fridgerecipeapp.repository.RecipeMatch
import com.example.fridgerecipeapp.ui.adapter.RecipeAdapter
import com.example.fridgerecipeapp.viewmodel.AppViewModelFactory
import com.example.fridgerecipeapp.viewmodel.RecipeViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class FavoriteFragment : Fragment() {

    private var _binding: FragmentFavoriteBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RecipeViewModel by viewModels {
        AppViewModelFactory(requireActivity().application)
    }

    private lateinit var adapter: RecipeAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFavoriteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = RecipeAdapter(
            onStarClick = { recipe -> viewModel.toggleFavorite(recipe) },
            onItemClick = { recipe -> showRecipeDetail(recipe) }
        )
        binding.recyclerFavorites.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerFavorites.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.favoriteMatches.collect { matches ->
                    adapter.submitList(matches)
                    binding.tvEmpty.isVisible = matches.isEmpty()
                    binding.tvFavCount.text = "收藏了 ${matches.size} 道菜谱"
                }
            }
        }
    }

    private fun showRecipeDetail(recipe: Recipe) {
        val dialogBinding = DialogRecipeDetailBinding.inflate(layoutInflater)
        dialogBinding.tvDetailName.text = recipe.name
        dialogBinding.tvDetailMeta.text =
            "${recipe.minutes} 分钟 · ${recipe.difficulty} · ${recipe.category}"
        dialogBinding.tvDetailReason.isVisible = recipe.aiReason.isNotBlank()
        dialogBinding.tvDetailReason.text = "AI 推荐理由：${recipe.aiReason}"
        dialogBinding.tvDetailAmounts.text = recipe.amounts.ifBlank {
            recipe.ingredients.joinToString("、")
        }
        dialogBinding.tvDetailSteps.text = recipe.steps.mapIndexed { index, step ->
            "${index + 1}. $step"
        }.joinToString("\n")

        MaterialAlertDialogBuilder(requireContext())
            .setView(dialogBinding.root)
            .setNegativeButton("关闭", null)
            .setPositiveButton("取消收藏") { _, _ -> viewModel.toggleFavorite(recipe) }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerFavorites.adapter = null
        _binding = null
    }
}
