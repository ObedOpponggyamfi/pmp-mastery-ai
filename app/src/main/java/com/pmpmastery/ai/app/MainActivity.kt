package com.pmpmastery.ai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pmpmastery.ai.R
import com.pmpmastery.ai.feature_concepts.*
import com.pmpmastery.ai.feature_history.*
import com.pmpmastery.ai.feature_labs.*
import com.pmpmastery.ai.feature_toolkit.*
import com.pmpmastery.ai.content_engine.*
import com.pmpmastery.ai.core.data.Prefs
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_academy.*
import com.pmpmastery.ai.feature_ai_tutor.TutorScreen
import com.pmpmastery.ai.feature_analytics.AnalyticsScreen
import com.pmpmastery.ai.feature_dashboard.DashboardScreen
import com.pmpmastery.ai.feature_exam.*
import com.pmpmastery.ai.feature_flashcards.*
import com.pmpmastery.ai.feature_formula_lab.*
import com.pmpmastery.ai.feature_library.*
import com.pmpmastery.ai.feature_question_bank.*
import com.pmpmastery.ai.feature_scenarios.*
import com.pmpmastery.ai.feature_settings.*
import com.pmpmastery.ai.feature_study_planner.PlannerScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); enableEdgeToEdge(); val app = (application as PmpApp).container; setContent { Root(app) } }
}
/** Navigation must happen on the main thread, whichever thread finished the work before it. */
private val handler = android.os.Handler(android.os.Looper.getMainLooper())
private fun main(f: () -> Unit) { if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) f() else handler.post(f) }
private data class Tab(val route: String, val name: String, val icon: Int)
private val TABS = listOf(Tab("home", "Home", R.drawable.i_house), Tab("learn", "Learn", R.drawable.i_book_open), Tab("practice", "Practice", R.drawable.i_square_pen), Tab("exam", "Mock exam", R.drawable.i_timer), Tab("tutor", "Tutor", R.drawable.i_message_circle))
private val MENU = listOf(Tab("home", "Dashboard", R.drawable.i_house), Tab("learn", "Learn", R.drawable.i_book_open), Tab("practice", "Practice", R.drawable.i_square_pen), Tab("exam", "Mock exam", R.drawable.i_timer), Tab("tutor", "AI tutor", R.drawable.i_message_circle), Tab("analytics", "Analytics", R.drawable.i_chart_column), Tab("library", "Library", R.drawable.i_library))
private val MORE = listOf(Tab("planner", "Study plan", R.drawable.i_calendar_days), Tab("mistakes", "Mistake centre", R.drawable.i_rotate_ccw), Tab("cards", "Flashcards", R.drawable.i_layers), Tab("formulas", "Formula lab", R.drawable.i_calculator), Tab("scenarios", "Scenarios", R.drawable.i_compass), Tab("content", "Question bank manager", R.drawable.i_database), Tab("history", "Question archive", R.drawable.i_file_text), Tab("concepts", "Concept map", R.drawable.i_compass), Tab("labs", "Labs and trainers", R.drawable.i_play), Tab("toolkit", "Project toolkit", R.drawable.i_notebook_pen), Tab("settings", "Settings", R.drawable.i_settings))

@Composable fun Root(app: AppContainer) { val prefs by app.settings.flow.state(Prefs()); val ready by app.ready.state(null)
    PmpTheme(prefs.theme, prefs.text) { val dark = ink.dark; val view = androidx.compose.ui.platform.LocalView.current; SideEffect { (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark } } }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { CompositionLocalProvider(LocalApp provides app) { when (ready) { "" -> Shell(app)
            null -> Column(Modifier.fillMaxSize().safeDrawingPadding(), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Text("PMP Mastery AI", style = MaterialTheme.typography.headlineMedium); CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp); Muted("Setting up your study material") }
            else -> Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.Center) { Empty("The app could not start", "$ready", "Try again") { app.ready.value = null; app.start() } } } } } } }
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Shell(app: AppContainer) { val nc = rememberNavController(); val scope = rememberCoroutineScope(); val drawer = rememberDrawerState(DrawerValue.Closed); val at by nc.currentBackStackEntryAsState(); val route = at?.destination?.route?.substringBefore('?')
    fun top(r: String) { nc.navigate(r) { popUpTo(nc.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } }
    val nav = remember(nc) { Nav({ r -> main { nc.navigate(r) } }, { main { if (!nc.popBackStack()) top("home") } }, { r -> main { top(r) } }, { scope.launch { drawer.open() } }, { r -> main { nc.navigate(r) { nc.currentBackStackEntry?.destination?.id?.let { id -> popUpTo(id) { inclusive = true } } } } }) }
    val tab = TABS.any { it.route == route } && (route != "tutor" || at?.arguments?.getString("q").isNullOrBlank()); val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    CompositionLocalProvider(LocalNav provides nav) { ModalNavigationDrawer({ ModalDrawerSheet(Modifier.widthIn(max = 310.dp), drawerContainerColor = MaterialTheme.colorScheme.background) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp)) { Text("PMP Mastery AI", Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.headlineSmall)
        @Composable fun row(t: Tab) = NavigationDrawerItem({ Text(t.name, style = MaterialTheme.typography.titleSmall) }, route == t.route, { scope.launch { drawer.close() }; if (TABS.any { it.route == t.route }) top(t.route) else nav.go(t.route) }, Modifier.testTag("menu-${t.route}"), { Ico(t.icon) }, shape = MaterialTheme.shapes.small, colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer, unselectedContainerColor = MaterialTheme.colorScheme.background))
        MENU.forEach { row(it) }; HorizontalDivider(Modifier.padding(16.dp, 8.dp), color = ink.line); MORE.forEach { row(it) } } } }, drawerState = drawer, gesturesEnabled = tab || drawer.isOpen) {
        Row { if (tab && wide) NavigationRail(containerColor = MaterialTheme.colorScheme.background) { Spacer(Modifier.weight(1f)); TABS.forEach { t -> NavigationRailItem(route == t.route, { top(t.route) }, { Ico(t.icon) }, label = { Text(t.name) }) }; Spacer(Modifier.weight(1f)) }
        Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0), bottomBar = { if (tab && !wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 0.dp) { TABS.forEach { t -> NavigationBarItem(route == t.route, { top(t.route) }, { Ico(t.icon) }, Modifier.testTag("tab-${t.route}"), label = { Text(t.name, maxLines = 1) }, colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer)) } } }) { p ->
            NavHost(nc, "home", Modifier.padding(p).consumeWindowInsets(p), enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
                composable("home") { DashboardScreen() }; composable("learn") { LearnScreen() }; composable("practice") { PracticeScreen() }; composable("exam") { ExamHomeScreen() }
                composable("tutor?q={q}", listOf(navArgument("q") { defaultValue = "" })) { TutorScreen(it.arguments?.getString("q").orEmpty()) }
                composable("analytics") { AnalyticsScreen() }; composable("library") { LibraryScreen() }; composable("planner") { PlannerScreen() }; composable("mistakes") { MistakesScreen() }; composable("practice/run") { PracticeRunScreen() }
                composable("question/{id}") { QuestionScreen(it.arguments!!.getString("id")!!) }; composable("lesson/{id}") { LessonScreen(it.arguments!!.getString("id")!!) }
                composable("exam/{id}", listOf(navArgument("id") { type = NavType.LongType })) { ExamRunScreen(it.arguments!!.getLong("id")) }; composable("exam-custom/{k}") { ExamCustomScreen(it.arguments!!.getString("k")!!) }; composable("result/{id}", listOf(navArgument("id") { type = NavType.LongType })) { ResultScreen(it.arguments!!.getLong("id")) }
                composable("exam-question/{id}/{p}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("p") { type = NavType.IntType })) { ExamQuestionScreen(it.arguments!!.getLong("id"), it.arguments!!.getInt("p")) }
                composable("cards") { CardsScreen() }; composable("cards/run/{d}") { CardRunScreen(it.arguments!!.getString("d")!!) }; composable("formulas") { FormulasScreen() }; composable("formula/{id}") { FormulaScreen(it.arguments!!.getString("id")!!) }; composable("formulas/drill?id={id}", listOf(navArgument("id") { nullable = true; defaultValue = null })) { DrillScreen(it.arguments?.getString("id")) }; composable("formulas/cpm") { CpmScreen() }
                composable("scenarios") { ScenariosScreen() }; composable("scenario/{e}") { ScenarioScreen(it.arguments!!.getString("e")!!) }; composable("notes/{k}") { NotesScreen(it.arguments!!.getString("k")!!) }; composable("search") { SearchScreen() }; composable("read/{id}/{p}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("p") { type = NavType.IntType })) { ReaderScreen(it.arguments!!.getLong("id"), it.arguments!!.getInt("p")) }
                composable("bookmarks") { BookmarksScreen() }; composable("mynotes") { MyNotesScreen() }; composable("links") { LinksScreen() }; composable("outline") { OutlineScreen(false) }
                composable("content") { ContentScreen() }; composable("content/import") { ImportScreen() }; composable("content/list?status={s}", listOf(navArgument("s") { nullable = true; defaultValue = null })) { BankListScreen(it.arguments?.getString("s")) }; composable("content/edit/{id}") { EditScreen(it.arguments!!.getString("id")!!) }; composable("content/quality") { QualityScreen() }; composable("content/generate") { GenerateScreen() }; composable("content/outline") { OutlineScreen(true) }
                composable("settings") { SettingsScreen() };
                composable("history") { HistoryScreen() }; composable("history/list?era={e}", listOf(navArgument("e") { defaultValue = "" })) { HistoryListScreen(it.arguments?.getString("e").orEmpty()) }; composable("history/q/{id}") { HistoryItemScreen(it.arguments!!.getString("id")!!) }
                composable("concepts") { ConceptMapScreen() }; composable("concept/{id}") { ConceptScreen(it.arguments!!.getString("id")!!) }
                composable("labs") { LabsScreen() }; composable("labs/{id}") { LabScreen(it.arguments!!.getString("id")!!) }
                composable("toolkit") { ToolkitScreen() }; composable("toolkit/{kind}/{id}", listOf(navArgument("id") { type = NavType.LongType })) { ToolkitDocScreen(it.arguments!!.getString("kind")!!, it.arguments!!.getLong("id")) }
                composable("settings/ai") { AiStatusScreen() }; composable("about") { AboutScreen() }
            } } } } } }
