package com.glassos.launcher

import com.glassos.data.FolderEntity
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
            "FOLDER" -> item.spanX.coerceIn(1, safeCols) to item.spanY.coerceIn(1, minOf(4, safeRows))
            else -> 1 to 1
        }
    }

    /**
     * Deterministically maps items on a single page inside strict [cols] x [rows] screen bounds.
     * Any items that cannot fit without exceeding [rows] are returned in [OverflowLayoutResult.overflow]
     * so callers can spill them onto side horizontal pages instead of stacking below the screen.
     */
    data class OverflowLayoutResult(
        val placed: List<PlacedGridItem>,
        val overflow: List<HomeItemEntity>
    )

    fun resolvePageLayoutClamped(
        itemsOnPage: List<HomeItemEntity>,
        cols: Int,
        rows: Int,
        priorityItemId: Long? = null
    ): OverflowLayoutResult {
        if (itemsOnPage.isEmpty()) return OverflowLayoutResult(emptyList(), emptyList())
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        val occupied = Array(safeRows) { BooleanArray(safeCols) }

        fun canFit(cx: Int, cy: Int, sx: Int, sy: Int): Boolean {
            if (cx < 0 || cy < 0 || cx + sx > safeCols || cy + sy > safeRows) return false
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    if (occupied[y][x]) return false
                }
            }
            return true
        }

        fun mark(cx: Int, cy: Int, sx: Int, sy: Int) {
            for (y in cy until cy + sy) {
                for (x in cx until cx + sx) {
                    occupied[y][x] = true
                }
            }
        }

        // Widgets first, then explicit priority moved/resized item, then folders, then apps
        val prioritized = itemsOnPage.sortedWith(
            compareBy<HomeItemEntity>(
                {
                    when {
                        it.type == "WIDGET" -> 0
                        priorityItemId != null && it.id == priorityItemId -> 1
                        it.type == "FOLDER" -> 2
                        else -> 3
                    }
                },
                { it.cellY },
                { it.cellX },
                { it.id }
            )
        )

        val placed = ArrayList<PlacedGridItem>(prioritized.size)
        val deferred = ArrayList<HomeItemEntity>()

        // Pass 1: honor valid saved (cellX, cellY) strictly inside cols x rows
        for (item in prioritized) {
            val (sx, sy) = itemSpan(item, safeCols, safeRows)
            val cx = item.cellX
            val cy = item.cellY
            if (canFit(cx, cy, sx, sy)) {
                mark(cx, cy, sx, sy)
                placed.add(PlacedGridItem(item, cx, cy, sx, sy))
            } else {
                deferred.add(item)
            }
        }

        // Pass 2: place colliding items into free slots strictly inside safeRows; any remainder overflows
        val overflow = ArrayList<HomeItemEntity>()
        for (item in deferred) {
            val (sx, sy) = itemSpan(item, safeCols, safeRows)
            var found: Pair<Int, Int>? = null
            outer@ for (y in 0..(safeRows - sy)) {
                for (x in 0..(safeCols - sx)) {
                    if (canFit(x, y, sx, sy)) {
                        found = x to y
                        break@outer
                    }
                }
            }
            if (found != null) {
                mark(found.first, found.second, sx, sy)
                placed.add(PlacedGridItem(item, found.first, found.second, sx, sy))
            } else {
                overflow.add(item)
            }
        }

        return OverflowLayoutResult(
            placed = placed.sortedWith(compareBy<PlacedGridItem>({ it.cellY }, { it.cellX }, { it.item.id })),
            overflow = overflow
        )
    }

    fun resolvePageLayout(
        itemsOnPage: List<HomeItemEntity>,
        cols: Int,
        rows: Int
    ): List<PlacedGridItem> = resolvePageLayoutClamped(itemsOnPage, cols, rows).placed

    fun resolveItemCell(
        itemsOnPage: List<HomeItemEntity>,
        targetId: Long,
        cols: Int,
        rows: Int,
        fallbackX: Int = 0,
        fallbackY: Int = 0
    ): Pair<Int, Int> {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        val placed = resolvePageLayout(itemsOnPage, safeCols, safeRows).find { it.item.id == targetId }
        return if (placed != null) {
            placed.cellX to placed.cellY
        } else {
            fallbackX.coerceIn(0, safeCols - 1) to fallbackY.coerceIn(0, safeRows - 1)
        }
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

    fun findNearestFreeSlot(
        itemsOnPage: List<HomeItemEntity>,
        cols: Int,
        rows: Int,
        targetX: Int,
        targetY: Int,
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
        var best: Pair<Int, Int>? = null
        var bestDist = Int.MAX_VALUE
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
                if (ok) {
                    val dist = kotlin.math.abs(x - targetX) + kotlin.math.abs(y - targetY)
                    if (dist < bestDist) {
                        bestDist = dist
                        best = x to y
                    }
                }
            }
        }
        return best
    }

    /**
     * Ensures no item or widget has coordinates outside [cols] x [rows] on any page.
     * Any item extending past [rows] or colliding on a full page is moved cleanly to the
     * nearest free slot on subsequent side horizontal pages, preserving well-placed items.
     */
    suspend fun normalizeOverflowToSidePages(
        homeDao: HomeDao,
        cols: Int,
        rows: Int
    ) = withContext(Dispatchers.IO) {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        val all = homeDao.getAllItemsOnce()
        if (all.isEmpty()) return@withContext

        val topLevel = all.filter {
            !it.isDock && (it.type == "WIDGET" || it.type == "FOLDER" || it.parentFolderId == null)
        }
        if (topLevel.isEmpty()) return@withContext

        val origById = topLevel.associateBy { it.id }
        val byPage = topLevel.groupBy { it.pageIndex.coerceAtLeast(0) }.toMutableMap()
        val maxExistingPage = byPage.keys.maxOrNull() ?: 0
        val pendingCarryOver = ArrayList<HomeItemEntity>()
        val finalByPage = HashMap<Int, List<PlacedGridItem>>()

        var pageIdx = 0
        while (pageIdx <= maxExistingPage || pendingCarryOver.isNotEmpty()) {
            val combinedForPage = ArrayList<HomeItemEntity>()
            combinedForPage.addAll(byPage[pageIdx].orEmpty())
            if (pendingCarryOver.isNotEmpty()) {
                pendingCarryOver.forEach { carry ->
                    combinedForPage.add(carry.copy(pageIndex = pageIdx, cellX = -1, cellY = -1))
                }
                pendingCarryOver.clear()
            }
            val result = resolvePageLayoutClamped(combinedForPage, safeCols, safeRows)
            finalByPage[pageIdx] = result.placed
            if (result.overflow.isNotEmpty()) {
                pendingCarryOver.addAll(result.overflow)
            }
            pageIdx++
            if (pageIdx > 40) break
        }

        val updates = ArrayList<HomeItemEntity>()
        var highestUsedPage = 0
        for ((pIdx, placedList) in finalByPage) {
            if (placedList.isNotEmpty() && pIdx > highestUsedPage) {
                highestUsedPage = pIdx
            }
            for (p in placedList) {
                val orig = origById[p.item.id] ?: p.item
                if (orig.pageIndex != pIdx ||
                    orig.cellX != p.cellX ||
                    orig.cellY != p.cellY ||
                    orig.spanX != p.spanX ||
                    orig.spanY != p.spanY
                ) {
                    updates.add(
                        orig.copy(
                            pageIndex = pIdx,
                            cellX = p.cellX,
                            cellY = p.cellY,
                            spanX = p.spanX,
                            spanY = p.spanY
                        )
                    )
                }
            }
        }

        val existingPages = homeDao.getPagesOnce().associateBy { it.pageIndex }
        for (p in 0..highestUsedPage) {
            if (!existingPages.containsKey(p)) {
                homeDao.insertPage(PageEntity(pageIndex = p, hidden = false, sortOrder = p))
            }
        }
        if (updates.isNotEmpty()) {
            homeDao.updateItems(updates)
        }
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

    data class SmartFolderGroupingPlan(
        val groupedByCategory: Map<AppCategory, List<HomeItemEntity>>,
        val ungroupedApps: List<HomeItemEntity>
    )

    fun categoryTintHex(category: AppCategory): Long = when (category) {
        AppCategory.SOCIAL -> 0x660A84FFL
        AppCategory.ENTERTAINMENT -> 0x66FF375FL
        AppCategory.PHOTO_VIDEO -> 0x66FF9F0AL
        AppCategory.GAMES -> 0x66BF5AF2L
        AppCategory.PRODUCTIVITY -> 0x6630D158L
        AppCategory.FINANCE -> 0x6634C759L
        AppCategory.TRAVEL -> 0x6664D2FFL
        AppCategory.UTILITIES -> 0x663A3F52L
        else -> 0x44FFFFFFL
    }

    fun planSmartFolderGroups(
        movableApps: List<HomeItemEntity>,
        categoryByPackage: Map<String, AppCategory>
    ): SmartFolderGroupingPlan {
        val grouped = LinkedHashMap<AppCategory, MutableList<HomeItemEntity>>()
        for (app in movableApps) {
            val cat = categoryByPackage[app.packageName] ?: AppCategory.OTHER
            grouped.getOrPut(cat) { mutableListOf() }.add(app)
        }
        val folders = LinkedHashMap<AppCategory, List<HomeItemEntity>>()
        val standalone = mutableListOf<HomeItemEntity>()
        val categoryOrder = listOf(
            AppCategory.SOCIAL,
            AppCategory.ENTERTAINMENT,
            AppCategory.PHOTO_VIDEO,
            AppCategory.GAMES,
            AppCategory.PRODUCTIVITY,
            AppCategory.FINANCE,
            AppCategory.TRAVEL,
            AppCategory.UTILITIES,
            AppCategory.OTHER
        )
        for (cat in categoryOrder) {
            val items = grouped[cat] ?: continue
            if (items.size >= 2) {
                folders[cat] = items
            } else {
                standalone.addAll(items)
            }
        }
        grouped.forEach { (cat, items) ->
            if (!folders.containsKey(cat) && !categoryOrder.contains(cat)) {
                if (items.size >= 2) folders[cat] = items else standalone.addAll(items)
            }
        }
        return SmartFolderGroupingPlan(
            groupedByCategory = folders,
            ungroupedApps = standalone
        )
    }

    /**
     * Organizes all non-dock Home Screen apps into categorized Liquid Glass folders
     * while preserving Dock apps and Home Screen widgets, then reflows pages neatly.
     */
    suspend fun organizeIntoSmartFolders(
        homeDao: HomeDao,
        categoryByPackage: Map<String, AppCategory>,
        cols: Int,
        rows: Int
    ) = withContext(Dispatchers.IO) {
        val all = homeDao.getAllItemsOnce()
        if (all.isEmpty()) return@withContext

        val movableApps = all
            .filter { !it.isDock && it.type == "APP" }
            .sortedWith(compareBy<HomeItemEntity>({ it.pageIndex }, { it.cellY }, { it.cellX }, { it.id }))
        if (movableApps.isEmpty()) return@withContext

        // Clear old folder placeholders and folder metadata cleanly
        all.filter { !it.isDock && it.type == "FOLDER" }.forEach { oldFolderItem ->
            homeDao.deleteItemById(oldFolderItem.id)
        }
        homeDao.clearFolders()

        val plan = planSmartFolderGroups(movableApps, categoryByPackage)
        val itemUpdates = ArrayList<HomeItemEntity>(movableApps.size)
        val newFolderItems = ArrayList<HomeItemEntity>(plan.groupedByCategory.size)

        var orderIdx = 0
        for ((cat, catApps) in plan.groupedByCategory) {
            val folderId = homeDao.insertFolder(
                FolderEntity(
                    title = cat.title,
                    pageIndex = 0,
                    cellX = orderIdx % cols.coerceIn(3, 6),
                    cellY = 2 + (orderIdx / cols.coerceIn(3, 6)),
                    colorHex = categoryTintHex(cat)
                )
            )
            newFolderItems.add(
                HomeItemEntity(
                    type = "FOLDER",
                    pageIndex = 0,
                    cellX = orderIdx % cols.coerceIn(3, 6),
                    cellY = 2 + (orderIdx / cols.coerceIn(3, 6)),
                    spanX = 1,
                    spanY = 1,
                    parentFolderId = folderId,
                    isDock = false
                )
            )
            catApps.forEachIndexed { idx, appItem ->
                itemUpdates.add(
                    appItem.copy(
                        parentFolderId = folderId,
                        pageIndex = 0,
                        cellX = idx % cols.coerceIn(3, 6),
                        cellY = idx / cols.coerceIn(3, 6)
                    )
                )
            }
            orderIdx++
        }

        plan.ungroupedApps.forEachIndexed { idx, appItem ->
            itemUpdates.add(
                appItem.copy(
                    parentFolderId = null,
                    pageIndex = 0,
                    cellX = (orderIdx + idx) % cols.coerceIn(3, 6),
                    cellY = 2 + ((orderIdx + idx) / cols.coerceIn(3, 6))
                )
            )
        }

        if (newFolderItems.isNotEmpty()) {
            homeDao.insertItems(newFolderItems)
        }
        if (itemUpdates.isNotEmpty()) {
            homeDao.updateItems(itemUpdates)
        }
        reflowAllPages(homeDao, cols, rows)
    }
}
