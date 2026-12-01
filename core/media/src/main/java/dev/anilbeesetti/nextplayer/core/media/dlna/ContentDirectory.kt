package dev.anilbeesetti.nextplayer.core.media.dlna

/** A folder or a playable file on a media server. */
data class DlnaEntry(
    val id: String,
    val title: String,
    val isFolder: Boolean,
    /** Where to play the file from; null for folders. */
    val url: String? = null,
    val mimeType: String? = null,
    val durationMs: Long? = null,
)

/** The id of a media server's top folder. */
const val DLNA_ROOT_ID = "0"

/**
 * Lists the folders, videos and music in the folder [objectId] of a media server's content
 * directory, asking for it in pages. Pictures and other files are left out.
 */
suspend fun browseContentDirectory(directory: UpnpService, objectId: String): List<DlnaEntry> {
    val entries = mutableListOf<DlnaEntry>()
    var start = 0
    while (true) {
        val page = parseBrowseResponse(
            soapAction(
                service = directory,
                action = "Browse",
                arguments = browseArguments(
                    objectId,
                    start,
                ),
            ),
        )
        entries += page.entries
        start += page.returned
        if (page.returned == 0 || start >= page.total) return entries
    }
}

internal fun browseArguments(objectId: String, start: Int): String =
    "<ObjectID>${objectId.xmlEscaped()}</ObjectID>" +
        "<BrowseFlag>BrowseDirectChildren</BrowseFlag>" +
        "<Filter>*</Filter>" +
        "<StartingIndex>$start</StartingIndex>" +
        "<RequestedCount>$PAGE_SIZE</RequestedCount>" +
        "<SortCriteria></SortCriteria>"

internal data class BrowsePage(val entries: List<DlnaEntry>, val returned: Int, val total: Int)

internal fun parseBrowseResponse(soap: String): BrowsePage {
    var didl = ""
    var returned = 0
    var total = 0
    soap.forEachElement { name, text ->
        when (name) {
            "Result" -> didl = text
            "NumberReturned" -> returned = text.toIntOrNull() ?: 0
            "TotalMatches" -> total = text.toIntOrNull() ?: 0
        }
    }
    return BrowsePage(
        entries = if (didl.isEmpty()) emptyList() else parseDidl(didl),
        returned = returned,
        total = total,
    )
}

/** Folders, and items with a resource that can be fetched over HTTP as video or audio. */
internal fun parseDidl(didl: String): List<DlnaEntry> {
    val entries = mutableListOf<DlnaEntry>()
    var id: String? = null
    var isFolder = false
    var title: String? = null
    var url: String? = null
    var mimeType: String? = null
    var durationMs: Long? = null
    var resourceInfo: String? = null
    var resourceDuration: String? = null
    didl.forEachElement(
        onStart = { name, attribute ->
            when (name) {
                "container", "item" -> {
                    id = attribute("id")
                    isFolder = name == "container"
                    title = null
                    url = null
                    mimeType = null
                    durationMs = null
                }

                "res" -> {
                    resourceInfo = attribute("protocolInfo")
                    resourceDuration = attribute("duration")
                }
            }
        },
        onEnd = { name ->
            if (name != "container" && name != "item") return@forEachElement
            val entryId = id ?: return@forEachElement
            val entryTitle = title ?: return@forEachElement
            if (isFolder || url != null) {
                entries += DlnaEntry(
                    id = entryId,
                    title = entryTitle,
                    isFolder = isFolder,
                    url = url,
                    mimeType = mimeType,
                    durationMs = durationMs,
                )
            }
            id = null
        },
    ) { name, text ->
        when (name) {
            "title" -> if (title == null) title = text

            "res" -> {
                // protocolInfo looks like "http-get:*:video/mp4:DLNA.ORG_PN=...".
                val parts = resourceInfo?.split(':').orEmpty()
                val mime = parts.getOrNull(2)
                val playable =
                    mime?.startsWith("video/") == true || mime?.startsWith("audio/") == true
                if (url == null && parts.firstOrNull() == "http-get" && playable) {
                    url = text
                    mimeType = mime
                    durationMs = resourceDuration?.let(::parseDlnaDuration)
                }
            }
        }
    }
    return entries
}

/** `H:MM:SS.mmm`, as DIDL-Lite writes durations, in milliseconds. */
internal fun parseDlnaDuration(text: String): Long? {
    val parts = text.split(':')
    if (parts.size != 3) return null
    val hours = parts[0].toLongOrNull() ?: return null
    val minutes = parts[1].toLongOrNull() ?: return null
    val seconds = parts[2].toDoubleOrNull() ?: return null
    return (hours * 3_600 + minutes * 60) * 1_000 + (seconds * 1_000).toLong()
}

private const val PAGE_SIZE = 200
