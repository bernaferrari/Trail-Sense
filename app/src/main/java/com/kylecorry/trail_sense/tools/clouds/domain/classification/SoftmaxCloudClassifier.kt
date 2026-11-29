package com.kylecorry.trail_sense.tools.clouds.domain.classification

import android.graphics.Bitmap
import com.kylecorry.andromeda.bitmaps.toPixelImage
import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import com.kylecorry.trail_sense.tools.clouds.infrastructure.CloudPhotoClassifier

class SoftmaxCloudClassifier(onFeaturesCalculated: (List<Float>) -> Unit = {}) : ICloudClassifier {
    private val classifier = CloudPhotoClassifier(onFeaturesCalculated)
    override suspend fun classify(bitmap: Bitmap): List<ClassificationResult<CloudGenus?>> = classifier.classify(bitmap.toPixelImage())
    companion object { const val IMAGE_SIZE = CloudPhotoClassifier.IMAGE_SIZE }
}
