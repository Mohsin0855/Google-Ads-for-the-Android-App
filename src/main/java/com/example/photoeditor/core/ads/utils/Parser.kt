package com.example.photoeditor.core.ads.utils

import android.net.Uri
import android.util.Base64
import androidx.core.net.toUri
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.io.File

fun encodeStringToBase64(value: String): String {
    return Base64.encodeToString(
        value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP
    )
}

fun decodeBase64ToString(encodedString: String): String {
    val decodedBytes = Base64.decode(encodedString, Base64.NO_WRAP)
    val decodedString = String(decodedBytes, Charsets.UTF_8)


    return decodedString
}

object FileSerializer : KSerializer<File> {
    override val descriptor = PrimitiveSerialDescriptor("file", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): File {
        return File(decodeBase64ToString(decoder.decodeString()))
    }

    override fun serialize(encoder: Encoder, value: File) {
        encoder.encodeString(encodeStringToBase64(value.absolutePath))
    }
}

object BooleanSerializer : KSerializer<Boolean> {
    override val descriptor = PrimitiveSerialDescriptor("uri", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Boolean {
        return decoder.decodeString() == "True"
    }

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeString(if (value) "True" else "False")
    }
}

object UriSerializer : KSerializer<Uri> {
    override val descriptor = PrimitiveSerialDescriptor("uri", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Uri {
        return decodeBase64ToString(decoder.decodeString()).toUri()
    }

    override fun serialize(encoder: Encoder, value: Uri) {
        encoder.encodeString(encodeStringToBase64(value.toString()))
    }
}