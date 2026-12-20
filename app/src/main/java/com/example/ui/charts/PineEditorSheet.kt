package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.PineCompatibilitySpec
import com.example.model.PineDraft
import com.example.model.PineExecutionResult
import com.example.model.PineScriptRecord
import com.example.model.PineStarterTemplate
import com.example.model.PineStarterTemplates
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalYcColors
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.delay
import java.util.Locale

private val PineQuickTokens = listOf(
    "    " to "Tab",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    ":=" to ":=",
    "=" to "=",
    "ta." to "ta.",
    "plot(" to "plot(",
    "if " to "if",
    "// " to "//"
)

@Composable
fun PineEditorDialog(
    savedScripts: List<PineScriptRecord>,
    draft: PineDraft,
    initialScriptId: String?,
    lastPreviewResult: PineExecutionResult?,
    isSignedIn: Boolean,
    onDismiss: () -> Unit,
    onPreview: (code: String, name: String, scriptId: String?, minimizeEditor: Boolean) -> Unit,
    onSave: (scriptId: String?, name: String, code: String, onSaved: (PineScriptRecord) -> Unit) -> Unit,
    onAutoSaveDraft: (scriptId: String?, name: String, code: String) -> Unit,
    onDuplicate: (PineScriptRecord) -> Unit,
    onRename: (id: String, newName: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onAddToChart: (PineScriptRecord) -> Unit
) {
    val isDarkTheme = LocalYcColors.current.isDark
    val clipboard = LocalClipboardManager.current

    val initialRecord = remember(initialScriptId) {
        savedScripts.firstOrNull { it.id == initialScriptId }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Editor, 1 = Saved Scripts
    var currentScriptId by remember {
        mutableStateOf(initialRecord?.id ?: if (initialScriptId == null) draft.scriptId else null)
    }
    var scriptName by remember {
        mutableStateOf(initialRecord?.name ?: draft.name.ifBlank { "Untitled Script" })
    }
    var textValue by remember {
        val code = initialRecord?.code ?: draft.code.ifBlank { PineStarterTemplates.defaultCode }
        mutableStateOf(TextFieldValue(code, TextRange(code.length)))
    }
    var savedSnapshot by remember { mutableStateOf(textValue.text) }
    var draftStatus by remember { mutableStateOf("Draft synced locally") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Undo / Redo stacks
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    // Dialog states
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showCompatibilityDialog by remember { mutableStateOf(false) }
    var renameTargetId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteConfirmScript by remember { mutableStateOf<PineScriptRecord?>(null) }

    // Auto-save draft 600ms after editing stops
    LaunchedEffect(textValue.text, scriptName, currentScriptId) {
        delay(600L)
        onAutoSaveDraft(currentScriptId, scriptName, textValue.text)
        draftStatus = if (textValue.text == savedSnapshot && currentScriptId != null) {
            if (isSignedIn) "Saved · Cloud synced" else "Saved locally"
        } else {
            "Draft auto-saved"
        }
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2200L)
            statusNotice = null
        }
    }

    val errorLine = lastPreviewResult?.error?.line
    val highlighter = remember(isDarkTheme, errorLine) {
        PineSyntaxHighlighter(isDark = isDarkTheme, errorLine = errorLine)
    }

    fun applyTextChange(next: TextFieldValue, pushUndo: Boolean = true) {
        val prev = textValue.text
        val indented = applyPineAutoIndent(prev, next.text, next.selection.start)
        val finalVal = if (indented != null) {
            TextFieldValue(indented.first, TextRange(indented.second))
        } else {
            next
        }
        if (pushUndo && finalVal.text != prev) {
            if (undoStack.size > 60) undoStack.removeAt(0)
            undoStack.add(prev)
            redoStack.clear()
        }
        textValue = finalVal
    }

    fun insertToken(token: String) {
        val cur = textValue
        val s = cur.selection.min.coerceIn(0, cur.text.length)
        val e = cur.selection.max.coerceIn(0, cur.text.length)
        val updated = cur.text.substring(0, s) + token + cur.text.substring(e)
        applyTextChange(TextFieldValue(updated, TextRange(s + token.length)))
    }

    fun loadScript(record: PineScriptRecord) {
        currentScriptId = record.id
        scriptName = record.name
        undoStack.clear()
        redoStack.clear()
        textValue = TextFieldValue(record.code, TextRange(0))
        savedSnapshot = record.code
        activeTab = 0
    }

    fun loadTemplate(tpl: PineStarterTemplate) {
        currentScriptId = null
        scriptName = tpl.name
        undoStack.clear()
        redoStack.clear()
        textValue = TextFieldValue(tpl.code, TextRange(0))
        savedSnapshot = ""
        activeTab = 0
        showTemplatesDialog = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = YcBg,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .testTag("pine_editor_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(YcSurface)
                        .border(0.5.dp, YcLine)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pine_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Pine editor", tint = YcInk)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                renameTargetId = currentScriptId
                                renameInput = scriptName
                                showRenameDialog = true
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("pine_script_title")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = scriptName,
                                color = YcInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Rename script",
                                tint = YcMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = statusNotice ?: "${PineCompatibilitySpec.versionLabel} · $draftStatus",
                            color = if (statusNotice != null) YcPos else YcMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("pine_more_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Script options", tint = YcInk)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = YcCardElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Blank Script", color = YcInk) },
                                leadingIcon = { Icon(Icons.Default.Add, null, tint = YcAccent) },
                                onClick = {
                                    showMenu = false
                                    currentScriptId = null
                                    scriptName = "New Script"
                                    undoStack.clear()
                                    redoStack.clear()
                                    textValue = TextFieldValue("//@version=5\nindicator(\"New Script\", overlay=true)\nplot(close, color=color.aqua)\n")
                                    savedSnapshot = ""
                                    activeTab = 0
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Starter Templates", color = YcInk) },
                                leadingIcon = { Icon(Icons.Default.Code, null, tint = YcAccent) },
                                onClick = { showMenu = false; showTemplatesDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Rename", color = YcInk) },
                                leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null, tint = YcInk) },
                                onClick = {
                                    showMenu = false
                                    renameTargetId = currentScriptId
                                    renameInput = scriptName
                                    showRenameDialog = true
                                }
                            )
                            if (currentScriptId != null) {
                                val curRecord = savedScripts.firstOrNull { it.id == currentScriptId }
                                if (curRecord != null) {
                                    DropdownMenuItem(
                                        text = { Text("Duplicate", color = YcInk) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = YcInk) },
                                        onClick = {
                                            showMenu = false
                                            onDuplicate(curRecord)
                                            statusNotice = "Duplicated script"
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Script", color = YcNeg) },
                                        leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = YcNeg) },
                                        onClick = {
                                            showMenu = false
                                            deleteConfirmScript = curRecord
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = YcLine)
                            DropdownMenuItem(
                                text = { Text("Compatibility & Sandbox", color = YcInk) },
                                leadingIcon = { Icon(Icons.Default.HelpOutline, null, tint = YcMuted) },
                                onClick = { showMenu = false; showCompatibilityDialog = true }
                            )
                        }
                    }
                }

                // Mode Tabs + Action Row (Editor / My Scripts + Save + Preview)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(YcBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    PineTabChip(
                        label = "Editor",
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier.testTag("pine_tab_editor")
                    )
                    PineTabChip(
                        label = "My Scripts (${savedScripts.size})",
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier.testTag("pine_tab_scripts")
                    )
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            onSave(currentScriptId, scriptName, textValue.text) { saved ->
                                currentScriptId = saved.id
                                scriptName = saved.name
                                savedSnapshot = saved.code
                                statusNotice = if (isSignedIn) "Saved & syncing" else "Saved locally"
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("pine_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = YcInk)
                        Spacer(Modifier.width(4.dp))
                        Text("Save", color = YcInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            val hadError = false
                            onPreview(textValue.text, scriptName, currentScriptId, !hadError)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("pine_preview_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(3.dp))
                        Text("Preview", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (activeTab == 0) {
                    // Editor Toolbar: Undo, Redo, Copy, Paste, Run Check, Compatibility
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(YcSurface)
                            .border(0.5.dp, YcLine)
                            .padding(horizontal = 6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(textValue.text)
                                    val prev = undoStack.removeAt(undoStack.lastIndex)
                                    textValue = TextFieldValue(prev, TextRange(prev.length))
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("pine_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = if (undoStack.isNotEmpty()) YcInk else YcMuted.copy(alpha = 0.4f), modifier = Modifier.size(19.dp))
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(textValue.text)
                                    val next = redoStack.removeAt(redoStack.lastIndex)
                                    textValue = TextFieldValue(next, TextRange(next.length))
                                }
                            },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("pine_redo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, "Redo", tint = if (redoStack.isNotEmpty()) YcInk else YcMuted.copy(alpha = 0.4f), modifier = Modifier.size(19.dp))
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(textValue.text))
                                statusNotice = "Copied script"
                            },
                            modifier = Modifier.testTag("pine_copy_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, "Copy all", tint = YcInk, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text ?: return@IconButton
                                insertToken(pasted)
                                statusNotice = "Pasted"
                            },
                            modifier = Modifier.testTag("pine_paste_button")
                        ) {
                            Icon(Icons.Default.ContentPaste, "Paste", tint = YcInk, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { onPreview(textValue.text, scriptName, currentScriptId, false) },
                            modifier = Modifier.testTag("pine_check_button")
                        ) {
                            Text("Check", color = YcAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(
                            onClick = { showCompatibilityDialog = true },
                            modifier = Modifier.testTag("pine_compat_button")
                        ) {
                            Icon(Icons.Default.HelpOutline, "Compatibility info", tint = YcMuted, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Code Editor Canvas with Synced Line-Number Gutter
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    val lineCount = remember(textValue.text) {
                        textValue.text.count { it == '\n' } + 1
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(if (!isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0D1117))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(vScroll)
                                .padding(vertical = 10.dp)
                        ) {
                            // Line numbers gutter
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier
                                    .width(44.dp)
                                    .padding(end = 8.dp)
                            ) {
                                for (ln in 1..lineCount) {
                                    val isErr = errorLine == ln
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.height(21.dp)
                                    ) {
                                        if (isErr) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(YcNeg)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = ln.toString(),
                                            color = if (isErr) YcNeg else YcMuted.copy(alpha = 0.65f),
                                            fontFamily = JetBrainsMono,
                                            fontSize = 11.sp,
                                            fontWeight = if (isErr) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(YcLine)
                            )

                            // Editable Pine Code Field
                            BasicTextField(
                                value = textValue,
                                onValueChange = { applyTextChange(it) },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 13.sp,
                                    lineHeight = 21.sp,
                                    color = if (!isDarkTheme) Color(0xFF0F172A) else Color(0xFFE6EDF3)
                                ),
                                cursorBrush = SolidColor(YcAccent),
                                visualTransformation = highlighter,
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(hScroll)
                                    .padding(horizontal = 10.dp)
                                    .testTag("pine_code_input")
                            )
                        }
                    }

                    // Quick Pine Symbol Insertion Bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(YcSurface)
                            .border(0.5.dp, YcLine)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        PineQuickTokens.forEach { (insert, label) ->
                            Surface(
                                color = YcCardElevated,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { insertToken(insert) }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = YcInk,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Compiler Output / Strategy Status Footer
                    PineStatusFooter(result = lastPreviewResult)
                } else {
                    // Saved Scripts Manager Tab
                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showTemplatesDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("pine_templates_button")
                            ) {
                                Icon(Icons.Default.Code, null, modifier = Modifier.size(16.dp), tint = YcAccent)
                                Spacer(Modifier.width(6.dp))
                                Text("Templates", color = YcInk, fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    currentScriptId = null
                                    scriptName = "New Script"
                                    textValue = TextFieldValue(PineStarterTemplates.defaultCode)
                                    savedSnapshot = ""
                                    activeTab = 0
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("pine_new_script_button")
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text("New Script", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (savedScripts.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Code, null, tint = YcMuted, modifier = Modifier.size(40.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text("No saved scripts yet", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Save your script from the Editor or start from a built-in template.",
                                        color = YcMuted,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                items(savedScripts, key = { it.id }) { rec ->
                                    PineSavedScriptCard(
                                        record = rec,
                                        onOpen = { loadScript(rec) },
                                        onAddToChart = { onAddToChart(rec) },
                                        onDuplicate = { onDuplicate(rec) },
                                        onRename = {
                                            renameTargetId = rec.id
                                            renameInput = rec.name
                                            showRenameDialog = true
                                        },
                                        onDelete = { deleteConfirmScript = rec }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = YcCardElevated,
            title = { Text("Rename Script", color = YcInk, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { if (it.length <= 60) renameInput = it },
                    singleLine = true,
                    label = { Text("Script name") },
                    modifier = Modifier.fillMaxWidth().testTag("pine_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameInput.trim().ifBlank { "Untitled Script" }
                        val target = renameTargetId
                        if (target != null) {
                            onRename(target, clean)
                        }
                        if (target == currentScriptId || target == null) {
                            scriptName = clean
                        }
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                    modifier = Modifier.testTag("pine_rename_confirm")
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = YcMuted)
                }
            }
        )
    }

    if (showTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            containerColor = YcCardElevated,
            title = { Text("Starter Templates", color = YcInk, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PineStarterTemplates.templates.forEach { tpl ->
                        Surface(
                            color = YcSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, YcLine, RoundedCornerShape(10.dp))
                                .clickable { loadTemplate(tpl) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(tpl.name, color = YcInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        text = when {
                                            tpl.isStrategy -> "STRATEGY"
                                            tpl.overlay -> "OVERLAY"
                                            else -> "PANE"
                                        },
                                        color = YcAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(tpl.subtitle, color = YcMuted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatesDialog = false }) {
                    Text("Close", color = YcAccent)
                }
            }
        )
    }

    if (showCompatibilityDialog) {
        AlertDialog(
            onDismissRequest = { showCompatibilityDialog = false },
            containerColor = YcCardElevated,
            title = { Text(PineCompatibilitySpec.versionLabel, color = YcInk, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(PineCompatibilitySpec.securitySummary, color = YcPos, fontSize = 11.5.sp)
                    HorizontalDivider(color = YcLine)
                    Text("Supported Features", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    PineCompatibilitySpec.supportedFeatures.forEach { (cat, desc) ->
                        Column {
                            Text(cat, color = YcAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            Text(desc, color = YcMuted, fontSize = 11.sp)
                        }
                    }
                    HorizontalDivider(color = YcLine)
                    Text("Sandbox Resource Limits", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    PineCompatibilitySpec.resourceLimits.forEach { limit ->
                        Text("• $limit", color = YcMuted, fontSize = 11.sp)
                    }
                    HorizontalDivider(color = YcLine)
                    Text("Limitations", color = YcNeg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    PineCompatibilitySpec.unsupportedNotes.forEach { note ->
                        Text("• $note", color = YcMuted, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showCompatibilityDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent)
                ) {
                    Text("Got it", color = Color.White)
                }
            }
        )
    }

    deleteConfirmScript?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmScript = null },
            containerColor = YcCardElevated,
            title = { Text("Delete Script?", color = YcInk, fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.name}\" from saved scripts and active chart indicators?", color = YcMuted, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target.id)
                        if (currentScriptId == target.id) currentScriptId = null
                        deleteConfirmScript = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcNeg)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmScript = null }) {
                    Text("Cancel", color = YcMuted)
                }
            }
        )
    }
}

@Composable
private fun PineTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) YcAccent.copy(alpha = 0.16f) else YcSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(38.dp)
            .border(1.dp, if (selected) YcAccent else YcLine, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                color = if (selected) YcAccent else YcInk,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PineStatusFooter(result: PineExecutionResult?) {
    val bg = when {
        result == null -> YcBg
        result.error != null -> YcNeg.copy(alpha = 0.14f)
        else -> YcPos.copy(alpha = 0.12f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .border(0.5.dp, YcLine)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("pine_status_footer")
    ) {
        when {
            result == null -> {
                Icon(Icons.Default.Code, null, tint = YcMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Tap Check to validate or Preview to run live on the active chart.",
                    color = YcMuted,
                    fontSize = 11.5.sp
                )
            }
            result.error != null -> {
                val err = result.error
                Icon(Icons.Default.ErrorOutline, null, tint = YcNeg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Line ${err.line}, Col ${err.column}",
                        color = YcNeg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(err.message, color = YcInk, fontSize = 11.5.sp)
                }
            }
            else -> {
                Icon(Icons.Default.CheckCircle, null, tint = YcPos, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                val stratText = result.strategySummary?.let { s ->
                    val wr = if (s.totalTrades > 0) ((s.winningTrades.toDouble() / s.totalTrades) * 100.0) else 0.0
                    String.format(Locale.US, " · %d trades (%.0f%% win, %+.2f%%)", s.totalTrades, wr, s.netPnlPercent)
                } ?: ""
                Text(
                    text = "${result.plots.size} plot(s), ${result.shapes.size} shape(s) · ${result.executionTimeMs}ms$stratText",
                    color = YcInk,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PineSavedScriptCard(
    record: PineScriptRecord,
    onOpen: () -> Unit,
    onAddToChart: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = YcSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, YcLine, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Code, null, tint = YcAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.name, color = YcInk, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = buildString {
                            append(if (record.isStrategy) "Strategy" else "Indicator")
                            append(" · ")
                            append(if (record.overlay) "Overlay" else "Sub-pane")
                        },
                        color = YcMuted,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onAddToChart,
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Add", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpen) {
                    Text("Edit", color = YcAccent, fontSize = 11.5.sp)
                }
                TextButton(onClick = onDuplicate) {
                    Text("Duplicate", color = YcInk, fontSize = 11.5.sp)
                }
                TextButton(onClick = onRename) {
                    Text("Rename", color = YcInk, fontSize = 11.5.sp)
                }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = YcNeg, fontSize = 11.5.sp)
                }
            }
        }
    }
}
