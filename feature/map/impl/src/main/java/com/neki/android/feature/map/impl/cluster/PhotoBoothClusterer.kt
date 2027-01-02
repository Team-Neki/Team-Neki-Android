package com.neki.android.feature.map.impl.cluster

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import com.naver.maps.geometry.LatLng
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.NaverMap
import com.naver.maps.map.clustering.ClusterMarkerInfo
import com.naver.maps.map.clustering.Clusterer
import com.naver.maps.map.clustering.DefaultClusterMarkerUpdater
import com.naver.maps.map.clustering.DefaultLeafMarkerUpdater
import com.naver.maps.map.clustering.LeafMarkerInfo
import com.naver.maps.map.overlay.Marker
import com.naver.maps.map.overlay.Overlay
import com.naver.maps.map.overlay.OverlayImage
import com.neki.android.core.model.PhotoBooth
import com.neki.android.core.designsystem.R as DesignSystemR

/**
 * PhotoBooth 마커 클러스터링을 위한 Clusterer 빌더
 */
internal object PhotoBoothClusterer {

    private val clusterIconCache = mutableMapOf<Int, OverlayImage>()
    private val leafIconCache = mutableMapOf<Triple<String, Boolean, Boolean>, Pair<OverlayImage, PointF>>()
    private val leafMarkerMap = mutableMapOf<String, Marker>()

    /**
     * @param getBrandImage 브랜드 이미지 캐시에서 이미지를 가져오는 함수
     */
    fun create(
        context: Context,
        naverMap: NaverMap,
        onClusterClick: (LatLngBounds) -> Unit,
        onLeafMarkerClick: (PhotoBooth) -> Unit,
        getBrandImage: (String) -> ImageBitmap?,
        getPhotoBooth: (String) -> PhotoBooth?,
    ): Clusterer<PhotoBoothClusterItem> {
        return Clusterer.ComplexBuilder<PhotoBoothClusterItem>()
            .minClusteringZoom(ClustererConst.MIN_CLUSTERING_ZOOM)
            .maxClusteringZoom(ClustererConst.MAX_CLUSTERING_ZOOM)
            .maxScreenDistance(ClustererConst.MAX_SCREEN_DISTANCE)
            .tagMergeStrategy { cluster ->
                cluster.children.flatMap { child ->
                    when (val tag = child.tag) {
                        is PhotoBooth -> listOf(tag)
                        is List<*> -> tag.filterIsInstance<PhotoBooth>()
                        else -> emptyList()
                    }
                }
            }
            .clusterMarkerUpdater(
                object : DefaultClusterMarkerUpdater() {
                    override fun updateClusterMarker(info: ClusterMarkerInfo, marker: Marker) {
                        val count = info.size
                        val cacheKey = if (count > 99) ClustererConst.CLUSTER_COUNT_THRESHOLD else count
                        val icon = clusterIconCache.getOrPut(cacheKey) {
                            createClusterIcon(context, count)
                        }

                        // 마커는 재사용되기 때문에 줌인/줌아웃 시 marker 속성 초기화
                        marker.apply {
                            this.icon = icon
                            captionText = ""
                            subCaptionText = ""
                            anchor = Marker.DEFAULT_ANCHOR
                            tag = null
                            onClickListener = Overlay.OnClickListener {
                                val photoBooths = info.tag as? List<PhotoBooth> ?: emptyList()
                                if (photoBooths.isNotEmpty()) {
                                    val bounds = LatLngBounds.Builder()
                                        .include(photoBooths.map { LatLng(it.latitude, it.longitude) })
                                        .build()
                                    onClusterClick(bounds)
                                }
                                true
                            }
                        }
                    }
                },
            )
            .leafMarkerUpdater(
                object : DefaultLeafMarkerUpdater() {
                    override fun updateLeafMarker(info: LeafMarkerInfo, marker: Marker) {
                        val id = (info.key as PhotoBoothClusterItem).photoBooth.id
                        val photoBooth = getPhotoBooth(id) ?: return
                        // 마커는 재사용되기 때문에 줌인/줌아웃 시 marker 속성 초기화
                        val (markerIcon, markerAnchor) = getLeafIcon(context, photoBooth, getBrandImage)
                        leafMarkerMap[photoBooth.id] = marker
                        marker.apply {
                            icon = markerIcon
                            captionText = "${photoBooth.brandName}\n${photoBooth.branchName}"
                            subCaptionText = ""
                            anchor = markerAnchor
                            tag = photoBooth
                            onClickListener = Overlay.OnClickListener {
                                onLeafMarkerClick(photoBooth)
                                true
                            }
                        }
                    }
                },
            )
            .build()
            .apply { this.map = naverMap }
    }

    /** 특정 마커의 아이콘만 교체 — Clusterer add/remove 없이 깜빡임 없는 업데이트 **/
    fun updateMarkerIcon(
        context: Context,
        photoBooth: PhotoBooth,
        getBrandImage: (String) -> ImageBitmap?,
    ) {
        val marker = leafMarkerMap[photoBooth.id]?.takeIf { (it.tag as? PhotoBooth)?.id == photoBooth.id } ?: return
        val (markerIcon, markerAnchor) = getLeafIcon(context, photoBooth, getBrandImage)
        marker.icon = markerIcon
        marker.anchor = markerAnchor
        marker.tag = photoBooth
    }

    private fun getLeafIcon(
        context: Context,
        photoBooth: PhotoBooth,
        getBrandImage: (String) -> ImageBitmap?,
    ): Pair<OverlayImage, PointF> {
        val key = Triple(photoBooth.imageUrl, photoBooth.isFocused, photoBooth.favorite)
        leafIconCache[key]?.let { return it }
        val image = getBrandImage(photoBooth.imageUrl)
        val icon = createLeafMarkerIcon(context, image, photoBooth.isFocused, photoBooth.favorite)
        if (image != null || photoBooth.imageUrl.isBlank()) leafIconCache[key] = icon
        return icon
    }

    /** 클러스터 마커 아이콘 생성 (둥근 사각형 배경 + 숫자) **/
    private fun createClusterIcon(context: Context, count: Int): OverlayImage {
        val density = context.resources.displayMetrics.density

        // 배경 크기
        val shadowPadding = ClustererConst.SHADOW_PADDING * density
        val backgroundSize = ClustererConst.CLUSTER_BOX_SIZE * density
        val totalSize = (backgroundSize + shadowPadding * 2).toInt()

        // 비트맵 생성
        val bitmap = createBitmap(totalSize, totalSize)
        val canvas = Canvas(bitmap)

        // 그림자 Paint
        val shadowPaint = Paint().apply {
            isAntiAlias = true
            color = Color.TRANSPARENT
            setShadowLayer(
                ClustererConst.CLUSTER_SHADOW_BLUR * density,
                0f,
                ClustererConst.CLUSTER_SHADOW_OFFSET_Y * density,
                Color.argb((255 * ClustererConst.CLUSTER_SHADOW_ALPHA).toInt(), 0, 0, 0),
            )
        }

        // 배경 Paint
        val backgroundPaint = Paint().apply {
            isAntiAlias = true
            color = ClustererConst.CLUSTER_BACKGROUND_COLOR.toColorInt()
            style = Paint.Style.FILL
        }

        // 테두리 Paint
        val strokePaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            style = Paint.Style.STROKE
            this.strokeWidth = ClustererConst.CLUSTER_STROKE_WIDTH * density
        }

        // 배경 영역
        val backgroundRect = RectF(
            shadowPadding,
            shadowPadding,
            shadowPadding + backgroundSize,
            shadowPadding + backgroundSize,
        )

        val cornerRadius = ClustererConst.CLUSTER_CORNER_RADIUS * density

        // 텍스트 크기 및 Paint 설정
        val textPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = ClustererConst.CLUSTER_TEXT_SIZE * density
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = ResourcesCompat.getFont(context, DesignSystemR.font.pretendard_semibold)
            letterSpacing = ClustererConst.CLUSTER_LETTER_SPACING
        }

        val textX = shadowPadding + backgroundSize / 2
        val textY = shadowPadding + backgroundSize / 2 - (textPaint.ascent() + textPaint.descent()) / 2
        val text = if (count > 99) "99+" else count.toString()

        canvas.apply {
            drawRoundRect(backgroundRect, cornerRadius, cornerRadius, shadowPaint)
            drawRoundRect(backgroundRect, cornerRadius, cornerRadius, backgroundPaint)
            drawRoundRect(backgroundRect, cornerRadius, cornerRadius, strokePaint)
            drawText(text, textX, textY, textPaint)
        }

        return OverlayImage.fromBitmap(bitmap)
    }

    /** 개별 마커 아이콘 생성 — (OverlayImage, 앵커) 반환 **/
    private fun createLeafMarkerIcon(
        context: Context,
        brandImage: ImageBitmap?,
        isFocused: Boolean,
        isFavorite: Boolean,
    ): Pair<OverlayImage, PointF> {
        val density = context.resources.displayMetrics.density
        val imageSize = if (isFocused) ClustererConst.LEAF_FOCUSED_IMAGE_SIZE else ClustererConst.LEAF_NORMAL_IMAGE_SIZE
        val padding = if (isFocused) ClustererConst.LEAF_FOCUSED_PADDING else ClustererConst.LEAF_NORMAL_PADDING
        val cornerRadius = if (isFocused) ClustererConst.LEAF_FOCUSED_CORNER_RADIUS else ClustererConst.LEAF_NORMAL_CORNER_RADIUS
        val triangleHeight = ClustererConst.LEAF_TRIANGLE_HEIGHT
        val shadowPadding = ClustererConst.SHADOW_PADDING

        val bodyWidth = imageSize + padding * 2
        val bodyHeight = imageSize + padding * 2

        val badgeRadius = (if (isFocused) ClustererConst.FAVORITE_BADGE_FOCUSED_SIZE else ClustererConst.FAVORITE_BADGE_SIZE) / 2
        val badgeOverflow = ClustererConst.FAVORITE_BADGE_OVERFLOW
        val extraSpace = if (isFavorite) (badgeOverflow + badgeRadius) else 0f

        // 뱃지가 오른쪽으로 오버되므로 왼쪽에도 동일하게 추가해 비트맵 좌우 대칭 유지 → anchorX = 0.5
        val totalWidth = ((bodyWidth + shadowPadding * 2 + extraSpace * 2) * density).toInt()
        val totalHeight = ((bodyHeight + triangleHeight + shadowPadding + extraSpace) * density).toInt()

        val bitmap = createBitmap(totalWidth, totalHeight)
        val canvas = Canvas(bitmap)

        val offsetX = (shadowPadding + extraSpace) * density
        val offsetY = shadowPadding * density / 2 + extraSpace * density

        // 그림자 Paint
        val shadowPaint = Paint().apply {
            isAntiAlias = true
            color = Color.TRANSPARENT
            setShadowLayer(
                ClustererConst.LEAF_SHADOW_BLUR * density,
                0f,
                ClustererConst.LEAF_SHADOW_OFFSET_Y * density,
                Color.argb((255 * ClustererConst.LEAF_SHADOW_ALPHA).toInt(), 0, 0, 0),
            )
        }

        val bodyRect = RectF(
            offsetX,
            offsetY,
            offsetX + bodyWidth * density,
            offsetY + bodyHeight * density,
        )

        // 배경 사각형 (둥근 모서리)
        val backgroundPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
            if (isFocused) {
                shader = LinearGradient(
                    0f,
                    offsetY,
                    0f,
                    offsetY + bodyHeight * density,
                    ClustererConst.LEAF_FOCUSED_GRADIENT_START.toColorInt(),
                    ClustererConst.LEAF_FOCUSED_GRADIENT_END.toColorInt(),
                    Shader.TileMode.CLAMP,
                )
            } else {
                color = Color.WHITE
            }
        }

        // 삼각형 꼬리
        val trianglePath = Path().apply {
            val triangleWidth = ClustererConst.LEAF_TRIANGLE_WIDTH * density
            val startX = offsetX + (bodyWidth * density - triangleWidth) / 2
            val topY = offsetY + bodyHeight * density - 1
            moveTo(startX, topY)
            lineTo(startX + triangleWidth, topY)
            lineTo(offsetX + bodyWidth * density / 2, offsetY + bodyHeight * density + triangleHeight * density)
            close()
        }
        canvas.apply {
            drawRoundRect(bodyRect, cornerRadius * density, cornerRadius * density, shadowPaint)
            drawRoundRect(bodyRect, cornerRadius * density, cornerRadius * density, backgroundPaint)
            drawPath(trianglePath, shadowPaint)
            drawPath(trianglePath, backgroundPaint)
        }

        // 브랜드 이미지
        val imageLeft = offsetX + padding * density
        val imageTop = offsetY + padding * density
        val imageRight = imageLeft + imageSize * density
        val imageBottom = imageTop + imageSize * density
        val imageRadius = (if (isFocused) ClustererConst.LEAF_FOCUSED_IMAGE_RADIUS else ClustererConst.LEAF_NORMAL_IMAGE_RADIUS) * density

        if (brandImage != null) {
            val imagePaint = Paint().apply { isAntiAlias = true }
            val srcBitmap = brandImage.asAndroidBitmap()

            // 이미지 둥근 모서리 클리핑
            val imagePath = Path().apply {
                addRoundRect(
                    RectF(imageLeft, imageTop, imageRight, imageBottom),
                    imageRadius,
                    imageRadius,
                    Path.Direction.CW,
                )
            }
            canvas.withClip(imagePath) {
                drawBitmap(
                    srcBitmap,
                    null,
                    RectF(imageLeft, imageTop, imageRight, imageBottom),
                    imagePaint,
                )
            }
        } else {
            // brandImage가 null인 경우 empty 마커 노출
            val drawable = ContextCompat.getDrawable(context, DesignSystemR.drawable.icon_photo_booth_empty)
            drawable?.let {
                val imagePath = Path().apply {
                    addRoundRect(
                        RectF(imageLeft, imageTop, imageRight, imageBottom),
                        imageRadius,
                        imageRadius,
                        Path.Direction.CW,
                    )
                }
                canvas.withClip(imagePath) {
                    it.setBounds(
                        imageLeft.toInt(),
                        imageTop.toInt(),
                        imageRight.toInt(),
                        imageBottom.toInt(),
                    )
                    it.draw(this)
                }
            }
        }

        if (isFavorite) drawFavoriteBadge(context, canvas, bodyRect, isFocused, density)

        val anchorX = (offsetX + bodyWidth * density / 2) / totalWidth
        val anchorY = (offsetY + bodyHeight * density + triangleHeight * density) / totalHeight
        return Pair(OverlayImage.fromBitmap(bitmap), PointF(anchorX, anchorY))
    }

    private fun drawFavoriteBadge(
        context: Context,
        canvas: Canvas,
        bodyRect: RectF,
        isFocused: Boolean,
        density: Float,
    ) {
        val badgeSize = (if (isFocused) ClustererConst.FAVORITE_BADGE_FOCUSED_SIZE else ClustererConst.FAVORITE_BADGE_SIZE) * density
        val heartSize = (if (isFocused) ClustererConst.FAVORITE_HEART_FOCUSED_SIZE else ClustererConst.FAVORITE_HEART_SIZE) * density
        val strokeWidth = ClustererConst.FAVORITE_BADGE_STROKE_WIDTH * density

        val badgeOverflow = ClustererConst.FAVORITE_BADGE_OVERFLOW * density
        val badgeCx = bodyRect.right - badgeSize / 2 + badgeOverflow
        val badgeCy = bodyRect.top + badgeSize / 2 - badgeOverflow

        canvas.drawCircle(badgeCx, badgeCy, badgeSize / 2, Paint().apply {
            isAntiAlias = true
            color = ClustererConst.FAVORITE_BADGE_COLOR.toColorInt()
            style = Paint.Style.FILL
        })

        canvas.drawCircle(badgeCx, badgeCy, badgeSize / 2 - strokeWidth / 2, Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        })

        ContextCompat.getDrawable(context, DesignSystemR.drawable.icon_heart_filled)?.let {
            it.setBounds(
                (badgeCx - heartSize / 2).toInt(),
                (badgeCy - heartSize / 2).toInt(),
                (badgeCx + heartSize / 2).toInt(),
                (badgeCy + heartSize / 2).toInt(),
            )
            it.draw(canvas)
        }
    }
}
