package com.kitchendesigner.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.SurfaceView
import android.widget.Toast
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kitchendesigner.R
import com.kitchendesigner.model.Project
import com.kitchendesigner.ui.render.KitchenRenderer

/**
 * 3D kitchen preview. Uses Filament through [KitchenRenderer]. If the device cannot run it,
 * a short message is shown instead. Images are approximate and not a photo-real rendering.
 */
@Composable
fun PreviewScreen(p: Project) {
    val context = LocalContext.current
    val renderer = remember { KitchenRenderer(context.applicationContext) }
    var night by rememberSaveable { mutableStateOf(false) }
    var walk by rememberSaveable { mutableStateOf(false) }

    SideEffect {
        renderer.setProject(p)
        renderer.setNight(night)
        renderer.setWalkMode(walk)
    }
    DisposableEffect(renderer) {
        onDispose { renderer.release() }
    }

    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!renderer.isSupported) {
            Text(stringResource(R.string.preview_unsupported), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.preview_note), style = MaterialTheme.typography.bodySmall)
            return@Column
        }

        AndroidView(
            factory = { ctx -> SurfaceView(ctx).also { renderer.attach(it) } },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(walk) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (walk) {
                            renderer.look(pan.x, pan.y)
                        } else {
                            renderer.orbit(pan.x, pan.y)
                            renderer.zoom(zoom)
                        }
                    }
                },
        )

        Text(stringResource(R.string.preview_hint), style = MaterialTheme.typography.bodySmall)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton(
                selected = !night,
                text = stringResource(R.string.preview_day),
                modifier = Modifier.weight(1f),
                onClick = { night = false },
            )
            ChoiceButton(
                selected = night,
                text = stringResource(R.string.preview_night),
                modifier = Modifier.weight(1f),
                onClick = { night = true },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton(
                selected = !walk,
                text = stringResource(R.string.preview_orbit),
                modifier = Modifier.weight(1f),
                onClick = { walk = false },
            )
            ChoiceButton(
                selected = walk,
                text = stringResource(R.string.preview_walk),
                modifier = Modifier.weight(1f),
                onClick = { walk = true },
            )
        }

        if (walk) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { renderer.move(0.4f, 0f) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.preview_move_forward)) }
                Button(
                    onClick = { renderer.move(-0.4f, 0f) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.preview_move_back)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { renderer.move(0f, -0.4f) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.preview_move_left)) }
                Button(
                    onClick = { renderer.move(0f, 0.4f) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.preview_move_right)) }
            }
        }

        Button(
            onClick = {
                renderer.captureScreenshot { uri ->
                    if (uri == null) {
                        Toast.makeText(context, R.string.preview_shot_failed, Toast.LENGTH_SHORT).show()
                    } else {
                        shareImage(context, uri)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.preview_shot)) }

        Text(stringResource(R.string.preview_note), style = MaterialTheme.typography.bodySmall)
    }
}

private fun shareImage(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.preview_share_title)),
    )
}
