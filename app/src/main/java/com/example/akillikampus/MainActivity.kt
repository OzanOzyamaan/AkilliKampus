package com.example.akillikampus

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    public override fun onStart() {
        super.onStart()
        // Kullanıcı zaten giriş yapmışsa direkt ana sayfaya at
        val currentUser = auth.currentUser
        if (currentUser != null) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()

        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)

        // --- GİRİŞ YAP BUTONU ---
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString()
            val password = etPassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Lütfen alanları doldurun.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    Toast.makeText(this, "Giriş Başarılı!", Toast.LENGTH_SHORT).show()
                    val intent = Intent(this, HomeActivity::class.java)
                    startActivity(intent)
                    finish()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        // --- ŞİFREMİ UNUTTUM (GÜNCELLENDİ: Pencere Açıyor) ---
        tvForgotPassword.setOnClickListener {
            showForgotPasswordDialog()
        }

        // --- KAYIT OL LİNKİ ---
        tvRegister.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)
        }
    }


    private fun showForgotPasswordDialog() {
        val inputEmail = EditText(this)
        inputEmail.hint = "E-posta adresinizi girin"
        inputEmail.inputType = android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        // Kenarlardan biraz boşluk bırakalım ki düzgün görünsün
        val container = android.widget.FrameLayout(this)
        val params = android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(50, 20, 50, 20)
        inputEmail.layoutParams = params
        container.addView(inputEmail)

        AlertDialog.Builder(this)
            .setTitle("Şifre Sıfırlama")
            .setMessage("Şifrenizi sıfırlamak için kayıtlı e-posta adresinizi girin.")
            .setView(container) // EditText'i pencereye koyduk
            .setPositiveButton("GÖNDER") { _, _ ->
                val email = inputEmail.text.toString().trim()
                if (email.isNotEmpty()) {
                    sendResetEmail(email)
                } else {
                    Toast.makeText(this, "Lütfen bir e-posta adresi yazın.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }


    private fun sendResetEmail(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                // Başarılı olursa Bilgi Ekranı göster (Proje İsteri)
                showInfoDialog("Başarılı", "Şifre sıfırlama bağlantısı $email adresine gönderildi. Lütfen e-postanızı kontrol edin.")
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Hata: E-posta gönderilemedi. ${e.message}", Toast.LENGTH_LONG).show()
            }
    }


    private fun showInfoDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setIcon(android.R.drawable.ic_dialog_info)
            .setPositiveButton("Tamam", null)
            .show()
    }
}