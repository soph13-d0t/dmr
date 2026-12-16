package com.s0ph13.drm.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Filled icons used by the browser that are not part of material-icons-core.
 * Path data from AndroidX material-icons (Apache 2.0).
 */
internal val Icons.Filled.Autorenew: ImageVector get() = AutorenewIcon

internal val Icons.Filled.BookmarkAdd: ImageVector get() = BookmarkAddIcon

internal val Icons.Filled.Code: ImageVector get() = CodeIcon

internal val Icons.Filled.ContentCopy: ImageVector get() = ContentCopyIcon

internal val Icons.Filled.DesktopWindows: ImageVector get() = DesktopWindowsIcon

internal val Icons.Filled.DownloadForOffline: ImageVector get() = DownloadForOfflineIcon

internal val Icons.Filled.FileDownload: ImageVector get() = FileDownloadIcon

internal val Icons.Filled.History: ImageVector get() = HistoryIcon

internal val Icons.Filled.Movie: ImageVector get() = MovieIcon

internal val Icons.Filled.OpenInNew: ImageVector get() = OpenInNewIcon

internal val Icons.Filled.Save: ImageVector get() = SaveIcon

internal val Icons.Filled.Tab: ImageVector get() = TabIcon

private val AutorenewIcon: ImageVector = materialIcon(name = "Filled.Autorenew") {
    materialPath {
        moveTo(12.0f, 6.0f)
        verticalLineToRelative(3.0f)
        lineToRelative(4.0f, -4.0f)
        lineToRelative(-4.0f, -4.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(-4.42f, 0.0f, -8.0f, 3.58f, -8.0f, 8.0f)
        curveToRelative(0.0f, 1.57f, 0.46f, 3.03f, 1.24f, 4.26f)
        lineTo(6.7f, 14.8f)
        curveToRelative(-0.45f, -0.83f, -0.7f, -1.79f, -0.7f, -2.8f)
        curveToRelative(0.0f, -3.31f, 2.69f, -6.0f, 6.0f, -6.0f)
        close()
        moveTo(18.76f, 7.74f)
        lineTo(17.3f, 9.2f)
        curveToRelative(0.44f, 0.84f, 0.7f, 1.79f, 0.7f, 2.8f)
        curveToRelative(0.0f, 3.31f, -2.69f, 6.0f, -6.0f, 6.0f)
        verticalLineToRelative(-3.0f)
        lineToRelative(-4.0f, 4.0f)
        lineToRelative(4.0f, 4.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(4.42f, 0.0f, 8.0f, -3.58f, 8.0f, -8.0f)
        curveToRelative(0.0f, -1.57f, -0.46f, -3.03f, -1.24f, -4.26f)
        close()
    }
}

private val BookmarkAddIcon: ImageVector = materialIcon(name = "Filled.BookmarkAdd") {
    materialPath {
        moveTo(21.0f, 7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(3.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(7.0f)
        close()
        moveTo(19.0f, 21.0f)
        lineToRelative(-7.0f, -3.0f)
        lineToRelative(-7.0f, 3.0f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
        lineToRelative(7.0f, 0.0f)
        curveToRelative(-0.63f, 0.84f, -1.0f, 1.87f, -1.0f, 3.0f)
        curveToRelative(0.0f, 2.76f, 2.24f, 5.0f, 5.0f, 5.0f)
        curveToRelative(0.34f, 0.0f, 0.68f, -0.03f, 1.0f, -0.1f)
        verticalLineTo(21.0f)
        close()
    }
}

private val CodeIcon: ImageVector = materialIcon(name = "Filled.Code") {
    materialPath {
        moveTo(9.4f, 16.6f)
        lineTo(4.8f, 12.0f)
        lineToRelative(4.6f, -4.6f)
        lineTo(8.0f, 6.0f)
        lineToRelative(-6.0f, 6.0f)
        lineToRelative(6.0f, 6.0f)
        lineToRelative(1.4f, -1.4f)
        close()
        moveTo(14.6f, 16.6f)
        lineToRelative(4.6f, -4.6f)
        lineToRelative(-4.6f, -4.6f)
        lineTo(16.0f, 6.0f)
        lineToRelative(6.0f, 6.0f)
        lineToRelative(-6.0f, 6.0f)
        lineToRelative(-1.4f, -1.4f)
        close()
    }
}

private val ContentCopyIcon: ImageVector = materialIcon(name = "Filled.ContentCopy") {
    materialPath {
        moveTo(16.0f, 1.0f)
        lineTo(4.0f, 1.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        horizontalLineToRelative(2.0f)
        lineTo(4.0f, 3.0f)
        horizontalLineToRelative(12.0f)
        lineTo(16.0f, 1.0f)
        close()
        moveTo(19.0f, 5.0f)
        lineTo(8.0f, 5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(11.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 7.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(19.0f, 21.0f)
        lineTo(8.0f, 21.0f)
        lineTo(8.0f, 7.0f)
        horizontalLineToRelative(11.0f)
        verticalLineToRelative(14.0f)
        close()
    }
}

private val DesktopWindowsIcon: ImageVector = materialIcon(name = "Filled.DesktopWindows") {
    materialPath {
        moveTo(20.0f, 3.0f)
        horizontalLineTo(4.0f)
        curveTo(2.9f, 3.0f, 2.0f, 3.9f, 2.0f, 5.0f)
        verticalLineToRelative(10.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(6.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(8.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(5.0f)
        curveTo(22.0f, 3.9f, 21.1f, 3.0f, 20.0f, 3.0f)
    }
}

private val DownloadForOfflineIcon: ImageVector = materialIcon(name = "Filled.DownloadForOffline") {
    materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.49f, 2.0f, 2.0f, 6.49f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.49f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.49f, 10.0f, -10.0f)
        reflectiveCurveTo(17.51f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(11.0f, 10.0f)
        verticalLineTo(6.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(4.0f)
        horizontalLineToRelative(3.0f)
        lineToRelative(-4.0f, 4.0f)
        lineToRelative(-4.0f, -4.0f)
        horizontalLineTo(11.0f)
        close()
        moveTo(17.0f, 17.0f)
        horizontalLineTo(7.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(10.0f)
        verticalLineTo(17.0f)
        close()
    }
}

private val FileDownloadIcon: ImageVector = materialIcon(name = "Filled.FileDownload") {
    materialPath {
        moveTo(19.0f, 9.0f)
        horizontalLineToRelative(-4.0f)
        verticalLineTo(3.0f)
        horizontalLineTo(9.0f)
        verticalLineToRelative(6.0f)
        horizontalLineTo(5.0f)
        lineToRelative(7.0f, 7.0f)
        lineToRelative(7.0f, -7.0f)
        close()
        moveTo(5.0f, 18.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(14.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(5.0f)
        close()
    }
}

private val HistoryIcon: ImageVector = materialIcon(name = "Filled.History") {
    materialPath {
        moveTo(13.0f, 3.0f)
        curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
        lineTo(1.0f, 12.0f)
        lineToRelative(3.89f, 3.89f)
        lineToRelative(0.07f, 0.14f)
        lineTo(9.0f, 12.0f)
        lineTo(6.0f, 12.0f)
        curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
        reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
        reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
        curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
        lineToRelative(-1.42f, 1.42f)
        curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
        curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
        reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
        close()
        moveTo(12.0f, 8.0f)
        verticalLineToRelative(5.0f)
        lineToRelative(4.28f, 2.54f)
        lineToRelative(0.72f, -1.21f)
        lineToRelative(-3.5f, -2.08f)
        lineTo(13.5f, 8.0f)
        lineTo(12.0f, 8.0f)
        close()
    }
}

private val MovieIcon: ImageVector = materialIcon(name = "Filled.Movie") {
    materialPath {
        moveTo(18.0f, 4.0f)
        lineToRelative(2.0f, 4.0f)
        horizontalLineToRelative(-3.0f)
        lineToRelative(-2.0f, -4.0f)
        horizontalLineToRelative(-2.0f)
        lineToRelative(2.0f, 4.0f)
        horizontalLineToRelative(-3.0f)
        lineToRelative(-2.0f, -4.0f)
        horizontalLineTo(8.0f)
        lineToRelative(2.0f, 4.0f)
        horizontalLineTo(7.0f)
        lineTo(5.0f, 4.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(2.0f, 18.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(-4.0f)
        close()
    }
}

private val OpenInNewIcon: ImageVector = materialIcon(name = "Filled.OpenInNew") {
    materialPath {
        moveTo(19.0f, 19.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(7.0f)
        verticalLineTo(3.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(7.0f)
        close()
        moveTo(14.0f, 3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(3.59f)
        lineToRelative(-9.83f, 9.83f)
        lineToRelative(1.41f, 1.41f)
        lineTo(19.0f, 6.41f)
        verticalLineTo(10.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(3.0f)
        horizontalLineToRelative(-7.0f)
        close()
    }
}

private val SaveIcon: ImageVector = materialIcon(name = "Filled.Save") {
    materialPath {
        moveTo(17.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 7.0f)
        lineToRelative(-4.0f, -4.0f)
        close()
        moveTo(12.0f, 19.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, -1.34f, -3.0f, -3.0f)
        reflectiveCurveToRelative(1.34f, -3.0f, 3.0f, -3.0f)
        reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
        reflectiveCurveToRelative(-1.34f, 3.0f, -3.0f, 3.0f)
        close()
        moveTo(15.0f, 9.0f)
        lineTo(5.0f, 9.0f)
        lineTo(5.0f, 5.0f)
        horizontalLineToRelative(10.0f)
        verticalLineToRelative(4.0f)
        close()
    }
}

private val TabIcon: ImageVector = materialIcon(name = "Filled.Tab") {
    materialPath {
        moveTo(21.0f, 3.0f)
        lineTo(3.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(18.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(23.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(21.0f, 19.0f)
        lineTo(3.0f, 19.0f)
        lineTo(3.0f, 5.0f)
        horizontalLineToRelative(10.0f)
        verticalLineToRelative(4.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(10.0f)
        close()
    }
}
