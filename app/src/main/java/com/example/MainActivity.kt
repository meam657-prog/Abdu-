package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ReviewRepository
import com.example.data.attemptAutoSignIn
import com.example.data.configureAppCheck
import com.example.data.model.AnalysisUiState
import com.example.data.model.ReviewsUiState
import com.example.data.model.ScanSource
import com.example.data.model.buildProductKey
import com.example.data.signOutUser
import com.example.ui.ProductOriginViewModel
import com.example.ui.ReviewsViewModel
import com.example.ui.components.AnalysisErrorDialog
import com.example.ui.components.AnalysisProgressDialog
import com.example.ui.components.FloatingGlassNavDock
import com.example.ui.components.GlassAmbientBackground
import com.example.ui.components.GlassNavItem
import com.example.ui.components.ManualBarcodeBottomSheet
import com.example.ui.screens.BarcodeScannerScreen
import com.example.ui.screens.DonationScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ReviewsScreen
import com.example.ui.theme.ProductOriginTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_HOME = "home"
const val ROUTE_HISTORY = "history"
const val ROUTE_SCANNER = "scanner"
const val ROUTE_REVIEWS = "reviews"
const val ROUTE_DONATE = "donate"
const val ROUTE_GUIDE = "guide"
const val ROUTE_DETAIL = "detail"

private val GlassDockDestinations = listOf(
    GlassNavItem(ROUTE_HOME, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    GlassNavItem(ROUTE_HISTORY, "السجل", Icons.Filled.History, Icons.Outlined.History),
    GlassNavItem(ROUTE_SCANNER, "المسح", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner, isHero = true),
    GlassNavItem(ROUTE_REVIEWS, "المراجعات", Icons.Filled.RateReview, Icons.Outlined.RateReview),
    GlassNavItem(ROUTE_DONATE, "الدعم", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModel, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            ProductOriginTheme {
                ProductOriginApp()
            }
        }
    }
}

@Composable
fun ProductOriginApp(
    viewModel: ProductOriginViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { },
            scope = scope
        )
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val selectedProduct by viewModel.selectedProduct.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showManualSheet by remember { mutableStateOf(false) }
    var lastRetryAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val navigateToDetail = {
        navController.navigate(ROUTE_DETAIL) {
            launchSingleTop = true
        }
    }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val action = {
                viewModel.inspectImageUri(uri) {
                    navigateToDetail()
                }
            }
            lastRetryAction = action
            action()
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    if (showManualSheet) {
        ManualBarcodeBottomSheet(
            onDismiss = { showManualSheet = false },
            onSubmitBarcode = { code ->
                showManualSheet = false
                val action = {
                    viewModel.inspectBarcode(code, source = ScanSource.MANUAL_BARCODE) {
                        navigateToDetail()
                    }
                }
                lastRetryAction = action
                action()
            }
        )
    }

    when (val state = analysisState) {
        is AnalysisUiState.Loading -> {
            AnalysisProgressDialog(
                message = state.statusMessage,
                barcodePreview = state.barcodePreview,
                onCancel = { viewModel.clearAnalysis() }
            )
        }
        is AnalysisUiState.Error -> {
            AnalysisErrorDialog(
                message = state.message,
                barcodePreview = state.barcodePreview,
                onDismiss = { viewModel.clearAnalysis() },
                onRetry = lastRetryAction?.let { retry ->
                    {
                        viewModel.clearAnalysis()
                        retry()
                    }
                }
            )
        }
        else -> Unit
    }

    val uid = currentUser?.uid
    val showChrome = currentRoute != ROUTE_SCANNER

    // Scope Firestore ReviewsViewModel tightly to authenticated UID via key(uid)
    val reviewsHolder: ReviewsViewModel? = if (!uid.isNullOrBlank()) {
        key(uid) {
            val factory = remember(uid, context) {
                viewModelFactory {
                    initializer {
                        ReviewsViewModel(ReviewRepository(context.applicationContext))
                    }
                }
            }
            viewModel<ReviewsViewModel>(key = "reviews_$uid", factory = factory)
        }
    } else null

    val reviewsState = reviewsHolder?.allReviewsState?.collectAsStateWithLifecycle()?.value
        ?: ReviewsUiState.Loading
    val isSubmittingReview = reviewsHolder?.isSubmitting?.collectAsStateWithLifecycle()?.value
        ?: false
    val reviewActionMsg = reviewsHolder?.actionMessage?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(reviewActionMsg) {
        if (!reviewActionMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(reviewActionMsg)
            reviewsHolder?.clearMessage()
        }
    }

    GlassAmbientBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = if (currentRoute == ROUTE_SCANNER) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    WindowInsets.safeDrawing
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showChrome && useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            ) {
                                GlassDockDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag("nav_rail_${dest.route}")
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    recentHistory = allHistory,
                                    onOpenScanner = { navigateTopLevel(ROUTE_SCANNER) },
                                    onPickImage = launchPhotoPicker,
                                    onOpenManualBarcode = { showManualSheet = true },
                                    onSearchSubmit = { query ->
                                        val action = {
                                            viewModel.inspectQuery(query) {
                                                navigateToDetail()
                                            }
                                        }
                                        lastRetryAction = action
                                        action()
                                    },
                                    onOpenHistory = { navigateTopLevel(ROUTE_HISTORY) },
                                    onOpenGuide = { navigateTopLevel(ROUTE_GUIDE) },
                                    onOpenProduct = { product ->
                                        viewModel.openProductDetail(product)
                                        navigateToDetail()
                                    },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) }
                                )
                            }

                            composable(ROUTE_SCANNER) {
                                BarcodeScannerScreen(
                                    isBusy = analysisState is AnalysisUiState.Loading,
                                    onBack = { navigateTopLevel(ROUTE_HOME) },
                                    onBarcodeScanned = { rawCode, formatLabel ->
                                        val action = {
                                            viewModel.inspectBarcode(
                                                rawCode = rawCode,
                                                detectedFormat = formatLabel,
                                                source = ScanSource.CAMERA_BARCODE
                                            ) {
                                                viewModel.clearAnalysis()
                                                navigateToDetail()
                                            }
                                        }
                                        lastRetryAction = action
                                        action()
                                    },
                                    onCaptureBitmap = { bitmap ->
                                        val action = {
                                            viewModel.inspectBitmap(bitmap) {
                                                viewModel.clearAnalysis()
                                                navigateToDetail()
                                            }
                                        }
                                        lastRetryAction = action
                                        action()
                                    },
                                    onPickImage = launchPhotoPicker,
                                    onOpenManualBarcode = { showManualSheet = true }
                                )
                            }

                            composable(ROUTE_HISTORY) {
                                HistoryScreen(
                                    items = filteredHistory,
                                    totalCount = allHistory.size,
                                    selectedFilter = historyFilter,
                                    searchQuery = historySearch,
                                    onFilterSelected = { viewModel.setHistoryFilter(it) },
                                    onSearchChanged = { viewModel.setHistorySearch(it) },
                                    onItemClick = { product ->
                                        viewModel.openProductDetail(product)
                                        navigateToDetail()
                                    },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onDeleteItem = { viewModel.deleteRecord(it) },
                                    onClearAll = { viewModel.clearAllHistory() },
                                    onOpenScanner = { navigateTopLevel(ROUTE_SCANNER) }
                                )
                            }

                            composable(ROUTE_REVIEWS) {
                                ReviewsScreen(
                                    isSignedIn = !uid.isNullOrBlank(),
                                    currentUserId = uid,
                                    reviewsState = reviewsState,
                                    isSubmitting = isSubmittingReview,
                                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope) {
                                            currentUser = null
                                        }
                                    },
                                    onCreateReview = { pKey, pName, brand, barcode, rating, verdict, comment, onDone ->
                                        reviewsHolder?.submitReview(
                                            productKey = pKey,
                                            productName = pName,
                                            brand = brand,
                                            barcode = barcode,
                                            rating = rating,
                                            verdict = verdict,
                                            comment = comment,
                                            onSuccess = onDone
                                        )
                                    },
                                    onUpdateReview = { rId, rating, verdict, comment, onDone ->
                                        reviewsHolder?.updateReview(
                                            reviewId = rId,
                                            rating = rating,
                                            verdict = verdict,
                                            comment = comment,
                                            onSuccess = onDone
                                        )
                                    },
                                    onDeleteReview = { rId ->
                                        reviewsHolder?.deleteReview(rId)
                                    }
                                )
                            }

                            composable(ROUTE_DONATE) {
                                DonationScreen()
                            }

                            composable(ROUTE_GUIDE) {
                                GuideScreen()
                            }

                            composable(ROUTE_DETAIL) {
                                val product = selectedProduct
                                if (product != null) {
                                    val productKey = buildProductKey(product.barcode, product.productName)
                                    val matchingReviews = (reviewsState as? ReviewsUiState.Success)
                                        ?.reviews
                                        ?.filter { it.productKey == productKey }
                                        .orEmpty()

                                    ProductDetailScreen(
                                        product = product,
                                        isSignedIn = !uid.isNullOrBlank(),
                                        currentUserId = uid,
                                        productReviews = matchingReviews,
                                        isSubmittingReview = isSubmittingReview,
                                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                                        onSubmitReview = { pKey, pName, brand, barcode, rating, verdict, comment, onDone ->
                                            reviewsHolder?.submitReview(
                                                productKey = pKey,
                                                productName = pName,
                                                brand = brand,
                                                barcode = barcode,
                                                rating = rating,
                                                verdict = verdict,
                                                comment = comment,
                                                onSuccess = onDone
                                            )
                                        },
                                        onDeleteReview = { rId ->
                                            reviewsHolder?.deleteReview(rId)
                                        },
                                        onBack = { navController.popBackStack() },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onScanAnother = {
                                            navController.popBackStack()
                                            navigateTopLevel(ROUTE_SCANNER)
                                        }
                                    )
                                } else {
                                    navController.popBackStack()
                                }
                            }
                        }
                    }

                    // Innovative Floating Glass Pill Bottom Navigation Dock
                    if (showChrome && !useRail) {
                        FloatingGlassNavDock(
                            items = GlassDockDestinations,
                            currentRoute = currentRoute,
                            onSelect = navigateTopLevel,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
