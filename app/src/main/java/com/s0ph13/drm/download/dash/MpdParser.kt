package com.s0ph13.drm.download.dash

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.ceil

data class DashSegment(val url: String, val range: LongRange? = null)

data class DashSegmentBase(
    val url: String,
    val indexRange: LongRange?,
    val initialization: DashSegment?
)

data class DashRepresentation(
    val id: String?,
    val bandwidth: Long,
    val mimeType: String?,
    val codecs: String?,
    val baseUrl: String,
    val initialization: DashSegment?,
    val segments: List<DashSegment>,
    val segmentBase: DashSegmentBase? = null
)

data class DashManifest(
    val video: List<DashRepresentation>,
    val audio: List<DashRepresentation>
) {
    fun bestVideo(): DashRepresentation? = video.maxByOrNull { it.bandwidth }

    fun bestAudio(): DashRepresentation? = audio.maxByOrNull { it.bandwidth }
}

/** Parses a DASH MPD into the highest-quality video and audio representations. */
object MpdParser {
    fun parse(xml: String, manifestUrl: String): DashManifest {
        val document = parseDocument(xml)
        val mpd = document.documentElement ?: error("MPD has no root element")
        val manifestBase = resolve(manifestUrl, childText(mpd, "BaseURL"))
        val presentationDuration = parseIsoDuration(mpd.getAttribute("mediaPresentationDuration"))
        val periods = childElements(mpd, "Period").ifEmpty { listOf(mpd) }

        val video = mutableListOf<DashRepresentation>()
        val audio = mutableListOf<DashRepresentation>()

        periods.forEach { period ->
            val periodBase = resolve(manifestBase, childText(period, "BaseURL"))
            val periodDuration = parseIsoDuration(period.getAttribute("duration"))
                ?: presentationDuration
            childElements(period, "AdaptationSet").forEach { adaptation ->
                val adaptationBase = resolve(periodBase, childText(adaptation, "BaseURL"))
                val adaptationMime = adaptation.getAttribute("mimeType").takeIf { it.isNotBlank() }
                val adaptationContentType = adaptation.getAttribute("contentType")
                childElements(adaptation, "Representation").forEach { representation ->
                    val mime = representation.getAttribute("mimeType")
                        .takeIf { it.isNotBlank() } ?: adaptationMime
                    val contentType = contentType(
                        adaptationContentType,
                        mime,
                        representation.getAttribute("codecs")
                    ) ?: return@forEach
                    val repBase = resolve(adaptationBase, childText(representation, "BaseURL"))
                    val bandwidth = representation.getAttribute("bandwidth").toLongOrNull() ?: 0L
                    val plan = segmentPlan(
                        representation,
                        adaptation,
                        period,
                        repBase,
                        periodDuration
                    )
                    val rep = DashRepresentation(
                        id = representation.getAttribute("id").takeIf { it.isNotBlank() },
                        bandwidth = bandwidth,
                        mimeType = mime,
                        codecs = representation.getAttribute("codecs")
                            .takeIf { it.isNotBlank() }
                            ?: adaptation.getAttribute("codecs").takeIf { it.isNotBlank() },
                        baseUrl = repBase,
                        initialization = plan.initialization,
                        segments = plan.segments,
                        segmentBase = plan.segmentBase
                    )
                    when (contentType) {
                        "video" -> video += rep
                        "audio" -> audio += rep
                    }
                }
            }
        }
        return DashManifest(video, audio)
    }

    private data class SegmentPlan(
        val initialization: DashSegment?,
        val segments: List<DashSegment>,
        val segmentBase: DashSegmentBase? = null
    )

    private fun segmentPlan(
        representation: Element,
        adaptation: Element,
        period: Element,
        repBase: String,
        periodDuration: Double?
    ): SegmentPlan {
        val levels = listOf(representation, adaptation, period)
        levels.forEach { level ->
            childElement(level, "SegmentTemplate")?.let { template ->
                return templatePlan(representation, levels, repBase, periodDuration)
            }
            childElement(level, "SegmentList")?.let { list ->
                return listPlan(list, repBase)
            }
            childElement(level, "SegmentBase")?.let { base ->
                return basePlan(base, repBase)
            }
        }
        return SegmentPlan(null, emptyList())
    }

    private fun templatePlan(
        representation: Element,
        levels: List<Element>,
        repBase: String,
        periodDuration: Double?
    ): SegmentPlan {
        val templates = levels.mapNotNull { childElement(it, "SegmentTemplate") }
        val mediaTemplate = templateAttribute("media", templates)
            ?: return SegmentPlan(null, emptyList())
        val timescale = templateAttribute("timescale", templates)?.toLongOrNull() ?: 1L
        val startNumber = templateAttribute("startNumber", templates)?.toLongOrNull() ?: 1L
        val presentationTimeOffset =
            templateAttribute("presentationTimeOffset", templates)?.toLongOrNull() ?: 0L
        val initTemplate = templateAttribute("initialization", templates)
        val initialization = initTemplate?.let {
            DashSegment(resolve(repBase, expand(it, representation, startNumber, presentationTimeOffset)))
        }

        val timeline = templates.firstNotNullOfOrNull { templateElement ->
            childElement(templateElement, "SegmentTimeline")
        }
        val segments = mutableListOf<DashSegment>()
        if (timeline != null) {
            var time = 0L
            var number = startNumber
            childElements(timeline, "S").forEach { sample ->
                sample.getAttribute("t").toLongOrNull()?.let { time = it }
                val duration = sample.getAttribute("d").toLongOrNull() ?: return@forEach
                val repeat = sample.getAttribute("r").toIntOrNull() ?: 0
                repeat((if (repeat < 0) 1 else repeat + 1).coerceAtMost(MAX_SEGMENTS)) {
                    val url = expand(mediaTemplate, representation, number, time)
                    segments += DashSegment(resolve(repBase, url))
                    number++
                    time += duration
                }
            }
        } else {
            val duration = templateAttribute("duration", templates)?.toLongOrNull()
            val segmentSeconds = if (duration != null && timescale > 0) {
                duration.toDouble() / timescale
            } else {
                0.0
            }
            val count = if (segmentSeconds > 0.0 && periodDuration != null && periodDuration > 0.0) {
                ceil(periodDuration / segmentSeconds).toInt().coerceIn(1, MAX_SEGMENTS)
            } else {
                1
            }
            repeat(count) { index ->
                val number = startNumber + index
                val time = presentationTimeOffset + index * (duration ?: 0L)
                val url = expand(mediaTemplate, representation, number, time)
                segments += DashSegment(resolve(repBase, url))
            }
        }
        return SegmentPlan(initialization, segments)
    }

    private fun listPlan(list: Element, repBase: String): SegmentPlan {
        val initialization = childElement(list, "Initialization")?.let { init ->
            val source = init.getAttribute("sourceURL").takeIf { it.isNotBlank() }
            DashSegment(resolve(repBase, source ?: repBase), parseRange(init.getAttribute("range")))
        }
        val segments = childElements(list, "SegmentURL").map { segment ->
            val media = segment.getAttribute("media").takeIf { it.isNotBlank() }
            val url = resolve(repBase, media ?: repBase)
            DashSegment(url, parseRange(segment.getAttribute("mediaRange")))
        }
        return SegmentPlan(initialization, segments)
    }

    private fun basePlan(base: Element, repBase: String): SegmentPlan {
        val initialization = childElement(base, "Initialization")?.let { init ->
            val source = init.getAttribute("sourceURL").takeIf { it.isNotBlank() }
            DashSegment(resolve(repBase, source ?: repBase), parseRange(init.getAttribute("range")))
        }
        val indexRange = parseRange(base.getAttribute("indexRange"))
        return SegmentPlan(
            initialization = null,
            segments = emptyList(),
            segmentBase = DashSegmentBase(repBase, indexRange, initialization)
        )
    }

    private fun templateAttribute(name: String, templates: List<Element>): String? =
        templates.firstNotNullOfOrNull { template ->
            template.getAttribute(name).takeIf { it.isNotBlank() }
        }

    private fun expand(
        template: String,
        representation: Element,
        number: Long,
        time: Long
    ): String {
        val expanded = TEMPLATE_TOKEN.replace(template) { match ->
            val name = match.groupValues[1]
            val width = match.groupValues[2].toIntOrNull()
            val value = when (name) {
                "RepresentationID" -> representation.getAttribute("id")
                "Bandwidth" -> representation.getAttribute("bandwidth")
                "Number" -> number.toString()
                "Time" -> time.toString()
                else -> match.value
            }
            if (width != null) value.padStart(width, '0') else value
        }
        return expanded.replace("$$", "$")
    }

    private fun contentType(rawContentType: String?, mime: String?, codecs: String?): String? {
        rawContentType?.lowercase()?.let {
            if (it == "video" || it == "audio") return it
        }
        mime?.lowercase()?.let {
            if (it.startsWith("video/")) return "video"
            if (it.startsWith("audio/")) return "audio"
        }
        val codec = codecs?.lowercase().orEmpty()
        if (codec.contains("avc") || codec.contains("hvc") || codec.contains("hev") ||
            codec.contains("vp0") || codec.contains("av01")
        ) {
            return "video"
        }
        if (codec.contains("mp4a") || codec.contains("ac-3") || codec.contains("ec-3") ||
            codec.contains("opus")
        ) {
            return "audio"
        }
        return null
    }

    private fun parseRange(raw: String): LongRange? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        val start = value.substringBefore('-').toLongOrNull() ?: return null
        val end = value.substringAfter('-', "").toLongOrNull() ?: return null
        if (start < 0 || end < start) return null
        return start..end
    }

    private fun parseIsoDuration(raw: String): Double? {
        if (raw.isBlank()) return null
        val match = ISO_DURATION.matchEntire(raw.trim()) ?: return null
        val days = match.groupValues[1].toDoubleOrNull() ?: 0.0
        val hours = match.groupValues[2].toDoubleOrNull() ?: 0.0
        val minutes = match.groupValues[3].toDoubleOrNull() ?: 0.0
        val seconds = match.groupValues[4].toDoubleOrNull() ?: 0.0
        return days * 86_400 + hours * 3_600 + minutes * 60 + seconds
    }

    private fun parseDocument(xml: String): Document {
        val factory = DocumentBuilderFactory.newInstance()
        runCatching {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        factory.isExpandEntityReferences = false
        return factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    }

    private fun childElements(parent: Element, name: String): List<Element> {
        val nodes = parent.childNodes
        return buildList {
            for (index in 0 until nodes.length) {
                val node = nodes.item(index)
                if (node.nodeType == Node.ELEMENT_NODE && localName(node) == name) {
                    add(node as Element)
                }
            }
        }
    }

    private fun childElement(parent: Element, name: String): Element? =
        childElements(parent, name).firstOrNull()

    private fun childText(parent: Element, name: String): String? =
        childElement(parent, name)?.textContent?.trim()?.takeIf { it.isNotEmpty() }

    private fun localName(node: Node): String =
        (node.localName ?: node.nodeName).substringAfter(':')

    private fun resolve(base: String, reference: String?): String {
        val value = reference?.trim()?.takeIf { it.isNotEmpty() } ?: return base
        return base.toHttpUrlOrNull()?.resolve(value)?.toString() ?: value
    }

    private val TEMPLATE_TOKEN = Regex("""\$([A-Za-z]+)(?:%0?(\d+)d)?\$""")
    private val ISO_DURATION = Regex(
        """P(?:(\d+(?:\.\d+)?)D)?(?:T(?:(\d+(?:\.\d+)?)H)?(?:(\d+(?:\.\d+)?)M)?(?:(\d+(?:\.\d+)?)S)?)?"""
    )
    private const val MAX_SEGMENTS = 10_000
}
