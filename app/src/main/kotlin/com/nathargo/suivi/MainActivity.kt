package com.nathargo.suivi

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Sync
import androidx.health.connect.client.HealthConnectClient
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nathargo.suivi.ui.indications.IndicationsScreen
import com.nathargo.suivi.ui.licences.LicencesScreen
import com.nathargo.suivi.ui.objectives.ObjectivesScreen
import com.nathargo.suivi.log.SuiviLog
import com.nathargo.suivi.ui.activity.ActivityDetailScreen
import com.nathargo.suivi.ui.chrome.ChromeViewModel
import com.nathargo.suivi.ui.detail.DetailScreen
import com.nathargo.suivi.ui.home.AllTrainingsScreen
import com.nathargo.suivi.ui.home.HomeScreen
import com.nathargo.suivi.ui.home.SportWeekScreen
import com.nathargo.suivi.ui.profile.ProfileScreen
import com.nathargo.suivi.ui.sources.SourcesScreen
import com.nathargo.suivi.ui.sync.SyncScreen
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
    const val HOME = "activites"
    const val PROFILE = "profil"
    const val DETAIL = "detail/{metric}"
    const val ACTIVITY = "activity/{sessionId}"
    const val SYNC = "synchro"
    const val SOURCES = "sources"
    const val SPORT_WEEK = "sport-semaine"
    const val SPORT_ALL = "sport-entrainements"
    const val OBJECTIVES = "objectifs"
    const val INDICATIONS = "indications"
    const val LICENCES = "licences"

    fun detail(metric: String) = "detail/$metric"

    /** Encodage des ids composés (LAP|début|fin) pour la route de navigation. */
    fun activity(sessionId: String) = "activity/${Uri.encode(sessionId)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiviApp() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Swipe horizontal entre les deux écrans principaux (prévisualisation de
    // l'écran voisin sur les bords) ; l'état survit aux navigations détail.
    val pagerState = rememberPagerState(pageCount = { 2 })

    val navigate: (String) -> Unit = { route ->
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Navigation en pile simple (sans popUpTo) : utilisée pour l'ouverture
    // d'une fiche d'activité, pour que le geste retour ramène sur la page
    // d'origine (accueil, calories, synchro…) et non sur la racine.
    val push: (String) -> Unit = { route ->
        navController.navigate(route) { launchSingleTop = true }
    }

    val openHome: () -> Unit = {
        scope.launch { drawerState.close() }
        navController.navigate(Destinations.HOME) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val openBodyData: () -> Unit = {
        navigate(Destinations.HOME)
        scope.launch { pagerState.animateScrollToPage(1) }
    }

    val openActivities: () -> Unit = {
        navigate(Destinations.HOME)
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    val title = when (currentRoute) {
        Destinations.HOME -> if (pagerState.currentPage == 1) "Données corporelles" else "Activités"
        Destinations.SYNC -> "Synchro"
        Destinations.SOURCES -> "Sources"
        Destinations.ACTIVITY -> "Détail d'activité"
        Destinations.DETAIL -> "Historique"
        Destinations.SPORT_WEEK -> "Sport de la semaine"
        Destinations.SPORT_ALL -> "Tous les entraînements"
        else -> "Suivi d'activité"
    }

    // Drawer miroir RTL : le panneau s'ouvre depuis le bord droit.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    AppDrawer(
                        currentRoute = currentRoute,
                        pagerPage = pagerState.currentPage,
                        onClose = { scope.launch { drawerState.close() } },
                        onNavigate = navigate,
                        onOpenActivities = openActivities,
                        onOpenBodyData = {
                            scope.launch { drawerState.close() }
                            openBodyData()
                        },
                        onOpenHealthConnectSettings = {
                            scope.launch { drawerState.close() }
                            openHealthConnectSettings(context)
                        },
                    )
                }
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        if (currentRoute == Destinations.HOME) {
                            IconButton(onClick = { navigate(Destinations.SYNC) }) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Sync,
                                        contentDescription = "Synchro",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        } else {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu et paramètres")
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Destinations.HOME && pagerState.currentPage == 0,
                        onClick = {
                            navigate(Destinations.HOME)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        icon = { Icon(Icons.Filled.DirectionsRun, contentDescription = null) },
                        label = { Text("Activités") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Destinations.HOME && pagerState.currentPage == 1,
                        onClick = openBodyData,
                        icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        label = { Text("Données corporelles") },
                    )
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Destinations.HOME,
                modifier = Modifier.padding(padding),
                // Transitions de pages : entrée par glissement latéral + fondu,
                // sortie en fondu ; au retour (pop), la page sort vers la droite.
                enterTransition = {
                    fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 5 }
                },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = {
                    fadeOut(tween(200)) + slideOutHorizontally(tween(240)) { it / 5 }
                },
            ) {
                composable(Destinations.HOME) {
                    // Pager des écrans principaux : swipe horizontal avec
                    // prévisualisation de l'écran voisin (bords visibles).
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        if (page == 0) {
                            HomeScreen(
                                onOpenDetail = { metric -> navigate(Destinations.detail(metric)) },
                                onOpenActivity = { sessionId -> push(Destinations.activity(sessionId)) },
                                onOpenProfile = openBodyData,
                                onOpenSportWeek = { navigate(Destinations.SPORT_WEEK) }
                            )
                        } else {
                            ProfileScreen()
                        }
                    }
                }
                composable(
                    route = Destinations.DETAIL,
                    arguments = listOf(navArgument("metric") { type = NavType.StringType }),
                ) {
                    DetailScreen(
                        onBack = { navController.popBackStack() },
                        onOpenActivity = { sessionId -> push(Destinations.activity(sessionId)) },
                    )
                }
                composable(
                    route = Destinations.ACTIVITY,
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                ) {
                    ActivityDetailScreen()
                }
                composable(Destinations.SYNC) {
                    SyncScreen(
                        onOpenActivity = { sessionId -> push(Destinations.activity(sessionId)) },
                    )
                }
                composable(Destinations.SOURCES) {
                    SourcesScreen()
                }
                composable(Destinations.SPORT_WEEK) {
                    SportWeekScreen(
                        onOpenActivity = { sessionId -> push(Destinations.activity(sessionId)) },
                        onOpenAllTrainings = { push(Destinations.SPORT_ALL) },
                    )
                }
                composable(Destinations.SPORT_ALL) {
                    AllTrainingsScreen(
                        onOpenActivity = { sessionId -> push(Destinations.activity(sessionId)) },
                    )
                }
                composable(Destinations.OBJECTIVES) {
                    ObjectivesScreen(onClose = { navController.popBackStack() })
                }
                composable(Destinations.INDICATIONS) {
                    IndicationsScreen()
                }
                composable(Destinations.LICENCES) {
                    LicencesScreen()
                }
            }

            // Geste retour : depuis Données corporelles (2e page du pager),
            // revenir sur Activités plutôt que quitter l'app.
            BackHandler(enabled = currentRoute == Destinations.HOME && pagerState.currentPage == 1) {
                scope.launch { pagerState.animateScrollToPage(0) }
            }
            // Geste retour avec le menu latéral ouvert : le fermer d'abord.
            // Déclaré après celui du pager pour lui être prioritaire.
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
        }
            }
        }
    }
}

/**
 * Actions d'ouverture des réglages Santé Connect, par ordre de préférence :
 * d'abord l'action officielle du SDK androidx.health.connect, puis les
 * actions système historiques selon la version d'Android.
 */
private val healthConnectSettingsActions = listOf(
    HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS,
    "android.health.connect.action.HEALTH_HOME_SETTINGS",
    "android.settings.HEALTH_HOME_SETTINGS",
)

/** Ouverture des réglages Santé Connect (premier intent qui répond). */
private fun openHealthConnectSettings(context: android.content.Context) {
    healthConnectSettingsActions.firstNotNullOfOrNull { action ->
        runCatching {
            context.startActivity(
                Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { SuiviLog.w("Nav", "intent $action non résolu : ${it.message}") }
            .getOrNull()
    } ?: SuiviLog.w("Nav", "paramètres Santé Connect inaccessibles")
}

/** Menu latéral (droite) : groupes navigation / synchronisation et données / notices. */
@Composable
private fun AppDrawer(
    currentRoute: String?,
    pagerPage: Int,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenActivities: () -> Unit,
    onOpenBodyData: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
) {
    ModalDrawerSheet {
        Text(
            "Suivi d'activité",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
        )
        DrawerEntry(
            "Activités",
            currentRoute == Destinations.HOME && pagerPage == 0,
            Icons.Filled.DirectionsWalk,
        ) { onOpenActivities() }
        DrawerEntry(
            "Données corporelles",
            currentRoute == Destinations.HOME && pagerPage == 1,
            Icons.Filled.Favorite,
        ) { onOpenBodyData() }
        DrawerEntry(
            "Activités sportives",
            currentRoute == Destinations.SPORT_WEEK,
            Icons.Filled.FitnessCenter,
        ) { onNavigate(Destinations.SPORT_WEEK) }
        DrawerEntry(
            "Objectifs",
            currentRoute == Destinations.OBJECTIVES,
            Icons.Filled.Flag,
        ) { onNavigate(Destinations.OBJECTIVES) }
        DrawerEntry("Historique des déplacements", false, Icons.Filled.Map) { onClose() }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Text(
            "Synchronisation et données",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
        )
        DrawerEntry(
            "Synchro",
            currentRoute == Destinations.SYNC,
            Icons.Filled.Sync,
        ) { onNavigate(Destinations.SYNC) }
        DrawerEntry("Santé Connect", false, Icons.Filled.MonitorHeart) { onOpenHealthConnectSettings() }
        DrawerEntry(
            "Sources",
            currentRoute == Destinations.SOURCES,
            Icons.Filled.Source,
        ) { onNavigate(Destinations.SOURCES) }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        DrawerEntry(
            "Indications",
            currentRoute == Destinations.INDICATIONS,
            Icons.Filled.Info,
        ) { onNavigate(Destinations.INDICATIONS) }
        DrawerEntry(
            "Licences",
            currentRoute == Destinations.LICENCES,
            Icons.Filled.Description,
        ) { onNavigate(Destinations.LICENCES) }

        // Version courante et date de publication de l'APK : toute version
        // publiée depuis ce canal est une version build (jamais release/audit).
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "Version V${BuildConfig.VERSION_NAME} (build)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Publiée le " + publicationDate(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Date de publication de l'APK (horodatée à la compilation), format français. */
private fun publicationDate(): String = runCatching {
    java.time.OffsetDateTime.parse(BuildConfig.BUILD_TIME)
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.FRANCE))
}.getOrDefault(BuildConfig.BUILD_TIME)

@Composable
private fun DrawerEntry(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        icon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}
