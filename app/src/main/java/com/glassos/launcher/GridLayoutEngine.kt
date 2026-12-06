package com.glassos.launcher

import com.glassos.data.HomeDao
import com.glassos.data.HomeItemEntity
import com.glassos.data.PageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GridPresetOption(
    val cols: Int,
    val rows: Int,
    val title: String,
    val subtitle: String
)

data class PlacedGridItem(
    val item: HomeItemEntity,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int,
    val spanY: Int
)

object GridLayoutEngine {

    val presets: List<GridPresetOption> = listOf(
        GridPresetOption(4, 6, "4 × 6", "4 across · 6 down (Standard)"),
        GridPresetOption(4, 8, "4 × 8", "4 across · 8 down (Full Tall)"),
        GridPresetOption(5, 6, "5 × 6", "5 across · 6 down (Spacious)"),
        GridPresetOption(4, 5, "4 × 5", "4 across · 5 down (Compact)")
    )

    fun itemSpan(item: HomeItemEntity, cols: Int, rows: Int): Pair<Int, Int> {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        return when (item.type) {
            "WIDGET" -> item.spanX.coerceIn(1, safeCols) to item.spanY.coerceIn(1, safeRows)
            "FOLDER" -> item.spanX.coerceIn(1, safeCols) to item.spanY.coerceIn(1, minOf(2, safeRows))
            else -> 1 to 1
        }
    }

    /**
     * Deterministically maps every item on a page to non-overlapping (cellX, cellY, spanX, spanY)
     * coordinates inside the [cols] x [rows] grid while preserving explicit user placements
     * anywhere on the page (including lower rows when middle rows are empty).
     */
    fun resolvePageLayout(
        itemsOnPage: List<HomeItemEntity>,
        cols: Int,
        rows: Int
    ): List<PlacedGridItem> {
        if (itemsOnPage.isEmpty()) return emptyList()
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)

        val occupied = mutableListOf<BooleanArray>()
        fun ensureRow(row: Int) {
            while (occupied.size <= row) {
                occupied.add(BooleanArray(safeCols))
            }
        }
        fun canFit(cx: Int, cy: Int, sx: Int, sy: Int, maxRowExclusive: Int): Boolean {
            if (cx < 0 || cy < 0 || cx + sx > safeCols || cy + sy > maxRowExclusive) return false
            ensureRow(cy + sy - 1)
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    if (occupied[y][x]) return false
                }
            }
            return true
        }
        fun mark(cx: Int, cy: Int, sx: Int, sy: Int) {
            ensureRow(cy + sy - 1)
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    occupied[y][x] = true
                }
            }
        }

        // Widgets first, then folders, then apps, preserving saved order
        val prioritized = itemsOnPage.sortedWith(
            compareBy<HomeItemEntity>(
                {
                    when (it.type) {
                        "WIDGET" -> 0
                        "FOLDER" -> 1
                        else -> 2
                    }
                },
                { it.cellY },
                { it.cellX },
                { it.id }
            )
        )

        val placed = ArrayList<PlacedGridItem>(prioritized.size)
        val unplaced = ArrayList<HomeItemEntity>()

        // Pass 1: honor valid saved (cellX, cellY) inside cols x rows
        for (item in prioritized) {
            val (sx, sy) = itemSpan(item, safeCols, safeRows)
            val cx = item.cellX
            val cy = item.cellY
            if (canFit(cx, cy, sx, sy, safeRows)) {
                mark(cx, cy, sx, sy)
                placed.add(PlacedGridItem(item, cx, cy, sx, sy))
            } else {
                unplaced.add(item)
            }
        }

        // Pass 2: place colliding/overflow items into nearest free slots (first inside safeRows, then overflow below if page is overfull)
        for (item in unplaced) {
            val (sx, sy) = itemSpan(item, safeCols, safeRows)
            var found: Pair<Int, Int>? = null
            var searchMaxRows = safeRows
            while (found == null) {
                outer@ for (y in 0..(searchMaxRows - sy).coerceAtLeast(0)) {
                    for (x in 0..(safeCols - sx)) {
                        if (canFit(x, y, sx, sy, searchMaxRows)) {
                            found = x to y
                            break@outer
                        }
                    }
                }
                if (found == null) searchMaxRows += 2
            }
            val (fx, fy) = found
            mark(fx, fy, sx, sy)
            placed.add(PlacedGridItem(item, fx, fy, sx, sy))
        }

        return placed.sortedWith(compareBy<PlacedGridItem>({ it.cellY }, { it.cellX }, { it.item.id }))
    }

    fun findFirstFreeSlot(
        itemsOnPage: List<HomeItemEntity>,
        cols: Int,
        rows: Int,
        spanX: Int = 1,
        spanY: Int = 1
    ): Pair<Int, Int>? {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        val sx = spanX.coerceIn(1, safeCols)
        val sy = spanY.coerceIn(1, safeRows)
        val placed = resolvePageLayout(itemsOnPage, safeCols, safeRows)
        val occupied = Array(safeRows) { BooleanArray(safeCols) }
        for (p in placed) {
            for (y in p.cellY until (p.cellY + p.spanY).coerceAtMost(safeRows)) {
                for (x in p.cellX until (p.cellX + p.spanX).coerceAtMost(safeCols)) {
                    occupied[y][x] = true
                }
            }
        }
        for (y in 0..(safeRows - sy)) {
            for (x in 0..(safeCols - sx)) {
                var ok = true
                for (dy in 0 until sy) {
                    for (dx in 0 until sx) {
                        if (occupied[y + dy][x + dx]) {
                            ok = false
                            break
                        }
                    }
                    if (!ok) break
                }
                if (ok) return x to y
            }
        }
        return null
    }

    /**
     * Re-balances all non-dock movable items across pages to neatly fill [cols] x [rows]
     * from page 0 onward without overlapping widgets.
     */
    suspend fun reflowAllPages(
        homeDao: HomeDao,
        cols: Int,
        rows: Int
    ) = withContext(Dispatchers.IO) {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        val all = homeDao.getAllItemsOnce()
        if (all.isEmpty()) return@withContext

        val widgetsByPage = all
            .filter { !it.isDock && it.type == "WIDGET" }
            .groupBy { it.pageIndex }

        val movable = all
            .filter { !it.isDock && it.type != "WIDGET" && (it.type == "FOLDER" || it.parentFolderId == null) }
            .sortedWith(compareBy<HomeItemEntity>({ it.pageIndex }, { it.cellY }, { it.cellX }, { it.id }))

        val occupiedByPage = HashMap<Int, Array<BooleanArray>>()
        fun gridForPage(page: Int): Array<BooleanArray> {
            return occupiedByPage.getOrPut(page) {
                val grid = Array(safeRows) { BooleanArray(safeCols) }
                widgetsByPage[page].orEmpty().forEach { w ->
                    val sx = w.spanX.coerceIn(1, safeCols)
                    val sy = w.spanY.coerceIn(1, safeRows)
                    val cx = w.cellX.coerceIn(0, (safeCols - sx).coerceAtLeast(0))
                    val cy = w.cellY.coerceIn(0, (safeRows - sy).coerceAtLeast(0))
                    for (y in cy until (cy + sy).coerceAtMost(safeRows)) {
                        for (x in cx until (cx + sx).coerceAtMost(safeCols)) {
                            grid[y][x] = true
                        }
                    }
                }
                grid
            }
        }

        fun canPlace(grid: Array<BooleanArray>, cx: Int, cy: Int, sx: Int, sy: Int): Boolean {
            if (cx + sx > safeCols || cy + sy > safeRows) return false
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    if (grid[y][x]) return false
                }
            }
            return true
        }

        fun occupy(grid: Array<BooleanArray>, cx: Int, cy: Int, sx: Int, sy: Int) {
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    grid[y][x] = true
                }
            }
        }

        val updated = ArrayList<HomeItemEntity>(movable.size + widgetsByPage.values.sumOf { it.size })
        widgetsByPage.values.flatten().forEach { w ->
            val sx = w.spanX.coerceIn(1, safeCols)
            val sy = w.spanY.coerceIn(1, safeRows)
            val cx = w.cellX.coerceIn(0, (safeCols - sx).coerceAtLeast(0))
            val cy = w.cellY.coerceIn(0, (safeRows - sy).coerceAtLeast(0))
            if (cx != w.cellX || cy != w.cellY || sx != w.spanX || sy != w.spanY) {
                updated.add(w.copy(cellX = cx, cellY = cy, spanX = sx, spanY = sy))
            }
        }

        var highestPage = widgetsByPage.keys.maxOrNull() ?: 0
        for (item in movable) {
            val (sx, sy) = itemSpan(item, safeCols, safeRows)
            var page = 0
            var placedSpot: Triple<Int, Int, Int>? = null
            while (placedSpot == null && page <= 30) {
                val grid = gridForPage(page)
                outer@ for (y in 0..(safeRows - sy)) {
                    for (x in 0..(safeCols - sx)) {
                        if (canPlace(grid, x, y, sx, sy)) {
                            occupy(grid, x, y, sx, sy)
                            placedSpot = Triple(page, x, y)
                            break@outer
                        }
                    }
                }
                if (placedSpot == null) page++
            }
            val (targetPage, tx, ty) = placedSpot ?: Triple(0, 0, 0)
            if (targetPage > highestPage) highestPage = targetPage
            if (item.pageIndex != targetPage || item.cellX != tx || item.cellY != ty || item.spanX != sx || item.spanY != sy) {
                updated.add(item.copy(pageIndex = targetPage, cellX = tx, cellY = ty, spanX = sx, spanY = sy))
            }
        }

        val existingPages = homeDao.getPagesOnce().associateBy { it.pageIndex }
        for (p in 0..highestPage) {
            if (!existingPages.containsKey(p)) {
                homeDao.insertPage(PageEntity(pageIndex = p, hidden = false, sortOrder = p))
            }
        }
        if (updated.isNotEmpty()) {
            homeDao.updateItems(updated)
        }
    }
}
