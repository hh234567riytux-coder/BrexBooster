package com.brex.booster.games

data class InstalledGame(
    val definition: GameDefinition,
    val installedLabel: String,
    val packageName: String
)
