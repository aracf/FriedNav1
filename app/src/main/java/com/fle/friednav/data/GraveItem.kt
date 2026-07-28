package com.fle.friednav.data

import java.time.LocalDate
import java.time.LocalTime

data class GraveItem(
    val id: Int,
    val name: String,
    val department: String,
    val cemetery: String,
    val contractType: String,
    val maintenanceType: String,
    val latitude: Double?,
    val longitude: Double?,
    val date: LocalDate,
    val time: LocalTime
)
