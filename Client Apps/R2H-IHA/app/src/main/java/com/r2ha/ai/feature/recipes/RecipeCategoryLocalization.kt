package com.r2ha.ai.feature.recipes

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.r2ha.ai.R
import java.util.Locale

internal val RecipeCategoryKeys = listOf(
    "italian",
    "asian",
    "mexican",
    "american",
    "indian",
    "soups",
    "breakfast",
    "seafood"
)

internal fun recipeCategoryKey(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return value.trim().lowercase(Locale.ROOT)
}

@Composable
internal fun localizedCuisineLabel(category: String): String = when (recipeCategoryKey(category)) {
    "italian" -> stringResource(R.string.cuisine_italian)
    "asian" -> stringResource(R.string.cuisine_asian)
    "mexican" -> stringResource(R.string.cuisine_mexican)
    "american" -> stringResource(R.string.cuisine_american)
    "indian" -> stringResource(R.string.cuisine_indian)
    "soups" -> stringResource(R.string.cuisine_soups)
    "breakfast" -> stringResource(R.string.cuisine_breakfast)
    "seafood" -> stringResource(R.string.cuisine_seafood)
    else -> category
}

