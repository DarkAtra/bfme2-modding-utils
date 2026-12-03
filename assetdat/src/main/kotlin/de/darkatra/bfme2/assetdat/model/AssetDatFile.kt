package de.darkatra.bfme2.assetdat.model

data class AssetDatFile(
    val assets: List<Asset>,
) {

    companion object {
        const val FOUR_CC: String = "ALAE"
        const val VERSION: UInt = 0x102u
    }

    init {
        val assetNames = mutableSetOf<String>()
        val assetNamesByAssetEntryName = mutableMapOf<String, String>()
        for (asset in assets) {
            require(assetNames.add(asset.name.lowercase())) {
                "Asset '${asset.name}' must not be present more than once."
            }
            for (assetEntry in asset.assetEntries) {
                require(assetEntry.belongsTo(asset)) {
                    "Asset entry '${assetEntry.name}' (${assetEntry.kind}) does not belong to asset '${asset.name}'."
                }
                val otherAssetName = assetNamesByAssetEntryName.put(assetEntry.name.lowercase(), asset.name)
                require(otherAssetName == null) {
                    "Asset entry '${assetEntry.name}' of asset '${asset.name}' is already part of asset '$otherAssetName'."
                }
            }
        }
    }

    fun merge(other: AssetDatFile): AssetDatFile {

        val otherAssetNames = other.assets.map { it.name.lowercase() }.toSet()

        return AssetDatFile(
            assets = (assets.filter { it.name.lowercase() !in otherAssetNames } + other.assets).sortedBy { it.name }
        )
    }
}

// the game only registers asset entries by their name and derives the file they belong to from it
private fun AssetEntry.belongsTo(asset: Asset): Boolean {
    val assetName = asset.name.lowercase()
    val assetEntryName = name.lowercase()
    return when (kind) {
        AssetEntryKind.TEXTURE, AssetEntryKind.FX_SHADER -> assetEntryName == assetName
        AssetEntryKind.HIERARCHY -> assetEntryName.startsWith("h*") && "${assetEntryName.removePrefix("h*").substringBefore('.')}.w3d" == assetName
        AssetEntryKind.ANIMATION -> assetEntryName.startsWith("a*") && "${assetEntryName.substringAfter('.', "")}.w3d" == assetName
        AssetEntryKind.MESH, AssetEntryKind.HLOD, AssetEntryKind.BOX, AssetEntryKind.PARTICLE -> "${assetEntryName.substringBefore('.')}.w3d" == assetName
    }
}
