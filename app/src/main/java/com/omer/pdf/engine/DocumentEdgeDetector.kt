package com.omer.pdf.engine

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Fast, 100% on-device Computer Vision Document Quad Detector (Adobe Scan style).
 * Works both in real-time on CameraX YUV_420_888 preview frames (~12-20ms) and on full-color Bitmaps.
 * Always returns corners strictly ordered [Top-Left, Top-Right, Bottom-Right, Bottom-Left] in upright space.
 */
object DocumentEdgeDetector {

    private data class Pt(val x: Float, val y: Float)

    /**
     * Detects document corners from a live CameraX ImageProxy (Y luminance plane),
     * rotating pixels into upright screen orientation first so coordinates match the preview 1:1.
     */
    fun detectFromImageProxy(
        image: ImageProxy,
        prior: List<NormalizedPoint>? = null,
        minScore: Float = DEFAULT_MIN_SCORE
    ): List<NormalizedPoint>? {
        val plane = image.planes.firstOrNull() ?: return null
        val srcW = image.width
        val srcH = image.height
        if (srcW < 32 || srcH < 32) return null

        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val buf = plane.buffer
        val limit = buf.limit()
        val rot = ((image.imageInfo.rotationDegrees % 360) + 360) % 360

        // Downsample to ~320px on longest side. Each output pixel is a BOX AVERAGE of its source block
        // (plain point-sampling aliases text/grain into random edges -> the quad used to jump frame to frame).
        val step = (max(srcW, srcH) / 320).coerceAtLeast(1)
        val sampledW = srcW / step
        val sampledH = srcH / step
        if (sampledW < 24 || sampledH < 24) return null
        val sub = min(step, 3) // at most 3x3 taps per output pixel (fast)
        val subStride = (step / sub).coerceAtLeast(1)

        val outW = if (rot == 90 || rot == 270) sampledH else sampledW
        val outH = if (rot == 90 || rot == 270) sampledW else sampledH
        val gray = IntArray(outW * outH)

        for (sy in 0 until sampledH) {
            val baseY = sy * step
            for (sx in 0 until sampledW) {
                val baseX = sx * step
                var acc = 0
                var n = 0
                for (j in 0 until sub) {
                    val rowOff = (baseY + j * subStride) * rowStride
                    for (i in 0 until sub) {
                        val idx = rowOff + (baseX + i * subStride) * pixelStride
                        if (idx in 0 until limit) {
                            acc += buf.get(idx).toInt() and 0xFF
                            n++
                        }
                    }
                }
                val lum = if (n > 0) acc / n else 0
                val dx: Int
                val dy: Int
                when (rot) {
                    90 -> { dx = sampledH - 1 - sy; dy = sx }
                    180 -> { dx = sampledW - 1 - sx; dy = sampledH - 1 - sy }
                    270 -> { dx = sy; dy = sampledW - 1 - sx }
                    else -> { dx = sx; dy = sy }
                }
                gray[dy * outW + dx] = lum
            }
        }
        return detectQuadFromGrayscale(gray, outW, outH, prior, minScore)
    }

    /**
     * High-precision document quad detection on an upright Bitmap (used right after capture or gallery import).
     */
    fun detectFromBitmap(bitmap: Bitmap): List<NormalizedPoint>? {
        val maxDim = 420
        val scale = min(1f, maxDim.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1))
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(32)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(32)
        val small = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()

        val gray = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            // Boost brightness contrast against colored/wooden backgrounds (paper has low chroma & high value)
            val maxCh = max(r, max(g, b))
            val minCh = min(r, min(g, b))
            val satPenalty = ((maxCh - minCh) * 45) / 255
            val lum = ((r * 77 + g * 150 + b * 29) shr 8)
            gray[i] = (lum - satPenalty).coerceIn(0, 255)
        }
        return detectQuadFromGrayscale(gray, w, h, null, DEFAULT_MIN_SCORE)
    }

    private const val DEFAULT_MIN_SCORE = 1.15f

    private fun detectQuadFromGrayscale(
        rawGray: IntArray,
        w: Int,
        h: Int,
        prior: List<NormalizedPoint>?,
        minScore: Float
    ): List<NormalizedPoint>? {
        // 1. 3x3 smoothing to remove text/grain noise
        val smooth = IntArray(w * h)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                var s = 0
                for (dy in -1..1) {
                    val ro = (y + dy) * w + x
                    s += rawGray[ro - 1] + rawGray[ro] + rawGray[ro + 1]
                }
                smooth[y * w + x] = s / 9
            }
        }
        for (x in 0 until w) {
            smooth[x] = rawGray[x]
            smooth[(h - 1) * w + x] = rawGray[(h - 1) * w + x]
        }
        for (y in 0 until h) {
            smooth[y * w] = rawGray[y * w]
            smooth[y * w + (w - 1)] = rawGray[y * w + (w - 1)]
        }

        // 2. Compute Sobel edge magnitude map
        val grad = IntArray(w * h)
        var gradSum = 0L
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val tl = smooth[(y - 1) * w + (x - 1)]
                val tc = smooth[(y - 1) * w + x]
                val tr = smooth[(y - 1) * w + (x + 1)]
                val ml = smooth[y * w + (x - 1)]
                val mr = smooth[y * w + (x + 1)]
                val bl = smooth[(y + 1) * w + (x - 1)]
                val bc = smooth[(y + 1) * w + x]
                val br = smooth[(y + 1) * w + (x + 1)]

                val gx = (tr + 2 * mr + br) - (tl + 2 * ml + bl)
                val gy = (bl + 2 * bc + br) - (tl + 2 * tc + tr)
                val mag = (abs(gx) + abs(gy)).coerceAtMost(1020)
                grad[y * w + x] = mag
                gradSum += mag
            }
        }
        val meanGrad = (gradSum / (w * h).coerceAtLeast(1)).toFloat()

        val candidates = mutableListOf<List<Pt>>()

        // Strategy A: Paper Luminance Segmentation (Otsu + Center-vs-Rim Adaptive Threshold)
        val otsu = computeOtsuThreshold(smooth)
        val centerMean = regionMean(smooth, w, (w * 0.32f).toInt(), (h * 0.32f).toInt(), (w * 0.68f).toInt(), (h * 0.68f).toInt())
        val rimMean = rimMean(smooth, w, h)

        val thresholds = buildList {
            add(otsu)
            if (centerMean > rimMean + 12) {
                add(((centerMean * 0.62f + rimMean * 0.38f)).roundToInt())
                add(((centerMean * 0.75f + rimMean * 0.25f)).roundToInt())
            }
        }.distinct()

        for (th in thresholds) {
            val mask = BooleanArray(w * h) { i -> smooth[i] >= th }
            extractLargestCenterComponentQuad(mask, w, h)?.let { candidates.add(it) }
        }

        // Strategy B: Strong-Edge Hull Candidate (handles colored documents or white paper on light tables)
        val edgeThresh = max(48f, meanGrad * 2.35f).roundToInt()
        extractEdgeQuadCandidate(grad, w, h, edgeThresh)?.let { candidates.add(it) }

        // Pick the highest-scoring valid convex quadrilateral.
        // When we are already tracking a page (prior != null), candidates that agree with it get a bonus,
        // so the detector stops flip-flopping between two strategies on consecutive frames.
        var bestQuad: List<Pt>? = null
        var bestScore = -1f

        for (cand in candidates) {
            val ordered = orderCornersUpright(cand) ?: continue
            val snapped = snapQuadToStrongestEdges(ordered, grad, w, h)
            val finalOrdered = orderCornersUpright(snapped) ?: continue
            if (!isPlausibleDocumentQuad(finalOrdered, w, h)) continue

            var score = scoreQuadOnEdges(finalOrdered, grad, w, h, meanGrad)
            if (prior != null && prior.size == 4) {
                val asNorm = finalOrdered.map { NormalizedPoint(it.x / w, it.y / h) }
                val d = maxCornerDelta(alignToReference(asNorm, prior), prior)
                if (d < 0.06f) score *= 1.18f
            }
            if (score > bestScore) {
                bestScore = score
                bestQuad = finalOrdered
            }
        }

        if (bestQuad == null || bestScore < minScore) return null

        return bestQuad.map { p ->
            NormalizedPoint(
                (p.x / w.toFloat()).coerceIn(0.005f, 0.995f),
                (p.y / h.toFloat()).coerceIn(0.005f, 0.995f)
            )
        }
    }

    /**
     * Finds the largest connected component overlapping the center of the view, computes its convex hull,
     * and fits the 4-corner quadrilateral maximizing enclosed area.
     */
    private fun extractLargestCenterComponentQuad(mask: BooleanArray, w: Int, h: Int): List<Pt>? {
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var bestBoundary: List<Pt>? = null
        var bestArea = 0

        val minX = (w * 0.25f).toInt()
        val maxX = (w * 0.75f).toInt()
        val minY = (h * 0.25f).toInt()
        val maxY = (h * 0.75f).toInt()

        for (sy in minY..maxY step 4) {
            for (sx in minX..maxX step 4) {
                val start = sy * w + sx
                if (!mask[start] || visited[start]) continue

                var qHead = 0
                var qTail = 0
                queue[qTail++] = start
                visited[start] = true
                val boundary = ArrayList<Pt>(512)
                var area = 0
                var touchesFrameBorder = 0

                while (qHead < qTail) {
                    val cur = queue[qHead++]
                    area++
                    val cx = cur % w
                    val cy = cur / w

                    if (cx <= 1 || cx >= w - 2 || cy <= 1 || cy >= h - 2) {
                        touchesFrameBorder++
                        boundary.add(Pt(cx.toFloat(), cy.toFloat()))
                        continue
                    }

                    val n1 = cur - 1
                    val n2 = cur + 1
                    val n3 = cur - w
                    val n4 = cur + w

                    var isBorder = false
                    if (mask[n1]) { if (!visited[n1]) { visited[n1] = true; queue[qTail++] = n1 } } else isBorder = true
                    if (mask[n2]) { if (!visited[n2]) { visited[n2] = true; queue[qTail++] = n2 } } else isBorder = true
                    if (mask[n3]) { if (!visited[n3]) { visited[n3] = true; queue[qTail++] = n3 } } else isBorder = true
                    if (mask[n4]) { if (!visited[n4]) { visited[n4] = true; queue[qTail++] = n4 } } else isBorder = true

                    if (isBorder) {
                        boundary.add(Pt(cx.toFloat(), cy.toFloat()))
                    }
                }

                val areaFrac = area.toFloat() / (w * h)
                // Ignore tiny specks (< 8%) or full-screen washout (> 94% touching entire border)
                if (area > bestArea && areaFrac in 0.08f..0.94f && touchesFrameBorder < (w + h) * 1.4f) {
                    bestArea = area
                    bestBoundary = boundary
                }
            }
        }

        val pts = bestBoundary ?: return null
        if (pts.size < 16) return null
        val hull = convexHull(pts)
        return fitFourCornersOnHull(hull)
    }

    /**
     * Fallback edge-contour quad detector for white paper on bright/white surfaces:
     * Sweeps inward from all 4 sides looking for coherent high-gradient boundary lines.
     */
    private fun extractEdgeQuadCandidate(grad: IntArray, w: Int, h: Int, edgeThresh: Int): List<Pt>? {
        val marginX = (w * 0.03f).toInt().coerceAtLeast(2)
        val marginY = (h * 0.03f).toInt().coerceAtLeast(2)
        val edgePts = ArrayList<Pt>(512)

        // Horizontal sweeps (left->right and right->left)
        for (y in marginY until h - marginY step 3) {
            for (x in marginX until w / 2) {
                if (grad[y * w + x] >= edgeThresh) { edgePts.add(Pt(x.toFloat(), y.toFloat())); break }
            }
            for (x in (w - 1 - marginX) downTo w / 2) {
                if (grad[y * w + x] >= edgeThresh) { edgePts.add(Pt(x.toFloat(), y.toFloat())); break }
            }
        }
        // Vertical sweeps (top->bottom and bottom->top)
        for (x in marginX until w - marginX step 3) {
            for (y in marginY until h / 2) {
                if (grad[y * w + x] >= edgeThresh) { edgePts.add(Pt(x.toFloat(), y.toFloat())); break }
            }
            for (y in (h - 1 - marginY) downTo h / 2) {
                if (grad[y * w + x] >= edgeThresh) { edgePts.add(Pt(x.toFloat(), y.toFloat())); break }
            }
        }

        if (edgePts.size < 24) return null
        val hull = convexHull(edgePts)
        return fitFourCornersOnHull(hull)
    }

    private fun convexHull(points: List<Pt>): List<Pt> {
        if (points.size <= 4) return points
        val sorted = points.sortedWith(compareBy<Pt> { it.x }.thenBy { it.y })
        val lower = ArrayList<Pt>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0f) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(p)
        }
        val upper = ArrayList<Pt>()
        for (i in sorted.indices.reversed()) {
            val p = sorted[i]
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0f) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(p)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    /**
     * Finds the 4 vertices on a convex hull that form the maximum-area inscribed quadrilateral.
     */
    private fun fitFourCornersOnHull(hull: List<Pt>): List<Pt>? {
        if (hull.size < 4) return null
        if (hull.size == 4) return hull

        // Subsample hull to at most 40 vertices for fast O(N^3) / iterative max-area quad search
        val ring = if (hull.size > 40) {
            val step = hull.size.toFloat() / 40f
            List(40) { idx -> hull[(idx * step).toInt().coerceIn(0, hull.lastIndex)] }
        } else hull

        val n = ring.size
        var idx0 = 0
        var idx1 = n / 4
        var idx2 = n / 2
        var idx3 = (3 * n) / 4

        // Coordinate ascent over the 4 vertices on the convex polygon — converges to optimal 4-gon in 3 passes
        repeat(4) {
            idx0 = bestVertexBetween(ring, idx3, idx1, idx1, idx2, idx3)
            idx1 = bestVertexBetween(ring, idx0, idx2, idx2, idx3, idx0)
            idx2 = bestVertexBetween(ring, idx1, idx3, idx3, idx0, idx1)
            idx3 = bestVertexBetween(ring, idx2, idx0, idx0, idx1, idx2)
        }
        return listOf(ring[idx0], ring[idx1], ring[idx2], ring[idx3])
    }

    private fun bestVertexBetween(ring: List<Pt>, after: Int, before: Int, b: Int, c: Int, d: Int): Int {
        val n = ring.size
        var bestIdx = (after + 1) % n
        var bestA = -1f
        var k = (after + 1) % n
        while (k != before) {
            val a = quadArea(ring[k], ring[b], ring[c], ring[d])
            if (a > bestA) {
                bestA = a
                bestIdx = k
            }
            k = (k + 1) % n
        }
        return bestIdx
    }

    /**
     * Refines each of the 4 edges along perpendicular profiles (±5px) to snap tightly onto the crisp paper edge.
     */
    private fun snapQuadToStrongestEdges(quad: List<Pt>, grad: IntArray, w: Int, h: Int): List<Pt> {
        // Adjust each edge's offset slightly along its normal toward peak gradient
        val shiftedLines = Array(4) { i ->
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len

            var bestShift = 0
            var bestSum = -1
            for (shift in -5..5) {
                var sum = 0
                val samples = 20
                for (s in 2 until samples - 2) {
                    val t = s.toFloat() / samples
                    val px = (a.x + dx * t + nx * shift).roundToInt()
                    val py = (a.y + dy * t + ny * shift).roundToInt()
                    if (px in 1 until w - 1 && py in 1 until h - 1) {
                        sum += grad[py * w + px]
                    }
                }
                if (sum > bestSum) {
                    bestSum = sum
                    bestShift = shift
                }
            }
            Pair(Pt(a.x + nx * bestShift, a.y + ny * bestShift), Pt(b.x + nx * bestShift, b.y + ny * bestShift))
        }

        val refined = ArrayList<Pt>(4)
        for (i in 0..3) {
            val prev = shiftedLines[(i + 3) % 4]
            val curr = shiftedLines[i]
            val inter = intersectLines(prev.first, prev.second, curr.first, curr.second) ?: quad[i]
            refined.add(Pt(inter.x.coerceIn(1f, w - 2f), inter.y.coerceIn(1f, h - 2f)))
        }
        return refined
    }

    private fun intersectLines(p1: Pt, p2: Pt, p3: Pt, p4: Pt): Pt? {
        val d = (p1.x - p2.x) * (p3.y - p4.y) - (p1.y - p2.y) * (p3.x - p4.x)
        if (abs(d) < 1e-4f) return null
        val t = ((p1.x - p3.x) * (p3.y - p4.y) - (p1.y - p3.y) * (p3.x - p4.x)) / d
        return Pt(p1.x + t * (p2.x - p1.x), p1.y + t * (p2.y - p1.y))
    }

    /**
     * Orders 4 points clockwise as [Top-Left, Top-Right, Bottom-Right, Bottom-Left].
     * The old version sorted by Y then X, which flips corner indices whenever the page is tilted ~45°
     * (two corners with almost the same Y) -> the live outline "twisted" and jumped. Sorting by angle
     * around the centroid is stable for any rotation.
     */
    private fun orderCornersUpright(pts: List<Pt>): List<Pt>? {
        if (pts.size != 4) return null
        val cx = pts.sumOf { it.x.toDouble() } / 4.0
        val cy = pts.sumOf { it.y.toDouble() } / 4.0
        // Screen space (y down): ascending atan2 walks clockwise TL -> TR -> BR -> BL
        val sorted = pts.sortedBy { atan2(it.y - cy, it.x - cx) }
        var start = 0
        var bestSum = Float.MAX_VALUE
        for (i in 0..3) {
            val sum = sorted[i].x + sorted[i].y
            if (sum < bestSum) { bestSum = sum; start = i }
        }
        return List(4) { k -> sorted[(start + k) % 4] }
    }

    /** Public: orders any 4 normalized corners clockwise starting at top-left (also fixes crossed/twisted manual crops). */
    fun orderCorners(points: List<NormalizedPoint>): List<NormalizedPoint> {
        if (points.size != 4) return points
        return orderCornersUpright(points.map { Pt(it.x, it.y) })!!.map { NormalizedPoint(it.x, it.y) }
    }

    /**
     * Cyclically rotates [next] so its corner indices match [reference] as closely as possible.
     * Prevents corner-index swaps between frames from making the outline spin or jump.
     */
    fun alignToReference(next: List<NormalizedPoint>, reference: List<NormalizedPoint>): List<NormalizedPoint> {
        if (next.size != 4 || reference.size != 4) return next
        var bestShift = 0
        var bestCost = Float.MAX_VALUE
        for (shift in 0..3) {
            var cost = 0f
            for (i in 0..3) {
                val a = next[(i + shift) % 4]
                val b = reference[i]
                cost += hypot(a.x - b.x, a.y - b.y)
            }
            if (cost < bestCost) { bestCost = cost; bestShift = shift }
        }
        return if (bestShift == 0) next else List(4) { i -> next[(i + bestShift) % 4] }
    }

    private fun isPlausibleDocumentQuad(q: List<Pt>, w: Int, h: Int): Boolean {
        val area = quadArea(q[0], q[1], q[2], q[3])
        val frameArea = (w * h).toFloat()
        if (area < frameArea * 0.08f || area > frameArea * 0.95f) return false

        // Convexity & interior angle check (42°..142°)
        for (i in 0..3) {
            val prev = q[(i + 3) % 4]
            val curr = q[i]
            val next = q[(i + 1) % 4]
            val v1x = prev.x - curr.x
            val v1y = prev.y - curr.y
            val v2x = next.x - curr.x
            val v2y = next.y - curr.y
            val l1 = hypot(v1x, v1y)
            val l2 = hypot(v2x, v2y)
            if (l1 < min(w, h) * 0.12f || l2 < min(w, h) * 0.12f) return false

            // Clockwise screen-space cross product must be consistent
            val cr = (next.x - curr.x) * (prev.y - curr.y) - (next.y - curr.y) * (prev.x - curr.x)
            if (cr <= 0f) return false

            val cosAng = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
            val deg = Math.toDegrees(acos(cosAng.toDouble()))
            if (deg < 42.0 || deg > 142.0) return false
        }
        return true
    }

    private fun scoreQuadOnEdges(q: List<Pt>, grad: IntArray, w: Int, h: Int, meanGrad: Float): Float {
        var edgeStrength = 0f
        var sampleCount = 0
        for (i in 0..3) {
            val a = q[i]
            val b = q[(i + 1) % 4]
            val steps = 32
            for (s in 1 until steps) {
                val t = s.toFloat() / steps
                val px = (a.x + (b.x - a.x) * t).roundToInt()
                val py = (a.y + (b.y - a.y) * t).roundToInt()
                if (px in 1 until w - 1 && py in 1 until h - 1) {
                    // Take max gradient in a 3x3 neighborhood around edge point
                    var localMax = 0
                    for (dy in -1..1) {
                        for (dx in -1..1) {
                            val g = grad[(py + dy) * w + (px + dx)]
                            if (g > localMax) localMax = g
                        }
                    }
                    edgeStrength += localMax
                    sampleCount++
                }
            }
        }
        val avgEdge = if (sampleCount > 0) edgeStrength / sampleCount else 0f
        val areaFrac = quadArea(q[0], q[1], q[2], q[3]) / (w * h).toFloat()
        // Reward crisp border gradients + reasonable document framing size
        return (avgEdge / meanGrad.coerceAtLeast(12f)) * (0.65f + 0.55f * sqrt(areaFrac))
    }

    private fun cross(o: Pt, a: Pt, b: Pt): Float =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    private fun quadArea(a: Pt, b: Pt, c: Pt, d: Pt): Float {
        return 0.5f * abs(
            (a.x * b.y - b.x * a.y) +
                (b.x * c.y - c.x * b.y) +
                (c.x * d.y - d.x * c.y) +
                (d.x * a.y - a.x * d.y)
        )
    }

    private fun computeOtsuThreshold(gray: IntArray): Int {
        val hist = IntArray(256)
        for (v in gray) hist[v.coerceIn(0, 255)]++
        val total = gray.size
        var sum = 0.0
        for (i in 0..255) sum += i * hist[i]

        var sumB = 0.0
        var wB = 0
        var varMax = 0.0
        var threshold = 128

        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t * hist[t]
            val mB = sumB / wB
            val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF.toDouble() * (mB - mF) * (mB - mF)
            if (between > varMax) {
                varMax = between
                threshold = t
            }
        }
        return threshold
    }

    private fun regionMean(gray: IntArray, stride: Int, x0: Int, y0: Int, x1: Int, y1: Int): Int {
        var s = 0L
        var n = 0
        for (y in y0 until y1 step 2) {
            for (x in x0 until x1 step 2) {
                s += gray[y * stride + x]
                n++
            }
        }
        return if (n > 0) (s / n).toInt() else 128
    }

    private fun rimMean(gray: IntArray, w: Int, h: Int): Int {
        var s = 0L
        var n = 0
        val padX = (w * 0.05f).toInt().coerceAtLeast(2)
        val padY = (h * 0.05f).toInt().coerceAtLeast(2)
        for (x in 0 until w step 2) {
            for (y in 0 until padY) { s += gray[y * w + x]; n++ }
            for (y in (h - padY) until h) { s += gray[y * w + x]; n++ }
        }
        for (y in padY until (h - padY) step 2) {
            for (x in 0 until padX) { s += gray[y * w + x]; n++ }
            for (x in (w - padX) until w) { s += gray[y * w + x]; n++ }
        }
        return if (n > 0) (s / n).toInt() else 96
    }

    /**
     * Smoothly interpolates previous live quad with newly detected quad (Adobe Scan silk-smooth tracking).
     */
    fun smoothCorners(prev: List<NormalizedPoint>?, next: List<NormalizedPoint>, alpha: Float = 0.38f): List<NormalizedPoint> {
        if (prev == null || prev.size != 4) return next
        return List(4) { i ->
            NormalizedPoint(
                x = prev[i].x + (next[i].x - prev[i].x) * alpha,
                y = prev[i].y + (next[i].y - prev[i].y) * alpha
            )
        }
    }

    /**
     * Measures maximum corner movement between two quads (in normalized units) to trigger Auto-Capture when steady.
     */
    fun maxCornerDelta(a: List<NormalizedPoint>?, b: List<NormalizedPoint>?): Float {
        if (a == null || b == null || a.size != 4 || b.size != 4) return 1f
        var maxD = 0f
        for (i in 0..3) {
            val d = hypot(a[i].x - b[i].x, a[i].y - b[i].y)
            if (d > maxD) maxD = d
        }
        return maxD
    }
}

/**
 * Temporal stabilizer for the live camera outline (fixes the "shaking / hallucinating" frame):
 *  - Acquire: a quad must appear consistently for several frames before it is shown (kills one-frame ghosts).
 *  - Track: each new detection is index-aligned to the current quad, outliers (sudden jumps) are ignored,
 *    a median over the last frames removes noise, and a small dead-band keeps it perfectly still when the phone is still.
 *  - Re-acquire: if the page really moved, the new position must be consistent for a few frames, then we jump to it.
 *  - Hold: brief detection drop-outs keep the last quad instead of blinking off.
 * Not thread-safe: call only from the single analysis thread.
 */
class LiveQuadTracker(
    private val acquireFrames: Int = 3,
    private val reacquireFrames: Int = 4,
    private val holdMissFrames: Int = 8,
    private val jumpThreshold: Float = 0.10f,
    private val consistencyThreshold: Float = 0.05f,
    private val historySize: Int = 5,
    private val deadBand: Float = 0.0035f
) {
    private var tracked: List<NormalizedPoint>? = null
    private val history = ArrayDeque<List<NormalizedPoint>>()
    private var candidate: List<NormalizedPoint>? = null
    private var candidateCount = 0
    private var misses = 0

    /** Current stable quad (null = nothing confidently found). */
    val current: List<NormalizedPoint>? get() = tracked
    val isTracking: Boolean get() = tracked != null

    fun reset() {
        tracked = null
        history.clear()
        candidate = null
        candidateCount = 0
        misses = 0
    }

    fun update(rawDetection: List<NormalizedPoint>?): List<NormalizedPoint>? {
        if (rawDetection == null || rawDetection.size != 4) {
            misses++
            candidateCount = 0
            candidate = null
            if (misses > holdMissFrames) {
                tracked = null
                history.clear()
            }
            return tracked
        }
        misses = 0
        val cur = tracked

        if (cur == null) {
            // ---- Acquisition phase ----
            val aligned = candidate?.let { DocumentEdgeDetector.alignToReference(rawDetection, it) } ?: rawDetection
            val c = candidate
            if (c != null && DocumentEdgeDetector.maxCornerDelta(c, aligned) < consistencyThreshold) {
                candidateCount++
                candidate = lerpQuad(c, aligned, 0.5f)
            } else {
                candidate = aligned
                candidateCount = 1
            }
            if (candidateCount >= acquireFrames) {
                tracked = candidate
                history.clear()
                history.addLast(candidate!!)
                candidate = null
                candidateCount = 0
            }
            return tracked
        }

        // ---- Tracking phase ----
        val aligned = DocumentEdgeDetector.alignToReference(rawDetection, cur)
        val jump = DocumentEdgeDetector.maxCornerDelta(cur, aligned)
        if (jump > jumpThreshold) {
            // Possible outlier or the page really moved: require consistency before jumping.
            val c = candidate
            if (c != null && DocumentEdgeDetector.maxCornerDelta(c, aligned) < consistencyThreshold) {
                candidateCount++
                candidate = lerpQuad(c, aligned, 0.5f)
            } else {
                candidate = aligned
                candidateCount = 1
            }
            if (candidateCount >= reacquireFrames) {
                tracked = candidate
                history.clear()
                history.addLast(candidate!!)
                candidate = null
                candidateCount = 0
            }
            return tracked
        }
        candidate = null
        candidateCount = 0

        history.addLast(aligned)
        while (history.size > historySize) history.removeFirst()
        val median = medianQuad(history.toList())

        tracked = List(4) { i ->
            val p = cur[i]
            val m = median[i]
            val d = hypot(m.x - p.x, m.y - p.y)
            if (d < deadBand) {
                p
            } else {
                // Bigger real motion -> follow faster; small noise -> follow slowly
                val alpha = (d * 9f).coerceIn(0.22f, 0.75f)
                NormalizedPoint(p.x + (m.x - p.x) * alpha, p.y + (m.y - p.y) * alpha)
            }
        }
        return tracked
    }

    private fun lerpQuad(a: List<NormalizedPoint>, b: List<NormalizedPoint>, t: Float): List<NormalizedPoint> =
        List(4) { i -> NormalizedPoint(a[i].x + (b[i].x - a[i].x) * t, a[i].y + (b[i].y - a[i].y) * t) }

    private fun medianQuad(list: List<List<NormalizedPoint>>): List<NormalizedPoint> =
        List(4) { i ->
            val xs = list.map { it[i].x }.sorted()
            val ys = list.map { it[i].y }.sorted()
            NormalizedPoint(xs[xs.size / 2], ys[ys.size / 2])
        }
}
