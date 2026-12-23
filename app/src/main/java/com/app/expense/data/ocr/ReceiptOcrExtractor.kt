package com.app.expense.data.ocr

import android.content.Context
import android.net.Uri
import com.app.expense.di.IoDispatcher
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * 100% On-device offline OCR extractor powered by ML Kit Text Recognition.
 * Reconstructs visual horizontal receipt rows by clustering bounding-box Y coordinates
 * so left-column labels ("TỔNG CỘNG") stay paired with right-column amounts ("80.000 đ").
 */
@Singleton
class ReceiptOcrExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun extractText(imageUri: Uri): String = withContext(ioDispatcher) {
        val inputImage = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val visionText = suspendCancellableCoroutine<Text> { continuation ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (continuation.isActive) continuation.resume(result)
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
            }
            reconstructVisualLines(visionText)
        } finally {
            recognizer.close()
        }
    }

    private fun reconstructVisualLines(visionText: Text): String {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        if (allLines.isEmpty()) return visionText.text

        val sortedByY = allLines
            .filter { it.boundingBox != null && it.text.isNotBlank() }
            .sortedBy { it.boundingBox!!.centerY() }

        if (sortedByY.isEmpty()) return visionText.text

        val visualRows = mutableListOf<MutableList<Text.Line>>()

        for (line in sortedByY) {
            val box = line.boundingBox!!
            val lineCenterY = box.centerY()
            val lineHeight = box.height().coerceAtLeast(12)

            val matchingRow = visualRows.lastOrNull()?.let { lastRow ->
                val rowCenterY = lastRow.map { it.boundingBox!!.centerY() }.average()
                val rowHeight = lastRow.map { it.boundingBox!!.height() }.average().coerceAtLeast(12.0)
                val tolerance = maxOf(lineHeight.toDouble(), rowHeight) * 0.65
                if (abs(lineCenterY - rowCenterY) <= tolerance) lastRow else null
            }

            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                visualRows.add(mutableListOf(line))
            }
        }

        return visualRows.joinToString("\n") { row ->
            row.sortedBy { it.boundingBox!!.left }
                .joinToString("  ") { it.text.trim() }
        }
    }
}
