package com.nathargo.suivi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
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
import kotlinx.coroutines.launch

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiviApp() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentMetric = backStackEntry?.arguments?.getString("metric")

    val navigate: (String) -> Unit = { route ->
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HistoryDrawer(
                currentRoute = currentRoute,
                currentMetric = currentMetric,
                onClose = { scope.launch { drawerState.close() } },
                onNavigate = navigate,
            )
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Suivi d'activité") },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu")
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Destinations.HOME,
                        onClick = { navigate(Destinations.HOME) },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Accueil") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Destinations.PROFILE,
                        onClick = { navigate(Destinations.PROFILE) },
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
}

/** Menu latéral : historique pas / distance / calories, profil. */
@Composable
private fun HistoryDrawer(
    currentRoute: String?,
    currentMetric: String?,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    ModalDrawerSheet {
        Text(
            "Historique des données",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
        )
        DrawerEntry("Accueil", currentRoute == Destinations.HOME) { onClose() }
        DrawerEntry("Historique — Pas", currentRoute == Destinations.DETAIL && currentMetric == "STEPS") {
            onNavigate(Destinations.detail("STEPS"))
        }
        DrawerEntry("Historique — Distance", currentRoute == Destinations.DETAIL && currentMetric == "DISTANCE_KM") {
            onNavigate(Destinations.detail("DISTANCE_KM"))
        }
        DrawerEntry("Historique — Calories", currentRoute == Destinations.DETAIL && currentMetric == "CALORIES_TOTAL") {
            onNavigate(Destinations.detail("CALORIES_TOTAL"))
        }
        DrawerEntry("Profil", currentRoute == Destinations.PROFILE) {
            onNavigate(Destinations.PROFILE)
        }
    }
}

@Composable
private fun DrawerEntry(label: String, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}
