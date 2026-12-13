package com.phytoscan.kentang.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.phytoscan.kentang.R
import com.phytoscan.kentang.ai.PotatoClassifier
import com.phytoscan.kentang.ai.PredictionResult
import com.phytoscan.kentang.data.ScanDatabaseHelper
import com.phytoscan.kentang.data.ScanRecord
import com.phytoscan.kentang.databinding.BottomSheetResultBinding
import com.phytoscan.kentang.databinding.FragmentScannerBinding
import com.phytoscan.kentang.util.ImageFileHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

class ScannerFragment : Fragment() {

    private var _binding: FragmentScannerBinding? = null
    private val binding get() = _binding!!

    private lateinit var classifier: PotatoClassifier
    private lateinit var dbHelper: ScanDatabaseHelper

    private var selectedImageUri: Uri? = null
    private var pendingCameraUri: Uri? = null

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            Toast.makeText(
                requireContext(),
                "Izin kamera diperlukan untuk memotret daun.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            displaySelectedImage(pendingCameraUri!!)
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            displaySelectedImage(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScannerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        classifier = PotatoClassifier(requireContext())
        dbHelper = ScanDatabaseHelper(requireContext())

        binding.btnCamera.setOnClickListener {
            checkPermissionAndOpenCamera()
        }

        binding.btnPickFile.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        binding.btnAnalyze.setOnClickListener {
            val uri = selectedImageUri
            if (uri != null) {
                runLocalAnalysis(uri)
            }
        }
    }

    private fun checkPermissionAndOpenCamera() {
        val hasPermission = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            launchCamera()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCamera() {
        val (uri, _) = ImageFileHelper.createTempCameraUri(requireContext())
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    private fun displaySelectedImage(uri: Uri) {
        selectedImageUri = uri
        binding.layoutPlaceholder.visibility = View.GONE
        binding.ivLeafPreview.visibility = View.VISIBLE
        binding.btnAnalyze.isEnabled = true

        Glide.with(this)
            .load(uri)
            .into(binding.ivLeafPreview)
    }

    private fun runLocalAnalysis(imageUri: Uri) {
        binding.btnAnalyze.isEnabled = false
        binding.progressAnalyze.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val prediction = withContext(Dispatchers.IO) {
                    val savedFile = ImageFileHelper.saveUriToInternalStorage(requireContext(), imageUri)
                        ?: throw IllegalStateException("Gagal menyalin gambar ke penyimpanan lokal.")

                    val bitmap: Bitmap = ImageFileHelper.decodeCorrectlyOrientedBitmap(
                        requireContext(),
                        Uri.fromFile(savedFile)
                    ) ?: throw IllegalStateException("Gagal membaca format gambar.")

                    val result = classifier.classify(bitmap)

                    if (result.isValidLeaf) {
                        val record = ScanRecord(
                            imagePath = savedFile.absolutePath,
                            label = result.label,
                            confidence = result.confidence,
                            allScores = result.allScoresText,
                            advice = result.advice,
                            timestamp = ImageFileHelper.getCurrentFormattedTime()
                        )
                        dbHelper.insertScan(record)
                    } else {
                        if (savedFile.exists()) {
                            savedFile.delete()
                        }
                    }

                    result
                }

                showResultBottomSheet(prediction)
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    requireContext(),
                    "Terjadi kesalahan analisis: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.progressAnalyze.visibility = View.GONE
                binding.btnAnalyze.isEnabled = true
            }
        }
    }

    private fun showResultBottomSheet(result: PredictionResult) {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetResultBinding.inflate(layoutInflater)
        val context = requireContext()

        sheetBinding.tvResultLabel.text = result.label

        when {
            !result.isValidLeaf -> {
                sheetBinding.tvResultConfidence.text = "Objek Tidak Valid"
                sheetBinding.tvResultConfidence.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.status_warning_bg)
                )
                sheetBinding.tvResultConfidence.setTextColor(
                    ContextCompat.getColor(context, R.color.status_warning_text)
                )
            }
            result.isHealthy -> {
                sheetBinding.tvResultConfidence.text =
                    String.format(Locale.US, "Akurasi AI: %.1f%%", result.confidence)
                sheetBinding.tvResultConfidence.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.status_healthy_bg)
                )
                sheetBinding.tvResultConfidence.setTextColor(
                    ContextCompat.getColor(context, R.color.status_healthy_text)
                )
            }
            else -> {
                sheetBinding.tvResultConfidence.text =
                    String.format(Locale.US, "Akurasi AI: %.1f%%", result.confidence)
                sheetBinding.tvResultConfidence.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.status_danger_bg)
                )
                sheetBinding.tvResultConfidence.setTextColor(
                    ContextCompat.getColor(context, R.color.status_danger_text)
                )
            }
        }

        // Tampilkan Horizontal Bar Chart jika skor tiap kelas tersedia
        if (result.classScores.isNotEmpty()) {
            sheetBinding.tvAllScores.visibility = View.GONE
            sheetBinding.layoutProbabilityBars.visibility = View.VISIBLE
            sheetBinding.tvBarLegend.visibility = View.VISIBLE
            renderProbabilityBars(sheetBinding, result.classScores)
        } else {
            sheetBinding.layoutProbabilityBars.visibility = View.GONE
            sheetBinding.tvBarLegend.visibility = View.GONE
            sheetBinding.tvAllScores.visibility = View.VISIBLE
            sheetBinding.tvAllScores.text = result.allScoresText
        }

        sheetBinding.tvResultAdvice.text = result.advice

        sheetBinding.btnCloseResult.setOnClickListener {
            dialog.dismiss()
        }

        dialog.setContentView(sheetBinding.root)
        dialog.show()
    }

    private fun renderProbabilityBars(
        sheetBinding: BottomSheetResultBinding,
        scores: List<Pair<String, Float>>
    ) {
        val context = requireContext()
        val container = sheetBinding.layoutProbabilityBars
        container.removeAllViews()

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).roundToInt()

        // Urutkan dari persentase tertinggi ke terendah agar mudah dibandingkan
        val sortedScores = scores.sortedByDescending { it.second }

        sortedScores.forEachIndexed { index, (className, percent) ->
            val lowerName = className.lowercase(Locale.ROOT)
            val barColor = when {
                lowerName.contains("healthy") || lowerName.contains("sehat") ->
                    ContextCompat.getColor(context, R.color.status_healthy_text)
                lowerName.contains("early") || lowerName.contains("kering") ->
                    ContextCompat.getColor(context, R.color.status_warning_text)
                lowerName.contains("late") || lowerName.contains("busuk") ->
                    ContextCompat.getColor(context, R.color.status_danger_text)
                else ->
                    ContextCompat.getColor(context, R.color.emerald_primary)
            }

            val itemWrapper = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = dp(10)
                }
            }

            // Baris atas: Nama penyakit di kiri, angka persentase di kanan
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val tvLabel = TextView(context).apply {
                text = className
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                setTypeface(null, if (index == 0) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            val tvPercent = TextView(context).apply {
                text = String.format(Locale.US, "%.1f%%", percent)
                textSize = 13f
                setTextColor(barColor)
                setTypeface(null, Typeface.BOLD)
            }

            headerRow.addView(tvLabel)
            headerRow.addView(tvPercent)

            // Baris bawah: Horizontal Bar Level
            val progressBar = LinearProgressIndicator(context).apply {
                max = 100
                progress = percent.roundToInt().coerceIn(0, 100)
                trackThickness = dp(10)
                trackCornerRadius = dp(6)
                trackColor = ContextCompat.getColor(context, R.color.stroke_subtle)
                setIndicatorColor(barColor)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(5)
                }
            }

            itemWrapper.addView(headerRow)
            itemWrapper.addView(progressBar)
            container.addView(itemWrapper)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        classifier.close()
        _binding = null
    }
}