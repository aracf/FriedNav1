package com.fle.friednav.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class DataRepository(private val context: Context) {
    private val fileName = "graves.csv"
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter = DateTimeFormatter.ISO_LOCAL_TIME

    @SuppressLint("NewApi")
    fun importGravesFromUri(uri: Uri): List<GraveItem> {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                parseCsv(inputStream)
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @SuppressLint("NewApi")
    private fun parseCsv(inputStream: InputStream): List<GraveItem> {
        return inputStream.bufferedReader().useLines { lines ->
            lines.drop(1).mapIndexedNotNull { index, line ->
                val parts = line.split(",")
                if (parts.size < 7) return@mapIndexedNotNull null

                try {
                    GraveItem(
                        id = index + 1,
                        name = parts[0],
                        cemetery = parts[1],
                        department = parts[2],
                        contractType = parts[3],
                        maintenanceType = parts[4],
                        latitude = parts[5].toDoubleOrNull(),
                        longitude = parts[6].toDoubleOrNull(),
                        date = if (parts.size > 7 && parts[7].isNotEmpty()) LocalDate.parse(parts[7], dateFormatter) else LocalDate.now(),
                        time = if (parts.size > 8 && parts[8].isNotEmpty()) LocalTime.parse(parts[8], timeFormatter) else LocalTime.now()
                    )
                } catch (e: Exception) {
                    null
                }
            }.toList()
        }
    }

    @SuppressLint("NewApi")
    fun loadGraves(): List<GraveItem> {
        // First check if internal file exists
        val internalFile = File(context.filesDir, fileName)
        if (internalFile.exists()) {
            try {
                return internalFile.inputStream().use { parseCsv(it) }
            } catch (e: Exception) {
                // fallback to res if file is corrupted
            }
        }

        // We now prioritize the test CSV from resources for this requirement
        // to ensure changes in the CSV are reflected.
        val resGraves = try {
            val resId = context.resources.getIdentifier("friednavcsvtest", "raw", context.packageName)
            if (resId != 0) {
                context.resources.openRawResource(resId).use { parseCsv(it) }
            } else emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        if (resGraves.isNotEmpty()) {
            return resGraves
        }

        return emptyList()
    }

    @SuppressLint("NewApi")
    fun saveGraves(items: List<GraveItem>) {
        val file = File(context.filesDir, fileName)
        val header = "id,name,department,cemetery,contractType,maintenanceType,latitude,longitude,date,time"
        val lines = items.map { item ->
            "${item.id},${item.name},${item.department},${item.cemetery},${item.contractType},${item.maintenanceType},${item.latitude ?: ""},${item.longitude ?: ""},${item.date.format(dateFormatter)},${item.time.format(timeFormatter)}"
        }
        file.writeText((listOf(header) + lines).joinToString("\n"))
    }
}
