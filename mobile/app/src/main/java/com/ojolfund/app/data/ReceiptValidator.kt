package com.ojolfund.app.data

/** Batas ukuran foto struk (2 MB), selaras dengan batas unggah yang dibahas untuk cloud storage. */
const val RECEIPT_MAX_BYTES = 2L * 1024 * 1024

private val receiptMimeTypes = setOf("image/jpeg", "image/png", "image/webp")

enum class ReceiptError(val message: String) {
    UNREADABLE("Foto tidak dapat dibaca. Pilih foto lain."),
    WRONG_TYPE("Format foto harus JPG, PNG, atau WebP."),
    TOO_LARGE("Ukuran foto maksimal 2 MB.")
}

/** Memeriksa tipe dan ukuran foto struk; null berarti lolos. Ukuran atau tipe yang tidak diketahui ditolak. */
fun validateReceipt(mimeType: String?, sizeBytes: Long?): ReceiptError? = when {
    mimeType == null || sizeBytes == null -> ReceiptError.UNREADABLE
    mimeType.lowercase() !in receiptMimeTypes -> ReceiptError.WRONG_TYPE
    sizeBytes > RECEIPT_MAX_BYTES -> ReceiptError.TOO_LARGE
    else -> null
}
