package co.tusome.cbe.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ContentManifest(
    val contentVersion: String,
    val publishedAt: String,
    val units: List<ManifestEntry>
)

@Serializable
data class ManifestEntry(
    val unitId: String,
    val grade: String,
    val learningArea: String,
    val contentHash: String,
    val path: String
)
