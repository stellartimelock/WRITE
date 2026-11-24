package com.stellartimelock.write.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.data.WriteUiState
import com.stellartimelock.write.docs.ListKind
import com.stellartimelock.write.docs.WordDoc
import com.stellartimelock.write.docs.WordParagraph
import com.stellartimelock.write.ui.layout.WriteBottomBar
import com.stellartimelock.write.ui.layout.WriteCredit
import com.stellartimelock.write.ui.layout.WriteTopBar
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.BackgroundSide
import com.stellartimelock.write.ui.theme.Border
import com.stellartimelock.write.ui.theme.SaveReady
import com.stellartimelock.write.ui.theme.TextDim
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary

/**
 * txt, md, and code keep this screen's existing monospace editor.
 * docx, odt, and rtf add the slim B / I / U / H1 / H2 / bullet / numbered strip
 * from FILES+ 2.6.2 ui/write (stellartimelock/FILES commit d3ac731, PR #48),
 * in a normal font. A file that can't be saved safely stays read-only.
 */
@Composable
fun DocumentEditorScreen(
    state: WriteUiState,
    onBack: () -> Unit,
    onContentChange: (String) -> Unit,
    onWordChange: (WordDoc) -> Unit,
    onSave: () -> Unit,
) {
    val doc = state.activeDoc ?: return
    val plain = state.word?.plain() ?: state.editorContent
    val wordCount = remember(plain) {
        plain.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
    val charCount = plain.length
    val editorScroll = rememberScrollState()
    val canSave = state.isDirty && !state.readOnly
    val showStrip = state.word != null && !state.readOnly

    Scaffold(
        containerColor = Background,
        contentWindowInsets = WriteWindowInsets.content,
        topBar = {
            if (showStrip) {
                Column(Modifier.fillMaxWidth()) {
                    EditorTopBar(doc.name, state.isDirty, canSave, onBack, onSave)
                    FormatStrip(
                        onBold = { onWordChange(state.word!!.mapFocus(WordParagraph.Mark.BOLD)) },
                        onItalic = { onWordChange(state.word!!.mapFocus(WordParagraph.Mark.ITALIC)) },
                        onUnderline = { onWordChange(state.word!!.mapFocus(WordParagraph.Mark.UNDERLINE)) },
                        onH1 = {
                            onWordChange(state.word!!.mapParagraph { it.copy(heading = if (it.heading == 1) 0 else 1) })
                        },
                        onH2 = {
                            onWordChange(state.word!!.mapParagraph { it.copy(heading = if (it.heading == 2) 0 else 2) })
                        },
                        onBullet = { onWordChange(state.word!!.mapParagraph { it.withList(ListKind.BULLET) }) },
                        onNumber = { onWordChange(state.word!!.mapParagraph { it.withList(ListKind.NUMBER) }) },
                    )
                }
            } else {
                EditorTopBar(doc.name, state.isDirty, canSave, onBack, onSave)
            }
        },
        bottomBar = {
            WriteBottomBar {
                Text(
                    text = "$wordCount words",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "$charCount chars",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
                Text(
                    text = doc.name,
                    color = TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background),
        ) {
            WriteCredit()
            state.readOnlyNote?.let { note ->
                Text(
                    text = note,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            if (showStrip) {
                WordBody(
                    uri = doc.uri.toString(),
                    doc = state.word!!,
                    onChange = onWordChange,
                    modifier = Modifier.weight(1f),
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Background),
                ) {
                    BasicTextField(
                        value = state.editorContent,
                        onValueChange = onContentChange,
                        readOnly = state.readOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(editorScroll)
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        textStyle = if (state.proportional) wordTextStyle() else plainTextStyle(),
                        cursorBrush = SolidColor(Accent),
                        decorationBox = { inner ->
                            Box {
                                if (state.editorContent.isEmpty()) {
                                    Text(
                                        text = "Start writing…",
                                        style = placeholderStyle(state.proportional),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTopBar(
    name: String,
    dirty: Boolean,
    canSave: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    WriteTopBar(
        title = {
            Text(
                text = name,
                fontSize = 17.sp,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextMuted,
                )
            }
        },
        actions = {
            if (dirty) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Accent, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
            }
            val saveColor = if (canSave) SaveReady else TextMuted
            IconButton(onClick = onSave, enabled = canSave) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = "Save",
                    tint = saveColor,
                )
            }
        },
    )
}

/**
 * One slim row under the top bar: B / I / U / H1 / H2 / bullet / numbered.
 * Same bar colors as the rest of Write. Ported from FILES+ 2.6.2 ui/write.
 */
@Composable
private fun FormatStrip(
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onH1: () -> Unit,
    onH2: () -> Unit,
    onBullet: () -> Unit,
    onNumber: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(BackgroundSide)) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FormatButton("B", "Bold", weight = FontWeight.Bold, onClick = onBold)
            FormatButton("I", "Italic", fontStyle = FontStyle.Italic, onClick = onItalic)
            FormatButton("U", "Underline", underline = true, onClick = onUnderline)
            FormatButton("H1", "Heading 1", onClick = onH1)
            FormatButton("H2", "Heading 2", onClick = onH2)
            FormatButton("•", "Bullet list", onClick = onBullet)
            FormatButton("1.", "Numbered list", onClick = onNumber)
        }
        HorizontalDivider(color = Border, thickness = 1.dp)
    }
}

@Composable
private fun FormatButton(
    label: String,
    description: String,
    weight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    underline: Boolean = false,
    onClick: () -> Unit,
) {
    Text(
        label,
        modifier = Modifier
            .semantics { contentDescription = description }
            .clickable(onClick = onClick)
            .heightIn(min = 32.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        color = TextPrimary,
        fontSize = 14.sp,
        fontFamily = FontFamily.Default,
        fontWeight = weight,
        fontStyle = fontStyle,
        textDecoration = if (underline) TextDecoration.Underline else null,
    )
}

@Composable
private fun WordBody(
    uri: String,
    doc: WordDoc,
    onChange: (WordDoc) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paragraphs = doc.paragraphs.ifEmpty { listOf(WordParagraph()) }
    var fields by remember(uri) {
        mutableStateOf(paragraphs.map { TextFieldValue(annotate(it)) })
    }
    var focus by remember(uri) { mutableIntStateOf(0) }
    val field = fields.getOrNull(focus)
    SideEffect {
        WordFocus.index = focus
        WordFocus.selectionStart = field?.selection?.start ?: 0
        WordFocus.selectionEnd = field?.selection?.end ?: 0
    }
    val scroll = rememberScrollState()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(Background),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            var number = 0
            val showPlaceholder = paragraphs.all { it.plain().isEmpty() }
            paragraphs.forEachIndexed { index, paragraph ->
                val field = fields.getOrElse(index) { TextFieldValue() }
                val marker = when (paragraph.list) {
                    ListKind.BULLET -> "•"
                    ListKind.NUMBER -> "${++number}."
                    ListKind.NONE -> {
                        number = 0
                        ""
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (marker.isNotEmpty()) {
                        Text(
                            marker,
                            color = TextMuted,
                            fontSize = 18.sp,
                            lineHeight = 30.sp,
                            fontFamily = FontFamily.Default,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    BasicTextField(
                        value = TextFieldValue(annotate(paragraph), field.selection, field.composition),
                        onValueChange = { next ->
                            focus = index
                            val pieces = paragraphs[index].applyEdit(next.text)
                            val updated = paragraphs.replaceAt(index, pieces)
                            onChange(doc.copy(paragraphs = updated))
                            fields = fields.replaceAt(
                                index,
                                pieces.mapIndexed { offset, piece ->
                                    val cursor = if (offset == 0) {
                                        next.selection.start.coerceAtMost(piece.plain().length)
                                    } else {
                                        piece.plain().length
                                    }
                                    TextFieldValue(annotate(piece), TextRange(cursor))
                                },
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 1.dp)
                            .onFocusChanged { if (it.isFocused) focus = index },
                        textStyle = wordTextStyle(),
                        cursorBrush = SolidColor(Accent),
                        decorationBox = { inner ->
                            Box {
                                if (showPlaceholder && index == 0) {
                                    Text("Start writing…", style = placeholderStyle(proportional = true))
                                }
                                inner()
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun plainTextStyle() = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 18.sp,
    lineHeight = 30.sp,
    color = TextPrimary,
)

private fun wordTextStyle() = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 18.sp,
    lineHeight = 30.sp,
    color = TextPrimary,
)

private fun placeholderStyle(proportional: Boolean) = TextStyle(
    fontFamily = if (proportional) FontFamily.Default else FontFamily.Monospace,
    fontSize = 18.sp,
    lineHeight = 30.sp,
    color = TextDim,
)

private fun annotate(paragraph: WordParagraph) = buildAnnotatedString {
    val size = when (paragraph.heading) {
        1 -> 22.sp
        2 -> 20.sp
        else -> 18.sp
    }
    paragraph.runs.forEach { run ->
        pushStyle(
            SpanStyle(
                fontWeight = if (run.bold || paragraph.heading > 0) FontWeight.SemiBold else null,
                fontStyle = if (run.italic) FontStyle.Italic else null,
                textDecoration = if (run.underline) TextDecoration.Underline else null,
                fontSize = size,
            ),
        )
        append(run.text)
        pop()
    }
}

private fun WordParagraph.withList(kind: ListKind): WordParagraph {
    val on = list == kind
    return copy(
        list = if (on) ListKind.NONE else kind,
        numId = if (on || list != ListKind.NONE && list != kind) null else numId,
    )
}

private fun <T> List<T>.replaceAt(index: Int, items: List<T>): List<T> =
    toMutableList().also {
        if (index in it.indices) it.removeAt(index)
        it.addAll(index.coerceAtMost(it.size), items)
    }

/**
 * Format buttons need the focused paragraph. The editor stores focus beside
 * the fields; this holder is set from [WordBody] before each button runs.
 */
private object WordFocus {
    var index: Int = 0
    var selectionStart: Int = 0
    var selectionEnd: Int = 0
}

private fun WordDoc.mapFocus(mark: WordParagraph.Mark): WordDoc {
    val paragraphs = this.paragraphs.ifEmpty { listOf(WordParagraph()) }
    val index = WordFocus.index.coerceIn(0, paragraphs.lastIndex)
    val next = paragraphs.toMutableList()
    next[index] = paragraphs[index].toggle(WordFocus.selectionStart, WordFocus.selectionEnd, mark)
    return copy(paragraphs = next)
}

private fun WordDoc.mapParagraph(change: (WordParagraph) -> WordParagraph): WordDoc {
    val paragraphs = this.paragraphs.ifEmpty { listOf(WordParagraph()) }
    val index = WordFocus.index.coerceIn(0, paragraphs.lastIndex)
    val next = paragraphs.toMutableList()
    next[index] = change(paragraphs[index])
    return copy(paragraphs = next)
}
