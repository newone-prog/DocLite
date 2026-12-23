package com.doclite.app.tools

import android.net.Uri
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.tools.pdf.PdfOverlayElement
import com.doclite.app.tools.pdf.PdfPageSpec

/**
 * Process-scoped holder for pending SAF tool actions so exports survive
 * Activity destruction/recreation (e.g. "Don't keep activities" or low RAM).
 */
object PendingToolExportStore {
    var organiserSpecs: List<PdfPageSpec> = emptyList()
    var compressSourceUri: Uri? = null
    var compressTargetKb: Long = 200L
    var extractSourceUri: Uri? = null
    var extractTitle: String = "Document.pdf"
    var extractIndices: List<Int> = emptyList()
    var splitSourceUri: Uri? = null
    var splitTitle: String = "Document.pdf"
    var splitEveryN: Int = 2
    var splitTotalPages: Int = 1
    var mergePrimaryUri: Uri? = null
    var mergeExtraUris: List<Uri> = emptyList()
    var imageToPdfUris: List<Uri> = emptyList()
    var pendingCsvContent: String? = null

    // Fill & Sign + DOCX Convert to PDF
    var wave2SourceUri: Uri? = null
    var wave2Overlays: List<PdfOverlayElement> = emptyList()
    var wave2ReopenFillAndSign: Boolean = false
    var wave2EditorUri: Uri? = null
    var wave2EditorPageCount: Int = 1
    var wave2CurrentPage: Int = 0
    var pendingDocxDocument: WordDocumentModel? = null

    // Wave 3: Watermark, Extract Text, Extract Images
    var wave3SourceUri: Uri? = null
    var wave3WatermarkConfig: WatermarkConfig? = null
    var wave3ExtractText: String? = null
    var wave3ExtractIsDocx: Boolean = false
}
