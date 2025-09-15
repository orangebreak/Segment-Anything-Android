/*
 * Copyright (C) 2025 Shubham Panchal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.shubham0204.sam_android

import AppProgressDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.PointF
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.data.position
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import kotlin.math.max
import kotlin.math.min

import androidx.compose.ui.unit.toSize
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.viewmodel.compose.viewModel
import hideProgressDialog
import io.shubham0204.sam_android.sam.SAMDecoder
import io.shubham0204.sam_android.sam.SAMEncoder
import io.shubham0204.sam_android.ui.components.AppAlertDialog
import io.shubham0204.sam_android.ui.components.createAlertDialog
import io.shubham0204.sam_android.ui.theme.SAMAndroidTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import setProgressDialogText
import showProgressDialog
import java.io.File
import java.nio.FloatBuffer
import java.nio.file.Paths
import kotlin.time.DurationUnit
import kotlin.time.measureTimedValue

class MainActivity : ComponentActivity() {
    private val encoder = SAMEncoder()
    private val decoder = SAMDecoder()
    private val encoderFileName = "encoder_base_plus.onnx"
    private val decoderFileName = "decoder_base_plus.onnx"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            SAMAndroidTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier =
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(innerPadding),
                    ) {
                        val viewModel = viewModel<MainActivityViewModel>()

                        var image by remember { mutableStateOf<Bitmap?>(null) }
                        val outputImages = remember { viewModel.images }
                        val boxes = remember { viewModel.boxes }
                        var isReady by remember { mutableStateOf(false) }
                        var viewPortDims by remember { mutableStateOf<Size?>(null) }

                        LaunchedEffect(0) {
                            try {
                                showProgressDialog()
                                setProgressDialogText("Loading models...")
                                if (isModelInAssets(encoderFileName) && isModelInAssets(decoderFileName)) {
                                    copyModelToStorage(encoderFileName)
                                    copyModelToStorage(decoderFileName)
                                    encoder.init(Paths.get(filesDir.absolutePath, encoderFileName).toString())
                                    decoder.init(Paths.get(filesDir.absolutePath, decoderFileName).toString())
                                } else {
                                    encoder.init("/data/local/tmp/sam/encoder_base_plus.onnx")
                                    decoder.init("/data/local/tmp/sam/decoder_base_plus.onnx")
                                }
                                isReady = true
                                hideProgressDialog()
                            } catch (e: Exception) {
                                hideProgressDialog()
                                createAlertDialog(
                                    dialogTitle = "Error",
                                    dialogText = "An error occurred: ${e.message}",
                                    dialogPositiveButtonText = "Close",
                                    dialogNegativeButtonText = null,
                                    onPositiveButtonClick = { finish() },
                                    onNegativeButtonClick = null,
                                )
                            }
                        }

                        val pickMediaLauncher =
                            rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.PickVisualMedia(),
                            ) {
                                if (it != null) {
                                    val bitmap = getFixedBitmap(it)
                                    image = bitmap
                                    viewModel.reset()
                                }
                            }

                        Row(
                            modifier =
                                Modifier
                                    .padding(horizontal = 8.dp)
                                    .fillMaxWidth(),
                        ) {
                            Button(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp)
                                        .weight(1f),
                                onClick = {
                                    viewModel.showBottomSheet.value = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = "Choose Label For Points",
                                )
                                Text(text = "Choose Label For Points")
                            }
                        }

                        Row(
                            modifier =
                                Modifier
                                    .padding(horizontal = 8.dp)
                                    .fillMaxWidth(),
                        ) {
                            Button(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp)
                                        .weight(1f),
                                enabled = isReady && (image != null),
                                onClick = {
                                    image?.let { bitmap ->
                                        processInputBoxes(
                                            bitmap,
                                            boxes,
                                            viewPortDims,
                                            viewModel,
                                        )
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Segment",
                                )
                                Text(text = "Segment!")
                            }
                            Button(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp)
                                        .weight(1f),
                                enabled = isReady,
                                onClick = {
                                    pickMediaLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = "Select Image",
                                )
                                Text(text = "Select Image")
                            }
                        }

                        if (image != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Currently selected label: Label ${viewModel.selectedLabelIndex.intValue}",
                                fontSize = 12.sp,
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            // State for drawing a new box
                            var currentDrawingRect by remember { mutableStateOf<Rect?>(null) }
                            var dragStartOffset by remember { mutableStateOf(Offset.Zero) }

                            Box {
                                Image(
                                    bitmap = image!!.asImageBitmap(),
                                    contentScale = ContentScale.Fit,
                                    contentDescription = "Selected Image",
                                    modifier =
                                        Modifier
                                            .pointerInput(Unit) {
                                                detectTapGestures(onLongPress = {
                                                    // Long press to clear boxes for the current label
                                                    val newBoxes =
                                                        boxes.filter { it.label != viewModel.selectedLabelIndex.intValue }
                                                    boxes.clear()
                                                    boxes.addAll(newBoxes)
                                                    Toast
                                                        .makeText(
                                                            this@MainActivity,
                                                            "All boxes for this label removed",
                                                            Toast.LENGTH_LONG,
                                                        ).show()
                                                })
                                            }
                                            .pointerInput(Unit) {
                                                // Detect drag gestures to draw a box
                                                detectDragGestures(
                                                    onDragStart = {
                                                        dragStartOffset = it
                                                        currentDrawingRect =
                                                            Rect(
                                                                it,
                                                                it
                                                            )
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        val newRect = Rect(
                                                            left = min(
                                                                dragStartOffset.x,
                                                                change.position.x
                                                            ),
                                                            top = min(
                                                                dragStartOffset.y,
                                                                change.position.y
                                                            ),
                                                            right = max(
                                                                dragStartOffset.x,
                                                                change.position.x
                                                            ),
                                                            bottom = max(
                                                                dragStartOffset.y,
                                                                change.position.y
                                                            )
                                                        )
                                                        currentDrawingRect = newRect
                                                    },
                                                    onDragEnd = {
                                                        currentDrawingRect?.let {
                                                            // For simplicity, we allow one box per label.
                                                            // Remove any existing box for the current label before adding a new one.
                                                            boxes.removeAll { it.label == viewModel.selectedLabelIndex.intValue }
                                                            boxes.add(
                                                                LabelBox(
                                                                    viewModel.selectedLabelIndex.intValue,
                                                                    it
                                                                )
                                                            )
                                                        }
                                                        currentDrawingRect =
                                                            null // Reset drawing rect
                                                    }
                                                )
                                            }
                                            .onGloballyPositioned {
                                                viewPortDims = it.size.toSize()
                                            },
                                )
                                Spacer(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .drawWithCache {
                                                onDrawBehind {
                                                    // Draw all committed boxes
                                                    boxes.forEach { labelBox ->
                                                        drawRect(
                                                            color = if (labelBox.label == viewModel.selectedLabelIndex.intValue) Color.Yellow else Color.White,
                                                            topLeft = labelBox.rect.topLeft,
                                                            size = labelBox.rect.size,
                                                            style = Stroke(
                                                                width = 5f
                                                            )
                                                        )
                                                    }

                                                    // Draw the box currently being drawn by the user
                                                    currentDrawingRect?.let {
                                                        drawRect(
                                                            color = Color.Yellow,
                                                            topLeft = it.topLeft,
                                                            size = it.size,
                                                            style = Stroke(
                                                                width = 5f,
                                                                pathEffect = PathEffect.dashPathEffect(
                                                                    floatArrayOf(10f, 10f),
                                                                    0f
                                                                )
                                                            )
                                                        )
                                                    }
                                                }
                                            },
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                // CHANGE: Update instructions
                                text = "Drag on the image to draw a bounding box\nLong-press to remove all boxes for the current label",
                                fontSize = 12.sp,
                                // ...
                            )
                        }
                        if (outputImages.isNotEmpty()) {
                            Text(
                                modifier = Modifier.padding(4.dp),
                                fontSize = 18.sp,
                                text = "Segmented Images (${viewModel.inferenceTime.intValue} s)",
                            )
                        }
                        outputImages.forEach {
                            Image(
                                modifier = Modifier.background(Color.Black.copy(green = 1.0f)),
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Segmented image",
                            )
                        }

                        AppAlertDialog()
                        AppProgressDialog()
                        ManageLabelsBottomSheet(viewModel)
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ManageLabelsBottomSheet(viewModel: MainActivityViewModel) {
        val sheetState = rememberModalBottomSheetState()
        val scope = rememberCoroutineScope()
        var showBottomSheet by remember { viewModel.showBottomSheet }
        val labels = remember { viewModel.labels }
        var lastAddedLabel by remember { viewModel.lastAddedLabel }
        var selectedLabelIndex by remember { viewModel.selectedLabelIndex }

        if (showBottomSheet) {
            ModalBottomSheet(
                containerColor = Color.White,
                onDismissRequest = { showBottomSheet = false },
                sheetState = sheetState,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Row {
                        Text(
                            text = "Manage Labels",
                            fontSize = 18.sp,
                            modifier =
                                Modifier
                                    .padding(8.dp)
                                    .weight(1f),
                        )
                        IconButton(onClick = {
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    showBottomSheet = false
                                }
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Panel",
                            )
                        }
                    }
                    LazyColumn {
                        itemsIndexed(labels) { index, item ->
                            Text(
                                text = item,
                                modifier =
                                    Modifier
                                        .clickable {
                                            selectedLabelIndex = index
                                        }
                                        .background(if (selectedLabelIndex == index) Color.Cyan else Color.White)
                                        .padding(8.dp)
                                        .fillMaxWidth(),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row {
                        Button(
                            modifier =
                                Modifier
                                    .padding(4.dp)
                                    .fillMaxWidth()
                                    .weight(1f),
                            onClick = {
                                lastAddedLabel += 1
                                labels.add("Label $lastAddedLabel")
                            },
                        ) {
                            Text(text = "Add Label")
                        }
                        Button(
                            modifier =
                                Modifier
                                    .padding(4.dp)
                                    .fillMaxWidth()
                                    .weight(1f),
                            onClick = {
                                labels.removeAt(selectedLabelIndex)
                            },
                        ) {
                            Text(text = "Remove Label")
                        }
                    }
                }
            }
        }
    }

    /**
     * Processes the input image and bounding boxes to perform image segmentation.
     *
     * This function takes a bitmap image, a list of bounding boxes ([LabelBox]),
     * the dimensions of the viewport, and the [MainActivityViewModel].
     * It scales the bounding box coordinates to the model's input space (1024x1024),
     * then uses the SAM (Segment Anything Model) encoder and decoder to generate
     * segmentation masks for the regions defined by the bounding boxes.
     *
     * The process is performed asynchronously on a background thread ([Dispatchers.Default]).
     * Progress is indicated to the user via a progress dialog.
     *
     * If no bounding boxes are provided, a toast message is shown.
     * If the viewport dimensions are null (which shouldn't happen in normal operation),
     * an error is logged.
     * Any exceptions during the segmentation process are caught, and an error dialog
     * is displayed.
     *
     * The resulting segmented images (bitmaps with masks) and the inference time
     * are updated in the [MainActivityViewModel].
     *
     * @param bitmap The input image as a [Bitmap].
     * @param boxes A list of [LabelBox] objects, where each object contains a label
     *              (integer) and a [Rect] representing the bounding box.
     * @param viewPortDims The dimensions ([Size]) of the view where the image is displayed.
     *                     This is used to scale the bounding box coordinates.
     * @param viewModel The [MainActivityViewModel] to update with the results and
     *                  manage UI state.
     */
    private fun processInputBoxes(
        bitmap: Bitmap,
        boxes: List<LabelBox>,
        viewPortDims: Size?,
        viewModel: MainActivityViewModel,
    ) {
        CoroutineScope(Dispatchers.Default).launch {
            if (viewPortDims == null) {
                Log.e("processInputBoxes", "ViewPort dimensions are null.")
                return@launch
            }
            try {
                showProgressDialog()
                setProgressDialogText("Performing image segmentation...")

                // For boxes, each "prompt" consists of 2 points (top-left, bottom-right).
                val maxPointsPerPrompt = 2
                val labelsCount = boxes.size

                if (labelsCount == 0) {
                    hideProgressDialog()
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@MainActivity,
                            "No bounding boxes drawn.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@launch
                }

                // A box prompt is encoded as two points with special labels.
                // Point 1: Top-left corner, Label: 2
                // Point 2: Bottom-right corner, Label: 3
                val pointsBuffer = FloatBuffer.allocate(1 * labelsCount * maxPointsPerPrompt * 2)
                val labelsBuffer = FloatBuffer.allocate(1 * labelsCount * maxPointsPerPrompt)

                for (labelBox in boxes) {
                    // Get box corners and scale them to the model's 1024x1024 input space
                    val topLeftX = (labelBox.rect.left / viewPortDims.width) * 1024f
                    val topLeftY = (labelBox.rect.top / viewPortDims.height) * 1024f
                    val bottomRightX = (labelBox.rect.right / viewPortDims.width) * 1024f
                    val bottomRightY = (labelBox.rect.bottom / viewPortDims.height) * 1024f

                    // Add top-left point
                    pointsBuffer.put(topLeftX)
                    pointsBuffer.put(topLeftY)
                    labelsBuffer.put(2f) // Label for top-left corner

                    // Add bottom-right point
                    pointsBuffer.put(bottomRightX)
                    pointsBuffer.put(bottomRightY)
                    labelsBuffer.put(3f) // Label for bottom-right corner
                }
                pointsBuffer.rewind()
                labelsBuffer.rewind()

                val (imagesWithMask, time) =
                    measureTimedValue {
                        decoder.execute(
                            encoder.execute(bitmap),
                            pointsBuffer,
                            labelsBuffer,
                            labelsCount.toLong(),
                            maxPointsPerPrompt.toLong(), // max points is now 2
                            bitmap,
                        )
                    }
                withContext(Dispatchers.Main) {
                    viewModel.inferenceTime.intValue = time.toInt(DurationUnit.SECONDS)
                    hideProgressDialog()
                    viewModel.images.clear()
                    viewModel.images.addAll(imagesWithMask)
                }
            } catch (e: Exception) {
                hideProgressDialog()
                createAlertDialog(
                    dialogTitle = "Error",
                    dialogText = "An error occurred: ${e.message}",
                    dialogPositiveButtonText = "Close",
                    dialogNegativeButtonText = null,
                    onPositiveButtonClick = { finish() },
                    onNegativeButtonClick = null,
                )
            }
        }
    }

    private fun isModelInAssets(modelFileName: String): Boolean = (assets.list("") ?: emptyArray()).contains(modelFileName)

    private fun copyModelToStorage(modelFileName: String) {
        val modelFile = File(filesDir, modelFileName)
        if (!modelFile.exists()) {
            assets.open(modelFileName).use { inputStream ->
                openFileOutput(modelFileName, MODE_PRIVATE).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            Log.i(MainActivity::class.simpleName, "$modelFileName copied from assets to app storage")
        }
    }

    private fun getFixedBitmap(imageFileUri: Uri): Bitmap {
        var imageBitmap = BitmapFactory.decodeStream(contentResolver.openInputStream(imageFileUri))
        val exifInterface = ExifInterface(contentResolver.openInputStream(imageFileUri)!!)
        imageBitmap =
            when (
                exifInterface.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED,
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> rotateBitmap(imageBitmap, 90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> rotateBitmap(imageBitmap, 180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> rotateBitmap(imageBitmap, 270f)
                else -> imageBitmap
            }
        return imageBitmap
    }

    private fun rotateBitmap(
        source: Bitmap,
        degrees: Float,
    ): Bitmap {
        val matrix = Matrix()
        matrix.postRotate(degrees)
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, false)
    }

    data class LabelBox(
        val label: Int,
        val rect: Rect,
    )
}
