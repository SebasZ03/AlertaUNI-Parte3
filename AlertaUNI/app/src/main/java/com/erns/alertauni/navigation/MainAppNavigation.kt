package com.erns.alertauni.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.erns.alertauni.screen.contact.StudentContactScreen
import com.erns.alertauni.screen.contact.TeacherContactScreen
import com.erns.alertauni.screen.course.StudentCourseScreen
import com.erns.alertauni.screen.login.LoginScreen
import com.erns.alertauni.screen.login.ProfileScreen
import com.erns.alertauni.screen.post.PostCommentScreen
import com.erns.alertauni.screen.post.PostScreen
import com.erns.alertauni.screen.detail.PostDetailScreen
import com.erns.alertauni.screen.detail.PostDetailViewModel
import com.erns.alertauni.services.NotificationPermissionPrompt


@Composable
fun MainAppNavigation(
    onPostDestinationConsumed: () -> Unit = {},
    viewModel: RootSessionViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    when (val current = state) {
        com.erns.alertauni.security.SharedSessionState.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        is com.erns.alertauni.security.SharedSessionState.Authorized -> key(current.user.id) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                NotificationPermissionPrompt()
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(current.user.email, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    val context = androidx.compose.ui.platform.LocalContext.current
                    androidx.compose.material3.TextButton(onClick = {
                        viewModel.signOut { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
                    }) { Text("Cerrar sesión") }
                }
                Box(Modifier.weight(1f)) {
                    MainMenuScreen(
                        userType = current.user.role,
                        onPostDestinationConsumed = onPostDestinationConsumed
                    )
                }
            }
        }
        else -> LoginScreen()
    }
}

@Composable
fun MainMenuScreen(
    userType: String,
    onPostDestinationConsumed: () -> Unit = {}
) {
    val items = mutableListOf<RouteMainMenu>()
    val fabAction = remember { mutableStateOf<() -> Unit>({}) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentBackStackEntry = navController.currentBackStackEntryAsState()
    val currentDestination = currentBackStackEntry.value?.destination?.route

    if (userType == "PROFESSOR") {
        items.addAll(
            listOf(
                RouteMainMenu.Posts,
                RouteMainMenu.TeacherContacts,
                RouteMainMenu.Courses
            )
        )
    } else if (userType == "STUDENT") {
        items.addAll(
            listOf(
                RouteMainMenu.Posts,
                RouteMainMenu.StudentContacts,
                RouteMainMenu.Courses
            )
        )
    }

    // Destino pendiente (notificación, integrante 4). Este composable solo existe con sesión
    // autorizada, así que un destino recibido sin sesión espera aquí hasta el login.
    // LaunchedEffect con clave = ID: navega una sola vez por destino, no en cada recomposición.
    val pendingPostId by PendingPostDestination.postId.collectAsState()
    LaunchedEffect(pendingPostId, currentBackStackEntry.value) {
        val postId = pendingPostId ?: return@LaunchedEffect
        if (currentBackStackEntry.value == null) return@LaunchedEffect
        navController.navigate(RouteScreen.PostDetail.route + "/$postId") { launchSingleTop = true }
        PendingPostDestination.consume(postId)
        onPostDestinationConsumed()
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (userType == "PROFESSOR" && currentDestination == RouteMainMenu.Posts.route) {
                // Botón con texto: un «+» circular sin etiqueta era ambiguo para el docente.
                if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 400) {
                    androidx.compose.material3.FloatingActionButton(onClick = fabAction.value) {
                        Icon(Icons.Default.Add, contentDescription = "Crear anuncio")
                    }
                } else ExtendedFloatingActionButton(
                    onClick = fabAction.value,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Crear anuncio") }
                )
            }
        },
        bottomBar = {
            if (WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0) NavigationBar {
                val currentDestination =
                    navController.currentBackStackEntryAsState().value?.destination
                items.forEach { screen ->
                    NavigationBarItem(
                        selected = currentDestination?.route == screen.route,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RouteMainMenu.Posts.route,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(RouteMainMenu.Posts.route) { entry ->
                val joined by entry.savedStateHandle.getStateFlow<String?>("joinedCourse", null).collectAsState()
                PostScreen(
                    joinedCourse = joined,
                    onJoinedHandled = { entry.savedStateHandle["joinedCourse"] = null as String? },
                    onOpenDetail = { postId ->
                        navController.navigate(RouteScreen.PostDetail.route + "/$postId")
                    },
                    onOpenComments = { postId ->
                        navController.navigate(RouteScreen.Comment.route + "/$postId")
                    },
                    snackbarHostState = snackbarHostState,
                    onFabActionReady = { fabAction.value = it }
                )
            }
            composable(
                route = RouteScreen.PostDetail.route + "/{${PostDetailViewModel.ARG_POST_ID}}",
                arguments = listOf(navArgument(PostDetailViewModel.ARG_POST_ID) { type = NavType.StringType })
            ) {
                PostDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenComments = { postId ->
                        navController.navigate(RouteScreen.Comment.route + "/$postId")
                    }
                )
            }
            composable(
                route = RouteScreen.Comment.route + "/{postId}",
                arguments = listOf(
                    navArgument("postId") {
                        type = NavType.StringType
                    }
                )
            ) {
                val wall: com.erns.alertauni.screen.wall.WallViewModel = androidx.hilt.navigation.compose.hiltViewModel(
                    navController.getBackStackEntry(RouteMainMenu.Posts.route)
                )
                val feed by wall.uiState.collectAsState()
                val id = it.arguments?.getString("postId")?.toLongOrNull()
                val item = feed.items.filterIsInstance<com.erns.alertauni.screen.wall.WallItem.Confirmed>()
                    .firstOrNull { row -> row.post.id == id }
                PostCommentScreen(allowComments = item?.post?.allowComments ?: true)
            }
            composable(RouteMainMenu.Courses.route) {
                StudentCourseScreen(onWall = { id ->
                    val entry = navController.getBackStackEntry(RouteMainMenu.Posts.route)
                    entry.savedStateHandle["joinedCourse"] = id
                    navController.popBackStack(RouteMainMenu.Posts.route, false)
                })
            }

            composable(RouteMainMenu.TeacherContacts.route) {
                TeacherContactScreen()
            }
            composable(RouteMainMenu.StudentContacts.route) {
                StudentContactScreen()
            }

        }
    }
}

