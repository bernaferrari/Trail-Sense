package com.kylecorry.trail_sense.shared.map_layers.ui.layers.geojson.features

import kotlin.concurrent.Volatile
import com.kylecorry.trail_sense.shared.canvas.MapDrawer
import com.kylecorry.andromeda.core.units.PixelCoordinate
import com.kylecorry.andromeda.geojson.GeoJsonFeature
import com.kylecorry.sol.math.geometry.Rectangle
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.trail_sense.main.errors.SafeMode
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.map_layers.MapLayerBackgroundTask
import com.kylecorry.trail_sense.shared.map_layers.MapViewState
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IMapView
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IMapViewProjection
import kotlinx.coroutines.CancellationException

abstract class FeatureRenderer : IGeoJsonFeatureRenderer {

    protected var isInvalid = true
    private var features: List<GeoJsonFeature> = emptyList()
    private var updateListener: (() -> Unit)? = null

    private var backgroundAction: (suspend (viewBounds: Rectangle, bounds: CoordinateBounds, mapProjection: IMapViewProjection, features: List<GeoJsonFeature>) -> Unit)? =
        null
    private val taskRunner = MapLayerBackgroundTask()

    @Volatile
    private var viewState: MapViewState? = null

    override fun setFeatures(features: List<GeoJsonFeature>) {
        this@FeatureRenderer.features = filterFeatures(features)
        invalidate()
        notifyListeners()
    }

    open fun filterFeatures(features: List<GeoJsonFeature>): List<GeoJsonFeature> {
        return features
    }

    override fun setHasUpdateListener(listener: (() -> Unit)?) {
        updateListener = listener
    }

    protected fun setRunInBackgroundWhenChanged(action: (suspend (viewBounds: Rectangle, bounds: CoordinateBounds, mapProjection: IMapViewProjection, features: List<GeoJsonFeature>) -> Unit)?) {
        backgroundAction = action
    }

    abstract fun draw(
        drawer: MapDrawer,
        map: IMapView,
        features: List<GeoJsonFeature>
    )

    override fun draw(drawer: MapDrawer, map: IMapView) {
        // Avoid drawing while in safe mode
        if (SafeMode.isEnabled()) {
            return
        }

        draw(drawer, map, features)
    }

    override fun onViewChanged(state: MapViewState) {
        viewState = state
        requestUpdate(state)
    }

    // A failed feature renderer can be retried without losing the rest of the map.
    @Suppress("TooGenericExceptionCaught")
    private fun requestUpdate(state: MapViewState) {
        if (backgroundAction == null || SafeMode.isEnabled()) {
            return
        }
        taskRunner.scheduleUpdate(
            state.viewBounds,
            state.bounds,
            state.projection,
            isInvalid,
            snapToTiles = false
        ) { viewBounds, bounds, projection ->
            isInvalid = false
            try {
                backgroundAction?.invoke(viewBounds, bounds, projection, features)
                updateListener?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                getAppService<Logger>().warn("MapLayers", "Could not render layer features", e)
                isInvalid = true
            }
        }
    }

    override fun invalidate() {
        isInvalid = true
        viewState?.let { requestUpdate(it) }
    }

    protected fun notifyListeners() {
        updateListener?.invoke()
    }

    override fun onClick(
        drawer: MapDrawer,
        map: IMapView,
        pixel: PixelCoordinate
    ): Boolean {
        // Do nothing by default
        return false
    }
}
