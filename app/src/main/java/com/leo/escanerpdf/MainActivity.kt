package com.leo.escanerpdf

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var estado: TextView
    private lateinit var btnCompartir: Button
    private var ultimoPdf: Uri? = null

    // Recibe el resultado del escáner (bordes, recorte y filtros los hace ML Kit)
    private val lanzador = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val pdf = GmsDocumentScanningResult.fromActivityResultIntent(res.data)?.pdf
            if (pdf != null) guardarEnDescargas(pdf.uri, pdf.pageCount)
        } else {
            estado.text = "Escaneo cancelado"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
        }
        val titulo = TextView(this).apply {
            text = "Escáner PDF"; textSize = 28f; gravity = Gravity.CENTER
        }
        estado = TextView(this).apply {
            text = "Toma fotos de tus documentos y conviértelas en PDF"
            gravity = Gravity.CENTER; setPadding(0, pad, 0, pad)
        }
        val btnEscanear = Button(this).apply {
            text = "📷  Escanear documento"; textSize = 18f
            setOnClickListener { iniciarEscaneo() }
        }
        btnCompartir = Button(this).apply {
            text = "Compartir último PDF"; isEnabled = false
            setOnClickListener { compartir() }
        }
        layout.addView(titulo); layout.addView(estado)
        layout.addView(btnEscanear); layout.addView(btnCompartir)
        setContentView(layout)
    }

    private fun iniciarEscaneo() {
        val opciones = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)   // también permite elegir fotos de la galería
            .setPageLimit(30)                // varias páginas en un mismo PDF
            .setResultFormats(RESULT_FORMAT_PDF)
            .setScannerMode(SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(opciones).getStartScanIntent(this)
            .addOnSuccessListener { lanzador.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { estado.text = "Error al abrir el escáner: ${it.message}" }
    }

    private fun guardarEnDescargas(origen: Uri, paginas: Int) {
        val nombre = "Escaneo_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()) + ".pdf"
        val valores = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombre)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/EscanerPDF")
        }
        try {
            val destino = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)!!
            contentResolver.openInputStream(origen)!!.use { entrada ->
                contentResolver.openOutputStream(destino)!!.use { salida -> entrada.copyTo(salida) }
            }
            ultimoPdf = destino
            btnCompartir.isEnabled = true
            estado.text = "✅ Guardado en Descargas/EscanerPDF\n$nombre ($paginas pág.)"
        } catch (e: Exception) {
            estado.text = "Error al guardar: ${e.message}"
        }
    }

    private fun compartir() {
        val uri = ultimoPdf ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Compartir PDF"))
    }
}
