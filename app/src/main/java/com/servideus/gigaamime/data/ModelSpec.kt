package com.servideus.gigaamime.data

data class ModelArtifact(
    val fileName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
)

// Pinned to a commit: the author replaces files on main, and the hashes below would stop matching.
private const val MODEL_BASE_URL =
    "https://huggingface.co/istupakov/gigaam-v4-onnx/resolve/8dc5855a691fb7f77081a46bf74c33980647c137/"

private fun hubArtifact(fileName: String, sha256: String, sizeBytes: Long) =
    ModelArtifact(fileName, MODEL_BASE_URL + fileName, sha256, sizeBytes)

/**
 * The downloadable model. The [id] is also the model's folder name under the models root;
 * the native core resolves the same path from the id.
 */
enum class GigaamModel(
    val id: String,
    val displayName: String,
    val artifacts: List<ModelArtifact>,
) {
    INT8(
        id = "gigaam-v4-e2e-rnnt-int8",
        displayName = "GigaAM v4 e2e-RNNT (int8)",
        artifacts = listOf(
            hubArtifact(
                fileName = "v4_rnnt_encoder.int8.onnx",
                sha256 = "2709bd3955d33d3f966e2ede092f957bf629010f48fbc120e3773343d8c7f922",
                sizeBytes = 249_687_548,
            ),
            hubArtifact(
                fileName = "v4_rnnt_e2e_decoder.int8.onnx",
                sha256 = "8a2c5bda3f593e74edca88a63fc1fc29925a78f37ca31ec4a1183ba6449d6612",
                sizeBytes = 2_156_695,
            ),
            hubArtifact(
                fileName = "v4_rnnt_e2e_joint.int8.onnx",
                sha256 = "b8a9206d22d64530a1ec8171f5a346da40da12f7af5d3a02d49c6fd0e4b19d03",
                sizeBytes = 704_031,
            ),
            hubArtifact(
                fileName = "v4_rnnt_e2e_vocab.txt",
                sha256 = "4af4f59269ff664ea6a55838b12fa0cb5e07bd5e019202b4d38b3fbc9275e923",
                sizeBytes = 9_982,
            ),
        ),
    );

    val totalBytes: Long
        get() = artifacts.sumOf { it.sizeBytes }
}
