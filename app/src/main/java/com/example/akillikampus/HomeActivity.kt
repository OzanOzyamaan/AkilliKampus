package com.example.akillikampus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var reportAdapter: ReportAdapter
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var fullReportList: ArrayList<Report>
    private lateinit var displayReportList: ArrayList<Report>

    // Filtreleme için kullanılacak listeler ve değişkenler
    private val myFollowedIds = ArrayList<String>()
    private var adminUnit: String? = null

    private lateinit var fabEmergency: FloatingActionButton
    private lateinit var btnFilterMyUnit: Button

    private val CHANNEL_ID = "kampus_bildirim_v2"
    private val listeners = ArrayList<ListenerRegistration>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        // 1. İZİN İSTEME
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        createNotificationChannel()

        // 2. Tanımlamalar
        recyclerView = findViewById(R.id.recyclerViewReports)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.setHasFixedSize(true)

        fabEmergency = findViewById(R.id.fabEmergency)
        btnFilterMyUnit = findViewById(R.id.btnFilterMyUnit)

        fullReportList = arrayListOf()
        displayReportList = arrayListOf()

        reportAdapter = ReportAdapter(displayReportList)
        recyclerView.adapter = reportAdapter

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // 3. Verileri Getir
        getDataFromFirestore()

        // 4. Roller, Birimler ve Acil Durum
        checkUserRoleAndUnit()
        listenForEmergencyAlerts()

        // 5. Arama
        val searchView = findViewById<SearchView>(R.id.searchView)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean { return false }
            override fun onQueryTextChange(newText: String?): Boolean {
                filterList(newText ?: "")
                return true
            }
        })

        // 6. FİLTRE BUTONLARI
        findViewById<Button>(R.id.btnFilterStatusOpen).setOnClickListener { filterByCustom("STATUS", "Açık") }
        findViewById<Button>(R.id.btnFilterFollowed).setOnClickListener { filterByCustom("FOLLOWED", "") }
        btnFilterMyUnit.setOnClickListener { filterByCustom("UNIT", adminUnit ?: "") }

        findViewById<Button>(R.id.btnFilterAll).setOnClickListener { filterByCustom("ALL", "") }
        findViewById<Button>(R.id.btnFilterHealth).setOnClickListener { filterByCustom("CATEGORY", "Sağlık") }
        findViewById<Button>(R.id.btnFilterSecurity).setOnClickListener { filterByCustom("CATEGORY", "Güvenlik") }
        findViewById<Button>(R.id.btnFilterRepair).setOnClickListener { filterByCustom("CATEGORY", "Teknik Arıza") }
        findViewById<Button>(R.id.btnFilterEnvironment).setOnClickListener { filterByCustom("CATEGORY", "Çevre") }
        findViewById<Button>(R.id.btnFilterLostFound).setOnClickListener { filterByCustom("CATEGORY", "Kayıp/Buluntu") }
        findViewById<Button>(R.id.btnFilterOther).setOnClickListener { filterByCustom("CATEGORY", "Diğer") }

        // Navigasyon
        findViewById<Button>(R.id.btnProfile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
        findViewById<FloatingActionButton>(R.id.fabOpenMap).setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java))
        }
        findViewById<FloatingActionButton>(R.id.fabAddReport).setOnClickListener {
            startActivity(Intent(this, AddReportActivity::class.java))
        }
        fabEmergency.setOnClickListener {
            showEmergencyDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        val userId = auth.currentUser?.uid
        if (userId != null) {
            // Önceki dinleyicileri temizle ki üst üste binmesin
            listeners.forEach { it.remove() }
            listeners.clear()
            // Takip listesini ve bildirim dinleyicilerini yeniden başlat
            listenForFollowedReportsChanges(userId)
        }
    }

    // --- TEK MERKEZLİ FİLTRELEME ---
    private fun filterByCustom(type: String, value: String) {
        displayReportList.clear()

        when (type) {
            "ALL" -> displayReportList.addAll(fullReportList)
            "CATEGORY" -> {
                for (item in fullReportList) {
                    if (item.category == value) displayReportList.add(item)
                }
            }
            "STATUS" -> {
                for (item in fullReportList) {
                    if (item.status == value) displayReportList.add(item)
                }
            }
            "FOLLOWED" -> {
                for (item in fullReportList) {
                    if (myFollowedIds.contains(item.docId)) displayReportList.add(item)
                }
            }
            "UNIT" -> {
                for (item in fullReportList) {
                    if (item.category == value) displayReportList.add(item)
                }
            }
        }
        reportAdapter.notifyDataSetChanged()

        if (displayReportList.isEmpty()) {
            Toast.makeText(this, "Bu kriterde bildirim bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    // --- TAKİP BİLDİRİM SİSTEMİ (FIX: category çekme işlemi eklendi) ---
    private fun listenForFollowedReportsChanges(userId: String) {
        val sharedPreferences = getSharedPreferences("TrackedReportsPref", Context.MODE_PRIVATE)
        myFollowedIds.clear()

        firestore.collection("Users").document(userId).collection("FollowedReports")
            .get().addOnSuccessListener { documents ->
                if (documents.isEmpty) return@addOnSuccessListener
                for (doc in documents) {
                    val reportId = doc.id
                    myFollowedIds.add(reportId)

                    val registration = firestore.collection("Reports").document(reportId)
                        .addSnapshotListener { snapshot, e ->
                            if (e != null) return@addSnapshotListener
                            if (snapshot != null && snapshot.exists()) {
                                // GÜNCEL VERİLERİ ÇEK
                                val currentStatus = snapshot.getString("status") ?: ""
                                val category = snapshot.getString("category") ?: "Diğer" // Kategori burada
                                val title = snapshot.getString("subject") ?: "Bildirim"
                                val docId = snapshot.id

                                val savedStatus = sharedPreferences.getString(docId, null)

                                if (savedStatus != null) {
                                    // Hafızadaki durum ile şu anki durumu kıyasla
                                    if (savedStatus != currentStatus) {
                                        // 1. Kategori kontrolü: Kullanıcı bu kategoriyi engellemiş mi?
                                        if (isNotificationEnabled(category)) {
                                            // 2. Engellememişse BİLDİRİM GÖNDER
                                            showNotification("Durum Güncellemesi", "$title: Durum '$currentStatus' oldu!")
                                        }
                                        // 3. Yeni durumu hafızaya kaydet
                                        sharedPreferences.edit().putString(docId, currentStatus).apply()
                                    }
                                } else {
                                    // İlk kez gördük, sadece kaydet
                                    sharedPreferences.edit().putString(docId, currentStatus).apply()
                                }
                            }
                        }
                    listeners.add(registration)
                }
            }
    }

    // Yardımcı: Bildirim ayarını kontrol et
    private fun isNotificationEnabled(category: String): Boolean {
        val prefs = getSharedPreferences("NotificationSettings", Context.MODE_PRIVATE)
        return prefs.getBoolean("notify_$category", true)
    }

    private fun checkUserRoleAndUnit() {
        val userId = auth.currentUser?.uid
        if (userId != null) {
            firestore.collection("Users").document(userId).get().addOnSuccessListener { document ->
                if (document.exists()) {
                    val role = document.getString("role")
                    val unit = document.getString("unit")

                    if (role == "Admin") {
                        fabEmergency.visibility = View.VISIBLE
                        if (!unit.isNullOrEmpty()) {
                            adminUnit = unit
                            btnFilterMyUnit.visibility = View.VISIBLE
                            btnFilterMyUnit.text = "$unit Bildirimleri"
                        }
                    } else {
                        fabEmergency.visibility = View.GONE
                        btnFilterMyUnit.visibility = View.GONE
                    }
                }
            }
        }
    }

    private fun showNotification(title: String, message: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        try {
            val builder = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title).setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVibrate(longArrayOf(0, 500, 200, 500)).setAutoCancel(true)
            with(NotificationManagerCompat.from(this)) { notify(System.currentTimeMillis().toInt(), builder.build()) }
        } catch (e: Exception) { }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Akıllı Kampüs", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun showEmergencyDialog() {
        val input = EditText(this)
        input.hint = "Acil durum mesajı..."
        AlertDialog.Builder(this).setTitle("⚠️ ACİL DUYURU").setView(input)
            .setPositiveButton("YAYINLA") { _, _ -> if (input.text.isNotEmpty()) sendEmergencyAlert(input.text.toString()) }
            .setNegativeButton("İptal", null).show()
    }

    private fun sendEmergencyAlert(message: String) {
        val alertMap = hashMapOf("message" to message, "sender" to "Admin", "timestamp" to com.google.firebase.Timestamp.now())
        firestore.collection("Announcements").add(alertMap)
            .addOnSuccessListener { Toast.makeText(this, "Yayınlandı!", Toast.LENGTH_SHORT).show() }
    }

    private fun listenForEmergencyAlerts() {
        firestore.collection("Announcements").orderBy("timestamp", Query.Direction.DESCENDING).limit(1)
            .addSnapshotListener { snapshots, e ->
                if (e == null && snapshots != null && !snapshots.isEmpty) {
                    for (change in snapshots.documentChanges) {
                        if (change.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                            val msg = change.document.getString("message")
                            val time = change.document.getTimestamp("timestamp")?.seconds ?: 0
                            if (com.google.firebase.Timestamp.now().seconds - time < 60) showRedAlert(msg ?: "")
                        }
                    }
                }
            }
    }

    private fun showRedAlert(message: String) {
        try {
            val builder = AlertDialog.Builder(this)
            builder.setTitle("🚨 ACİL DURUM 🚨")
            builder.setMessage(message)
            builder.setIcon(android.R.drawable.ic_dialog_alert)
            builder.setCancelable(false)
            builder.setPositiveButton("ANLAŞILDI") { dialog, _ ->
                dialog.dismiss()
            }
            val dialog = builder.create()
            dialog.show()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(android.graphics.Color.RED)
        } catch (e: Exception) {
            Toast.makeText(this, "ACİL DURUM: $message", Toast.LENGTH_LONG).show()
        }
    }

    private fun filterList(query: String) {
        val searchText = query.lowercase(Locale.getDefault())
        displayReportList.clear()
        if (searchText.isEmpty()) displayReportList.addAll(fullReportList)
        else {
            for (item in fullReportList) {
                if (item.subject.lowercase().contains(searchText) || item.description.lowercase().contains(searchText)) {
                    displayReportList.add(item)
                }
            }
        }
        reportAdapter.notifyDataSetChanged()
    }

    private fun getDataFromFirestore() {
        firestore.collection("Reports").orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { value, error ->
                if (error == null && value != null) {
                    fullReportList.clear()
                    displayReportList.clear()
                    for (doc in value) {
                        val report = doc.toObject(Report::class.java)
                        report.docId = doc.id
                        fullReportList.add(report)
                    }
                    displayReportList.addAll(fullReportList)
                    reportAdapter.notifyDataSetChanged()
                }
            }
    }

    override fun onPause() {
        super.onPause()

    }

    override fun onDestroy() {
        super.onDestroy()

        listeners.forEach { it.remove() }
        listeners.clear()
    }
}