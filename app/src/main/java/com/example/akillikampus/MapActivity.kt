package com.example.akillikampus

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.firestore.FirebaseFirestore

class MapActivity : AppCompatActivity(), OnMapReadyCallback, GoogleMap.OnInfoWindowClickListener {

    private lateinit var mMap: GoogleMap
    private lateinit var firestore: FirebaseFirestore
    private val markerMap = HashMap<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        firestore = FirebaseFirestore.getInstance()

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap


        mMap.uiSettings.isZoomControlsEnabled = true // Sağ altta (+/-) butonlarını açar
        mMap.uiSettings.isZoomGesturesEnabled = true // İki parmakla yakınlaştırmayı açar
        mMap.uiSettings.isScrollGesturesEnabled = true // Haritayı kaydırmayı açar


        val erzurumUni = LatLng(39.9033, 41.2292)
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(erzurumUni, 15f))

        mMap.setOnInfoWindowClickListener(this)

        loadReportsToMap()
    }
    private fun loadReportsToMap() {
        firestore.collection("Reports").get()
            .addOnSuccessListener { documents ->
                for (doc in documents) {
                    val lat = doc.getDouble("latitude") ?: 0.0
                    val lng = doc.getDouble("longitude") ?: 0.0
                    val title = doc.getString("subject") ?: "Başlıksız"
                    val category = doc.getString("category") ?: "Genel"
                    val status = doc.getString("status") ?: "Açık" // Durumu çekiyoruz
                    val docId = doc.id


                    if (lat != 0.0 && lng != 0.0 && status != "Çözüldü") {

                        val position = LatLng(lat, lng)

                        val pinColor = when (category) {
                            "Sağlık" -> BitmapDescriptorFactory.HUE_RED
                            "Güvenlik" -> BitmapDescriptorFactory.HUE_BLUE
                            "Teknik Arıza" -> BitmapDescriptorFactory.HUE_ORANGE
                            "Çevre" -> BitmapDescriptorFactory.HUE_GREEN
                            else -> BitmapDescriptorFactory.HUE_VIOLET
                        }

                        val marker = mMap.addMarker(MarkerOptions()
                            .position(position)
                            .title(title)
                            .snippet("$category - Detayı Gör >")
                            .icon(BitmapDescriptorFactory.defaultMarker(pinColor)))

                        if (marker != null) {
                            markerMap[marker.id] = docId
                        }
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Veriler yüklenemedi.", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onInfoWindowClick(marker: Marker) {
        val docId = markerMap[marker.id]

        if (docId != null) {
            firestore.collection("Reports").document(docId).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val intent = Intent(this, DetailActivity::class.java)
                        intent.putExtra("docId", document.id)
                        intent.putExtra("subject", document.getString("subject"))
                        intent.putExtra("description", document.getString("description"))
                        intent.putExtra("category", document.getString("category"))
                        intent.putExtra("location", document.getString("location"))
                        intent.putExtra("status", document.getString("status"))
                        intent.putExtra("lat", document.getDouble("latitude"))
                        intent.putExtra("lng", document.getDouble("longitude"))

                        startActivity(intent)
                    }
                }
        }
    }
}