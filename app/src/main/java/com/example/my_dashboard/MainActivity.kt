package com.example.my_dashboard

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.animation.OvershootInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ==========================================
// LUXUS SZÍNPALETTA DEFINÍCIÓK
// ==========================================
val PremiumGold = Color(0xFFD4AF37)
val PremiumGoldLight = Color(0xFFF3E5AB)
val PremiumDarkBackground = Color(0xFF000000)
val PremiumDarkSurface = Color(0xFF121212)
val PremiumDarkSurfaceVariant = Color(0xFF1A1A1A)

val PremiumBlue = Color(0xFF1E3A8A)
val PremiumLightBackground = Color(0xFFF4F6F9)
val PremiumLightSurface = Color(0xFFFFFFFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DashboardViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            val isSystemDark = isSystemInDarkTheme()

            val useDarkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemDark
            }

            val colorScheme = if (useDarkTheme) {
                darkColorScheme(
                    primary = PremiumGold, onPrimary = Color.Black,
                    surface = PremiumDarkSurface, background = PremiumDarkBackground,
                    onSurface = Color.White, surfaceVariant = PremiumDarkSurfaceVariant,
                    error = Color(0xFFCF6679)
                )
            } else {
                lightColorScheme(
                    primary = PremiumBlue, onPrimary = Color.White,
                    surface = PremiumLightSurface, background = PremiumLightBackground,
                    onSurface = Color.Black, surfaceVariant = Color(0xFFF5F5F5)
                )
            }

            MaterialTheme(colorScheme = colorScheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainShell(viewModel)
                }
            }
        }
    }
}

@Composable
fun MainShell(viewModel: DashboardViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // TÖKÉLETES MEGOLDÁS: A SharedPreferences-t szinkronban olvassuk ki,
    // így a NavHost azonnal tudja, melyik képernyővel kell indulnia (nincs try-catch hiba!)
    val sharedPrefs = remember { context.getSharedPreferences("DashboardPrefs", Context.MODE_PRIVATE) }
    val isOnboardingDone = sharedPrefs.getBoolean("onboarding_done", false)
    val startRoute = if (isOnboardingDone) Screen.Splash.route else "onboarding"

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var confettiTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.init(context)
        viewModel.triggerConfetti.collect { confettiTrigger++ }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = startRoute, modifier = Modifier.fillMaxSize()) {

            composable("onboarding") {
                OnboardingScreen(onFinish = {
                    // JAVÍTVA: Közvetlenül ide mentjük az állapotot, hogy végzett az onboardinggal!
                    sharedPrefs.edit().putBoolean("onboarding_done", true).apply()
                    navController.navigate(Screen.Splash.route) {
                        popUpTo("onboarding") { inclusive = true }
                    }
                })
            }

            composable(Screen.Splash.route) { SplashScreen(navController) }
            composable(Screen.Home.route) { HomeScreen(viewModel) }
            composable(Screen.Market.route) { MarketScreen(viewModel) }
            composable(Screen.Tasks.route) { TasksScreen(viewModel) }
            composable(Screen.Expenses.route) { ExpensesScreen(viewModel) }
            composable(Screen.Goals.route) { GoalsScreen(viewModel) }
            composable(Screen.Settings.route) { SettingsScreen(viewModel) }
        }

        ConfettiParticleSystem(confettiTrigger)

        if (showQuickAddSheet) {
            QuickAddBottomSheet(
                onDismiss = { showQuickAddSheet = false },
                onAddTask = { viewModel.addTodo(it); showQuickAddSheet = false },
                onAddExpense = { title, amount -> viewModel.addExpense(title, amount); showQuickAddSheet = false }
            )
        }

        AnimatedVisibility(
            visible = currentRoute != null && currentRoute != Screen.Splash.route && currentRoute != "onboarding",
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(800, delayMillis = 400, easing = FastOutSlowInEasing)) + fadeIn(tween(800, delayMillis = 400)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PremiumBottomBar(navController = navController, onQuickAddClick = { showQuickAddSheet = true }, modifier = Modifier)
        }
    }
}

@Composable
fun PremiumBottomBar(navController: NavHostController, onQuickAddClick: () -> Unit, modifier: Modifier) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val leftItems = listOf(Triple(Screen.Home, Icons.Rounded.Home, "Főoldal"), Triple(Screen.Market, Icons.Rounded.TrendingUp, "Piac"), Triple(Screen.Tasks, Icons.Rounded.CheckCircle, "Teendők"))
    val rightItems = listOf(Triple(Screen.Expenses, Icons.Rounded.AccountBalanceWallet, "Pénzügy"), Triple(Screen.Goals, Icons.Rounded.TrackChanges, "Célok"), Triple(Screen.Settings, Icons.Rounded.Settings, "Beállítás"))

    Row(
        modifier = modifier.padding(bottom = 32.dp, start = 16.dp, end = 16.dp).fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(40.dp)).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        for ((screen, icon, label) in leftItems) {
            BottomBarIcon(screen, icon, currentRoute, navController)
        }

        Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { onQuickAddClick() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
        }

        for ((screen, icon, label) in rightItems) {
            BottomBarIcon(screen, icon, currentRoute, navController)
        }
    }
}

@Composable
fun BottomBarIcon(screen: Screen, icon: ImageVector, currentRoute: String?, navController: NavHostController) {
    val isSelected = currentRoute == screen.route
    val bgColor by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primary.copy(0.15f) else Color.Transparent, tween(300), label = "bgAnim")
    val contentColor by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(0.4f), tween(300), label = "colorAnim")

    Box(modifier = Modifier.clip(CircleShape).background(bgColor).clickable {
        navController.navigate(screen.route) { popUpTo(navController.graph.startDestinationId) { saveState = true }; launchSingleTop = true; restoreState = true }
    }.padding(12.dp)) {
        Icon(icon, null, tint = contentColor, modifier = Modifier.size(24.dp))
    }
}

// ==========================================
// 2. PIAC (MARKET) SCREEN - SHARED ELEMENT ANIMÁCIÓKKAL
// ==========================================
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MarketScreen(viewModel: DashboardViewModel) {
    val uiState by viewModel.uiState.collectAsState()

    // Állapot, ami tárolja, hogy melyik kártya van éppen kinyitva
    var selectedCoin by remember { mutableStateOf<CryptoResponse?>(null) }

    // Vissza gomb figyelése: Ha nyitva van egy kártya, a telefon "Vissza" gombja bezárja!
    BackHandler(enabled = selectedCoin != null) {
        selectedCoin = null
    }

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectedCoin,
            label = "crypto_shared_transition"
        ) { targetCoin ->
            if (targetCoin == null) {
                // --- LISTANÉZET ---
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(64.dp))
                    Text("Piac", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 24.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    when (val state = uiState) {
                        is DashboardUiState.Success -> {
                            LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(state.crypto, key = { it.id }) { coin ->
                                    PremiumMarketListItem(
                                        coin = coin,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                        onClick = { selectedCoin = coin }
                                    )
                                }
                            }
                        }
                        else -> Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.primary) }
                    }
                }
            } else {
                // --- KINYITOTT RÉSZLETES NÉZET ---
                CryptoDetailView(
                    coin = targetCoin,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onBack = { selectedCoin = null }
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PremiumMarketListItem(
    coin: CryptoResponse,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit
) {
    val isPos = coin.price_change_percentage_24h >= 0
    with(sharedTransitionScope) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .sharedBounds(
                    rememberSharedContentState(key = "card-${coin.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
                )
                .clickable { onClick() },
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = coin.image,
                    contentDescription = null,
                    modifier = Modifier
                        .size(42.dp)
                        .sharedElement(
                            rememberSharedContentState(key = "image-${coin.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = coin.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.sharedBounds(
                            rememberSharedContentState(key = "name-${coin.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    )
                    Text(coin.symbol.uppercase(), color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${coin.current_price.toInt()} Ft",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.sharedBounds(
                            rememberSharedContentState(key = "price-${coin.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    )
                    Text("${if(isPos) "+" else ""}${String.format("%.2f", coin.price_change_percentage_24h)}%", color = if(isPos) Color(0xFF66BB6A) else Color(0xFFEF5350), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==========================================
// RÉSZLETES NÉZET: Kripto Vonaldiagrammal
// ==========================================
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CryptoDetailView(
    coin: CryptoResponse,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit
) {
    val isPos = coin.price_change_percentage_24h >= 0
    val trendColor = if (isPos) Color(0xFF66BB6A) else Color(0xFFEF5350)

    with(sharedTransitionScope) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // A háttér maga is animálódik a kártyából a teljes képernyőre!
                .sharedBounds(
                    rememberSharedContentState(key = "card-${coin.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
                )
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            // Felső sor: Vissza gomb és ikon
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(MaterialTheme.colorScheme.onSurface.copy(0.1f), CircleShape)) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Vissza", tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.weight(1f))
                AsyncImage(
                    model = coin.image,
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .sharedElement(
                            rememberSharedContentState(key = "image-${coin.id}"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                )
            }

            Spacer(Modifier.height(32.dp))

            // Szöveges adatok
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                Text(
                    text = coin.name,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "name-${coin.id}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${coin.current_price.toInt()} Ft",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "price-${coin.id}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                Text(
                    text = "${if(isPos) "+" else ""}${String.format("%.2f", coin.price_change_percentage_24h)}% ma",
                    color = trendColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(48.dp))

            // ANIMÁLT VONALDIAGRAM (MOCK)
            AnimatedLineChart(trendColor)
        }
    }
}

@Composable
fun AnimatedLineChart(trendColor: Color) {
    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        animationProgress.animateTo(1f, animationSpec = tween(1500, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = Modifier.fillMaxWidth().height(250.dp)) {
        val points = listOf(
            Offset(0f, size.height * 0.8f),
            Offset(size.width * 0.2f, size.height * 0.6f),
            Offset(size.width * 0.4f, size.height * 0.7f),
            Offset(size.width * 0.6f, size.height * 0.3f),
            Offset(size.width * 0.8f, size.height * 0.4f),
            Offset(size.width, size.height * 0.1f)
        )

        val path = Path()
        path.moveTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p1 = points[i]
            val p2 = points[i + 1]
            path.cubicTo(
                (p1.x + p2.x) / 2, p1.y,
                (p1.x + p2.x) / 2, p2.y,
                p2.x, p2.y
            )
        }

        // Animated draw using native clip rect
        clipRect(right = size.width * animationProgress.value) {
            // Rajzoljuk be a vonalat
            drawPath(path = path, color = trendColor, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))

            // Rajzoljuk meg az átmenetes (gradient) kitöltést a vonal alatt
            path.lineTo(size.width, size.height)
            path.lineTo(0f, size.height)
            path.close()
            drawPath(
                path = path,
                brush = Brush.verticalGradient(listOf(trendColor.copy(alpha = 0.4f), Color.Transparent))
            )
        }
    }
}

// ==========================================
// TÖBBI KÉPERNYŐ (Home, Tasks, Expenses, stb. változatlanul gyönyörű)
// ==========================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(onDismiss: () -> Unit, onAddTask: (String) -> Unit, onAddExpense: (String, Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    var selectedTab by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary) }
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).padding(bottom = 32.dp)) {
            TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary, divider = {}) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Új Fókusz", fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Új Kiadás", fontWeight = FontWeight.Bold) })
            }
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(value = title, onValueChange = { title = it }, placeholder = { Text(if (selectedTab == 0) "Mire fókuszálsz?" else "Mire költöttél?") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true)

            if (selectedTab == 1) {
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value = amount, onValueChange = { amount = it }, placeholder = { Text("Összeg (Ft)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (selectedTab == 0 && title.isNotBlank()) onAddTask(title)
                    else if (selectedTab == 1 && title.isNotBlank() && amount.isNotBlank()) onAddExpense(title, amount.toIntOrNull() ?: 0)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Mentés", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Color, var rot: Float, var rotS: Float)

@Composable
fun ConfettiParticleSystem(trigger: Int) {
    if (trigger == 0) return
    var particles by remember { mutableStateOf(emptyList<Particle>()) }
    val width = LocalConfiguration.current.screenWidthDp * 3f

    LaunchedEffect(trigger) {
        val colors = listOf(PremiumGold, PremiumGoldLight, Color.White, Color(0xFFB87333), Color(0xFF4DD0E1))
        particles = List(150) {
            Particle(
                x = ((width / 3).toInt()..(width / 1.5f).toInt()).random().toFloat(),
                y = 500f,
                vx = (-20..20).random().toFloat(),
                vy = (-40..-10).random().toFloat(),
                color = colors.random(), rot = 0f, rotS = (-15..15).random().toFloat()
            )
        }
        while (particles.any { it.y < 3000f }) {
            withFrameNanos {
                particles = particles.map { p ->
                    p.vy += 0.8f // Gravitáció
                    p.x += p.vx
                    p.y += p.vy
                    p.rot += p.rotS
                    p
                }
            }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        particles.forEach { p ->
            withTransform({ translate(p.x, p.y); rotate(p.rot) }) {
                drawRect(p.color, size = Size(15f, 30f))
            }
        }
    }
}

@Composable
fun SplashScreen(navController: NavHostController) {
    val scale = remember { Animatable(0.5f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(key1 = true) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        alpha.animateTo(1f, tween(800))
        delay(1200)
        navController.navigate(Screen.Home.route) { popUpTo(Screen.Splash.route) { inclusive = true } }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(120.dp).scale(scale.value).alpha(alpha.value).background(MaterialTheme.colorScheme.surface, CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(24.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SpaceDashboard, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxSize())
            }
            Spacer(modifier = Modifier.height(32.dp))
            Text("NEXUS", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, letterSpacing = 12.sp, modifier = Modifier.alpha(alpha.value))
            Spacer(modifier = Modifier.height(8.dp))
            Text("PREMIUM EDITION", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, letterSpacing = 4.sp, modifier = Modifier.alpha(alpha.value))
        }
    }
}

@Composable
fun HomeScreen(viewModel: DashboardViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isHungarian by viewModel.isHungarian.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val uriHandler = LocalUriHandler.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        try { fusedLocationClient.lastLocation.addOnSuccessListener { loc -> loc?.let { viewModel.loadByLocation(it.latitude, it.longitude) } } } catch (e: SecurityException) {}
    }

    val isDark = viewModel.themeMode.collectAsState().value == ThemeMode.DARK || (viewModel.themeMode.collectAsState().value == ThemeMode.SYSTEM && isSystemInDarkTheme())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 48.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Column {
                AnimatedProfileBar()
                Spacer(Modifier.height(8.dp))
                ModernSearchBar(
                    query = searchQuery,
                    onQueryChange = { viewModel.onSearchQueryChanged(it) },
                    onSearch = { viewModel.searchCity() },
                    onGpsClick = { locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
                )
            }
        }

        when (val state = uiState) {
            is DashboardUiState.Loading -> {
                item { Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) } }
            }
            is DashboardUiState.Error -> {
                item { Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { Text(state.message, color = MaterialTheme.colorScheme.error) } }
            }
            is DashboardUiState.Success -> {
                item { Box(Modifier.padding(horizontal = 24.dp)) { SmartAssistantCard(viewModel) } }
                item { Box(Modifier.padding(horizontal = 24.dp)) { PremiumWeatherWidget(state.weather, isDark) } }
                item { Box(Modifier.padding(horizontal = 24.dp)) { ModernForecastRow(state.forecast) } }
                item { Box(Modifier.padding(horizontal = 24.dp)) { CryptoTicker(state.crypto) } }
                item { Box(Modifier.padding(horizontal = 24.dp)) { ModernNewsSelector(isHungarian) { viewModel.toggleLanguage() } } }

                items(state.news) { article ->
                    Box(Modifier.padding(horizontal = 24.dp)) { PremiumNewsCard(article) { article.url?.let { uriHandler.openUri(it) } } }
                }
            }
        }
    }
}

@Composable
fun AnimatedProfileBar() {
    val infiniteTransition = rememberInfiniteTransition(label = "")
    val dotAlpha by infiniteTransition.animateFloat(initialValue = 0.3f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alpha")

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.surface, CircleShape).border(1.dp, MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Morvai Roland", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF4CAF50).copy(alpha = dotAlpha)))
                Spacer(Modifier.width(6.dp))
                Text("Nexus ID Online", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(0.5f))
            }
        }
    }
}

@Composable
fun SmartAssistantCard(viewModel: DashboardViewModel) {
    val totalExpense by viewModel.totalExpense.collectAsState()
    val todos by viewModel.todos.collectAsState()
    val waterGoal by viewModel.waterGoal.collectAsState()
    val openTasks = todos.count { !it.isCompleted }
    val waterPercent = ((waterGoal / 2000f) * 100).toInt().coerceIn(0, 100)

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) { in 5..11 -> "Jó reggelt"; in 12..17 -> "Szép napot"; else -> "Jó estét" }

    PremiumCard {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(0.1f), CircleShape).padding(12.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(16.dp))
            Text("$greeting! Ma eddig $totalExpense Ft-ot költöttél, a víz célod $waterPercent%-on áll. $openTasks fókusz vár még rád.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, lineHeight = 20.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: DashboardViewModel) {
    val todos by viewModel.todos.collectAsState()
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(64.dp))
        Text("Fókusz", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 24.dp))

        PomodoroTimerCard(viewModel)
        Spacer(Modifier.height(16.dp))

        if (todos.isEmpty()) {
            EmptyStateView(icon = Icons.Rounded.DoneAll, message = "Minden feladat kész!\nIdeje pihenni egyet.")
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(todos, key = { it.id }) { todo ->
                    val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = { if (it == SwipeToDismissBoxValue.EndToStart) { viewModel.deleteTodo(todo); true } else false })
                    SwipeToDismissBox(state = dismissState, enableDismissFromStartToEnd = false, backgroundContent = { SwipeBackground(dismissState) }, content = { PremiumTaskItem(todo, onToggle = { viewModel.toggleTodo(todo) }) })
                }
            }
        }
    }
}

@Composable
fun PomodoroTimerCard(viewModel: DashboardViewModel) {
    val totalTime = 25 * 60
    var timeLeft by remember { mutableStateOf(totalTime) }
    var isRunning by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(targetValue = timeLeft.toFloat() / totalTime.toFloat(), animationSpec = tween(1000, easing = LinearEasing), label = "")

    val primaryColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(isRunning) {
        if (isRunning) {
            while (timeLeft > 0) { delay(1000L); timeLeft-- }
            isRunning = false
            viewModel.triggerConfettiManually()
        }
    }

    val minutes = (timeLeft / 60).toString().padStart(2, '0')
    val seconds = (timeLeft % 60).toString().padStart(2, '0')

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        PremiumCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                    Canvas(modifier = Modifier.size(160.dp)) { drawArc(color = Color.Gray.copy(0.2f), startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)) }
                    Canvas(modifier = Modifier.size(160.dp)) { drawArc(color = primaryColor, startAngle = -90f, sweepAngle = 360f * animatedProgress, useCenter = false, style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)) }
                    Text("$minutes:$seconds", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconButton(onClick = { timeLeft = totalTime; isRunning = false }, modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).size(48.dp)) { Icon(Icons.Rounded.Refresh, null, tint = MaterialTheme.colorScheme.onSurface) }
                    IconButton(onClick = { isRunning = !isRunning }, modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).size(64.dp)) { Icon(if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp)) }
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(icon: ImageVector, message: String) {
    Column(modifier = Modifier.fillMaxSize().padding(bottom = 100.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(0.1f), CircleShape).padding(32.dp)) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary.copy(0.8f), modifier = Modifier.size(80.dp)) }
        Spacer(Modifier.height(24.dp))
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(0.5f), textAlign = TextAlign.Center, lineHeight = 24.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(viewModel: DashboardViewModel) {
    val expenses by viewModel.expenses.collectAsState()
    val totalExpense by viewModel.totalExpense.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(64.dp))
        Text("Pénzügyek", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 24.dp))

        if (expenses.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp).padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                AnimatedDonutChart(expenses)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.background(MaterialTheme.colorScheme.surface, CircleShape).padding(32.dp)) {
                    Text("Kiadások", color = MaterialTheme.colorScheme.onSurface.copy(0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${totalExpense}Ft", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }

        if (expenses.isEmpty()) {
            EmptyStateView(icon = Icons.Rounded.Savings, message = "Még nem költöttél semmit.\nCsak így tovább!")
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(expenses, key = { it.id }) { expense ->
                    val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = { if (it == SwipeToDismissBoxValue.EndToStart) { viewModel.deleteExpense(expense); true } else false })
                    SwipeToDismissBox(state = dismissState, enableDismissFromStartToEnd = false, backgroundContent = { SwipeBackground(dismissState) }, content = { PremiumExpenseItem(expense) })
                }
            }
        }
    }
}

@Composable
fun AnimatedDonutChart(expenses: List<Expense>) {
    val total = expenses.sumOf { it.amount }.toFloat()
    val animatedProgress = remember { Animatable(0f) }
    val premiumPalette = listOf(Color(0xFFD4AF37), Color(0xFFB76E79), Color(0xFFC0C0C0), Color(0xFFCD7F32), Color(0xFFF3E5AB), Color(0xFF8C7853))

    LaunchedEffect(expenses) {
        animatedProgress.snapTo(0f)
        animatedProgress.animateTo(1f, animationSpec = tween(1200, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = Modifier.size(190.dp)) {
        var startAngle = -90f
        expenses.forEach { expense ->
            val sweepAngle = (expense.amount / total) * 360f * animatedProgress.value
            val color = premiumPalette[abs(expense.title.hashCode()) % premiumPalette.size]
            drawArc(color = color, startAngle = startAngle + 2f, sweepAngle = sweepAngle - 4f, useCenter = false, style = Stroke(width = 40.dp.toPx(), cap = StrokeCap.Round))
            startAngle += sweepAngle
        }
    }
}

@Composable
fun GoalsScreen(viewModel: DashboardViewModel) {
    val waterGoal by viewModel.waterGoal.collectAsState()
    val readingGoal by viewModel.readingGoal.collectAsState()
    val exerciseGoal by viewModel.exerciseGoal.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(64.dp))
        Text("Rutin", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(modifier = Modifier.height(24.dp))
        val waterColor = Color(0xFF4DD0E1); val readColor = MaterialTheme.colorScheme.primary; val gymColor = Color(0xFFEF5350)

        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item { PremiumGoalCard("Hidratálás", waterGoal, 2000f, "ml", Icons.Rounded.WaterDrop, waterColor) { viewModel.addWater(250f) } }
            item { PremiumGoalCard("Fókusz", readingGoal, 30f, "perc", Icons.Rounded.MenuBook, readColor) { viewModel.addReadingTime(10f) } }
            item { PremiumGoalCard("Mozgás", exerciseGoal, 60f, "perc", Icons.Rounded.FitnessCenter, gymColor) { viewModel.addExerciseTime(15f) } }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: DashboardViewModel) {
    val currentTheme by viewModel.themeMode.collectAsState()
    val notifsEnabled by viewModel.notificationsEnabled.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(64.dp))
        Text("Beállítások", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            item {
                SettingsSectionTitle("MEGJELENÉS")
                PremiumCard {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        PremiumThemeOptionRow("Automatikus", currentTheme == ThemeMode.SYSTEM) { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                        PremiumThemeOptionRow("Világos", currentTheme == ThemeMode.LIGHT) { viewModel.setThemeMode(ThemeMode.LIGHT) }
                        PremiumThemeOptionRow("Sötét (OLED)", currentTheme == ThemeMode.DARK) { viewModel.setThemeMode(ThemeMode.DARK) }
                    }
                }
            }
            item {
                SettingsSectionTitle("ÉRTESÍTÉSEK")
                PremiumCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(0.1f), CircleShape).padding(8.dp)) { Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.primary) }
                        Spacer(Modifier.width(16.dp))
                        Text("Intelligens Emlékeztetők", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Switch(checked = notifsEnabled, onCheckedChange = { viewModel.toggleNotifications() }, colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = MaterialTheme.colorScheme.primary))
                    }
                }
            }
            item {
                SettingsSectionTitle("ADATKEZELÉS")
                PremiumCard {
                    Row(modifier = Modifier.fillMaxWidth().clickable { showDeleteDialog = true }.padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.background(MaterialTheme.colorScheme.error.copy(0.1f), CircleShape).padding(8.dp)) { Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error) }
                        Spacer(Modifier.width(16.dp))
                        Text("Minden adat azonnali törlése", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Biztosan törlöd?") },
            text = { Text("Minden feladat, kiadás és napi cél véglegesen törlődik.") },
            confirmButton = { Button(onClick = { viewModel.clearAllData(); showDeleteDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White)) { Text("Törlés") } },
            dismissButton = { OutlinedButton(onClick = { showDeleteDialog = false }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Mégse") } },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun SettingsSectionTitle(title: String) { Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp), letterSpacing = 2.sp, fontWeight = FontWeight.Bold) }

@Composable
fun PremiumThemeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if(selected) FontWeight.Bold else FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        RadioButton(selected = selected, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary))
    }
}

@Composable
fun PremiumCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeBackground(dismissState: SwipeToDismissBoxState) {
    val color by animateColorAsState(if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.error else Color.Transparent, label = "")
    Box(modifier = Modifier.fillMaxSize().padding(vertical = 4.dp).clip(RoundedCornerShape(28.dp)).background(color).padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) { Icon(Icons.Rounded.Delete, null, tint = Color.White, modifier = Modifier.scale(if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) 1.2f else 1f)) }
}

@Composable
fun PremiumWeatherWidget(weather: WeatherResponse, isDarkThemeActive: Boolean) {
    val condition = weather.weather.firstOrNull()?.main?.lowercase(Locale.getDefault()) ?: "clear"
    val gradient = if (isDarkThemeActive) Brush.linearGradient(listOf(Color(0xFF1E1E24), Color(0xFF0A0A0C))) else { val isDay = weather.weather.firstOrNull()?.icon?.contains("d") == true; if (isDay) Brush.linearGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0288D1))) else Brush.linearGradient(listOf(Color(0xFF283593), Color(0xFF000000))) }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
        Box(Modifier.background(gradient)) {
            LiveWeatherAnimation(condition)
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(weather.name, style = MaterialTheme.typography.titleLarge, color = Color.White.copy(0.7f), fontWeight = FontWeight.Medium)
                        Text("${weather.main.temp.toInt()}°", fontSize = 64.sp, color = if(isDarkThemeActive) PremiumGold else Color.White, fontWeight = FontWeight.Black)
                    }
                    val iconCode = weather.weather.firstOrNull()?.icon ?: "01d"
                    AsyncImage(model = "https://openweathermap.org/img/wn/${iconCode}@4x.png", contentDescription = null, modifier = Modifier.size(100.dp))
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PremiumWeatherDetail(Icons.Rounded.WaterDrop, "${weather.main.humidity}%")
                    PremiumWeatherDetail(Icons.Rounded.Air, "${weather.wind.speed}m/s")
                }
            }
        }
    }
}

@Composable
fun LiveWeatherAnimation(condition: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "")
    val phase by infiniteTransition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "")

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (condition.contains("rain") || condition.contains("drizzle")) {
            for (i in 0..25) {
                val x = (i * 123f) % w
                val y = ((phase * h * 2) + (i * 77f)) % h
                drawLine(Color.White.copy(0.4f), start = Offset(x, y), end = Offset(x + 5f, y + 20f), strokeWidth = 3f, cap = StrokeCap.Round)
            }
        } else if (condition.contains("cloud")) {
            for(i in 0..3) {
                val x = ((phase * w * 1.5f) + (i * 150f)) % (w + 200f) - 100f
                val y = (i * 40f) % (h / 2) + 20f
                drawCircle(Color.White.copy(0.15f), radius = 30f + (i*10), center = Offset(x, y))
                drawCircle(Color.White.copy(0.15f), radius = 40f + (i*5), center = Offset(x + 30f, y - 10f))
            }
        }
    }
}

@Composable
fun PremiumWeatherDetail(icon: ImageVector, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color.White.copy(0.1f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Icon(icon, null, tint = Color.White.copy(0.9f), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
        Text(value, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
    }
}

@Composable
fun PremiumGoalCard(title: String, current: Float, max: Float, unit: String, icon: ImageVector, defaultColor: Color, onAdd: () -> Unit) {
    val progress = (current / max).coerceIn(0f, 1f)
    val isCompleted = progress >= 1f
    val activeColor by animateColorAsState(if (isCompleted) Color(0xFF66BB6A) else defaultColor, tween(500), label = "")
    val animatedProgress by animateFloatAsState(targetValue = progress, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy), label = "")
    val scalePulse by animateFloatAsState(targetValue = if (isCompleted) 1.02f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "")

    PremiumCard(modifier = Modifier.scale(scalePulse)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.background(activeColor.copy(0.1f), CircleShape).padding(16.dp)) { Icon(if (isCompleted) Icons.Rounded.Check else icon, null, tint = activeColor, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (isCompleted) "Tökéletes! 🎉" else "${current.toInt()} / ${max.toInt()} $unit", color = if(isCompleted) activeColor else MaterialTheme.colorScheme.onSurface.copy(0.5f))
                }
                if (!isCompleted) { IconButton(onClick = onAdd, modifier = Modifier.background(activeColor.copy(0.1f), CircleShape).size(40.dp)) { Icon(Icons.Rounded.Add, null, tint = activeColor) } }
            }
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(progress = { animatedProgress }, modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), color = activeColor, trackColor = MaterialTheme.colorScheme.onSurface.copy(0.05f))
        }
    }
}

@Composable
fun PremiumTaskItem(todo: Todo, onToggle: () -> Unit) {
    PremiumCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = todo.isCompleted, onCheckedChange = { onToggle() }, colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary, checkmarkColor = MaterialTheme.colorScheme.onPrimary))
            Spacer(Modifier.width(8.dp))
            Text(todo.title, modifier = Modifier.weight(1f), style = if(todo.isCompleted) MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurface.copy(0.3f)) else MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface))
        }
    }
}

@Composable
fun PremiumExpenseItem(expense: Expense) {
    val premiumPalette = listOf(Color(0xFFD4AF37), Color(0xFFB76E79), Color(0xFFC0C0C0), Color(0xFFCD7F32), Color(0xFFF3E5AB), Color(0xFF8C7853))
    val color = premiumPalette[abs(expense.title.hashCode()) % premiumPalette.size]
    PremiumCard {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.background(color.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(10.dp)) { Icon(Icons.Rounded.AttachMoney, null, tint = color) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(expense.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("- ${expense.amount} Ft", color = color, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PremiumNewsCard(art: Article, onClick: () -> Unit) {
    PremiumCard(modifier = Modifier.clickable { onClick() }) {
        Row(Modifier.height(110.dp)) {
            AsyncImage(model = art.urlToImage ?: "https://via.placeholder.com/150", contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.width(110.dp).fillMaxHeight().clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)))
            Column(Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(art.title, maxLines = 2, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(art.source.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ModernSearchBar(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit, onGpsClick: () -> Unit) {
    val kb = LocalSoftwareKeyboardController.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(value = query, onValueChange = onQueryChange, modifier = Modifier.weight(1f).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.1f), CircleShape), placeholder = { Text("Keresés...") }, leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onSearch(); kb?.hide() }), colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface))
        Spacer(Modifier.width(12.dp))
        IconButton(onClick = onGpsClick, modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).size(50.dp)) { Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.onPrimary) }
    }
}

@Composable
fun ModernForecastRow(forecast: ForecastResponse) {
    Column {
        Text("Előrejelzés", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 12.dp, start = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(forecast.list.take(12)) { item ->
                PremiumCard(modifier = Modifier.width(85.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                        Text(formatForecastTime(item.dt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(model = "https://openweathermap.org/img/wn/${item.weather.firstOrNull()?.icon ?: "01d"}@2x.png", contentDescription = null, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("${item.main.temp.toInt()}°", fontWeight = FontWeight.Black, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun CryptoTicker(cryptos: List<CryptoResponse>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(cryptos) { coin ->
            PremiumCard(modifier = Modifier.width(130.dp)) {
                Column(Modifier.padding(16.dp)) {
                    AsyncImage(model = coin.image, contentDescription = null, modifier = Modifier.size(32.dp)); Spacer(Modifier.height(12.dp))
                    Text(coin.symbol.uppercase(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("${coin.current_price.toInt()} Ft", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                }
            }
        }
    }
}

@Composable
fun ModernNewsSelector(isHun: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.1f), CircleShape)) {
        Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if(!isHun) MaterialTheme.colorScheme.primary else Color.Transparent).clickable { if(isHun) onToggle() }, Alignment.Center) {
            Text("Külföld", color = if(!isHun) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(0.6f), fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if(isHun) MaterialTheme.colorScheme.primary else Color.Transparent).clickable { if(!isHun) onToggle() }, Alignment.Center) {
            Text("Belföld", color = if(isHun) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(0.6f), fontWeight = FontWeight.Bold)
        }
    }
}

fun formatForecastTime(dt: Long): String = SimpleDateFormat("E HH:mm", Locale("hu", "HU")).format(Date(dt * 1000)).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }