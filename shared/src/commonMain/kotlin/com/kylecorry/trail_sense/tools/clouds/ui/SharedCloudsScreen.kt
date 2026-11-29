@file:Suppress("FunctionNaming")

package com.kylecorry.trail_sense.tools.clouds.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kylecorry.andromeda.bitmaps.PixelImage
import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.dialogs.CoroutineAlerts
import com.kylecorry.trail_sense.shared.dialogs.CoroutinePickers
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.clouds
import com.kylecorry.trail_sense.shared.generated.resources.could_not_read_cloud_photo
import com.kylecorry.trail_sense.shared.generated.resources.could_not_save_cloud_observation
import com.kylecorry.trail_sense.shared.generated.resources.delete
import com.kylecorry.trail_sense.shared.generated.resources.last_duration
import com.kylecorry.trail_sense.shared.images.AppImages
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.navigation.SystemBackHandler
import com.kylecorry.trail_sense.shared.sharing.pickImageFile
import com.kylecorry.trail_sense.shared.text.LocalAppStrings
import com.kylecorry.trail_sense.shared.text.RawTexts
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.time.toLocalDateTime
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import com.kylecorry.trail_sense.shared.views.compose.AppPermission
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenEffects
import com.kylecorry.trail_sense.shared.views.compose.LocalTrailSenseBack
import com.kylecorry.trail_sense.tools.clouds.infrastructure.CloudDetailsText
import com.kylecorry.trail_sense.tools.clouds.infrastructure.CloudPhotoClassifier
import com.kylecorry.trail_sense.tools.clouds.infrastructure.persistence.CloudRepo
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCatalog
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.decodeToImageBitmap

/** The editable cloud observation for the log: manual entries and one pending photo classification at a time. */
internal class CloudObservationDraft(private val persist: suspend (List<CloudGenus?>, Instant) -> Unit) : ViewModel() {
    var isOpen by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var image by mutableStateOf<ImageBitmap?>(null)
        private set
    var selection by mutableStateOf<List<CloudSelection>>(emptyList())
        private set
    var time by mutableStateOf(Clock.System.now())
        private set

    private val classifier = CloudPhotoClassifier()
    private var generation = 0

    fun openManual() {
        generation++
        isOpen = true
        isSaving = false
        isLoading = false
        image = null
        selection = manualSelection()
        time = Clock.System.now()
    }

    suspend fun openPhoto(load: suspend () -> ImageBitmap?): Boolean {
        val currentGeneration = ++generation
        isOpen = true
        isSaving = false
        isLoading = true
        image = null
        selection = emptyList()
        time = Clock.System.now()

        return try {
            val result = withContext(Dispatchers.Default) {
                val source = load() ?: return@withContext null
                val scaled = source.scaleToCloudPhotoSize()
                val pixels = IntArray(CloudPhotoClassifier.IMAGE_SIZE * CloudPhotoClassifier.IMAGE_SIZE)
                scaled.readPixels(
                    pixels,
                    0,
                    0,
                    CloudPhotoClassifier.IMAGE_SIZE,
                    CloudPhotoClassifier.IMAGE_SIZE
                )
                scaled to classifier.classify(
                    PixelImage(CloudPhotoClassifier.IMAGE_SIZE, CloudPhotoClassifier.IMAGE_SIZE, pixels)
                )
            }

            if (currentGeneration != generation) {
                return true
            }
            if (result == null) {
                isLoading = false
                selection = manualSelection()
                return false
            }

            val (scaled, classifications) = result
            val threshold = if (classifications.first().value == null) 0.001f else 0.1f
            image = scaled
            selection = classifications.map {
                CloudSelection(
                    it.value,
                    it.confidence,
                    abs(it.confidence - classifications.first().confidence) <= threshold
                )
            }
            isLoading = false
            true
        } catch (cancellation: CancellationException) {
            if (currentGeneration == generation) {
                isLoading = false
                selection = manualSelection()
            }
            throw cancellation
        } catch (_: Exception) {
            if (currentGeneration != generation) {
                return true
            }
            isLoading = false
            image = null
            selection = manualSelection()
            false
        }
    }

    fun setSelected(genus: CloudGenus?, selected: Boolean) {
        selection = selection.map {
            if (it.genus == genus) it.copy(isSelected = selected) else it
        }
    }

    fun updateTime(value: Instant) {
        time = value
    }

    suspend fun save(): Boolean {
        if (!isOpen || isSaving || isLoading) return false
        val genera = selection.filter { it.isSelected }.map { it.genus }
        if (genera.isEmpty()) return false

        val request = generation
        isSaving = true
        return try {
            persist(genera, time)
            if (request != generation) return false
            close()
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        } finally {
            if (request == generation) isSaving = false
        }
    }

    fun close() {
        generation++
        isOpen = false
        isSaving = false
        isLoading = false
        image = null
        selection = emptyList()
    }

    private fun manualSelection(): List<CloudSelection> {
        return (CloudGenus.entries + listOf(null)).map { CloudSelection(it, null, false) }
    }
}

private fun ImageBitmap.scaleToCloudPhotoSize(): ImageBitmap {
    val scaled = ImageBitmap(CloudPhotoClassifier.IMAGE_SIZE, CloudPhotoClassifier.IMAGE_SIZE)
    val paint = Paint().apply { filterQuality = FilterQuality.High }
    Canvas(scaled).drawImageRect(
        this,
        IntOffset(0, 0),
        IntSize(width, height),
        IntOffset(0, 0),
        IntSize(CloudPhotoClassifier.IMAGE_SIZE, CloudPhotoClassifier.IMAGE_SIZE),
        paint
    )
    return scaled
}

@Composable
private fun CloudDraftEditor(
    draft: CloudObservationDraft,
    modifier: Modifier = Modifier,
    onSaved: () -> Unit = {}
) {
    val host = AppHost.current()
    val strings = LocalAppStrings.current
    val effects = LocalScreenEffects.current
    val scope = rememberCoroutineScope()
    val formatter = remember { FormatService.getInstance() }
    val prefs = remember { getAppService<UserPreferences>() }

    CloudResultsScreen(
        image = draft.image,
        selection = draft.selection,
        title = appString(Res.string.clouds),
        subtitle = formatter.formatDateTime(draft.time, relative = true, abbreviateMonth = true),
        isLoading = draft.isLoading,
        canSave = draft.selection.any { it.isSelected } && !draft.isSaving,
        modifier = modifier,
        onDateClick = {
            scope.launch {
                CoroutinePickers.datetime(
                    host,
                    prefs.use24HourTime,
                    draft.time.toLocalDateTime()
                )?.let { draft.updateTime(it.toInstant(TimeZone.currentSystemDefault())) }
            }
        },
        onSave = {
            scope.launch {
                if (draft.save()) {
                    onSaved()
                } else if (draft.isOpen && !draft.isSaving && draft.selection.any { it.isSelected }) {
                    effects.showMessage(strings.get(Res.string.could_not_save_cloud_observation))
                }
            }
        },
        onSelectionChanged = draft::setSelected
    )
}

@Composable
fun SharedCloudResultsDestination(route: Route.CloudResults, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val effects = LocalScreenEffects.current
    val strings = LocalAppStrings.current
    val appImages = remember { getAppService<AppImages>() }
    val repo = remember { getAppService<CloudRepo>() }
    val draft = viewModel { CloudObservationDraft(repo::addObservations) }

    LaunchedEffect(draft, route.imageUri) {
        val path = route.imageUri
        if (path == null) {
            draft.openManual()
        } else {
            val loaded = draft.openPhoto {
                appImages.load(path, CloudPhotoClassifier.IMAGE_SIZE, CloudPhotoClassifier.IMAGE_SIZE)
            }
            if (!loaded) {
                effects.showMessage(strings.get(Res.string.could_not_read_cloud_photo))
            }
        }
    }

    SystemBackHandler { navigator.navigateUp() }
    CompositionLocalProvider(LocalTrailSenseBack provides { navigator.navigateUp() }) {
        CloudDraftEditor(
            draft = draft,
            modifier = modifier,
            onSaved = { navigator.navigateUp() }
        )
    }
}

@Composable
fun SharedCloudsScreen(route: Route.Clouds, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val host = AppHost.current()
    val effects = LocalScreenEffects.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val formatter = remember { FormatService.getInstance() }
    val prefs = remember { getAppService<UserPreferences>() }
    val appImages = remember { getAppService<AppImages>() }
    val catalog = remember { getAppService<ToolCatalog>() }
    val repo = remember { getAppService<CloudRepo>() }
    val logViewModel = viewModel { CloudViewModel(repo) }
    val draft = viewModel { CloudObservationDraft(repo::addObservations) }
    val clouds by logViewModel.clouds.collectAsStateWithLifecycle()
    val detailsModal = remember(host, strings) { CloudDetailsModal(host, strings) }
    val cloudDetails = remember(strings) { CloudDetailsText(strings) }
    val hasCamera = catalog.isToolAvailable(ToolIds.MIRROR_CAMERA)
    val cloudsTitle = appString(Res.string.clouds)
    val couldNotReadPhoto = strings.get(Res.string.could_not_read_cloud_photo)

    suspend fun reportPhotoReadFailure() {
        currentCoroutineContext().ensureActive()
        if (!draft.isOpen) {
            draft.openManual()
        }
        effects.showMessage(couldNotReadPhoto)
    }

    suspend fun captureObservation() {
        try {
            if (!effects.requestPermission(AppPermission.Camera)) {
                effects.explainPermissionDenied(AppPermission.Camera)
                return
            }
            val path = effects.capturePhoto(
                zeroShutterLag = prefs.camera.useZeroShutterLag
            ) ?: return
            currentCoroutineContext().ensureActive()
            val loaded = draft.openPhoto {
                appImages.load(path, CloudPhotoClassifier.IMAGE_SIZE, CloudPhotoClassifier.IMAGE_SIZE)
            }
            if (!loaded) {
                reportPhotoReadFailure()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            reportPhotoReadFailure()
        }
    }

    LaunchedEffect(logViewModel, route.openScanner) {
        if (route.openScanner && hasCamera && logViewModel.consumeOpenScanner()) {
            captureObservation()
        }
    }

    if (draft.isOpen) {
        SystemBackHandler { draft.close() }
        CompositionLocalProvider(LocalTrailSenseBack provides { draft.close() }) {
            CloudDraftEditor(draft = draft, modifier = modifier)
        }
        return
    }

    CloudScreen(
        subtitle = strings.get(
            Res.string.last_duration,
            formatter.formatDuration(48.hours, short = true)
        ),
        clouds = clouds ?: emptyList(),
        onGuideClick = {
            navigator.navigate(Route.Guide(cloudsTitle, RawTexts.guide_tool_clouds))
        },
        onCameraClick = if (hasCamera) {
            {
                scope.launch { captureObservation() }
            }
        } else {
            null
        },
        onFileClick = {
            scope.launch {
                try {
                    val picked = pickImageFile() ?: return@launch
                    currentCoroutineContext().ensureActive()
                    val loaded = draft.openPhoto { picked.bytes.decodeToImageBitmap() }
                    if (!loaded) {
                        reportPhotoReadFailure()
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    reportPhotoReadFailure()
                }
            }
        },
        onManualClick = draft::openManual,
        onCloudClick = { detailsModal.show(it.value.genus) },
        onCloudImageClick = { logViewModel.selectedCloudImage = it.value.genus },
        onDeleteCloud = { reading ->
            scope.launch {
                val cancelled = CoroutineAlerts.dialog(
                    host,
                    strings.get(Res.string.delete),
                    cloudDetails.getCloudName(reading.value.genus)
                )
                if (!cancelled) {
                    logViewModel.delete(reading)
                }
            }
        },
        selectedCloudImage = logViewModel.selectedCloudImage,
        onDismissCloudImage = { logViewModel.selectedCloudImage = null },
        modifier = modifier,
        loaded = clouds != null
    )
}
