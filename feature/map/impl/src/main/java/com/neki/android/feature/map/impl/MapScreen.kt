package com.neki.android.feature.map.impl

import androidx.activity.compose.BackHandler
import com.neki.android.feature.map.impl.search.SearchMapIntent
import com.neki.android.feature.map.impl.search.SearchResultOverlay
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naver.maps.geometry.LatLng
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.clustering.Clusterer
import com.naver.maps.map.compose.CameraPositionState
import com.naver.maps.map.compose.CameraUpdateReason
import com.naver.maps.map.compose.DisposableMapEffect
import com.naver.maps.map.compose.ExperimentalNaverMapApi
import com.naver.maps.map.compose.LocationTrackingMode
import com.naver.maps.map.compose.MapProperties
import com.naver.maps.map.compose.MapUiSettings
import com.naver.maps.map.compose.NaverMap
import com.naver.maps.map.compose.rememberCameraPositionState
import com.naver.maps.map.compose.rememberFusedLocationSource
import com.neki.android.core.model.PhotoBooth
import com.neki.android.feature.map.impl.cluster.PhotoBoothClusterItem
import com.neki.android.feature.map.impl.cluster.PhotoBoothClusterer
import com.neki.android.feature.map.impl.image.BrandImageLoader
import com.neki.android.core.common.permission.LocationPermissionManager
import com.neki.android.core.common.permission.NekiPermission
import com.neki.android.core.designsystem.dialog.SingleButtonAlertDialog
import com.neki.android.core.ui.component.LoadingDialog
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.core.ui.compose.launchAppSettings
import com.neki.android.core.ui.compose.rememberAppSettingsLauncher
import com.neki.android.core.ui.toast.NekiToast
import com.neki.android.feature.map.impl.component.AnchoredDraggablePanel
import com.neki.android.feature.map.impl.component.DirectionBottomSheet
import com.neki.android.feature.map.impl.component.MapRefreshChip
import com.neki.android.feature.map.impl.component.MapSearchBar
import com.neki.android.feature.map.impl.component.PhotoBoothDetailContent
import com.neki.android.feature.map.impl.component.ToMapChip
import com.neki.android.feature.map.impl.const.MapConst
import com.neki.android.core.model.Brand
import com.neki.android.feature.map.impl.util.DirectionHelper
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalNaverMapApi::class)
@Composable
fun MapRoute(
    viewModel: MapViewModel = hiltViewModel(),
    isVisible: Boolean = true,
    navigateToSearch: (String, Double?, Double?) -> Unit = { _, _, _ -> },
    navigateToPhotoBoothOrderChange: (List<Brand>) -> Unit = {},
) {
    val uiState by viewModel.store.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current!!
    val scope = rememberCoroutineScope()
    val nekiToast = remember { NekiToast(context) }

    LaunchedEffect(Unit) {
        viewModel.logMapView()
    }

    var locationTrackingMode by remember {
        mutableStateOf(
            if (LocationPermissionManager.isGrantedLocationPermission(context)) LocationTrackingMode.NoFollow
            else LocationTrackingMode.None,
        )
    }
    var moveToCurrentLocationOnGrant by rememberSaveable { mutableStateOf(false) }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition(
            LatLng(MapConst.DEFAULT_LATITUDE, MapConst.DEFAULT_LONGITUDE),
            MapConst.DEFAULT_ZOOM_LEVEL,
        )
    }
    val appSettingsLauncher = rememberAppSettingsLauncher {
        val isGranted = LocationPermissionManager.isGrantedLocationPermission(context)
        locationTrackingMode = if (isGranted) LocationTrackingMode.NoFollow else LocationTrackingMode.None
        if (isGranted) viewModel.store.onIntent(MapIntent.GrantedLocationPermission(moveToCurrentLocationOnGrant))
        else viewModel.store.onIntent(MapIntent.SelectFavoritePhotoBoothSort(FavoritePhotoBoothSort.SAVED))
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions.values.any { it }
        if (isGranted) {
            locationTrackingMode = LocationTrackingMode.NoFollow
            viewModel.store.onIntent(MapIntent.GrantedLocationPermission(moveToCurrentLocationOnGrant))
        } else {
            locationTrackingMode = LocationTrackingMode.None
            viewModel.store.onIntent(MapIntent.SelectFavoritePhotoBoothSort(FavoritePhotoBoothSort.SAVED))
            cameraPositionState.contentBounds?.let { bounds ->
                viewModel.store.onIntent(
                    MapIntent.LoadPhotoBoothsByBounds(
                        MapBounds(
                            southWest = LocLatLng(bounds.southWest.latitude, bounds.southWest.longitude),
                            northWest = LocLatLng(bounds.northWest.latitude, bounds.northWest.longitude),
                            northEast = LocLatLng(bounds.northEast.latitude, bounds.northEast.longitude),
                            southEast = LocLatLng(bounds.southEast.latitude, bounds.southEast.longitude),
                        ),
                    ),
                )
            }

            // 영구 거부
            if (!LocationPermissionManager.shouldShowLocationRationale(activity)) {
                viewModel.store.onIntent(MapIntent.ShowLocationPermissionDialog)
            }
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { cameraPositionState.isMoving to cameraPositionState.cameraUpdateReason }
            .collect { (isMoving, reason) ->
                if (isMoving && reason == CameraUpdateReason.GESTURE) {
                    viewModel.store.onIntent(MapIntent.GestureOnMap)
                }
            }
    }

    viewModel.store.sideEffects.collectWithLifecycle { sideEffect ->
        when (sideEffect) {
            is MapEffect.NavigateToSearch -> navigateToSearch(
                sideEffect.initialQuery,
                sideEffect.latitude,
                sideEffect.longitude,
            )
            is MapEffect.OpenDirectionBottomSheet -> {
                viewModel.store.onIntent(MapIntent.OpenDirectionBottomSheet)
            }

            is MapEffect.MoveCameraToPosition -> {
                scope.launch {
                    cameraPositionState.animate(
                        update = CameraUpdate.scrollAndZoomTo(
                            LatLng(sideEffect.locLatLng.latitude, sideEffect.locLatLng.longitude),
                            sideEffect.zoomLevel,
                        ),
                        animation = CameraAnimation.Easing,
                        durationMs = MapConst.DEFAULT_CAMERA_ANIMATION_DURATIONS_MS,
                    )

                    if (sideEffect.isRequiredLoadPhotoBooths) {
                        locationTrackingMode = LocationTrackingMode.NoFollow
                        cameraPositionState.contentBounds?.let { bounds ->
                            viewModel.store.onIntent(
                                MapIntent.LoadPhotoBoothsByBounds(
                                    MapBounds(
                                        southWest = LocLatLng(bounds.southWest.latitude, bounds.southWest.longitude),
                                        northWest = LocLatLng(bounds.northWest.latitude, bounds.northWest.longitude),
                                        northEast = LocLatLng(bounds.northEast.latitude, bounds.northEast.longitude),
                                        southEast = LocLatLng(bounds.southEast.latitude, bounds.southEast.longitude),
                                    ),
                                ),
                            )
                        }
                    }
                }
            }

            is MapEffect.LaunchDirectionApp -> {
                DirectionHelper.navigateToUrl(
                    context = context,
                    app = sideEffect.app,
                    startLatitude = sideEffect.startLocLatLng.latitude,
                    startLongitude = sideEffect.startLocLatLng.longitude,
                    endLatitude = sideEffect.endLocLatLng.latitude,
                    endLongitude = sideEffect.endLocLatLng.longitude,
                )
            }

            is MapEffect.NavigateToAppSettings -> appSettingsLauncher.launchAppSettings(context, NekiPermission.LOCATION)

            is MapEffect.LaunchLocationPermission -> {
                moveToCurrentLocationOnGrant = sideEffect.moveToCurrentLocation
                locationPermissionLauncher.launch(LocationPermissionManager.LOCATION_PERMISSIONS)
            }

            is MapEffect.ShowToastMessage -> nekiToast.showToast(sideEffect.message)

            is MapEffect.NavigateToPhotoBoothOrderChange -> navigateToPhotoBoothOrderChange(uiState.brands)

            is MapEffect.ZoomToClusterBounds -> {
                scope.launch {
                    val bounds = LatLngBounds(
                        LatLng(sideEffect.southWest.latitude, sideEffect.southWest.longitude),
                        LatLng(sideEffect.northEast.latitude, sideEffect.northEast.longitude),
                    )
                    cameraPositionState.animate(
                        update = CameraUpdate.fitBounds(bounds, 100),
                        animation = CameraAnimation.Easing,
                        durationMs = MapConst.DEFAULT_CAMERA_ANIMATION_DURATIONS_MS,
                    )
                }
            }
        }
    }

    MapScreen(
        uiState = uiState,
        isVisible = isVisible,
        onIntent = viewModel.store::onIntent,
        locationTrackingMode = locationTrackingMode,
        cameraPositionState = cameraPositionState,
    )
}

@OptIn(ExperimentalNaverMapApi::class)
@Composable
fun MapScreen(
    uiState: MapState = MapState(),
    isVisible: Boolean = true,
    onIntent: (MapIntent) -> Unit = {},
    locationTrackingMode: LocationTrackingMode = LocationTrackingMode.None,
    cameraPositionState: CameraPositionState = rememberCameraPositionState {
        position = CameraPosition(LatLng(MapConst.DEFAULT_LATITUDE, MapConst.DEFAULT_LONGITUDE), MapConst.DEFAULT_ZOOM_LEVEL)
    },
) {
    val context = LocalContext.current
    // 검색 화면 뒤에 유지된 지도는 뒤로가기를 소비하지 않는다.
    BackHandler(enabled = isVisible && uiState.search != null) {
        onIntent(MapIntent.SearchAction(SearchMapIntent.Close))
    }
    val mapProperties = remember(locationTrackingMode) {
        MapProperties(
            locationTrackingMode = locationTrackingMode,
            minZoom = MapConst.MIN_ZOOM_LEVEL,
            maxZoom = MapConst.MAX_ZOOM_LEVEL,
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            isLocationButtonEnabled = false,
            isZoomControlEnabled = false,
            isCompassEnabled = false,
        )
    }

    var clusterer by remember { mutableStateOf<Clusterer<PhotoBoothClusterItem>?>(null) }
    val brandImages = remember(context) { BrandImageLoader(context) }
    val currentSearch by rememberUpdatedState(uiState.search)
    var prevMarkerMap by remember { mutableStateOf<Map<String, PhotoBooth>>(emptyMap()) }
    val search = uiState.search
    val searchBooths = remember(search?.booths, search?.filters, search?.selectedBrandIds, search?.focusedId) {
        search?.visibleBooths()
    }

    val markerMap = remember(uiState.mapMarkers, uiState.favoritePhotoBooths, uiState.showFavoritePhotoBooth, searchBooths) {
        (if (searchBooths != null) {
            searchBooths
        } else if (uiState.showFavoritePhotoBooth) {
            val focusedNonFavorite = uiState.mapMarkers.filter { it.isFocused && !it.favorite }
            (uiState.favoritePhotoBooths.filter { it.isCheckedBrand } + focusedNonFavorite)
                .distinctBy { it.id }
        } else {
            uiState.mapMarkers.filter { it.isCheckedBrand }
        }).associateBy { it.id }
    }

    LaunchedEffect(markerMap, clusterer) {
        clusterer?.let { clusterManager ->
            clusterManager.removeAll(
                prevMarkerMap.filterKeys { it !in markerMap }.values.map { PhotoBoothClusterItem(it) },
            )
            clusterManager.addAll(
                markerMap.filterKeys { it !in prevMarkerMap }.values.associateBy { PhotoBoothClusterItem(it) },
            )
            markerMap.forEach { (id, booth) ->
                val prev = prevMarkerMap[id] ?: return@forEach
                if (prev.imageUrl != booth.imageUrl || prev.favorite != booth.favorite || prev.isFocused != booth.isFocused) {
                    PhotoBoothClusterer.updateMarkerIcon(context, booth, brandImages::getCached)
                }
            }
            prevMarkerMap = markerMap

            // 로고가 준비되면 기본 이미지로 그려진 마커에 반영한다.
            brandImages.preload(markerMap.values.map { it.imageUrl })
            markerMap.values.forEach { booth ->
                PhotoBoothClusterer.updateMarkerIcon(context, booth, brandImages::getCached)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        NaverMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            locationSource = rememberFusedLocationSource(),
            properties = mapProperties,
            uiSettings = mapUiSettings,
            onMapLoaded = { onIntent(MapIntent.MapLoaded) },
            onLocationChange = { location ->
                onIntent(MapIntent.UpdateCurrentLocation(LocLatLng(location.latitude, location.longitude)))
            },
        ) {
            DisposableMapEffect(Unit) { naverMap ->
                clusterer = PhotoBoothClusterer.create(
                    context = context,
                    naverMap = naverMap,
                    onClusterClick = { bounds ->
                        onIntent(
                            MapIntent.ClickClusterMarker(
                                southWest = LocLatLng(bounds.southWest.latitude, bounds.southWest.longitude),
                                northEast = LocLatLng(bounds.northEast.latitude, bounds.northEast.longitude),
                            ),
                        )
                    },
                    onLeafMarkerClick = { photoBooth ->
                        if (currentSearch != null) {
                            onIntent(MapIntent.SearchAction(SearchMapIntent.SelectBooth(photoBooth.id, entryPoint = "map")))
                        } else {
                            onIntent(MapIntent.ClickPhotoBoothMarker(LocLatLng(photoBooth.latitude, photoBooth.longitude)))
                        }
                    },
                    getBrandImage = brandImages::getCached,
                    getPhotoBooth = { id -> prevMarkerMap[id] },
                )

                onDispose {
                    clusterer?.map = null
                    clusterer = null
                }
            }
        }

        if (uiState.search != null || uiState.dragLevel != DragLevel.THIRD) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MapSearchBar(
                    query = uiState.search?.keyword,
                    onClick = { onIntent(MapIntent.ClickSearch) },
                    onBack = { onIntent(MapIntent.ClickSearch) },
                    onClear = { onIntent(MapIntent.SearchAction(SearchMapIntent.Close)) },
                )
                if (
                    (uiState.dragLevel == DragLevel.FIRST || uiState.dragLevel == DragLevel.SECOND) &&
                    uiState.isVisibleRefreshButton && uiState.search == null
                ) {
                    MapRefreshChip(
                        onClick = {
                            cameraPositionState.contentBounds?.let { bounds ->
                                onIntent(
                                    MapIntent.ClickRefreshButton(
                                        mapBounds = MapBounds(
                                            southWest = LocLatLng(bounds.southWest.latitude, bounds.southWest.longitude),
                                            northWest = LocLatLng(bounds.northWest.latitude, bounds.northWest.longitude),
                                            northEast = LocLatLng(bounds.northEast.latitude, bounds.northEast.longitude),
                                            southEast = LocLatLng(bounds.southEast.latitude, bounds.southEast.longitude),
                                        ),
                                        center = LocLatLng(
                                            cameraPositionState.position.target.latitude,
                                            cameraPositionState.position.target.longitude,
                                        ),
                                        zoomLevel = cameraPositionState.position.zoom,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }

        if (uiState.search == null) {
            AnchoredDraggablePanel(
                areaRegionName = uiState.areaRegionName,
                brands = uiState.brands,
                displayPhotoBooths = uiState.displayPhotoBooths,
                dragLevel = uiState.dragLevel,
                selectedTab = uiState.selectedTab,
                favoritePhotoBoothSort = uiState.favoritePhotoBoothSort,
                onDragLevelChanged = { onIntent(MapIntent.ChangeDragLevel(it)) },
                onTabSelected = { onIntent(MapIntent.SelectTab(it)) },
                onFavoritePhotoBoothSortSelected = { onIntent(MapIntent.SelectFavoritePhotoBoothSort(it)) },
                isCurrentLocation = uiState.isCameraOnCurrentLocation,
                hasCurrentLocation = LocationPermissionManager.isGrantedLocationPermission(context) && uiState.currentLocLatLng != null,
                showFavoritePhotoBooth = uiState.showFavoritePhotoBooth,
                onClickCurrentLocation = { onIntent(MapIntent.ClickCurrentLocationIcon) },
                onClickShowFavoriteIcon = { onIntent(MapIntent.ClickShowFavoriteIcon) },
                onClickBrand = { onIntent(MapIntent.ClickVerticalBrand(it)) },
                onClickPhotoBoothListItem = { onIntent(MapIntent.ClickPhotoBoothListItem(it)) },
                onClickBoothFavorite = { onIntent(MapIntent.ClickPhotoBoothFavorite(it)) },
                onClickEditBrandOrder = { onIntent(MapIntent.ClickEditBrandOrder) },
            )

            if (uiState.dragLevel == DragLevel.THIRD) {
                ToMapChip(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp),
                    onClick = { onIntent(MapIntent.ClickToMapChip) },
                )
            } else if (uiState.dragLevel == DragLevel.INVISIBLE) {
                uiState.mapMarkers.find { it.isFocused }?.let { focusedPhotoBooth ->
                    PhotoBoothDetailContent(
                        photoBooth = focusedPhotoBooth,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        isFavorite = focusedPhotoBooth.favorite,
                        onClickFavorite = { onIntent(MapIntent.ClickPhotoBoothFavorite(focusedPhotoBooth)) },
                        onClickCloseCard = { onIntent(MapIntent.ClickClosePhotoBoothCard) },
                        onClickCard = {
                            onIntent(MapIntent.ClickPhotoBoothCard(LocLatLng(focusedPhotoBooth.latitude, focusedPhotoBooth.longitude)))
                        },
                        onClickDirection = { onIntent(MapIntent.ClickDirectionIcon) },
                    )
                }
            }
        }
        uiState.search?.takeIf { isVisible }?.let { search ->
            SearchResultOverlay(
                state = search,
                visibleBooths = searchBooths ?: persistentListOf(),
                brands = uiState.brands,
                hasLocationPermission = LocationPermissionManager.isGrantedLocationPermission(context),
                isCurrentLocation = uiState.isCameraOnCurrentLocation,
                onIntent = onIntent,
            )
        }
    }

    if (isVisible && uiState.isShowDirectionBottomSheet) {
        DirectionBottomSheet(
            onDismissRequest = { onIntent(MapIntent.CloseDirectionBottomSheet) },
            onClickDirectionItem = { onIntent(MapIntent.ClickDirectionItem(it)) },
        )
    }

    if (isVisible && uiState.isShowLocationPermissionDialog) {
        SingleButtonAlertDialog(
            title = "위치 권한",
            content = "설정에서 위치 권한을 허용해주세요.",
            buttonText = "확인",
            onDismissRequest = { onIntent(MapIntent.DismissLocationPermissionDialog) },
            onClick = { onIntent(MapIntent.ConfirmLocationPermissionDialog) },
        )
    }

    if (isVisible && uiState.isLoading) {
        LoadingDialog(
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        )
    }
}
