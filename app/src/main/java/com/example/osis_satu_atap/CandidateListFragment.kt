package com.example.osis_satu_atap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.RadioButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import com.example.osis_satu_atap.databinding.DialogAddCandidateBinding
import com.example.osis_satu_atap.databinding.DialogResultsChartsBinding
import com.example.osis_satu_atap.databinding.FragmentCandidateListBinding
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream

class CandidateListFragment : Fragment() {
    private var _binding: FragmentCandidateListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: CandidateAdapter
    private var candidateList = mutableListOf<Candidate>()
    private var isAdminMode = false

    private var currentDialogBinding: DialogAddCandidateBinding? = null
    private var tempKetuaPath = ""
    private var tempWakilPath = ""
    private var isPickingKetua = true

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { handleImageSelected(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCandidateListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadData()
        setupRecyclerView()
        setupAdminButton()
    }

    private fun loadData() {
        try {
            val sharedPref = requireContext().getSharedPreferences("osis_pref", Context.MODE_PRIVATE)
            val json = sharedPref.getString("candidate_list", null)
            if (json != null) {
                val type = object : TypeToken<MutableList<Candidate>>() {}.type
                candidateList = Gson().fromJson(json, type)
            }
        } catch (e: Exception) {
            candidateList = mutableListOf()
        }
    }

    private fun saveData() {
        try {
            val sharedPref = requireContext().getSharedPreferences("osis_pref", Context.MODE_PRIVATE)
            val json = Gson().toJson(candidateList)
            sharedPref.edit().putString("candidate_list", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupRecyclerView() {
        adapter = CandidateAdapter(
            onVoteClicked = { candidate -> showVoteConfirmation(candidate) },
            onEditClicked = { candidate -> showAddEditCandidateDialog(candidate) },
            onDeleteClicked = { candidate -> showDeleteConfirmation(candidate) }
        )
        binding.rvCandidates.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvCandidates.adapter = adapter
        PagerSnapHelper().attachToRecyclerView(binding.rvCandidates)
        updateSortedList()
        updateAdminView()
    }

    private fun setupAdminButton() {
        binding.btnAdminLogin.setOnClickListener { showAdminLoginDialog() }
        binding.btnAdminLogout.setOnClickListener {
            isAdminMode = false
            updateAdminView()
            Toast.makeText(context, "Logout Admin Berhasil", Toast.LENGTH_SHORT).show()
        }
        binding.fabAddCandidate.setOnClickListener { showAddEditCandidateDialog() }
        binding.btnViewResults.setOnClickListener { showResultsDialog() }
    }

    private fun showAdminLoginDialog() {
        val input = EditText(requireContext())
        input.hint = "Masukkan Kata Sandi"
        // Mengaktifkan sensor password (titik-titik) agar rahasia
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Akses Admin")
            // Kalimat diubah menjadi formal tanpa membocorkan sandi di layar
            .setMessage("Silakan masukkan kata sandi admin untuk melanjutkan.")
            .setView(input)
            .setPositiveButton("Login") { _, _ ->
                // Kata sandi baru yang dirahasiakan: admin123
                if (input.text.toString() == "admin123") {
                    isAdminMode = true
                    updateAdminView()
                    Toast.makeText(context, "Mode Admin Aktif", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Password Salah!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateAdminView() {
        adapter.setAdminMode(isAdminMode)
        binding.fabAddCandidate.visibility = if (isAdminMode) View.VISIBLE else View.GONE
        binding.btnViewResults.visibility = if (isAdminMode) View.VISIBLE else View.GONE
        binding.btnAdminLogin.visibility = if (isAdminMode) View.GONE else View.VISIBLE
        binding.btnAdminLogout.visibility = if (isAdminMode) View.VISIBLE else View.GONE
    }

    private fun showAddEditCandidateDialog(candidate: Candidate? = null) {
        val dialogBinding = DialogAddCandidateBinding.inflate(layoutInflater)
        currentDialogBinding = dialogBinding
        
        var selectedColor = candidate?.backgroundColor ?: "#003366"
        tempKetuaPath = candidate?.imageUriKetua ?: ""
        tempWakilPath = candidate?.imageUriWakil ?: ""

        if (candidate != null) {
            dialogBinding.etCandidateNumber.setText(candidate.candidateNumber)
            dialogBinding.etNameKetua.setText(candidate.nameKetua)
            dialogBinding.etNameWakil.setText(candidate.nameWakil)
            dialogBinding.etVision.setText(candidate.vision)
            dialogBinding.etMission.setText(candidate.mission)
            
            if (tempKetuaPath.isNotEmpty()) {
                loadSafeBitmap(tempKetuaPath, 300, 300)?.let { dialogBinding.ivPhotoKetua.setImageBitmap(it) }
            }
            if (tempWakilPath.isNotEmpty()) {
                loadSafeBitmap(tempWakilPath, 300, 300)?.let { dialogBinding.ivPhotoWakil.setImageBitmap(it) }
            }
        }

        val openGallery = {
            pickImageLauncher.launch("image/*")
        }

        dialogBinding.btnSelectPhotoKetua.setOnClickListener { isPickingKetua = true; openGallery() }
        dialogBinding.ivPhotoKetua.setOnClickListener { isPickingKetua = true; openGallery() }
        dialogBinding.btnSelectPhotoWakil.setOnClickListener { isPickingKetua = false; openGallery() }
        dialogBinding.ivPhotoWakil.setOnClickListener { isPickingKetua = false; openGallery() }

        dialogBinding.rgColors.setOnCheckedChangeListener { group, checkedId ->
            val rb = group.findViewById<RadioButton>(checkedId)
            if (rb != null && rb.tag != null) {
                selectedColor = rb.tag.toString()
            }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (candidate == null) "Tambah Paslon" else "Edit Paslon")
            .setView(dialogBinding.root)
            .setPositiveButton("Simpan") { _, _ ->
                val num = dialogBinding.etCandidateNumber.text.toString()
                if (num.isEmpty()) {
                    Toast.makeText(context, "Nomor urut harus diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val newCandidate = Candidate(
                    id = candidate?.id ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
                    nameKetua = dialogBinding.etNameKetua.text.toString(),
                    nameWakil = dialogBinding.etNameWakil.text.toString(),
                    vision = dialogBinding.etVision.text.toString(),
                    mission = dialogBinding.etMission.text.toString(),
                    candidateNumber = num,
                    backgroundColor = selectedColor,
                    imageUriKetua = tempKetuaPath,
                    imageUriWakil = tempWakilPath,
                    voteCount = candidate?.voteCount ?: 0
                )

                if (candidate == null) candidateList.add(newCandidate)
                else {
                    val idx = candidateList.indexOfFirst { it.id == candidate.id }
                    if (idx != -1) candidateList[idx] = newCandidate
                }
                saveData()
                updateSortedList()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun handleImageSelected(uri: Uri) {
        try {
            val path = saveImageToInternalStorage(uri)
            if (path.isNotEmpty()) {
                val bitmap = loadSafeBitmap(path, 300, 300)
                if (isPickingKetua) {
                    tempKetuaPath = path
                    currentDialogBinding?.ivPhotoKetua?.setImageBitmap(bitmap)
                } else {
                    tempWakilPath = path
                    currentDialogBinding?.ivPhotoWakil?.setImageBitmap(bitmap)
                }
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal memproses gambar", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveImageToInternalStorage(uri: Uri): String {
        return try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            val file = File(requireContext().filesDir, "img_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.use { input -> outputStream.use { output -> input.copyTo(output) } }
            file.absolutePath
        } catch (e: Exception) { "" }
    }

    private fun loadSafeBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(path, options)
        } catch (e: Exception) { null }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun showDeleteConfirmation(candidate: Candidate) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Paslon")
            .setMessage("Apakah Anda yakin ingin menghapus Paslon ${candidate.candidateNumber}?")
            .setPositiveButton("Hapus") { _, _ ->
                candidateList.removeIf { it.id == candidate.id }
                saveData()
                updateSortedList()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showVoteConfirmation(candidate: Candidate) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Konfirmasi Pilihan")
            .setMessage("Anda yakin memilih Paslon ${candidate.candidateNumber}?")
            .setPositiveButton("Ya, Pilih") { _, _ ->
                val index = candidateList.indexOfFirst { it.id == candidate.id }
                if (index != -1) {
                    // Update perolehan suara
                    candidateList[index] = candidateList[index].copy(voteCount = candidateList[index].voteCount + 1)
                    saveData()
                    updateSortedList()

                    // 1. Mainkan suara konfirmasi dari file mp3.wav (res/raw/mp3.wav)
                    playConfirmationSound()

                    // 2. Tampilkan dialog sukses (mencegah double vote & golput)
                    showVoteSuccessFeedback()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun playConfirmationSound() {
        try {
            val mediaPlayer = MediaPlayer.create(requireContext(), R.raw.mp3)
            mediaPlayer?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showVoteSuccessFeedback() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Suara Berhasil Masuk!")
            .setMessage("Terima kasih telah menggunakan hak pilih Anda.\n\nSilakan panggil pemilih berikutnya.")
            .setCancelable(false) // Tidak bisa ditutup manual untuk mencegah double vote instan
            .show()
            
        // Menutup dialog otomatis setelah 3 detik sebagai jeda antar pemilih
        binding.root.postDelayed({
            if (isAdded && dialog.isShowing) {
                dialog.dismiss()
            }
        }, 3000)
    }

    private fun updateSortedList() {
        adapter.submitList(candidateList.sortedBy { it.candidateNumber }.toList())
    }

    private fun showResultsDialog() {
        val dialogBinding = DialogResultsChartsBinding.inflate(layoutInflater)
        val totalVotesOverall = candidateList.sumOf { it.voteCount }
        dialogBinding.tvTotalVotesOverall.text = "$totalVotesOverall Suara"

        val sortedByVotes = candidateList.filter { it.voteCount > 0 }.sortedByDescending { it.voteCount }
        if (sortedByVotes.isNotEmpty()) {
            val p1 = sortedByVotes[0]
            dialogBinding.layoutRank1.visibility = View.VISIBLE
            dialogBinding.tvRank1Number.text = "Paslon ${p1.candidateNumber}\n(${p1.voteCount} Suara)"
            p1.imageUriKetua?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank1Ketua.setImageBitmap(b) } }
            p1.imageUriWakil?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank1Wakil.setImageBitmap(b) } }

            if (sortedByVotes.size > 1) {
                val p2 = sortedByVotes[1]
                dialogBinding.layoutRank2.visibility = View.VISIBLE
                dialogBinding.tvRank2Number.text = "Paslon ${p2.candidateNumber}\n(${p2.voteCount} Suara)"
                p2.imageUriKetua?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank2Ketua.setImageBitmap(b) } }
                p2.imageUriWakil?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank2Wakil.setImageBitmap(b) } }
            }
            if (sortedByVotes.size > 2) {
                val p3 = sortedByVotes[2]
                dialogBinding.layoutRank3.visibility = View.VISIBLE
                dialogBinding.tvRank3Number.text = "Paslon ${p3.candidateNumber}\n(${p3.voteCount} Suara)"
                p3.imageUriKetua?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank3Ketua.setImageBitmap(b) } }
                p3.imageUriWakil?.let { if (it.isNotEmpty()) loadSafeBitmap(it, 200, 200)?.let { b -> dialogBinding.ivRank3Wakil.setImageBitmap(b) } }
            }
        }

        val tallyStringBuilder = StringBuilder()
        if (candidateList.isEmpty()) {
            tallyStringBuilder.append("Belum ada data paslon.")
        } else {
            candidateList.sortedBy { it.candidateNumber }.forEach { candidate ->
                val nomor = candidate.candidateNumber.ifEmpty { "--" }
                val nama = candidate.nameKetua.ifEmpty { "Paslon" }
                val count = candidate.voteCount
                val marks = if (count > 0) "||||/ ".repeat(count / 5) + "|".repeat(count % 5) else "(Belum ada suara)"
                tallyStringBuilder.append("PASLON NO. $nomor ($nama)\nTurus : $marks\nTOTAL : $count SUARA\n----------------------------------\n\n")
            }
        }
        dialogBinding.tvTallyResults.text = tallyStringBuilder.toString().trim()
        dialogBinding.tvTallyResults.setTextColor(Color.parseColor("#1A1C1E"))

        val chartOptions = arrayOf("Perolehan Suara (Turus)", "Pie Chart", "Bar Chart", "Line Chart")
        val spinnerAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, chartOptions)
        dialogBinding.spinnerViewType.setAdapter(spinnerAdapter)
        dialogBinding.spinnerViewType.setOnItemClickListener { _, _, position, _ ->
            dialogBinding.cardTally.visibility = View.GONE
            dialogBinding.cardPie.visibility = View.GONE
            dialogBinding.cardBar.visibility = View.GONE
            dialogBinding.cardLine.visibility = View.GONE
            when (chartOptions[position]) {
                "Pie Chart" -> { dialogBinding.cardPie.visibility = View.VISIBLE; setupPieChart(dialogBinding.pieChart) }
                "Bar Chart" -> { dialogBinding.cardBar.visibility = View.VISIBLE; setupBarChart(dialogBinding.barChart) }
                "Line Chart" -> { dialogBinding.cardLine.visibility = View.VISIBLE; setupLineChart(dialogBinding.lineChart) }
                else -> { dialogBinding.cardTally.visibility = View.VISIBLE }
            }
        }

        val dialog = AlertDialog.Builder(requireContext(), android.R.style.Theme_Material_Light_NoActionBar_Fullscreen)
            .setView(dialogBinding.root)
            .create()
        dialogBinding.btnClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun setupPieChart(pieChart: com.github.mikephil.charting.charts.PieChart) {
        val entries = candidateList.map { PieEntry(it.voteCount.toFloat(), "Paslon ${it.candidateNumber}") }
        val dataSet = PieDataSet(entries, "Hasil Suara").apply {
            colors = listOf(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW, Color.CYAN)
            valueTextSize = 16f
            valueTextColor = Color.WHITE
            valueFormatter = PercentFormatter(pieChart)
        }
        pieChart.apply {
            data = PieData(dataSet)
            setUsePercentValues(true)
            description.isEnabled = false
            animateY(1400, Easing.EaseInOutQuad)
            invalidate()
        }
    }

    private fun setupBarChart(barChart: com.github.mikephil.charting.charts.BarChart) {
        val entries = candidateList.mapIndexed { index, c -> BarEntry(index.toFloat(), c.voteCount.toFloat()) }
        barChart.apply {
            data = BarData(BarDataSet(entries, "Hasil Suara").apply {
                color = Color.parseColor("#003366")
                valueTextSize = 12f
                valueTextColor = Color.BLACK
            })
            xAxis.valueFormatter = IndexAxisValueFormatter(candidateList.map { it.candidateNumber })
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.granularity = 1f
            xAxis.setDrawGridLines(false)
            axisLeft.axisMinimum = 0f
            axisRight.isEnabled = false
            description.isEnabled = false
            legend.isEnabled = false
            animateY(1000)
            invalidate()
        }
    }

    private fun setupLineChart(lineChart: com.github.mikephil.charting.charts.LineChart) {
        val entries = candidateList.mapIndexed { index, c -> Entry(index.toFloat(), c.voteCount.toFloat()) }
        lineChart.apply {
            data = LineData(LineDataSet(entries, "Tren Suara").apply {
                color = Color.RED
                setCircleColor(Color.RED)
                lineWidth = 3f
                valueTextSize = 12f
                mode = LineDataSet.Mode.CUBIC_BEZIER
                setDrawFilled(true)
                fillColor = Color.RED
                fillAlpha = 50
            })
            xAxis.valueFormatter = IndexAxisValueFormatter(candidateList.map { it.candidateNumber })
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.granularity = 1f
            axisLeft.axisMinimum = 0f
            axisRight.isEnabled = false
            description.isEnabled = false
            animateX(1000)
            invalidate()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        currentDialogBinding = null
    }
}
