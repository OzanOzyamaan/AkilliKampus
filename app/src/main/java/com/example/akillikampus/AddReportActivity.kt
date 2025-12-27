package com.example.akillikampus

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AddReportActivity : AppCompatActivity() {

    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    // Konum verilerini tutacak değişkenler
    private var selectedLatitude: Double = 0.0
    private var selectedLongitude: Double = 0.0
    private var isLocationSelected = false

    // Ekran Elemanları
    private lateinit var tvLocationStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_report)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        val etSubject = findViewById<TextInputEditText>(R.id.etSubject)
        val etDescription = findViewById<TextInputEditText>(R.id.etDescription)
        val spinnerCategory = findViewById<Spinner>(R.id.spinnerCategory)
        val btnSubmit = findViewById<Button>(R.id.btnSubmitReport)

        // Konum Elemanları
        val btnSelectLocation = findViewById<Button>(R.id.btnSelectLocation)
        tvLocationStatus = findViewById(R.id.tvLocationStatus)

        // Spinner (Kategori) Doldurma
        val categories = arrayOf("Sağlık", "Güvenlik", "Teknik Arıza", "Çevre", "Kayıp/Buluntu", "Diğer")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        spinnerCategory.adapter = adapter

        // --- KONUM SEÇİCİ ---
        // Haritadan dönen sonucu yakalayan mekanizma
        val locationLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                if (data != null) {
                    selectedLatitude = data.getDoubleExtra("lat", 0.0)
                    selectedLongitude = data.getDoubleExtra("lng", 0.0)
                    isLocationSelected = true

                    tvLocationStatus.text = "Konum Seçildi ✅"
                    tvLocationStatus.setTextColor(Color.parseColor("#4CAF50")) // Yeşil renk
                }
            }
        }

        // Harita butonuna tıklayınca
        btnSelectLocation.setOnClickListener {
            val intent = Intent(this, LocationPickerActivity::class.java)
            locationLauncher.launch(intent)
        }

        // --- GÖNDER BUTONU ---
        btnSubmit.setOnClickListener {
            val subject = etSubject.text.toString()
            val description = etDescription.text.toString()
            val category = spinnerCategory.selectedItem.toString()

            if (subject.isEmpty() || description.isEmpty()) {
                Toast.makeText(this, "Lütfen başlık ve açıklama girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Konum zorunluluğu (İsteğe bağlı, istersen kaldırabilirsin)
            if (!isLocationSelected) {
                Toast.makeText(this, "Lütfen haritadan bir konum seçin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val userId = auth.currentUser!!.uid
            // Kullanıcı adını da veritabanından çekip kaydedebiliriz ama şimdilik hızlıca email'i alalım
            val userEmail = auth.currentUser!!.email ?: ""

            // Veritabanına gidecek veri paketi
            val reportMap = hashMapOf(
                "userId" to userId,
                "userEmail" to userEmail,
                "subject" to subject,
                "description" to description,
                "category" to category,
                "status" to "Açık",
                "timestamp" to Timestamp.now(),
                "location" to "Haritada İşaretli Konum", // Yazı olarak

                // YENİ: Koordinatlar
                "latitude" to selectedLatitude,
                "longitude" to selectedLongitude
            )

            firestore.collection("Reports").add(reportMap)
                .addOnSuccessListener {
                    Toast.makeText(this, "Bildirim başarıyla gönderildi!", Toast.LENGTH_LONG).show()
                    finish() // Sayfayı kapat
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }
}