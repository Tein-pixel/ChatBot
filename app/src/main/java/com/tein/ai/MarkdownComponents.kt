package com.tein.ai

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.syntax.SyntaxHighlightPlugin
import io.noties.prism4j.Prism4j
import io.noties.markwon.syntax.Prism4jThemeDarkula
import android.text.method.LinkMovementMethod
import android.webkit.WebSettings
import android.webkit.WebViewClient
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import java.io.File

private val CodeSurface = Color(0xFF171819)
private val CodeBorder = Color(0xFF303236)
private val CodeText = Color(0xFFD9DEEA)
private val CodeAccent = Color(0xFFB7C9F5)


private fun buildChatMarkwon(context: Context): Markwon {
    val prism = Prism4j(GeneratedGrammarLocator())
    val syntaxTheme = Prism4jThemeDarkula.create()
    return Markwon.builder(context)
        .usePlugin(TablePlugin.create(context))
        .usePlugin(SyntaxHighlightPlugin.create(prism, syntaxTheme))
        .build()
}

@Composable
fun MarkdownContent(source: String, streaming: Boolean = false, fontScale: Float = 1.0f) {
    val context = LocalContext.current
    val renderer = remember(context) { buildChatMarkwon(context) }
    val parts = remember(source) { parseMarkdownParts(source) }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        parts.forEachIndexed { index, part ->
            key(index) {
                when (part) {
                    is MarkdownPart.Prose -> MarkdownProse(part.value, renderer, fontScale)
                    is MarkdownPart.Code -> {
                        if (streaming && !part.complete) {
                            StreamingCodeBlock(part.code, part.language, fontScale)
                        } else {
                            CodeBlockCard(part.code, part.language, renderer, fontScale)
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownParts(source: String): List<MarkdownPart> {
    val pattern = Regex("(?s)\\x60{3}([^\\n\\x60]*)\\n(.*?)(\\x60{3}|\\z)")
    val matches = pattern.findAll(source).toList()
    val result = mutableListOf<MarkdownPart>()

    fun addProseBlocks(value: String) {
        value.split(Regex("\\n[\\t ]*\\n+")).forEach { block ->
            if (block.isNotBlank()) result += MarkdownPart.Prose(block.trim())
        }
    }

    var cursor = 0
    matches.forEach { match ->
        addProseBlocks(source.substring(cursor, match.range.first))
        result += MarkdownPart.Code(
            code = match.groupValues[2].trimEnd(),
            language = match.groupValues[1].trim().ifBlank { "code" },
            complete = match.groupValues[3].length == 3
        )
        cursor = match.range.last + 1
    }
    addProseBlocks(source.substring(cursor))
    return result
}

private sealed interface MarkdownPart {
    data class Prose(val value: String) : MarkdownPart
    data class Code(val code: String, val language: String, val complete: Boolean) : MarkdownPart
}

@Composable
private fun MarkdownProse(markdown: String, renderer: Markwon, fontScale: Float) {
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(AndroidColor.rgb(242, 242, 243))
                textSize = 15f * fontScale
                setLineSpacing(3f, 1.12f)
                setTextIsSelectable(true)
                movementMethod = LinkMovementMethod.getInstance()
                setPadding(0, 0, 0, 0)
                setBackgroundColor(AndroidColor.TRANSPARENT)
                linksClickable = true
            }
        },
        update = { textView ->
            val renderKey = "$fontScale:$markdown"
            if (textView.tag != renderKey) {
                textView.tag = renderKey
                textView.textSize = 15f * fontScale
                renderer.setMarkdown(textView, markdown)
            }
        }
    )
}

@Composable
private fun MarkwonCodeContent(code: String, language: String, renderer: Markwon, fontScale: Float) {
    val fence = 96.toChar().toString().repeat(3)
    val markdown = remember(code, language) { "$fence$language\n$code\n$fence" }

    AndroidView(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
        factory = { ctx ->
            TextView(ctx).apply {
                val horizontalPadding = (12 * resources.displayMetrics.density).toInt()
                setPadding(horizontalPadding, horizontalPadding, horizontalPadding, horizontalPadding)
                setTextColor(AndroidColor.rgb(217, 222, 234))
                textSize = 12f * fontScale
                typeface = android.graphics.Typeface.MONOSPACE
                setLineSpacing(2f, 1.08f)
                setTextIsSelectable(true)
                setHorizontallyScrolling(true)
                setBackgroundColor(AndroidColor.TRANSPARENT)
            }
        },
        update = { textView ->
            val renderKey = "$fontScale:$markdown"
            if (textView.tag != renderKey) {
                textView.tag = renderKey
                textView.textSize = 12f * fontScale
                renderer.setMarkdown(textView, markdown)
            }
        }
    )
}

@Composable
private fun StreamingCodeBlock(code: String, language: String, fontScale: Float) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(CodeSurface).border(1.dp, CodeBorder, RoundedCornerShape(13.dp))
    ) {
        Text(
            language.uppercase(),
            color = CodeAccent,
            fontSize = 10.sp * fontScale,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
        HorizontalDivider(color = CodeBorder)
        SelectionContainer {
            Text(
                code,
                color = CodeText,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp * fontScale,
                lineHeight = 17.sp * fontScale,
                softWrap = false,
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

private fun shareCodeFile(context: Context, code: String, language: String) {private fun shareCodeFile(context: Context, code: String, language: String) {
    val normalized = language.lowercase().trim()
    val extension = when (normalized) {
        "kotlin" -> "kt"
        "python" -> "py"
        "javascript" -> "js"
        "typescript" -> "ts"
        "shell", "bash" -> "sh"
        "markdown" -> "md"
        "text", "plaintext" -> "txt"
        "html", "htm", "css", "json", "xml", "java", "kt", "py", "js", "jsx", "ts", "tsx",
        "sql", "sh", "yml", "yaml", "toml", "gradle", "kts", "dart", "go", "rs", "swift" -> normalized
        else -> "txt"
    }
    val mime = when (extension) {
        "html", "htm" -> "text/html"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "css" -> "text/css"
        else -> "text/plain"
    }
    try {
        val directory = File(context.cacheDir, "shared_code").apply { mkdirs() }
        val expiry = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        directory.listFiles()?.filter { it.lastModified() < expiry }?.forEach { it.delete() }
        val file = File(directory, "tein-ai-${System.currentTimeMillis()}.$extension")
        file.writeText(code, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Bagikan file"))
    } catch (_: Exception) {
        Toast.makeText(context, "File gagal disiapkan untuk dibagikan.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun CodeBlockCard(code: String, language: String, renderer: Markwon, fontScale: Float) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var previewMode by remember(code) { mutableStateOf(false) }
    var expanded by remember(code) { mutableStateOf(false) }
    val isHtml = language.lowercase() in setOf("html", "htm", "xhtml")

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(CodeSurface)
            .border(1.dp, CodeBorder, RoundedCornerShape(13.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isHtml) "HTML · Artifact" else language.uppercase(),
                color = CodeAccent,
                fontSize = 11.sp * fontScale,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (isHtml) {
                TextButton(
                    onClick = { previewMode = !previewMode },
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(if (previewMode) "Kode" else "Pratinjau", color = CodeAccent, fontSize = 11.sp)
                }
            }
            IconButton(
                onClick = { shareCodeFile(context, code, language) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Share, "Bagikan sebagai file", tint = Color(0xFFB9BCC5), modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(context, "Kode $language disalin", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.ContentCopy, "Salin kode", tint = Color(0xFFB9BCC5), modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = { expanded = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.OpenInFull, "Perbesar kode", tint = Color(0xFFB9BCC5), modifier = Modifier.size(17.dp))
            }
        }
        HorizontalDivider(color = CodeBorder)
        if (isHtml && previewMode) {
            HtmlArtifactPreview(code)
        } else {
            MarkwonCodeContent(code, language, renderer, fontScale)
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }) {
            Surface(
                color = CodeSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(language.uppercase(), color = CodeAccent, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(code))
                            Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
                        }) { Text("Salin", color = CodeAccent) }
                        TextButton(onClick = { expanded = false }) { Text("Tutup", color = Color.LightGray) }
                    }
                    HorizontalDivider(color = CodeBorder)
                    SelectionContainer {
                        Text(
                            code,
                            color = CodeText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HtmlArtifactPreview(source: String) {
    val html = remember(source) {
        val value = source.trim()
        if (value.contains("<html", ignoreCase = true) || value.startsWith("<!doctype", ignoreCase = true)) {
            value
        } else {
            "<!doctype html><html><head><meta name='viewport' content='width=device-width, initial-scale=1'></head><body>$value</body></html>"
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxWidth().height(230.dp),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.WHITE)
                settings.javaScriptEnabled = false
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: android.webkit.WebResourceRequest
                    ): Boolean = true
                }
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
            }
        }
    )
}

@Composable
fun AssistantActionBar(onCopy: () -> Unit, source: String) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = {
            onCopy()
            Toast.makeText(context, "Jawaban disalin", Toast.LENGTH_SHORT).show()
        }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ContentCopy, "Salin jawaban", tint = Color(0xFF929498), modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, source)
            }
            context.startActivity(Intent.createChooser(intent, "Bagikan jawaban"))
        }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Share, "Bagikan jawaban", tint = Color(0xFF929498), modifier = Modifier.size(18.dp))
        }
    }
}
