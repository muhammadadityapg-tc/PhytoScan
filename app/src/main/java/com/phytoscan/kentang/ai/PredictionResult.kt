package com.phytoscan.kentang.ai

data class PredictionResult(
    val label: String,
    val confidence: Float,
    val allScoresText: String,
    val advice: String,
    val isHealthy: Boolean,
    val isValidLeaf: Boolean = true,
    val classScores: List<Pair<String, Float>> = emptyList()
)