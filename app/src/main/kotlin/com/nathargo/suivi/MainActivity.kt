package com.nathargo.suivi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nathargo.suivi.ui.detail.DetailScreen
import com.nathargo.suivi.ui.home.HomeScreen
import com.nathargo.suivi.ui.profile.ProfileScreen
import com.nathargo.suivi.ui.theme.SuiviTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuiviTheme {
                SuiviApp()
            }
        }
    }
}

private object Destinations {
    const val HOME = "accueil"
    const val PROFILE = "profil"
    const val DETAIL = "detail/{metric}"

    fun detail(metric: String) = "detail/$metric"
}

@Composable
fun SuiviApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentRoute == Destinations.HOME,
                    onClick = {
                        navController.navigate(Destinations.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("Accueil") },
                )
                NavigationBarItem(
                    selected = currentRoute == Destinations.PROFILE,
                    onClick = {
                        navController.navigate(Destinations.PROFILE) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text("Profil") },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destinations.HOME) {
                HomeScreen(
                    onOpenDetail = { metric -> navController.navigate(Destinations.detail(metric)) },
                    onOpenProfile = { navController.navigate(Destinations.PROFILE) },
                )
            }
            composable(Destinations.PROFILE) {
                ProfileScreen()
            }
            composable(
                route = Destinations.DETAIL,
                arguments = listOf(navArgument("metric") { type = NavType.StringType }),
            ) {
                DetailScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
