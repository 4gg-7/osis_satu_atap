package com.example.osis_satu_atap

data class Candidate(
    val id: Int = 0,
    val candidateNumber: String = "",
    val nameKetua: String = "",
    val nameWakil: String = "",
    val vision: String = "",
    val mission: String = "",
    val voteCount: Int = 0,
    val imageUriKetua: String? = null,
    val imageUriWakil: String? = null,
    val backgroundColor: String = "#003366" // Default Biru Navy OSIS
)
