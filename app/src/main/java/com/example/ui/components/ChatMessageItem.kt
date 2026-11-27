package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiModel
import com.example.data.local.MessageEntity
import com.example.ui.theme.LocalChatColors
import com.example.viewmodel.StreamingState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatMessageTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.forLanguageTag("vi-VN"))
    return formatter.format(Date(timestamp))
}

@Composable
fun ChatMessageBubble(
    message: MessageEntity,
    isLastAssistantMessage: Boolean,
    isStreamingBusy: Boolean,
    onRegenerate: () -> Unit,
    onCopiedFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(message.id) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) +
            slideInVertically(animationSpec = tween(220)) { it / 6 },
        modifier = modifier
    ) {
        if (message.role == "user") {
            UserMessageBubble(
                content = message.content,
                timestamp = message.timestamp,
                onCopiedFeedback = onCopiedFeedback
            )
        } else {
            AssistantMessageBubble(
                content = message.content,
                thinkingContent = message.thinkingContent,
                timestamp = message.timestamp,
                modelId = message.modelUsed,
                isStreaming = false,
                isWaitingFirstToken = false,
                isHighThinking = message.thinkingContent != null,
                showRegenerate = isLastAssistantMessage && !isStreamingBusy,
                onRegenerate = onRegenerate,
                onCopiedFeedback = onCopiedFeedback
            )
        }
    }
}

@Composable
fun StreamingAssistantBubble(
    streaming: StreamingState,
    modifier: Modifier = Modifier
) {
    AssistantMessageBubble(
        content = streaming.contentText,
        thinkingContent = streaming.thinkingText.takeIf { it.isNotBlank() },
        timestamp = System.currentTimeMillis(),
        modelId = streaming.modelId,
        isStreaming = true,
        isWaitingFirstToken = streaming.isWaitingFirstToken,
        isHighThinking = streaming.isHighThinking,
        showRegenerate = false,
        onRegenerate = {},
        onCopiedFeedback = {},
        modifier = modifier
    )
}

@Composable
private fun UserMessageBubble(
    content: String,
    timestamp: Long,
    onCopiedFeedback: () -> Unit
) {
    val chatColors = LocalChatColors.current
    val clipboardManager = LocalClipboardManager.current
    var copied by remember(content) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.End
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 4.dp, end = 4.dp)
        ) {
            Text(
                text = formatMessageTime(timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.user_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.user_label),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 6.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            color = chatColors.userBubbleContainer,
            tonalElevation = 0.dp
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyLarge,
                color = chatColors.onUserBubbleContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        // Compact copy button for user message
        Row(
            modifier = Modifier.padding(top = 2.dp, end = 2.dp),
            horizontalArrangement = Arrangement.End
        ) {
            MessageActionChip(
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                label = stringResource(if (copied) R.string.action_copied else R.string.action_copy),
                testTag = "copy_user_message_button",
                onClick = {
                    clipboardManager.setText(AnnotatedString(content))
                    copied = true
                    onCopiedFeedback()
                }
            )
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    content: String,
    thinkingContent: String?,
    timestamp: Long,
    modelId: String?,
    isStreaming: Boolean,
    isWaitingFirstToken: Boolean,
    isHighThinking: Boolean,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onCopiedFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatColors.current
    val clipboardManager = LocalClipboardManager.current
    var copied by remember(content) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    val modelBadge = remember(modelId) {
        modelId?.let { AiModel.fromId(it).shortBadge }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.Start
    ) {
        // Avatar + Assistant Name + Model Pill + Timestamp
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_assistant_avatar_1795772729554),
                contentDescription = stringResource(R.string.assistant_label),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
            )

            Text(
                text = stringResource(R.string.assistant_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (modelBadge != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isHighThinking) {
                        chatColors.thinkingCardContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (isHighThinking) "$modelBadge · High" else modelBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighThinking) {
                            chatColors.thinkingAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = formatMessageTime(timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Main Assistant Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            color = chatColors.assistantBubbleContainer,
            border = BorderStroke(1.dp, chatColors.assistantBubbleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Thinking state before first token arrives
                if (isWaitingFirstToken) {
                    ThinkingStatusRow(isHighThinking = isHighThinking)
                }

                // Collapsible Thinking Process block (gemini-4-carbon / ThinkingLevel.HIGH)
                if (!thinkingContent.isNullOrBlank()) {
                    ThinkingProcessCard(
                        thinkingText = thinkingContent,
                        isActivelyThinking = isStreaming && content.isBlank()
                    )
                }

                // Markdown Response Body
                if (content.isNotBlank()) {
                    MarkdownRenderer(
                        markdown = content,
                        isStreaming = isStreaming
                    )
                }
            }
        }

        // Action row (Copy for every AI message, Regenerate for the last AI message)
        if (!isStreaming && content.isNotBlank()) {
            Row(
                modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessageActionChip(
                    icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    label = stringResource(if (copied) R.string.action_copied else R.string.action_copy),
                    testTag = "copy_assistant_message_button",
                    onClick = {
                        clipboardManager.setText(AnnotatedString(content))
                        copied = true
                        onCopiedFeedback()
                    }
                )

                if (showRegenerate) {
                    MessageActionChip(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.action_regenerate),
                        testTag = "regenerate_response_button",
                        onClick = onRegenerate
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingStatusRow(isHighThinking: Boolean) {
    val transition = rememberInfiniteTransition(label = "thinking_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 160, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    val dotColor = if (isHighThinking) {
        LocalChatColors.current.thinkingAccent
    } else {
        MaterialTheme.colorScheme.primary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isHighThinking) Icons.Rounded.Psychology else Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = dotColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(
                if (isHighThinking) R.string.deep_thinking_indicator else R.string.thinking_indicator
            ),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(dot1, dot2, dot3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(alpha)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun ThinkingProcessCard(
    thinkingText: String,
    isActivelyThinking: Boolean
) {
    val chatColors = LocalChatColors.current
    var expanded by remember { mutableStateOf(isActivelyThinking) }

    LaunchedEffect(isActivelyThinking) {
        if (isActivelyThinking) expanded = true
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = chatColors.thinkingCardContainer,
        border = BorderStroke(1.dp, chatColors.thinkingCardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("toggle_thinking_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = chatColors.thinkingAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isActivelyThinking) {
                            stringResource(R.string.deep_thinking_indicator)
                        } else {
                            stringResource(R.string.thinking_process_title)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = chatColors.thinkingAccent
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = chatColors.thinkingAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically()
            ) {
                Text(
                    text = if (isActivelyThinking) "$thinkingText ▍" else thinkingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun MessageActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier
            .height(32.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
