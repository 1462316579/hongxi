package com.example.myandroidapp

import com.example.myandroidapp.ui.icon.AppIcon
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.data.settings.ThemeStore
import com.example.myandroidapp.ads.SplashAdScreen
import com.example.myandroidapp.ui.drama.DramaDetailScreen
import com.example.myandroidapp.ui.drama.DramaScreen
import com.example.myandroidapp.ui.drama.WatchCreateRoomScreen
import com.example.myandroidapp.ui.drama.WatchRoomScreen
import com.example.myandroidapp.ui.drama.WatchTogetherScreen
import com.example.myandroidapp.ui.profile.AboutScreen
import com.example.myandroidapp.ui.profile.ChangePasswordScreen
import com.example.myandroidapp.ui.profile.DeviceManagementScreen
import com.example.myandroidapp.ui.profile.DownloadScreen
import com.example.myandroidapp.ui.profile.LocalPlayerScreen
import com.example.myandroidapp.ui.profile.FavoritesScreen
import com.example.myandroidapp.ui.profile.HistoryScreen
import com.example.myandroidapp.ui.profile.LikesScreen
import com.example.myandroidapp.ui.profile.LoginScreen
import com.example.myandroidapp.ui.profile.MemberScreen
import com.example.myandroidapp.ui.profile.MessagesScreen
import com.example.myandroidapp.ui.profile.NoticesScreen
import com.example.myandroidapp.ui.profile.ProfileEditScreen
import com.example.myandroidapp.ui.profile.AccountSecurityScreen
import com.example.myandroidapp.ui.profile.ProfileScreen
import com.example.myandroidapp.ui.profile.ResetPasswordScreen
import com.example.myandroidapp.ui.profile.RegisterScreen
import com.example.myandroidapp.ui.profile.VersionManageScreen
import com.example.myandroidapp.ui.profile.DownloadDetailScreen
import com.example.myandroidapp.ui.home.CategoryVideosScreen
import com.example.myandroidapp.ui.home.CategoriesScreen
import com.example.myandroidapp.ui.profile.ScanTvLoginScreen
import com.example.myandroidapp.ui.profile.SettingsScreen
import com.example.myandroidapp.ui.profile.TaskCenterScreen
import com.example.myandroidapp.ui.profile.ThemeSettingsScreen
import com.example.myandroidapp.ui.reading.ComicReaderScreen
import com.example.myandroidapp.ui.reading.ComicScreen
import com.example.myandroidapp.ui.reading.NovelReaderScreen
import com.example.myandroidapp.ui.reading.NovelScreen
import com.example.myandroidapp.ui.home.HomeScreen
import com.example.myandroidapp.ui.home.LiveScreen
import com.example.myandroidapp.ui.home.RankingScreen
import com.example.myandroidapp.ui.home.ScheduleScreen
import com.example.myandroidapp.ui.search.SearchScreen
import com.example.myandroidapp.ui.video.CommentsScreen
import com.example.myandroidapp.ui.video.VideoDetailScreen
import com.example.myandroidapp.ui.theme.MyAndroidAppTheme

class MainActivity : ComponentActivity() {
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if ((keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
            && com.example.myandroidapp.ui.reading.VolumeKeyBus.enabled
        ) {
            com.example.myandroidapp.ui.reading.VolumeKeyBus.emit(keyCode)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if ((keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
            && com.example.myandroidapp.ui.reading.VolumeKeyBus.enabled
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionManager.init(applicationContext)
        ThemeStore.init(applicationContext)
        enableEdgeToEdge()
        window.setBackgroundDrawableResource(android.R.color.transparent)
        setContent {
            val themeMode = ThemeStore.modePref
            val dark = when (themeMode) {
                com.example.myandroidapp.data.settings.ThemeModePref.DARK -> true
                com.example.myandroidapp.data.settings.ThemeModePref.LIGHT -> false
                com.example.myandroidapp.data.settings.ThemeModePref.SYSTEM -> isSystemInDarkTheme()
            }
            var showSplash by remember { mutableStateOf(true) }
            MyAndroidAppTheme(darkTheme = dark) {
                if (showSplash) {
                    SplashAdScreen(onFinished = { showSplash = false })
                } else {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val showBottomBar = currentRoute in setOf("home", "drama", "novel", "comic", "profile")

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                if (dark) listOf(
                                    Color(0xFF0B1220),
                                    Color(0xFF151C31),
                                    Color(0xFF1C1428)
                                ) else listOf(
                                    Color(0xFFEAF7FF),
                                    Color(0xFFF7F3FF),
                                    Color(0xFFFFF6EA)
                                )
                            )
                        )
                ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp),
                    bottomBar = {
                        if (showBottomBar) {
                            val dramaMode = currentRoute == "drama" && com.example.myandroidapp.ui.drama.DramaTabState.isFeedMode
                            val barContainer = if (dramaMode) Color.Black else MaterialTheme.colorScheme.surface
                            val selectedColor = if (dramaMode) Color(0xFF2F7DF6) else MaterialTheme.colorScheme.primary
                            val unselectedColor = if (dramaMode) Color(0xFF9A9A9A) else MaterialTheme.colorScheme.onSurfaceVariant
                            NavigationBar(containerColor = barContainer) {
                                val navColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = selectedColor,
                                    selectedTextColor = selectedColor,
                                    unselectedIconColor = unselectedColor,
                                    unselectedTextColor = unselectedColor,
                                    indicatorColor = if (dramaMode) Color(0xFF1A2A44) else MaterialTheme.colorScheme.secondaryContainer
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "home",
                                    onClick = { navController.navigate("home") { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                    icon = { AppIcon(if (currentRoute == "home") "tv_rounded" else "tv_rounded", contentDescription = "视频") },
                                    label = { Text("视频") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "drama",
                                    onClick = { navController.navigate("drama") { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                    icon = { AppIcon("movie_rounded", contentDescription = "短剧") },
                                    label = { Text("短剧") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "novel",
                                    onClick = { navController.navigate("novel") { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                    icon = { AppIcon(if (currentRoute == "novel") "import_contacts_rounded" else "menu_book_rounded", contentDescription = "小说") },
                                    label = { Text("小说") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "comic",
                                    onClick = { navController.navigate("comic") { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                    icon = { AppIcon("book_rounded", contentDescription = "漫画") },
                                    label = { Text("漫画") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "profile",
                                    onClick = { navController.navigate("profile") { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                    icon = { AppIcon(if (currentRoute == "profile") "person_rounded" else "person_outline_rounded", contentDescription = "我的") },
                                    label = { Text("我的") },
                                    colors = navColors
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(220)) + fadeIn(tween(180)) },
                        exitTransition = { fadeOut(tween(120)) },
                        popEnterTransition = { fadeIn(tween(120)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(220)) + fadeOut(tween(180)) },
                        modifier = Modifier
                            .padding(bottom = innerPadding.calculateBottomPadding())
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    if (dark) listOf(Color(0xFF0B1220), Color(0xFF151C31), Color(0xFF1C1428))
                                    else listOf(Color(0xFFEAF7FF), Color(0xFFF7F3FF), Color(0xFFFFF6EA))
                                )
                            )
                    ) {
                        composable("drama") {
                            DramaScreen(
                                onOpenDetail = { vodId -> navController.navigate("drama/detail/$vodId") },
                                onOpenWatchTogether = { navController.navigate("watchTogether") }
                            )
                        }
                        composable(
                            route = "drama/detail/{vodId}",
                            arguments = listOf(navArgument("vodId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val vodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            DramaDetailScreen(
                                vodId = vodId,
                                onBack = { navController.popBackStack() },
                                onOpenComments = { id, mid -> navController.navigate("comments/$id?mid=$mid") }
                            )
                        }
                        composable(
                            route = "watchTogether?vodId={vodId}&vodName={vodName}",
                            arguments = listOf(
                                navArgument("vodId") { type = NavType.IntType; defaultValue = 0 },
                                navArgument("vodName") { type = NavType.StringType; defaultValue = "" },
                            )
                        ) { backStackEntry ->
                            val wtVodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            val wtVodName = backStackEntry.arguments?.getString("vodName").orEmpty()
                            WatchTogetherScreen(
                                vodId = wtVodId,
                                vodName = wtVodName,
                                onBack = { navController.popBackStack() },
                                onCreateRoom = { navController.navigate("watchTogether/create?vodId=$wtVodId&vodName=${Uri.encode(wtVodName)}") },
                                onRoomCreated = { roomId, roomName, password, vodId, vodName, playUrl, episodeIndex ->
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_password", password)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_play_url", playUrl)
                                    navController.navigate("watchTogether/room/$roomId?roomName=${Uri.encode(roomName)}&vodId=$vodId&vodName=${Uri.encode(vodName)}&episodeIndex=$episodeIndex")
                                },
                                onJoinRoom = { roomId, roomName, password, vodId, vodName, playUrl, episodeIndex ->
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_password", password)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_play_url", playUrl)
                                    navController.navigate("watchTogether/room/$roomId?roomName=${Uri.encode(roomName)}&vodId=$vodId&vodName=${Uri.encode(vodName)}&episodeIndex=$episodeIndex")
                                }
                            )
                        }
                        composable(
                            route = "watchTogether/create?vodId={vodId}&vodName={vodName}&playUrl={playUrl}&episodeIndex={episodeIndex}",
                            arguments = listOf(
                                navArgument("vodId") { type = NavType.IntType; defaultValue = 0 },
                                navArgument("vodName") { type = NavType.StringType; defaultValue = "" },
                                navArgument("playUrl") { type = NavType.StringType; defaultValue = "" },
                                navArgument("episodeIndex") { type = NavType.IntType; defaultValue = 0 },
                            )
                        ) { backStackEntry ->
                            val initVodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            val initVodName = backStackEntry.arguments?.getString("vodName").orEmpty()
                            val initPlayUrl = backStackEntry.arguments?.getString("playUrl").orEmpty()
                            val initEpisodeIndex = backStackEntry.arguments?.getInt("episodeIndex") ?: 0
                            WatchCreateRoomScreen(
                                initialVodId = initVodId,
                                initialVodName = initVodName,
                                initialPlayUrl = initPlayUrl,
                                initialEpisodeIndex = initEpisodeIndex,
                                onBack = { navController.popBackStack() },
                                onRoomCreated = { roomId, roomName, _, password, vodId, vodName, playUrl, episodeIndex ->
                                    navController.previousBackStackEntry?.savedStateHandle?.set("room_password", password)
                                    navController.previousBackStackEntry?.savedStateHandle?.set("room_play_url", playUrl)
                                    navController.navigate("watchTogether/room/$roomId?roomName=${Uri.encode(roomName)}&vodId=$vodId&vodName=${Uri.encode(vodName)}&episodeIndex=$episodeIndex") {
                                        popUpTo("watchTogether")
                                    }
                                }
                            )
                        }
                        composable(
                            route = "watchTogether/room/{roomId}?roomName={roomName}&vodId={vodId}&vodName={vodName}&episodeIndex={episodeIndex}",
                            arguments = listOf(
                                navArgument("roomId") { type = NavType.IntType },
                                navArgument("roomName") { type = NavType.StringType; defaultValue = "" },
                                navArgument("vodId") { type = NavType.IntType; defaultValue = 0 },
                                navArgument("vodName") { type = NavType.StringType; defaultValue = "" },
                                navArgument("episodeIndex") { type = NavType.IntType; defaultValue = 0 },
                            )
                        ) { backStackEntry ->
                            val roomId = backStackEntry.arguments?.getInt("roomId") ?: 0
                            val roomName = backStackEntry.arguments?.getString("roomName").orEmpty()
                            val vodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            val vodName = backStackEntry.arguments?.getString("vodName").orEmpty()
                            val episodeIndex = backStackEntry.arguments?.getInt("episodeIndex") ?: 0
                            val password = navController.previousBackStackEntry?.savedStateHandle?.get<String>("room_password").orEmpty()
                            val playUrl = navController.previousBackStackEntry?.savedStateHandle?.get<String>("room_play_url").orEmpty()
                            WatchRoomScreen(
                                roomId = roomId,
                                roomName = roomName,
                                password = password,
                                vodId = vodId,
                                vodName = vodName,
                                initialPlayUrl = playUrl,
                                initialEpisodeIndex = episodeIndex,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable("novel") {
                            NovelScreen(onOpenDetail = { id, name, _ ->
                                navController.navigate("novel/read/$id?title=${Uri.encode(name)}&chapter=0")
                            }, onOpenSearch = { navController.navigate("search") })
                        }
                        composable(
                            route = "novel/read/{id}?title={title}&chapter={chapter}",
                            arguments = listOf(
                                navArgument("id") { type = NavType.IntType },
                                navArgument("title") { type = NavType.StringType; defaultValue = "小说" },
                                navArgument("chapter") { type = NavType.IntType; defaultValue = -1 }
                            )
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getInt("id") ?: 0
                            val title = backStackEntry.arguments?.getString("title").orEmpty().ifBlank { "小说" }
                            val chapter = backStackEntry.arguments?.getInt("chapter") ?: -1
                            NovelReaderScreen(artId = id, title = title, initialChapterIndex = chapter, onBack = { navController.popBackStack() })
                        }

                        composable("comic") {
                            ComicScreen(onOpenDetail = { id, name, _ ->
                                navController.navigate("comic/read/$id?title=${Uri.encode(name)}&chapter=0")
                            }, onOpenSearch = { navController.navigate("search") })
                        }
                        composable(
                            route = "comic/read/{id}?title={title}&chapter={chapter}",
                            arguments = listOf(
                                navArgument("id") { type = NavType.IntType },
                                navArgument("title") { type = NavType.StringType; defaultValue = "漫画" },
                                navArgument("chapter") { type = NavType.IntType; defaultValue = -1 }
                            )
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getInt("id") ?: 0
                            val title = backStackEntry.arguments?.getString("title").orEmpty().ifBlank { "漫画" }
                            val chapter = backStackEntry.arguments?.getInt("chapter") ?: -1
                            ComicReaderScreen(mangaId = id, title = title, initialChapterIndex = chapter, onBack = { navController.popBackStack() })
                        }

                        composable("home") {
                            HomeScreen(
                                onOpenVideo = { id -> navController.navigate("video/detail/$id") },
                                onOpenSearch = { navController.navigate("search") },
                                onOpenRanking = { navController.navigate("ranking") },
                                onOpenLive = { navController.navigate("live") },
                                onOpenSchedule = { navController.navigate("schedule") },
                                onOpenHistory = { navController.navigate("history") },
                                onOpenWatchTogether = { navController.navigate("watchTogether") },
                                onOpenCategories = { navController.navigate("categories") },
                            )
                        }
                        composable("search") {
                            SearchScreen(
                                onBack = { navController.popBackStack() },
                                onOpenItem = { mid, id, name, _ ->
                                    when (mid) {
                                        2 -> navController.navigate("novel/read/$id?title=${Uri.encode(name)}&chapter=0")
                                        12 -> navController.navigate("comic/read/$id?title=${Uri.encode(name)}&chapter=0")
                                        else -> navController.navigate("video/detail/$id")
                                    }
                                }
                            )
                        }
                        composable("categories") { CategoriesScreen(onBack = { navController.popBackStack() }, onOpenVideo = { id -> navController.navigate("video/detail/$id") }, onOpenDrama = { id -> navController.navigate("drama/detail/$id") }) }
                        composable("categoryVideos/{typeId}?name={name}", arguments = listOf(navArgument("typeId") { type = NavType.IntType }, navArgument("name") { type = NavType.StringType; defaultValue = "" })) { backStackEntry ->
                            val typeId = backStackEntry.arguments?.getInt("typeId") ?: 0
                            val name = backStackEntry.arguments?.getString("name").orEmpty()
                            CategoryVideosScreen(typeId = typeId, title = name, onBack = { navController.popBackStack() }, onOpenVideo = { id -> navController.navigate("video/detail/$id") })
                        }
                        composable("ranking") { RankingScreen(onBack = { navController.popBackStack() }) }
                        composable("live") { LiveScreen(onBack = { navController.popBackStack() }) }
                        composable("schedule") { ScheduleScreen(onBack = { navController.popBackStack() }, onOpenVideo = { id -> navController.navigate("video/detail/$id") }) }
                        composable(
                            route = "comments/{vodId}?mid={mid}",
                            arguments = listOf(
                                navArgument("vodId") { type = NavType.IntType },
                                navArgument("mid") { type = NavType.IntType; defaultValue = 13 }
                            )
                        ) { backStackEntry ->
                            val vodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            val mid = backStackEntry.arguments?.getInt("mid") ?: 13
                            CommentsScreen(vodId = vodId, mid = mid, onBack = { navController.popBackStack() })
                        }
                        composable(
                            route = "video/detail/{vodId}",
                            arguments = listOf(navArgument("vodId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val vodId = backStackEntry.arguments?.getInt("vodId") ?: 0
                            VideoDetailScreen(
                                vodId = vodId,
                                onBack = { navController.popBackStack() },
                                onOpenComments = { id, mid -> navController.navigate("comments/$id?mid=$mid") },
                                onWatchTogether = { id, name, playUrl, episodeIndex -> navController.navigate("watchTogether/create?vodId=$id&vodName=${Uri.encode(name)}&playUrl=${Uri.encode(playUrl)}&episodeIndex=$episodeIndex") },
                                onBrowseWatchRooms = { id, name -> navController.navigate("watchTogether?vodId=$id&vodName=${Uri.encode(name)}") },
                                onOpenWatchRoom = { roomId, roomName, password, id, name, playUrl, episodeIndex ->
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_password", password)
                                    navController.currentBackStackEntry?.savedStateHandle?.set("room_play_url", playUrl)
                                    navController.navigate("watchTogether/room/$roomId?roomName=${Uri.encode(roomName)}&vodId=$id&vodName=${Uri.encode(name)}&episodeIndex=$episodeIndex")
                                },
                                onOpenVideo = { id -> navController.navigate("video/detail/$id") },
                                onOpenDownloads = { navController.navigate("downloads") }
                            )
                        }
                        composable("profile") {
                            ProfileScreen(
                                onLogin = { navController.navigate("login") },
                                onHistory = { navController.navigate("history") },
                                onFavorites = { navController.navigate("favorites") },
                                onMessages = { navController.navigate("messages") },
                                onTasks = { navController.navigate("tasks") },
                                onMember = { navController.navigate("member") },
                                onSettings = { navController.navigate("settings") },
                                onDownloads = { navController.navigate("downloads") },
                                onScanTv = { navController.navigate("scanTv") },
                                onEditProfile = { navController.navigate("profileEdit") },
                                onLikes = { navController.navigate("likes") },
                                onNotices = { navController.navigate("notices") },
                                onChangePassword = { navController.navigate("changePassword") },
                                onResetPassword = { navController.navigate("resetPassword") },
                                onDevices = { navController.navigate("devices") },
                                onTheme = { navController.navigate("themeSettings") },
                                onAbout = { navController.navigate("about") },
                                onToggleTheme = {
                                    val next = if (dark) com.example.myandroidapp.data.settings.ThemeModePref.LIGHT else com.example.myandroidapp.data.settings.ThemeModePref.DARK
                                    ThemeStore.setMode(next)
                                },
                                onOpenHistoryItem = { item ->
                                    when (item.mid) {
                                        13 -> navController.navigate("drama/detail/${item.vodId}")
                                        2 -> navController.navigate("novel/read/${item.vodId}?title=${Uri.encode(item.name)}&chapter=${item.episodeIndex}")
                                        12 -> navController.navigate("comic/read/${item.vodId}?title=${Uri.encode(item.name)}&chapter=${item.episodeIndex}")
                                        else -> navController.navigate("video/detail/${item.vodId}")
                                    }
                                },
                                onOpenVideo = { id -> navController.navigate("video/detail/$id") },
                            )
                        }
                        composable("login") { LoginScreen(onBack = { navController.popBackStack() }) }
                        composable("register") { RegisterScreen(onBack = { navController.popBackStack() }, onSuccess = { navController.popBackStack() }) }
                        composable("downloads") {
                            DownloadScreen(
                                onBack = { navController.popBackStack() },
                                onPlayLocal = { path, title -> navController.navigate("localPlayer?path=${Uri.encode(path)}&title=${Uri.encode(title)}") },
                                onOpenDetail = { taskId -> navController.navigate("downloadDetail/$taskId") }
                            )
                        }
                        composable("downloadDetail/{taskId}", arguments = listOf(navArgument("taskId") { type = NavType.StringType })) { backStackEntry ->
                            val taskId = backStackEntry.arguments?.getString("taskId").orEmpty()
                            DownloadDetailScreen(taskId = taskId, onBack = { navController.popBackStack() }, onPlay = { path, title -> navController.navigate("localPlayer?path=${Uri.encode(path)}&title=${Uri.encode(title)}") })
                        }
                        composable(
                            route = "localPlayer?path={path}&title={title}",
                            arguments = listOf(
                                navArgument("path") { type = NavType.StringType; defaultValue = "" },
                                navArgument("title") { type = NavType.StringType; defaultValue = "本地播放" },
                            )
                        ) { backStackEntry ->
                            val path = backStackEntry.arguments?.getString("path").orEmpty()
                            val title = backStackEntry.arguments?.getString("title").orEmpty().ifBlank { "本地播放" }
                            LocalPlayerScreen(path = path, title = title, onBack = { navController.popBackStack() })
                        }
                        composable("scanTv") { ScanTvLoginScreen(onBack = { navController.popBackStack() }) }
                        composable("profileEdit") { ProfileEditScreen(onBack = { navController.popBackStack() }) }
                        composable("accountSecurity") {
                            AccountSecurityScreen(
                                onBack = { navController.popBackStack() },
                                onChangePassword = { navController.navigate("changePassword") },
                                onDeviceManagement = { navController.navigate("deviceManagement") }
                            )
                        }
                        composable("likes") {
                            LikesScreen(
                                onBack = { navController.popBackStack() },
                                onOpenItem = { mid, id, _, name ->
                                    val title = name.ifBlank { when (mid) { 2 -> "小说"; 12 -> "漫画"; else -> "详情" } }
                                    when (mid) {
                                        1 -> navController.navigate("video/detail/$id")
                                        2 -> navController.navigate("novel/read/$id?title=${Uri.encode(title)}&chapter=0")
                                        12 -> navController.navigate("comic/read/$id?title=${Uri.encode(title)}&chapter=0")
                                        else -> navController.navigate("drama/detail/$id")
                                    }
                                }
                            )
                        }
                        composable("notices") { NoticesScreen(onBack = { navController.popBackStack() }) }
                        composable("changePassword") { ChangePasswordScreen(onBack = { navController.popBackStack() }, onForgotPassword = { navController.navigate("resetPassword") }) }
                        composable("resetPassword") { ResetPasswordScreen(onBack = { navController.popBackStack() }) }
                        composable("devices") { DeviceManagementScreen(onBack = { navController.popBackStack() }) }
                        composable("themeSettings") { ThemeSettingsScreen(onBack = { navController.popBackStack() }) }
                        composable("about") { AboutScreen(onBack = { navController.popBackStack() }) }
                        composable("versionManage") { VersionManageScreen(onBack = { navController.popBackStack() }) }
                        composable("history") {
                            HistoryScreen(
                                onBack = { navController.popBackStack() },
                                onOpenItem = { mid, id, episodeIndex, name ->
                                    val title = name.ifBlank { when (mid) { 2 -> "小说详情"; 12 -> "漫画详情"; else -> "详情" } }
                                    when (mid) {
                                        1 -> navController.navigate("video/detail/$id")
                                        2 -> navController.navigate("novel/read/$id?title=${Uri.encode(title)}&chapter=$episodeIndex")
                                        12 -> navController.navigate("comic/read/$id?title=${Uri.encode(title)}&chapter=$episodeIndex")
                                        else -> navController.navigate("drama/detail/$id")
                                    }
                                }
                            )
                        }
                        composable("favorites") {
                            FavoritesScreen(
                                onBack = { navController.popBackStack() },
                                onOpenItem = { mid, id, _, name ->
                                    val title = name.ifBlank { when (mid) { 2 -> "小说"; 12 -> "漫画"; else -> "详情" } }
                                    when (mid) {
                                        1 -> navController.navigate("video/detail/$id")
                                        2 -> navController.navigate("novel/read/$id?title=${Uri.encode(title)}&chapter=0")
                                        12 -> navController.navigate("comic/read/$id?title=${Uri.encode(title)}&chapter=0")
                                        else -> navController.navigate("drama/detail/$id")
                                    }
                                }
                            )
                        }
                        composable("messages") { MessagesScreen(onBack = { navController.popBackStack() }) }
                        composable("tasks") { TaskCenterScreen(onBack = { navController.popBackStack() }) }
                        composable("member") { MemberScreen(onBack = { navController.popBackStack() }) }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { navController.popBackStack() },
                                onOpenAccountSecurity = { navController.navigate("accountSecurity") },
                                onOpenChangePassword = { navController.navigate("changePassword") },
                                onOpenDeviceManagement = { navController.navigate("devices") },
                                onOpenVersionManage = { navController.navigate("versionManage") }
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
