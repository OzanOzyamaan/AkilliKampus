package com.example.akillikampus

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    // Firebase araçlarını tanımlıyoruz
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // Firebase araçlarını başlatıyoruz
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // Ekrandaki elemanları buluyoruz
        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etEmail = findViewById<TextInputEditText>(R.id.etRegEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etRegPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvLoginLink = findViewById<TextView>(R.id.tvLoginLink)

        // YENİ: Spinner (Birim Seçici) Tanımlama
        val spinnerUnit = findViewById<Spinner>(R.id.spinnerUnit)

        // Spinner İçini Doldurma
        val units = arrayOf("Seçiniz...", "Mühendislik Fak.", "Tıp Fak.", "Eğitim Fak.", "Fen Edebiyat Fak.", "İdari Personel", "Öğrenci İşleri")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, units)
        spinnerUnit.adapter = adapter

        // "Kayıt Ol" butonuna tıklanınca ne olacak?
        btnRegister.setOnClickListener {
            val name = etName.text.toString()
            val email = etEmail.text.toString()
            val password = etPassword.text.toString()
            val unit = spinnerUnit.selectedItem.toString() // YENİ: Seçilen birimi al

            // 1. Boş alan kontrolü
            if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Lütfen tüm alanları doldurun!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // YENİ: Birim seçilmemişse uyarı ver
            if (unit == "Seçiniz...") {
                Toast.makeText(this, "Lütfen biriminizi seçin!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 2. Firebase'de Kullanıcı Oluşturma
            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener { authResult ->
                    // Kayıt başarılı oldu, şimdi kullanıcının ismini ve birimini Veritabanına kaydedelim
                    val userId = authResult.user!!.uid
                    val userMap = hashMapOf(
                        "userId" to userId,
                        "name" to name,
                        "email" to email,
                        "role" to "User", // Varsayılan rol
                        "unit" to unit    // YENİ: Birim bilgisi eklendi
                    )

                    firestore.collection("Users").document(userId).set(userMap)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Kayıt Başarılı! Giriş yapabilirsiniz.", Toast.LENGTH_LONG).show()
                            finish()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Veritabanı hatası: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                }
                .addOnFailureListener { e ->
                    // Kayıt sırasında hata olursa
                    Toast.makeText(this, "Kayıt Hatası: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        // "Giriş Yap" yazısına tıklanınca geri dön
        tvLoginLink.setOnClickListener {
            finish()
        }
    }
}