package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CodeCardBackground
import com.example.ui.theme.CodeCardBorder
import com.example.ui.theme.CodeCardHeaderBackground
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeFunction
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodePlainText
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeType
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

private val COMMON_KEYWORDS = setOf(
    "fun", "val", "var", "class", "data", "object", "interface", "sealed", "enum",
    "if", "else", "when", "for", "while", "return", "suspend", "private", "public",
    "internal", "override", "import", "package", "try", "catch", "finally", "throw",
    "in", "is", "as", "true", "false", "null", "this", "super", "companion",
    "def", "lambda", "from", "with", "yield", "async", "await", "pass", "elif",
    "True", "False", "None", "and", "or", "not", "print",
    "const", "let", "function", "export", "default", "type", "extends", "implements",
    "new", "typeof", "void", "switch", "case", "break", "continue",
    "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
    "CREATE", "TABLE", "JOIN", "LEFT", "INNER", "ON", "ORDER", "BY", "GROUP", "LIMIT",
    "select", "from", "where", "insert", "update", "delete", "create", "table", "join"
)

private val TOKEN_REGEX = Regex(
    """(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`|\b\d+(?:\.\d+)?[fFLl]?\b|@[A-Za-z_]\w*|\b[A-Za-z_]\w*\b)"""
)

fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    append(code)
    addStyle(SpanStyle(color = CodePlainText), 0, code.length)

    TOKEN_REGEX.findAll(code).forEach { match ->
        val token = match.value
        val start = match.range.first
        val end = match.range.last + 1

        val style = when {
            token.startsWith("//") || token.startsWith("#") || token.startsWith("/*") ->
                SpanStyle(color = CodeComment, fontStyle = FontStyle.Italic)

            token.startsWith("\"") || token.startsWith("'") || token.startsWith("`") ->
                SpanStyle(color = CodeString)

            token.startsWith("@") ->
                SpanStyle(color = CodeNumber)

            token.first().isDigit() ->
                SpanStyle(color = CodeNumber)

            token in COMMON_KEYWORDS ->
                SpanStyle(color = CodeKeyword, fontWeight = FontWeight.Medium)

            token.first().isUpperCase() ->
                SpanStyle(color = CodeType)

            end < code.length && code[end] == '(' ->
                SpanStyle(color = CodeFunction)

            else -> null
        }

        if (style != null) {
            addStyle(style, start, end)
        }
    }
}

@Composable
fun CodeBlockCard(
    code: String,
    language: String,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    val highlighted = remember(code) { highlightCode(code) }
    val displayLang = language.trim().ifBlank { "code" }.uppercase()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CodeCardBackground,
        border = BorderStroke(1.dp, CodeCardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header bar with language badge and Copy button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CodeCardHeaderBackground)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = displayLang,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 0.8.sp
                    ),
                    color = CodeComment
                )

                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(code))
                        copied = true
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy),
                        tint = if (copied) CodeString else CodePlainText,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (copied) R.string.action_copied else R.string.action_copy),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copied) CodeString else CodePlainText
                    )
                }
            }

            // Horizontally scrollable syntax-highlighted code
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = highlighted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                )
            }
        }
    }
}
