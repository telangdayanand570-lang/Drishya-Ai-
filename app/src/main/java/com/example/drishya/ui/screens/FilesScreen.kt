package com.example.drishya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.DrishyaProject
import com.example.drishya.model.WorkflowType
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.formatDurationSeconds
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.*

@Composable
fun FilesScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onOpenProject: (DrishyaProject) -> Unit,
    onNewScriptToVideo: () -> Unit,
    onNewAudioToVideo: () -> Unit,
    onNewDesign: () -> Unit
) {
    val projects by viewModel.projects.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableIntStateOf(0) } // 0=All, 1=Video, 2=Audio, 3=Design
    var isGridView by remember { mutableStateOf(false) }
    var showNewMenu by remember { mutableStateOf(false) }
    var renamingProject by remember { mutableStateOf<DrishyaProject?>(null) }

    val filtered = remember(projects, searchQuery, filterTab) {
        projects.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.title.contains(searchQuery, ignoreCase = true) ||
                p.rawScript.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterTab) {
                1 -> p.workflowType == WorkflowType.SCRIPT_TO_VIDEO
                2 -> p.workflowType == WorkflowType.AUDIO_TO_VIDEO || p.workflowType == WorkflowType.VOICEOVER
                3 -> p.workflowType == WorkflowType.DESIGN
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp)
    ) {
        // Header + "+ New" dropdown menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.filesTitle,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Box {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CrimsonPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { showNewMenu = true }
                        .testTag("files_new_menu_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.newBtn.removePrefix("+").trim(), color = PureWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
                DropdownMenu(expanded = showNewMenu, onDismissRequest = { showNewMenu = false }) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.MovieCreation, null, tint = CrimsonPrimary) },
                        text = { Text(strings.scriptToVideo) },
                        onClick = { showNewMenu = false; onNewScriptToVideo() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.GraphicEq, null, tint = EditorViolet) },
                        text = { Text(strings.audioToVideo) },
                        onClick = { showNewMenu = false; onNewAudioToVideo() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = AccentAmber) },
                        text = { Text(strings.tabDesign) },
                        onClick = { showNewMenu = false; onNewDesign() }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Search + List/Grid toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchProjects) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = CrimsonPrimary,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f).testTag("files_search_input")
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { isGridView = !isGridView }
                    .testTag("files_toggle_grid_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle list or grid"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips: All | Video | Audio | Design
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val labels = listOf(strings.filterAll, strings.filterVideo, strings.filterAudio, strings.filterDesign)
            items(labels.indices.toList()) { idx ->
                val selected = filterTab == idx
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) InkBlack else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { filterTab = idx }
                ) {
                    Text(
                        text = labels[idx],
                        color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (projects.isEmpty()) {
            // Clean Empty State
            Box(
                modifier = Modifier.fillMaxSize().padding(bottom = 110.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(CrimsonSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, null, tint = CrimsonPrimary, modifier = Modifier.size(36.dp))
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(strings.emptyFilesTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            strings.emptyFilesDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        DrishyaGradientButton(
                            text = strings.scriptToVideo,
                            icon = Icons.Rounded.Add,
                            onClick = onNewScriptToVideo
                        )
                    }
                }
            }
        } else {
            // Recent Carousel
            if (searchQuery.isBlank() && filterTab == 0) {
                Text(strings.recentProjects, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects.take(6), key = { "recent_${it.id}" }) { proj ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenProject(proj) }
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .background(Brush.linearGradient(listOf(CrimsonPrimary, EditorBgDark)))
                                ) {
                                    proj.coverVisualUrl?.let { cover ->
                                        AsyncImage(
                                            model = cover,
                                            contentDescription = proj.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            formatDurationSeconds((proj.totalDurationMs / 1000).toInt()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PureWhite
                                        )
                                    }
                                }
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { proj ->
                        ProjectGridCard(
                            project = proj,
                            onOpen = { onOpenProject(proj) },
                            onRename = { renamingProject = proj },
                            onDuplicate = { viewModel.duplicateProject(proj.id) },
                            onDelete = { viewModel.deleteProject(proj.id) },
                            onLongToShorts = { viewModel.createShortsFromLongProject(proj) {} }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { proj ->
                        ProjectListCard(
                            project = proj,
                            onOpen = { onOpenProject(proj) },
                            onRename = { renamingProject = proj },
                            onDuplicate = { viewModel.duplicateProject(proj.id) },
                            onDelete = { viewModel.deleteProject(proj.id) },
                            onLongToShorts = { viewModel.createShortsFromLongProject(proj) {} }
                        )
                    }
                }
            }
        }
    }

    renamingProject?.let { proj ->
        var titleInput by remember(proj.id) { mutableStateOf(proj.title) }
        AlertDialog(
            onDismissRequest = { renamingProject = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameProject(proj.id, titleInput)
                    renamingProject = null
                }) { Text("Save", color = CrimsonPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { renamingProject = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProjectListCard(
    project: DrishyaProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onLongToShorts: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(CrimsonPrimary, EditorBgDark))),
                contentAlignment = Alignment.Center
            ) {
                val cover = project.coverVisualUrl
                if (cover != null) {
                    AsyncImage(model = cover, contentDescription = project.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Rounded.Movie, null, tint = PureWhite)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(project.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    "${project.orientation.ratioText} · ${project.scenes.size} scenes · ${formatDurationSeconds((project.totalDurationMs / 1000).toInt())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, "Project actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menuOpen = false; onDuplicate() })
                    if (project.scenes.size >= 2) {
                        DropdownMenuItem(text = { Text("Long → Shorts (9:16)") }, onClick = { menuOpen = false; onLongToShorts() })
                    }
                    DropdownMenuItem(text = { Text("Delete", color = CrimsonPrimary) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun ProjectGridCard(
    project: DrishyaProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onLongToShorts: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(Brush.linearGradient(listOf(CrimsonPrimary, EditorBgDark)))
            ) {
                project.coverVisualUrl?.let { cover ->
                    AsyncImage(model = cover, contentDescription = project.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, "Actions", tint = PureWhite)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menuOpen = false; onDuplicate() })
                        DropdownMenuItem(text = { Text("Long → Shorts") }, onClick = { menuOpen = false; onLongToShorts() })
                        DropdownMenuItem(text = { Text("Delete", color = CrimsonPrimary) }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(project.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${project.orientation.ratioText} · ${project.scenes.size} scenes", style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
        }
    }
}
