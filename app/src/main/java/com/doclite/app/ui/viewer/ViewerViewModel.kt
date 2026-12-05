package com.doclite.app.ui.viewer

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.doclite.app.data.DocumentRepository
import com.doclite.app.data.RecentsStorage
import com.doclite.app.model.DocumentMetadata
import com.doclite.app.model.DocumentType
import com.doclite.app.model.ExcelWorkbookModel
import com.doclite.app.model.PresentationModel
import com.doclite.app.model.RecentDocument
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.parser.DocxStreamingParser
import com.doclite.app.parser.LegacyDocTextParser
import com.doclite.app.parser.PdfDocumentParser
import com.doclite.app.parser.PptxStreamingParser
import com.doclite.app.parser.XlsxStreamingParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ViewerUiState {
    data object Loading : ViewerUiState
    data class Error(val message: String) : ViewerUiState
    data class PdfLoaded(val parser: PdfDocumentParser) : ViewerUiState
    data class WordLoaded(val document: WordDocumentModel) : ViewerUiState
    data class ExcelLoaded(val workbook: ExcelWorkbookModel) : ViewerUiState
    data class PresentationLoaded(val presentation: PresentationModel) : ViewerUiState
}

class ViewerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)
    private val recentsStorage = RecentsStorage(application)

    private val _uiState = MutableStateFlow<ViewerUiState>(ViewerUiState.Loading)
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

    private val _metadata = MutableStateFlow<DocumentMetadata?>(null)
    val metadata: StateFlow<DocumentMetadata?> = _metadata.asStateFlow()

    // Search state
    val searchQuery = MutableStateFlow("")
    val isSearchActive = MutableStateFlow(false)
    val searchMatchCount = MutableStateFlow(0)
    val currentMatchIndex = MutableStateFlow(0)

    // Current page / slide / sheet tracking
    val currentPageIndex = MutableStateFlow(1)
    val totalCount = MutableStateFlow(1)
    val jumpTarget = MutableStateFlow<Int?>(null)

    private var activePdfParser: PdfDocumentParser? = null

    fun loadDocument(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = ViewerUiState.Loading
            activePdfParser?.close()
            activePdfParser = null
            currentPageIndex.value = 1
            totalCount.value = 1
            jumpTarget.value = null
            isSearchActive.value = false
            searchQuery.value = ""
            searchMatchCount.value = 0
            currentMatchIndex.value = 0

            try {
                val meta = withContext(Dispatchers.IO) {
                    repository.getMetadata(uri)
                }
                _metadata.value = meta

                when (meta.type) {
                    DocumentType.PDF -> loadPdf(uri, meta)
                    DocumentType.WORD -> loadWord(uri, meta)
                    DocumentType.EXCEL -> loadExcel(uri, meta)
                    DocumentType.POWERPOINT -> loadPowerPoint(uri, meta)
                    DocumentType.TEXT -> loadText(uri, meta)
                    DocumentType.UNKNOWN -> loadFallback(uri, meta)
                }

                // Add to recents
                withContext(Dispatchers.IO) {
                    recentsStorage.addOrUpdateRecent(
                        RecentDocument(
                            uriString = uri.toString(),
                            name = meta.name,
                            sizeBytes = meta.sizeBytes,
                            typeName = meta.type.name,
                            lastOpenedTimestamp = System.currentTimeMillis()
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.value = ViewerUiState.Error(e.message ?: "Failed to load document")
            }
        }
    }

    private suspend fun loadPdf(uri: Uri, meta: DocumentMetadata) {
        withContext(Dispatchers.IO) {
            val parser = PdfDocumentParser(getApplication(), uri)
            activePdfParser = parser
            totalCount.value = parser.pageCount
            _metadata.value = meta.copy(pageCount = parser.pageCount)
            _uiState.value = ViewerUiState.PdfLoaded(parser)
        }
    }

    private suspend fun loadWord(uri: Uri, meta: DocumentMetadata) {
        withContext(Dispatchers.IO) {
            val stream = repository.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open document stream")
            val doc = stream.use { s ->
                if (meta.name.endsWith(".doc", ignoreCase = true)) {
                    LegacyDocTextParser.parsePlainText(s, meta.name)
                } else {
                    val cacheDir = getApplication<Application>().cacheDir
                    DocxStreamingParser.parse(s, meta.name, cacheDir)
                }
            }
            _uiState.value = ViewerUiState.WordLoaded(doc)
        }
    }

    private suspend fun loadExcel(uri: Uri, meta: DocumentMetadata) {
        withContext(Dispatchers.IO) {
            val stream = repository.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open spreadsheet stream")
            val isCsv = meta.name.endsWith(".csv", ignoreCase = true)
            val wb = stream.use { s -> XlsxStreamingParser.parse(s, isCsv) }
            totalCount.value = wb.totalSheets
            _metadata.value = meta.copy(sheetCount = wb.totalSheets)
            _uiState.value = ViewerUiState.ExcelLoaded(wb)
        }
    }

    private suspend fun loadPowerPoint(uri: Uri, meta: DocumentMetadata) {
        withContext(Dispatchers.IO) {
            val stream = repository.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open presentation stream")
            val cacheDir = getApplication<Application>().cacheDir
            val pres = stream.use { s -> PptxStreamingParser.parse(s, meta.name, cacheDir) }
            totalCount.value = pres.totalSlides
            _metadata.value = meta.copy(slideCount = pres.totalSlides)
            _uiState.value = ViewerUiState.PresentationLoaded(pres)
        }
    }

    private suspend fun loadText(uri: Uri, meta: DocumentMetadata) {
        withContext(Dispatchers.IO) {
            val stream = repository.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open text stream")
            val doc = stream.use { s -> LegacyDocTextParser.parsePlainText(s, meta.name) }
            _uiState.value = ViewerUiState.WordLoaded(doc)
        }
    }

    private suspend fun loadFallback(uri: Uri, meta: DocumentMetadata) {
        // Try parsing as text or DOCX
        try {
            loadWord(uri, meta)
        } catch (_: Exception) {
            loadText(uri, meta)
        }
    }

    fun jumpTo(pageNumber: Int) {
        jumpTarget.value = pageNumber
    }

    fun clearJumpTarget() {
        jumpTarget.value = null
    }

    fun updateCurrentIndex(index: Int) {
        currentPageIndex.value = index
    }

    fun updateSearchMatches(count: Int) {
        searchMatchCount.value = count
        if (count == 0) {
            currentMatchIndex.value = 0
        } else if (currentMatchIndex.value >= count) {
            currentMatchIndex.value = 0
        }
    }

    fun nextMatch() {
        val count = searchMatchCount.value
        if (count > 0) {
            currentMatchIndex.value = (currentMatchIndex.value + 1) % count
        }
    }

    fun prevMatch() {
        val count = searchMatchCount.value
        if (count > 0) {
            currentMatchIndex.value = (currentMatchIndex.value - 1 + count) % count
        }
    }

    fun toggleSearch() {
        val current = isSearchActive.value
        isSearchActive.value = !current
        if (current) {
            searchQuery.value = ""
            searchMatchCount.value = 0
            currentMatchIndex.value = 0
        }
    }

    override fun onCleared() {
        super.onCleared()
        activePdfParser?.close()
        activePdfParser = null
    }
}

