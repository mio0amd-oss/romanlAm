package ir.romanism.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.romanism.reader.network.FaqItem
import ir.romanism.reader.network.MyRequest
import ir.romanism.reader.network.MyTicket
import ir.romanism.reader.network.PostsRepository
import ir.romanism.reader.network.SupportLink
import kotlinx.coroutines.launch

// ==================== تنظیم نمایش (مثل سایت) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DisplaySettingsSheet(
    darkTheme: Boolean,
    paletteIndex: Int,
    layoutMode: LayoutMode,
    onDarkThemeChange: (Boolean) -> Unit,
    onPaletteChange: (Int) -> Unit,
    onLayoutChange: (LayoutMode) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PlumSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "تنظیم نمایش",
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "تم تیره",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink
                    )
                    Text(
                        if (darkTheme) "الان تیره است" else "الان روشن است",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft
                    )
                }
                Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
            }

            Spacer(Modifier.height(20.dp))
            Text("رنگ‌بندی", style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AppPalettes.size) { index ->
                    val palette = AppPalettes[index]
                    val selected = index == paletteIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onPaletteChange(index) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(palette.main),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "انتخاب شده",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            palette.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) RoseMain else InkSoft
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("چیدمان رمان‌ها", style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LayoutMode.values().forEach { mode ->
                    FilterChip(
                        selected = layoutMode == mode,
                        onClick = { onLayoutChange(mode) },
                        label = { Text(mode.label) },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PlumSurfaceHigh,
                            selectedContainerColor = RoseMain,
                            labelColor = InkSoft,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ==================== پشتیبانی (مثل ربات) ====================

private enum class SupportTab(val label: String) {
    LINKS("تمام لینک‌ها"),
    FAQ("سوالات متداول"),
    REQUEST("درخواست رمان"),
    ASK("سوال آنلاین"),
    MY("وضعیت من"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SupportSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(SupportTab.LINKS) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var links by remember { mutableStateOf<List<SupportLink>>(emptyList()) }
    var faqs by remember { mutableStateOf<List<FaqItem>>(emptyList()) }
    var myRequests by remember { mutableStateOf<List<MyRequest>>(emptyList()) }
    var myTickets by remember { mutableStateOf<List<MyTicket>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }

    var requestTitle by remember { mutableStateOf("") }
    var requestAuthor by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(tab) {
        error = null
        when (tab) {
            SupportTab.LINKS -> if (links.isEmpty()) {
                loading = true
                try {
                    links = PostsRepository.fetchSupportLinks()
                } catch (e: Exception) {
                    error = "لینک‌ها نیامد؛ اینترنت را چک کن و دوباره امتحان کن."
                }
                loading = false
            }
            SupportTab.FAQ -> if (faqs.isEmpty()) {
                loading = true
                try {
                    faqs = PostsRepository.fetchFaqs()
                } catch (e: Exception) {
                    error = "سوالات نیامد؛ اینترنت را چک کن و دوباره امتحان کن."
                }
                loading = false
            }
            SupportTab.MY -> {
                loading = true
                try {
                    val (requests, tickets) = PostsRepository.fetchMyStatus(context)
                    myRequests = requests
                    myTickets = tickets
                } catch (e: Exception) {
                    error = "وضعیت نیامد؛ اینترنت را چک کن و دوباره امتحان کن."
                }
                loading = false
            }
            else -> Unit
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PlumSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text("پشتیبانی رمانیسم", style = MaterialTheme.typography.titleLarge, color = Ink)
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SupportTab.values().size) { index ->
                    val item = SupportTab.values()[index]
                    FilterChip(
                        selected = tab == item,
                        onClick = { tab = item; message = null },
                        label = { Text(item.label) },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PlumSurfaceHigh,
                            selectedContainerColor = RoseMain,
                            labelColor = InkSoft,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = RoseMain, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = RoseMain)
                    Spacer(Modifier.height(10.dp))
                }
                message?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink)
                    Spacer(Modifier.height(10.dp))
                }

                when (tab) {
                    SupportTab.LINKS -> {
                        Text(
                            "🔱KING ROMAN🔱",
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink
                        )
                        Spacer(Modifier.height(8.dp))
                        links.forEach { link ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        val url = when {
                                            link.value.startsWith("http") -> link.value
                                            link.value.startsWith("@") &&
                                                (link.label.contains("سروش")) ->
                                                "https://splus.ir/" + link.value.removePrefix("@")
                                            link.value.startsWith("@") &&
                                                (link.label.contains("بله")) ->
                                                "https://ble.ir/" + link.value.removePrefix("@")
                                            link.value.contains(".") ->
                                                "https://" + link.value
                                            else -> link.value
                                        }
                                        openUrl(context, url)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PlumSurfaceHigh),
                                border = BorderStroke(0.5.dp, OutlineSoft.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        link.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkSoft
                                    )
                                    Text(
                                        link.value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RoseMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    SupportTab.FAQ -> {
                        faqs.forEach { faq ->
                            var expanded by remember(faq.question) { mutableStateOf(false) }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable { expanded = !expanded },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PlumSurfaceHigh),
                                border = BorderStroke(0.5.dp, OutlineSoft.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        faq.question,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Ink
                                    )
                                    if (expanded) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            faq.answer,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSoft
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SupportTab.REQUEST -> {
                        Text(
                            "اسم رمانی که تو سایت نیست را بفرست؛ اول چک می‌کنیم هست یا نه.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = requestTitle,
                            onValueChange = { requestTitle = it },
                            label = { Text("اسم رمان") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = requestAuthor,
                            onValueChange = { requestAuthor = it },
                            label = { Text("نویسنده (اگه می‌دونی)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (requestTitle.isBlank() || sending) return@Button
                                scope.launch {
                                    sending = true
                                    message = null
                                    error = null
                                    try {
                                        val result = PostsRepository.sendNovelRequest(
                                            context,
                                            requestTitle.trim(),
                                            requestAuthor.trim()
                                        )
                                        message = result.message
                                        if (result.ok && !result.exists) {
                                            requestTitle = ""
                                            requestAuthor = ""
                                        }
                                    } catch (e: Exception) {
                                        error = "ارسال نشد؛ اینترنت را چک کن و دوباره امتحان کن."
                                    }
                                    sending = false
                                }
                            },
                            enabled = !sending && requestTitle.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseMain),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (sending) "در حال ارسال…" else "ثبت درخواست", color = Color.White)
                        }
                    }

                    SupportTab.ASK -> {
                        Text(
                            "سوالت را بنویس؛ ادمین‌ها جواب می‌دهند و جوابش در «وضعیت من» می‌آید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = question,
                            onValueChange = { question = it },
                            label = { Text("سوال تو") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 110.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (question.isBlank() || sending) return@Button
                                scope.launch {
                                    sending = true
                                    message = null
                                    error = null
                                    try {
                                        val ok = PostsRepository.sendQuestion(
                                            context,
                                            question.trim()
                                        )
                                        message = if (ok) {
                                            question = ""
                                            "سؤالت رسید ✅ جوابش در «وضعیت من» می‌آید."
                                        } else {
                                            "ارسال نشد؛ دوباره امتحان کن."
                                        }
                                    } catch (e: Exception) {
                                        error = "ارسال نشد؛ اینترنت را چک کن و دوباره امتحان کن."
                                    }
                                    sending = false
                                }
                            },
                            enabled = !sending && question.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseMain),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (sending) "در حال ارسال…" else "ارسال سوال", color = Color.White)
                        }
                    }

                    SupportTab.MY -> {
                        Text(
                            "درخواست‌های رمان",
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink
                        )
                        Spacer(Modifier.height(6.dp))
                        if (myRequests.isEmpty() && !loading) {
                            Text(
                                "هنوز درخواستی نداده‌ای.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSoft
                            )
                        }
                        myRequests.forEach { request ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PlumSurfaceHigh)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "«${request.title}»" +
                                            if (request.author.isNotBlank()) " — ${request.author}" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Ink
                                    )
                                    Text(
                                        "وضعیت: " + statusLabel(request.status),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RoseMain
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "سوال‌های من",
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink
                        )
                        Spacer(Modifier.height(6.dp))
                        if (myTickets.isEmpty() && !loading) {
                            Text(
                                "هنوز سوالی نپرسیده‌ای.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSoft
                            )
                        }
                        myTickets.forEach { ticket ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PlumSurfaceHigh)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        ticket.question,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Ink
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    if (ticket.answer.isNotBlank()) {
                                        Text(
                                            "جواب: ${ticket.answer}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSoft
                                        )
                                    } else {
                                        Text(
                                            "وضعیت: " + statusLabel(ticket.status),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = RoseMain
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun statusLabel(status: String): String = when (status.lowercase()) {
    "pending", "open" -> "در انتظار"
    "done", "answered", "closed" -> "انجام شد"
    "rejected" -> "رد شد"
    else -> status.ifBlank { "در انتظار" }
}
