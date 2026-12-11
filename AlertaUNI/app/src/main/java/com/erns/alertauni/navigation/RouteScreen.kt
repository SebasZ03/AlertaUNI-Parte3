package com.erns.alertauni.navigation

sealed class RouteScreen(val route: String) {
    object Home : RouteScreen("home")
    object MainMenuScreen : RouteScreen("MainScreen")
    object Login : RouteScreen("login")
    object Attendance : RouteScreen("attendance")
    object Participation : RouteScreen("participation")
    object Posts : RouteScreen("posts")
    object Chat : RouteScreen("chat")
    object Profile : RouteScreen("profile")
    object Comment : RouteScreen("comment")
    /** Detalle de anuncio por ID: `post/{postId}` (muro y notificaciones). */
    object PostDetail : RouteScreen("post")
    object ContactComment : RouteScreen("ContactComment")
}
