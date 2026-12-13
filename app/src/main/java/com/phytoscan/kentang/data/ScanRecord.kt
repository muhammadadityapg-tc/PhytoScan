package com.phytoscan.kentang.data

data class ScanRecord(
    val id: Long = 0,
    val imagePath: String,
    val label: String,
    val confidence: Float,
    val allScores: String,
    val advice: String,
    val timestamp: String
)