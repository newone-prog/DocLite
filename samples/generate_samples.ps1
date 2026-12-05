Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Create-ZipEntry {
    param($zip, $entryPath, $content)
    $entry = $zip.CreateEntry($entryPath)
    $writer = New-Object System.IO.StreamWriter($entry.Open(), [System.Text.Encoding]::UTF8)
    $writer.Write($content)
    $writer.Flush()
    $writer.Dispose()
}

# --- 1. DOCX SAMPLE ---
$docxPath = "E:\WebApps\DocLite\samples\sample.docx"
if (Test-Path $docxPath) { Remove-Item $docxPath }
$fileStream = [System.IO.File]::Create($docxPath)
$zip = New-Object System.IO.Compression.ZipArchive($fileStream, [System.IO.Compression.ZipArchiveMode]::Create)

$contentTypes = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>'

$rels = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>'

$docXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p>
      <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
      <w:r><w:rPr><w:b/><w:color w:val="2563EB"/><w:sz w:val="44"/></w:rPr><w:t>DocLite Word Document Viewer</w:t></w:r>
    </w:p>
    <w:p>
      <w:r><w:t>DocLite provides native, high-speed document viewing on Android with zero memory leaks and complete offline privacy.</w:t></w:r>
    </w:p>
    <w:p>
      <w:pPr><w:pStyle w:val="Heading2"/></w:pPr>
      <w:r><w:rPr><w:b/></w:rPr><w:t>Feature Highlights</w:t></w:r>
    </w:p>
    <w:p>
      <w:pPr><w:numPr/><w:ilvl w:val="0"/></w:pPr>
      <w:r><w:rPr><w:b/></w:rPr><w:t>Privacy First: </w:t></w:r>
      <w:r><w:t>Zero network permissions declared. Your files never touch external servers.</w:t></w:r>
    </w:p>
    <w:p>
      <w:pPr><w:numPr/><w:ilvl w:val="0"/></w:pPr>
      <w:r><w:rPr><w:b/></w:rPr><w:t>Ultra-Low RAM: </w:t></w:r>
      <w:r><w:t>Streaming XML pulling avoids huge DOM trees and keeps memory bounded.</w:t></w:r>
    </w:p>
    <w:p>
      <w:pPr><w:numPr/><w:ilvl w:val="0"/></w:pPr>
      <w:r><w:rPr><w:b/></w:rPr><w:t>Deep System Integration: </w:t></w:r>
      <w:r><w:t>Handles ACTION_VIEW and ACTION_SEND for WhatsApp, Gmail, Chrome, and Files.</w:t></w:r>
    </w:p>
    <w:tbl>
      <w:tr>
        <w:tc><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>File Type</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Technology</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Efficiency</w:t></w:r></w:p></w:tc>
      </w:tr>
      <w:tr>
        <w:tc><w:p><w:r><w:t>PDF</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>Android PdfRenderer</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>Recycled Bitmaps</w:t></w:r></w:p></w:tc>
      </w:tr>
      <w:tr>
        <w:tc><w:p><w:r><w:t>Word (.docx)</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>XmlPullParser</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>Streaming Tokens</w:t></w:r></w:p></w:tc>
      </w:tr>
      <w:tr>
        <w:tc><w:p><w:r><w:t>Excel (.xlsx)</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>SharedStrings + Grid</w:t></w:r></w:p></w:tc>
        <w:tc><w:p><w:r><w:t>2D Virtualized</w:t></w:r></w:p></w:tc>
      </w:tr>
    </w:tbl>
  </w:body>
</w:document>'

Create-ZipEntry $zip "[Content_Types].xml" $contentTypes
Create-ZipEntry $zip "_rels/.rels" $rels
Create-ZipEntry $zip "word/document.xml" $docXml
$zip.Dispose()
$fileStream.Dispose()
Write-Host "Created $docxPath"

# --- 2. XLSX SAMPLE ---
$xlsxPath = "E:\WebApps\DocLite\samples\sample.xlsx"
if (Test-Path $xlsxPath) { Remove-Item $xlsxPath }
$fileStream2 = [System.IO.File]::Create($xlsxPath)
$zip2 = New-Object System.IO.Compression.ZipArchive($fileStream2, [System.IO.Compression.ZipArchiveMode]::Create)

$contentTypesXlsx = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
</Types>'

$relsXlsx = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>'

$workbookXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Quarterly Revenue" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>'

$sharedStringsXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="10" uniqueCount="10">
  <si><t>Region</t></si>
  <si><t>Q1 Target</t></si>
  <si><t>Q1 Actual</t></si>
  <si><t>Growth Rate</t></si>
  <si><t>North America</t></si>
  <si><t>Europe</t></si>
  <si><t>Asia Pacific</t></si>
  <si><t>Latin America</t></si>
</sst>'

$sheet1Xml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    <row r="1">
      <c r="A1" t="s"><v>0</v></c>
      <c r="B1" t="s"><v>1</v></c>
      <c r="C1" t="s"><v>2</v></c>
      <c r="D1" t="s"><v>3</v></c>
    </row>
    <row r="2">
      <c r="A2" t="s"><v>4</v></c>
      <c r="B2"><v>120000</v></c>
      <c r="C2"><v>145000</v></c>
      <c r="D2"><v>20.8%</v></c>
    </row>
    <row r="3">
      <c r="A3" t="s"><v>5</v></c>
      <c r="B3"><v>95000</v></c>
      <c r="C3"><v>102000</v></c>
      <c r="D3"><v>7.4%</v></c>
    </row>
    <row r="4">
      <c r="A4" t="s"><v>6</v></c>
      <c r="B4"><v>180000</v></c>
      <c r="C4"><v>210000</v></c>
      <c r="D4"><v>16.7%</v></c>
    </row>
    <row r="5">
      <c r="A5" t="s"><v>7</v></c>
      <c r="B5"><v>45000</v></c>
      <c r="C5"><v>48500</v></c>
      <c r="D5"><v>7.8%</v></c>
    </row>
  </sheetData>
</worksheet>'

Create-ZipEntry $zip2 "[Content_Types].xml" $contentTypesXlsx
Create-ZipEntry $zip2 "_rels/.rels" $relsXlsx
Create-ZipEntry $zip2 "xl/workbook.xml" $workbookXml
Create-ZipEntry $zip2 "xl/sharedStrings.xml" $sharedStringsXml
Create-ZipEntry $zip2 "xl/worksheets/sheet1.xml" $sheet1Xml
$zip2.Dispose()
$fileStream2.Dispose()
Write-Host "Created $xlsxPath"

# --- 3. PPTX SAMPLE ---
$pptxPath = "E:\WebApps\DocLite\samples\sample.pptx"
if (Test-Path $pptxPath) { Remove-Item $pptxPath }
$fileStream3 = [System.IO.File]::Create($pptxPath)
$zip3 = New-Object System.IO.Compression.ZipArchive($fileStream3, [System.IO.Compression.ZipArchiveMode]::Create)

$contentTypesPptx = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  <Override PartName="/ppt/slides/slide1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>
  <Override PartName="/ppt/slides/slide2.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>
</Types>'

$relsPptx = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>'

$presentationXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>
    <p:sldId id="256" r:id="rId1"/>
    <p:sldId id="257" r:id="rId2"/>
  </p:sldIdLst>
</p:presentation>'

$slide1Xml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:sp>
        <p:nvSpPr><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph type="ctrTitle"/></p:nvPr></p:nvSpPr>
        <p:txBody><a:bodyPr/><a:p><a:r><a:t>DocLite Architecture Pitch</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:txBody><a:bodyPr/><a:p><a:r><a:t>The ultra-lean document viewer for Android</a:t></a:r></a:p></p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>'

$slide2Xml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:sp>
        <p:nvSpPr><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
        <p:txBody><a:bodyPr/><a:p><a:r><a:t>Core Pillars</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:txBody>
          <a:bodyPr/>
          <a:p><a:r><a:t>100% Offline Local Processing</a:t></a:r></a:p>
          <a:p><a:r><a:t>Zero Network Leaks &amp; No Telemetry</a:t></a:r></a:p>
          <a:p><a:r><a:t>Native Android Integration &amp; SAF</a:t></a:r></a:p>
          <a:p><a:r><a:t>Sub-second file load times</a:t></a:r></a:p>
        </p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>'

Create-ZipEntry $zip3 "[Content_Types].xml" $contentTypesPptx
Create-ZipEntry $zip3 "_rels/.rels" $relsPptx
Create-ZipEntry $zip3 "ppt/presentation.xml" $presentationXml
Create-ZipEntry $zip3 "ppt/slides/slide1.xml" $slide1Xml
Create-ZipEntry $zip3 "ppt/slides/slide2.xml" $slide2Xml
$zip3.Dispose()
$fileStream3.Dispose()
Write-Host "Created $pptxPath"

