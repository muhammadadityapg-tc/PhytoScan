package com.phytoscan.kentang.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phytoscan.kentang.R
import com.phytoscan.kentang.data.ScanRecord
import com.phytoscan.kentang.databinding.ItemScanHistoryBinding
import java.io.File
import java.util.Locale

class HistoryAdapter(
    private var items: List<ScanRecord>,
    private val onItemClick: (ScanRecord) -> Unit,
    private val onDeleteClick: (ScanRecord) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    inner class HistoryViewHolder(val binding: ItemScanHistoryBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemScanHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val record = items[position]
        val context = holder.itemView.context

        holder.binding.tvItemLabel.text = record.label
        holder.binding.tvItemConfidence.text =
            String.format(Locale.US, "Keyakinan: %.1f%%", record.confidence)
        holder.binding.tvItemDate.text = record.timestamp

        // Pewarnaan badge status sesuai sehat vs sakit
        val isHealthy = record.label.contains("healthy", ignoreCase = true) ||
                record.label.contains("sehat", ignoreCase = true)
        if (isHealthy) {
            holder.binding.tvItemConfidence.setBackgroundColor(
                ContextCompat.getColor(context, R.color.status_healthy_bg)
            )
            holder.binding.tvItemConfidence.setTextColor(
                ContextCompat.getColor(context, R.color.status_healthy_text)
            )
        } else {
            holder.binding.tvItemConfidence.setBackgroundColor(
                ContextCompat.getColor(context, R.color.status_danger_bg)
            )
            holder.binding.tvItemConfidence.setTextColor(
                ContextCompat.getColor(context, R.color.status_danger_text)
            )
        }

        Glide.with(context)
            .load(File(record.imagePath))
            .placeholder(R.drawable.ic_scan_leaf)
            .into(holder.binding.ivItemLeaf)

        holder.itemView.setOnClickListener { onItemClick(record) }
        holder.binding.btnDeleteItem.setOnClickListener { onDeleteClick(record) }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<ScanRecord>) {
        items = newItems
        notifyDataSetChanged()
    }
}