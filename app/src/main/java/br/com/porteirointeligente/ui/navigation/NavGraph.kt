package br.com.porteirointeligente.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import br.com.porteirointeligente.ui.home.HomeScreen
import br.com.porteirointeligente.ui.owner.CadastroScreen
import br.com.porteirointeligente.ui.owner.OwnerManagementScreen
import br.com.porteirointeligente.ui.owner.QrCodeScreen
import br.com.porteirointeligente.ui.scanner.ScannerScreen
import br.com.porteirointeligente.ui.settings.SettingsScreen
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import br.com.porteirointeligente.ui.visit.VisitHistoryScreen
import br.com.porteirointeligente.ui.visit.VisitRegistrationScreen

@Composable
fun MainScreenNavGraph(
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showBottomBar = currentDestination?.let { dest ->
        dest.hasRoute<Home>() ||
            dest.hasRoute<History>() ||
            dest.hasRoute<QrCodeDisplay>() ||
            dest.hasRoute<Settings>()
    } ?: true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(220)) + fadeIn(tween(180)),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(180)) + fadeOut(tween(140))
            ) {
                Column {
                    HorizontalDivider(
                        thickness = NeoBrutalTokens.BorderWidth,
                        color = NeoBrutalTokens.borderColor
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        bottomNavItems.forEachIndexed { index, item ->
                            val selected = when (index) {
                                0 -> currentDestination?.hasRoute<Home>() == true
                                1 -> currentDestination?.hasRoute<History>() == true
                                2 -> currentDestination?.hasRoute<QrCodeDisplay>() == true
                                3 -> currentDestination?.hasRoute<Settings>() == true
                                else -> false
                            }

                            NavigationBarItem(
                                icon = {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .padding(end = 2.dp, bottom = 2.dp)
                                                .neoBrutalShadow(
                                                    shadowColor = NeoBrutalTokens.shadowColor,
                                                    offsetX = 2.dp,
                                                    offsetY = 2.dp,
                                                    cornerRadius = 6.dp
                                                )
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(BrutalYellow)
                                                .border(1.5.dp, BrutalInk, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = item.selectedIcon,
                                                contentDescription = item.label,
                                                tint = BrutalInk,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = item.unselectedIcon,
                                            contentDescription = item.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = item.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Black else FontWeight.Bold
                                    )
                                },
                                selected = selected,
                                onClick = {
                                    val startId = navController.graph.findStartDestination().id
                                    val destination: Any = when (index) {
                                        0 -> Home
                                        1 -> History
                                        2 -> QrCodeDisplay
                                        else -> Settings
                                    }
                                    navController.navigate(destination) {
                                        popUpTo(startId) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrutalInk,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) }
        ) {
            composable<Home> {
                HomeScreen(
                    onNavigateToScanner = { navController.navigate(Scanner) },
                    onNavigateToRegisterVisit = { navController.navigate(VisitRegistration) },
                    onNavigateToHistory = {
                        val startId = navController.graph.findStartDestination().id
                        navController.navigate(History) {
                            popUpTo(startId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToOwners = { navController.navigate(OwnerManagement) }
                )
            }

            composable<History> {
                VisitHistoryScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToRegister = { navController.navigate(VisitRegistration) }
                )
            }

            composable<QrCodeDisplay> {
                QrCodeScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable<Settings> {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onLogout = onLogout
                )
            }

            composable<Scanner>(
                enterTransition = { fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) }
            ) {
                ScannerScreen(onNavigateBack = { navController.popBackStack() })
            }

            composable<VisitRegistration>(
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(260)) + fadeIn(tween(220))
                },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(220)) + fadeOut(tween(180))
                }
            ) {
                VisitRegistrationScreen(onNavigateBack = { navController.popBackStack() })
            }

            composable<Cadastro>(
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(260)) + fadeIn(tween(220))
                },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(220)) + fadeOut(tween(180))
                }
            ) { backStackEntry ->
                val cadastro: Cadastro = backStackEntry.toRoute()
                CadastroScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCadastroConcluido = {
                        navController.navigate(QrCodeDisplay) {
                            popUpTo<Home> { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    ownerId = cadastro.ownerId,
                    viewModel = hiltViewModel()
                )
            }

            composable<OwnerManagement>(
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(260)) + fadeIn(tween(220))
                },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(220)) + fadeOut(tween(180))
                }
            ) {
                OwnerManagementScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToRegister = { navController.navigate(Cadastro()) },
                    onNavigateToEdit = { ownerId ->
                        navController.navigate(Cadastro(ownerId))
                    }
                )
            }
        }
    }
}
