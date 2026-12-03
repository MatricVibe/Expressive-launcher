package com.example.expressivelauncher.ui.home

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.RecentApps
import com.example.expressivelauncher.data.SearchLogic
import com.example.expressivelauncher.data.displayLabel
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import com.example.expressivelauncher.ui.components.LocalBackdrop
import com.example.expressivelauncher.ui.components.LocalWallLiquid
import com.example.expressivelauncher.ui.components.liquidPress
import com.example.expressivelauncher.ui.components.LiquidSurface
import com.example.expressivelauncher.ui.components.blurredWallpaperBackground
import com.example.expressivelauncher.ui.components.bouncyClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LibraryPod(
    val id: String,
    val titleRes: Int,
    val apps: List<AppInfo>,
    /** В «Предложениях» все 4 слота — крупные значки без мини-сетки в 4-м углу (как в iOS App Library). */
    val directFour: Boolean = false,
)

/**
 * Библиотека приложений в стиле Apple HIG iOS 26 Liquid Glass (скриншот 1).
 * Используется и как основное меню приложений (свайп вверх в теме Liquid Glass),
 * и при зажатии кнопки «Поиск».
 */
@Composable
fun AppLibraryOverlay(
    apps: List<AppInfo>,
    onDismiss: () -> Unit,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    modifier: Modifier = Modifier,
    focusSearchSignal: Int = 0,
    autoFocusSearch: Boolean = false,
    resetSignal: Int = 0,
    active: Boolean = true,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var expandedPod by remember { mutableStateOf<LibraryPod?>(null) }

    LaunchedEffect(Unit) { RecentApps.load(context) }
    LaunchedEffect(focusSearchSignal, autoFocusSearch) {
        if (focusSearchSignal > 0 || autoFocusSearch) {
            kotlinx.coroutines.delay(140)
            runCatching { focusRequester.requestFocus() }
        }
    }
    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            query = ""
            expandedPod = null
            focusManager.clearFocus(force = true)
        }
    }
    val recentKeys = RecentApps.keys

    if (active) {
        BackHandler {
            when {
                expandedPod != null -> expandedPod = null
                query.isNotEmpty() -> {
                    query = ""
                    focusManager.clearFocus()
                }
                else -> onDismiss()
            }
        }
    }

    val pods by produceState(emptyList<LibraryPod>(), apps, recentKeys) {
        value = withContext(Dispatchers.Default) {
            buildLibraryPods(context.packageManager, apps, recentKeys)
        }
    }

    val searchResults = remember(query, apps) {
        if (query.isBlank()) emptyList() else SearchLogic.searchApps(apps, query)
    }

    val libLiquid = rememberLiquidState()
    val canLib = Build.VERSION.SDK_INT >= 33
    // Появление библиотеки: контент плавно выплывает снизу, без чёрных прямоугольников по краям
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 340f))
    }
    var lastExpandedPod by remember { mutableStateOf<LibraryPod?>(null) }
    if (expandedPod != null) lastExpandedPod = expandedPod
    val podFocus by animateFloatAsState(
        targetValue = if (expandedPod != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 380f),
        label = "libraryPodFocus",
    )

    Box(
        modifier
            .fillMaxSize()
            .then(
                if (active) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    if (expandedPod != null) expandedPod = null else onDismiss()
                } else Modifier
            ),
    ) {
        // Фоновый слой-источник для стекла (НИКОГДА не содержит внутри себя стеклянные панели — иначе SIGSEGV)
        Box(
            Modifier
                .fillMaxSize()
                .then(if (canLib) Modifier.liquefiable(libLiquid) else Modifier)
                .blurredWallpaperBackground(Color(0xFF182030).copy(alpha = 0.45f), scrim = 0.14f),
        )

        CompositionLocalProvider(
            LocalWallLiquid provides (if (canLib) libLiquid else null),
            LocalBackdrop provides null,
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = appear.value
                    val bgScale = 1f - 0.06f * podFocus
                    alpha = v * (1f - 0.62f * podFocus)
                    scaleX = bgScale
                    scaleY = bgScale
                    translationY = (1f - v) * 22.dp.toPx()
                }
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(10.dp))

            // Верхняя настоящая Liquid Glass капсула «Q Библиотека приложений» (без сплошной обводки, с liquidPress)
            val pillShape = CircleShape
            LiquidSurface(
                shape = pillShape,
                color = Color.White,
                alpha = 0.22f,
                frosted = false,
                shadow = false,
                blockTouches = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .graphicsLayer {
                        val v = appear.value
                        scaleX = 0.94f + 0.06f * v
                        scaleY = scaleX
                    }
                    .liquidPress(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            searchResults.firstOrNull()?.let { onLaunch(it, null) }
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                            .onFocusChanged { searchFocused = it.isFocused },
                        decorationBox = { inner ->
                            if (query.isEmpty() && !searchFocused) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    inner()
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            stringResource(R.string.app_library_title),
                                            color = Color.White.copy(alpha = 0.90f),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.weight(1f)) {
                                        if (query.isEmpty()) Text(
                                            stringResource(R.string.search),
                                            modifier = Modifier.padding(start = 4.dp),
                                            color = Color.White.copy(alpha = 0.72f),
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        inner()
                                    }
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.Close, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(
                targetState = query.isNotBlank(),
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(spring(0.84f, 420f), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.97f))
                },
                label = "librarySearchSwitch",
                modifier = Modifier.weight(1f),
            ) { searching ->
            if (searching) {
                // Алфавитный / поисковый список в читаемом матовом стекле (работает и на светлых, и на тёмных обоях)
                val listShape = RoundedCornerShape(28.dp)
                val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val cardTint = if (dark) Color(0xFF1C1D24) else Color(0xFFF6F7FB)
                val cardInk = if (dark) Color.White else Color(0xFF1C1C1E)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LiquidSurface(
                    shape = listShape,
                    color = cardTint,
                    alpha = 0.82f,
                    frosted = true,
                    shadow = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (searchResults.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.nothing_found), color = cardInk.copy(alpha = 0.65f))
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                            items(searchResults, key = { it.key }) { app ->
                                var itemRect by remember { mutableStateOf<Rect?>(null) }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .liquidPress()
                                        .onGloballyPositioned { itemRect = it.boundsInRoot() }
                                        .clickable {
                                            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                            onLaunch(app, itemRect)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    AppIconImage(app, 44.dp)
                                    Text(
                                        app.displayLabel,
                                        color = cardInk,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                }
            } else {
                // Сетка 2 столбца крупных стеклянных папок категорий (как на скриншоте 4)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    itemsIndexed(pods, key = { _, pod -> pod.id }) { index, pod ->
                        LibraryPodCard(
                            pod = pod,
                            index = index,
                            onLaunch = onLaunch,
                            onMenu = onMenu,
                            onExpand = {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                expandedPod = pod
                            },
                        )
                    }
                }
            }
            }
        }

        // Раскрытая категория поверх библиотеки: фон плавно затемняется, а карточка пружинно раскрывается и закрывается
        AnimatedVisibility(
            visible = expandedPod != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
            val pod = expandedPod ?: lastExpandedPod ?: return@AnimatedVisibility
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { expandedPod = null }
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                val modalShape = RoundedCornerShape(36.dp)
                LiquidSurface(
                    shape = modalShape,
                    color = Color.White,
                    alpha = 0.24f,
                    frosted = true,
                    shadow = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = fadeIn(tween(170)) + scaleIn(
                                spring(dampingRatio = 0.78f, stiffness = 360f),
                                initialScale = 0.62f,
                            ),
                            exit = fadeOut(tween(150)) + scaleOut(
                                tween(170),
                                targetScale = 0.68f,
                            ),
                        ),
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(pod.titleRes),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                        ) {
                            items(pod.apps, key = { it.key }) { app ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.bouncyClickable(
                                        { r -> onLaunch(app, r) },
                                        { r -> onMenu(app, r) },
                                    ),
                                ) {
                                    AppIconImage(app, 56.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        app.displayLabel,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LibraryPodCard(
    pod: LibraryPod,
    index: Int,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    onExpand: () -> Unit,
) {
    val podShape = RoundedCornerShape(32.dp)
    val density = LocalDensity.current
    // Каждая категория выплывает со своей задержкой: лёгкая волна по сетке, а не одновременный «прыжок»
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index.coerceAtMost(8) * 36).toLong())
        enter.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 380f))
    }
    Column(
        Modifier.graphicsLayer {
            val v = enter.value
            alpha = v
            translationY = (1f - v) * 26.dp.toPx()
            val scale = 0.92f + 0.08f * v
            scaleX = scale
            scaleY = scale
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LiquidSurface(
            shape = podShape,
            color = Color.White,
            alpha = 0.20f,
            frosted = false,
            shadow = true,
            blockTouches = false,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(podShape)
                .clickable { onExpand() },
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(14.dp)) {
                val gap = 10.dp
                val slotSide = (maxWidth - gap) / 2f
                val showMiniCluster = !pod.directFour && pod.apps.size > 4
                val bigCount = if (showMiniCluster) 3 else minOf(pod.apps.size, 4)

                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (row in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for (col in 0..1) {
                                val idx = row * 2 + col
                                if (showMiniCluster && idx == 3) {
                                    // Правый нижний угол: мини-сетка 2×2 из 4 значков (тап раскрывает всю категорию)
                                    MiniClusterSlot(
                                        apps = pod.apps.drop(3).take(4),
                                        side = slotSide,
                                        onClick = onExpand,
                                    )
                                } else if (idx < bigCount) {
                                    val app = pod.apps[idx]
                                    val px = with(density) { slotSide.toPx() }
                                    Box(
                                        Modifier
                                            .size(slotSide)
                                            .bouncyClickable(
                                                { r ->
                                                    onLaunch(
                                                        app,
                                                        Rect(r.center.x - px / 2f, r.center.y - px / 2f, r.center.x + px / 2f, r.center.y + px / 2f),
                                                    )
                                                },
                                                { r -> onMenu(app, r) },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIconImage(app, slotSide * 0.94f)
                                    }
                                } else {
                                    Spacer(Modifier.size(slotSide))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(pod.titleRes),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium.copy(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.45f),
                    offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                    blurRadius = 4f,
                ),
            ),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniClusterSlot(apps: List<AppInfo>, side: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val gap = 4.dp
    val mini = (side - gap) / 2f
    Box(
        Modifier
            .size(side)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0..1) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0..1) {
                        val a = apps.getOrNull(r * 2 + c)
                        if (a != null) {
                            AppIconImage(a, mini * 0.92f, showBadge = false)
                        } else {
                            Spacer(Modifier.size(mini))
                        }
                    }
                }
            }
        }
    }
}

private fun buildLibraryPods(
    pm: android.content.pm.PackageManager,
    apps: List<AppInfo>,
    recentKeys: List<String>,
): List<LibraryPod> {
    if (apps.isEmpty()) return emptyList()
    val byKey = apps.associateBy { it.key }
    val suggestions = (recentKeys.mapNotNull(byKey::get) + apps).distinctBy { it.key }.take(4)
    val recentAdded = apps.sortedByDescending { it.installTime }.take(8)

    val social = ArrayList<AppInfo>()
    val utilities = ArrayList<AppInfo>()
    val productivity = ArrayList<AppInfo>()
    val creativity = ArrayList<AppInfo>()
    val games = ArrayList<AppInfo>()
    val other = ArrayList<AppInfo>()

    for (app in apps) {
        val pkg = app.packageName.lowercase()
        val cat = runCatching { pm.getApplicationInfo(app.packageName, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        when {
            cat == ApplicationInfo.CATEGORY_GAME || "game" in pkg -> games += app
            cat == ApplicationInfo.CATEGORY_SOCIAL ||
                pkg.anyOf("telegram", "whatsapp", "viber", "discord", "vkontakte", "instagram", "facebook", "twitter", "threads", "messenger", "messaging", "dialer", "contacts") ->
                social += app
            cat == ApplicationInfo.CATEGORY_IMAGE || cat == ApplicationInfo.CATEGORY_VIDEO || cat == ApplicationInfo.CATEGORY_AUDIO ||
                pkg.anyOf("camera", "photos", "gallery", "music", "spotify", "youtube", "tiktok", "netflix", "player", "video", "editor") ->
                creativity += app
            cat == ApplicationInfo.CATEGORY_PRODUCTIVITY || cat == ApplicationInfo.CATEGORY_NEWS ||
                pkg.anyOf("mail", "gmail", "calendar", "notes", "docs", "sheets", "office", "notion", "bank", "sber", "tinkoff", "wallet", "pay", "finance") ->
                productivity += app
            app.isSystem ||
                pkg.anyOf("settings", "calculator", "clock", "deskclock", "files", "documents", "browser", "chrome", "safari", "vpn", "weather", "maps") ->
                utilities += app
            else -> other += app
        }
    }

    return buildList {
        if (suggestions.isNotEmpty()) add(LibraryPod("suggestions", R.string.cat_suggestions, suggestions, directFour = true))
        if (recentAdded.isNotEmpty()) add(LibraryPod("recent", R.string.cat_recent, recentAdded))
        if (social.isNotEmpty()) add(LibraryPod("social", R.string.cat_social, social))
        if (utilities.isNotEmpty()) add(LibraryPod("utilities", R.string.cat_utilities, utilities))
        if (productivity.isNotEmpty()) add(LibraryPod("productivity", R.string.cat_productivity, productivity))
        if (creativity.isNotEmpty()) add(LibraryPod("creativity", R.string.cat_creativity, creativity))
        if (games.isNotEmpty()) add(LibraryPod("games", R.string.cat_games, games))
        if (other.isNotEmpty()) add(LibraryPod("other", R.string.cat_other_apps, other))
    }
}

private fun String.anyOf(vararg needles: String): Boolean = needles.any { it in this }
