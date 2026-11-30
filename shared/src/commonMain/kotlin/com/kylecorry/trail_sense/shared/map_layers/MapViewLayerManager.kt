package com.kylecorry.trail_sense.shared.map_layers

import com.kylecorry.trail_sense.shared.canvas.MapDrawer
import com.kylecorry.trail_sense.shared.canvas.withLayerOpacity
import com.kylecorry.andromeda.core.units.PixelCoordinate
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IAsyncLayer
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IDraggableLayer
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.ILayer
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IMapView
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.IFeatureClickableLayer
import com.kylecorry.trail_sense.shared.map_layers.ui.layers.OnGeoJsonFeatureClickListener
import com.kylecorry.trail_sense.shared.canvas.getBounds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.time.Instant

class MapViewLayerManager(private val invalidateView: () -> Unit) {

    private var layers = listOf<ILayer>()
    private var onGeoJsonFeatureClickListener: OnGeoJsonFeatureClickListener? = null
    private var dragLayer: IDraggableLayer? = null

    private val viewState = MutableStateFlow<MapViewState?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        scope.launch {
            viewState.filterNotNull().collect { notifyViewChanged(it, layers) }
        }
    }

    val isMagnifierVisible: Boolean
        get() = dragLayer?.isMagnifierVisible == true

    fun setOnGeoJsonFeatureClickListener(listener: OnGeoJsonFeatureClickListener?) {
        onGeoJsonFeatureClickListener = listener
        layers.filter { it is IFeatureClickableLayer }.forEach {
            (it as IFeatureClickableLayer).setOnFeatureClickListener(listener)
        }
    }


    // A failing layer must not prevent other layers from drawing or receiving input.
    @Suppress("TooGenericExceptionCaught")
    private inline fun <T> withLayer(layer: ILayer, action: String, fallback: T, block: () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        getAppService<Logger>().warn(TAG, "Could not $action layer ${layer.layerId}", failure)
        fallback
    }

    fun invalidate() {
        layers.forEach { withLayer(it, "invalidate", Unit) { it.invalidate() } }
    }

    fun setLayers(layers: List<ILayer>) {
        this.layers.filterIsInstance<IAsyncLayer>()
            .forEach { it.setHasUpdateListener(null) }

        this.layers = layers.toList()
        this.layers.filterIsInstance<IAsyncLayer>()
            .forEach { it.setHasUpdateListener { invalidateView() } }
        this.layers.filter { it is IFeatureClickableLayer }
            .forEach {
                (it as IFeatureClickableLayer).setOnFeatureClickListener(
                    onGeoJsonFeatureClickListener
                )
            }

        // Layers added after the view last changed still need to load for it
        viewState.value?.let {
            viewState.value = MapViewState(it.viewBounds, it.bounds, it.projection)
        }
        invalidateView()
    }

    fun getLayers(): List<ILayer> {
        return layers.toList()
    }

    fun start() {
        layers.forEach { withLayer(it, "start", Unit) { it.start() } }
        invalidateView()
    }

    fun stop() {
        layers.forEach { withLayer(it, "stop", Unit) { it.stop() } }
    }


    fun dispose() {
        scope.cancel()
        stop()
        setLayers(emptyList())
    }

    fun drawOverlay(drawer: MapDrawer, map: IMapView) {
        layers.forEach {
            withLayer(it, "draw an overlay for", Unit) {
                drawer.withLayerOpacity(it.opacity) {
                    it.drawOverlay(drawer, map)
                }
            }
        }
    }

    fun draw(drawer: MapDrawer, map: IMapView) {
        publishViewState(drawer, map)
        layers.forEach {
            withLayer(it, "draw", Unit) {
                drawer.withLayerOpacity(it.opacity) {
                    it.draw(drawer, map)
                }
            }
        }
    }

    private fun publishViewState(drawer: MapDrawer, map: IMapView) {
        val projection = map.mapProjection
        val bounds = map.mapBounds
        val current = viewState.value
        if (current != null && current.projection === projection && current.bounds == bounds) {
            return
        }
        viewState.value = MapViewState(drawer.getBounds(45f), bounds, projection)
    }

    private fun notifyViewChanged(state: MapViewState, layers: List<ILayer>) {
        layers.filterIsInstance<IAsyncLayer>().forEach {
            withLayer(it, "update", Unit) { it.onViewChanged(state) }
        }
    }

    fun onClick(drawer: MapDrawer, map: IMapView, pixel: PixelCoordinate) {
        for (layer in layers.asReversed()) {
            if (withLayer(layer, "deliver a click to", false) { layer.onClick(drawer, map, pixel) }) break
        }
    }

    fun onLongPress(drawer: MapDrawer, map: IMapView, pixel: PixelCoordinate): Boolean {
        return layers.reversed().any { it.onLongPress(drawer, map, pixel) }
    }

    fun onDragStart(drawer: MapDrawer, map: IMapView, pixel: PixelCoordinate): Boolean {
        dragLayer = layers.reversed()
            .filterIsInstance<IDraggableLayer>()
            .firstOrNull { it.onDragStart(drawer, map, pixel) }
        return dragLayer != null
    }

    fun onDrag(drawer: MapDrawer, map: IMapView, pixel: PixelCoordinate) {
        dragLayer?.onDrag(drawer, map, pixel)
    }

    fun onDragEnd(drawer: MapDrawer, map: IMapView, pixel: PixelCoordinate) {
        dragLayer?.onDragEnd(drawer, map, pixel)
        dragLayer = null
    }

    fun setTime(time: Instant?) {
        layers.forEach {
            if (it.isTimeDependent) {
                it.setTime(time)
            }
        }
    }

    companion object {
        private const val TAG = "MapViewLayerManager"
    }
}
