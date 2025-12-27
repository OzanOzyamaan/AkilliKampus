package com.example.akillikampus

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Locale

class ReportAdapter(private val reportList: ArrayList<Report>) :
    RecyclerView.Adapter<ReportAdapter.ReportViewHolder>() {

    class ReportViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvSubject: TextView = itemView.findViewById(R.id.tvItemSubject)
        val tvDescription: TextView = itemView.findViewById(R.id.tvItemDescription)
        val tvStatus: TextView = itemView.findViewById(R.id.tvItemStatus)
        val tvDate: TextView = itemView.findViewById(R.id.tvItemDate)
        val imgIcon: ImageView = itemView.findViewById(R.id.ivItemIcon)
        val tvCategory: TextView = itemView.findViewById(R.id.tvItemCategory)
        val tvLocation: TextView = itemView.findViewById(R.id.tvItemLocation)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_report, parent, false)
        return ReportViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val currentItem = reportList[position]

        holder.tvSubject.text = currentItem.subject
        holder.tvDescription.text = currentItem.description
        holder.tvStatus.text = currentItem.status
        holder.tvCategory.text = currentItem.category
        holder.tvLocation.text = currentItem.location // XML'de ikon eklediğimiz için başına nokta koymaya gerek kalmadı

        // Tarih Formatlama
        val timestamp = currentItem.timestamp
        if (timestamp != null) {
            val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            holder.tvDate.text = sdf.format(timestamp.toDate())
        } else {
            holder.tvDate.text = ""
        }

        // --- İKON VE RENK AYARLAMASI ---
        val iconColor: Int
        val iconResId: Int
        when (currentItem.category) {
            "Sağlık" -> { iconResId = R.drawable.ic_health; iconColor = Color.parseColor("#D32F2F") } // Koyu Kırmızı
            "Güvenlik" -> { iconResId = R.drawable.ic_security; iconColor = Color.parseColor("#1976D2") } // Koyu Mavi
            "Teknik Arıza" -> { iconResId = R.drawable.ic_repair; iconColor = Color.parseColor("#F57C00") } // Koyu Turuncu
            "Çevre" -> { iconResId = R.drawable.ic_environment; iconColor = Color.parseColor("#388E3C") } // Koyu Yeşil
            "Kayıp/Buluntu" -> { iconResId = R.drawable.ic_lost; iconColor = Color.parseColor("#7B1FA2") } // Koyu Mor
            else -> { iconResId = R.drawable.ic_info; iconColor = Color.GRAY }
        }
        holder.imgIcon.setImageResource(iconResId)
        holder.imgIcon.setColorFilter(iconColor)


        // --- DURUM ETİKETİ RENKLENDİRME (YENİ) ---
        val statusColor: Int
        when (currentItem.status) {
            "Çözüldü" -> statusColor = Color.parseColor("#4CAF50") // Yeşil
            "İnceleniyor" -> statusColor = Color.parseColor("#2196F3") // Mavi
            else -> statusColor = Color.parseColor("#FF9800") // Turuncu (Açık)
        }
        // Arka plan drawable'ının rengini değiştiriyoruz
        ViewCompat.setBackgroundTintList(holder.tvStatus, ColorStateList.valueOf(statusColor))


        // Tıklama Olayı
        holder.itemView.setOnClickListener {
            val intent = Intent(holder.itemView.context, DetailActivity::class.java)
            intent.putExtra("docId", currentItem.docId)
            intent.putExtra("subject", currentItem.subject)
            intent.putExtra("description", currentItem.description)
            intent.putExtra("category", currentItem.category)
            intent.putExtra("location", currentItem.location)
            intent.putExtra("status", currentItem.status)
            intent.putExtra("lat", currentItem.latitude)
            intent.putExtra("lng", currentItem.longitude)
            holder.itemView.context.startActivity(intent)
        }
    }

    override fun getItemCount(): Int {
        return reportList.size
    }
}