package com.example.akillikampus

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class DetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var mMap: GoogleMap

    private var reportLat: Double = 0.0
    private var reportLng: Double = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // --- EKRAN ELEMANLARI ---
        val tvSubject = findViewById<TextView>(R.id.tvDetailSubject)
        val tvCategory = findViewById<TextView>(R.id.tvDetailCategory)
        val tvLocation = findViewById<TextView>(R.id.tvDetailLocation)
        val tvDescription = findViewById<TextView>(R.id.tvDetailDescription)
        val tvStatus = findViewById<TextView>(R.id.tvDetailStatus)
        val btnFollow = findViewById<Button>(R.id.btnToggleFollow)

        // --- DÜZELTME BURADA ---
        // Artık içindeki LinearLayout'u değil, onu saran KART'ı (CardView) çağırıyoruz.
        // XML'de buna 'adminPanelCard' ismini vermiştik.
        val adminPanel = findViewById<View>(R.id.adminPanelCard)

        val btnInvestigating = findViewById<Button>(R.id.btnStatusInvestigating)
        val btnResolved = findViewById<Button>(R.id.btnStatusResolved)
        val btnEdit = findViewById<Button>(R.id.btnAdminEdit)
        val btnDelete = findViewById<Button>(R.id.btnAdminDelete)

        // --- VERİLERİ AL ---
        val docId = intent.getStringExtra("docId") ?: ""
        val currentSubject = intent.getStringExtra("subject") ?: ""
        val currentDescription = intent.getStringExtra("description") ?: ""
        val category = intent.getStringExtra("category")
        val location = intent.getStringExtra("location")
        val status = intent.getStringExtra("status")

        reportLat = intent.getDoubleExtra("lat", 0.0)
        reportLng = intent.getDoubleExtra("lng", 0.0)

        // --- MİNİ HARİTAYI BAŞLAT ---
        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapLite) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // --- EKRANA YAZDIR ---
        tvSubject.text = currentSubject
        tvCategory.text = "Kategori: $category"
        tvLocation.text = "Konum: $location"
        tvDescription.text = currentDescription
        tvStatus.text = "Durum: $status"

        // Durum Renkleri
        if (status == "Çözüldü") {
            tvStatus.setTextColor(Color.parseColor("#4CAF50")) // Yeşil
        } else if (status == "İnceleniyor") {
            tvStatus.setTextColor(Color.parseColor("#2196F3")) // Mavi
        } else {
            tvStatus.setTextColor(Color.parseColor("#FF9800")) // Turuncu
        }

        // --- TAKİP SİSTEMİ ---
        val currentUserId = auth.currentUser?.uid
        if (currentUserId != null && docId.isNotEmpty()) {
            val followRef = firestore.collection("Users").document(currentUserId)
                .collection("FollowedReports").document(docId)

            // Sayfa açılınca kontrol et: Takip ediyor mu?
            followRef.get().addOnSuccessListener { document ->
                if (document.exists()) {
                    // Zaten takip ediyor
                    btnFollow.text = "Takibi Bırak"
                    btnFollow.setBackgroundColor(Color.DKGRAY)
                } else {
                    // Takip etmiyor
                    btnFollow.text = "Takip Et"
                    btnFollow.setBackgroundColor(Color.parseColor("#6200EE"))
                }
            }

            // Butona basınca ne olsun?
            btnFollow.setOnClickListener {
                followRef.get().addOnSuccessListener { document ->
                    if (document.exists()) {
                        // Takibi Bırak (Sil)
                        followRef.delete().addOnSuccessListener {
                            Toast.makeText(this, "Takip bırakıldı.", Toast.LENGTH_SHORT).show()
                            btnFollow.text = "Takip Et"
                            btnFollow.setBackgroundColor(Color.parseColor("#6200EE"))
                        }
                    } else {
                        // Takip Et (Ekle)
                        val data = hashMapOf("timestamp" to com.google.firebase.Timestamp.now())
                        followRef.set(data).addOnSuccessListener {
                            Toast.makeText(this, "Takibe alındı!", Toast.LENGTH_SHORT).show()
                            btnFollow.text = "Takibi Bırak"
                            btnFollow.setBackgroundColor(Color.DKGRAY)
                        }
                    }
                }
            }
        }

        // --- ADMIN KONTROLÜ ---
        if (currentUserId != null) {
            firestore.collection("Users").document(currentUserId).get()
                .addOnSuccessListener { document ->
                    if (document != null && document.getString("role") == "Admin") {
                        // Admin ise paneli GÖRÜNÜR yap
                        adminPanel.visibility = View.VISIBLE
                    } else {
                        adminPanel.visibility = View.GONE
                    }
                }
        }

        // --- ADMIN İŞLEMLERİ ---
        btnInvestigating.setOnClickListener { updateStatus(docId, "İnceleniyor", tvStatus) }
        btnResolved.setOnClickListener { updateStatus(docId, "Çözüldü", tvStatus) }

        btnDelete.setOnClickListener {
            val alert = AlertDialog.Builder(this)
            alert.setTitle("Bildirimi Sil")
            alert.setMessage("Bu işlem geri alınamaz. Bildirim tamamen silinecek.")
            alert.setPositiveButton("SİL") { _, _ ->
                deleteReport(docId)
            }
            alert.setNegativeButton("İptal", null)
            alert.show()
        }

        btnEdit.setOnClickListener {
            val builder = AlertDialog.Builder(this)
            builder.setTitle("Bildirimi Düzenle")

            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.VERTICAL
            layout.setPadding(50, 40, 50, 10)

            val inputSub = EditText(this)
            inputSub.hint = "Konu Başlığı"
            inputSub.setText(tvSubject.text.toString())
            layout.addView(inputSub)

            val inputDesc = EditText(this)
            inputDesc.hint = "Açıklama"
            inputDesc.setText(tvDescription.text.toString())
            layout.addView(inputDesc)

            builder.setView(layout)
            builder.setPositiveButton("KAYDET") { _, _ ->
                val newSub = inputSub.text.toString()
                val newDesc = inputDesc.text.toString()

                firestore.collection("Reports").document(docId).update(
                    mapOf("subject" to newSub, "description" to newDesc)
                ).addOnSuccessListener {
                    tvSubject.text = newSub
                    tvDescription.text = newDesc
                    Toast.makeText(this, "Güncellendi!", Toast.LENGTH_SHORT).show()
                }
            }
            builder.setNegativeButton("İptal", null)
            builder.show()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isScrollGesturesEnabled = true
        mMap.uiSettings.isZoomGesturesEnabled = true
        mMap.uiSettings.isZoomControlsEnabled = true

        if (reportLat != 0.0 && reportLng != 0.0) {
            val pos = LatLng(reportLat, reportLng)
            mMap.addMarker(MarkerOptions().position(pos).title("Olay Yeri"))
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f))
        } else {
            val defaultLoc = LatLng(39.9033, 41.2292)
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLoc, 14f))
        }
    }

    private fun updateStatus(docId: String, newStatus: String, tvStatus: TextView) {
        firestore.collection("Reports").document(docId).update("status", newStatus)
            .addOnSuccessListener {
                tvStatus.text = "Durum: $newStatus"
                if (newStatus == "Çözüldü") {
                    tvStatus.setTextColor(Color.parseColor("#4CAF50"))
                } else if (newStatus == "İnceleniyor") {
                    tvStatus.setTextColor(Color.parseColor("#2196F3"))
                }
                Toast.makeText(this, "Durum güncellendi: $newStatus", Toast.LENGTH_SHORT).show()
            }
    }

    private fun deleteReport(docId: String) {
        firestore.collection("Reports").document(docId).delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Bildirim silindi.", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Hata oluştu!", Toast.LENGTH_SHORT).show()
            }
    }
}