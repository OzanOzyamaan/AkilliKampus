package com.example.akillikampus

import com.google.firebase.Timestamp

data class Report(
    var docId: String = "",
    var subject: String = "",
    var location: String = "",
    var description: String = "",
    var category: String = "",
    var status: String = "",
    var userId: String = "",
    var userEmail: String = "",
    var timestamp: Timestamp? = null,
    var latitude: Double = 0.0,
    var longitude: Double = 0.0
)