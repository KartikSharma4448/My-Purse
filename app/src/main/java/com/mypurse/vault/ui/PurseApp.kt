package com.mypurse.vault.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mypurse.vault.UiMessage
import com.mypurse.vault.VaultViewModel
import com.mypurse.vault.data.VaultRepository
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

@Composable
fun PurseApp(vm: VaultViewModel, activity: FragmentActivity) {
    PurseTheme {
        val colors = MaterialTheme.colorScheme
        val state by vm.state.collectAsStateWithLifecycle()
        var introDone by rememberSaveable { mutableStateOf(false) }
        var pendingImportUri by rememberSaveable { mutableStateOf<String?>(null) }
        var suppressLock by rememberSaveable { mutableStateOf(false) }
        val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pendingImportUri = uri?.toString()
        }
        val prefs = remember(activity) { VaultPreferences(activity) }
        val lockEnabled by prefs.lockEnabled.collectAsStateWithLifecycle(initialValue = null)
        val localVaultConsentAccepted by prefs.localVaultConsentAccepted.collectAsStateWithLifecycle(initialValue = null)
        val consentScope = rememberCoroutineScope()
        var unlocked by rememberSaveable { mutableStateOf(false) }
        val dashboardState = rememberSaveableStateHolder()

        BackHandler(enabled = localVaultConsentAccepted == false) {
            activity.finish()
        }

        LockOnBackground(
            enabled = lockEnabled == true,
            suppressLock = suppressLock,
            onClearSuppress = { suppressLock = false },
            onLock = { unlocked = false }
        )

        val repo = vm.repository
        when {
            localVaultConsentAccepted == null -> VaultSplashScreen()
            localVaultConsentAccepted == false -> LocalVaultConsentScreen(
                onAccept = {
                    consentScope.launch { prefs.setLocalVaultConsentAccepted() }
                },
                onDecline = { activity.finish() }
            )
            !introDone -> IntroVideo { introDone = true }
            state.fatal != null -> VaultFatalScreen(message = state.fatal.orEmpty())
            lockEnabled == null || !state.ready || repo == null -> VaultSplashScreen()
            lockEnabled == true && !unlocked -> UnlockScreen(activity = activity) { unlocked = true }
            else -> dashboardState.SaveableStateProvider("dashboard") {
                Dashboard(
                    vm = vm,
                    repository = repo,
                    prefs = prefs,
                    activity = activity,
                    pendingImport = pendingImportUri?.let(Uri::parse),
                    onDismissImport = { pendingImportUri = null },
                    onLaunchImport = {
                        suppressLock = true
                        importPicker.launch(
                            arrayOf(
                                "application/pdf",
                                "image/jpeg",
                                "image/png",
                                "image/webp"
                            )
                        )
                    },
                    onSuppressLock = { suppressLock = true },
                    onClearSuppressLock = { suppressLock = false },
                    onAuthenticated = { unlocked = true }
                )
            }
        }
    }
}

@Composable
private fun VaultSplashScreen() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            CircularProgressIndicator(
                color = colors.primary,
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp
            )
        }
    }
}

@Composable
private fun VaultFatalScreen(message: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Vault unavailable",
                    tint = colors.error,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Vault unavailable",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message.ifBlank { "Cannot open the local vault." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun Dashboard(
    vm: VaultViewModel,
    repository: VaultRepository,
    prefs: VaultPreferences,
    activity: FragmentActivity,
    pendingImport: Uri?,
    onDismissImport: () -> Unit,
    onLaunchImport: () -> Unit,
    onSuppressLock: () -> Unit,
    onClearSuppressLock: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val state by vm.state.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var cardKindFilter by rememberSaveable { mutableStateOf("ALL") }
    var docCategoryFilter by rememberSaveable { mutableStateOf("ALL") }

    var creatingCard by rememberSaveable { mutableStateOf(false) }
    var editingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var cardDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var documentDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingDocumentId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingDocumentId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    var activeUiMessage by remember { mutableStateOf<UiMessage?>(null) }

    LaunchedEffect(state.uiMessage?.id) {
        val message = state.uiMessage ?: return@LaunchedEffect
        activeUiMessage = message
        try {
            snackbarHostState.showSnackbar(
                message = message.text,
                duration = SnackbarDuration.Short
            )
        } finally {
            vm.dismissMessage(message.id)
        }
    }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    val query = searchQuery.trim()
    val cards = remember(state.cards, favoritesOnly, cardKindFilter, query) {
        state.cards.filter { card ->
            (!favoritesOnly || card.favorite) &&
                (cardKindFilter == "ALL" || card.kind == cardKindFilter) &&
                (query.isEmpty() ||
                    card.title.contains(query, ignoreCase = true) ||
                    card.bank.contains(query, ignoreCase = true) ||
                    card.holder.contains(query, ignoreCase = true) ||
                    card.network.contains(query, ignoreCase = true))
        }
    }
    val docs = remember(state.documents, favoritesOnly, docCategoryFilter, query) {
        state.documents.filter { doc ->
            (!favoritesOnly || doc.favorite) &&
                (docCategoryFilter == "ALL" || doc.category == docCategoryFilter) &&
                (query.isEmpty() ||
                    doc.title.contains(query, ignoreCase = true) ||
                    doc.category.contains(query, ignoreCase = true) ||
                    doc.originalName.contains(query, ignoreCase = true))
        }
    }

    val total = if (tab == 0) cards.size else docs.size
    val hasActiveFilter = if (tab == 0) {
        favoritesOnly || cardKindFilter != "ALL" || query.isNotEmpty()
    } else {
        favoritesOnly || docCategoryFilter != "ALL" || query.isNotEmpty()
    }

    val filterKey = if (tab == 0) "$favoritesOnly|$cardKindFilter|$query" else "$favoritesOnly|$docCategoryFilter|$query"
    val pager = key(tab, filterKey) {
        rememberPagerState(pageCount = { total })
    }
    LaunchedEffect(tab, filterKey) {
        if (pager.pageCount > 0) pager.scrollToPage(0)
    }

    val launchPrimaryAction = {
        vm.dismissMessage()
        if (tab == 0) {
            creatingCard = true
            editingCardId = null
        } else {
            onLaunchImport()
        }
    }

    val clearFilters = {
        favoritesOnly = false
        searchQuery = ""
        cardKindFilter = "ALL"
        docCategoryFilter = "ALL"
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                val isError = activeUiMessage?.isError == true
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isError) colors.errorContainer else colors.inverseSurface,
                    contentColor = if (isError) colors.onErrorContainer else colors.inverseOnSurface,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        topBar = {
            VaultTopBar(
                tab = tab,
                searchOpen = searchOpen,
                searchQuery = searchQuery,
                favoritesOnly = favoritesOnly,
                onToggleSearch = {
                    if (searchOpen) {
                        searchOpen = false
                        searchQuery = ""
                    } else {
                        searchOpen = true
                    }
                },
                onSearchQueryChange = { searchQuery = it },
                onToggleFavorites = { favoritesOnly = !favoritesOnly },
                onOpenSettings = { showSettings = true }
            )
        },
        bottomBar = {
            VaultBottomBar(
                tab = tab,
                cardCount = state.cards.size,
                docCount = state.documents.size,
                onSelect = { nextTab ->
                    if (nextTab != tab) {
                        tab = nextTab
                        favoritesOnly = false
                        searchQuery = ""
                        searchOpen = false
                    }
                }
            )
        },
        floatingActionButton = {
            val fabLabel = if (tab == 0) "Add card" else "Import"
            val fabDescription = if (tab == 0) "Add card" else "Import document"
            ExtendedFloatingActionButton(
                onClick = { if (!state.busy) launchPrimaryAction() },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.semantics { contentDescription = fabDescription },
                icon = {
                    Icon(
                        imageVector = if (tab == 0) Icons.Rounded.Add else Icons.Rounded.UploadFile,
                        contentDescription = null
                    )
                },
                text = { Text(fabLabel) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val branch by animateFloatAsState(
                targetValue = if (tab == 1) -1f else 1f,
                animationSpec = tween(450),
                label = "Ribbon branch"
            )
            val phase = pager.currentPage + pager.currentPageOffsetFraction
            Ribbon(
                phase = phase,
                activeBranch = branch,
                left = tab == 1,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
            ) {
                if (state.busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.primary,
                        trackColor = colors.surfaceContainerHigh
                    )
                }

                if (tab == 0 && state.cards.isNotEmpty()) {
                    CardFilterChips(
                        favoritesOnly = favoritesOnly,
                        kindFilter = cardKindFilter,
                        onSelectAll = {
                            favoritesOnly = false
                            cardKindFilter = "ALL"
                        },
                        onToggleFavorites = { favoritesOnly = !favoritesOnly },
                        onToggleKind = { kind ->
                            cardKindFilter = if (cardKindFilter == kind) "ALL" else kind
                        }
                    )
                } else if (tab == 1 && state.documents.isNotEmpty()) {
                    DocumentFilterChips(
                        selectedCategory = docCategoryFilter,
                        onSelectCategory = { cat ->
                            docCategoryFilter = if (docCategoryFilter == cat && cat != "ALL") "ALL" else cat
                        }
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val viewportHeight = maxHeight
                    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
                    val cardWidth = (maxWidth * 0.84f).coerceAtMost(420.dp)
                    val cardHeight = maxOf(
                        cardWidth * 0.63f,
                        (208 * fontScale).dp.coerceAtMost(cardWidth * 0.90f)
                    )
                    val documentHeight = maxOf(
                        cardWidth * 0.58f,
                        (196 * fontScale).dp.coerceAtMost(cardWidth * 0.90f)
                    )
                    val itemHeight = if (tab == 0) cardHeight + 16.dp else documentHeight + 16.dp

                    if (total == 0) {
                        EmptyVault(
                            tab = tab,
                            filtered = hasActiveFilter,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp),
                            onAction = {
                                if (hasActiveFilter) clearFilters() else launchPrimaryAction()
                            }
                        )
                    } else {
                        VerticalPager(
                            state = pager,
                            pageSize = PageSize.Fixed(itemHeight),
                            contentPadding = PaddingValues(
                                vertical = ((viewportHeight - itemHeight) / 2).coerceAtLeast(12.dp)
                            ),
                            beyondViewportPageCount = 1,
                            pageSpacing = 22.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("vault-carousel")
                                .semantics {
                                    stateDescription = "${pager.currentPage + 1} of $total"
                                },
                            key = { index ->
                                if (tab == 0) cards.getOrNull(index)?.id ?: "card-placeholder-$index"
                                else docs.getOrNull(index)?.id ?: "document-placeholder-$index"
                            }
                        ) { index ->
                            val selectedCard = if (tab == 0) cards.getOrNull(index) else null
                            val selectedDoc = if (tab == 1) docs.getOrNull(index) else null
                            if ((tab == 0 && selectedCard == null) || (tab == 1 && selectedDoc == null)) {
                                return@VerticalPager
                            }
                            val offset = ((pager.currentPage - index) + pager.currentPageOffsetFraction)
                                .coerceIn(-1f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(itemHeight),
                                contentAlignment = Alignment.Center
                            ) {
                                val cardFaceModifier = Modifier
                                    .graphicsLayer {
                                        val scale = 1f - offset.absoluteValue * 0.14f
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = 1f - offset.absoluteValue * 0.28f
                                    }
                                    .width(cardWidth)
                                if (tab == 0 && selectedCard != null) {
                                    if (selectedCard.kind == "ID") {
                                        FlippableCard(
                                            card = selectedCard,
                                            repository = repository,
                                            back = false,
                                            revealCvv = false,
                                            modifier = cardFaceModifier.height(cardHeight)
                                        ) {
                                            cardDetailsId = selectedCard.id
                                        }
                                    } else {
                                        BankCard(
                                            card = selectedCard,
                                            modifier = cardFaceModifier.height(cardHeight)
                                        ) {
                                            cardDetailsId = selectedCard.id
                                        }
                                    }
                                } else if (tab == 1 && selectedDoc != null) {
                                    DocumentTile(
                                        doc = selectedDoc,
                                        repository = repository,
                                        modifier = cardFaceModifier.height(documentHeight)
                                    ) {
                                        documentDetailsId = selectedDoc.id
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val editingCard = editingCardId?.let { id -> state.cards.find { it.id == id } }
    if (creatingCard || editingCard != null) {
        CardEditor(
            card = editingCard,
            repository = repository,
            onClose = {
                creatingCard = false
                editingCardId = null
            },
            busy = state.busy,
            saveError = state.formError,
            onClearSaveError = vm::clearFormError,
            onLaunchPicker = onSuppressLock,
            onSave = { card, front, back ->
                vm.saveCard(card, front, back) {
                    creatingCard = false
                    editingCardId = null
                }
            }
        )
    }

    cardDetailsId?.let { id ->
        state.cards.find { it.id == id }?.let { current ->
            CardDetails(
                card = current,
                repository = repository,
                onClose = { cardDetailsId = null },
                onEdit = {
                    editingCardId = current.id
                    cardDetailsId = null
                },
                onFavorite = { vm.toggleFavorite(current) },
                onDelete = {
                    deletingCardId = current.id
                    cardDetailsId = null
                }
            )
        }
    }

    pendingImport?.let { uri ->
        val displayName = remember(uri) { vm.resolveDisplayName(uri) }
        ImportDialog(
            fileName = displayName,
            onClose = onDismissImport,
            onImport = { category ->
                vm.import(uri, category)
                onDismissImport()
            }
        )
    }

    documentDetailsId?.let { id ->
        state.documents.find { it.id == id }?.let { current ->
            DocumentViewer(
                doc = current,
                repository = repository,
                onClose = { documentDetailsId = null },
                onEdit = {
                    editingDocumentId = current.id
                    documentDetailsId = null
                },
                onFavorite = { vm.toggleFavorite(current) },
                onDelete = {
                    deletingDocumentId = current.id
                    documentDetailsId = null
                },
                onBeforeShare = onSuppressLock,
                onShareLaunchFailed = onClearSuppressLock
            )
        }
    }

    editingDocumentId?.let { id ->
        state.documents.find { it.id == id }?.let { current ->
            DocumentEditor(
                doc = current,
                onClose = { editingDocumentId = null },
                busy = state.busy,
                saveError = state.formError,
                onClearSaveError = vm::clearFormError,
                onSave = { updated ->
                    vm.save(updated) { editingDocumentId = null }
                }
            )
        }
    }

    deletingCardId?.let { id ->
        state.cards.find { it.id == id }?.let { card ->
            DeleteDialog(
                title = card.title,
                onClose = { deletingCardId = null },
                onDelete = {
                    vm.delete(card)
                    deletingCardId = null
                }
            )
        }
    }

    deletingDocumentId?.let { id ->
        state.documents.find { it.id == id }?.let { doc ->
            DeleteDialog(
                title = doc.title,
                onClose = { deletingDocumentId = null },
                onDelete = {
                    vm.delete(doc)
                    deletingDocumentId = null
                }
            )
        }
    }

    if (showSettings) {
        SettingsSheet(
            prefs = prefs,
            activity = activity,
            bytes = state.storedBytes,
            cards = state.cards.size,
            documents = state.documents.size,
            onBeforeAuth = onSuppressLock,
            onAfterAuth = onClearSuppressLock,
            onAuthenticated = onAuthenticated,
            onClose = { showSettings = false }
        )
    }
}

@Composable
private fun VaultTopBar(
    tab: Int,
    searchOpen: Boolean,
    searchQuery: String,
    favoritesOnly: Boolean,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleFavorites: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.background.copy(alpha = 0.94f),
        contentColor = colors.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "My Purse",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = colors.secondaryContainer
                    ) {
                        Text(
                            text = "Offline Vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                ToolIcon(
                    icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    label = if (searchOpen) "Close search" else "Search vault",
                    selected = searchOpen,
                    onClick = onToggleSearch
                )

                IconButton(
                    onClick = onToggleFavorites,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (favoritesOnly) colors.primaryContainer else colors.surface.copy(alpha = 0f),
                        contentColor = if (favoritesOnly) colors.onPrimaryContainer else colors.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { selected = favoritesOnly }
                ) {
                    Icon(
                        imageVector = if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Filter favorites",
                        modifier = Modifier.size(22.dp)
                    )
                }

                ToolIcon(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = onOpenSettings
                )
            }

            AnimatedVisibility(visible = searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(if (tab == 0) "Search cards by title, bank, or holder" else "Search documents by title or category")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CardFilterChips(
    favoritesOnly: Boolean,
    kindFilter: String,
    onSelectAll: () -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleKind: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = !favoritesOnly && kindFilter == "ALL",
            onClick = onSelectAll,
            label = { Text("All") }
        )
        FilterChip(
            selected = favoritesOnly,
            onClick = onToggleFavorites,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = { Text("Favorites") }
        )
        FilterChip(
            selected = kindFilter == "BANK",
            onClick = { onToggleKind("BANK") },
            label = { Text("Bank") }
        )
        FilterChip(
            selected = kindFilter == "ID",
            onClick = { onToggleKind("ID") },
            label = { Text("ID") }
        )
    }
}

@Composable
private fun DocumentFilterChips(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    val categories = listOf("ALL" to "All", "Personal" to "Personal", "Identity" to "Identity", "Certificates" to "Certificates", "Other" to "Other")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { (value, label) ->
            FilterChip(
                selected = selectedCategory == value,
                onClick = { onSelectCategory(value) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun VaultBottomBar(
    tab: Int,
    cardCount: Int,
    docCount: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(
        containerColor = colors.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        val items = listOf(
            Triple("Cards", Icons.Rounded.CreditCard, cardCount),
            Triple("Documents", Icons.Rounded.Folder, docCount)
        )
        items.forEachIndexed { index, (label, icon, count) ->
            NavigationBarItem(
                selected = tab == index,
                onClick = { onSelect(index) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (count > 0) {
                                Badge {
                                    Text(
                                        text = if (count > 99) "99+" else count.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabular()
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(imageVector = icon, contentDescription = null)
                    }
                },
                label = { Text(label, maxLines = 1) }
            )
        }
    }
}

@Composable
fun Ribbon(phase: Float, activeBranch: Float, left: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val startTint = colors.primary
    val midTint = colors.secondary
    Canvas(modifier) {
        listOf(-1f, 1f).forEach { branch ->
            val path = Path()
            val leftWidth = size.width * if (branch < 0) 0.24f else 0.025f
            val rightWidth = size.width * if (branch > 0) 0.24f else 0.025f
            for (i in 0..80) {
                val t = i / 80f
                val center = curveCenter(t, phase, branch)
                val x = (if (left) 1f - center else center) * size.width - (if (left) rightWidth else leftWidth)
                if (i == 0) path.moveTo(x, t * size.height) else path.lineTo(x, t * size.height)
            }
            for (i in 80 downTo 0) {
                val t = i / 80f
                val center = curveCenter(t, phase, branch)
                path.lineTo(
                    (if (left) 1f - center else center) * size.width + (if (left) leftWidth else rightWidth),
                    t * size.height
                )
            }
            path.close()
            val opacity = 0.08f + 0.08f * (1f - (branch - activeBranch).absoluteValue / 2f)
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to startTint.copy(alpha = 0f),
                        0.16f to startTint.copy(alpha = opacity * 0.75f),
                        0.50f to midTint.copy(alpha = opacity),
                        0.84f to startTint.copy(alpha = opacity * 0.75f),
                        1f to startTint.copy(alpha = 0f)
                    )
                )
            )
        }
    }
}

internal fun curveCenter(t: Float, phase: Float, branch: Float): Float {
    val split = sin(PI.toFloat() * t)
    return 0.95f - 0.45f * split + 0.02f * sin(phase * 0.2f) * split + branch * 0.065f * split * split
}
