package com.toonystank.slpostdirectory.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AdminActivityLogDto
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AdminBlogPostDto
import com.toonystank.slpostdirectory.data.AdminUserRowDto
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.SiteSettingsDto
import com.toonystank.slpostdirectory.data.SiteVariableDto
import com.toonystank.slpostdirectory.ui.components.RemoteImage
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== ADMIN MORE BOTTOM SHEET =====

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminMoreBottomSheet(
    isAdminPlus: Boolean,
    isSuperAdmin: Boolean,
    onDismiss: () -> Unit,
    onSelectSection: (AdminSection) -> Unit,
    onOpenAddOffice: () -> Unit,
    onOpenProfile: () -> Unit,
    onExitToPublic: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "MISSION CONTROL TOOLS",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )

            if (isAdminPlus) {
                AdminSheetRow(Icons.Outlined.Add, "Add New Post Office", "Create a new office & GPS record", DeskGold, onOpenAddOffice)
            }
            AdminSheetRow(Icons.Outlined.Article, "Newsroom Studio", "Publish EN/SI/TA alerts, tariff news & guides", colors.primary) {
                onSelectSection(AdminSection.NEWSROOM)
            }
            if (isAdminPlus) {
                AdminSheetRow(Icons.Outlined.Tune, "Site Variables & Rates", "Edit live {{key}} placeholders & JSON tariffs", colors.primary) {
                    onSelectSection(AdminSection.VARIABLES)
                }
            }
            if (isSuperAdmin) {
                AdminSheetRow(Icons.Outlined.Group, "Users & Access", "Roles, suspension, 2FA reset & Beta flags", colors.primary) {
                    onSelectSection(AdminSection.USERS)
                }
            }
            AdminSheetRow(Icons.Outlined.History, "Staff Audit Log", "Full chronological moderation & edit trail", colors.foreground) {
                onSelectSection(AdminSection.ACTIVITY)
            }
            if (isSuperAdmin) {
                AdminSheetRow(Icons.Outlined.Settings, "System & Backups", "Site toggles, JSON backup & markdown migration", colors.foreground) {
                    onSelectSection(AdminSection.SYSTEM)
                }
            }

            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))

            AdminSheetRow(Icons.Outlined.Person, "My Account & Profile", "Switch to contributor profile & saved items", colors.mutedForeground, onOpenProfile)
            AdminSheetRow(Icons.Outlined.Public, "Return to Public Site", "Exit Mission Control back to Lanka Post", colors.mutedForeground, onExitToPublic)
            AdminSheetRow(Icons.Outlined.Logout, "Sign Out", "End this Android session", DeskCrimson, onSignOut)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AdminSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.background)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
            Text(subtitle, fontSize = 11.5.sp, color = colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ===== 1. NEWSROOM STUDIO =====

@Composable
internal fun AdminNewsroomView(
    apiClient: AdminApiClient,
    autoOpenComposer: Boolean,
    onConsumeAutoOpen: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var posts by remember { mutableStateOf<List<AdminBlogPostDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var editingPost by remember { mutableStateOf<AdminBlogPostDto?>(null) }
    var composerOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<AdminBlogPostDto?>(null) }

    suspend fun loadPosts() {
        loading = true
        apiClient.getAdminPosts().onSuccess { posts = it }
        loading = false
    }

    LaunchedEffect(Unit) { loadPosts() }
    LaunchedEffect(autoOpenComposer) {
        if (autoOpenComposer) {
            editingPost = null
            composerOpen = true
            onConsumeAutoOpen()
        }
    }

    val filtered = remember(posts, query, categoryFilter) {
        val q = query.trim().lowercase()
        posts.filter { p ->
            (categoryFilter == "ALL" || p.category.equals(categoryFilter, ignoreCase = true)) &&
                (q.isBlank() || p.title.lowercase().contains(q) || p.slug.lowercase().contains(q))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search dispatches...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            editingPost = null
                            composerOpen = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    ) {
                        Icon(Icons.Outlined.Add, "New Dispatch", modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("ALL", "ALERT", "NEWS", "TARIFF", "GUIDE").forEach { cat ->
                        FilterPillChip(cat, categoryFilter == cat) { categoryFilter = cat }
                    }
                }
            }
        }

        if (loading && posts.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
        }

        items(filtered, key = { it.id }) { post ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = post.category,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (post.category == "ALERT") DeskCrimson else colors.primary,
                        )
                        Text(
                            text = if (post.published) "PUBLISHED" else "DRAFT",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (post.published) colors.statusOpen else colors.mutedForeground,
                        )
                        if (post.featured) {
                            Text("★ FEATURED", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB48200))
                        }
                    }
                    Text(post.date.take(10), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = colors.mutedForeground)
                }
                Text(post.title, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = colors.foreground)
                if (post.excerpt.isNotBlank()) {
                    Text(post.excerpt, fontSize = 12.sp, color = colors.mutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            editingPost = post
                            composerOpen = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { deleteTarget = post },
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.7f).height(38.dp),
                    ) {
                        Icon(Icons.Outlined.Delete, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (composerOpen) {
        AdminNewsComposerDialog(
            initial = editingPost,
            apiClient = apiClient,
            onDismiss = { composerOpen = false },
            onSaved = {
                composerOpen = false
                scope.launch { loadPosts() }
            },
        )
    }

    deleteTarget?.let { p ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Dispatch?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Remove \"${p.title}\" permanently from the newsroom?") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            apiClient.deleteAdminPost(p.id).onSuccess {
                                posts = posts.filterNot { it.id == p.id }
                                deleteTarget = null
                                Toast.makeText(context, "Dispatch deleted", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Delete failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AdminNewsComposerDialog(
    initial: AdminBlogPostDto?,
    apiClient: AdminApiClient,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalLankaPostColors.current

    var langTab by remember { mutableStateOf("en") }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var slug by remember { mutableStateOf(initial?.slug.orEmpty()) }
    var excerpt by remember { mutableStateOf(initial?.excerpt.orEmpty()) }
    var body by remember { mutableStateOf(initial?.contentHtml.orEmpty()) }

    var titleSi by remember { mutableStateOf(initial?.titleSi.orEmpty()) }
    var excerptSi by remember { mutableStateOf(initial?.excerptSi.orEmpty()) }
    var bodySi by remember { mutableStateOf(initial?.contentHtmlSi.orEmpty()) }

    var titleTa by remember { mutableStateOf(initial?.titleTa.orEmpty()) }
    var excerptTa by remember { mutableStateOf(initial?.excerptTa.orEmpty()) }
    var bodyTa by remember { mutableStateOf(initial?.contentHtmlTa.orEmpty()) }

    var category by remember { mutableStateOf(initial?.category ?: "ALERT") }
    var featured by remember { mutableStateOf(initial?.featured ?: (category == "ALERT")) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    var sourceUrl by remember { mutableStateOf(initial?.sourceUrl.orEmpty()) }
    var coverImage by remember { mutableStateOf(initial?.coverImage.orEmpty()) }
    var uploadingCover by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadingCover = true
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes != null) {
                apiClient.uploadImageToUploadcare("admin", bytes, fileName = "cover.jpg")
                    .onSuccess { (cdnUrl, _) ->
                        coverImage = cdnUrl
                        Toast.makeText(context, "Cover uploaded!", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Cover upload failed", Toast.LENGTH_LONG).show()
                    }
            }
            uploadingCover = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Dispatch" else "Edit Dispatch", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALERT", "NEWS", "TARIFF", "GUIDE").forEach { c ->
                        FilterPillChip(c, category == c) { category = c }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("en" to "English", "si" to "සිංහල", "ta" to "தமிழ்").forEach { (id, lbl) ->
                        FilterPillChip(lbl, langTab == id) { langTab = id }
                    }
                }

                when (langTab) {
                    "en" -> {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline (EN) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = slug, onValueChange = { slug = it }, label = { Text("URL Slug (auto if blank)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = excerpt, onValueChange = { excerpt = it }, label = { Text("Short Summary (EN)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Body / HTML (EN) *") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    }
                    "si" -> {
                        OutlinedTextField(value = titleSi, onValueChange = { titleSi = it }, label = { Text("Headline (සිංහල)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = excerptSi, onValueChange = { excerptSi = it }, label = { Text("Summary (සිංහල)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bodySi, onValueChange = { bodySi = it }, label = { Text("Body / HTML (සිංහල)") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        OutlinedTextField(value = titleTa, onValueChange = { titleTa = it }, label = { Text("Headline (தமிழ்)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = excerptTa, onValueChange = { excerptTa = it }, label = { Text("Summary (தமிழ்)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bodyTa, onValueChange = { bodyTa = it }, label = { Text("Body / HTML (தமிழ்)") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    }
                }

                OutlinedTextField(value = sourceUrl, onValueChange = { sourceUrl = it }, label = { Text("Official Circular Source URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (coverImage.isNotBlank()) {
                    RemoteImage(
                        url = coverImage,
                        contentDescription = "Cover preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)),
                    )
                }
                OutlinedButton(
                    onClick = { coverPicker.launch("image/*") },
                    enabled = !uploadingCover,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploadingCover) "Uploading..." else "Upload Cover Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published Live", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = published, onCheckedChange = { published = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured / Breaking Pin", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && title.isNotBlank() && body.isNotBlank(),
                onClick = {
                    saving = true
                    scope.launch {
                        apiClient.saveAdminPost(
                            id = initial?.id,
                            title = title,
                            slug = slug,
                            excerpt = excerpt.ifBlank { title },
                            contentHtml = body,
                            category = category,
                            featured = featured,
                            published = published,
                            titleSi = titleSi.takeIf { it.isNotBlank() },
                            excerptSi = excerptSi.takeIf { it.isNotBlank() },
                            contentHtmlSi = bodySi.takeIf { it.isNotBlank() },
                            titleTa = titleTa.takeIf { it.isNotBlank() },
                            excerptTa = excerptTa.takeIf { it.isNotBlank() },
                            contentHtmlTa = bodyTa.takeIf { it.isNotBlank() },
                            coverImage = coverImage.takeIf { it.isNotBlank() },
                            sourceUrl = sourceUrl.takeIf { it.isNotBlank() },
                        ).onSuccess {
                            Toast.makeText(context, "Dispatch saved!", Toast.LENGTH_SHORT).show()
                            onSaved()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_LONG).show()
                        }
                        saving = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
            ) { Text(if (saving) "Saving..." else "Save Dispatch", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ===== 2. USERS & ACCESS (SUPER ADMIN) =====

@Composable
internal fun AdminUsersView(
    session: AuthSessionState,
    apiClient: AdminApiClient,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("ALL") }
    var users by remember { mutableStateOf<List<AdminUserRowDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var createOpen by remember { mutableStateOf(false) }
    var manageTarget by remember { mutableStateOf<AdminUserRowDto?>(null) }

    suspend fun loadUsers() {
        loading = true
        apiClient.getAdminUsers(query = query, role = roleFilter).onSuccess { users = it }
        loading = false
    }

    LaunchedEffect(query, roleFilter) {
        delay(180)
        loadUsers()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search users by name or email...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = { createOpen = true },
                        colors = ButtonDefaults.buttonColors(containerColor = DeskGold, contentColor = Color(0xFF1A1714)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    ) { Icon(Icons.Outlined.Add, "Create User", modifier = Modifier.size(18.dp)) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("ALL", "SUPER_ADMIN", "ADMIN", "MODERATOR", "CONTRIBUTOR").forEach { r ->
                        FilterPillChip(r.replace("_", " "), roleFilter == r) { roleFilter = r }
                    }
                }
            }
        }

        if (loading && users.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
        }

        items(users, key = { it.id }) { u ->
            val isSelf = u.id == session.user?.id
            val suspended = u.status == "SUSPENDED"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.name + if (isSelf) " (You)" else "", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = colors.foreground)
                        Text(u.email, color = colors.mutedForeground, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        text = if (suspended) "SUSPENDED" else u.role.replace("_", " "),
                        color = if (suspended) DeskCrimson else colors.statusOpen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "${if (u.twoFactorEnabled) "2FA On" else "2FA Off"} · ${if (u.mailRoutingBetaEnabled) "Beta On" else "Beta Off"} · ${u._count.sessions} sessions · ${u._count.edits} edits",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = colors.mutedForeground,
                )
                if (!isSelf) {
                    OutlinedButton(
                        onClick = { manageTarget = u },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Manage Access & Security", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (createOpen) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("MODERATOR") }
        AlertDialog(
            onDismissRequest = { createOpen = false },
            title = { Text("Create Staff / User Account", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Temporary Password (min 8)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CONTRIBUTOR", "MODERATOR", "ADMIN", "SUPER_ADMIN").forEach { r ->
                            FilterPillChip(r.replace("_", " "), role == r) { role = r }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && email.contains("@") && password.length >= 8,
                    onClick = {
                        scope.launch {
                            apiClient.createAdminUser(name, email, password, role).onSuccess {
                                createOpen = false
                                loadUsers()
                                Toast.makeText(context, "User created!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
                ) { Text("Create", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { createOpen = false }) { Text("Cancel") } },
        )
    }

    manageTarget?.let { u ->
        var selRole by remember(u.id) { mutableStateOf(u.role) }
        var betaOn by remember(u.id) { mutableStateOf(u.mailRoutingBetaEnabled) }
        var tempPwd by remember(u.id) { mutableStateOf("") }
        val suspended = u.status == "SUSPENDED"

        AlertDialog(
            onDismissRequest = { manageTarget = null },
            title = { Text(u.name, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(u.email, fontSize = 12.sp, color = colors.mutedForeground)
                    Text("Role", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CONTRIBUTOR", "MODERATOR", "ADMIN", "SUPER_ADMIN").forEach { r ->
                            FilterPillChip(r.replace("_", " "), selRole == r) { selRole = r }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mail Routing Beta", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = betaOn, onCheckedChange = { betaOn = it })
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                apiClient.updateAdminUser(u.id, role = selRole, mailRoutingBetaEnabled = betaOn).onSuccess {
                                    loadUsers()
                                    Toast.makeText(context, "Access updated!", Toast.LENGTH_SHORT).show()
                                    manageTarget = null
                                }.onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = DeskGold),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save Role & Beta", fontWeight = FontWeight.Bold) }

                    HorizontalDivider(color = colors.border)
                    OutlinedTextField(
                        value = tempPwd,
                        onValueChange = { tempPwd = it },
                        label = { Text("Set Temporary Password (min 8)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        enabled = tempPwd.length >= 8,
                        onClick = {
                            scope.launch {
                                apiClient.resetUserPassword(u.id, tempPwd).onSuccess {
                                    tempPwd = ""
                                    Toast.makeText(context, "Password reset!", Toast.LENGTH_SHORT).show()
                                }.onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Apply New Password", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val next = if (suspended) "ACTIVE" else "SUSPENDED"
                                    apiClient.updateAdminUser(u.id, status = next).onSuccess {
                                        loadUsers()
                                        manageTarget = null
                                        Toast.makeText(context, "Status -> $next", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(if (suspended) "Reactivate" else "Suspend", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    apiClient.updateAdminUser(u.id, revokeSessions = true).onSuccess {
                                        loadUsers()
                                        Toast.makeText(context, "All sessions revoked", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Revoke Sessions", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (u.emailVerified.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        apiClient.verifyUserEmail(u.id).onSuccess {
                                            loadUsers()
                                            Toast.makeText(context, "Email force-verified", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("Verify Email", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                        if (u.twoFactorEnabled) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        apiClient.resetUser2FA(u.id).onSuccess {
                                            loadUsers()
                                            Toast.makeText(context, "2FA reset", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("Reset 2FA", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                apiClient.deleteAdminUser(u.id).onSuccess {
                                    loadUsers()
                                    manageTarget = null
                                    Toast.makeText(context, "User deleted", Toast.LENGTH_SHORT).show()
                                }.onFailure { Toast.makeText(context, it.message ?: "Delete failed", Toast.LENGTH_LONG).show() }
                            }
                        },
                        border = BorderStroke(1.dp, DeskCrimson.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Delete User Account", color = DeskCrimson, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            },
            confirmButton = { TextButton(onClick = { manageTarget = null }) { Text("Done") } },
        )
    }
}

// ===== 3. SITE VARIABLES & TARIFF OVERRIDES =====

@Composable
internal fun AdminVariablesView(
    apiClient: AdminApiClient,
    isAdminPlus: Boolean,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var variables by remember { mutableStateOf<List<SiteVariableDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var editTarget by remember { mutableStateOf<SiteVariableDto?>(null) }
    var addOpen by remember { mutableStateOf(false) }

    suspend fun loadVars() {
        loading = true
        apiClient.getSiteVariables().onSuccess { variables = it }
        loading = false
    }

    LaunchedEffect(Unit) { loadVars() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Site Variables & Live Rates", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = colors.foreground)
                    Text("Used in {{placeholder}} templates and live tariff configs.", fontSize = 12.sp, color = colors.mutedForeground)
                }
                if (isAdminPlus) {
                    Button(
                        onClick = {
                            editTarget = null
                            addOpen = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeskGold, contentColor = Color(0xFF1A1714)),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (loading && variables.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.primary) } }
        }

        items(variables, key = { it.key }) { v ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .clickable(enabled = isAdminPlus) {
                        editTarget = v
                        addOpen = true
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("{{${v.key}}}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = colors.primary)
                    if (isAdminPlus) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    apiClient.deleteSiteVariable(v.key).onSuccess {
                                        variables = variables.filterNot { it.key == v.key }
                                        Toast.makeText(context, "Deleted ${v.key}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(Icons.Outlined.Delete, "Delete", tint = colors.mutedForeground, modifier = Modifier.size(16.dp)) }
                    }
                }
                Text(v.value, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = colors.foreground, maxLines = 4, overflow = TextOverflow.Ellipsis)
                if (!v.description.isNullOrBlank()) {
                    Text(v.description, fontSize = 11.5.sp, color = colors.mutedForeground)
                }
            }
        }
    }

    if (addOpen) {
        var key by remember(editTarget) { mutableStateOf(editTarget?.key.orEmpty()) }
        var value by remember(editTarget) { mutableStateOf(editTarget?.value.orEmpty()) }
        var desc by remember(editTarget) { mutableStateOf(editTarget?.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(if (editTarget == null) "Add Variable" else "Edit {{${editTarget!!.key}}}", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = key, onValueChange = { key = it }, enabled = editTarget == null, label = { Text("Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value (string or JSON)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = key.isNotBlank() && value.isNotBlank(),
                    onClick = {
                        scope.launch {
                            apiClient.saveSiteVariable(key, value, desc).onSuccess {
                                addOpen = false
                                loadVars()
                                Toast.makeText(context, "Saved {{$key}}", Toast.LENGTH_SHORT).show()
                            }.onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { addOpen = false }) { Text("Cancel") } },
        )
    }
}

// ===== 4. STAFF AUDIT LOG =====

@Composable
internal fun AdminActivityLogView(apiClient: AdminApiClient) {
    val colors = LocalLankaPostColors.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var actionFilter by remember { mutableStateOf("ALL") }
    var logs by remember { mutableStateOf<List<AdminActivityLogDto>>(emptyList()) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(query, actionFilter) {
        delay(180)
        loading = true
        apiClient.getActivityLogs(query = query, action = actionFilter).onSuccess { (list, cursor) ->
            logs = list
            nextCursor = cursor
        }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter audit trail by actor or details...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("ALL", "MODERATE_EDIT", "OFFICE_UPDATE", "PLACE_UPDATE", "BLOG_UPDATE", "USER_UPDATE").forEach { a ->
                        FilterPillChip(a.replace("_", " "), actionFilter == a) { actionFilter = a }
                    }
                }
            }
        }

        if (loading && logs.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.primary) } }
        }

        items(logs, key = { it.id }) { log ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(log.action.replace("_", " "), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.primary)
                    Text(log.createdAt.take(16).replace("T", " "), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = colors.mutedForeground)
                }
                Text(log.user?.name ?: "System", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = colors.foreground)
                if (!log.details.isNullOrBlank()) {
                    Text(log.details, fontSize = 12.sp, color = colors.mutedForeground)
                }
            }
        }

        if (!nextCursor.isNullOrBlank()) {
            item {
                OutlinedButton(
                    onClick = {
                        val cursor = nextCursor
                        scope.launch {
                            apiClient.getActivityLogs(query = query, action = actionFilter, cursor = cursor).onSuccess { (more, next) ->
                                logs = logs + more
                                nextCursor = next
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Load Older Logs", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ===== 5. SYSTEM & BACKUPS (SUPER ADMIN) =====

@Composable
internal fun AdminSystemView(
    apiClient: AdminApiClient,
    siteSettings: SiteSettingsDto,
    onSettingsUpdated: (SiteSettingsDto) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var migrating by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Sitewide Feature Flags", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = colors.foreground)

                SystemToggleRow(
                    title = "Display Ads Sitewide",
                    subtitle = "Toggle AdSense banners across web directory & calculators.",
                    checked = siteSettings.adsEnabled,
                    onCheckedChange = { next ->
                        scope.launch {
                            apiClient.updateSiteSettings(adsEnabled = next)
                                .onSuccess { onSettingsUpdated(it) }
                                .onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                        }
                    },
                )
                HorizontalDivider(color = colors.border)
                SystemToggleRow(
                    title = "Mail Routing Beta Available",
                    subtitle = "Master kill-switch for the Post Routes sorting & bag hub.",
                    checked = siteSettings.mailRoutingBetaAvailable,
                    onCheckedChange = { next ->
                        scope.launch {
                            apiClient.updateSiteSettings(mailRoutingBetaAvailable = next)
                                .onSuccess { onSettingsUpdated(it) }
                                .onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                        }
                    },
                )
                HorizontalDivider(color = colors.border)
                SystemToggleRow(
                    title = "Allow Self Opt-In to Routing Beta",
                    subtitle = "Let signed-in users toggle Mail Routing Beta in Profile Labs.",
                    checked = siteSettings.mailRoutingSelfOptIn,
                    onCheckedChange = { next ->
                        scope.launch {
                            apiClient.updateSiteSettings(mailRoutingSelfOptIn = next)
                                .onSuccess { onSettingsUpdated(it) }
                                .onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                        }
                    },
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Database Maintenance & Backups", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = colors.foreground)
                Button(
                    enabled = !exporting,
                    onClick = {
                        exporting = true
                        scope.launch {
                            apiClient.downloadBackupSummary().onSuccess { jsonPayload ->
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Lanka Post Directory Backup JSON")
                                    putExtra(Intent.EXTRA_TEXT, jsonPayload.take(90_000))
                                }
                                runCatching { context.startActivity(Intent.createChooser(share, "Export Backup JSON")) }
                                Toast.makeText(context, "Backup exported (${jsonPayload.length / 1024} KB)", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Backup failed", Toast.LENGTH_LONG).show()
                            }
                            exporting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = DeskGold),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Icon(Icons.Outlined.FileDownload, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (exporting) "Exporting Backup..." else "Export Database Backup JSON", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    enabled = !migrating,
                    onClick = {
                        migrating = true
                        scope.launch {
                            apiClient.migrateMarkdownBlogs().onSuccess { count ->
                                Toast.makeText(context, "Migrated $count legacy markdown posts!", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Migration failed", Toast.LENGTH_LONG).show()
                            }
                            migrating = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (migrating) "Migrating..." else "Migrate Legacy Markdown Posts", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SystemToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
            Text(subtitle, fontSize = 11.5.sp, color = colors.mutedForeground)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
