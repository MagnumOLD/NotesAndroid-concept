package com.magnumold.notes

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Rich document model used only by ordinary notes.
 *
 * It deliberately does not replace Note.blocks: tasks, purchases and other
 * record types keep their existing model and persistence contract.
 */
internal data class NoteDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val blocks: List<DocumentBlock> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

internal sealed interface DocumentBlock {
    val id: String
}

internal data class TextDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val text: String = "",
    val styles: List<InlineTextStyle> = emptyList()
) : DocumentBlock

internal data class HeadingDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val text: String,
    val level: Int = 1,
    val styles: List<InlineTextStyle> = emptyList()
) : DocumentBlock

internal data class ChecklistDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val text: String = "",
    val checked: Boolean = false
) : DocumentBlock

internal enum class DocumentListStyle { BULLET, NUMBERED }

internal data class ListItemDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val text: String = "",
    val style: DocumentListStyle = DocumentListStyle.BULLET,
    val level: Int = 0
) : DocumentBlock

internal data class LinkDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val url: String,
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String? = null,
    val resourceType: String = "web"
) : DocumentBlock

internal data class ImageDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val assetId: String,
    val caption: String = ""
) : DocumentBlock

internal data class DividerDocumentBlock(
    override val id: String = newDocumentBlockId()
) : DocumentBlock

internal data class GroupDocumentBlock(
    override val id: String = newDocumentBlockId(),
    val title: String = "",
    val collapsed: Boolean = false,
    val children: List<DocumentBlock> = emptyList()
) : DocumentBlock

internal enum class InlineTextStyleType { BOLD, ITALIC, STRIKETHROUGH }

 /**
  * Offsets are UTF-16 indices, matching Android Editable/Spannable offsets.
  * The end offset is exclusive.
  */
internal data class InlineTextStyle(
    val start: Int,
    val end: Int,
    val type: InlineTextStyleType
)

internal fun newDocumentBlockId(): String = UUID.randomUUID().toString()

internal object NoteLinkFactory {
    /**
     * Accepts pasted URLs with or without a scheme. Only web links are allowed;
     * this keeps arbitrary intent schemes out of note content.
     */
    fun create(rawUrl: String): LinkDocumentBlock? {
        val input = rawUrl.trim()
        if (input.isEmpty()) return null
        val normalized = if ("://" in input) input else "https://$input"
        val uri = runCatching { java.net.URI(normalized).normalize() }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        if (scheme !in setOf("http", "https") || host.isBlank() || uri.userInfo != null) return null

        val isYouTube = host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
        val isVimeo = host == "vimeo.com" || host.endsWith(".vimeo.com")
        val youtubeId = if (isYouTube) {
            when {
                host == "youtu.be" -> uri.path.trim('/').substringBefore('/').takeIf { it.isNotBlank() }
                uri.path == "/watch" -> uri.rawQuery?.split('&')?.firstOrNull { it.substringBefore('=') == "v" }?.substringAfter('=', "")
                uri.path.startsWith("/shorts/") -> uri.path.removePrefix("/shorts/").substringBefore('/')
                uri.path.startsWith("/embed/") -> uri.path.removePrefix("/embed/").substringBefore('/')
                uri.path.startsWith("/live/") -> uri.path.removePrefix("/live/").substringBefore('/')
                else -> null
            }?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,20}")) }
        } else null
        return LinkDocumentBlock(
            url = uri.toASCIIString(),
            title = when {
                isYouTube -> "YouTube"
                isVimeo -> "Видео"
                else -> host
            },
            thumbnailUrl = youtubeId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" },
            resourceType = when {
                isYouTube -> "youtube"
                isVimeo -> "video"
                else -> "web"
            }
        )
    }
}

internal object NoteDocumentOperations {
    const val MAX_GROUP_DEPTH = 8

    fun validate(document: NoteDocument): List<String> {
        val errors = mutableListOf<String>()
        if (document.schemaVersion !in 1..NoteDocument.CURRENT_SCHEMA_VERSION) {
            errors += "Unsupported document schema version: ${document.schemaVersion}"
        }
        val ids = mutableSetOf<String>()
        fun visit(blocks: List<DocumentBlock>, depth: Int) {
            if (depth > MAX_GROUP_DEPTH) errors += "Group nesting exceeds $MAX_GROUP_DEPTH levels"
            blocks.forEach { block ->
                if (block.id.isBlank()) errors += "Block ID must not be blank"
                else if (!ids.add(block.id)) errors += "Duplicate block ID: ${block.id}"
                when (block) {
                    is TextDocumentBlock -> validateStyles(block.text, block.styles, errors)
                    is HeadingDocumentBlock -> {
                        if (block.level !in 1..3) errors += "Heading level must be between 1 and 3"
                        validateStyles(block.text, block.styles, errors)
                    }
                    is ChecklistDocumentBlock -> Unit
                    is ListItemDocumentBlock -> if (block.level !in 0..8) {
                        errors += "List level must be between 0 and 8"
                    }
                    is LinkDocumentBlock -> if (block.url.isBlank()) errors += "Link URL must not be blank"
                    is ImageDocumentBlock -> if (block.assetId.isBlank()) errors += "Image asset ID must not be blank"
                    is DividerDocumentBlock -> Unit
                    is GroupDocumentBlock -> visit(block.children, depth + 1)
                }
            }
        }
        visit(document.blocks, 0)
        return errors
    }

    fun requireValid(document: NoteDocument): NoteDocument {
        val errors = validate(document)
        require(errors.isEmpty()) { errors.joinToString("; ") }
        return document
    }

    /** Rich-only blocks must keep an otherwise empty note alive in local storage and backups. */
    fun hasContent(document: NoteDocument): Boolean = document.blocks.any(::blockHasContent)

    private fun blockHasContent(block: DocumentBlock): Boolean = when (block) {
        is TextDocumentBlock -> block.text.isNotBlank()
        is HeadingDocumentBlock -> block.text.isNotBlank()
        is ChecklistDocumentBlock -> block.text.isNotBlank()
        is ListItemDocumentBlock -> block.text.isNotBlank()
        is LinkDocumentBlock -> block.url.isNotBlank() || block.title.isNotBlank() || block.description.isNotBlank()
        is ImageDocumentBlock -> block.assetId.isNotBlank() || block.caption.isNotBlank()
        is DividerDocumentBlock -> true
        is GroupDocumentBlock -> block.title.isNotBlank() || block.children.any(::blockHasContent)
    }

    fun matchesSearch(document: NoteDocument, query: String): Boolean {
        if (query.isBlank()) return false
        fun matches(block: DocumentBlock): Boolean = when (block) {
            is TextDocumentBlock -> block.text.contains(query, ignoreCase = true)
            is HeadingDocumentBlock -> block.text.contains(query, ignoreCase = true)
            is ChecklistDocumentBlock -> block.text.contains(query, ignoreCase = true)
            is ListItemDocumentBlock -> block.text.contains(query, ignoreCase = true)
            is LinkDocumentBlock -> listOf(block.url, block.title, block.description)
                .any { it.contains(query, ignoreCase = true) }
            is ImageDocumentBlock -> block.caption.contains(query, ignoreCase = true)
            is DividerDocumentBlock -> false
            is GroupDocumentBlock -> block.title.contains(query, ignoreCase = true) ||
                block.children.any(::matches)
        }
        return document.blocks.any(::matches)
    }

    private fun validateStyles(text: String, styles: List<InlineTextStyle>, errors: MutableList<String>) {
        styles.forEach { style ->
            if (style.start < 0 || style.end <= style.start || style.end > text.length) {
                errors += "Invalid style range ${style.start}..${style.end} for text length ${text.length}"
            }
        }
    }

    fun insert(document: NoteDocument, index: Int, block: DocumentBlock): NoteDocument {
        require(index in 0..document.blocks.size)
        return document.copy(blocks = document.blocks.toMutableList().apply { add(index, block) })
            .also(::requireValid)
    }

    fun replace(document: NoteDocument, blockId: String, replacement: DocumentBlock): NoteDocument {
        require(replacement.id == blockId) { "Replacing a block must preserve its ID" }
        var found = false
        fun update(blocks: List<DocumentBlock>): List<DocumentBlock> = blocks.map { block ->
            when {
                block.id == blockId -> { found = true; replacement }
                block is GroupDocumentBlock -> block.copy(children = update(block.children))
                else -> block
            }
        }
        val result = document.copy(blocks = update(document.blocks))
        require(found) { "Unknown block ID: $blockId" }
        return result.also(::requireValid)
    }

    fun remove(document: NoteDocument, blockId: String): NoteDocument {
        var found = false
        fun update(blocks: List<DocumentBlock>): List<DocumentBlock> = blocks.mapNotNull { block ->
            if (block.id == blockId) {
                found = true
                null
            } else if (block is GroupDocumentBlock) {
                block.copy(children = update(block.children))
            } else block
        }
        val result = document.copy(blocks = update(document.blocks))
        require(found) { "Unknown block ID: $blockId" }
        return result.also(::requireValid)
    }

    fun move(document: NoteDocument, blockId: String, targetIndex: Int): NoteDocument {
        require(targetIndex in 0 until document.blocks.size)
        val sourceIndex = document.blocks.indexOfFirst { it.id == blockId }
        require(sourceIndex >= 0) { "Unknown top-level block ID: $blockId" }
        val reordered = document.blocks.toMutableList()
        val moved = reordered.removeAt(sourceIndex)
        reordered.add(targetIndex.coerceIn(0, reordered.size), moved)
        return document.copy(blocks = reordered).also(::requireValid)
    }

    fun setChecklistChecked(document: NoteDocument, blockId: String, checked: Boolean): NoteDocument {
        val block = find(document, blockId) as? ChecklistDocumentBlock
            ?: throw IllegalArgumentException("Not a checklist block: $blockId")
        return replace(document, blockId, block.copy(checked = checked))
    }

    fun find(document: NoteDocument, blockId: String): DocumentBlock? {
        fun search(blocks: List<DocumentBlock>): DocumentBlock? {
            blocks.forEach { block ->
                if (block.id == blockId) return block
                if (block is GroupDocumentBlock) search(block.children)?.let { return it }
            }
            return null
        }
        return search(document.blocks)
    }

    fun fromLegacy(blocks: List<NoteBlock>): NoteDocument = NoteDocument(
        blocks = blocks.map { legacy ->
            if (legacy.isChecklist) ChecklistDocumentBlock(
                id = legacy.id,
                text = legacy.text,
                checked = legacy.checked
            ) else TextDocumentBlock(id = legacy.id, text = legacy.text)
        }.ifEmpty { listOf(TextDocumentBlock()) }
    )

    /**
     * Compatibility projection for existing card previews and search.
     * Rich-only content is intentionally omitted rather than encoded as fake
     * NoteBlock markers that could leak into other record types.
     */
    fun toLegacyBlocks(document: NoteDocument): List<NoteBlock> {
        val result = mutableListOf<NoteBlock>()
        fun append(blocks: List<DocumentBlock>) {
            blocks.forEach { block ->
                when (block) {
                    is TextDocumentBlock -> result += NoteBlock(text = block.text, id = block.id)
                    is HeadingDocumentBlock -> result += NoteBlock(text = block.text, id = block.id)
                    is ChecklistDocumentBlock -> result += NoteBlock(
                        text = block.text, checked = block.checked, isChecklist = true, id = block.id
                    )
                    is ListItemDocumentBlock -> result += NoteBlock(text = block.text, id = block.id)
                    is GroupDocumentBlock -> append(block.children)
                    is LinkDocumentBlock -> if (block.title.isNotBlank() || block.url.isNotBlank()) {
                        result += NoteBlock(text = block.title.ifBlank { block.url }, id = block.id)
                    }
                    is ImageDocumentBlock -> if (block.caption.isNotBlank()) {
                        result += NoteBlock(text = block.caption, id = block.id)
                    }
                    is DividerDocumentBlock -> Unit
                }
            }
        }
        append(document.blocks)
        return result.ifEmpty { listOf(NoteBlock()) }
    }
}

internal object NoteDocumentJsonCodec {
    fun toJson(document: NoteDocument): JSONObject {
        NoteDocumentOperations.requireValid(document)
        return JSONObject()
            .put("schemaVersion", document.schemaVersion)
            .put("blocks", blocksToJson(document.blocks))
    }

    fun fromJson(json: JSONObject): NoteDocument {
        val version = json.optInt("schemaVersion", 1)
        require(version == 1) { "Unsupported document schema version: $version" }
        val array = json.optJSONArray("blocks") ?: JSONArray()
        val document = NoteDocument(version, parseBlocks(array))
        return NoteDocumentOperations.requireValid(document)
    }

    private fun blocksToJson(blocks: List<DocumentBlock>): JSONArray = JSONArray().apply {
        blocks.forEach { block ->
            val json = JSONObject().put("id", block.id)
            when (block) {
                is TextDocumentBlock -> json.put("type", "text")
                    .put("text", block.text).put("styles", stylesToJson(block.styles))
                is HeadingDocumentBlock -> json.put("type", "heading")
                    .put("text", block.text).put("level", block.level)
                    .put("styles", stylesToJson(block.styles))
                is ChecklistDocumentBlock -> json.put("type", "checklist")
                    .put("text", block.text).put("checked", block.checked)
                is ListItemDocumentBlock -> json.put("type", "list_item")
                    .put("text", block.text).put("style", block.style.name).put("level", block.level)
                is LinkDocumentBlock -> json.put("type", "link").put("url", block.url)
                    .put("title", block.title).put("description", block.description)
                    .put("thumbnailUrl", block.thumbnailUrl ?: JSONObject.NULL)
                    .put("resourceType", block.resourceType)
                is ImageDocumentBlock -> json.put("type", "image")
                    .put("assetId", block.assetId).put("caption", block.caption)
                is DividerDocumentBlock -> json.put("type", "divider")
                is GroupDocumentBlock -> json.put("type", "group").put("title", block.title)
                    .put("collapsed", block.collapsed).put("children", blocksToJson(block.children))
            }
            put(json)
        }
    }

    private fun stylesToJson(styles: List<InlineTextStyle>) = JSONArray().apply {
        styles.forEach { style ->
            put(JSONObject().put("start", style.start).put("end", style.end).put("type", style.type.name))
        }
    }

    private fun parseBlocks(array: JSONArray): List<DocumentBlock> =
        (0 until array.length()).map { index ->
            val json = array.getJSONObject(index)
            val id = json.optString("id").ifBlank { newDocumentBlockId() }
            when (json.getString("type")) {
                "text" -> TextDocumentBlock(id, json.optString("text"), parseStyles(json.optJSONArray("styles")))
                "heading" -> HeadingDocumentBlock(
                    id, json.optString("text"), json.optInt("level", 1),
                    parseStyles(json.optJSONArray("styles"))
                )
                "checklist" -> ChecklistDocumentBlock(id, json.optString("text"), json.optBoolean("checked"))
                "list_item" -> ListItemDocumentBlock(
                    id, json.optString("text"),
                    runCatching { DocumentListStyle.valueOf(json.optString("style")) }
                        .getOrDefault(DocumentListStyle.BULLET),
                    json.optInt("level", 0)
                )
                "link" -> LinkDocumentBlock(
                    id, json.getString("url"), json.optString("title"), json.optString("description"),
                    if (json.isNull("thumbnailUrl")) null else json.optString("thumbnailUrl"),
                    json.optString("resourceType", "web")
                )
                "image" -> ImageDocumentBlock(id, json.getString("assetId"), json.optString("caption"))
                "divider" -> DividerDocumentBlock(id)
                "group" -> GroupDocumentBlock(
                    id, json.optString("title"), json.optBoolean("collapsed"),
                    parseBlocks(json.optJSONArray("children") ?: JSONArray())
                )
                else -> throw IllegalArgumentException("Unknown document block type at index $index")
            }
        }

    private fun parseStyles(array: JSONArray?): List<InlineTextStyle> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            InlineTextStyle(
                item.getInt("start"), item.getInt("end"),
                InlineTextStyleType.valueOf(item.getString("type"))
            )
        }
    }
}
