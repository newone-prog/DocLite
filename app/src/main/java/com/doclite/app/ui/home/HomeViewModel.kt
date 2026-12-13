package com.doclite.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.doclite.app.data.RecentsStorage
import com.doclite.app.model.DocumentType
import com.doclite.app.model.RecentDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val recentsStorage = RecentsStorage(application)

    private val _rawRecents = MutableStateFlow<List<RecentDocument>>(emptyList())
    val selectedFilter = MutableStateFlow<DocumentType?>(null)
    val searchQuery = MutableStateFlow("")

    val filteredRecents: StateFlow<List<RecentDocument>> = combine(
        _rawRecents,
        selectedFilter,
        searchQuery
    ) { recents, filter, query ->
        recents.filter { doc ->
            val matchesFilter = filter == null || doc.documentType == filter
            val matchesQuery = query.isBlank() || doc.name.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadRecents()
    }

    fun loadRecents() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                recentsStorage.cleanupExpiredCache()
                recentsStorage.getRecents()
            }
            _rawRecents.value = list
        }
    }

    fun removeRecent(uriString: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                recentsStorage.removeRecent(uriString)
            }
            loadRecents()
        }
    }

    fun togglePin(uriString: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                recentsStorage.togglePin(uriString)
            }
            loadRecents()
        }
    }

    fun clearAllRecents() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                recentsStorage.clearAll()
            }
            _rawRecents.value = emptyList()
        }
    }
}

