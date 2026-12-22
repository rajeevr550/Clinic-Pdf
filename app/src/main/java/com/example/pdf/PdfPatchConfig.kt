package com.example.pdf

/**
 * Configuration for replacing the Center Name & Address lines on Page 1 of
 * EONbt / teleconsultation prescription PDFs (default A4: 595 x 842 pt).
 *
 * Measured directly from the user's attached prescription PDF:
 * - "Center Name:" at x = 20.0 pt, baseline y = 89.0 pt from top (7 pt bold)
 * - "Address:"     at x = 20.0 pt, baseline y = 98.0 pt from top (7 pt bold)
 * - Divider line below address starts at y = 107.0 pt from top
 */
data class PdfPatchConfig(
    val centerName: String = DEFAULT_CENTER_NAME,
    val address: String = DEFAULT_ADDRESS,
    val centerLabel: String = "Center Name:",
    val addressLabel: String = "Address:",
    val xLeft: Float = 20.0f,
    val centerBaselineY: Float = 89.0f,
    val addressBaselineY: Float = 98.0f,
    val maskLeft: Float = 16.0f,
    val maskRight: Float = 579.0f,
    val maskTop: Float = 80.5f,
    val maskBottom: Float = 105.0f,
    val fontSize: Float = 7.0f,
    val yOffsetPt: Float = 0.0f,
    val autoApplyOnUpload: Boolean = true,
    val highlightChanges: Boolean = false
) {
    companion object {
        const val DEFAULT_CENTER_NAME = "Serum Digital Health Care"
        const val DEFAULT_ADDRESS = "Masumganj"
    }
}

enum class PatchEngineMode(val label: String) {
    VECTOR_LOSSLESS("Lossless Vector PDF"),
    HIGH_DPI_FALLBACK("High-DPI PDF")
}

data class PdfPatchResult(
    val bytes: ByteArray,
    val engineMode: PatchEngineMode,
    val pageCount: Int,
    val pageWidthPt: Float,
    val pageHeightPt: Float,
    val autoDetectedCoords: Boolean
)
