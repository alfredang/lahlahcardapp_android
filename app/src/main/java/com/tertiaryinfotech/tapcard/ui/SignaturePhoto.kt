package com.tertiaryinfotech.tapcard.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tertiaryinfotech.tapcard.vm.AppAlert
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import java.io.File

/**
 * "Take a photo of a signature": the system camera photographs an email
 * signature on a computer screen (or on paper), full frame, and the photo is
 * read exactly like a screenshot — [CardViewModel.importScreenshot]: the
 * signature reader, a drawn business-card banner as the card photo. Not the
 * business-card scan, and nothing is cropped to a card. ML Kit's
 * `InputImage.fromFilePath` applies the photo's EXIF rotation.
 *
 * The app declares CAMERA (for the live card scanner), so the system camera
 * intent needs that permission granted first; it is asked for here.
 *
 * [onTaken] gets the photo: a new contact by default, or the open contact
 * form's "Update from a photo or screenshot".
 *
 * Before it's read, the photo goes through [PhotoCropDialog]: crop to the
 * contact details, rotate, or retake.
 *
 * Returns the action to run from a button.
 */
@Composable
fun rememberSignaturePhoto(vm: CardViewModel, onTaken: (Uri) -> Unit = vm::importScreenshot): () -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    // The photo just taken, on the crop step until "Use photo" or Retake.
    var taken by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pending
        pending = null
        if (ok && uri != null) taken = uri
    }

    fun launchCamera() {
        val uri = newSignaturePhotoUri(context)
        pending = uri
        runCatching { camera.launch(uri) }.onFailure {
            pending = null
            vm.activeAlert = AppAlert("Camera unavailable", "No camera app could take the photo. Pick a screenshot instead.")
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera()
        else vm.activeAlert = AppAlert(
            "Camera access needed",
            "Allow camera access in Settings to photograph an email signature.",
        )
    }

    taken?.let { photo ->
        PhotoCropDialog(
            photo = photo,
            onUse = { picked ->
                taken = null
                onTaken(picked)
            },
            onRetake = {
                taken = null
                launchCamera()
            },
        )
    }

    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchCamera() else permission.launch(Manifest.permission.CAMERA)
    }
}

/** A cache-dir file (served by the app's FileProvider) for the camera to write into. */
private fun newSignaturePhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "signature-${System.nanoTime()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** The clipboard holds an image (a copied screenshot). Reads only its type, so no paste notice. */
internal fun clipboardHasImage(context: Context): Boolean {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching { clipboard.primaryClipDescription?.hasMimeType("image/*") == true }.getOrDefault(false)
}

/** The image on the clipboard, read only when Paste is tapped. */
internal fun clipboardImageUri(context: Context): Uri? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return runCatching { clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri }.getOrNull()
}
