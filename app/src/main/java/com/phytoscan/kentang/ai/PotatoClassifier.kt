package com.phytoscan.kentang.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale

class PotatoClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var inputWidth: Int = 224
    private var inputHeight: Int = 224

    init {
        setupInterpreter()
    }

    private fun loadModelFile(modelName: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelName)
        FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->
            val fileChannel = inputStream.channel
            return fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )
        }
    }

    private fun loadLabelsFile(fileName: String): List<String> {
        return context.assets.open(fileName).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
    }

    private fun setupInterpreter() {
        val modelBuffer = loadModelFile("model_kentang.tflite")
        val options = Interpreter.Options().apply {
            setNumThreads(4)
        }
        interpreter = Interpreter(modelBuffer, options)

        val inputShape = interpreter?.getInputTensor(0)?.shape()
        if (inputShape != null && inputShape.size >= 3) {
            inputHeight = inputShape[1]
            inputWidth = inputShape[2]
        }

        labels = loadLabelsFile("labels.txt")
    }

    fun classify(bitmap: Bitmap): PredictionResult {
        val currentInterpreter = interpreter
            ?: throw IllegalStateException("Interpreter TFLite belum siap.")

        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, inputWidth, inputHeight, true)

        // Lapis 1: Validasi apakah gambar mengandung pigmen hijau daun (HSV Filter)
        val greenRatio = calculateGreenRatio(resizedBitmap)
        if (greenRatio < 0.12f) {
            return PredictionResult(
                label = "Objek Bukan Daun Kentang",
                confidence = 0f,
                allScoresText = String.format(
                    Locale.US,
                    "• Pigmen hijau daun terdeteksi: %.1f%% (Minimal 12.0%%)\n• Objek ditolak oleh filter pra-pemindaian.",
                    greenRatio * 100f
                ),
                advice = "• Pastikan objek yang difoto adalah helai daun kentang.\n" +
                        "• Hindari memotret tangan, wajah, tanah, atau benda non-tanaman.\n" +
                        "• Dekatkan kamera hingga daun mengisi sebagian besar bingkai.",
                isHealthy = false,
                isValidLeaf = false
            )
        }

        // Lapis 2: Jalankan inferensi model TFLite
        val inputBuffer = convertBitmapToByteBuffer(resizedBitmap)
        val numClasses = if (labels.isNotEmpty()) labels.size else 3
        val outputArray = Array(1) { FloatArray(numClasses) }

        currentInterpreter.run(inputBuffer, outputArray)

        val probabilities = outputArray[0]
        var maxIndex = 0
        var maxProb = -1f

        for (i in probabilities.indices) {
            if (probabilities[i] > maxProb) {
                maxProb = probabilities[i]
                maxIndex = i
            }
        }

        val confidencePercent = maxProb * 100f

        val scorePairs = probabilities.mapIndexed { index, prob ->
            val name = labels.getOrElse(index) { "Kelas #$index" }
            name to (prob * 100f)
        }

        val scoresBreakdown = scorePairs.joinToString("\n") { (name, percent) ->
            String.format(Locale.US, "• %s: %.1f%%", name, percent)
        }

        // Lapis 3: Ambang batas keyakinan minimum (75%)
        if (confidencePercent < 75.0f) {
            return PredictionResult(
                label = "Gambar Kurang Jelas / Tidak Dikenali",
                confidence = confidencePercent,
                allScoresText = scoresBreakdown,
                advice = "• Tingkat keyakinan model terlalu rendah untuk memastikan penyakit.\n" +
                        "• Ambil ulang foto dengan pencahayaan terang dan fokus tajam pada daun.",
                isHealthy = false,
                isValidLeaf = false,
                classScores = scorePairs
            )
        }

        val predictedLabel = if (maxIndex < labels.size) {
            labels[maxIndex]
        } else {
            "Kelas #$maxIndex"
        }

        return PredictionResult(
            label = predictedLabel,
            confidence = confidencePercent,
            allScoresText = scoresBreakdown,
            advice = getTreatmentAdvice(predictedLabel),
            isHealthy = predictedLabel.contains("healthy", ignoreCase = true) ||
                    predictedLabel.contains("sehat", ignoreCase = true),
            isValidLeaf = true,
            classScores = scorePairs
        )
    }

    /**
     * Menghitung rasio piksel hijau vegetasi menggunakan ruang warna HSV.
     * Hue daun hijau-kuning berada di rentang 35° - 165° dengan saturasi & kecerahan memadai.
     */
    private fun calculateGreenRatio(bitmap: Bitmap): Float {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var greenPixelCount = 0
        val hsv = FloatArray(3)

        for (pixel in pixels) {
            Color.colorToHSV(pixel, hsv)
            val hue = hsv[0]        // 0..360 derajat
            val saturation = hsv[1] // 0..1
            val value = hsv[2]      // 0..1

            if (hue in 35f..165f && saturation >= 0.18f && value >= 0.15f) {
                greenPixelCount++
            }
        }
        return greenPixelCount.toFloat() / pixels.size.toFloat()
    }

    private fun convertBitmapToByteBuffer(bitmap: Bitmap): ByteBuffer {
        val byteBuffer = ByteBuffer.allocateDirect(4 * inputHeight * inputWidth * 3)
        byteBuffer.order(ByteOrder.nativeOrder())

        val intValues = IntArray(inputWidth * inputHeight)
        bitmap.getPixels(intValues, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        var pixelIndex = 0
        for (y in 0 until inputHeight) {
            for (x in 0 until inputWidth) {
                val pixel = intValues[pixelIndex++]
                val r = ((pixel shr 16) and 0xFF) / 255.0f
                val g = ((pixel shr 8) and 0xFF) / 255.0f
                val b = (pixel and 0xFF) / 255.0f

                byteBuffer.putFloat(r)
                byteBuffer.putFloat(g)
                byteBuffer.putFloat(b)
            }
        }
        return byteBuffer
    }

    private fun getTreatmentAdvice(label: String): String {
        val lower = label.lowercase(Locale.ROOT)
        return when {
            lower.contains("early") || lower.contains("kering") -> {
                "• Pangkas dan musnahkan daun bagian bawah yang berbercak cokelat.\n" +
                        "• Hindari penyiraman dari atas daun pada sore/malam hari.\n" +
                        "• Semprot fungisida berbahan aktif Mancozeb atau Chlorothalonil sesuai dosis anjuran."
            }
            lower.contains("late") || lower.contains("busuk") -> {
                "• Segera isolasi atau cabut tanaman yang terinfeksi parah agar tidak menular cepat.\n" +
                        "• Perbaiki drainase lahan untuk mengurangi kelembapan berlebih.\n" +
                        "• Gunakan fungisida sistemik (seperti Metalaxyl atau Dimethomorph) secara berkala."
            }
            lower.contains("healthy") || lower.contains("sehat") -> {
                "• Kondisi daun kentang terpantau sehat.\n" +
                        "• Pertahankan pemupukan berimbang (NPK) dan pengairan teratur.\n" +
                        "• Lakukan pemantauan rutin terutama saat cuaca lembap atau hujan."
            }
            else -> {
                "• Pantau perkembangan bercak pada daun selama 2–3 hari ke depan.\n" +
                        "• Pastikan sirkulasi udara antar tanaman kentang cukup baik."
            }
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}