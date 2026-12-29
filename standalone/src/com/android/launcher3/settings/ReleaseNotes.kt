package com.android.launcher3.settings

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.R
import java.util.Locale

internal data class ReleaseBlock(
    val isBullet: Boolean,
    val text: String,
)

internal data class ReleaseSection(
    val title: String,
    val blocks: List<ReleaseBlock>,
)

internal data class ReleaseNotesDoc(
    val headline: String = "",
    val intro: List<String> = emptyList(),
    val sections: List<ReleaseSection> = emptyList(),
) {
    val isEmpty: Boolean
        get() = headline.isBlank() && intro.isEmpty() && sections.isEmpty()
}

internal enum class InlineStyle { BOLD, ITALIC, CODE, LINK }

internal data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyle,
    val url: String? = null,
)

internal data class ParsedInline(
    val text: String,
    val spans: List<InlineSpan>,
)

/**
 * Parses structured Markdown release notes into user-facing sections while excluding
 * developer verification notes, APK hashes, migration blocks, and older release histories.
 */
internal object ReleaseNotesParser {
    private const val START_MARKER = "<!-- user-notes-start -->"
    private const val END_MARKER = "<!-- user-notes-end -->"

    private val excludedHeadings = setOf(
        "verification",
        "apk sha-256",
        "sha-256",
        "checksum",
        "checksums",
        "hashes",
        "integrity",
        "upgrading from a private build",
        "private build migration",
        "internal testing",
        "testing",
        "test report",
        "developer notes",
        "developer verification",
        "technical details",
        "build info",
        "platform limits",
        "backup scope",
        "usage notes",
    )

    private val sha256Pattern = Regex("(?i)^(?:apk\\s+)?sha-?256:?\\s*$")
    private val hexDigestPattern = Regex("^[`'\"]?(?:sha256:)?[a-fA-F0-9]{64}[`'\"]?$")

    fun parse(raw: String?): ReleaseNotesDoc {
        if (raw.isNullOrBlank()) return ReleaseNotesDoc()
        val scoped = extractUserScopedBlock(raw)
        var headline = ""
        val intro = mutableListOf<String>()
        val sections = mutableListOf<ReleaseSection>()

        var currentTitle: String? = null
        var currentBlocks = mutableListOf<ReleaseBlock>()
        var skippingSection = false
        var seenTopHeading = false
        val paragraphBuffer = StringBuilder()

        fun flushParagraph() {
            val text = paragraphBuffer.toString().trim()
            paragraphBuffer.setLength(0)
            if (text.isEmpty() || skippingSection) return
            if (sha256Pattern.matches(text) || hexDigestPattern.matches(text)) return
            if (currentTitle == null) {
                intro.add(text)
            } else {
                currentBlocks.add(ReleaseBlock(isBullet = false, text = text))
            }
        }

        fun flushSection() {
            flushParagraph()
            val title = currentTitle
            if (title != null && !skippingSection && currentBlocks.isNotEmpty()) {
                sections.add(ReleaseSection(title, currentBlocks.toList()))
            }
            currentTitle = null
            currentBlocks = mutableListOf()
        }

        for (rawLine in scoped.replace("\r\n", "\n").split('\n')) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("<!--") && trimmed.endsWith("-->")) continue

            // Stop if a horizontal rule separates older release history or technical footer.
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
                if (seenTopHeading || sections.isNotEmpty()) break
                continue
            }

            if (trimmed.startsWith("# ") && !trimmed.startsWith("## ")) {
                if (seenTopHeading || sections.isNotEmpty()) {
                    // Do not include older release history sections.
                    break
                }
                seenTopHeading = true
                headline = trimmed.removePrefix("# ").trim()
                continue
            }

            if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
                flushSection()
                val title = trimmed.trimStart('#').trim()
                val normalized = title.lowercase(Locale.ROOT)
                skippingSection = isExcludedHeading(normalized)
                if (!skippingSection) {
                    currentTitle = title
                }
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }

            if (skippingSection) continue
            if (sha256Pattern.matches(trimmed) || hexDigestPattern.matches(trimmed)) {
                flushParagraph()
                continue
            }

            val bulletText = extractBullet(trimmed)
            if (bulletText != null) {
                flushParagraph()
                if (!hexDigestPattern.matches(bulletText)) {
                    if (currentTitle == null) {
                        currentTitle = "Highlights"
                    }
                    currentBlocks.add(ReleaseBlock(isBullet = true, text = bulletText))
                }
            } else {
                if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append(' ')
                paragraphBuffer.append(trimmed)
            }
        }
        flushSection()

        return ReleaseNotesDoc(headline = headline, intro = intro, sections = sections)
    }

    private fun extractUserScopedBlock(raw: String): String {
        val start = raw.indexOf(START_MARKER)
        if (start < 0) return raw
        val contentStart = start + START_MARKER.length
        val end = raw.indexOf(END_MARKER, contentStart)
        return if (end > contentStart) raw.substring(contentStart, end) else raw.substring(contentStart)
    }

    private fun isExcludedHeading(normalized: String): Boolean {
        if (normalized in excludedHeadings) return true
        return normalized.contains("sha-256") ||
            normalized.contains("sha256") ||
            normalized.contains("checksum") ||
            normalized.contains("private build") ||
            normalized.contains("verification") ||
            normalized.contains("internal testing")
    }

    private fun extractBullet(trimmed: String): String? = when {
        trimmed.startsWith("- ") -> trimmed.substring(2).trim()
        trimmed.startsWith("* ") -> trimmed.substring(2).trim()
        trimmed.startsWith("• ") -> trimmed.substring(2).trim()
        else -> null
    }

    /** Parses inline Markdown (**bold**, *italic*, `code`, [label](url)) into clean text + spans. */
    fun parseInline(input: String): ParsedInline {
        val out = StringBuilder()
        val spans = mutableListOf<InlineSpan>()
        var i = 0
        val len = input.length

        while (i < len) {
            when {
                // Markdown link [label](url)
                input[i] == '[' -> {
                    val closeBracket = input.indexOf(']', i + 1)
                    if (closeBracket > i + 1 && closeBracket + 1 < len && input[closeBracket + 1] == '(') {
                        val closeParen = input.indexOf(')', closeBracket + 2)
                        if (closeParen > closeBracket + 2) {
                            val label = input.substring(i + 1, closeBracket)
                            val url = input.substring(closeBracket + 2, closeParen).trim()
                            val start = out.length
                            out.append(label)
                            val end = out.length
                            if (url.startsWith("https://") || url.startsWith("http://")) {
                                spans.add(InlineSpan(start, end, InlineStyle.LINK, url))
                            }
                            i = closeParen + 1
                            continue
                        }
                    }
                    out.append(input[i++])
                }
                // Bold **text** or __text__
                (input.startsWith("**", i) || input.startsWith("__", i)) -> {
                    val delim = input.substring(i, i + 2)
                    val endIdx = input.indexOf(delim, i + 2)
                    if (endIdx > i + 2) {
                        val inner = parseInline(input.substring(i + 2, endIdx))
                        val base = out.length
                        out.append(inner.text)
                        spans.add(InlineSpan(base, out.length, InlineStyle.BOLD))
                        for (s in inner.spans) {
                            spans.add(s.copy(start = base + s.start, end = base + s.end))
                        }
                        i = endIdx + 2
                    } else {
                        i += 2
                    }
                }
                // Inline code `text`
                input[i] == '`' -> {
                    val endIdx = input.indexOf('`', i + 1)
                    if (endIdx > i + 1) {
                        val start = out.length
                        out.append(input.substring(i + 1, endIdx))
                        spans.add(InlineSpan(start, out.length, InlineStyle.CODE))
                        i = endIdx + 1
                    } else {
                        i++
                    }
                }
                // Italic *text*
                input[i] == '*' && (i + 1 < len && input[i + 1] != ' ') -> {
                    val endIdx = input.indexOf('*', i + 1)
                    if (endIdx > i + 1) {
                        val start = out.length
                        out.append(input.substring(i + 1, endIdx))
                        spans.add(InlineSpan(start, out.length, InlineStyle.ITALIC))
                        i = endIdx + 1
                    } else {
                        out.append(input[i++])
                    }
                }
                else -> out.append(input[i++])
            }
        }
        return ParsedInline(out.toString(), spans)
    }
}

/**
 * Renders structured [ReleaseNotesDoc] using Unbound's Material 3 Expressive grouped cards
 * and dynamic colors.
 */
internal object ReleaseNotesRenderer {
    fun render(
        context: Context,
        container: LinearLayout,
        doc: ReleaseNotesDoc,
        showHeadline: Boolean = true,
        openUrl: (String) -> Unit = { url -> openExternalUrl(context, url) },
    ) {
        container.removeAllViews()
        if (doc.isEmpty) return

        val textColor = context.getColor(R.color.ub_text)
        val secondaryColor = context.getColor(R.color.ub_secondary)
        val accentColor = context.getColor(R.color.ub_accent)

        if (showHeadline && doc.headline.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = toSpannable(doc.headline, accentColor, openUrl)
                textSize = 22f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(textColor)
                setLineSpacing(0f, 1.15f)
            }, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = context.dp(6)
            })
        }

        doc.intro.forEachIndexed { idx, para ->
            container.addView(TextView(context).apply {
                text = toSpannable(para, accentColor, openUrl)
                textSize = 15f
                setTextColor(secondaryColor)
                setLineSpacing(0f, 1.3f)
                movementMethod = LinkMovementMethod.getInstance()
            }, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = if (idx == 0) context.dp(2) else context.dp(8)
                bottomMargin = if (idx == doc.intro.lastIndex) context.dp(10) else 0
            })
        }

        doc.sections.forEach { section ->
            container.addView(TextView(context).apply {
                text = section.title
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(accentColor)
                setPadding(context.dp(12), context.dp(16), context.dp(12), context.dp(8))
            }, LinearLayout.LayoutParams(-1, -2))

            section.blocks.forEachIndexed { idx, block ->
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.TOP
                    background = context.group(idx == 0, idx == section.blocks.lastIndex)
                    setPadding(context.dp(16), context.dp(13), context.dp(16), context.dp(13))
                }
                if (block.isBullet) {
                    card.addView(TextView(context).apply {
                        text = "•"
                        textSize = 16f
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(accentColor)
                        setPadding(0, 0, context.dp(10), 0)
                    }, LinearLayout.LayoutParams(-2, -2))
                }
                card.addView(TextView(context).apply {
                    text = toSpannable(block.text, accentColor, openUrl)
                    textSize = 15f
                    setTextColor(textColor)
                    setLineSpacing(0f, 1.28f)
                    movementMethod = LinkMovementMethod.getInstance()
                }, LinearLayout.LayoutParams(0, -2, 1f))

                container.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = context.dp(3)
                })
            }
        }
    }

    fun renderEmpty(context: Context, container: LinearLayout, message: String) {
        container.removeAllViews()
        container.addView(TextView(context).apply {
            text = message
            textSize = 15f
            setTextColor(context.getColor(R.color.ub_secondary))
            background = context.group(true, true)
            setPadding(context.dp(16), context.dp(14), context.dp(16), context.dp(14))
        }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = context.dp(12)
        })
    }

    private fun toSpannable(
        raw: String,
        accentColor: Int,
        openUrl: (String) -> Unit,
    ): SpannableStringBuilder {
        val parsed = ReleaseNotesParser.parseInline(raw)
        val sb = SpannableStringBuilder(parsed.text)
        for (span in parsed.spans) {
            if (span.start < 0 || span.end > sb.length || span.start >= span.end) continue
            when (span.style) {
                InlineStyle.BOLD -> sb.setSpan(
                    StyleSpan(Typeface.BOLD), span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                InlineStyle.ITALIC -> sb.setSpan(
                    StyleSpan(Typeface.ITALIC), span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                InlineStyle.CODE -> sb.setSpan(
                    TypefaceSpan("monospace"), span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                InlineStyle.LINK -> {
                    val url = span.url ?: continue
                    sb.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) = openUrl(url)
                        override fun updateDrawState(ds: TextPaint) {
                            ds.color = accentColor
                            ds.isUnderlineText = true
                        }
                    }, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return sb
    }

    fun openExternalUrl(context: Context, url: String) {
        val uri = Uri.parse(url)
        val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
        val fallback = Intent(Intent.ACTION_VIEW, uri)
        try {
            context.startActivity(intent)
        } catch (_: RuntimeException) {
            try {
                context.startActivity(fallback)
            } catch (_: RuntimeException) {
                Toast.makeText(context, R.string.ub_no_browser, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
