package com.fle.friednav.data

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class ContractFilter {
    ALL, VERTRAG, DGV
}

enum class MaintenanceFilter {
    ALL, GRABPFLEGE, GIESSSERVICE
}

enum class CemeteryFilter {
    ALL, HAUPTFRIEDHOF, MUNDENHEIM, FRIESENHEIM, RUCHHEIM, MAUDACH, OPPAU
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DataRepository(application)
    private val _allGraves = MutableStateFlow<List<GraveItem>>(emptyList())
    
    private val _graves = MutableStateFlow<List<GraveItem>>(emptyList())
    val graves: StateFlow<List<GraveItem>> = _graves.asStateFlow()

    private val _visibleGraves = MutableStateFlow<List<GraveItem>>(emptyList())
    val visibleGraves: StateFlow<List<GraveItem>> = _visibleGraves.asStateFlow()

    private val _contractFilter = MutableStateFlow(ContractFilter.ALL)
    val contractFilter: StateFlow<ContractFilter> = _contractFilter.asStateFlow()

    private val _maintenanceFilter = MutableStateFlow(MaintenanceFilter.ALL)
    val maintenanceFilter: StateFlow<MaintenanceFilter> = _maintenanceFilter.asStateFlow()

    private val _cemeteryFilter = MutableStateFlow(CemeteryFilter.ALL)
    val cemeteryFilter: StateFlow<CemeteryFilter> = _cemeteryFilter.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val loaded = repository.loadGraves()
            if (loaded.isNotEmpty()) {
                _allGraves.value = loaded
                // Always save to internal storage to ensure it's up to date
                repository.saveGraves(loaded)
            } else {
                // Fallback dummy data if everything else fails
                val dummy = listOf(
                    GraveItem(1, "Max Mustermann", "Abt 1", "Hauptfriedhof", "Vertrag", "Grabpflege", 52.5200, 13.4050, LocalDate.now(), LocalTime.now()),
                    GraveItem(2, "Erika Muster", "Abt 2", "Mundenheim", "DGV", "Giessservice", 52.5300, 13.4150, LocalDate.now(), LocalTime.now()),
                    GraveItem(3, "John Doe", "Abt 1", "Friesenheim", "Vertrag", "Grabpflege", null, null, LocalDate.now(), LocalTime.now())
                )
                _allGraves.value = dummy
            }
            applyFiltersAndSort()
        }
    }

    fun setContractFilter(filter: ContractFilter) {
        _contractFilter.value = filter
        applyFiltersAndSort()
    }

    fun setMaintenanceFilter(filter: MaintenanceFilter) {
        _maintenanceFilter.value = filter
        applyFiltersAndSort()
    }

    fun setCemeteryFilter(filter: CemeteryFilter) {
        _cemeteryFilter.value = filter
        applyFiltersAndSort()
    }

    fun setOfflineMode(enabled: Boolean) {
        _isOfflineMode.value = enabled
    }

    private fun applyFiltersAndSort() {
        var filtered = _allGraves.value

        // Apply Cemetery Filter
        if (_cemeteryFilter.value != CemeteryFilter.ALL) {
            val filterText = when (_cemeteryFilter.value) {
                CemeteryFilter.HAUPTFRIEDHOF -> "Hauptfriedhof"
                CemeteryFilter.MUNDENHEIM -> "Mundenheim"
                CemeteryFilter.FRIESENHEIM -> "Friesenheim"
                CemeteryFilter.RUCHHEIM -> "Ruchheim"
                CemeteryFilter.MAUDACH -> "Maudach"
                CemeteryFilter.OPPAU -> "Oppau"
                else -> ""
            }
            filtered = filtered.filter { it.cemetery.equals(filterText, ignoreCase = true) }
        }

        // Apply Contract Filter
        if (_contractFilter.value != ContractFilter.ALL) {
            val filterText = when (_contractFilter.value) {
                ContractFilter.VERTRAG -> "Vertrag"
                ContractFilter.DGV -> "DGV"
                else -> ""
            }
            filtered = filtered.filter { it.contractType.equals(filterText, ignoreCase = true) }
        }

        // Apply Maintenance Filter
        if (_maintenanceFilter.value != MaintenanceFilter.ALL) {
            val filterText = when (_maintenanceFilter.value) {
                MaintenanceFilter.GRABPFLEGE -> "Grabpflege"
                MaintenanceFilter.GIESSSERVICE -> "Giessservice"
                else -> ""
            }
            filtered = filtered.filter { it.maintenanceType.equals(filterText, ignoreCase = true) }
        }

        // Apply Sort: Friedhof -> Vertragsart -> Pflegeart
        val sorted = filtered
            .sortedWith(
                compareBy<GraveItem> { it.cemetery }
                    .thenBy { it.contractType }
                    .thenBy { it.maintenanceType }
            )
        
        _graves.value = sorted
        updateVisibleGraves(null, null, null, null) // Initialize visible graves
    }

    fun updateVisibleGraves(minLat: Double?, maxLat: Double?, minLon: Double?, maxLon: Double?) {
        if (minLat == null || maxLat == null || minLon == null || maxLon == null) {
            _visibleGraves.value = _graves.value
            return
        }

        _visibleGraves.value = _graves.value.filter { grave ->
            val lat = grave.latitude
            val lon = grave.longitude
            if (lat != null && lon != null) {
                lat in minLat..maxLat && lon in minLon..maxLon
            } else {
                false
            }
        }
    }

    fun updateGraveLocation(id: Int, lat: Double, lon: Double) {
        _allGraves.value = _allGraves.value.map {
            if (it.id == id) it.copy(latitude = lat, longitude = lon) else it
        }
        repository.saveGraves(_allGraves.value)
        applyFiltersAndSort()
    }

    fun importGraves(uri: Uri) {
        viewModelScope.launch {
            val imported = repository.importGravesFromUri(uri)
            if (imported.isNotEmpty()) {
                _allGraves.value = imported
                repository.saveGraves(imported)
                applyFiltersAndSort()
            }
        }
    }
}
