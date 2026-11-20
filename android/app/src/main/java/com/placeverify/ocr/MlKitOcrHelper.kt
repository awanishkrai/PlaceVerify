package com.placeverify.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object MlKitOcrHelper {

    fun extractTextFromUri(
        context: Context,
        imageUri: Uri,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val image = InputImage.fromFilePath(context, imageUri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val fullText = visionText.textBlocks.joinToString("\n\n") { block ->
                        block.text
                    }
                    if (fullText.isNotBlank()) {
                        onSuccess(fullText)
                    } else {
                        onError("No readable text found in this screenshot.")
                    }
                }
                .addOnFailureListener { exception ->
                    onError(exception.localizedMessage ?: "OCR text recognition failed.")
                }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Failed to load image file.")
        }
    }
}

