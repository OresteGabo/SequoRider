package dev.orestegabo.sequorider.ui.chrome

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.model.RiderSection

internal fun RiderSection.navigationIcon(): ImageVector = when (this) {
    RiderSection.Home -> homeIcon
    RiderSection.Missions -> parcelIcon
    RiderSection.ActiveRoute -> routeIcon
    RiderSection.History -> historyIcon
    RiderSection.Payout -> walletIcon
    RiderSection.Account -> accountIcon
}

private val homeIcon = riderOutlineIcon("Rider.Home") {
    moveTo(3.8f, 10.1f)
    lineTo(12f, 3.2f)
    lineTo(20.2f, 10.1f)
    verticalLineTo(19.2f)
    quadTo(20.2f, 20.8f, 18.6f, 20.8f)
    horizontalLineTo(5.4f)
    quadTo(3.8f, 20.8f, 3.8f, 19.2f)
    close()
    moveTo(10.2f, 20.8f)
    verticalLineTo(14.2f)
    horizontalLineTo(13.8f)
    verticalLineTo(20.8f)
}

internal val riderSolidHomeIcon = ImageVector.Builder(
    name = "Rider.SolidHome",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(fill = SolidColor(Color.Black)) {
    moveTo(3.2f, 10.1f)
    lineTo(11.1f, 3.4f)
    quadTo(12f, 2.7f, 12.9f, 3.4f)
    lineTo(20.8f, 10.1f)
    curveTo(21.3f, 10.5f, 21.5f, 11f, 21.5f, 11.6f)
    verticalLineTo(19.8f)
    quadTo(21.5f, 21.5f, 19.8f, 21.5f)
    horizontalLineTo(14f)
    verticalLineTo(15.1f)
    quadTo(14f, 14.5f, 13.4f, 14.5f)
    horizontalLineTo(10.6f)
    quadTo(10f, 14.5f, 10f, 15.1f)
    verticalLineTo(21.5f)
    horizontalLineTo(4.2f)
    quadTo(2.5f, 21.5f, 2.5f, 19.8f)
    verticalLineTo(11.6f)
    curveTo(2.5f, 11f, 2.7f, 10.5f, 3.2f, 10.1f)
    close()
}.build()

internal val riderMenuIcon = riderOutlineIcon("Rider.Menu") {
    moveTo(4f, 5.5f)
    horizontalLineTo(20f)
    moveTo(4f, 12f)
    horizontalLineTo(20f)
    moveTo(4f, 18.5f)
    horizontalLineTo(20f)
}

internal val riderClipboardIcon = riderOutlineIcon("Rider.Clipboard") {
    moveTo(9f, 5f)
    horizontalLineTo(6.7f)
    quadTo(5.3f, 5f, 5.3f, 6.4f)
    verticalLineTo(19.2f)
    quadTo(5.3f, 20.7f, 6.7f, 20.7f)
    horizontalLineTo(17.3f)
    quadTo(18.7f, 20.7f, 18.7f, 19.2f)
    verticalLineTo(6.4f)
    quadTo(18.7f, 5f, 17.3f, 5f)
    horizontalLineTo(15f)
    moveTo(9f, 4.5f)
    quadTo(9f, 3.3f, 10.2f, 3.3f)
    horizontalLineTo(13.8f)
    quadTo(15f, 3.3f, 15f, 4.5f)
    verticalLineTo(6.6f)
    horizontalLineTo(9f)
    close()
    moveTo(8.7f, 11f)
    horizontalLineTo(15.3f)
    moveTo(8.7f, 15f)
    horizontalLineTo(13.4f)
}

internal val riderSolidClipboardIcon = ImageVector.Builder(
    name = "Rider.SolidClipboard",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
    moveTo(6f, 4f)
    horizontalLineTo(9f)
    quadTo(9f, 2f, 11f, 2f)
    horizontalLineTo(13f)
    quadTo(15f, 2f, 15f, 4f)
    horizontalLineTo(18f)
    quadTo(20f, 4f, 20f, 6f)
    verticalLineTo(20f)
    quadTo(20f, 22f, 18f, 22f)
    horizontalLineTo(6f)
    quadTo(4f, 22f, 4f, 20f)
    verticalLineTo(6f)
    quadTo(4f, 4f, 6f, 4f)
    close()
    moveTo(9f, 6f)
    horizontalLineTo(15f)
    verticalLineTo(8f)
    horizontalLineTo(9f)
    close()
    moveTo(8f, 11f)
    horizontalLineTo(16f)
    verticalLineTo(12.5f)
    horizontalLineTo(8f)
    close()
    moveTo(8f, 15f)
    horizontalLineTo(14f)
    verticalLineTo(16.5f)
    horizontalLineTo(8f)
    close()
}.build()

private val parcelIcon = riderOutlineIcon("Rider.Parcel") {
    moveTo(12f, 3.2f)
    lineTo(20.3f, 7.6f)
    verticalLineTo(16.4f)
    lineTo(12f, 20.8f)
    lineTo(3.7f, 16.4f)
    verticalLineTo(7.6f)
    close()

    moveTo(3.7f, 7.6f)
    lineTo(12f, 12f)
    lineTo(20.3f, 7.6f)
    moveTo(12f, 12f)
    verticalLineTo(20.8f)
    moveTo(8f, 5.4f)
    lineTo(16.3f, 9.8f)
    verticalLineTo(12.6f)
}

internal val riderSolidParcelIcon = ImageVector.Builder(
    name = "Rider.SolidParcel",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(fill = SolidColor(Color.Black)) {
    moveTo(12f, 2.3f)
    lineTo(21.3f, 7.1f)
    lineTo(17.6f, 9.1f)
    lineTo(8.3f, 4.2f)
    close()

    moveTo(6.7f, 5f)
    lineTo(16f, 9.9f)
    lineTo(12f, 12f)
    lineTo(2.7f, 7.1f)
    close()

    moveTo(2.4f, 8.7f)
    lineTo(11.25f, 13.4f)
    verticalLineTo(21.8f)
    lineTo(2.4f, 17.1f)
    close()

    moveTo(21.6f, 8.7f)
    verticalLineTo(17.1f)
    lineTo(12.75f, 21.8f)
    verticalLineTo(13.4f)
    close()
}.build()

private val routeIcon = riderOutlineIcon("Rider.Waypoints") {
    moveTo(8.7f, 17.7f)
    horizontalLineTo(16.7f)
    curveTo(19.2f, 17.7f, 20.5f, 16.5f, 20.5f, 14.8f)
    curveTo(20.5f, 13f, 19.2f, 11.9f, 16.8f, 11.9f)
    horizontalLineTo(7.7f)
    curveTo(5.2f, 11.9f, 4f, 10.7f, 4f, 9.1f)
    curveTo(4f, 7.4f, 5.2f, 6.2f, 7.7f, 6.2f)
    horizontalLineTo(15.3f)

    moveTo(8.7f, 17.7f)
    curveTo(8.7f, 19.2f, 7.5f, 20.4f, 6f, 20.4f)
    curveTo(4.5f, 20.4f, 3.3f, 19.2f, 3.3f, 17.7f)
    curveTo(3.3f, 16.2f, 4.5f, 15f, 6f, 15f)
    curveTo(7.5f, 15f, 8.7f, 16.2f, 8.7f, 17.7f)
    close()

    moveTo(20.7f, 6.2f)
    curveTo(20.7f, 7.7f, 19.5f, 8.9f, 18f, 8.9f)
    curveTo(16.5f, 8.9f, 15.3f, 7.7f, 15.3f, 6.2f)
    curveTo(15.3f, 4.7f, 16.5f, 3.5f, 18f, 3.5f)
    curveTo(19.5f, 3.5f, 20.7f, 4.7f, 20.7f, 6.2f)
    close()
}

private val historyIcon = riderOutlineIcon("Rider.History") {
    moveTo(4.3f, 9.2f)
    curveTo(5.5f, 5.6f, 8.5f, 3.5f, 12.2f, 3.5f)
    curveTo(16.9f, 3.5f, 20.6f, 7.3f, 20.6f, 12f)
    curveTo(20.6f, 16.7f, 16.9f, 20.5f, 12.2f, 20.5f)
    curveTo(9f, 20.5f, 6.3f, 18.8f, 4.8f, 16.3f)

    moveTo(4.3f, 4.6f)
    verticalLineTo(9.2f)
    horizontalLineTo(8.9f)
    moveTo(12.2f, 7.5f)
    verticalLineTo(12f)
    lineTo(15.3f, 13.8f)
}

private val walletIcon = riderOutlineIcon("Rider.Wallet") {
    moveTo(19.8f, 10.2f)
    verticalLineTo(8.5f)
    quadTo(19.8f, 6.2f, 17.5f, 6.2f)
    horizontalLineTo(6.6f)
    quadTo(3.5f, 6.2f, 3.5f, 9.1f)
    verticalLineTo(16.8f)
    quadTo(3.5f, 19.2f, 5.9f, 19.2f)
    horizontalLineTo(17.5f)
    quadTo(19.8f, 19.2f, 19.8f, 16.8f)
    verticalLineTo(16f)

    moveTo(4.3f, 7.2f)
    lineTo(15.7f, 3.5f)
    quadTo(17.3f, 3f, 17.8f, 4.6f)
    lineTo(18.3f, 6.3f)

    moveTo(16.8f, 10.2f)
    horizontalLineTo(20f)
    quadTo(21f, 10.2f, 21f, 11.2f)
    verticalLineTo(15f)
    quadTo(21f, 16f, 20f, 16f)
    horizontalLineTo(16.8f)
    curveTo(15f, 16f, 14f, 14.8f, 14f, 13.1f)
    curveTo(14f, 11.5f, 15f, 10.2f, 16.8f, 10.2f)
    close()

    moveTo(17.2f, 13.1f)
    horizontalLineTo(17.5f)
}

internal val riderSolidWalletIcon = ImageVector.Builder(
    name = "Rider.SolidWallet",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
    moveTo(4.7f, 5.2f)
    lineTo(15.7f, 2.8f)
    quadTo(17.5f, 2.4f, 18f, 4.3f)
    lineTo(18.2f, 5.2f)
    close()
    moveTo(5.5f, 6.8f)
    horizontalLineTo(18.5f)
    quadTo(20.8f, 6.8f, 20.8f, 9.1f)
    verticalLineTo(10f)
    horizontalLineTo(17.1f)
    curveTo(15.2f, 10f, 13.9f, 11.5f, 13.9f, 13.3f)
    curveTo(13.9f, 15.1f, 15.2f, 16.6f, 17.1f, 16.6f)
    horizontalLineTo(20.8f)
    verticalLineTo(18.3f)
    quadTo(20.8f, 20.6f, 18.5f, 20.6f)
    horizontalLineTo(5.5f)
    quadTo(3.2f, 20.6f, 3.2f, 18.3f)
    verticalLineTo(9.1f)
    quadTo(3.2f, 6.8f, 5.5f, 6.8f)
    close()
    moveTo(17.2f, 11.3f)
    horizontalLineTo(20.8f)
    quadTo(21.7f, 11.3f, 21.7f, 12.2f)
    verticalLineTo(14.4f)
    quadTo(21.7f, 15.3f, 20.8f, 15.3f)
    horizontalLineTo(17.2f)
    curveTo(16.1f, 15.3f, 15.2f, 14.5f, 15.2f, 13.3f)
    curveTo(15.2f, 12.1f, 16.1f, 11.3f, 17.2f, 11.3f)
    close()
    moveTo(18.2f, 13.3f)
    quadTo(18.2f, 12.5f, 17.4f, 12.5f)
    quadTo(16.6f, 12.5f, 16.6f, 13.3f)
    quadTo(16.6f, 14.1f, 17.4f, 14.1f)
    quadTo(18.2f, 14.1f, 18.2f, 13.3f)
    close()
}.build()

internal val riderSolidAccountIcon = ImageVector.Builder(
    name = "Rider.SolidAccount",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(fill = SolidColor(Color.Black)) {
    moveTo(16.2f, 7.3f)
    curveTo(16.2f, 9.6f, 14.3f, 11.5f, 12f, 11.5f)
    curveTo(9.7f, 11.5f, 7.8f, 9.6f, 7.8f, 7.3f)
    curveTo(7.8f, 5f, 9.7f, 3.1f, 12f, 3.1f)
    curveTo(14.3f, 3.1f, 16.2f, 5f, 16.2f, 7.3f)
    close()
    moveTo(4.5f, 20.3f)
    verticalLineTo(18.9f)
    curveTo(4.5f, 15.4f, 7.7f, 12.9f, 12f, 12.9f)
    curveTo(16.3f, 12.9f, 19.5f, 15.4f, 19.5f, 18.9f)
    verticalLineTo(20.3f)
    quadTo(19.5f, 21f, 18.8f, 21f)
    horizontalLineTo(5.2f)
    quadTo(4.5f, 21f, 4.5f, 20.3f)
    close()
}.build()

private val accountIcon = riderOutlineIcon("Rider.Account") {
    moveTo(15.7f, 7.8f)
    curveTo(15.7f, 9.8f, 14.1f, 11.4f, 12f, 11.4f)
    curveTo(9.9f, 11.4f, 8.3f, 9.8f, 8.3f, 7.8f)
    curveTo(8.3f, 5.7f, 9.9f, 4.1f, 12f, 4.1f)
    curveTo(14.1f, 4.1f, 15.7f, 5.7f, 15.7f, 7.8f)
    close()

    moveTo(4.5f, 19.7f)
    verticalLineTo(18.7f)
    curveTo(4.5f, 15.7f, 7.8f, 14.2f, 12f, 14.2f)
    curveTo(16.2f, 14.2f, 19.5f, 15.7f, 19.5f, 18.7f)
    verticalLineTo(19.7f)
    close()
}

internal val riderBackIcon = riderOutlineIcon("Rider.Back", autoMirror = true) {
    moveTo(10f, 5.7f)
    lineTo(3.7f, 12f)
    lineTo(10f, 18.3f)
    moveTo(4.1f, 12f)
    horizontalLineTo(20.3f)
}

internal val riderChevronBackIcon = riderOutlineIcon("Rider.BackChevron", autoMirror = true) {
    moveTo(14.5f, 5.2f)
    lineTo(7.7f, 12f)
    lineTo(14.5f, 18.8f)
}

internal val riderNotificationsIcon = riderOutlineIcon("Rider.Notifications") {
    moveTo(6.8f, 9.4f)
    curveTo(6.8f, 6.3f, 8.8f, 4.2f, 12f, 4.2f)
    curveTo(15.2f, 4.2f, 17.2f, 6.3f, 17.2f, 9.4f)
    verticalLineTo(12.1f)
    curveTo(17.2f, 14.1f, 17.8f, 15.2f, 19.1f, 16.5f)
    horizontalLineTo(4.9f)
    curveTo(6.2f, 15.2f, 6.8f, 14.1f, 6.8f, 12.1f)
    close()
    moveTo(9.8f, 19.1f)
    quadTo(12f, 21.3f, 14.2f, 19.1f)
}

internal val riderHideKeyboardIcon = riderOutlineIcon("Rider.HideKeyboard") {
    moveTo(4f, 4f); horizontalLineTo(20f); quadTo(21f, 4f, 21f, 5f)
    verticalLineTo(13f); quadTo(21f, 14f, 20f, 14f); horizontalLineTo(4f)
    quadTo(3f, 14f, 3f, 13f); verticalLineTo(5f); quadTo(3f, 4f, 4f, 4f); close()
    moveTo(7f, 7.5f); horizontalLineTo(8f)
    moveTo(11.5f, 7.5f); horizontalLineTo(12.5f)
    moveTo(16f, 7.5f); horizontalLineTo(17f)
    moveTo(8f, 11f); horizontalLineTo(16f)
    moveTo(8.5f, 18f); lineTo(12f, 21.5f); lineTo(15.5f, 18f)
}

// Squared Rider lettering to sit on the baseline of the existing Sequo artwork.
internal val riderBrandSuffix = ImageVector.Builder(
    name = "Rider.Wordmark",
    defaultWidth = 75.dp,
    defaultHeight = 18.dp,
    viewportWidth = 88f,
    viewportHeight = 20f,
).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
    // R
    moveTo(0f, 0f)
    horizontalLineTo(14f)
    lineTo(17f, 3f)
    verticalLineTo(10f)
    lineTo(14f, 13f)
    lineTo(18f, 20f)
    horizontalLineTo(13.4f)
    lineTo(9.4f, 13f)
    horizontalLineTo(4f)
    verticalLineTo(20f)
    horizontalLineTo(0f)
    close()
    moveTo(4f, 4f)
    horizontalLineTo(13f)
    verticalLineTo(9f)
    horizontalLineTo(4f)
    close()

    // I
    moveTo(22f, 0f)
    horizontalLineTo(26f)
    verticalLineTo(20f)
    horizontalLineTo(22f)
    close()

    // D
    moveTo(31f, 0f)
    horizontalLineTo(45f)
    lineTo(48f, 3f)
    verticalLineTo(17f)
    lineTo(45f, 20f)
    horizontalLineTo(31f)
    close()
    moveTo(35f, 4f)
    horizontalLineTo(44f)
    verticalLineTo(16f)
    horizontalLineTo(35f)
    close()

    // E
    moveTo(54f, 0f)
    horizontalLineTo(66f)
    verticalLineTo(4f)
    horizontalLineTo(56f)
    verticalLineTo(8f)
    horizontalLineTo(64.5f)
    verticalLineTo(12f)
    horizontalLineTo(56f)
    verticalLineTo(16f)
    horizontalLineTo(66f)
    verticalLineTo(20f)
    horizontalLineTo(52f)
    verticalLineTo(2f)
    close()

    // R
    moveTo(70f, 0f)
    horizontalLineTo(84f)
    lineTo(87f, 3f)
    verticalLineTo(10f)
    lineTo(84f, 13f)
    lineTo(88f, 20f)
    horizontalLineTo(83.4f)
    lineTo(79.4f, 13f)
    horizontalLineTo(74f)
    verticalLineTo(20f)
    horizontalLineTo(70f)
    close()
    moveTo(74f, 4f)
    horizontalLineTo(83f)
    verticalLineTo(9f)
    horizontalLineTo(74f)
    close()
}.build()

// Same line weight, rounded ends, and viewport as Sequo's shopping-need artwork.
private fun riderOutlineIcon(
    name: String,
    autoMirror: Boolean = false,
    outline: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).path(
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 1.75f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
) {
    outline()
}.build()
