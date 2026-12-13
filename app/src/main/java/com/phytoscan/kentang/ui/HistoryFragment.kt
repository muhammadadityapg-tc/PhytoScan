package com.phytoscan.kentang.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.phytoscan.kentang.data.ScanDatabaseHelper
import com.phytoscan.kentang.data.ScanRecord
import com.phytoscan.kentang.databinding.BottomSheetResultBinding
import com.phytoscan.kentang.databinding.FragmentHistoryBinding
import java.util.Locale

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var dbHelper: ScanDatabaseHelper
    private lateinit var adapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dbHelper = ScanDatabaseHelper(requireContext())
        adapter = HistoryAdapter(
            items = emptyList(),
            onItemClick = { record -> showDetailSheet(record) },
            onDeleteClick = { record -> confirmDeleteSingle(record) }
        )

        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = adapter

        binding.btnClearAllHistory.setOnClickListener {
            confirmClearAll()
        }

        loadHistory()
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        val records = dbHelper.getAllScans()
        adapter.updateData(records)

        binding.tvHistorySummary.text = "${records.size} pemindaian tersimpan di perangkat"
        if (records.isEmpty()) {
            binding.rvHistory.visibility = View.GONE
            binding.layoutEmptyHistory.visibility = View.VISIBLE
            binding.btnClearAllHistory.visibility = View.GONE
        } else {
            binding.rvHistory.visibility = View.VISIBLE
            binding.layoutEmptyHistory.visibility = View.GONE
            binding.btnClearAllHistory.visibility = View.VISIBLE
        }
    }

    private fun showDetailSheet(record: ScanRecord) {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetResultBinding.inflate(layoutInflater)

        sheetBinding.tvResultLabel.text = record.label
        sheetBinding.tvResultConfidence.text =
            String.format(Locale.US, "Akurasi AI: %.1f%%", record.confidence)
        sheetBinding.tvAllScores.text = record.allScores
        sheetBinding.tvResultAdvice.text = record.advice
        sheetBinding.btnCloseResult.setOnClickListener { dialog.dismiss() }

        dialog.setContentView(sheetBinding.root)
        dialog.show()
    }

    private fun confirmDeleteSingle(record: ScanRecord) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Riwayat")
            .setMessage("Hapus hasil deteksi \"${record.label}\" dari perangkat?")
            .setPositiveButton("Hapus") { _, _ ->
                dbHelper.deleteScan(record)
                loadHistory()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun confirmClearAll() {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Semua Riwayat")
            .setMessage("Seluruh foto dan catatan riwayat pemindaian lokal akan dihapus permanen. Lanjutkan?")
            .setPositiveButton("Hapus Semua") { _, _ ->
                dbHelper.clearAllScans()
                loadHistory()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}