package com.mdownloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.work.WorkManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mdownloader.ui.screens.AnalyzerScreen
import com.mdownloader.ui.screens.HistoryScreen
import com.mdownloader.ui.screens.ManualScreen
import com.mdownloader.ui.theme.MyApplicationTheme
import com.mdownloader.viewmodel.MainViewModel
import com.mdownloader.viewmodel.MainViewModelFactory
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as MediaDownloaderApp
        MainViewModelFactory(app.repository, WorkManager.getInstance(app))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle shared intent
        intent?.let {
            if (it.action == Intent.ACTION_SEND && it.type == "text/plain") {
                it.getStringExtra(Intent.EXTRA_TEXT)?.let { url ->
                    viewModel.updateUrl(url)
                    viewModel.analyzeLink()
                }
            }
        }

        setContent {
            MyApplicationTheme {
                MainScreen(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "analyzer"

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerHeader()
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                    label = { Text("Link Analyzer") },
                    selected = currentRoute == "analyzer",
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("analyzer") {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Download History") },
                    selected = currentRoute == "history",
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("history") {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                    label = { Text("User Manual") },
                    selected = currentRoute == "manual",
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("manual") {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider()
                // Social Links
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Thank you for using this app!\nCreated by Yashpal Singh Sarangdevot",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp, start = 8.dp)
                    )
                    Text(
                        text = "Support my work:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 4.dp, start = 8.dp)
                    )
                    TextButton(onClick = { uriHandler.openUri("http://github.com/yashpalsinghsarangdevot") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(painter = painterResource(id = R.drawable.github_logo), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("GitHub Profile", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    TextButton(onClick = { uriHandler.openUri("http://instagram.com/yashhpalsingh_sarangdevot") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(painter = painterResource(id = R.drawable.instagram_logo), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Instagram: @yashhpalsingh", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(getTopBarTitle(currentRoute)) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "analyzer",
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            ) {
                composable("analyzer") { AnalyzerScreen(viewModel) }
                composable("history") { HistoryScreen(viewModel, onRetry = { url -> 
                    viewModel.retryDownload(url)
                    navController.navigate("analyzer") {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                    }
                }) }
                composable("manual") { ManualScreen() }
            }
        }
    }
}

private fun getTopBarTitle(route: String): String {
    return when(route) {
        "analyzer" -> "Link Analyzer"
        "history" -> "Download History"
        "manual" -> "User Manual"
        else -> "Media Downloader by Yash"
    }
}

@Composable
fun DrawerHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "Logo",
                modifier = Modifier.size(56.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Media Downloader by Yash",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
//        Text(
//            text = "by Yash",
//            style = MaterialTheme.typography.bodyMedium,
//            fontWeight = FontWeight.Bold,
//            color = MaterialTheme.colorScheme.onSurfaceVariant
//        )
    }
}
