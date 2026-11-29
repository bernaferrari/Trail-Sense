package com.kylecorry.trail_sense.tools.clouds.infrastructure

import com.kylecorry.andromeda.bitmaps.PixelImage
import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CloudPhotoClassifierTest {
    @Test
    fun uniformBluePhotoIsClassifiedAsClear() {
        var features: List<Float>? = null
        val classifier = CloudPhotoClassifier { features = it }
        val image = PixelImage(
            CloudPhotoClassifier.IMAGE_SIZE,
            CloudPhotoClassifier.IMAGE_SIZE,
            IntArray(CloudPhotoClassifier.IMAGE_SIZE * CloudPhotoClassifier.IMAGE_SIZE) { 0xff0000ff.toInt() }
        )

        val results = classifier.classify(image)

        val expected = listOf(0f, 1f, 0f, 0f, 0f, 1f)
        val actual = assertNotNull(features)
        assertEquals(expected.size, actual.size)
        expected.forEachIndexed { index, value ->
            assertEquals(value, actual[index], 0.0001f, "feature $index")
        }
        assertEquals(null, results.first().value)
        assertEquals(0.5f, results.first().confidence, 0.0001f)
        CloudGenus.entries.forEach { genus ->
            assertEquals(1, results.count { it.value == genus }, genus.name)
        }
    }
}
