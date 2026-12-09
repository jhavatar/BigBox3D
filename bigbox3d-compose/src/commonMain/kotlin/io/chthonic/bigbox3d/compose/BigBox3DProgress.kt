package io.chthonic.bigbox3d.compose

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.chthonic.bigbox3d.core.GlossLevel
import io.chthonic.bigbox3d.core.RotationSpeed
import io.chthonic.bigbox3d.core.ShadowFade
import io.chthonic.bigbox3d.core.ShadowOpacity

/**
 * A convenience wrapper around [BigBox3D] intended for use as a loading indicator.
 *
 * When [visible] becomes false the render loop is paused immediately (zero GPU cost), the last
 * rendered frame fades out over [fadeDurationMs] milliseconds, and once the fade completes the box
 * leaves the composition, so it no longer occupies layout space, intercepts touch events or keeps a
 * surface. Leaving rather than collapsing to zero size matters on Android: a GLSurfaceView shrunk to
 * nothing keeps its surface, still showing the paused last frame (seen on Android 10), while one
 * that leaves the composition has its surface destroyed. Showing it again rebuilds the GL view, no
 * dearer than keeping it: a paused Android GLSurfaceView releases its GL context, so resuming one
 * redoes the GL setup too. The texture atlas comes from BigBox3D's atlas cache.
 *
 * @param textures face textures for the box
 * @param visible whether the progress indicator is shown
 * @param modifier positioning modifier — size is managed internally
 * @param size rendered size of the box when visible
 * @param fadeDurationMs duration of the fade-in / fade-out animation in milliseconds
 * @param rotationSpeed auto-rotation speed; defaults to [RotationSpeed.VERY_FAST]
 * @param glossLevel surface glossiness
 * @param shadowOpacity opacity of the projected shadow
 * @param shadowFade softness of the shadow falloff
 */
@Composable
fun BigBox3DProgress(
    textures: BoxTexture,
    visible: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    fadeDurationMs: Int = 150,
    rotationSpeed: RotationSpeed = RotationSpeed.VERY_FAST,
    glossLevel: GlossLevel = GlossLevel.SEMI_GLOSS,
    shadowOpacity: ShadowOpacity = ShadowOpacity.NONE,
    shadowFade: ShadowFade = ShadowFade.SUPER_SOFT,
) {
    // On iOS, movableContentOf slots cross a SubcomposeLayout boundary (LazyColumn) when
    // moving between ParkingSpots and LoadingOverlay. In the same frame that the slot is
    // deactivated at the old location, visible changes — which would immediately add or remove
    // the box and schedule a remeasure. The Metal DisplayLink can fire
    // measureAndLayout during the brief gap before the slot is re-activated at the new
    // location, causing "measure is called on a deactivated node".
    //
    // Delaying all layout-affecting state by one frame (withFrameNanos) ensures the slot
    // has fully settled at its new position before any remeasure is scheduled. The 16 ms
    // delay is imperceptible to users.
    var layoutVisible by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        withFrameNanos { }
        layoutVisible = visible
    }

    val transition = updateTransition(layoutVisible, label = "BigBox3DProgress")
    val alpha by transition.animateFloat(
        transitionSpec = { tween(fadeDurationMs) },
        label = "alpha",
    ) { if (it) 1f else 0f }
    val isAnimating = transition.currentState != transition.targetState

    if (layoutVisible || isAnimating) {
        BigBox3D(
            textures = textures,
            paused = !visible || !layoutVisible,
            rotationSpeed = rotationSpeed,
            glossLevel = glossLevel,
            shadowOpacity = shadowOpacity,
            shadowFade = shadowFade,
            modifier = modifier
                .size(size)
                .alpha(alpha),
        )
    }
}
