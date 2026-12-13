package com.s0ph13.drm.ui

import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.Status
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadFilterTest {
    private val items = listOf(
        DownloadItem(id = 1, url = "https://example.com/report.pdf", fileName = "report.pdf", filePath = "/tmp/report.pdf", status = Status.COMPLETED),
        DownloadItem(id = 2, url = "https://cdn.example.com/archive.zip", fileName = "archive.zip", filePath = "/tmp/archive.zip", status = Status.DOWNLOADING),
        DownloadItem(id = 3, url = "https://example.com/photo.jpg", fileName = "photo.jpg", filePath = "/tmp/photo.jpg", status = Status.PAUSED),
        DownloadItem(id = 4, url = "https://example.com/error.bin", fileName = "error.bin", filePath = "/tmp/error.bin", status = Status.FAILED)
    )

    @Test
    fun `search matches file name case insensitively`() {
        assertEquals(listOf(items[0]), items.filterDownloads("REPORT", DownloadFilter.ALL))
    }

    @Test
    fun `search matches URL`() {
        assertEquals(listOf(items[1]), items.filterDownloads("cdn.example", DownloadFilter.ALL))
    }

    @Test
    fun `active filter includes queued and downloading items`() {
        val active = items +
            DownloadItem(id = 5, url = "https://example.com/next.bin", fileName = "next.bin", filePath = "/tmp/next.bin", status = Status.QUEUED)

        assertEquals(setOf(2L, 5L), active.filterDownloads("", DownloadFilter.ACTIVE).map { it.id }.toSet())
    }

    @Test
    fun `search and status filter are combined`() {
        assertEquals(
            emptyList<DownloadItem>(),
            items.filterDownloads("report", DownloadFilter.FAILED)
        )
    }

    @Test
    fun `blank search with completed filter`() {
        assertEquals(listOf(items[0]), items.filterDownloads("  ", DownloadFilter.COMPLETED))
    }
}
