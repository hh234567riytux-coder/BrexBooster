package com.brex.booster.games

/** Only explicitly supported games are visible to the privileged command layer. */
data class GameDefinition(
    val id: String,
    val title: String,
    val packageNames: List<String>
)

object GameCatalog {
    val supportedGames: List<GameDefinition> = listOf(
        GameDefinition(
            id = "cod_mobile",
            title = "Call of Duty: Mobile",
            packageNames = listOf(
                "com.activision.callofduty.shooter",
                "com.garena.game.codm",
                "com.vng.codmvn"
            )
        ),
        GameDefinition(
            id = "mobile_legends",
            title = "Mobile Legends: Bang Bang",
            packageNames = listOf("com.mobile.legends")
        ),
        GameDefinition(
            id = "minecraft",
            title = "Minecraft",
            packageNames = listOf("com.mojang.minecraftpe")
        )
    )

    private val packageToGame: Map<String, GameDefinition> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        supportedGames.flatMap { game -> game.packageNames.map { it to game } }.toMap()
    }

    fun isSupportedPackage(packageName: String): Boolean = packageName in packageToGame

    fun definitionFor(packageName: String): GameDefinition? = packageToGame[packageName]
}
