package com.neki.android.feature.map.impl

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.neki.android.core.analytics.event.MapAnalyticsEvent
import com.neki.android.core.analytics.logger.AnalyticsLogger
import com.neki.android.core.common.permission.LocationPermissionManager
import com.neki.android.core.dataapi.repository.MapRepository
import com.neki.android.core.dataapi.repository.PendingUpdate
import com.neki.android.core.dataapi.repository.committedBoolean
import com.neki.android.core.dataapi.repository.OptimisticUpdateScheduler
import com.neki.android.core.dataapi.repository.UpdateKind
import com.neki.android.core.model.Brand
import com.neki.android.core.model.PhotoBooth
import com.neki.android.core.model.SearchCompletionType
import com.neki.android.core.ui.MviIntentStore
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.map.impl.const.DirectionApp
import com.neki.android.feature.map.impl.const.MapConst
import com.neki.android.feature.map.impl.search.SearchMapIntent
import com.neki.android.feature.map.impl.search.SearchMapState
import com.neki.android.feature.map.impl.util.LocationHelper
import com.neki.android.feature.map.impl.util.calculateDistance
import com.neki.android.feature.map.impl.util.getSecondDepthRegionName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import timber.log.Timber

@Suppress("LargeClass")
@HiltViewModel
class MapViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mapRepository: MapRepository,
    private val analyticsLogger: AnalyticsLogger,
    private val optimisticUpdateScheduler: OptimisticUpdateScheduler,
) : ViewModel() {

    private var lastSearchCenter: LocLatLng? = null
    private var initialDataJob: Job? = null
    private var mapSearchJob: Job? = null
    private var searchResultJob: Job? = null
    private var polygonMarkerIds = emptySet<String>()

    private val initialLocationRequest = if (LocationPermissionManager.isGrantedLocationPermission(context)) {
        viewModelScope.async { LocationHelper.getCurrentLocation(context) }
    } else {
        null
    }

    val store: MviIntentStore<MapState, MapIntent, MapEffect> = mviIntentStore(
        initialState = MapState(),
        onIntent = ::onIntent,
    )

    init {
        store.onIntent(MapIntent.EnterMapScreen)
    }

    fun logMapView() {
        analyticsLogger.log(MapAnalyticsEvent.MapView)
    }

    private fun logSearchView(state: MapState) {
        if (state.search == null) analyticsLogger.log(MapAnalyticsEvent.MapSearchView)
    }

    private fun onIntent(
        intent: MapIntent,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        when (intent) {
            MapIntent.ClickSearch -> {
                logSearchView(state)
                val location = state.currentLocLatLng.takeIf { LocationPermissionManager.isGrantedLocationPermission(context) }
                postSideEffect(
                    MapEffect.NavigateToSearch(
                        initialQuery = state.search?.keyword.orEmpty(),
                        latitude = location?.latitude,
                        longitude = location?.longitude,
                    ),
                )
            }
            is MapIntent.SelectSearchKeyword -> loadSearchPhotoBooths(intent, state, reduce, postSideEffect)
            is MapIntent.SearchAction -> handleSearchAction(intent.action, state, reduce, postSideEffect)
            MapIntent.EnterMapScreen -> fetchInitialData(reduce)
            is MapIntent.GrantedLocationPermission -> requestCurrentLocation(
                reduce = reduce,
                postSideEffect = postSideEffect,
                moveToCurrentLocation = intent.moveToCurrentLocation,
            )
            is MapIntent.LoadPhotoBoothsByBounds -> {
                loadPhotoBoothsByPolygon(intent.mapBounds, state, reduce, postSideEffect)
            }
            MapIntent.ClickCurrentLocationIcon -> handleClickCurrentLocation(state, reduce, postSideEffect)

            MapIntent.GestureOnMap -> reduce { copy(isCameraOnCurrentLocation = false, isVisibleRefreshButton = search == null) }
            is MapIntent.ClickRefreshButton -> {
                analyticsLogger.log(
                    MapAnalyticsEvent.MapReSearch(
                        hasFilter = state.brands.any { it.isChecked },
                        regionChanged = isRegionChanged(intent.center, intent.zoomLevel),
                    ),
                )
                lastSearchCenter = intent.center
                reduce { copy(isVisibleRefreshButton = false) }
                loadPhotoBoothsByPolygon(intent.mapBounds, state, reduce, postSideEffect, intent.center)
            }
            is MapIntent.UpdateCurrentLocation -> handleUpdateCurrentLocation(intent.locLatLng, reduce)
            MapIntent.ClickToMapChip -> reduce { copy(dragLevel = DragLevel.FIRST) }
            is MapIntent.ClickVerticalBrand -> handleClickBrand(intent.brand, state, reduce)
            is MapIntent.ClickPhotoBoothListItem -> handleClickPhotoBoothListItem(intent.photoBooth, reduce, postSideEffect)
            MapIntent.ClickClosePhotoBoothCard -> reduce {
                copy(
                    dragLevel = DragLevel.SECOND,
                    mapMarkers = mapMarkers
                        .filter { polygonMarkerIds.contains(it.id) }
                        .map { it.copy(isFocused = false) }
                        .toImmutableList(),
                    favoritePhotoBooths = favoritePhotoBooths
                        .map { it.copy(isFocused = false) }
                        .toImmutableList(),
                )
            }

            MapIntent.OpenDirectionBottomSheet -> reduce { copy(isShowDirectionBottomSheet = true) }
            MapIntent.CloseDirectionBottomSheet -> reduce { copy(isShowDirectionBottomSheet = false) }
            is MapIntent.ClickDirectionItem -> handleClickDirectionItem(state, intent.app, reduce, postSideEffect)
            is MapIntent.ChangeDragLevel -> handleChangeDragLevel(intent.dragLevel, reduce)
            is MapIntent.ClickPhotoBoothMarker -> handleClickPhotoBoothMarker(intent.locLatLng, state, reduce, postSideEffect)
            is MapIntent.ClickClusterMarker -> postSideEffect(MapEffect.ZoomToClusterBounds(intent.southWest, intent.northEast))
            is MapIntent.ClickPhotoBoothCard -> handleClickPhotoBoothCard(intent.locLatLng, postSideEffect)
            MapIntent.ClickDirectionIcon -> {
                postSideEffect(
                    if (LocationPermissionManager.isGrantedLocationPermission(context)) {
                        MapEffect.OpenDirectionBottomSheet
                    } else {
                        MapEffect.LaunchLocationPermission()
                    },
                )
            }

            MapIntent.MapLoaded -> handleMapLoaded(state, reduce, postSideEffect)
            MapIntent.ShowLocationPermissionDialog -> reduce { copy(isShowLocationPermissionDialog = true) }
            MapIntent.DismissLocationPermissionDialog -> reduce { copy(isShowLocationPermissionDialog = false) }
            MapIntent.ConfirmLocationPermissionDialog -> {
                reduce { copy(isShowLocationPermissionDialog = false) }
                postSideEffect(MapEffect.NavigateToAppSettings)
            }
            MapIntent.ClickEditBrandOrder -> {
                postSideEffect(MapEffect.NavigateToPhotoBoothOrderChange)
            }
            is MapIntent.UpdateBrandOrder -> reduce { copy(brands = intent.orderedBrands.toImmutableList()) }
            is MapIntent.ClickPhotoBoothFavorite -> updateFavorite(intent.photoBooth, reduce, postSideEffect)
            is MapIntent.RevertFavoritePhotoBooth -> {
                toggleFavorite(intent.photoBooth, intent.photoBooth.favorite, reduce)
            }
            MapIntent.ClickShowFavoriteIcon -> {
                val newShowFavorite = !state.showFavoritePhotoBooth
                if (newShowFavorite) {
                    analyticsLogger.log(MapAnalyticsEvent.FavoriteBoothFilterOn(favoriteBoothCount = state.favoritePhotoBooths.size))
                } else {
                    analyticsLogger.log(MapAnalyticsEvent.FavoriteBoothFilterOff)
                }
                reduce {
                    copy(
                        showFavoritePhotoBooth = newShowFavorite,
                        favoritePhotoBooths = favoritePhotoBooths.map { it.copy(isFocused = false) }.toImmutableList(),
                    )
                }
            }
            is MapIntent.SelectTab -> {
                if (intent.tab == state.selectedTab) return@onIntent
                if (intent.tab == MapTab.FAVORITE) {
                    analyticsLogger.log(MapAnalyticsEvent.FavoriteBoothView(favoriteBoothCount = state.favoritePhotoBooths.size))
                }
                reduce {
                    val updatedArea = areaPhotoBooths.map { it.copy(isCheckedBrand = true) }.toImmutableList()
                    val updatedFavorite = favoritePhotoBooths.map { it.copy(isCheckedBrand = true) }.toImmutableList()
                    copy(
                        selectedTab = intent.tab,
                        brands = brands.map { it.copy(isChecked = false) }.toImmutableList(),
                        mapMarkers = mapMarkers.map { it.copy(isCheckedBrand = true) }.toImmutableList(),
                        areaPhotoBooths = updatedArea,
                        favoritePhotoBooths = updatedFavorite,
                        displayPhotoBooths = displayPhotoBooths(
                            selectedTab = intent.tab,
                            areaPhotoBooths = updatedArea,
                            favoritePhotoBooths = updatedFavorite,
                            favoritePhotoBoothSort = favoritePhotoBoothSort,
                            currentLocation = currentLocLatLng,
                        ),
                    )
                }
            }
            is MapIntent.SelectFavoritePhotoBoothSort -> {
                val hasPermission = LocationPermissionManager.isGrantedLocationPermission(context)
                if (intent.sort == FavoritePhotoBoothSort.DISTANCE) {
                    if (!hasPermission) postSideEffect(MapEffect.LaunchLocationPermission())
                    else if (state.currentLocLatLng == null) requestCurrentLocation(reduce, postSideEffect)
                }
                reduce {
                    copy(
                        favoritePhotoBoothSort = intent.sort,
                        displayPhotoBooths = displayPhotoBooths(
                            selectedTab = selectedTab,
                            areaPhotoBooths = areaPhotoBooths,
                            favoritePhotoBooths = favoritePhotoBooths,
                            favoritePhotoBoothSort = intent.sort,
                            currentLocation = currentLocLatLng,
                        ),
                    )
                }
            }
        }
    }

    private fun handleSearchAction(
        action: SearchMapIntent,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        val search = state.search ?: return
        when (action) {
            SearchMapIntent.Close -> closeSearch(reduce)
            is SearchMapIntent.ChangeDragLevel -> if (action.level != DragLevel.INVISIBLE) {
                reduce { copy(search = this.search?.copy(dragLevel = action.level)) }
            }
            SearchMapIntent.OpenFilter -> reduce {
                copy(search = this.search?.copy(showFilter = true, draftBrandIds = search.selectedBrandIds))
            }
            SearchMapIntent.DismissFilter -> reduce { copy(search = this.search?.copy(showFilter = false)) }
            is SearchMapIntent.ToggleBrand -> reduce {
                val ids = search.draftBrandIds
                val changed = if (action.id in ids) ids - action.id else ids + action.id
                copy(search = this.search?.copy(draftBrandIds = changed.toImmutableSet()))
            }
            SearchMapIntent.ApplyFilter -> reduce {
                copy(
                    search = this.search?.copy(
                        selectedBrandIds = search.draftBrandIds,
                        showFilter = false,
                        focusedId = null,
                    ),
                )
            }
            is SearchMapIntent.SelectBooth -> {
                val booth = search.visibleBooths().find { it.id == action.id } ?: return
                analyticsLogger.log(
                    MapAnalyticsEvent.BoothSelect(
                        entryPoint = action.entryPoint,
                        brandName = booth.brandName,
                        brandId = state.brandIdOf(booth.brandName),
                        source = "search",
                    ),
                )
                reduce { copy(search = this.search?.copy(focusedId = booth.id)) }
                postSideEffect(
                    MapEffect.MoveCameraToPosition(
                        LocLatLng(booth.latitude, booth.longitude),
                        zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL,
                    ),
                )
            }
            SearchMapIntent.CloseBooth -> reduce { copy(search = this.search?.copy(focusedId = null)) }
        }
    }

    private fun loadSearchPhotoBooths(
        intent: MapIntent.SelectSearchKeyword,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        mapSearchJob?.cancel()
        searchResultJob?.cancel()
        val location = state.currentLocLatLng.takeIf { LocationPermissionManager.isGrantedLocationPermission(context) }
        reduce { copy(search = SearchMapState(keyword = intent.keyword), isLoading = false) }
        searchResultJob = viewModelScope.launch {
            mapRepository.getPhotoBoothsByKeyword(
                keyword = intent.keyword,
                latitude = location?.latitude,
                longitude = location?.longitude,
                filterGroup = intent.filterGroup,
            ).onSuccess { booths ->
                val focusedBooth = booths.singleOrNull().takeIf { intent.type == SearchCompletionType.PHOTO_BOOTH }
                reduce {
                    copy(
                        search = search?.copy(
                            booths = booths.map { booth ->
                                booth.copy(imageUrl = brands.find { it.name == booth.brandName }?.imageUrl.orEmpty())
                            }.toImmutableList(),
                            isLoading = false,
                            showDistance = location != null,
                            focusedId = focusedBooth?.id,
                        ),
                    )
                }
                if (booths.size == 1) {
                    val booth = booths.first()
                    postSideEffect(
                        MapEffect.MoveCameraToPosition(
                            locLatLng = LocLatLng(booth.latitude, booth.longitude),
                            zoomLevel = if (focusedBooth != null) MapConst.MARKER_SELECTED_ZOOM_LEVEL else MapConst.DEFAULT_ZOOM_LEVEL,
                        ),
                    )
                } else if (booths.isNotEmpty()) {
                    postSideEffect(
                        MapEffect.ZoomToClusterBounds(
                            southWest = LocLatLng(booths.minOf { it.latitude }, booths.minOf { it.longitude }),
                            northEast = LocLatLng(booths.maxOf { it.latitude }, booths.maxOf { it.longitude }),
                        ),
                    )
                }
                mapRepository.getSearchBrandFilters(intent.keyword, intent.filterGroup)
                    .onSuccess { filters ->
                        reduce {
                            copy(search = search?.copy(filters = filters.toImmutableList()))
                        }
                    }
                    .onFailure { error -> Timber.e(error) }
            }.onFailure { error -> handleSearchLoadFailure(error, reduce) }
        }
    }

    private fun handleSearchLoadFailure(error: Throwable, reduce: (MapState.() -> MapState) -> Unit) {
        Timber.e(error)
        reduce { copy(search = search?.copy(isLoading = false, isError = true)) }
    }

    private fun closeSearch(reduce: (MapState.() -> MapState) -> Unit) {
        searchResultJob?.cancel()
        reduce {
            copy(
                search = null,
                isVisibleRefreshButton = true,
                isShowDirectionBottomSheet = false,
                dragLevel = if (dragLevel == DragLevel.INVISIBLE) DragLevel.SECOND else dragLevel,
                mapMarkers = mapMarkers
                    .filter { it.id in polygonMarkerIds }
                    .map { it.copy(isFocused = false) }
                    .toImmutableList(),
                favoritePhotoBooths = favoritePhotoBooths
                    .map { it.copy(isFocused = false) }
                    .toImmutableList(),
            )
        }
    }

    private fun updateFavorite(
        photoBooth: PhotoBooth,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        val brandId = store.uiState.value.brandIdOf(photoBooth.brandName)
        val newFavorite = !photoBooth.favorite
        toggleFavorite(photoBooth, newFavorite, reduce)
        postSideEffect(
            MapEffect.ShowToastMessage(
                if (newFavorite) "저장한 포토 부스에 추가됐어요!" else "저장한 포토 부스에서 삭제됐어요!",
            ),
        )
        viewModelScope.launch {
            optimisticUpdateScheduler.update(
                PendingUpdate(
                    UpdateKind.BOOTH_FAVORITE,
                    photoBooth.id.toString(),
                    newFavorite.toString(),
                    previousValue = photoBooth.favorite.toString(),
                ),
            )
                .onSuccess {
                    if (newFavorite) {
                        analyticsLogger.log(
                            MapAnalyticsEvent.BoothFavoriteAdd(
                                boothName = photoBooth.branchName,
                                brandName = photoBooth.brandName,
                                brandId = brandId,
                            ),
                        )
                    } else {
                        analyticsLogger.log(
                            MapAnalyticsEvent.BoothFavoriteRemove(
                                boothName = photoBooth.branchName,
                                brandName = photoBooth.brandName,
                                brandId = brandId,
                            ),
                        )
                    }
                }
                .onFailure { e ->
                    Timber.e(e)
                    store.onIntent(
                        MapIntent.RevertFavoritePhotoBooth(
                            photoBooth.copy(favorite = e.committedBoolean(photoBooth.favorite)),
                        ),
                    )
                }
        }
    }

    private fun MapState.updatedFavoriteBooths(photoBooth: PhotoBooth, favorite: Boolean): ImmutableList<PhotoBooth> {
        if (!favorite) return favoritePhotoBooths.filter { it.id != photoBooth.id }.toImmutableList()
        if (favoritePhotoBooths.any { it.id == photoBooth.id }) return favoritePhotoBooths

        val selectedNames = brands.filter { it.isChecked }.map { it.name }
        val booth = photoBooth.copy(
            favorite = true,
            isCheckedBrand = selectedNames.isEmpty() || photoBooth.brandName in selectedNames,
            isFocused = mapMarkers.any { it.id == photoBooth.id && it.isFocused },
            imageUrl = brands.find { it.name == photoBooth.brandName }?.imageUrl ?: photoBooth.imageUrl,
        )
        return (favoritePhotoBooths + booth).toImmutableList()
    }

    private fun toggleFavorite(
        photoBooth: PhotoBooth,
        newFavorite: Boolean,
        reduce: (MapState.() -> MapState) -> Unit,
    ) {
        val id = photoBooth.id
        val isPolygonMarker = polygonMarkerIds.contains(id)
        reduce {
            val updatedArea = areaPhotoBooths.map { if (it.id == id) it.copy(favorite = newFavorite) else it }.toImmutableList()
            val updatedFavorite = updatedFavoriteBooths(photoBooth, newFavorite)
            val isFocusedMarker = mapMarkers.any { it.id == id && it.isFocused }
            val updatedMarkers = if (!newFavorite && !isPolygonMarker && !isFocusedMarker) {
                mapMarkers.filter { it.id != id }.toImmutableList()
            } else {
                mapMarkers.map { if (it.id == id) it.copy(favorite = newFavorite) else it }.toImmutableList()
            }
            copy(
                search = search?.copy(
                    booths = search.booths.map { if (it.id == id) it.copy(favorite = newFavorite) else it }.toImmutableList(),
                ),
                mapMarkers = updatedMarkers,
                areaPhotoBooths = updatedArea,
                favoritePhotoBooths = updatedFavorite,
                displayPhotoBooths = displayPhotoBooths(
                    selectedTab = selectedTab,
                    areaPhotoBooths = updatedArea,
                    favoritePhotoBooths = updatedFavorite,
                    favoritePhotoBoothSort = favoritePhotoBoothSort,
                    currentLocation = currentLocLatLng,
                ),
            )
        }
    }

    private fun handleMapLoaded(
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        if (initialDataJob == null) fetchInitialData(reduce)
        if (state.search != null || mapSearchJob != null) return
        if (initialLocationRequest == null) {
            postSideEffect(MapEffect.LaunchLocationPermission())
        } else {
            viewModelScope.launch {
                handleLocationResult(initialLocationRequest.await(), reduce, postSideEffect)
            }
        }
    }

    private fun requestCurrentLocation(
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
        moveToCurrentLocation: Boolean = false,
    ) {
        viewModelScope.launch {
            val result = LocationHelper.getCurrentLocation(context)
            handleLocationResult(result, reduce, postSideEffect, moveToCurrentLocation)
        }
    }

    private fun handleLocationResult(
        result: Result<LocLatLng>,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
        moveToCurrentLocation: Boolean = false,
    ) {
        result
            .onSuccess { location ->
                handleUpdateCurrentLocation(location, reduce)
                val isSearching = store.uiState.value.search != null
                if (isSearching && !moveToCurrentLocation) return@onSuccess
                reduce { copy(isCameraOnCurrentLocation = true, isVisibleRefreshButton = false) }
                postSideEffect(
                    MapEffect.MoveCameraToPosition(
                        locLatLng = location,
                        isRequiredLoadPhotoBooths = !isSearching,
                        zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL,
                    ),
                )
            }
            .onFailure { e ->
                Timber.e(e)
                if (store.uiState.value.search != null) return@onFailure
                // 위치 조회 실패 시 강남역으로 카메라 이동
                postSideEffect(
                    MapEffect.MoveCameraToPosition(
                        locLatLng = LocLatLng(MapConst.DEFAULT_LATITUDE, MapConst.DEFAULT_LONGITUDE),
                        isRequiredLoadPhotoBooths = true,
                        zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL,
                    ),
                )
            }
    }

    private fun handleUpdateCurrentLocation(
        locLatLng: LocLatLng,
        reduce: (MapState.() -> MapState) -> Unit,
    ) {
        if (!LocationPermissionManager.isGrantedLocationPermission(context)) {
            return
        }
        reduce {
            copy(
                currentLocLatLng = locLatLng,
                displayPhotoBooths = displayPhotoBooths(
                    selectedTab = selectedTab,
                    areaPhotoBooths = areaPhotoBooths,
                    favoritePhotoBooths = favoritePhotoBooths,
                    favoritePhotoBoothSort = favoritePhotoBoothSort,
                    currentLocation = locLatLng,
                ),
            )
        }
    }

    private fun handleClickCurrentLocation(
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        if (!LocationPermissionManager.isGrantedLocationPermission(context)) {
            postSideEffect(MapEffect.LaunchLocationPermission(moveToCurrentLocation = true))
        } else if (state.currentLocLatLng == null) {
            requestCurrentLocation(
                reduce = reduce,
                postSideEffect = postSideEffect,
                moveToCurrentLocation = true,
            )
        } else {
            moveCurrentLocation(state, reduce, postSideEffect)
        }
    }

    private fun moveCurrentLocation(
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        if (state.search == null && state.dragLevel == DragLevel.INVISIBLE) {
            reduce {
                copy(
                    dragLevel = DragLevel.FIRST,
                    mapMarkers = mapMarkers.map { it.copy(isFocused = false) }.toImmutableList(),
                )
            }
        }

        if (state.currentLocLatLng != null && LocationPermissionManager.isGrantedLocationPermission(context)) {
            reduce { copy(isCameraOnCurrentLocation = true, isVisibleRefreshButton = false) }
            postSideEffect(
                MapEffect.MoveCameraToPosition(
                    locLatLng = LocLatLng(state.currentLocLatLng.latitude, state.currentLocLatLng.longitude),
                    isRequiredLoadPhotoBooths = state.search == null,
                    zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL,
                ),
            )
        }
    }

    private fun handleClickBrand(
        clickedBrand: Brand,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
    ) {
        val updatedBrands = state.brands.map { brand ->
            if (brand == clickedBrand) {
                brand.copy(isChecked = !brand.isChecked)
            } else {
                brand
            }
        }
        analyticsLogger.log(
            MapAnalyticsEvent.MapBrandFilterToggle(
                action = if (clickedBrand.isChecked) "deselect" else "select",
                selectedCount = updatedBrands.count { it.isChecked },
                brandName = clickedBrand.name,
                brandId = clickedBrand.id.toString(),
            ),
        )
        reduce {
            val checkedBrandNames = updatedBrands.filter { it.isChecked }.map { it.name }
            val isCheckedBrand = { brandName: String ->
                checkedBrandNames.isEmpty() || brandName in checkedBrandNames
            }
            val updatedArea = areaPhotoBooths.map { it.copy(isCheckedBrand = isCheckedBrand(it.brandName)) }.toImmutableList()
            val updatedFavorite = favoritePhotoBooths.map { it.copy(isCheckedBrand = isCheckedBrand(it.brandName)) }.toImmutableList()
            copy(
                brands = updatedBrands.toImmutableList(),
                mapMarkers = mapMarkers.map { it.copy(isCheckedBrand = isCheckedBrand(it.brandName)) }.toImmutableList(),
                areaPhotoBooths = updatedArea,
                favoritePhotoBooths = updatedFavorite,
                displayPhotoBooths = displayPhotoBooths(
                    selectedTab = selectedTab,
                    areaPhotoBooths = updatedArea,
                    favoritePhotoBooths = updatedFavorite,
                    favoritePhotoBoothSort = favoritePhotoBoothSort,
                    currentLocation = currentLocLatLng,
                ),
            )
        }
    }

    private fun handleClickPhotoBoothListItem(
        photoBooth: PhotoBooth,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        analyticsLogger.log(
            MapAnalyticsEvent.BoothSelect(
                entryPoint = "bottom_sheet",
                brandName = photoBooth.brandName,
                brandId = store.uiState.value.brandIdOf(photoBooth.brandName),
                source = "map",
            ),
        )

        reduce {
            val distance = currentLocLatLng?.let {
                calculateDistance(it.latitude, it.longitude, photoBooth.latitude, photoBooth.longitude)
            } ?: 0
            val isAlreadyInMarkers = mapMarkers.any {
                it.latitude == photoBooth.latitude && it.longitude == photoBooth.longitude
            }
            val updatedMarkers = if (isAlreadyInMarkers) {
                mapMarkers.map { marker ->
                    marker.copy(
                        isFocused = marker.id == photoBooth.id,
                        distance = if (marker.id == photoBooth.id) distance else marker.distance,
                    )
                }
            } else {
                mapMarkers.map { it.copy(isFocused = false) } + photoBooth.copy(isFocused = true, distance = distance)
            }
            copy(
                dragLevel = DragLevel.INVISIBLE,
                mapMarkers = updatedMarkers.toImmutableList(),
                favoritePhotoBooths = favoritePhotoBooths.map { marker ->
                    marker.copy(isFocused = marker.id == photoBooth.id, distance = if (marker.id == photoBooth.id) distance else marker.distance)
                }.toImmutableList(),
            )
        }

        postSideEffect(
            MapEffect.MoveCameraToPosition(
                locLatLng = LocLatLng(photoBooth.latitude, photoBooth.longitude),
                zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL,
            ),
        )
    }

    private fun handleClickDirectionItem(
        state: MapState,
        app: DirectionApp,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        analyticsLogger.log(
            MapAnalyticsEvent.MapRouteClick(
                mapType = when (app) {
                    DirectionApp.KAKAO_MAP -> "kakao_map"
                    DirectionApp.NAVER_MAP -> "naver_map"
                    DirectionApp.GOOGLE_MAP -> "google_map"
                },
            ),
        )
        reduce { copy(isShowDirectionBottomSheet = false) }
        if (state.currentLocLatLng == null) {
            postSideEffect(MapEffect.ShowToastMessage("현재 위치를 가져올 수 없습니다."))
            return
        }
        (state.search?.visibleBooths() ?: state.mapMarkers).find { it.isFocused }?.let { focusedPhotoBooth ->
            postSideEffect(
                MapEffect.LaunchDirectionApp(
                    app = app,
                    startLocLatLng = state.currentLocLatLng,
                    endLocLatLng = LocLatLng(focusedPhotoBooth.latitude, focusedPhotoBooth.longitude),
                ),
            )
        }
    }

    private fun handleClickPhotoBoothMarker(
        locLatLng: LocLatLng,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        val clickedBooth = state.mapMarkers.find {
            it.latitude == locLatLng.latitude && it.longitude == locLatLng.longitude
        } ?: state.favoritePhotoBooths.find {
            it.latitude == locLatLng.latitude && it.longitude == locLatLng.longitude
        }
        clickedBooth?.let { booth ->
            analyticsLogger.log(
                MapAnalyticsEvent.BoothSelect(
                    entryPoint = "map",
                    brandName = booth.brandName,
                    brandId = state.brandIdOf(booth.brandName),
                    source = "map",
                ),
            )
        }
        reduce {
            val isClicked = { marker: PhotoBooth ->
                marker.latitude == locLatLng.latitude && marker.longitude == locLatLng.longitude
            }
            val baseMarkers = if (mapMarkers.none(isClicked)) {
                val favoriteMarker = favoritePhotoBooths.find(isClicked)
                if (favoriteMarker != null) (mapMarkers + favoriteMarker).toImmutableList() else mapMarkers
            } else {
                mapMarkers
            }
            val distance = currentLocLatLng?.let {
                calculateDistance(it.latitude, it.longitude, locLatLng.latitude, locLatLng.longitude)
            } ?: 0
            copy(
                dragLevel = DragLevel.INVISIBLE,
                mapMarkers = baseMarkers.map { marker ->
                    marker.copy(isFocused = isClicked(marker), distance = if (isClicked(marker)) distance else marker.distance)
                }.toImmutableList(),
                favoritePhotoBooths = favoritePhotoBooths.map { marker ->
                    marker.copy(isFocused = isClicked(marker), distance = if (isClicked(marker)) distance else marker.distance)
                }.toImmutableList(),
            )
        }
        postSideEffect(MapEffect.MoveCameraToPosition(locLatLng = locLatLng, zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL))
    }

    private fun handleClickPhotoBoothCard(
        locLatLng: LocLatLng,
        postSideEffect: (MapEffect) -> Unit,
    ) {
        postSideEffect(MapEffect.MoveCameraToPosition(locLatLng = locLatLng, zoomLevel = MapConst.MARKER_SELECTED_ZOOM_LEVEL))
    }

    private fun fetchInitialData(reduce: (MapState.() -> MapState) -> Unit) {
        initialDataJob = viewModelScope.launch {
            reduce { copy(isLoading = true) }

            // 재조회 시 이미 불러온 브랜드는 필터 선택을 유지하기 위해 그대로 사용한다
            val currentBrands = store.uiState.value.brands
            val brandsDeferred = async {
                if (currentBrands.isEmpty()) mapRepository.getBrands() else Result.success(currentBrands)
            }
            val favoritesDeferred = async { mapRepository.getFavoritePhotoBooths() }

            val brandsResult = brandsDeferred.await()
            val favoritesResult = favoritesDeferred.await()
            // 하나라도 실패하면 지도가 다시 로드될 때 재조회한다
            if (brandsResult.isFailure || favoritesResult.isFailure) initialDataJob = null

            brandsResult
                .onSuccess { loadedBrands ->
                    reduce {
                        val withBrandImage: (PhotoBooth) -> PhotoBooth = { booth ->
                            booth.copy(imageUrl = loadedBrands.find { it.name == booth.brandName }?.imageUrl.orEmpty())
                        }
                        copy(
                            brands = brands.ifEmpty { loadedBrands }.toImmutableList(),
                            search = search?.copy(booths = search.booths.map(withBrandImage).toImmutableList()),
                            areaPhotoBooths = areaPhotoBooths.map(withBrandImage).toImmutableList(),
                            mapMarkers = mapMarkers.map(withBrandImage).toImmutableList(),
                            displayPhotoBooths = displayPhotoBooths.map(withBrandImage).toImmutableList(),
                        )
                    }
                    cacheBrandImages(loadedBrands, reduce)

                    favoritesResult.onSuccess { favoriteBooths ->
                        val mappedBooths = favoriteBooths.map { booth ->
                            booth.copy(
                                favorite = true,
                                imageUrl = loadedBrands.find { it.name == booth.brandName }?.imageUrl.orEmpty(),
                            )
                        }
                        reduce {
                            val checkedBrandNames = brands.filter { it.isChecked }.map { it.name }
                            val updatedFavorite = mappedBooths.map {
                                it.copy(isCheckedBrand = checkedBrandNames.isEmpty() || it.brandName in checkedBrandNames)
                            }.toImmutableList()
                            val favoriteIds = updatedFavorite.map { it.id }.toSet()
                            val updatedArea = areaPhotoBooths.map { it.copy(favorite = it.id in favoriteIds) }.toImmutableList()
                            copy(
                                areaPhotoBooths = updatedArea,
                                mapMarkers = mapMarkers.map { it.copy(favorite = it.id in favoriteIds) }.toImmutableList(),
                                favoritePhotoBooths = updatedFavorite,
                                displayPhotoBooths = displayPhotoBooths(
                                    selectedTab = selectedTab,
                                    areaPhotoBooths = updatedArea,
                                    favoritePhotoBooths = updatedFavorite,
                                    favoritePhotoBoothSort = favoritePhotoBoothSort,
                                    currentLocation = currentLocLatLng,
                                ),
                            )
                        }
                    }.onFailure { Timber.e(it) }
                }
                .onFailure { e ->
                    Timber.e(e)
                }

            reduce { copy(isLoading = false) }
        }
    }

    private fun cacheBrandImages(
        brands: List<Brand>,
        reduce: (MapState.() -> MapState) -> Unit,
    ) {
        viewModelScope.launch {
            val imageLoader = ImageLoader(context)

            val cache = brands
                .filter { it.imageUrl.isNotEmpty() }
                .map { brand ->
                    async(Dispatchers.IO) {
                        val request = ImageRequest.Builder(context)
                            .data(brand.imageUrl)
                            .allowHardware(false)
                            .build()
                        val result = imageLoader.execute(request)
                        if (result is SuccessResult) {
                            brand.imageUrl to result.image.toBitmap().asImageBitmap()
                        } else {
                            null
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
                .toMap()

            reduce { copy(brandImageCache = cache.toImmutableMap()) }
        }
    }

    private fun MapState.brandIdOf(brandName: String): String? =
        brands.find { it.name == brandName }?.id?.toString()

    private fun isRegionChanged(currentCenter: LocLatLng, zoomLevel: Double): Boolean {
        val prev = lastSearchCenter ?: return false
        val distance = calculateDistance(prev.latitude, prev.longitude, currentCenter.latitude, currentCenter.longitude)
        val threshold = when {
            zoomLevel >= 18 -> 300
            zoomLevel >= 16 -> 500
            zoomLevel >= 14 -> 700
            else -> 1000
        }
        return distance >= threshold
    }

    private fun loadPhotoBoothsByPolygon(
        mapBounds: MapBounds,
        state: MapState,
        reduce: (MapState.() -> MapState) -> Unit,
        postSideEffect: (MapEffect) -> Unit,
        searchCenter: LocLatLng? = null,
    ) {
        if (state.search != null) return
        mapSearchJob?.cancel()

        // 좌상단 -> 우상단 -> 우하단 -> 좌하단 -> 좌상단 (닫힌 다각형)
        val coordinates = listOf(
            mapBounds.northWest.longitude to mapBounds.northWest.latitude,
            mapBounds.northEast.longitude to mapBounds.northEast.latitude,
            mapBounds.southEast.longitude to mapBounds.southEast.latitude,
            mapBounds.southWest.longitude to mapBounds.southWest.latitude,
            mapBounds.northWest.longitude to mapBounds.northWest.latitude,
        )

        // 위치 권한이 있고 현재 위치를 알 때만 보낸다
        val userLocation = state.currentLocLatLng
            .takeIf { LocationPermissionManager.isGrantedLocationPermission(context) }
            ?.let { it.longitude to it.latitude }

        mapSearchJob = viewModelScope.launch {
            reduce { copy(isLoading = true) }

            mapRepository.getPhotoBoothsByPolygon(
                coordinates = coordinates,
                brandIds = emptyList(),
                userLocation = userLocation,
            ).onSuccess { photoBooths ->
                polygonMarkerIds = photoBooths.map { it.id }.toSet()
                reduce {
                    val checkedBrandNames = brands.filter { it.isChecked }.map { it.name }
                    val updatedArea = photoBooths.map { photoBooth ->
                        photoBooth.copy(
                            imageUrl = brands.find { it.name == photoBooth.brandName }?.imageUrl.orEmpty(),
                            isCheckedBrand = checkedBrandNames.isEmpty() || photoBooth.brandName in checkedBrandNames,
                            favorite = favoritePhotoBooths.any { it.id == photoBooth.id },
                        )
                    }.toImmutableList()
                    val focusedBooth = mapMarkers.find { it.isFocused }
                    val isFocusKept = updatedArea.any { it.id == focusedBooth?.id }
                    val updatedFavorite = if (isFocusKept) favoritePhotoBooths
                    else favoritePhotoBooths.map { it.copy(isFocused = false) }.toImmutableList()
                    copy(
                        isLoading = false,
                        // 선택한 부스가 재조회 결과에 없으면 하단 목록을 다시 보여준다
                        dragLevel = if (!isFocusKept && dragLevel == DragLevel.INVISIBLE) DragLevel.SECOND else dragLevel,
                        mapMarkers = updatedArea.map {
                            if (it.id == focusedBooth?.id) it.copy(isFocused = true, distance = focusedBooth.distance) else it
                        }.toImmutableList(),
                        areaPhotoBooths = updatedArea,
                        favoritePhotoBooths = updatedFavorite,
                        displayPhotoBooths = displayPhotoBooths(
                            selectedTab = selectedTab,
                            areaPhotoBooths = updatedArea,
                            favoritePhotoBooths = updatedFavorite,
                            favoritePhotoBoothSort = favoritePhotoBoothSort,
                            currentLocation = currentLocLatLng,
                        ),
                    )
                }
                if (searchCenter != null || state.areaRegionName != null || lastSearchCenter != null) {
                    val center = searchCenter ?: LocLatLng(
                        latitude = (mapBounds.northEast.latitude + mapBounds.southWest.latitude) / 2,
                        longitude = (mapBounds.northEast.longitude + mapBounds.southWest.longitude) / 2,
                    )
                    context.getSecondDepthRegionName(center.latitude, center.longitude)
                        .onSuccess { regionName -> reduce { copy(areaRegionName = regionName) } }
                        .onFailure { Timber.w(it, "지도 지역명 조회 실패") }
                }
            }.onFailure { e ->
                Timber.e(e)
                // 표시 중인 부스가 없을 때만 지도가 다시 로드될 때 재조회한다
                if (polygonMarkerIds.isEmpty()) mapSearchJob = null
                reduce { copy(isLoading = false) }
                postSideEffect(MapEffect.ShowToastMessage("포토부스 조회에 실패했습니다."))
            }
        }
    }

    private fun displayPhotoBooths(
        selectedTab: MapTab,
        areaPhotoBooths: ImmutableList<PhotoBooth>,
        favoritePhotoBooths: ImmutableList<PhotoBooth>,
        favoritePhotoBoothSort: FavoritePhotoBoothSort,
        currentLocation: LocLatLng?,
    ): ImmutableList<PhotoBooth> {
        val filteredPhotoBooths = when (selectedTab) {
            MapTab.AREA -> areaPhotoBooths
            MapTab.FAVORITE -> favoritePhotoBooths
        }.filter { it.isCheckedBrand }

        if (
            currentLocation == null ||
            !LocationPermissionManager.isGrantedLocationPermission(context) ||
            (selectedTab == MapTab.FAVORITE && favoritePhotoBoothSort == FavoritePhotoBoothSort.SAVED)
        ) {
            return filteredPhotoBooths.toImmutableList()
        }

        val boothsWithDistance = filteredPhotoBooths.map { photoBooth ->
            photoBooth.copy(
                distance = calculateDistance(
                    currentLocation.latitude,
                    currentLocation.longitude,
                    photoBooth.latitude,
                    photoBooth.longitude,
                ),
            )
        }
        return if (selectedTab == MapTab.FAVORITE) boothsWithDistance.sortedBy { it.distance }.toImmutableList()
        else boothsWithDistance.toImmutableList()
    }

    private fun handleChangeDragLevel(
        dragLevel: DragLevel,
        reduce: (MapState.() -> MapState) -> Unit,
    ) {
        reduce { copy(dragLevel = dragLevel) }
    }
}
