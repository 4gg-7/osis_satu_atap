package com.example.osis_satu_atap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.osis_satu_atap.databinding.ItemCandidateBinding
import java.io.File

class CandidateAdapter(
    private val onVoteClicked: (Candidate) -> Unit,
    private val onEditClicked: (Candidate) -> Unit,
    private val onDeleteClicked: (Candidate) -> Unit
) : ListAdapter<Candidate, CandidateAdapter.CandidateViewHolder>(DiffCallback()) {

    private var isAdminMode = false

    fun setAdminMode(enabled: Boolean) {
        isAdminMode = enabled
        notifyDataSetChanged()
    }

    inner class CandidateViewHolder(val binding: ItemCandidateBinding) : 
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CandidateViewHolder {
        val binding = ItemCandidateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        val displayMetrics = parent.context.resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val itemWidth = (screenWidth * 0.90).toInt()
        
        val layoutParams = binding.root.layoutParams
        layoutParams.width = itemWidth
        binding.root.layoutParams = layoutParams
        
        return CandidateViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CandidateViewHolder, position: Int) {
        val candidate = getItem(position)
        val context = holder.itemView.context
        
        with(holder.binding) {
            tvName.text = "${candidate.nameKetua} & ${candidate.nameWakil}"
            tvVision.text = context.getString(R.string.vision_prefix, candidate.vision)
            tvMission.text = context.getString(R.string.mission_prefix, candidate.mission)
            tvCandidateNumber.text = candidate.candidateNumber
            tvPaslonLabel.text = context.getString(R.string.candidate_number_label, candidate.candidateNumber)
            
            try {
                val color = Color.parseColor(candidate.backgroundColor)
                cvNumberBadge.setCardBackgroundColor(color)
                btnVote.setBackgroundColor(color)
            } catch (e: Exception) {
                cvNumberBadge.setCardBackgroundColor(context.getColor(R.color.primary))
                btnVote.setBackgroundColor(context.getColor(R.color.primary))
            }

            ivCandidateKetua.setImageResource(R.mipmap.ic_launcher)
            ivCandidateWakil.setImageResource(R.mipmap.ic_launcher)
            
            // Memuat foto dengan ukuran yang dibatasi (misal 800px) agar tidak OOM/Crash
            if (!candidate.imageUriKetua.isNullOrEmpty()) {
                val bitmap = loadSafeBitmap(candidate.imageUriKetua, 800, 800)
                if (bitmap != null) ivCandidateKetua.setImageBitmap(bitmap)
            }

            if (!candidate.imageUriWakil.isNullOrEmpty()) {
                val bitmap = loadSafeBitmap(candidate.imageUriWakil, 800, 800)
                if (bitmap != null) ivCandidateWakil.setImageBitmap(bitmap)
            }

            btnVote.setOnClickListener { onVoteClicked(candidate) }
            layoutAdminActions.visibility = if (isAdminMode) View.VISIBLE else View.GONE
            btnEdit.setOnClickListener { onEditClicked(candidate) }
            btnDelete.setOnClickListener { onDeleteClicked(candidate) }
        }
    }

    private fun loadSafeBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists()) return null

            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(path, options)

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(path, options)
        } catch (e: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    class DiffCallback : DiffUtil.ItemCallback<Candidate>() {
        override fun areItemsTheSame(oldItem: Candidate, newItem: Candidate) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Candidate, newItem: Candidate) = oldItem == newItem
    }
}
