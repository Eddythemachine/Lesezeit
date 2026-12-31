package com.example.services.bookimport

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.entities.BookEntity
import com.example.data.entities.ChapterEntity
import com.example.utils.GermanTextUtils
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.UUID
import java.util.zip.ZipInputStream

data class ImportedBookPayload(
    val book: BookEntity,
    val chapters: List<ChapterEntity>,
)

sealed interface BookImportResult {
    data class Success(val payload: ImportedBookPayload) : BookImportResult
    data class OcrRequired(val fileName: String, val pageCount: Int) : BookImportResult
    data class Error(val message: String) : BookImportResult
}

class BookImportManager(private val context: Context) {

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBox() {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            pdfBoxInitialized = true
        }
    }

    suspend fun importFromUri(uri: Uri): BookImportResult = withContext(Dispatchers.IO) {
        try {
            // Preserve read permission across app restarts (SAF compliant, zero broad storage permissions)
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable grants; continue with temporary grant
            }

            val displayName = queryDisplayName(uri) ?: "German Book"
            val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
            val extension = displayName.substringAfterLast('.', "").lowercase()

            val fileType = when {
                extension == "epub" || mimeType.contains("epub") -> "EPUB"
                extension == "pdf" || mimeType.contains("pdf") -> "PDF"
                extension in setOf("html", "htm", "xhtml") || mimeType.contains("html") -> "HTML"
                else -> "TXT"
            }

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                readBytesSafely(input, maxBytes = 40L * 1024L * 1024L)
            } ?: return@withContext BookImportResult.Error("Could not open the selected file.")

            val bookId = UUID.randomUUID().toString()
            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Untitled Book" }
            val styleIndex = (displayName.hashCode() and Int.MAX_VALUE) % 3

            when (fileType) {
                "EPUB" -> parseEpub(bookId, uri.toString(), rawBytes, fallbackTitle, styleIndex)
                "PDF" -> parsePdf(bookId, uri.toString(), rawBytes, fallbackTitle, displayName, styleIndex)
                "HTML" -> parseHtml(bookId, uri.toString(), rawBytes, fallbackTitle, styleIndex)
                else -> parseTxt(bookId, uri.toString(), rawBytes, fallbackTitle, styleIndex)
            }
        } catch (e: Exception) {
            BookImportResult.Error(e.localizedMessage ?: "Failed to import book.")
        }
    }

    fun createStarterPublicDomainBook(): ImportedBookPayload {
        val bookId = "starter_froschkoenig"
        val ch1 = """
            In den alten Zeiten, wo das Wünschen noch geholfen hat, lebte ein König, dessen Töchter waren alle schön, aber die jüngste war so schön, dass die Sonne selber, die doch so vieles gesehen hat, sich verwunderte, so oft sie ihr ins Gesicht schien.

            Nahe bei dem Schlosse des Königs lag ein großer dunkler Wald, und in dem Walde unter einer alten Linde war ein Brunnen. Wenn nun der Tag recht heiß war, so ging das Königskind hinaus in den Wald und setzte sich an den Rand des kühlen Brunnens. Und wenn sie Langeweile hatte, so nahm sie eine goldene Kugel, warf sie in die Höhe und fing sie wieder.

            Nun trug es sich einmal zu, dass die goldene Kugel der Königstochter nicht in ihr Händchen fiel, das sie in die Höhe gehalten hatte, sondern vorbei auf die Erde schlug und geradezu ins Wasser hineinrollte. Die Königstochter folgte ihr mit den Augen nach, aber die Kugel verschwand, und der Brunnen war tief, so tief, dass man keinen Grund sah.
        """.trimIndent()

        val ch2 = """
            Da fing sie an zu weinen und weinte immer lauter und konnte sich gar nicht trösten. Und wie sie so klagte, rief ihr jemand zu: „Was hast du vor, Königstochter? Du schreist ja, dass sich ein Stein erbarmen möchte.“

            Sie sah sich um, woher die Stimme käme, da erblickte sie einen Frosch, der seinen dicken, hässlichen Kopf aus dem Wasser streckte. „Ach, du bist’s, alter Wasserpatscher“, sagte sie. „Ich weine über meine goldene Kugel, die mir in den Brunnen hinabgefallen ist.“

            „Sei still und weine nicht“, antwortete der Frosch. „Ich kann wohl Rat schaffen, aber was gibst du mir, wenn ich dein Spielwerk wieder heraufhole?“ „Was du haben willst, lieber Frosch“, sagte sie, „meine Kleider, meine Perlen und Edelsteine, auch noch die goldene Krone, die ich trage.“

            Der Frosch antwortete: „Deine Kleider, deine Perlen und Edelsteine und deine goldene Krone, die mag ich nicht. Aber wenn du mich lieb haben willst, und ich soll dein Geselle und Spielkamerad sein, an deinem Tischlein neben dir sitzen, von deinem goldenen Tellerlein essen und aus deinem Becherlein trinken, so will ich hinuntersteigen und dir die goldene Kugel wieder heraufholen.“
        """.trimIndent()

        val ch3 = """
            „Ach ja“, sagte sie, „ich verspreche dir alles, was du willst, wenn du mir nur die Kugel wiederbringst.“ Sie dachte aber: Was der einfältige Frosch schwätzt! Der sitzt im Wasser bei seinesgleichen und quakt, und kann keines Menschen Geselle sein.

            Als der Frosch die Zusage erhalten hatte, tauchte er seinen Kopf unter, sank hinab, und über ein Weilchen kam er wieder heraufgerudert, hatte die Kugel im Maul und warf sie ins Gras. Die Königstochter war voll Freude, als sie ihr schönes Spielwerk wieder erblickte, hob es auf und sprang damit fort.

            „Warte, warte“, rief der Frosch, „nimm mich mit! Ich kann nicht so laufen wie du.“ Aber was half ihm das, dass er ihr sein Quak quak so laut nachschrie, als er konnte! Sie hörte nicht darauf, eilte nach Hause und hatte bald den armen Frosch vergessen, der wieder in seinen Brunnen hinabsteigen musste.
        """.trimIndent()

        val chapters = listOf(
            ChapterEntity(bookId = bookId, chapterIndex = 0, title = "Der Brunnen im Wald", content = ch1, wordCount = GermanTextUtils.countWords(ch1)),
            ChapterEntity(bookId = bookId, chapterIndex = 1, title = "Das Versprechen am Wasser", content = ch2, wordCount = GermanTextUtils.countWords(ch2)),
            ChapterEntity(bookId = bookId, chapterIndex = 2, title = "Die goldene Kugel", content = ch3, wordCount = GermanTextUtils.countWords(ch3)),
        )
        val totalWords = chapters.sumOf { it.wordCount }
        val book = BookEntity(
            id = bookId,
            title = "Der Froschkönig (Auszug)",
            author = "Brüder Grimm · Public Domain",
            fileType = "TXT",
            fileUri = "builtin://froschkoenig",
            totalWords = totalWords,
            totalChapters = chapters.size,
            currentChapter = 0,
            currentPosition = 0,
            progressPercentage = 0f,
            dateImported = System.currentTimeMillis(),
            lastReadAt = 0L,
            completed = false,
            placeholderStyle = 0,
        )
        return ImportedBookPayload(book, chapters)
    }

    private fun parseTxt(
        bookId: String,
        uriString: String,
        rawBytes: ByteArray,
        title: String,
        styleIndex: Int,
    ): BookImportResult {
        val text = decodeGermanText(rawBytes)
        if (text.isBlank()) return BookImportResult.Error("The selected TXT file is empty.")

        val chapters = splitTextIntoChapters(bookId, text)
        val totalWords = chapters.sumOf { it.wordCount }
        val book = BookEntity(
            id = bookId,
            title = title,
            author = "Imported TXT",
            fileUri = uriString,
            fileType = "TXT",
            totalWords = totalWords,
            totalChapters = chapters.size,
            placeholderStyle = styleIndex,
        )
        return BookImportResult.Success(ImportedBookPayload(book, chapters))
    }

    private fun parseHtml(
        bookId: String,
        uriString: String,
        rawBytes: ByteArray,
        fallbackTitle: String,
        styleIndex: Int,
    ): BookImportResult {
        val html = decodeGermanText(rawBytes)
        val doc = Jsoup.parse(html)
        doc.select("script, style, nav, footer, header").remove()
        val title = doc.title().takeIf { it.isNotBlank() } ?: fallbackTitle
        val author = doc.selectFirst("meta[name=author]")?.attr("content").orEmpty().ifBlank { "Imported HTML" }

        val chapters = mutableListOf<ChapterEntity>()
        val body = doc.body()
        var currentHeading = title
        val buffer = StringBuilder()

        fun flushChapter() {
            val content = buffer.toString().trim()
            if (content.isNotBlank()) {
                chapters.add(
                    ChapterEntity(
                        bookId = bookId,
                        chapterIndex = chapters.size,
                        title = currentHeading.ifBlank { "Abschnitt ${chapters.size + 1}" },
                        content = content,
                        wordCount = GermanTextUtils.countWords(content),
                    )
                )
                buffer.clear()
            }
        }

        for (el in body.select("h1, h2, h3, p, blockquote, li")) {
            val txt = el.text().trim()
            if (txt.isBlank()) continue
            if (el.tagName() in setOf("h1", "h2")) {
                flushChapter()
                currentHeading = txt
            } else {
                if (buffer.isNotEmpty()) buffer.append("\n\n")
                buffer.append(txt)
            }
        }
        flushChapter()

        if (chapters.isEmpty()) {
            val plain = body.text().trim()
            if (plain.isBlank()) return BookImportResult.Error("No readable text found in HTML file.")
            chapters.addAll(splitTextIntoChapters(bookId, plain))
        }

        val totalWords = chapters.sumOf { it.wordCount }
        return BookImportResult.Success(
            ImportedBookPayload(
                book = BookEntity(
                    id = bookId,
                    title = title,
                    author = author,
                    fileUri = uriString,
                    fileType = "HTML",
                    totalWords = totalWords,
                    totalChapters = chapters.size,
                    placeholderStyle = styleIndex,
                ),
                chapters = chapters,
            )
        )
    }

    private fun parsePdf(
        bookId: String,
        uriString: String,
        rawBytes: ByteArray,
        fallbackTitle: String,
        fileName: String,
        styleIndex: Int,
    ): BookImportResult {
        ensurePdfBox()
        PDDocument.load(ByteArrayInputStream(rawBytes)).use { doc ->
            val pageCount = doc.numberOfPages
            if (pageCount <= 0) {
                return BookImportResult.Error("The PDF file appears to have no pages.")
            }
            val stripper = PDFTextStripper()
            val allTextPages = mutableListOf<String>()
            var totalChars = 0
            for (page in 1..pageCount) {
                stripper.startPage = page
                stripper.endPage = page
                val text = stripper.getText(doc).orEmpty().trim()
                totalChars += text.count { it.isLetterOrDigit() }
                if (text.isNotBlank()) allTextPages.add(text)
            }

            // Detect image-only / scanned PDFs requiring OCR
            val avgCharsPerPage = totalChars / pageCount.coerceAtLeast(1)
            if (totalChars < 40 || (pageCount >= 2 && avgCharsPerPage < 25)) {
                return BookImportResult.OcrRequired(fileName = fileName, pageCount = pageCount)
            }

            val title = doc.documentInformation?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val author = doc.documentInformation?.author?.takeIf { it.isNotBlank() } ?: "Imported PDF"

            // Group PDF pages into ~5-page reading chapters for smooth rendering
            val pagesPerChapter = 5
            val chapters = allTextPages.chunked(pagesPerChapter).mapIndexed { idx, group ->
                val startPage = idx * pagesPerChapter + 1
                val endPage = (startPage + group.size - 1).coerceAtMost(pageCount)
                val content = group.joinToString("\n\n")
                ChapterEntity(
                    bookId = bookId,
                    chapterIndex = idx,
                    title = if (startPage == endPage) "Seite $startPage" else "Seiten $startPage–$endPage",
                    content = content,
                    wordCount = GermanTextUtils.countWords(content),
                )
            }
            val totalWords = chapters.sumOf { it.wordCount }
            return BookImportResult.Success(
                ImportedBookPayload(
                    book = BookEntity(
                        id = bookId,
                        title = title,
                        author = author,
                        fileUri = uriString,
                        fileType = "PDF",
                        totalWords = totalWords,
                        totalChapters = chapters.size,
                        placeholderStyle = styleIndex,
                    ),
                    chapters = chapters,
                )
            )
        }
    }

    private fun parseEpub(
        bookId: String,
        uriString: String,
        rawBytes: ByteArray,
        fallbackTitle: String,
        styleIndex: Int,
    ): BookImportResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
            var entry = zis.nextEntry
            var totalBytes = 0L
            while (entry != null) {
                if (!entry.isDirectory) {
                    val data = readBytesSafely(zis, maxBytes = 15L * 1024L * 1024L)
                    totalBytes += data.size
                    if (totalBytes > 60L * 1024L * 1024L) {
                        return BookImportResult.Error("EPUB archive is too large to unpack safely.")
                    }
                    entries[entry.name.replace('\\', '/').trimStart('/')] = data
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val containerBytes = entries["META-INF/container.xml"]
            ?: return BookImportResult.Error("Invalid EPUB: missing META-INF/container.xml.")
        val containerDoc = Jsoup.parse(containerBytes.toString(Charsets.UTF_8), "", Parser.xmlParser())
        val opfPath = containerDoc.selectFirst("rootfile")?.attr("full-path")?.replace('\\', '/')?.trimStart('/')
            ?: return BookImportResult.Error("Invalid EPUB: missing OPF rootfile path.")
        val opfBytes = entries[opfPath]
            ?: return BookImportResult.Error("Invalid EPUB: could not locate package document.")
        val opfDir = opfPath.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        val opfDoc = Jsoup.parse(opfBytes.toString(Charsets.UTF_8), "", Parser.xmlParser())

        val title = opfDoc.selectFirst("metadata > dc|title, title")?.text()?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val author = opfDoc.selectFirst("metadata > dc|creator, creator")?.text()?.takeIf { it.isNotBlank() } ?: "Imported EPUB"

        val manifest = mutableMapOf<String, String>()
        var coverHref: String? = null
        val coverMetaId = opfDoc.selectFirst("meta[name=cover]")?.attr("content")

        for (item in opfDoc.select("manifest > item")) {
            val id = item.attr("id")
            val href = item.attr("href")
            val props = item.attr("properties")
            val mediaType = item.attr("media-type")
            if (id.isNotBlank() && href.isNotBlank()) {
                manifest[id] = resolveRelativePath(opfDir, href)
            }
            if (coverHref == null && (props.contains("cover-image") || (coverMetaId != null && id == coverMetaId)) && mediaType.startsWith("image/")) {
                coverHref = resolveRelativePath(opfDir, href)
            }
        }

        // Persist embedded cover if present
        var savedCoverPath: String? = null
        if (coverHref != null) {
            val coverBytes = entries[coverHref]
            if (coverBytes != null && coverBytes.isNotEmpty()) {
                val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
                val ext = coverHref.substringAfterLast('.', "jpg").lowercase()
                val coverFile = File(coversDir, "${bookId}_cover.$ext")
                coverFile.writeBytes(coverBytes)
                savedCoverPath = coverFile.absolutePath
            }
        }

        val chapters = mutableListOf<ChapterEntity>()
        for (itemRef in opfDoc.select("spine > itemref")) {
            val idRef = itemRef.attr("idref")
            val path = manifest[idRef] ?: continue
            val contentBytes = entries[path] ?: entries.entries.firstOrNull { it.key.equals(path, ignoreCase = true) }?.value ?: continue
            val xhtmlDoc = Jsoup.parse(decodeGermanText(contentBytes))
            xhtmlDoc.select("script, style").remove()

            val paragraphs = xhtmlDoc.select("p, h1, h2, h3, blockquote")
                .map { it.text().trim() }
                .filter { it.isNotBlank() }

            val text = if (paragraphs.isNotEmpty()) paragraphs.joinToString("\n\n") else xhtmlDoc.body().text().trim()
            if (GermanTextUtils.countWords(text) < 5) continue

            val heading = xhtmlDoc.selectFirst("h1, h2, h3, title")?.text()?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 90 }
                ?: "Kapitel ${chapters.size + 1}"

            chapters.add(
                ChapterEntity(
                    bookId = bookId,
                    chapterIndex = chapters.size,
                    title = heading,
                    content = text,
                    wordCount = GermanTextUtils.countWords(text),
                )
            )
        }

        if (chapters.isEmpty()) {
            return BookImportResult.Error("No readable chapters found in this EPUB file.")
        }

        val totalWords = chapters.sumOf { it.wordCount }
        return BookImportResult.Success(
            ImportedBookPayload(
                book = BookEntity(
                    id = bookId,
                    title = title,
                    author = author,
                    coverUri = savedCoverPath,
                    fileUri = uriString,
                    fileType = "EPUB",
                    totalWords = totalWords,
                    totalChapters = chapters.size,
                    placeholderStyle = styleIndex,
                ),
                chapters = chapters,
            )
        )
    }

    private fun splitTextIntoChapters(bookId: String, text: String): List<ChapterEntity> {
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val chapterHeaderRegex = Regex("(?m)^\\s*(Kapitel|Teil|Abschnitt|Chapter)\\s+([IVXLC\\d]+[^\\n]{0,60})$")
        val matches = chapterHeaderRegex.findAll(normalized).toList()

        if (matches.size >= 2) {
            val chapters = mutableListOf<ChapterEntity>()
            matches.forEachIndexed { idx, match ->
                val start = match.range.last + 1
                val end = if (idx + 1 < matches.size) matches[idx + 1].range.first else normalized.length
                val content = normalized.substring(start, end).trim()
                if (content.isNotBlank()) {
                    chapters.add(
                        ChapterEntity(
                            bookId = bookId,
                            chapterIndex = chapters.size,
                            title = match.value.trim(),
                            content = content,
                            wordCount = GermanTextUtils.countWords(content),
                        )
                    )
                }
            }
            if (chapters.isNotEmpty()) return chapters
        }

        // Chunk large flat texts into ~1200-word chapters for comfortable reading
        val paragraphs = GermanTextUtils.splitIntoParagraphs(normalized)
        val chapters = mutableListOf<ChapterEntity>()
        val buffer = mutableListOf<String>()
        var wordCount = 0

        for (p in paragraphs) {
            val w = GermanTextUtils.countWords(p)
            if (wordCount + w > 1200 && buffer.isNotEmpty()) {
                chapters.add(
                    ChapterEntity(
                        bookId = bookId,
                        chapterIndex = chapters.size,
                        title = "Abschnitt ${chapters.size + 1}",
                        content = buffer.joinToString("\n\n"),
                        wordCount = wordCount,
                    )
                )
                buffer.clear()
                wordCount = 0
            }
            buffer.add(p)
            wordCount += w
        }
        if (buffer.isNotEmpty()) {
            chapters.add(
                ChapterEntity(
                    bookId = bookId,
                    chapterIndex = chapters.size,
                    title = if (chapters.isEmpty()) "Text" else "Abschnitt ${chapters.size + 1}",
                    content = buffer.joinToString("\n\n"),
                    wordCount = wordCount,
                )
            )
        }
        return chapters
    }

    private fun decodeGermanText(bytes: ByteArray): String {
        // Strip UTF-8 BOM if present
        val offset = if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) 3 else 0
        val utf8 = String(bytes, offset, bytes.size - offset, Charsets.UTF_8)
        // If replacement characters appear, fall back to Windows-1252 / ISO-8859-1 common in German TXT files
        return if (utf8.count { it == '\uFFFD' } > 2) {
            String(bytes, Charset.forName("windows-1252"))
        } else {
            utf8
        }
    }

    private fun resolveRelativePath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#').trimStart('/')
        val combined = "$baseDir$cleanHref".split('/')
        val stack = ArrayDeque<String>()
        for (segment in combined) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(segment)
            }
        }
        return stack.joinToString("/")
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun readBytesSafely(input: java.io.InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("File exceeds maximum supported size.")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
