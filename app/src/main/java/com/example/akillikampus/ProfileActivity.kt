package com.example.akillikampus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private lateinit var recyclerView: RecyclerView
    private lateinit var reportAdapter: ReportAdapter
    private lateinit var followedReportList: ArrayList<Report>

    private val listeners = ArrayList<ListenerRegistration>()
    private val CHANNEL_ID = "kampus_bildirim_v2"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // --- 1. İZİN İSTEME ---
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        createNotificationChannel()

        // --- EKRAN ELEMANLARI ---
        val tvName = findViewById<TextView>(R.id.tvProfileName)
        val tvEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val tvRole = findViewById<TextView>(R.id.tvProfileRole)
        val tvUnit = findViewById<TextView>(R.id.tvProfileUnit)
        val btnLogout = findViewById<Button>(R.id.btnLogoutProfile)

        // Bildirim Ayarları Butonu
        val btnNotificationSettings = findViewById<Button>(R.id.btnNotificationSettings)
        btnNotificationSettings.setOnClickListener {
            showNotificationSettingsDialog()
        }

        recyclerView = findViewById(R.id.recyclerViewFollowed)
        recyclerView.layoutManager = LinearLayoutManager(this)
        followedReportList = arrayListOf()

        reportAdapter = ReportAdapter(followedReportList)
        recyclerView.adapter = reportAdapter

        val userId = auth.currentUser?.uid
        if (userId != null) {
            // Kullanıcı Bilgileri
            firestore.collection("Users").document(userId).get()
                .addOnSuccessListener { document ->
                    if (document != null) {
                        tvName.text = document.getString("name") ?: "İsimsiz"
                        tvEmail.text = document.getString("email")
                        tvUnit.text = "Birim: ${document.getString("unit") ?: "Yok"}"
                        tvRole.text = "Rol: ${document.getString("role") ?: "User"}"
                    }
                }

            // NOT: Burada dinlemeyi başlatmıyoruz. onResume'da başlatacağız.
        }

        btnLogout.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }


    override fun onResume() {
        super.onResume()
        val userId = auth.currentUser?.uid
        if (userId != null) {
            // 1. Eski dinleyicileri temizle (Üst üste binmesin)
            listeners.forEach { it.remove() }
            listeners.clear()

            // 2. Listeyi sıfırla
            followedReportList.clear()
            reportAdapter.notifyDataSetChanged()

            // 3. Yeniden başlat
            startListeningFollowedReports(userId)
        }
    }

    // --- BİLDİRİM AYARLARI PENCERESİ ---
    private fun showNotificationSettingsDialog() {
        val categories = arrayOf("Sağlık", "Güvenlik", "Teknik Arıza", "Çevre", "Kayıp/Buluntu", "Diğer")
        val checkedItems = BooleanArray(categories.size)

        val prefs = getSharedPreferences("NotificationSettings", Context.MODE_PRIVATE)

        for (i in categories.indices) {
            checkedItems[i] = prefs.getBoolean("notify_${categories[i]}", true)
        }

        AlertDialog.Builder(this)
            .setTitle("Hangi Bildirimleri Almak İstersiniz?")
            .setMultiChoiceItems(categories, checkedItems) { _, which, isChecked ->
                val editor = prefs.edit()
                editor.putBoolean("notify_${categories[which]}", isChecked)
                editor.apply()
            }
            .setPositiveButton("TAMAM", null)
            .show()
    }

    private fun isNotificationEnabled(category: String): Boolean {
        val prefs = getSharedPreferences("NotificationSettings", Context.MODE_PRIVATE)
        return prefs.getBoolean("notify_$category", true)
    }

    private fun startListeningFollowedReports(userId: String) {
        firestore.collection("Users").document(userId).collection("FollowedReports")
            .get()
            .addOnSuccessListener { documents ->
                if (documents.isEmpty) return@addOnSuccessListener

                for (doc in documents) {
                    val reportId = doc.id
                    val registration = firestore.collection("Reports").document(reportId)
                        .addSnapshotListener { snapshot, e ->
                            if (e != null) return@addSnapshotListener

                            if (snapshot != null && snapshot.exists()) {
                                val updatedReport = snapshot.toObject(Report::class.java)
                                if (updatedReport != null) {
                                    updatedReport.docId = snapshot.id

                                    val index = followedReportList.indexOfFirst { it.docId == updatedReport.docId }

                                    if (index != -1) {
                                        // Zaten listede varsa güncelle
                                        val oldStatus = followedReportList[index].status

                                        followedReportList[index] = updatedReport
                                        reportAdapter.notifyItemChanged(index)

                                        // DURUM DEĞİŞTİ Mİ?
                                        if (oldStatus != updatedReport.status) {
                                            if (isNotificationEnabled(updatedReport.category)) {
                                                showNotification(
                                                    "Durum Güncellemesi 🔔",
                                                    "${updatedReport.subject}: Durum '${updatedReport.status}' oldu!"
                                                )
                                            }
                                        }

                                    } else {
                                        // --- DEĞİŞİKLİK BURADA ---
                                        // Listeye normal eklemek yerine (sona), 0. indexe (BAŞA) ekliyoruz.
                                        followedReportList.add(0, updatedReport)

                                        // Listenin en başına eklendiğini adaptöre bildiriyoruz (Animasyonlu gelir)
                                        reportAdapter.notifyItemInserted(0)

                                        // İstersen liste en başa kaysın diye şunu da açabilirsin:
                                        // recyclerView.scrollToPosition(0)
                                    }
                                }
                            }
                        }
                    listeners.add(registration)
                }
            }
    }

    private fun showNotification(title: String, message: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        try {
            val builder = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVibrate(longArrayOf(0, 500, 200, 500))
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(this)) {
                notify(System.currentTimeMillis().toInt(), builder.build())
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Akıllı Kampüs Bildirimleri", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
            }
            val notificationManager: NotificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onPause() {
        super.onPause()
        // Uygulama alta atılınca dinlemeyi durduruyoruz, geri gelince onResume tekrar başlatacak.
        listeners.forEach { it.remove() }
        listeners.clear()
    }

    override fun onDestroy() {
        super.onDestroy()
        listeners.forEach { it.remove() }
        listeners.clear()
    }
}