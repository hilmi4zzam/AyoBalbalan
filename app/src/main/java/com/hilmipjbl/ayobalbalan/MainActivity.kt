package com.hilmipjbl.ayobalbalan

import androidx.activity.compose.LocalActivityResultRegistryOwner
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.hilmipjbl.ayobalbalan.ui.theme.AyoBalbalanTheme
import kotlinx.coroutines.delay
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AyoBalbalanTheme {
                val baseContext = LocalContext.current
                val baseConfig = LocalConfiguration.current
                val prefs = remember {
                    baseContext.getSharedPreferences("ayobalbalan_prefs", Context.MODE_PRIVATE)
                }

                // Ambil bahasa tersimpan, kalau belum ada ikut bahasa default HP
                var currentLang by rememberSaveable {
                    val saved = prefs.getString("app_lang", null)
                    val initial = saved ?: run {
                        val sys = Locale.getDefault().language
                        if (sys == "in" || sys == "id") "in" else "en"
                    }
                    mutableStateOf(initial)
                }

                // rememberSaveable bikin splash nggak keulang pas HP di-rotate,
                // tapi bakal ke-trigger lagi pas user ganti bahasa
                var showSplash by rememberSaveable { mutableStateOf(true) }

                // Buat Context & Configuration sesuai bahasa yang dipilih
                val localizedConfig = remember(currentLang, baseConfig) {
                    val locale = Locale.forLanguageTag(if (currentLang == "in") "id" else "en")
                    Configuration(baseConfig).apply { setLocale(locale) }
                }
                val localizedContext = remember(currentLang, baseContext) {
                    baseContext.createConfigurationContext(localizedConfig)
                }

                if (showSplash) {
                    SplashScreen(onTimeout = { showSplash = false })
                } else {
                    CompositionLocalProvider(
                        LocalContext provides localizedContext,
                        LocalConfiguration provides localizedConfig,
                        LocalActivityResultRegistryOwner provides this@MainActivity // <-- TAMBAH BARIS INI
                    ) {
                        AyoBalbalanApp(
                            currentLang = currentLang,
                            onLanguageChange = { newLang ->
                                if (newLang != currentLang) {
                                    prefs.edit().putString("app_lang", newLang).apply()
                                    currentLang = newLang
                                    showSplash = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyoBalbalanApp(
    currentLang: String,
    onLanguageChange: (String) -> Unit,
    clubViewModel: ClubViewModel = viewModel()
) {
    val uiState by clubViewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedTeamDetail by remember { mutableStateOf<Team?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Image(
                        painter = painterResource(id = R.drawable.ayobalbalan_logo),
                        contentDescription = "Logo AyoBalbalan",
                        contentScale = ContentScale.Fit,
                        // Otomatis ubah warna logo jadi putih pas Dark Mode (khusus PNG transparan)
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.height(28.dp)
                    )
                },
                actions = {
                    LanguageFlagSwitcher(
                        currentLang = currentLang,
                        onSelectLanguage = onLanguageChange,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.SportsSoccer, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_explore)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_standings)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Casino, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_gacha)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> ExploreScreen(
                    uiState = uiState,
                    leagues = clubViewModel.availableLeagues,
                    onSearchChange = clubViewModel::onSearchQueryChange,
                    onSearchSubmit = clubViewModel::searchTeams,
                    onLeagueSelect = { clubViewModel.selectLeague(it) },
                    onRetry = { clubViewModel.fetchTeamsByLeague(uiState.selectedLeague, forceRefresh = true) },
                    onTeamClick = { team -> selectedTeamDetail = team }
                )
                1 -> StandingsScreen(
                    uiState = uiState,
                    leagues = clubViewModel.availableLeagues,
                    onLeagueSelect = { clubViewModel.selectLeague(it) },
                    onRetry = { clubViewModel.fetchStandingsByLeague(uiState.selectedLeague, forceRefresh = true) }
                )
                else -> PesGachaScreen(
                    uiState = uiState,
                    leagues = clubViewModel.availableLeagues,
                    onLeagueSelect = { clubViewModel.selectLeague(it) },
                    onUpdatePlayerCount = clubViewModel::updatePlayerCount,
                    onSavePlayerPhoto = clubViewModel::savePlayerPhoto,
                    onSpin = clubViewModel::randomizeClubs,
                    onTeamClick = { team -> selectedTeamDetail = team }
                )
            }
        }

        selectedTeamDetail?.let { team ->
            TeamDetailDialog(
                team = team,
                onDismiss = { selectedTeamDetail = null }
            )
        }
    }
}

@Composable
fun LanguageFlagSwitcher(
    currentLang: String,
    onSelectLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Bendera Indonesia (ID)
        FlagCircleButton(
            isSelected = currentLang == "in",
            onClick = { onSelectLanguage("in") }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = Color(0xFFCE1126),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height / 2f)
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(0f, size.height / 2f),
                    size = Size(size.width, size.height / 2f)
                )
            }
        }

        // Bendera Inggris / UK (EN)
        FlagCircleButton(
            isSelected = currentLang == "en",
            onClick = { onSelectLanguage("en") }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Dasar biru tua
                drawRect(color = Color(0xFF012169))
                // Diagonal putih
                drawLine(
                    color = Color.White,
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                    strokeWidth = w * 0.2f
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w, 0f),
                    end = Offset(0f, h),
                    strokeWidth = w * 0.2f
                )
                // Diagonal merah
                drawLine(
                    color = Color(0xFFC8102E),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                    strokeWidth = w * 0.08f
                )
                drawLine(
                    color = Color(0xFFC8102E),
                    start = Offset(w, 0f),
                    end = Offset(0f, h),
                    strokeWidth = w * 0.08f
                )
                // Palang putih tengah
                drawLine(
                    color = Color.White,
                    start = Offset(w / 2f, 0f),
                    end = Offset(w / 2f, h),
                    strokeWidth = w * 0.30f
                )
                drawLine(
                    color = Color.White,
                    start = Offset(0f, h / 2f),
                    end = Offset(w, h / 2f),
                    strokeWidth = h * 0.30f
                )
                // Palang merah tengah
                drawLine(
                    color = Color(0xFFC8102E),
                    start = Offset(w / 2f, 0f),
                    end = Offset(w / 2f, h),
                    strokeWidth = w * 0.16f
                )
                drawLine(
                    color = Color(0xFFC8102E),
                    start = Offset(0f, h / 2f),
                    end = Offset(w, h / 2f),
                    strokeWidth = h * 0.16f
                )
            }
        }
    }
}

@Composable
private fun FlagCircleButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    flagContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .alpha(if (isSelected) 1f else 0.4f)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    ) {
        flagContent()
    }
}

@Composable
fun LeagueFilterRow(
    leagues: List<String>,
    selectedLeague: String,
    isActive: Boolean = true,
    onLeagueSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        items(leagues) { league ->
            val shortName = league
                .removePrefix("English ")
                .removePrefix("Spanish ")
                .removePrefix("Italian ")
                .removePrefix("German ")
                .removePrefix("French ")

            FilterChip(
                selected = isActive && selectedLeague == league,
                onClick = { onLeagueSelect(league) },
                label = { Text(shortName) }
            )
        }
    }
}

@Composable
fun ExploreScreen(
    uiState: ClubUiState,
    leagues: List<String>,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLeagueSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onTeamClick: (Team) -> Unit
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = null)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit()
                }
            )
        )

        LeagueFilterRow(
            leagues = leagues,
            selectedLeague = uiState.selectedLeague,
            isActive = uiState.searchQuery.isBlank(),
            onLeagueSelect = onLeagueSelect,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            uiState.isRateLimited || uiState.errorMessage != null -> {
                val msg = if (uiState.isRateLimited) {
                    stringResource(R.string.error_rate_limit)
                } else {
                    uiState.errorMessage.orEmpty()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.retry_button))
                    }
                }
            }
            uiState.teams.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.empty_club),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 155.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.teams, key = { it.idTeam }) { team ->
                        TeamCard(team = team, onClick = { onTeamClick(team) })
                    }
                }
            }
        }
    }
}

@Composable
fun StandingsScreen(
    uiState: ClubUiState,
    leagues: List<String>,
    onLeagueSelect: (String) -> Unit,
    onRetry: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.standings_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LeagueFilterRow(
            leagues = leagues,
            selectedLeague = uiState.selectedLeague,
            onLeagueSelect = onLeagueSelect,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        when {
            uiState.isStandingsLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            uiState.standingsError != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.standingsError,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.retry_button))
                    }
                }
            }
            uiState.standings.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.standings_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                // Header Tabel Klasemen
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(26.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.col_club),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatHeaderCell(stringResource(R.string.col_mp))
                        StatHeaderCell(stringResource(R.string.col_w))
                        StatHeaderCell(stringResource(R.string.col_d))
                        StatHeaderCell(stringResource(R.string.col_l))
                        StatHeaderCell(stringResource(R.string.col_gd), width = 32.dp)
                        StatHeaderCell(stringResource(R.string.col_pts), width = 34.dp)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(uiState.standings, key = { "${it.rank}_${it.teamName}" }) { row ->
                        StandingItemRow(row = row)
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatHeaderCell(text: String, width: androidx.compose.ui.unit.Dp = 24.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(width),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun StandingItemRow(row: StandingRow) {
    val isTopZone = row.rank <= 4
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isTopZone) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            modifier = Modifier.width(26.dp)
        ) {
            Text(
                text = "${row.rank}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isTopZone) FontWeight.Bold else FontWeight.Medium,
                color = if (isTopZone) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        AsyncImage(
            model = row.logoUrl,
            contentDescription = row.teamName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = row.shortName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        StatValueCell("${row.played}")
        StatValueCell("${row.wins}")
        StatValueCell("${row.draws}")
        StatValueCell("${row.losses}")
        StatValueCell(row.goalDiff, width = 32.dp)
        Text(
            text = "${row.points}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatValueCell(text: String, width: androidx.compose.ui.unit.Dp = 24.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(width),
        textAlign = TextAlign.Center
    )
}

@Composable
fun TeamCard(team: Team, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = team.logoUrl,
                contentDescription = team.strTeam,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(84.dp)
                    .padding(4.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = team.strTeam,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = team.strStadium ?: "-",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (!team.intFormedYear.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.founded_year, team.intFormedYear),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PesGachaScreen(
    uiState: ClubUiState,
    leagues: List<String>,
    onLeagueSelect: (String) -> Unit,
    onUpdatePlayerCount: (Int) -> Unit,
    onSavePlayerPhoto: (Int, Bitmap) -> Unit,
    onSpin: () -> Unit,
    onTeamClick: (Team) -> Unit
) {
    val maxChance = uiState.gachaResults.maxOfOrNull { it.winChance } ?: 0
    val minChance = uiState.gachaResults.minOfOrNull { it.winChance } ?: 0

    var activePhotoSlot by remember { mutableStateOf<Int?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        val slot = activePhotoSlot
        if (bitmap != null && slot != null) {
            onSavePlayerPhoto(slot, bitmap)
        }
        activePhotoSlot = null
    }

    val photoCount = (0 until uiState.playerCount).count { uiState.playerPhotos.containsKey(it) }
    val allPhotosReady = photoCount == uiState.playerCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.gacha_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.gacha_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(leagues) { league ->
                            val shortName = league
                                .removePrefix("English ")
                                .removePrefix("Spanish ")
                                .removePrefix("Italian ")
                                .removePrefix("German ")
                                .removePrefix("French ")

                            FilterChip(
                                selected = uiState.selectedLeague == league,
                                onClick = { onLeagueSelect(league) },
                                label = { Text(shortName) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.player_count_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { onUpdatePlayerCount(-1) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null)
                            }
                            Text(
                                text = "${uiState.playerCount}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            FilledTonalIconButton(
                                onClick = { onUpdatePlayerCount(1) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Section Slot Selfie per Pemain
                    Text(
                        text = stringResource(
                            R.string.selfie_section_label,
                            photoCount,
                            uiState.playerCount
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.playerCount) { index ->
                            val photo = uiState.playerPhotos[index]
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        activePhotoSlot = index
                                        cameraLauncher.launch(null)
                                    }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                        .border(
                                            width = 2.dp,
                                            color = if (photo != null) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.25f)
                                            },
                                            shape = CircleShape
                                        )
                                ) {
                                    if (photo != null) {
                                        Image(
                                            bitmap = photo.asImageBitmap(),
                                            contentDescription = stringResource(
                                                R.string.player_badge,
                                                index + 1
                                            ),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.player_badge, index + 1),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (photo != null) {
                                        stringResource(R.string.selfie_retake_hint)
                                    } else {
                                        stringResource(R.string.selfie_tap_hint)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Tombol Spin pakai secondaryContainer + onSecondaryContainer
                    Button(
                        onClick = onSpin,
                        enabled = !uiState.isLoading && uiState.teams.isNotEmpty() && allPhotosReady,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = if (allPhotosReady) Icons.Default.Casino else Icons.Default.CameraAlt,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (allPhotosReady) {
                                stringResource(R.string.spin_button)
                            } else {
                                stringResource(
                                    R.string.spin_locked_button,
                                    photoCount,
                                    uiState.playerCount
                                )
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (uiState.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        } else if (uiState.gachaResults.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.gacha_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 16.dp)
                )
            }
        } else {
            itemsIndexed(uiState.gachaResults) { index, result ->
                val isFavorite = maxChance > minChance && result.winChance == maxChance
                val isUnderdog = maxChance > minChance && result.winChance == minChance

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTeamClick(result.team) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Foto Selfie Pemain + Badge P1/P2
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = CircleShape
                                        )
                                ) {
                                    if (result.playerPhoto != null) {
                                        Image(
                                            bitmap = result.playerPhoto.asImageBitmap(),
                                            contentDescription = stringResource(
                                                R.string.player_badge,
                                                index + 1
                                            ),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.player_badge, index + 1),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            AsyncImage(
                                model = result.team.logoUrl,
                                contentDescription = result.team.strTeam,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(46.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.team.strTeam,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (result.leagueRank != null && result.leaguePoints != null) {
                                    Text(
                                        text = stringResource(
                                            R.string.rank_points_info,
                                            result.leagueRank,
                                            result.leaguePoints
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = result.team.strStadium ?: result.team.strLeague.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Bar Prediksi Peluang Menang (Full consistent palette)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.win_chance_label, result.winChance),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (isFavorite || isUnderdog) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isFavorite) R.string.badge_favorite else R.string.badge_underdog
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LinearProgressIndicator(
                            progress = { result.winChance / 100f },
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            trackColor = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.gacha_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
fun TeamDetailDialog(team: Team, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close_button))
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = team.logoUrl,
                    contentDescription = team.strTeam,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = team.strTeam,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!team.strFanart1.isNullOrBlank()) {
                    AsyncImage(
                        model = team.strFanart1,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Text(
                    text = "${stringResource(R.string.stadium_label)}: ${team.strStadium ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${stringResource(R.string.location_label)}: ${team.strLocation ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.about_club),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = team.strDescriptionEN ?: stringResource(R.string.no_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val context = LocalContext.current

    // Timer 2,5 detik (2500 milidetik) sebelum pindah ke dashboard
    LaunchedEffect(Unit) {
        delay(2500L)
        onTimeout()
    }

    // Loader khusus biar Coil bisa memutar animasi GIF
    val gifImageLoader = remember {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White), // Putih bersih biar nyatu sama background GIF
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(R.drawable.splash_ayobalbalan)
                .build(),
            imageLoader = gifImageLoader,
            contentDescription = "Splash Screen AyoBalbalan",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(260.dp)
        )
    }
}